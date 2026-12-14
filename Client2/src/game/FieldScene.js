import * as THREE from 'three';
import { UnitActor } from '../voxels/UnitActor.js';

/**
 * Clash-of-Clans-ish voxel battlefield.
 * Server field: x = march depth (0..12), y = lane (-3..3).
 * World: X = lane (server y), Z = depth from home→enemy, Y = up.
 * Local seat always near camera (home at -Z side visually via remapping).
 */
export class FieldScene {
  constructor(canvas) {
    this.canvas = canvas;
    this.minX = 0;
    this.maxX = 12;
    this.minY = -3;
    this.maxY = 3;
    this.radius = 0.05;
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
    this.scene.fog = new THREE.Fog(0x9ad4f0, 32, 60);

    this.camera = new THREE.PerspectiveCamera(38, 1, 0.1, 120);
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
    this._decorSpin = [];
    /** @type {UnitActor[]} */
    this._balconyKings = [];
    this._terrainReady = false;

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
    for (const a of this._actors.values()) a.dispose?.();
    this._actors.clear();
    this._clearBalconyKings();
    this.renderer.dispose();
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

    this.minX = next.minX;
    this.maxX = next.maxX;
    this.minY = next.minY;
    this.maxY = next.maxY;
    this.radius = next.radius;
    this.stepMs = next.stepMs;
    this.gateY = next.gateY;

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
      this.unitRoot.remove(a.root);
      a.dispose?.();
    }
    this._actors.clear();
    for (const r of this._removing.values()) {
      this.unitRoot.remove(r.actor.root);
      r.actor.dispose?.();
    }
    this._removing.clear();
    for (const c of this._clouds) {
      this.fxRoot.remove(c.mesh);
      c.mesh.geometry.dispose();
      c.mesh.material.dispose();
    }
    this._clouds = [];
  }

  /**
   * @param {object[]} units snapshot units
   * @param {object[]} removed removal events
   * @param {(unit:object)=>{rank:string,color:string,escort?:boolean}} resolve
   * @param {(rank:string,color:string,player:number,opts?:object)=>import('../voxels/UnitActor.js').UnitActor} factory
   */
  syncUnits(units, removed, resolve, factory) {
    const live = new Set();
    for (const u of units || []) {
      live.add(u.id);
      let actor = this._actors.get(u.id);
      const meta = resolve(u);
      const vizKey = `${meta.rank}:${meta.escort ? 'e' : 'c'}:${meta.color}`;
      if (actor && actor._vizKey !== vizKey) {
        this.unitRoot.remove(actor.root);
        actor.dispose?.();
        this._actors.delete(u.id);
        actor = null;
      }
      if (!actor) {
        actor = factory(meta.rank, meta.color, u.player, { escort: !!meta.escort });
        actor._vizKey = vizKey;
        // UnitActor applies its own world scale
        this.unitRoot.add(actor.root);
        this._actors.set(u.id, actor);
        const spawn = this._worldPos(u.x, u.y);
        spawn.y = 0.02;
        actor.root.position.copy(spawn);
        actor.facePlayer(u.player, this.localPlayer);
      }
      const pos = this._worldPos(u.x, u.y);
      pos.y = 0.02;
      actor.target = pos;
      actor.serverHits = u.hits;
      actor.serverPower = u.power;
      actor.setMoving(true);
      actor.setSpeed(1.2);
      actor.facePlayer(u.player, this.localPlayer);
      if (u.color === 'blue') actor.bluePhase = u.bluePhase ?? 0;
    }

    for (const ev of removed || []) {
      if (ev.reason === 'blink') {
        const actor = this._actors.get(ev.id);
        if (actor) {
          actor.root.position.copy(this._worldPos(ev.x, ev.y));
          actor.flashHit(0x88ccff);
        }
        continue;
      }
      let actor = this._actors.get(ev.id);
      if (!actor) continue;
      this._actors.delete(ev.id);
      const to = this._worldPos(ev.x, ev.y);
      this._removing.set(ev.id, {
        actor,
        to,
        t: 0,
        reason: ev.reason,
        dur: ev.reason === 'collision' ? 0.28 : 0.45,
      });
      if (ev.reason === 'collision') {
        this._spawnCloud(to);
        actor.flashHit(0xff6644);
      }
    }

    for (const [id, actor] of [...this._actors.entries()]) {
      if (!live.has(id)) {
        this.unitRoot.remove(actor.root);
        actor.dispose?.();
        this._actors.delete(id);
      }
    }
  }

  render() {
    const dt = Math.min(this.clock.getDelta(), 0.05);
    this._tickActors(dt);
    this._tickRemoving(dt);
    this._tickClouds(dt);
    this._tickDecor(dt);
    for (const k of this._balconyKings) k.update(dt);
    this.renderer.render(this.scene, this.camera);
  }

  /* —— internals —— */

  _unitScale() {
    // Model is ~56 voxels tall; collision diameter ~0.1 world → aim ~0.55 tall
    return 0.011;
  }

  _guessRank(u) {
    if (u.hits >= 3) return 'ace';
    if (u.power >= 2.5) return 'ace';
    if (u.blinkReady) return 'jack';
    return '8';
  }

  /** Visual road weave — same formula for ribbons and unit placement. */
  _roadOffset(z) {
    return (
      Math.sin(z * 0.42) * 0.62 +
      Math.sin(z * 0.95 + 1.1) * 0.28 +
      Math.sin(z * 1.7 + 0.4) * 0.12
    );
  }

  _worldPos(sx, sy) {
    // Remap so local home is near camera (negative Z).
    const span = this.maxX - this.minX;
    let depth = this.localPlayer === 1 ? sx - this.minX : this.maxX - sx;
    // Keep marchers out of the curtain-wall meshes at both ends
    depth = Math.min(Math.max(depth, 0.55), span - 0.55);
    const lane = sy + this._roadOffset(depth);
    return new THREE.Vector3(lane, 0.02, depth);
  }

  _tickActors(dt) {
    for (const actor of this._actors.values()) {
      if (actor.target) {
        const p = actor.root.position;
        p.lerp(actor.target, 1 - Math.exp(-10 * dt));
        p.y = 0.02;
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
      const base = r.actor.root.scale.x || 0.012;
      r.actor.root.scale.setScalar(base * (1 - k * 0.85));
      r.actor.update(dt);
      if (k >= 1) {
        this.unitRoot.remove(r.actor.root);
        r.actor.dispose?.();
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
    const depth = this.maxX - this.minX;
    const width = this.maxY - this.minY;

    this._addGroundMass(depth, width);
    this._addMountains(depth, width);
    this._addWindingRoads(depth);

    // Walls / castles with balcony kings
    this._addCastle(0, true, depth);
    this._addCastle(depth, false, depth);

    // Gate arches follow road ends
    for (const gy of this.gateY) {
      const x0 = gy + this._roadOffset(0.25);
      const x1 = gy + this._roadOffset(depth - 0.25);
      this._addGate(x0, 0.25, true);
      this._addGate(x1, depth - 0.25, false);
    }

    // Torches near gates
    for (const gy of this.gateY) {
      const x0 = gy + this._roadOffset(0.55);
      const x1 = gy + this._roadOffset(depth - 0.55);
      this._addTorch(x0 - 0.85, 0.55);
      this._addTorch(x0 + 0.85, 0.55);
      this._addTorch(x1 - 0.85, depth - 0.55);
      this._addTorch(x1 + 0.85, depth - 0.55);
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

    const cell = 0.55;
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
   * Flat winding sandy roads as axis-aligned voxel tiles.
   * No TubeGeometry, no long rotated ribbons (those still read as tunnels).
   * Centerline matches `_roadOffset` / `_worldPos`.
   */
  _addWindingRoads(depth) {
    const sand = new THREE.MeshLambertMaterial({ color: 0xe8c078 });
    const sandMid = new THREE.MeshLambertMaterial({ color: 0xd4a85a });
    const grit = new THREE.MeshLambertMaterial({ color: 0xc49848 });
    const curb = new THREE.MeshLambertMaterial({ color: 0x8a6a38 });

    const cell = 0.28;
    const halfW = 0.55; // ~4 cells across

    for (let li = 0; li < this.gateY.length; li++) {
      const gy = this.gateY[li];
      const occupied = new Set();

      for (let z = 0; z <= depth + 0.01; z += cell * 0.85) {
        const xC = gy + this._roadOffset(z);
        for (let dx = -halfW; dx <= halfW + 0.001; dx += cell) {
          const wx = xC + dx;
          const ix = Math.round(wx / cell);
          const iz = Math.round(z / cell);
          const key = `${ix},${iz}`;
          if (occupied.has(key)) continue;
          occupied.add(key);

          const cx = ix * cell;
          const cz = iz * cell;
          const edge = Math.abs(dx) > halfW - cell * 0.6;
          const mat = edge ? curb : (ix + iz) & 1 ? sand : sandMid;
          // Flush with courtyard — thin flat tile, never a raised tube
          this._vox(cx, 0.085, cz, cell * 0.96, 0.06, cell * 0.96, mat, {
            cast: false,
          });
        }

        // Sparse grit speckles on the bed
        if ((Math.round(z / cell) + li) % 5 === 0) {
          this._vox(
            xC + (((Math.round(z / cell) & 1) * 2) - 1) * 0.18,
            0.1,
            z,
            cell * 0.7,
            0.04,
            cell * 0.7,
            grit,
            { cast: false },
          );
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

    // Thick battlement — king sits ON this mass, not on a slab in front of it
    const wallDeep = isHome ? 1.8 : 1.1;
    const wallH = isHome ? 2.35 : 1.9;
    const wall = new THREE.Mesh(new THREE.BoxGeometry(8.6, wallH, wallDeep), stone);
    wall.position.set(0, wallH * 0.5, z);
    wall.castShadow = true;
    wall.receiveShadow = true;
    this.fieldRoot.add(wall);

    // Field-face stone trim
    this._vox(0, wallH * 0.45, z + toField * (wallDeep * 0.42), 8.2, wallH * 0.85, 0.28, dark);

    // Gate holes on field face
    const wallRoadZ = isHome ? 0.4 : this.maxX - this.minX - 0.4;
    for (const gy of this.gateY) {
      const arch = new THREE.Mesh(
        new THREE.BoxGeometry(1.1, 1.25, 0.6),
        new THREE.MeshLambertMaterial({ color: 0x141010 }),
      );
      arch.position.set(gy + this._roadOffset(wallRoadZ), 0.62, z + toField * 0.2);
      this.fieldRoot.add(arch);
    }

    // Merlons along top (gap in center for the balcony seat)
    for (let i = -3; i <= 3; i++) {
      if (Math.abs(i) <= 1) continue;
      const merlon = new THREE.Mesh(
        new THREE.BoxGeometry(0.65, 0.5, wallDeep * 0.75),
        dark,
      );
      merlon.position.set(i * 1.2, wallH + 0.2, z);
      merlon.castShadow = true;
      this.fieldRoot.add(merlon);
    }

    // Corner towers
    for (const tx of [-4.0, 4.0]) {
      const tower = new THREE.Mesh(new THREE.BoxGeometry(1.35, wallH + 1.1, 1.35), stone);
      tower.position.set(tx, (wallH + 1.1) * 0.5, z);
      tower.castShadow = true;
      this.fieldRoot.add(tower);
      this._vox(tx, wallH + 0.95, z, 1.2, 0.35, 1.2, roof);
      this._vox(tx, wallH + 1.2, z, 0.85, 0.3, 0.85, roof);
      this._vox(tx, wallH + 1.4, z, 0.45, 0.28, 0.45, roof);
    }

    /**
     * REFERENCE composition:
     * Camera BEHIND home wall. Balcony on wall TOP, clear overhang INTO the field.
     * Twin banners flank the king and must stay in the over-shoulder frame.
     */
    const balconyZ = z + toField * (wallDeep * 0.35 + 0.95);
    const balconyY = wallH + 0.08;
    const balcony = new THREE.Mesh(new THREE.BoxGeometry(3.6, 0.28, 2.0), wood);
    balcony.position.set(0, balconyY, balconyZ);
    balcony.castShadow = true;
    balcony.receiveShadow = true;
    this.fieldRoot.add(balcony);

    // Stone braces under the overhang so it reads as built into the wall
    for (const sx of [-1.2, 0, 1.2]) {
      this._vox(
        sx,
        wallH - 0.35,
        z + toField * (wallDeep * 0.45),
        0.45,
        0.7,
        wallDeep * 0.55,
        stone,
      );
    }
    // Deck continues back into the wall top
    this._vox(0, balconyY, z + toField * 0.15, 3.4, 0.24, wallDeep * 0.85, woodDark);

    // Front + side rails
    this._vox(0, balconyY + 0.32, balconyZ + toField * 0.9, 3.4, 0.34, 0.14, dark);
    for (const sx of [-1.65, 1.65]) {
      this._vox(sx, balconyY + 0.36, balconyZ, 0.14, 0.42, 1.7, dark, { cast: false });
    }

    // Twin banners: poles UP beside the king, cloth hanging toward the field
    // (old banners hung under the deck and were hidden behind the wall).
    const bannerMat = new THREE.MeshLambertMaterial({
      color: isHome ? 0xd6453a : 0x3a6fd6,
    });
    const gold = new THREE.MeshLambertMaterial({ color: 0xe8c050 });
    for (const bx of [-1.75, 1.75]) {
      // Slightly toward camera from the king so cloth clears his silhouette
      const hangZ = balconyZ - toField * 0.15;
      const pole = new THREE.Mesh(new THREE.BoxGeometry(0.12, 1.9, 0.12), woodDark);
      pole.position.set(bx, balconyY + 1.1, hangZ);
      const flag = new THREE.Mesh(new THREE.BoxGeometry(0.85, 1.25, 0.1), bannerMat);
      flag.position.set(bx + (bx < 0 ? -0.35 : 0.35), balconyY + 0.65, hangZ);
      const emblem = new THREE.Mesh(new THREE.BoxGeometry(0.32, 0.32, 0.12), gold);
      emblem.position.set(bx + (bx < 0 ? -0.35 : 0.35), balconyY + 0.65, hangZ + toField * 0.08);
      this.fieldRoot.add(pole, flag, emblem);
      this._decorSpin.push({ rot: flag.rotation, speed: isHome ? 0.3 : -0.26 });
    }

    // Side wall banner
    const sidePole = new THREE.Mesh(new THREE.BoxGeometry(0.1, 1.6, 0.1), woodDark);
    sidePole.position.set(isHome ? -3.15 : 3.15, wallH * 0.85, z);
    const sideFlag = new THREE.Mesh(new THREE.BoxGeometry(0.8, 0.55, 0.06), bannerMat);
    sideFlag.position.set(isHome ? -2.7 : 2.7, wallH * 0.95 + 0.35, z);
    this.fieldRoot.add(sidePole, sideFlag);

    this._placeBalconyKing(isHome, balconyZ - toField * 0.15, balconyY + 0.14);
  }

  _placeBalconyKing(isHome, balconyZ, seatY) {
    const color = isHome ? 'red' : 'blue';
    try {
      const king = new UnitActor('throne', color, isHome ? 1 : 2, { seated: true });
      king.setMoving(false);
      // Seated king ~1.9 tall — under tower height, still readable on balcony
      king.root.scale.setScalar(isHome ? 0.048 : 0.045);
      king.root.position.set(0, seatY, balconyZ);
      // Back to camera, face the field
      king.root.rotation.y = isHome ? 0 : Math.PI;
      this.kingRoot.add(king.root);
      this._balconyKings.push(king);
    } catch (err) {
      console.error('balcony king failed', err);
      const fallback = new THREE.Mesh(
        new THREE.BoxGeometry(1.4, 2.2, 1.4),
        new THREE.MeshBasicMaterial({ color: isHome ? 0xff2244 : 0x4488ff }),
      );
      fallback.position.set(0, seatY + 1.1, balconyZ);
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
    const depth = this.maxX - this.minX;
    const midZ = depth * 0.5;
    // Clash Royale over-shoulder: sit just behind the home wall/king, look into yard
    this.camera.position.set(0, 9.6, -7.6);
    this.camera.lookAt(0, 2.4, midZ * 0.42);
    if (this.sun) {
      this.sun.target.position.set(0, 0, midZ);
      this.scene.add(this.sun.target);
    }
  }
}
