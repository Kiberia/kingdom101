import * as THREE from 'three';
import { buildRankModel } from './models.js';

/**
 * Match Client `field_view.gd`: art width ≈ 2 * radius * UNIT_DIAMS.
 * Use the FULL silhouette (shield/weapon), not just the torso — otherwise
 * units read ~4–5× wider than the hit disc.
 */
// Client billboards use 2.2; voxel silhouettes need a bit more to stay readable
// from the match camera while still tracking the hit disc (~3.5 diameters wide).
export const UNIT_DIAMS = 3.5;
export const MODEL_WIDTH_VOXELS = 32;
export const MODEL_HEIGHT_VOXELS = 48;

/** Marching unit world scale from server collision radius. */
export function marchScaleForRadius(radius) {
  const r = Math.max(Number(radius) || 0.05, 0.005);
  return (2 * r * UNIT_DIAMS) / MODEL_WIDTH_VOXELS;
}

/** Seated balcony king — fixed decorative height (~0.7), not tied to vizRadius. */
export function throneScaleForRadius(_radius) {
  return 0.7 / MODEL_HEIGHT_VOXELS;
}

const PARTS = [
  'torso',
  'head',
  'leftLeg',
  'rightLeg',
  'leftArm',
  'rightArm',
  'weapon',
  'extra',
];

const COLOR_HEX = {
  red: 0xc63a36,
  green: 0x3ab84e,
  blue: 0x3a78e8,
  yellow: 0xe0c028,
};

export class UnitActor {
  /**
   * @param {string|number} rank
   * @param {string} color
   * @param {1|2} player
   * @param {{escort?: boolean, seated?: boolean, radius?: number}} [opts]
   */
  constructor(rank, color, player = 1, opts = {}) {
    this.rank = rank;
    this.color = color;
    this.player = player;
    this.teamSide = player === 2 ? 2 : 1;
    this.seated = !!opts.seated;
    this.radius = Math.max(Number(opts.radius) || 0.05, 0.005);

    // Unscaled root so hit disc stays true to server radius.
    this.root = new THREE.Group();
    this.root.name = 'UnitActor';

    /** @type {THREE.Material[]} */
    this._materials = [];

    this.modelRoot = new THREE.Group();
    this.modelRoot.name = 'modelRoot';
    const modelKey = opts.seated ? 'throne' : opts.escort ? 'escort' : rank;
    this.model = buildRankModel(modelKey, color);
    this.modelRoot.add(this.model);
    this.root.add(this.modelRoot);

    this._hitDisc = null;
    this._shadow = null;
    if (!this.seated) {
      this._addHitMarkers();
    }

    this.applyRadius(this.radius);

    /** @type {Record<string, THREE.Object3D>} */
    this.parts = {};
    /** Bind-pose local positions (pivot offsets). NEVER reset these to 0. */
    this._bindPos = {};
    for (const name of PARTS) {
      const part = this.model.getObjectByName(name);
      if (!part) continue;
      this.parts[name] = part;
      this._bindPos[name] = part.position.clone();
    }

    this.model.traverse((obj) => {
      if (!obj.isMesh || !obj.material) return;
      if (Array.isArray(obj.material)) {
        obj.material = obj.material.map((m) => {
          const c = m.clone();
          if (c.emissive) c.emissive.setHex(0x000000);
          if ('emissiveIntensity' in c) c.emissiveIntensity = 0;
          this._materials.push(c);
          return c;
        });
      } else {
        const c = obj.material.clone();
        if (c.emissive) c.emissive.setHex(0x000000);
        if ('emissiveIntensity' in c) c.emissiveIntensity = 0;
        obj.material = c;
        this._materials.push(c);
      }
    });

    this._time = Math.random() * 10;
    this._moving = false;
    this._speed = 1;
    this._hitFlash = 0;
    this.target = null;

    this.setPose();
  }

  _addHitMarkers() {
    const hex = COLOR_HEX[this.color] ?? 0xffffff;
    const discMat = new THREE.MeshBasicMaterial({
      color: hex,
      transparent: true,
      opacity: 0.7,
      depthWrite: false,
    });
    const shadowMat = new THREE.MeshBasicMaterial({
      color: 0x050508,
      transparent: true,
      opacity: 0.45,
      depthWrite: false,
    });
    // Unit cylinder radius 1; applyRadius sets scale = server/visual radius (true hit disc).
    this._hitDisc = new THREE.Mesh(new THREE.CylinderGeometry(1, 1, 0.02, 28), discMat);
    this._hitDisc.position.y = 0.012;
    this._hitDisc.name = 'hitDisc';
    this._hitDisc.renderOrder = 2;
    this._shadow = new THREE.Mesh(new THREE.CylinderGeometry(1, 1, 0.012, 28), shadowMat);
    this._shadow.position.y = 0.005;
    this._shadow.name = 'hitShadow';
    const ringMat = new THREE.MeshBasicMaterial({
      color: 0xffffff,
      transparent: true,
      opacity: 0.85,
      depthWrite: false,
      side: THREE.DoubleSide,
    });
    this._hitRing = new THREE.Mesh(new THREE.RingGeometry(0.92, 1.05, 28), ringMat);
    this._hitRing.rotation.x = -Math.PI / 2;
    this._hitRing.position.y = 0.02;
    this._hitRing.name = 'hitRing';
    this._hitRing.renderOrder = 3;
    this.root.add(this._shadow, this._hitDisc, this._hitRing);
    this._materials.push(discMat, shadowMat, ringMat);
  }

  /**
   * Keep mesh footprint near Client: width ≈ 2 * radius * UNIT_DIAMS.
   * @param {number} radius
   */
  applyRadius(radius) {
    this.radius = Math.max(Number(radius) || 0.05, 0.005);
    const scale = this.seated
      ? throneScaleForRadius(this.radius)
      : marchScaleForRadius(this.radius);
    this.modelRoot.scale.setScalar(scale);

    if (this._hitDisc) {
      this._hitDisc.scale.set(this.radius, 1, this.radius);
    }
    if (this._hitRing) {
      this._hitRing.scale.set(this.radius, this.radius, 1);
    }
    if (this._shadow) {
      this._shadow.scale.set(this.radius * 1.15, 1, this.radius * 1.15);
    }
  }

  /**
   * Face march direction in remapped world: local army toward +Z,
   * enemy army toward −Z (toward camera / home).
   * Only resets limbs when yaw actually changes — re-facing every snapshot
   * was zeroing the walk cycle and looked erratic.
   */
  facePlayer(unitPlayer, localPlayer) {
    if (this.seated) return;
    const you = localPlayer === 2 ? 2 : 1;
    const mine = (unitPlayer === 2 ? 2 : 1) === you;
    const yaw = mine ? 0 : Math.PI;
    if (Math.abs(this.root.rotation.y - yaw) < 0.001) return;
    this.root.rotation.set(0, yaw, 0);
    this._resetLimbPose();
  }

  setPose() {
    if (!this.seated && this.root.rotation.x === 0 && this.root.rotation.z === 0) {
      // keep yaw from facePlayer
    }
    this._resetLimbPose();
  }

  _resetLimbPose() {
    for (const name of PARTS) {
      const part = this.parts[name];
      if (!part) continue;
      part.rotation.set(0, 0, 0);
      const bind = this._bindPos[name];
      if (bind) part.position.copy(bind);
      else part.position.set(0, 0, 0);
    }
  }

  setMoving(moving) {
    this._moving = Boolean(moving);
  }

  setSpeed(speed) {
    this._speed = Math.max(0, Number(speed) || 0);
    if (this._speed > 0.001) this._moving = true;
  }

  flashHit(hex = 0xff4444) {
    this._hitFlash = 0.22;
    this._flashColor = hex;
  }

  /**
   * @param {number} dt — seconds
   */
  update(dt) {
    this._time += dt;

    if (this._hitFlash > 0) {
      this._hitFlash = Math.max(0, this._hitFlash - dt);
      const pulse = this._hitFlash / 0.22;
      const strength = pulse * 0.85;
      for (const mat of this._materials) {
        if (!mat.emissive) continue;
        mat.emissive.setHex(this._flashColor || 0xff4444);
        if ('emissiveIntensity' in mat) mat.emissiveIntensity = strength;
      }
    } else {
      for (const mat of this._materials) {
        if (!mat.emissive) continue;
        mat.emissive.setHex(0x000000);
        if ('emissiveIntensity' in mat) mat.emissiveIntensity = 0;
      }
    }

    const bindY = (name) => this._bindPos[name]?.y ?? 0;

    if (this.seated) {
      const breathe = Math.sin(this._time * 1.6) * 0.03;
      if (this.parts.torso) {
        this.parts.torso.rotation.x = breathe;
        this.parts.torso.position.y = bindY('torso') + Math.sin(this._time * 1.8) * 0.08;
      }
      if (this.parts.head) {
        this.parts.head.rotation.y = Math.sin(this._time * 0.7) * 0.12;
        this.parts.head.rotation.x = breathe * 0.4;
      }
      if (this.parts.weapon) {
        this.parts.weapon.rotation.z = Math.sin(this._time * 1.2) * 0.08;
      }
      if (this.parts.rightArm) {
        this.parts.rightArm.rotation.x = Math.sin(this._time * 0.9) * 0.15;
      }
      return;
    }

    const speed = this._moving ? Math.max(this._speed, 1) : 0;
    const walkRate = 6 + speed * 0.4;
    const phase = this._time * walkRate;

    if (speed < 0.05) {
      const breathe = Math.sin(this._time * 2) * 0.04;
      if (this.parts.torso) {
        this.parts.torso.rotation.x = breathe;
        this.parts.torso.position.y = bindY('torso') + Math.sin(this._time * 2.2) * 0.1;
      }
      if (this.parts.head) {
        this.parts.head.rotation.x = breathe * 0.35;
      }
      if (this.parts.weapon) {
        this.parts.weapon.rotation.z = Math.sin(this._time * 1.5) * 0.06;
      }
      return;
    }

    // Keep swing modest so limbs stay attached (large swings read as jitter at match cam)
    const swing = 0.2 * Math.min(1, 0.55 + speed * 0.06);
    const legL = Math.sin(phase) * swing;
    const legR = Math.sin(phase + Math.PI) * swing;
    const armL = Math.sin(phase + Math.PI) * swing * 0.55;
    const armR = Math.sin(phase) * swing * 0.55;

    if (this.parts.leftLeg) this.parts.leftLeg.rotation.x = legL;
    if (this.parts.rightLeg) this.parts.rightLeg.rotation.x = legR;
    if (this.parts.leftArm) this.parts.leftArm.rotation.x = armL;
    if (this.parts.rightArm) this.parts.rightArm.rotation.x = armR;

    if (this.parts.torso) {
      this.parts.torso.rotation.x = Math.sin(phase * 2) * 0.04;
      this.parts.torso.position.y = bindY('torso') + Math.abs(Math.sin(phase * 2)) * 0.12;
    }
    if (this.parts.head) {
      this.parts.head.rotation.x = Math.sin(phase * 2) * 0.02;
    }
    if (this.parts.weapon) {
      this.parts.weapon.rotation.z = armR * 0.2;
      this.parts.weapon.rotation.x = armR * 0.08;
    }
  }

  dispose() {
    const seenGeo = new Set();
    const seenMat = new Set();
    this.root.traverse((obj) => {
      if (obj.isMesh) {
        if (obj.geometry && !seenGeo.has(obj.geometry)) {
          seenGeo.add(obj.geometry);
          obj.geometry.dispose();
        }
      }
    });
    for (const mat of this._materials) {
      if (!seenMat.has(mat)) {
        seenMat.add(mat);
        mat.dispose();
      }
    }
    this.root.clear();
  }
}

export function inferRankFromUnit(u) {
  if (u.rank) return u.rank;
  if (u.hits >= 3 || (u.power != null && u.power >= 2.8)) return 'ace';
  if (u.blinkReady) return 'jack';
  if (u.power != null && u.power >= 1.8 && u.hits >= 2) return 'king';
  return '8';
}
