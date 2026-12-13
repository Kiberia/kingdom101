import * as THREE from 'three';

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
    this.renderer.toneMappingExposure = 1.05;

    this.scene = new THREE.Scene();
    this.scene.background = new THREE.Color(0x7ec8f0);
    this.scene.fog = new THREE.Fog(0x9ad4f0, 28, 55);

    this.camera = new THREE.PerspectiveCamera(42, 1, 0.1, 120);
    this.clock = new THREE.Clock();

    this.root = new THREE.Group();
    this.scene.add(this.root);
    this.fieldRoot = new THREE.Group();
    this.unitRoot = new THREE.Group();
    this.fxRoot = new THREE.Group();
    this.root.add(this.fieldRoot, this.unitRoot, this.fxRoot);

    this._actors = new Map();
    this._removing = new Map();
    this._clouds = [];
    this._decorSpin = [];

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

  _worldPos(sx, sy) {
    // Remap so local home is near camera (negative Z).
    const depth = this.localPlayer === 1 ? sx - this.minX : this.maxX - sx;
    const lane = sy;
    return new THREE.Vector3(lane, 0, depth);
  }

  _tickActors(dt) {
    for (const actor of this._actors.values()) {
      if (actor.target) {
        actor.root.position.lerp(actor.target, 1 - Math.exp(-10 * dt));
      }
      actor.update(dt);
    }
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
    // Soft gradient plane behind field
    const skyGeo = new THREE.SphereGeometry(60, 24, 16);
    const skyMat = new THREE.ShaderMaterial({
      side: THREE.BackSide,
      depthWrite: false,
      uniforms: {
        topColor: { value: new THREE.Color(0x5eb8f0) },
        botColor: { value: new THREE.Color(0xd8f0ff) },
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
          float t = smoothstep(-0.15, 0.65, h);
          gl_FragColor = vec4(mix(botColor, topColor, t), 1.0);
        }
      `,
    });
    this.scene.add(new THREE.Mesh(skyGeo, skyMat));

    // Far hills
    const hillMat = new THREE.MeshLambertMaterial({ color: 0x4a9a38 });
    for (let i = 0; i < 7; i++) {
      const h = 1.2 + (i % 3) * 0.5;
      const hill = new THREE.Mesh(new THREE.SphereGeometry(2.4 + (i % 3) * 0.4, 12, 8), hillMat);
      hill.position.set(-10 + i * 3.4, -0.6, 18 + (i % 2) * 2);
      hill.scale.set(1.6, h * 0.45, 1);
      this.scene.add(hill);
    }
  }

  _clearField() {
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

    // Grass base
    const grass = new THREE.Mesh(
      new THREE.BoxGeometry(width + 4, 0.35, depth + 4),
      new THREE.MeshLambertMaterial({ color: 0x57a03c }),
    );
    grass.position.set(0, -0.18, depth / 2);
    grass.receiveShadow = true;
    this.fieldRoot.add(grass);

    // Dirt edge ring
    const dirt = new THREE.Mesh(
      new THREE.BoxGeometry(width + 2.2, 0.22, depth + 2.2),
      new THREE.MeshLambertMaterial({ color: 0x8a6238 }),
    );
    dirt.position.set(0, -0.05, depth / 2);
    dirt.receiveShadow = true;
    this.fieldRoot.add(dirt);

    // Three sandy lanes
    const laneMat = new THREE.MeshLambertMaterial({ color: 0xe0b86a });
    const laneEdge = new THREE.MeshLambertMaterial({ color: 0xc49848 });
    for (const gy of this.gateY) {
      const lane = new THREE.Mesh(new THREE.BoxGeometry(1.15, 0.08, depth + 0.4), laneMat);
      lane.position.set(gy, 0.02, depth / 2);
      lane.receiveShadow = true;
      this.fieldRoot.add(lane);

      const edgeL = new THREE.Mesh(new THREE.BoxGeometry(0.08, 0.1, depth + 0.4), laneEdge);
      edgeL.position.set(gy - 0.58, 0.03, depth / 2);
      const edgeR = edgeL.clone();
      edgeR.position.x = gy + 0.58;
      this.fieldRoot.add(edgeL, edgeR);
    }

    // Purple void between lanes (CoC-ish contrast from reference mood, but original)
    const voidMat = new THREE.MeshLambertMaterial({ color: 0x3a2a58 });
    const voids = [
      [-1, 0.8],
      [1, 0.8],
    ];
    for (const [cx, w] of voids) {
      const v = new THREE.Mesh(new THREE.BoxGeometry(w, 0.04, depth * 0.92), voidMat);
      v.position.set(cx, 0.01, depth / 2);
      this.fieldRoot.add(v);
    }

    // Trees in voids
    this._addTrees(depth);

    // Walls / castles
    this._addCastle(0, true, depth);
    this._addCastle(depth, false, depth);

    // Gate arches
    for (const gy of this.gateY) {
      this._addGate(gy, 0.15, true);
      this._addGate(gy, depth - 0.15, false);
    }

    // Torches
    for (const gy of this.gateY) {
      this._addTorch(gy - 0.75, 0.4);
      this._addTorch(gy + 0.75, 0.4);
      this._addTorch(gy - 0.75, depth - 0.4);
      this._addTorch(gy + 0.75, depth - 0.4);
    }
  }

  _addTrees(depth) {
    const trunkMat = new THREE.MeshLambertMaterial({ color: 0x6a4020 });
    const leafMat = new THREE.MeshLambertMaterial({ color: 0x2f8a32 });
    const spots = [
      [-2.4, 2],
      [-2.5, 5],
      [-2.3, 8],
      [2.4, 3],
      [2.5, 6.5],
      [2.35, 9.5],
      [-1.05, 4],
      [1.05, 7],
    ];
    for (const [x, z] of spots) {
      if (z > depth - 0.8 || z < 0.8) continue;
      const g = new THREE.Group();
      const trunk = new THREE.Mesh(new THREE.BoxGeometry(0.12, 0.45, 0.12), trunkMat);
      trunk.position.y = 0.22;
      trunk.castShadow = true;
      const leaf = new THREE.Mesh(new THREE.BoxGeometry(0.42, 0.42, 0.42), leafMat);
      leaf.position.y = 0.55;
      leaf.castShadow = true;
      g.add(trunk, leaf);
      g.position.set(x, 0, z);
      this.fieldRoot.add(g);
    }
  }

  _addCastle(z, isHome, depth) {
    const stone = new THREE.MeshLambertMaterial({
      color: isHome ? 0xd8c8a0 : 0x8a94a8,
    });
    const dark = new THREE.MeshLambertMaterial({
      color: isHome ? 0xb8a070 : 0x6a7488,
    });
    const roof = new THREE.MeshLambertMaterial({
      color: isHome ? 0xc45a28 : 0x4a58a0,
    });

    const wall = new THREE.Mesh(new THREE.BoxGeometry(7.2, 1.1, 0.55), stone);
    wall.position.set(0, 0.55, z);
    wall.castShadow = true;
    wall.receiveShadow = true;
    this.fieldRoot.add(wall);

    // Battlements
    for (let i = -3; i <= 3; i++) {
      const merlon = new THREE.Mesh(new THREE.BoxGeometry(0.55, 0.35, 0.55), dark);
      merlon.position.set(i * 1.05, 1.25, z);
      merlon.castShadow = true;
      this.fieldRoot.add(merlon);
    }

    // Towers
    for (const tx of [-3.4, 3.4]) {
      const tower = new THREE.Mesh(new THREE.BoxGeometry(0.9, 1.8, 0.9), stone);
      tower.position.set(tx, 0.9, z + (isHome ? -0.2 : 0.2));
      tower.castShadow = true;
      this.fieldRoot.add(tower);
      const cap = new THREE.Mesh(new THREE.ConeGeometry(0.65, 0.7, 4), roof);
      cap.position.set(tx, 2.05, z + (isHome ? -0.2 : 0.2));
      cap.rotation.y = Math.PI / 4;
      cap.castShadow = true;
      this.fieldRoot.add(cap);
    }

    // Keep behind wall
    const keepZ = isHome ? z - 1.1 : z + 1.1;
    const keep = new THREE.Mesh(new THREE.BoxGeometry(2.2, 1.6, 1.4), stone);
    keep.position.set(0, 0.8, keepZ);
    keep.castShadow = true;
    this.fieldRoot.add(keep);
    const keepRoof = new THREE.Mesh(new THREE.BoxGeometry(2.4, 0.25, 1.6), roof);
    keepRoof.position.set(0, 1.7, keepZ);
    this.fieldRoot.add(keepRoof);

    // Banner
    const bannerMat = new THREE.MeshLambertMaterial({
      color: isHome ? 0xd6453a : 0x3a6fd6,
    });
    const pole = new THREE.Mesh(
      new THREE.BoxGeometry(0.08, 1.4, 0.08),
      new THREE.MeshLambertMaterial({ color: 0x6a4a28 }),
    );
    pole.position.set(isHome ? -1.2 : 1.2, 1.5, keepZ);
    const flag = new THREE.Mesh(new THREE.BoxGeometry(0.7, 0.45, 0.05), bannerMat);
    flag.position.set(isHome ? -0.85 : 0.85, 1.95, keepZ);
    this.fieldRoot.add(pole, flag);
    this._decorSpin.push({ rot: flag.rotation, speed: isHome ? 0.4 : -0.35 });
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
    const midZ = depth * 0.38;
    // Slightly closer/lower so voxel soldiers read clearly on the lanes
    this.camera.position.set(0, 7.8, -3.6);
    this.camera.lookAt(0, 0.35, midZ + 0.6);
    if (this.sun) {
      this.sun.target.position.set(0, 0, midZ);
      this.scene.add(this.sun.target);
    }
  }
}
