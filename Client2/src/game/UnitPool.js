import { UnitActor } from '../voxels/UnitActor.js';
import { CARD_CATALOG } from '../cards/catalog.js';

/**
 * Pre-built marching UnitActors for the 36-card deck.
 * Spawn hitch comes from VoxelMeshBuilder; at match start we build every
 * color×rank (and king escorts) once, park them off-camera, then teleport.
 */
export class UnitPool {
  constructor() {
    /** @type {Map<string, UnitActor[]>} */
    this._free = new Map();
    /** @type {Set<UnitActor>} */
    this._all = new Set();
    this._park = { x: 0, y: -40, z: -40 };
    this._warmed = false;
    this._radius = 0.05;
  }

  static vizKey(rank, color, escort = false) {
    return `${rank}:${escort ? 'e' : 'c'}:${color}`;
  }

  get warmed() {
    return this._warmed;
  }

  get size() {
    return this._all.size;
  }

  freeCount(key) {
    return this._free.get(key)?.length ?? 0;
  }

  /**
   * Build one deck's worth of actors (color × rank units, king escorts split).
   * @param {number} visualRadius world radius for silhouettes
   * @param {(actor: UnitActor) => void} [attach] add root to scene graph
   */
  /**
   * @param {number} visualRadius
   * @param {(actor: UnitActor) => void} [attach]
   * @param {(actor: UnitActor) => void} [detach]
   */
  warm(visualRadius, attach, detach) {
    this.clear(detach);
    this._radius = Math.max(Number(visualRadius) || 0.05, 0.005);
    const escortN = CARD_CATALOG.tags?.retinue?.escortCount ?? 3;

    for (const color of CARD_CATALOG.colors) {
      for (const row of CARD_CATALOG.ranks) {
        const rank = row.id;
        const n = Math.max(1, Number(row.units) || 1);
        if (rank === 'king') {
          for (let i = 0; i < escortN; i++) {
            this._mint(rank, color, true, attach);
          }
          this._mint(rank, color, false, attach);
        } else {
          for (let i = 0; i < n; i++) {
            this._mint(rank, color, false, attach);
          }
        }
      }
    }
    this._warmed = true;
  }

  /**
   * @param {string} rank
   * @param {string} color
   * @param {1|2} player
   * @param {{escort?: boolean, radius?: number}} opts
   * @returns {UnitActor}
   */
  acquire(rank, color, player, opts = {}) {
    const escort = !!opts.escort;
    const key = UnitPool.vizKey(rank, color, escort);
    const stack = this._free.get(key);
    let actor = stack?.pop();
    if (!actor) {
      // Deck should cover every spawn; fall back so a mismatch never blanks the field.
      actor = new UnitActor(rank, color, player, {
        escort,
        radius: opts.radius ?? this._radius,
      });
      actor._poolKey = key;
      actor._escort = escort;
      this._all.add(actor);
    }
    actor.player = player === 2 ? 2 : 1;
    actor.teamSide = actor.player;
    const r = opts.radius ?? this._radius;
    if (Math.abs((actor.radius || 0) - r) > 1e-6) actor.applyRadius?.(r);
    actor.root.visible = false;
    actor.setMoving?.(false);
    actor.setSpeed?.(0);
    return actor;
  }

  /**
   * Park actor off-camera and return to free list.
   * @param {UnitActor} actor
   */
  release(actor) {
    if (!actor) return;
    actor.root.visible = false;
    actor.root.position.set(this._park.x, this._park.y, this._park.z);
    actor.setMoving?.(false);
    actor.setSpeed?.(0);
    const key = actor._poolKey || UnitPool.vizKey(actor.rank, actor.color, !!actor._escort);
    this._all.add(actor);
    if (!this._free.has(key)) this._free.set(key, []);
    const stack = this._free.get(key);
    if (!stack.includes(actor)) stack.push(actor);
  }

  applyRadius(visualRadius) {
    this._radius = Math.max(Number(visualRadius) || 0.05, 0.005);
    for (const actor of this._all) actor.applyRadius?.(this._radius);
  }

  /**
   * @param {(actor: UnitActor) => void} [detach]
   */
  clear(detach) {
    for (const actor of this._all) {
      detach?.(actor);
      actor.dispose?.();
    }
    this._all.clear();
    this._free.clear();
    this._warmed = false;
  }

  _mint(rank, color, escort, attach) {
    const actor = new UnitActor(rank, color, 1, {
      escort,
      radius: this._radius,
    });
    actor._poolKey = UnitPool.vizKey(rank, color, escort);
    actor._escort = escort;
    actor.root.visible = false;
    actor.root.position.set(this._park.x, this._park.y, this._park.z);
    this._all.add(actor);
    if (!this._free.has(actor._poolKey)) this._free.set(actor._poolKey, []);
    this._free.get(actor._poolKey).push(actor);
    attach?.(actor);
  }
}
