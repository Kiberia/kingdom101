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

    this._buildLights();
    this._buildSky();
    this._rebuildTerrain();
    this._fitCamera();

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
    if (field.minX != null) this.minX = +field.minX;
    if (field.maxX != null) this.maxX = +field.maxX;
    if (field.minY != null) this.minY = +field.minY;
    if (field.maxY != null) this.maxY = +field.maxY;
    if (field.radius != null) this.radius = +field.radius;
    if (field.stepMs != null) this.stepMs = +field.stepMs;
    if (Array.isArray(field.gateY)) this.gateY = field.gateY.map(Number);
    this._rebuildTerrain();
    this._fitCamera();
  }

  setLocalPlayer(you) {
    this.localPlayer = you === 2 ? 2 : 1;
    this._rebuildTerrain();
    this._fitCamera();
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
    const depth = this.localPlayer === 1 ? sx - this.minX : this.maxX - sx;
    const lane = sy + this._roadOffset(depth);
    return new THREE.Vector3(lane, 0, depth);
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

  /** Thick plateau + slopes so the yard sits in a valley, not mid-air. */
  _addGroundMass(depth, width) {
    const grassMat = new THREE.MeshLambertMaterial({ color: 0x4f9a3a });
    const dirtMat = new THREE.MeshLambertMaterial({ color: 0x7a5530 });
    const darkDirt = new THREE.MeshLambertMaterial({ color: 0x5a3a20 });

    // Deep earth slab under everything
    const crust = new THREE.Mesh(
      new THREE.BoxGeometry(width + 22, 3.2, depth + 22),
      darkDirt,
    );
    crust.position.set(0, -1.75, depth / 2);
    crust.receiveShadow = true;
    this.fieldRoot.add(crust);

    // Valley floor grass
    const floor = new THREE.Mesh(
      new THREE.BoxGeometry(width + 8, 0.45, depth + 6),
      grassMat,
    );
    floor.position.set(0, -0.2, depth / 2);
    floor.receiveShadow = true;
    floor.castShadow = true;
    this.fieldRoot.add(floor);

    // Packed earth under roads
    const yard = new THREE.Mesh(
      new THREE.BoxGeometry(width + 2.4, 0.16, depth + 1.4),
      dirtMat,
    );
    yard.position.set(0, -0.01, depth / 2);
    yard.receiveShadow = true;
    this.fieldRoot.add(yard);

    // Soft berms / slopes at the sides of the valley
    const bermMat = new THREE.MeshLambertMaterial({ color: 0x5a8a38 });
    for (const side of [-1, 1]) {
      for (let i = 0; i < 5; i++) {
        const berm = new THREE.Mesh(
          new THREE.BoxGeometry(2.2 + (i % 2) * 0.6, 0.7 + i * 0.15, depth * 0.22),
          bermMat,
        );
        berm.position.set(
          side * (width * 0.5 + 2.2 + i * 0.9),
          0.1 + i * 0.12,
          depth * (0.15 + i * 0.18),
        );
        berm.rotation.z = side * -0.18;
        berm.castShadow = true;
        berm.receiveShadow = true;
        this.fieldRoot.add(berm);
      }
    }
  }

  /** Ring of rocky / grassy mountains around the valley. */
  _addMountains(depth, width) {
    const grass = new THREE.MeshLambertMaterial({ color: 0x3d7a2e });
    const rock = new THREE.MeshLambertMaterial({ color: 0x6a6e78 });
    const rockDark = new THREE.MeshLambertMaterial({ color: 0x4a4e58 });
    const snow = new THREE.MeshLambertMaterial({ color: 0xe8f0f8 });
    const clay = new THREE.MeshLambertMaterial({ color: 0x8a6a48 });

    const peaks = [
      { x: -11, z: depth * 0.2, h: 5.5, r: 3.2, mat: rock },
      { x: -13, z: depth * 0.55, h: 7.2, r: 3.8, mat: rockDark, snow: true },
      { x: -10, z: depth * 0.9, h: 4.8, r: 2.8, mat: grass },
      { x: 11, z: depth * 0.15, h: 4.5, r: 2.6, mat: clay },
      { x: 13, z: depth * 0.5, h: 6.8, r: 3.5, mat: rock, snow: true },
      { x: 12, z: depth * 0.85, h: 5.2, r: 3.0, mat: grass },
      { x: -6, z: depth + 6, h: 5.0, r: 3.4, mat: rock },
      { x: 2, z: depth + 7, h: 6.5, r: 4.0, mat: rockDark, snow: true },
      { x: 7, z: depth + 5.5, h: 4.2, r: 2.8, mat: grass },
      { x: -4, z: -5, h: 3.8, r: 2.5, mat: clay },
      { x: 5, z: -5.5, h: 4.6, r: 3.0, mat: rock },
      { x: 0, z: -7, h: 5.5, r: 3.6, mat: grass },
    ];

    for (const p of peaks) {
      const body = new THREE.Mesh(new THREE.ConeGeometry(p.r, p.h, 5 + (Math.abs(p.x) % 3)), p.mat);
      body.position.set(p.x, p.h * 0.35 - 0.8, p.z);
      body.castShadow = true;
      body.receiveShadow = true;
      this.fieldRoot.add(body);
      // Chunky foothill
      const foot = new THREE.Mesh(
        new THREE.BoxGeometry(p.r * 1.6, p.h * 0.25, p.r * 1.4),
        grass,
      );
      foot.position.set(p.x + 0.4, 0.1, p.z);
      foot.rotation.y = p.x * 0.1;
      foot.castShadow = true;
      this.fieldRoot.add(foot);
      if (p.snow) {
        const cap = new THREE.Mesh(new THREE.ConeGeometry(p.r * 0.35, p.h * 0.22, 5), snow);
        cap.position.set(p.x, p.h * 0.35 - 0.8 + p.h * 0.38, p.z);
        this.fieldRoot.add(cap);
      }
    }
  }

  /** Three winding sandy roads (not straight boxes). */
  _addWindingRoads(depth) {
    const sand = new THREE.MeshLambertMaterial({ color: 0xe8c078 });
    const edge = new THREE.MeshLambertMaterial({ color: 0xc49848 });
    const grit = new THREE.MeshLambertMaterial({ color: 0xd4a85a });

    for (let li = 0; li < this.gateY.length; li++) {
      const gy = this.gateY[li];
      const points = [];
      const segs = 32;
      for (let i = 0; i <= segs; i++) {
        const t = i / segs;
        const z = t * depth;
        // Keep centerline in sync with unit _worldPos weave; vary radius only
        const x = gy + this._roadOffset(z);
        points.push(new THREE.Vector3(x, 0.07, z));
      }
      const curve = new THREE.CatmullRomCurve3(points);

      // Variable-width look: overlapping tubes with slight radius changes
      const radii = [0.52, 0.64, 0.48];
      for (let r = 0; r < radii.length; r++) {
        const mat = r === 1 ? edge : r === 2 ? grit : sand;
        const tube = new THREE.Mesh(
          new THREE.TubeGeometry(curve, segs * 2, radii[r], 7, false),
          mat,
        );
        tube.position.y = r === 1 ? -0.025 : 0;
        tube.receiveShadow = true;
        this.fieldRoot.add(tube);
      }

      // Shoulder stones / worn patches along the bend
      for (let i = 2; i < segs; i += 2) {
        const p = curve.getPoint(i / segs);
        const tangent = curve.getTangent(i / segs);
        const side = new THREE.Vector3(-tangent.z, 0, tangent.x).normalize();
        const patch = new THREE.Mesh(
          new THREE.BoxGeometry(0.45 + (i % 3) * 0.2, 0.06, 0.55 + (i % 2) * 0.2),
          i % 2 === 0 ? grit : sand,
        );
        const s = ((i % 2) * 2 - 1) * (0.7 + (i % 3) * 0.08);
        patch.position.set(p.x + side.x * s, 0.05, p.z + side.z * s);
        patch.rotation.y = Math.atan2(tangent.x, tangent.z) + (i % 2) * 0.4;
        patch.receiveShadow = true;
        this.fieldRoot.add(patch);
      }
    }
  }

  _addRockScatter(depth, width) {
    const rock = new THREE.MeshLambertMaterial({ color: 0x7a7e88 });
    const moss = new THREE.MeshLambertMaterial({ color: 0x5a7a40 });
    const spots = [
      [-3.4, 2.5],
      [-3.6, 7],
      [-3.2, 10],
      [3.5, 3],
      [3.3, 6.5],
      [3.6, 9.2],
      [-2.8, 4.2],
      [2.9, 8.1],
    ];
    for (let i = 0; i < spots.length; i++) {
      const [x, z] = spots[i];
      if (z < 1 || z > depth - 1) continue;
      const s = 0.25 + (i % 3) * 0.12;
      const boulder = new THREE.Mesh(
        new THREE.BoxGeometry(s, s * 0.7, s * 0.9),
        i % 2 === 0 ? rock : moss,
      );
      boulder.position.set(x + this._roadOffset(z) * 0.15, s * 0.25, z);
      boulder.rotation.set(0.1, i * 0.7, 0.05);
      boulder.castShadow = true;
      this.fieldRoot.add(boulder);
    }
    void width;
  }

  _addCastle(z, isHome, depth) {
    void depth;
    const stone = new THREE.MeshLambertMaterial({
      color: isHome ? 0xdcc8a0 : 0x8a94a8,
    });
    const dark = new THREE.MeshLambertMaterial({
      color: isHome ? 0xb8a070 : 0x6a7488,
    });
    const roof = new THREE.MeshLambertMaterial({
      color: isHome ? 0xc45a28 : 0x3a58b0,
    });
    const wood = new THREE.MeshLambertMaterial({ color: 0x6a4520 });

    const behind = isHome ? -1 : 1;

    // Main curtain wall — taller
    const wall = new THREE.Mesh(new THREE.BoxGeometry(7.6, 1.55, 0.7), stone);
    wall.position.set(0, 0.78, z);
    wall.castShadow = true;
    wall.receiveShadow = true;
    this.fieldRoot.add(wall);

    // Gate openings follow winding road ends at this wall
    const wallRoadZ = isHome ? 0.2 : this.maxX - this.minX - 0.2;
    for (const gy of this.gateY) {
      const arch = new THREE.Mesh(
        new THREE.BoxGeometry(0.95, 0.95, 0.4),
        new THREE.MeshLambertMaterial({ color: 0x1a1410 }),
      );
      arch.position.set(gy + this._roadOffset(wallRoadZ), 0.48, z + behind * -0.15);
      this.fieldRoot.add(arch);
    }

    // Battlements
    for (let i = -3; i <= 3; i++) {
      const merlon = new THREE.Mesh(new THREE.BoxGeometry(0.6, 0.4, 0.7), dark);
      merlon.position.set(i * 1.1, 1.75, z);
      merlon.castShadow = true;
      this.fieldRoot.add(merlon);
    }

    // Corner towers
    for (const tx of [-3.6, 3.6]) {
      const tower = new THREE.Mesh(new THREE.BoxGeometry(1.15, 2.6, 1.15), stone);
      tower.position.set(tx, 1.3, z + behind * 0.25);
      tower.castShadow = true;
      this.fieldRoot.add(tower);
      const cap = new THREE.Mesh(new THREE.ConeGeometry(0.85, 0.85, 4), roof);
      cap.position.set(tx, 2.95, z + behind * 0.25);
      cap.rotation.y = Math.PI / 4;
      cap.castShadow = true;
      this.fieldRoot.add(cap);
    }

    // Keep + balcony platform facing the field
    const keepZ = z + behind * 1.35;
    const keep = new THREE.Mesh(new THREE.BoxGeometry(3.2, 2.4, 1.8), stone);
    keep.position.set(0, 1.2, keepZ);
    keep.castShadow = true;
    this.fieldRoot.add(keep);

    const keepRoof = new THREE.Mesh(new THREE.BoxGeometry(3.5, 0.3, 2.0), roof);
    keepRoof.position.set(0, 2.5, keepZ);
    this.fieldRoot.add(keepRoof);

    // Balcony deck toward the battlefield
    const balconyZ = z + behind * 0.55;
    const balcony = new THREE.Mesh(new THREE.BoxGeometry(2.4, 0.18, 1.1), wood);
    balcony.position.set(0, 1.85, balconyZ);
    balcony.castShadow = true;
    balcony.receiveShadow = true;
    this.fieldRoot.add(balcony);

    // Balcony rail
    const rail = new THREE.Mesh(new THREE.BoxGeometry(2.4, 0.35, 0.12), dark);
    rail.position.set(0, 2.1, balconyZ + behind * -0.45);
    this.fieldRoot.add(rail);
    for (const rx of [-1.0, 0, 1.0]) {
      const post = new THREE.Mesh(new THREE.BoxGeometry(0.1, 0.4, 0.1), wood);
      post.position.set(rx, 2.05, balconyZ + behind * -0.45);
      this.fieldRoot.add(post);
    }

    // Canopy over balcony
    const canopy = new THREE.Mesh(new THREE.BoxGeometry(2.6, 0.12, 1.3), roof);
    canopy.position.set(0, 2.85, balconyZ);
    this.fieldRoot.add(canopy);

    // Banner
    const bannerMat = new THREE.MeshLambertMaterial({
      color: isHome ? 0xd6453a : 0x3a6fd6,
    });
    const pole = new THREE.Mesh(
      new THREE.BoxGeometry(0.1, 1.8, 0.1),
      new THREE.MeshLambertMaterial({ color: 0x6a4a28 }),
    );
    pole.position.set(isHome ? -1.5 : 1.5, 2.2, keepZ);
    const flag = new THREE.Mesh(new THREE.BoxGeometry(0.85, 0.55, 0.06), bannerMat);
    flag.position.set(isHome ? -1.05 : 1.05, 2.85, keepZ);
    this.fieldRoot.add(pole, flag);
    this._decorSpin.push({ rot: flag.rotation, speed: isHome ? 0.45 : -0.4 });

    // King on balcony — faces the field
    this._placeBalconyKing(isHome, balconyZ, 1.93);
  }

  _placeBalconyKing(isHome, balconyZ, seatY) {
    const color = isHome ? 'red' : 'blue';
    const king = new UnitActor('throne', color, isHome ? 1 : 2, { seated: true });
    king.setMoving(false);
    king.root.position.set(0, seatY, balconyZ);
    // Face the battlefield center
    king.root.rotation.y = isHome ? 0 : Math.PI;
    this.kingRoot.add(king.root);
    this._balconyKings.push(king);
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

    // Pad
    const pad = new THREE.Mesh(
      new THREE.CylinderGeometry(0.28, 0.32, 0.06, 10),
      new THREE.MeshLambertMaterial({ color: isHome ? 0xf0d090 : 0xa0a8c0 }),
    );
    pad.position.set(y, 0.05, z + (isHome ? 0.35 : -0.35));
    this.fieldRoot.add(pad);
  }

  _addTorch(x, z) {
    const pole = new THREE.Mesh(
      new THREE.BoxGeometry(0.08, 0.7, 0.08),
      new THREE.MeshLambertMaterial({ color: 0x5a3a18 }),
    );
    pole.position.set(x, 0.35, z);
    const flame = new THREE.Mesh(
      new THREE.ConeGeometry(0.1, 0.22, 6),
      new THREE.MeshBasicMaterial({ color: 0xffaa33 }),
    );
    flame.position.set(x, 0.82, z);
    this.fieldRoot.add(pole, flame);
    this._decorSpin.push({ rot: flame.rotation, speed: 2.5 });
  }

  _fitCamera() {
    const depth = this.maxX - this.minX;
    const midZ = depth * 0.42;
    // Low orbit: valley + mountains + balcony + midfield units
    this.camera.position.set(0.8, 6.8, -5.8);
    this.camera.lookAt(0, 1.35, midZ * 0.5);
    if (this.sun) {
      this.sun.target.position.set(0, 0, midZ);
      this.scene.add(this.sun.target);
    }
  }
}
