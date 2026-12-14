import * as THREE from 'three';
import { buildRankModel } from './models.js';

// ~50 voxel tall → ~4.0 world units so helmet/shield read at match camera distance
const WORLD_SCALE = 0.08;
const THRONE_SCALE = 0.095;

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

export class UnitActor {
  /**
   * @param {string|number} rank
   * @param {string} color
   * @param {1|2} player
   * @param {{escort?: boolean}} [opts]
   */
  constructor(rank, color, player = 1, opts = {}) {
    this.rank = rank;
    this.color = color;
    this.player = player;
    this.teamSide = player === 2 ? 2 : 1;
    this.seated = !!opts.seated;

    this.root = new THREE.Group();
    this.root.name = 'UnitActor';
    this.root.scale.setScalar(this.seated ? THRONE_SCALE : WORLD_SCALE);

    const modelKey = opts.seated ? 'throne' : opts.escort ? 'escort' : rank;
    this.model = buildRankModel(modelKey, color);
    this.root.add(this.model);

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

    /** @type {THREE.Material[]} */
    this._materials = [];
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

  /**
   * Face march direction in remapped world: local army toward +Z,
   * enemy army toward −Z (toward camera / home).
   */
  facePlayer(unitPlayer, localPlayer) {
    if (this.seated) return;
    const you = localPlayer === 2 ? 2 : 1;
    const mine = (unitPlayer === 2 ? 2 : 1) === you;
    this.root.rotation.set(0, mine ? 0 : Math.PI, 0);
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
        if (mat.emissive) mat.emissive.setHex(this._flashColor || 0xff4444);
        if ('emissiveIntensity' in mat) mat.emissiveIntensity = strength;
      }
    } else {
      for (const mat of this._materials) {
        if (mat.emissive) mat.emissive.setHex(0x000000);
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

    // Keep swing modest so limbs stay visually attached to the chunky body
    const swing = 0.28 * Math.min(1, 0.55 + speed * 0.06);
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
