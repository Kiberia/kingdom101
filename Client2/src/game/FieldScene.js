import * as THREE from 'three';
import { UnitActor } from '../voxels/UnitActor.js';
import { UnitPool } from './UnitPool.js';

/**
 * Clash-of-Clans-ish voxel battlefield.
 * Server field: x = march depth (0..12), y = lane (-3..3).
 * World: X = lane (server y), Z = depth from home→enemy, Y = up.
 * Local seat always near camera (home at -Z side visually via remapping).
 *
 * `vizScale` stretches server metres into world metres so the yard reads as large
 * as Client (chunky voxel props otherwise make 12 units feel tiny).
 */
export class FieldScene {
  constructor(canvas) {
    this.canvas = canvas;
    this.minX = 0;
    this.maxX = 12;
    this.minY = -3;
    this.maxY = 3;
    this.radius = 0.05;
    /** World metres per server field metre. */
    this.vizScale = 1.55;
    this.gateY = [-2, 0, 2];
    this.localPlayer = 1;
    this.stepMs = 250;

    this.renderer = new THREE.WebGLRenderer({
      canvas,
      antialias: true,
      alpha: false,
      powerPreference: 'high-performance',
    });
    this.renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 2));
    this.renderer.setSize(window.innerWidth, window.innerHeight, false);
    this.renderer.shadowMap.enabled = true;
    this.renderer.shadowMap.type = THREE.PCFSoftShadowMap;
    this.renderer.outputColorSpace = THREE.SRGBColorSpace;
    this.renderer.toneMapping = THREE.ACESFilmicToneMapping;
    this.renderer.toneMappingExposure = 1.08;

    this.scene = new THREE.Scene();
    this.scene.background = new THREE.Color(0x7ec8f0);
    this.scene.fog = new THREE.Fog(0x9ad4f0, 40, 85);

    // Match Client field_view.gd FOV; framing keeps the full 0..12 yard readable.
    this.camera = new THREE.PerspectiveCamera(42, 1, 0.1, 120);
    this.clock = new THREE.Clock();

    this.root = new THREE.Group();
    this.scene.add(this.root);
    this.fieldRoot = new THREE.Group();
    this.unitRoot = new THREE.Group();
    this.fxRoot = new THREE.Group();
    this.kingRoot = new THREE.Group();
    this.root.add(this.fieldRoot, this.unitRoot, this.fxRoot, this.kingRoot);

    this._actors = new Map();
    this._removing = new Map();
    this._clouds = [];
    /** Rising wall-damage / medic-heal / truce floats (Godot Label3D parity). */
    this._floats = [];
    /** Short-lived gate spawn flashes (Godot `_pulse_gate`). */
    this._gatePulses = [];
    this._gatePulseGen = new Map();
    this._decorSpin = [];
    /** @type {UnitActor[]} */
    this._balconyKings = [];
    this._terrainReady = false;
    /** Pre-built deck actors — acquire/teleport on spawn, never build mid-wave. */
    this.unitPool = new UnitPool();

    // Client-style playback: sample buffer + clock one tick behind latest snapshot.
    /** @type {Map<string, {samples: {t:number,x:number,y:number}[], dying:boolean, dieT:number, reason:string}>} */
    this._tracks = new Map();
    this._playbackClock = -1;
    this._latestT = 0;
    this._localStep = 0;
    this._fieldSpeed = 0.6;

    this._buildLights();
    this._buildSky();
    this._rebuildTerrain();
    this._fitCamera();
    this._terrainReady = true;

    this._onResize = () => this.resize();
    window.addEventListener('resize', this._onResize);
    this.resize();
  }

  dispose() {
    window.removeEventListener('resize', this._onResize);
    this.resetUnits();
    this.unitPool.clear((a) => this.unitRoot.remove(a.root));
    this._clearBalconyKings();
    this._clearFloats();
    this.renderer.dispose();
  }

  /**
   * Instantiate every deck-defined marching unit off-camera once per match.
   * Later spawns only teleport from this pool (no VoxelMeshBuilder hitch).
   */
  warmUnitPool() {
    const vr = this.visualRadius();
    this.unitPool.warm(
      vr,
      (actor) => {
        this.unitRoot.add(actor.root);
      },
      (actor) => {
        this.unitRoot.remove(actor.root);
      },
    );
  }

  resize() {
    const w = window.innerWidth;
    const h = window.innerHeight;
    this.renderer.setSize(w, h, false);
    this.camera.aspect = w / Math.max(h, 1);
    this.camera.updateProjectionMatrix();
  }

  applyField(field) {
    if (!field) return;
    const next = {
      minX: field.minX != null ? +field.minX : this.minX,
      maxX: field.maxX != null ? +field.maxX : this.maxX,
      minY: field.minY != null ? +field.minY : this.minY,
      maxY: field.maxY != null ? +field.maxY : this.maxY,
      radius: field.radius != null ? +field.radius : this.radius,
      stepMs: field.stepMs != null ? +field.stepMs : this.stepMs,
      gateY: Array.isArray(field.gateY) ? field.gateY.map(Number) : this.gateY,
    };
    const gateChanged =
      next.gateY.length !== this.gateY.length ||
      next.gateY.some((g, i) => g !== this.gateY[i]);
    const changed =
      next.minX !== this.minX ||
      next.maxX !== this.maxX ||
      next.minY !== this.minY ||
      next.maxY !== this.maxY ||
      next.radius !== this.radius ||
      next.stepMs !== this.stepMs ||
      gateChanged ||
      !this._terrainReady;

    const radiusChanged = next.radius !== this.radius;
    this.minX = next.minX;
    this.maxX = next.maxX;
    this.minY = next.minY;
    this.maxY = next.maxY;
    this.radius = next.radius;
    this.stepMs = next.stepMs;
    this.gateY = next.gateY;

    if (radiusChanged) {
      const vr = this.visualRadius();
      this.unitPool.applyRadius(vr);
      for (const actor of this._actors.values()) actor.applyRadius?.(vr);
      for (const r of this._removing.values()) r.actor.applyRadius?.(vr);
      for (const k of this._balconyKings) k.applyRadius?.(vr);
    }

    // Do NOT rebuild castles/kings on every snapshot tick — that drops balcony
    // kings for empty-field frames and thrash-rebuilds voxel thrones ~4Hz.
    if (changed) {
      this._rebuildTerrain();
      this._fitCamera();
      this._terrainReady = true;
    }
  }

  setLocalPlayer(you) {
    const next = you === 2 ? 2 : 1;
    if (next === this.localPlayer && this._terrainReady) return;
    this.localPlayer = next;
    this._rebuildTerrain();
    this._fitCamera();
    this._terrainReady = true;
  }

  resetUnits() {
    for (const a of this._actors.values()) {
      this.unitPool.release(a);
    }
    this._actors.clear();
    this._tracks.clear();
    this._playbackClock = -1;
    this._latestT = 0;
    this._localStep = 0;
    for (const r of this._removing.values()) {
      this.unitPool.release(r.actor);
    }
    this._removing.clear();
    for (const c of this._clouds) {
      this.fxRoot.remove(c.mesh);
      c.mesh.geometry.dispose();
      c.mesh.material.dispose();
    }
    this._clouds = [];
    this._clearFloats();
    this._clearGatePulses();
    this._gatePulseGen.clear();
  }

  _tickSec() {
    return Math.max(this.stepMs / 1000, 0.05);
  }

  _delay() {
    return this._tickSec() + 0.06;
  }

  _pushSample(track, t, x, y) {
    const samples = track.samples;
    const last = samples[samples.length - 1];
    if (last && Math.abs(last.t - t) < 0.0001) {
      last.x = x;
      last.y = y;
    } else if (!last || t > last.t) {
      samples.push({ t, x, y });
    }
    while (samples.length > 6) samples.shift();
  }

  _sampleAt(samples, at) {
    if (!samples.length) return null;
    const first = samples[0];
    if (at <= first.t) return { x: first.x, y: first.y };
    for (let i = 0; i < samples.length - 1; i++) {
      const a = samples[i];
      const b = samples[i + 1];
      if (at <= b.t) {
        const f = Math.min(1, Math.max(0, (at - a.t) / Math.max(b.t - a.t, 1e-4)));
        return { x: a.x + (b.x - a.x) * f, y: a.y + (b.y - a.y) * f };
      }
    }
    const last = samples[samples.length - 1];
    return { x: last.x, y: last.y };
  }

  /**
   * @param {object[]} units snapshot units
   * @param {object[]} removed removal events
   * @param {(unit:object)=>{rank:string,color:string,escort?:boolean}} resolve
   * @param {(rank:string,color:string,player:number,opts?:object)=>import('../voxels/UnitActor.js').UnitActor} factory
   * @param {{step?: number, speed?: number}} [meta]
   */
  syncUnits(units, removed, resolve, factory, meta = {}) {
    if (meta.speed != null) this._fieldSpeed = Math.max(+meta.speed || 0.01, 0.01);

    // Stamp samples with arrival wall-clock, not server step*tick.
    // Bursty WS ticks sharing the same step (or arriving late) were collapsing
    // motion into teleports when the playback clock hard-seeked.
    const now = performance.now() / 1000;
    const step = meta.step;
    const sameStep = step != null && step >= 0 && step === this._localStep;
    if (step != null && step >= 0) this._localStep = step;
    else this._localStep += 1;

    // Same-step refinements replace the last sample (identical timestamp).
    const sampleT = sameStep && this._latestT > 0 ? this._latestT : now;
    if (!sameStep || this._latestT <= 0) this._latestT = now;

    if (this._playbackClock < 0) {
      this._playbackClock = Math.max(0, this._latestT - this._delay());
    }

    const alive = new Map();
    for (const u of units || []) alive.set(String(u.id), u);
    const gone = new Map();
    for (const ev of removed || []) {
      if (ev && ev.id != null) gone.set(String(ev.id), ev);
    }

    // Update / prune existing tracks
    for (const [id, track] of [...this._tracks.entries()]) {
      if (track.dying) continue;
      if (alive.has(id)) {
        const u = alive.get(id);
        this._pushSample(track, sampleT, +u.x, +u.y);
        track.player = u.player;
        track.color = u.color;
        track.hits = u.hits;
        if (u.radius != null) track.radius = +u.radius;
      } else if (gone.has(id)) {
        const ev = gone.get(id);
        track.dying = true;
        track.dieT = sampleT;
        track.reason = String(ev.reason || '');
        this._pushSample(track, sampleT, +ev.x, +ev.y);
        if (ev.reason === 'blink') {
          const actor = this._actors.get(id);
          if (actor) {
            actor.root.position.copy(this._worldPos(+ev.x, +ev.y));
            actor.flashHit(0x88ccff);
          }
          track.dying = false;
          track.dieT = -1;
        }
      } else {
        // Vanished without removal event
        const actor = this._actors.get(id);
        if (actor) {
          this.unitPool.release(actor);
          this._actors.delete(id);
        }
        this._tracks.delete(id);
      }
    }

    // Spawn new tracks / actors — teleport from pre-warmed pool (no mid-wave builds).
    // One short pulse per gate that released a unit this snapshot (Godot field_view).
    const pulsedGates = new Set();
    for (const [id, u] of alive) {
      const metaU = resolve(u);
      const vizKey = `${metaU.rank}:${metaU.escort ? 'e' : 'c'}:${metaU.color}`;
      let actor = this._actors.get(id);
      if (actor && actor._vizKey !== vizKey) {
        this.unitPool.release(actor);
        this._actors.delete(id);
        actor = null;
      }
      const isNew = !this._tracks.has(id);
      if (isNew) {
        this._tracks.set(id, {
          samples: [{ t: sampleT, x: +u.x, y: +u.y }],
          dying: false,
          dieT: -1,
          reason: '',
          player: u.player,
          color: u.color,
          hits: u.hits,
          radius: u.radius != null ? +u.radius : this.radius,
          lastWx: null,
          lastWz: null,
        });
        const gateKey = this._gateKey(this._homeX(u.player === 2 ? 2 : 1), this._nearestGateY(+u.y));
        if (!pulsedGates.has(gateKey)) {
          pulsedGates.add(gateKey);
          this._pulseGate(u.player === 2 ? 2 : 1, +u.y);
        }
      }
      if (!actor) {
        const unitR = this.visualRadius(u.radius != null ? +u.radius : this.radius);
        if (this.unitPool.warmed) {
          actor = this.unitPool.acquire(metaU.rank, metaU.color, u.player, {
            escort: !!metaU.escort,
            radius: unitR,
          });
        } else {
          actor = factory(metaU.rank, metaU.color, u.player, {
            escort: !!metaU.escort,
            radius: unitR,
          });
          this.unitRoot.add(actor.root);
        }
        actor._vizKey = vizKey;
        actor.applyRadius?.(unitR);
        this._actors.set(id, actor);
        const spawn = this._worldPos(+u.x, +u.y);
        spawn.y = 0.02;
        actor.root.position.copy(spawn);
        actor.root.visible = false;
        actor.facePlayer(u.player, this.localPlayer);
      } else {
        const unitR = this.visualRadius(u.radius != null ? +u.radius : this.radius);
        if (Math.abs((actor.radius || 0) - unitR) > 1e-6) actor.applyRadius?.(unitR);
      }
      actor.serverHits = u.hits;
      actor.serverPower = u.power;
      actor.facePlayer(u.player, this.localPlayer);
      if (u.color === 'blue') actor.bluePhase = u.bluePhase ?? 0;
    }

    // Wall hits / medic home heals from this tick's exit events (match.gd / field_view).
    this._popupExits(removed || []);
  }

  /**
   * Bulk Δ on a player's wall meter (truce rebellion / saint heal) — no unit exit.
   * @param {number} wallPlayer 1 or 2
   * @param {number} delta signed damage change (negative = heal)
   */
  popupWallDelta(wallPlayer, delta) {
    if (Math.abs(delta) <= 0.05) return;
    const seat = wallPlayer === 2 ? 2 : 1;
    this._spawnFloat(this._homeX(seat), 0, Math.abs(delta), delta < 0);
  }

  render() {
    const dt = Math.min(this.clock.getDelta(), 0.05);
    this._tickPlayback(dt);
    this._tickRemoving(dt);
    this._tickClouds(dt);
    this._tickFloats(dt);
    this._tickGatePulses(dt);
    this._tickDecor(dt);
    for (const k of this._balconyKings) k.update(dt);
    this.renderer.render(this.scene, this.camera);
  }

  /* —— internals —— */

  visualRadius(serverRadius = this.radius) {
    return Math.max(Number(serverRadius) || 0.05, 0.005) * this.vizScale;
  }

  _unitScale() {
    // Full silhouette ≈ 2 * visualRadius * UNIT_DIAMS (see UnitActor)
    return (2 * this.visualRadius() * 5.5) / 32;
  }

  /** Server depth span in world metres. */
  _worldDepth() {
    return (this.maxX - this.minX) * this.vizScale;
  }

  /**
   * Server (x,y) → world. Same remap as Client/scripts/field_view.gd `_to_world`:
   * local home at z≈0, enemy at z≈length, lane = server y. No invented pads/weaves.
   * `vizScale` is a uniform presentation scale only (like camera zoom).
   */
  _homeX(player) {
    return player === 1 ? this.minX : this.maxX;
  }

  _worldPos(sx, sy) {
    const home = this.localPlayer === 1 ? this.minX : this.maxX;
    const enemy = this.localPlayer === 1 ? this.maxX : this.minX;
    const length = Math.abs(enemy - home);
    let along = 0;
    if (length > 1e-4) along = (sx - home) / (enemy - home);
    return new THREE.Vector3(sy * this.vizScale, 0.02, along * length * this.vizScale);
  }

  /** @param {object[]} removed */
  _popupExits(removed) {
    for (const ev of removed) {
      if (!ev || String(ev.reason || '') !== 'exit') continue;
      const amount = Number(ev.power) || 0;
      if (amount <= 0.05) continue;
      const heal = String(ev.color || '') === 'green';
      this._spawnFloat(+ev.x, +ev.y, amount, heal);
    }
  }

  /**
   * @param {number} sx server x
   * @param {number} sy server y
   * @param {number} amount
   * @param {boolean} heal
   */
  _spawnFloat(sx, sy, amount, heal) {
    if (amount <= 0.05) return;
    const text = floatText(amount);
    const canvas = document.createElement('canvas');
    canvas.width = 128;
    canvas.height = 64;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;
    ctx.clearRect(0, 0, canvas.width, canvas.height);
    ctx.font = 'bold 42px "Segoe UI", system-ui, sans-serif';
    ctx.textAlign = 'center';
    ctx.textBaseline = 'middle';
    ctx.lineWidth = 6;
    ctx.strokeStyle = 'rgba(10, 10, 14, 0.9)';
    ctx.fillStyle = heal ? '#61e07a' : '#f26b2e';
    ctx.strokeText(text, 64, 34);
    ctx.fillText(text, 64, 34);
    const tex = new THREE.CanvasTexture(canvas);
    tex.colorSpace = THREE.SRGBColorSpace;
    const mat = new THREE.SpriteMaterial({
      map: tex,
      transparent: true,
      depthTest: false,
      depthWrite: false,
    });
    const sprite = new THREE.Sprite(mat);
    const world = this._worldPos(sx, sy);
    const jitterX = (Math.random() - 0.5) * 0.36 * this.vizScale;
    const jitterZ = (Math.random() - 0.5) * 0.16 * this.vizScale;
    sprite.position.set(world.x + jitterX, 1.15, world.z + jitterZ);
    sprite.scale.set(2.2, 1.1, 1);
    this.fxRoot.add(sprite);
    this._floats.push({
      sprite,
      t: 0,
      life: 0.95,
      rise: 1.35,
      driftX: (Math.random() - 0.5) * 0.24 * this.vizScale,
    });
  }

  _tickFloats(dt) {
    for (let i = this._floats.length - 1; i >= 0; i--) {
      const f = this._floats[i];
      f.t += dt;
      const k = f.t / f.life;
      f.sprite.position.y += dt * (f.rise / f.life);
      f.sprite.position.x += dt * f.driftX;
      f.sprite.material.opacity = k < 0.3 ? 1 : Math.max(0, 1 - (k - 0.3) / 0.7);
      if (k >= 1) {
        this.fxRoot.remove(f.sprite);
        f.sprite.material.map?.dispose();
        f.sprite.material.dispose();
        this._floats.splice(i, 1);
      }
    }
  }

  _clearFloats() {
    for (const f of this._floats) {
      this.fxRoot.remove(f.sprite);
      f.sprite.material.map?.dispose();
      f.sprite.material.dispose();
    }
    this._floats = [];
  }

  _nearestGateY(y) {
    const gates = this.gateY?.length ? this.gateY : [-2, 0, 2];
    let best = gates[0];
    let bestD = Math.abs(y - best);
    for (const gy of gates) {
      const d = Math.abs(y - gy);
      if (d < bestD) {
        bestD = d;
        best = gy;
      }
    }
    return best;
  }

  _gateKey(gateX, gateY) {
    return `${Number(gateX).toFixed(3)}:${Number(gateY).toFixed(3)}`;
  }

  /**
   * Short flash at the releasing gate (Godot `_pulse_gate`).
   * @param {number} player
   * @param {number} y server lane
   */
  _pulseGate(player, y) {
    const seat = player === 2 ? 2 : 1;
    const gateX = this._homeX(seat);
    const gateY = this._nearestGateY(y);
    const key = this._gateKey(gateX, gateY);
    this._gatePulseGen.set(key, (this._gatePulseGen.get(key) || 0) + 1);
    const ours = seat === this.localPlayer;
    const color = ours ? 0xf0d090 : 0xa0a8c0;
    const mat = new THREE.MeshBasicMaterial({
      color,
      transparent: true,
      opacity: 0.9,
      depthWrite: false,
    });
    const mesh = new THREE.Mesh(new THREE.CylinderGeometry(0.22, 0.24, 0.08, 20), mat);
    const world = this._worldPos(gateX, gateY);
    mesh.position.set(world.x, 0.06, world.z);
    mesh.scale.set(1, 1, 1);
    this.fxRoot.add(mesh);
    this._gatePulses.push({ mesh, t: 0, life: 0.34, key });
  }

  _tickGatePulses(dt) {
    for (let i = this._gatePulses.length - 1; i >= 0; i--) {
      const p = this._gatePulses[i];
      p.t += dt;
      const k = Math.min(1, p.t / p.life);
      // Pop out quickly, then fade (Godot: scale 1.7 over 0.12s, alpha→0 over 0.34s).
      const grow = k < 0.35 ? 1 + (k / 0.35) * 0.7 : 1.7;
      p.mesh.scale.set(grow, 1 + k * 1.2, grow);
      p.mesh.material.opacity = 0.9 * (1 - k);
      if (k >= 1) {
        this.fxRoot.remove(p.mesh);
        p.mesh.geometry.dispose();
        p.mesh.material.dispose();
        this._gatePulses.splice(i, 1);
      }
    }
  }

  _clearGatePulses() {
    for (const p of this._gatePulses) {
      this.fxRoot.remove(p.mesh);
      p.mesh.geometry.dispose();
      p.mesh.material.dispose();
    }
    this._gatePulses = [];
  }

  _tickPlayback(dt) {
    if (this._latestT <= 0) return;
    // Derive playback time from wall clock — never accumulate dt / catch-up.
    // Accumulated clocks drifted under load and then hard-seeked (teleports).
    const now = performance.now() / 1000;
    this._playbackClock = Math.min(now - this._delay(), this._latestT);
    if (this._playbackClock < 0) this._playbackClock = 0;

    for (const [id, track] of [...this._tracks.entries()]) {
      const samples = track.samples;
      if (!samples.length) continue;
      const actor = this._actors.get(id);
      if (!actor) continue;

      const shown = this._playbackClock >= samples[0].t - 1e-4;
      actor.root.visible = shown;
      if (!shown) continue;

      const pos = this._sampleAt(samples, this._playbackClock);
      if (!pos) continue;
      const world = this._worldPos(pos.x, pos.y);
      world.y = 0.02;

      // Faithful sample playback — do not invent travel clamps that lag the server.
      let moving = false;
      if (track.lastWx != null) {
        const dist = Math.hypot(world.x - track.lastWx, world.z - track.lastWz);
        moving = dist > 0.0004;
      }
      track.lastWx = world.x;
      track.lastWz = world.z;
      actor.root.position.copy(world);

      const pace = Math.max(this._fieldSpeed, 0.01);
      actor.setMoving(moving);
      actor.setSpeed(moving ? Math.min(2.2, 0.6 + pace * 2) : 0);

      if (track.dying && this._playbackClock >= track.dieT) {
        if (track.reason === 'collision') {
          this._spawnCloud(world);
          actor.flashHit(0xff6644);
        }
        this._removing.set(id, {
          actor,
          to: world,
          t: 0,
          reason: track.reason,
          dur: track.reason === 'collision' ? 0.28 : 0.45,
        });
        this._actors.delete(id);
        this._tracks.delete(id);
        continue;
      }

      actor.update(dt);
    }
  }

  _clearBalconyKings() {
    for (const k of this._balconyKings) {
      this.kingRoot.remove(k.root);
      k.dispose?.();
    }
    this._balconyKings = [];
  }

  _tickRemoving(dt) {
    for (const [id, r] of [...this._removing.entries()]) {
      r.t += dt;
      const k = Math.min(1, r.t / r.dur);
      r.actor.root.position.lerp(r.to, 0.35);
      const base = r.actor.modelRoot?.scale?.x || this._unitScale();
      if (r.actor.modelRoot) r.actor.modelRoot.scale.setScalar(base * (1 - k * 0.85));
      r.actor.update(dt);
      if (k >= 1) {
        // Restore silhouette scale, then park back in the pool.
        r.actor.applyRadius?.(r.actor.radius);
        this.unitPool.release(r.actor);
        this._removing.delete(id);
      }
    }
  }

  _spawnCloud(pos) {
    const geo = new THREE.SphereGeometry(0.22, 10, 8);
    const mat = new THREE.MeshBasicMaterial({
      color: 0xf5e6c8,
      transparent: true,
      opacity: 0.85,
    });
    const mesh = new THREE.Mesh(geo, mat);
    mesh.position.copy(pos);
    mesh.position.y = 0.25;
    this.fxRoot.add(mesh);
    this._clouds.push({ mesh, t: 0, life: 0.55 });
  }

  _tickClouds(dt) {
    for (let i = this._clouds.length - 1; i >= 0; i--) {
      const c = this._clouds[i];
      c.t += dt;
      const k = c.t / c.life;
      c.mesh.scale.setScalar(1 + k * 1.8);
      c.mesh.material.opacity = 0.85 * (1 - k);
      c.mesh.position.y += dt * 0.4;
      if (k >= 1) {
        this.fxRoot.remove(c.mesh);
        c.mesh.geometry.dispose();
        c.mesh.material.dispose();
        this._clouds.splice(i, 1);
      }
    }
  }

  _tickDecor(dt) {
    for (const d of this._decorSpin) {
      d.rot.y += dt * d.speed;
    }
  }

  _buildLights() {
    const hemi = new THREE.HemisphereLight(0xb8e0ff, 0x6a9a40, 0.85);
    this.scene.add(hemi);

    const sun = new THREE.DirectionalLight(0xfff0d0, 1.35);
    sun.position.set(8, 18, 6);
    sun.castShadow = true;
    sun.shadow.mapSize.set(2048, 2048);
    sun.shadow.camera.near = 1;
    sun.shadow.camera.far = 50;
    sun.shadow.camera.left = -14;
    sun.shadow.camera.right = 14;
    sun.shadow.camera.top = 16;
    sun.shadow.camera.bottom = -8;
    sun.shadow.bias = -0.0008;
    this.scene.add(sun);
    this.sun = sun;

    const fill = new THREE.DirectionalLight(0x88aaff, 0.25);
    fill.position.set(-6, 6, -4);
    this.scene.add(fill);
  }

  _buildSky() {
    const skyGeo = new THREE.SphereGeometry(80, 24, 16);
    const skyMat = new THREE.ShaderMaterial({
      side: THREE.BackSide,
      depthWrite: false,
      uniforms: {
        topColor: { value: new THREE.Color(0x4aa8e8) },
        botColor: { value: new THREE.Color(0xd2ecff) },
      },
      vertexShader: `
        varying vec3 vW;
        void main() {
          vec4 w = modelMatrix * vec4(position, 1.0);
          vW = w.xyz;
          gl_Position = projectionMatrix * viewMatrix * w;
        }
      `,
      fragmentShader: `
        uniform vec3 topColor;
        uniform vec3 botColor;
        varying vec3 vW;
        void main() {
          float h = normalize(vW).y;
          float t = smoothstep(-0.2, 0.7, h);
          gl_FragColor = vec4(mix(botColor, topColor, t), 1.0);
        }
      `,
    });
    this.scene.add(new THREE.Mesh(skyGeo, skyMat));
  }

  _clearField() {
    this._clearBalconyKings();
    while (this.fieldRoot.children.length) {
      const c = this.fieldRoot.children.pop();
      c.traverse((o) => {
        if (o.geometry) o.geometry.dispose();
        if (o.material) {
          if (Array.isArray(o.material)) o.material.forEach((m) => m.dispose());
          else o.material.dispose();
        }
      });
    }
    this._decorSpin = [];
  }

  _rebuildTerrain() {
    this._clearField();
    const depth = this._worldDepth();
    const width = (this.maxY - this.minY) * this.vizScale;

    this._addGroundMass(depth, width);
    this._addMountains(depth, width);
    this._addLaneRoads(depth);

    // Walls / castles with balcony kings
    this._addCastle(0, true, depth);
    this._addCastle(depth, false, depth);

    // Gates / torches on server gateY lanes (same remap as units — no invented weave)
    for (const gy of this.gateY) {
      const lane = gy * this.vizScale;
      this._addGate(lane, 0.4 * this.vizScale, true);
      this._addGate(lane, depth - 0.4 * this.vizScale, false);
      this._addTorch(lane - 0.85 * this.vizScale, 0.7 * this.vizScale);
      this._addTorch(lane + 0.85 * this.vizScale, 0.7 * this.vizScale);
      this._addTorch(lane - 0.85 * this.vizScale, depth - 0.7 * this.vizScale);
      this._addTorch(lane + 0.85 * this.vizScale, depth - 0.7 * this.vizScale);
    }

    this._addRockScatter(depth, width);
  }

  /** Place one axis-aligned voxel block (world coords, y = center). */
  _vox(x, y, z, sx, sy, sz, mat, { cast = true, receive = true } = {}) {
    const m = new THREE.Mesh(new THREE.BoxGeometry(sx, sy, sz), mat);
    m.position.set(x, y, z);
    m.castShadow = cast;
    m.receiveShadow = receive;
    this.fieldRoot.add(m);
    return m;
  }

  /** Thick voxel earth plateau — courtyard cut into a blocky cliff shelf. */
  _addGroundMass(depth, width) {
    const topGrass = new THREE.MeshLambertMaterial({ color: 0x4a8c36 });
    const grassDark = new THREE.MeshLambertMaterial({ color: 0x3a7428 });
    const midDirt = new THREE.MeshLambertMaterial({ color: 0x8a5a32 });
    const dirtDark = new THREE.MeshLambertMaterial({ color: 0x6e4624 });
    const deepRock = new THREE.MeshLambertMaterial({ color: 0x4a4038 });
    const sandYard = new THREE.MeshLambertMaterial({ color: 0x9a6e3e });
    const sandLite = new THREE.MeshLambertMaterial({ color: 0xb8864a });

    // Finer tiles so the fixed 12-unit yard reads as large as Client (not 14 mega-blocks).
    const cell = 0.28;
    const halfW = (width + 2.2) * 0.5;
    const z0 = -0.4;
    const z1 = depth + 0.4;

    // Voxel dirt courtyard tiles
    for (let x = -halfW; x < halfW - 0.01; x += cell) {
      for (let z = z0; z < z1 - 0.01; z += cell) {
        const cx = x + cell * 0.5;
        const cz = z + cell * 0.5;
        const checker = (Math.floor(x / cell) + Math.floor(z / cell)) & 1;
        this._vox(cx, 0.04, cz, cell * 0.98, 0.1, cell * 0.98, checker ? sandYard : sandLite, {
          cast: false,
        });
      }
    }

    // Grass rim as voxel ring around yard
    const rimHalf = (width + 7) * 0.5;
    for (let x = -rimHalf; x < rimHalf - 0.01; x += cell) {
      for (let z = -2.2; z < depth + 2.4; z += cell) {
        const inYard = Math.abs(x) < halfW && z > z0 && z < z1;
        if (inYard) continue;
        const cx = x + cell * 0.5;
        const cz = z + cell * 0.5;
        const checker = (Math.floor(x / cell) + Math.floor(z / cell)) & 1;
        this._vox(cx, -0.02, cz, cell * 0.98, 0.16, cell * 0.98, checker ? topGrass : grassDark, {
          cast: false,
        });
      }
    }

    // Cliff faces: stacked dirt/rock voxels on sides
    for (const side of [-1, 1]) {
      for (let step = 0; step < 5; step++) {
        const layers = 3 + step;
        for (let L = 0; L < layers; L++) {
          const sx = 1.1 + (step % 2) * 0.35;
          const sz = depth + 1.5 - step * 0.35;
          this._vox(
            side * (width * 0.5 + 1.1 + step * 1.15),
            -0.35 - L * 0.55,
            depth / 2,
            sx,
            0.5,
            sz,
            L % 2 === 0 ? midDirt : deepRock,
          );
        }
      }
    }

    // Near cliff under camera — chunky earth steps
    for (let row = 0; row < 4; row++) {
      for (let col = -6; col <= 6; col++) {
        const h = 1.2 + row * 0.85 + ((col + row) & 1) * 0.25;
        this._vox(
          col * 1.15,
          -h * 0.5 - 0.1,
          -1.4 - row * 1.15,
          1.05,
          h,
          1.05,
          row % 2 === 0 ? midDirt : dirtDark,
        );
        if (row === 0) {
          this._vox(col * 1.15, 0.02, -1.4, 1.05, 0.14, 1.05, topGrass, { cast: false });
        }
      }
    }

    // Deep bedrock shelf (coarse voxels)
    for (let x = -8; x <= 8; x += 2) {
      for (let z = -3; z <= depth + 4; z += 2) {
        this._vox(x, -3.4, z, 1.9, 1.6, 1.9, deepRock, { cast: false });
      }
    }
  }

  /** Side ridges as stacked rock voxels (not smooth mega-boxes / cones). */
  _addMountains(depth, width) {
    const rock = new THREE.MeshLambertMaterial({ color: 0x6e727c });
    const rockDark = new THREE.MeshLambertMaterial({ color: 0x4c5058 });
    const rockLite = new THREE.MeshLambertMaterial({ color: 0x8a8e96 });
    const moss = new THREE.MeshLambertMaterial({ color: 0x4a6a38 });
    const snow = new THREE.MeshLambertMaterial({ color: 0xeef2f6 });

    const pile = (ox, oz, cols, rows, baseH, mats) => {
      for (let ix = 0; ix < cols; ix++) {
        for (let iz = 0; iz < rows; iz++) {
          const edge = ix === 0 || iz === 0 || ix === cols - 1 || iz === rows - 1;
          const hBlocks = Math.max(
            1,
            Math.round(baseH - (edge ? 1 : 0) - ((ix + iz) % 3 === 0 ? 1 : 0)),
          );
          for (let iy = 0; iy < hBlocks; iy++) {
            const mat =
              iy === hBlocks - 1 && hBlocks >= 4
                ? snow
                : iy === 0 && !edge
                  ? moss
                  : mats[(ix + iz + iy) % mats.length];
            this._vox(
              ox + (ix - (cols - 1) * 0.5) * 0.95,
              0.35 + iy * 0.9,
              oz + (iz - (rows - 1) * 0.5) * 0.95,
              0.9,
              0.88,
              0.9,
              mat,
            );
          }
        }
      }
    };

    const mats = [rock, rockDark, rockLite];
    for (const side of [-1, 1]) {
      const baseX = side * (width * 0.5 + 5.2);
      pile(baseX, depth * 0.3, 4, 5, 4, mats);
      pile(baseX + side * 1.4, depth * 0.65, 3, 4, 5, mats);
      pile(baseX + side * 0.5, depth * 0.12, 3, 3, 3, mats);
    }

    pile(0, depth + 5.2, 8, 3, 4, mats);
    pile(-4.2, depth + 6.0, 4, 3, 5, mats);
    pile(4.5, depth + 5.8, 4, 3, 4, mats);

    pile(-7.2, -3.0, 4, 3, 3, mats);
    pile(7.2, -2.8, 4, 3, 3, mats);
  }

  /**
   * Straight voxel lanes on server gateY (matches Client field_view roads).
   * No client-invented sine weave — units and roads share the same remap.
   */
  _addLaneRoads(depth) {
    const sand = new THREE.MeshLambertMaterial({ color: 0xe8c078 });
    const sandMid = new THREE.MeshLambertMaterial({ color: 0xd4a85a });
    const curb = new THREE.MeshLambertMaterial({ color: 0x8a6a38 });

    const cell = 0.28;
    const halfW = 0.55;

    for (const gy of this.gateY) {
      const xC = gy * this.vizScale;
      const occupied = new Set();
      for (let z = 0; z <= depth + 0.01; z += cell * 0.85) {
        for (let dx = -halfW; dx <= halfW + 0.001; dx += cell) {
          const wx = xC + dx;
          const ix = Math.round(wx / cell);
          const iz = Math.round(z / cell);
          const key = `${ix},${iz}`;
          if (occupied.has(key)) continue;
          occupied.add(key);
          const edge = Math.abs(dx) > halfW - cell * 0.6;
          const mat = edge ? curb : (ix + iz) & 1 ? sand : sandMid;
          this._vox(ix * cell, 0.085, iz * cell, cell * 0.96, 0.06, cell * 0.96, mat, {
            cast: false,
          });
        }
      }
    }
  }

  _addRockScatter(depth, width) {
    // Sparse gray boulders only — no green cubes that read as trees
    const rock = new THREE.MeshLambertMaterial({ color: 0x7a7e88 });
    const rockDark = new THREE.MeshLambertMaterial({ color: 0x555860 });
    const spots = [
      [-3.5, 2.8],
      [-3.7, 8.5],
      [3.6, 4.0],
      [3.4, 9.0],
    ];
    for (let i = 0; i < spots.length; i++) {
      const [x, z] = spots[i];
      if (z < 1 || z > depth - 1) continue;
      const s = 0.35 + (i % 2) * 0.15;
      const boulder = new THREE.Mesh(
        new THREE.BoxGeometry(s, s * 0.65, s * 0.85),
        i % 2 === 0 ? rock : rockDark,
      );
      boulder.position.set(x, s * 0.28, z);
      boulder.rotation.set(0.08, i * 0.9, 0.04);
      boulder.castShadow = true;
      this.fieldRoot.add(boulder);
    }
    void width;
  }

  _addCastle(z, isHome, depth) {
    void depth;
    const stone = new THREE.MeshLambertMaterial({
      color: isHome ? 0xc4c0b4 : 0x8a94a8,
    });
    const dark = new THREE.MeshLambertMaterial({
      color: isHome ? 0x8e8a7e : 0x6a7488,
    });
    const roof = new THREE.MeshLambertMaterial({
      color: isHome ? 0xc45a28 : 0x3a58b0,
    });
    const wood = new THREE.MeshLambertMaterial({ color: 0x7a5230 });
    const woodDark = new THREE.MeshLambertMaterial({ color: 0x5a3818 });

    // +Z from home wall into the yard; −Z from enemy wall into the yard
    const toField = isHome ? 1 : -1;

    // Full left–right barrier: past sand and grass into the mountain shoulders so
    // perspective never makes the wall look like a walk-around gatehouse.
    const yardW = (this.maxY - this.minY) * this.vizScale;
    const wallW = yardW + 14;
    const wallDeep = (isHome ? 0.85 : 0.55) * this.vizScale;
    const wallH = (isHome ? 1.45 : 1.55) * this.vizScale;
    const wall = new THREE.Mesh(new THREE.BoxGeometry(wallW, wallH, wallDeep), stone);
    wall.position.set(0, wallH * 0.5, z);
    wall.castShadow = true;
    wall.receiveShadow = true;
    this.fieldRoot.add(wall);

    // Field-face stone trim
    this._vox(0, wallH * 0.45, z + toField * (wallDeep * 0.42), wallW - 0.4, wallH * 0.85, 0.2, dark);

    // Gate holes on field face
    for (const gy of this.gateY) {
      const arch = new THREE.Mesh(
        new THREE.BoxGeometry(0.85 * this.vizScale, 0.95 * this.vizScale, 0.45 * this.vizScale),
        new THREE.MeshLambertMaterial({ color: 0x141010 }),
      );
      arch.position.set(
        gy * this.vizScale,
        0.48 * this.vizScale,
        z + toField * 0.18 * this.vizScale,
      );
      this.fieldRoot.add(arch);
    }

    // Merlons along the full wall top (gap in center for the balcony seat)
    const merlonPitch = 1.05;
    const merlonHalf = Math.floor((wallW * 0.5 - 0.8) / merlonPitch);
    for (let i = -merlonHalf; i <= merlonHalf; i++) {
      if (Math.abs(i) <= 1) continue;
      const merlon = new THREE.Mesh(
        new THREE.BoxGeometry(0.5, 0.38, wallDeep * 0.75),
        dark,
      );
      merlon.position.set(i * merlonPitch, wallH + 0.16, z);
      merlon.castShadow = true;
      this.fieldRoot.add(merlon);
    }

    // End towers flush with wall ends
    const towerX = wallW * 0.5 - 0.15;
    for (const tx of [-towerX, towerX]) {
      const tower = new THREE.Mesh(new THREE.BoxGeometry(1.05, wallH + 0.85, 1.05), stone);
      tower.position.set(tx, (wallH + 0.85) * 0.5, z);
      tower.castShadow = true;
      this.fieldRoot.add(tower);
      this._vox(tx, wallH + 0.7, z, 0.95, 0.28, 0.95, roof);
      this._vox(tx, wallH + 0.9, z, 0.7, 0.24, 0.7, roof);
      this._vox(tx, wallH + 1.05, z, 0.4, 0.22, 0.4, roof);
    }

    // Camera BEHIND home wall. Balcony on wall TOP, overhang INTO the field.
    const balconyZ = z + toField * (wallDeep * 0.35 + 0.55);
    const balconyY = wallH + 0.06;
    const balcony = new THREE.Mesh(new THREE.BoxGeometry(2.6, 0.2, 1.35), wood);
    balcony.position.set(0, balconyY, balconyZ);
    balcony.castShadow = true;
    balcony.receiveShadow = true;
    this.fieldRoot.add(balcony);

    for (const sx of [-0.85, 0, 0.85]) {
      this._vox(
        sx,
        wallH - 0.22,
        z + toField * (wallDeep * 0.4),
        0.32,
        0.45,
        wallDeep * 0.5,
        stone,
      );
    }
    this._vox(0, balconyY, z + toField * 0.1, 2.4, 0.18, wallDeep * 0.8, woodDark);

    this._vox(0, balconyY + 0.24, balconyZ + toField * 0.58, 2.4, 0.26, 0.12, dark);
    for (const sx of [-1.2, 1.2]) {
      this._vox(sx, balconyY + 0.26, balconyZ, 0.12, 0.3, 1.15, dark, { cast: false });
    }

    this._placeBalconyKing(isHome, balconyZ - toField * 0.1, balconyY + 0.1);
  }

  _placeBalconyKing(isHome, balconyZ, seatY) {
    const color = isHome ? 'red' : 'blue';
    try {
      const king = new UnitActor('throne', color, isHome ? 1 : 2, {
        seated: true,
        radius: this.visualRadius(),
      });
      king.setMoving(false);
      king.root.position.set(0, seatY, balconyZ);
      king.root.rotation.y = isHome ? 0 : Math.PI;
      this.kingRoot.add(king.root);
      this._balconyKings.push(king);
    } catch (err) {
      console.error('balcony king failed', err);
      const fallback = new THREE.Mesh(
        new THREE.BoxGeometry(0.45, 0.7, 0.45),
        new THREE.MeshBasicMaterial({ color: isHome ? 0xff2244 : 0x4488ff }),
      );
      fallback.position.set(0, seatY + 0.35, balconyZ);
      this.kingRoot.add(fallback);
    }
  }

  _addGate(y, z, isHome) {
    const wood = new THREE.MeshLambertMaterial({ color: 0x8a5a28 });
    const dark = new THREE.MeshLambertMaterial({ color: 0x5a3818 });
    const postL = new THREE.Mesh(new THREE.BoxGeometry(0.18, 0.95, 0.18), wood);
    const postR = postL.clone();
    postL.position.set(y - 0.55, 0.48, z);
    postR.position.set(y + 0.55, 0.48, z);
    const beam = new THREE.Mesh(new THREE.BoxGeometry(1.3, 0.16, 0.2), dark);
    beam.position.set(y, 0.95, z);
    postL.castShadow = postR.castShadow = beam.castShadow = true;
    this.fieldRoot.add(postL, postR, beam);

    // Voxel gate pad
    const padMat = new THREE.MeshLambertMaterial({
      color: isHome ? 0xf0d090 : 0xa0a8c0,
    });
    this._vox(y, 0.05, z + (isHome ? 0.35 : -0.35), 0.55, 0.08, 0.55, padMat, {
      cast: false,
    });
  }

  _addTorch(x, z) {
    const pole = new THREE.Mesh(
      new THREE.BoxGeometry(0.08, 0.7, 0.08),
      new THREE.MeshLambertMaterial({ color: 0x5a3a18 }),
    );
    pole.position.set(x, 0.35, z);
    const flameMat = new THREE.MeshBasicMaterial({ color: 0xffaa33 });
    const flame = new THREE.Mesh(new THREE.BoxGeometry(0.14, 0.2, 0.14), flameMat);
    flame.position.set(x, 0.82, z);
    const tip = new THREE.Mesh(new THREE.BoxGeometry(0.08, 0.12, 0.08), flameMat);
    tip.position.set(x, 0.96, z);
    this.fieldRoot.add(pole, flame, tip);
    this._decorSpin.push({ rot: flame.rotation, speed: 2.5 });
  }

  _fitCamera() {
    const depth = this._worldDepth();
    const midZ = depth * 0.5;
    // Pull back enough that the stretched 18.6-deep yard fills the frame
    // like Client's 12-unit court — not a cropped balcony selfie.
    this.camera.fov = 44;
    this.camera.position.set(0, 9.2, -7.4);
    this.camera.lookAt(0, 0.55, depth * 0.55);
    this.camera.updateProjectionMatrix();
    if (this.sun) {
      this.sun.target.position.set(0, 0, midZ);
      this.scene.add(this.sun.target);
    }
  }
}

/** @param {number} amount */
function floatText(amount) {
  const n = Number(amount) || 0;
  return Math.abs(n - Math.round(n)) < 0.05 ? String(Math.round(n)) : n.toFixed(1);
}
