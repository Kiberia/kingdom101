import { buildRankModel } from './models.js';

const cache = new Map();

/** Bump when voxel pivot/origin math changes so stale prototypes are dropped. */
const CACHE_GEN = 2;

/**
 * Cached prototype mesh (do not mutate). Prefer UnitActor which builds fresh
 * or clones as needed — kept for optional prewarm.
 */
export function getUnitMesh(rank, color, escort = false) {
  const key = `${CACHE_GEN}:${escort ? 'escort' : rank}:${color}`;
  let proto = cache.get(key);
  if (!proto) {
    proto = buildRankModel(escort ? 'escort' : rank, color);
    cache.set(key, proto);
  }
  return proto;
}

export function prewarmAll() {
  const ranks = ['6', '7', '8', '9', '10', 'jack', 'queen', 'king', 'ace', 'escort', 'throne'];
  const colors = ['yellow', 'green', 'blue', 'red'];
  for (const r of ranks) {
    for (const c of colors) {
      getUnitMesh(r, c, r === 'escort');
    }
  }
}
