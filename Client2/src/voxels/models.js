import { VoxelMeshBuilder } from './VoxelMesh.js';

const CX = 32;

/** @typedef {import('./palette.js').ColorId} ColorId */

function boots(b, part, x0, x1, z0, z1) {
  b.box(part, x0, 4, z0, x1, 6, z1, 'leatherDark');
  b.box(part, x0, 7, z0, x1, 7, z1, 'leather');
}

function face(b, yBase) {
  b.box('head', CX - 1, yBase + 4, 38, CX + 1, yBase + 5, 38, 'coal');
  b.voxel('head', CX - 2, yBase + 5, 38, 'skin');
  b.voxel('head', CX + 2, yBase + 5, 38, 'skin');
  b.voxel('head', CX, yBase + 3, 38, 'skinShadow');
}

function buildHumanCore(b, opts = {}) {
  const {
    legW = 3,
    torsoH = 10,
    torsoY = 16,
    headY = 38,
    headSize = 5,
  } = opts;

  const lx0 = CX - 6;
  const lx1 = CX - 6 + legW - 1;
  const rx0 = CX + 6 - legW + 1;
  const rx1 = CX + 6;

  boots(b, 'leftLeg', lx0, lx1, 29, 33);
  boots(b, 'rightLeg', rx0, rx1, 29, 33);
  b.box('leftLeg', lx0, 8, 29, lx1, 15, 33, 'clothDark');
  b.box('rightLeg', rx0, 8, 29, rx1, 15, 33, 'clothDark');

  b.box('torso', CX - 5, torsoY, 28, CX + 5, torsoY + torsoH, 35, 'cloth');
  b.box('torso', CX - 5, torsoY + torsoH - 2, 28, CX + 5, torsoY + torsoH, 35, 'clothDark');
  b.box('torso', CX - 6, torsoY + 3, 29, CX + 6, torsoY + 7, 34, 'leather');

  b.box('leftArm', CX - 10, torsoY + 4, 29, CX - 7, torsoY + 11, 33, 'cloth');
  b.box('rightArm', CX + 7, torsoY + 4, 29, CX + 10, torsoY + 11, 33, 'cloth');
  b.voxel('leftArm', CX - 10, torsoY + 3, 31, 'leather');
  b.voxel('rightArm', CX + 10, torsoY + 3, 31, 'leather');

  const hs = Math.floor(headSize / 2);
  b.box('head', CX - hs, headY, 29, CX + hs, headY + headSize, 35, 'skin');
  face(b, headY);

  return { torsoY, headY };
}

function buildVanguard(b) {
  const { torsoY, headY } = buildHumanCore(b, { legW: 2, torsoH: 9, torsoY: 17, headY: 37, headSize: 5 });

  b.box('torso', CX - 2, torsoY + 8, 35, CX + 2, torsoY + 10, 36, 'accent');
  b.box('extra', CX - 1, headY + 5, 33, CX + 1, headY + 7, 35, 'plume');
  b.box('head', CX - 4, headY + 2, 30, CX + 4, headY + 4, 34, 'leather');
  b.box('extra', CX + 4, headY + 5, 34, CX + 5, headY + 8, 35, 'gold');
  b.box('extra', CX + 5, headY + 7, 33, CX + 6, headY + 9, 36, 'gold');

  b.box('leftArm', CX - 8, torsoY + 8, 30, CX - 7, torsoY + 12, 32, 'metal');
  b.box('rightArm', CX + 7, torsoY + 8, 30, CX + 8, torsoY + 12, 32, 'metal');
  b.box('weapon', CX + 8, torsoY + 6, 34, CX + 9, torsoY + 16, 35, 'wood');
  b.voxel('weapon', CX + 9, torsoY + 14, 35, 'metalBright');
}

function buildRaider(b) {
  buildHumanCore(b, { legW: 2, torsoH: 8, torsoY: 18, headY: 36, headSize: 4 });

  b.box('torso', CX - 4, 19, 28, CX + 4, 28, 36, 'coal');
  b.box('torso', CX - 3, 22, 29, CX + 3, 27, 35, 'clothDark');
  b.box('head', CX - 4, 36, 29, CX + 4, 41, 36, 'coal');
  b.voxel('head', CX, 38, 36, 'coal');
  b.box('extra', CX - 5, 37, 30, CX - 4, 39, 34, 'leather');

  b.box('leftArm', CX - 10, 22, 30, CX - 8, 28, 32, 'coal');
  b.box('rightArm', CX + 8, 21, 30, CX + 10, 27, 32, 'coal');
  b.box('weapon', CX + 9, 22, 33, CX + 10, 26, 34, 'metal');
  b.box('weapon', CX + 10, 23, 34, CX + 11, 25, 36, 'metalBright');
}

function buildFootman(b) {
  const { torsoY } = buildHumanCore(b, { legW: 3, torsoH: 10, torsoY: 16, headY: 38, headSize: 5 });

  b.box('head', CX - 5, 40, 29, CX + 5, 42, 35, 'metal');
  b.box('head', CX - 3, 42, 30, CX + 3, 43, 34, 'plume');
  b.box('head', CX - 4, 38, 30, CX + 4, 40, 35, 'metalDark');

  b.box('leftArm', CX - 12, torsoY + 4, 28, CX - 9, torsoY + 11, 34, 'woodDark');
  b.box('extra', CX - 13, torsoY + 2, 29, CX - 10, torsoY + 9, 33, 'metal');
  b.box('extra', CX - 13, torsoY + 4, 30, CX - 11, torsoY + 7, 32, 'cloth');

  b.box('weapon', CX + 9, torsoY + 2, 33, CX + 10, torsoY + 22, 34, 'wood');
  b.voxel('weapon', CX + 10, torsoY + 20, 33, 'metal');
  b.box('weapon', CX + 9, torsoY + 20, 32, CX + 10, torsoY + 22, 35, 'metalBright');
}

function buildLegion(b) {
  const { torsoY } = buildHumanCore(b, { legW: 3, torsoH: 11, torsoY: 15, headY: 38, headSize: 5 });

  b.box('torso', CX - 7, torsoY, 27, CX + 7, torsoY + 12, 36, 'metal');
  b.box('torso', CX - 5, torsoY + 2, 28, CX + 5, torsoY + 10, 35, 'cloth');
  b.box('leftArm', CX - 11, torsoY + 1, 28, CX - 7, torsoY + 12, 34, 'metal');
  b.box('rightArm', CX + 7, torsoY + 1, 28, CX + 11, torsoY + 12, 34, 'metal');

  b.box('head', CX - 5, 39, 28, CX + 5, 44, 35, 'metal');
  b.box('extra', CX - 1, 44, 30, CX + 1, 50, 33, 'plume');
  b.box('extra', CX - 2, 45, 31, CX + 2, 48, 32, 'accent');

  b.box('weapon', CX + 10, torsoY + 4, 33, CX + 11, torsoY + 20, 34, 'metal');
  b.voxel('weapon', CX + 10, torsoY + 18, 33, 'wood');
}

function buildPeasant(b) {
  buildHumanCore(b, { legW: 3, torsoH: 9, torsoY: 17, headY: 37, headSize: 5 });

  b.box('torso', CX - 5, 18, 28, CX + 5, 28, 35, 'cloth');
  b.box('torso', CX - 4, 24, 29, CX + 4, 26, 34, 'clothDark');
  b.box('head', CX - 4, 40, 29, CX + 4, 41, 35, 'accent');
  b.box('extra', CX - 3, 41, 30, CX + 3, 42, 34, 'accent');

  b.box('rightArm', CX + 7, 22, 30, CX + 9, 28, 33, 'skin');
  b.box('weapon', CX + 9, 24, 32, CX + 10, 30, 33, 'wood');
  b.voxel('weapon', CX + 9, 30, 31, 'metal');
  b.voxel('weapon', CX + 10, 30, 33, 'metal');
  b.voxel('weapon', CX + 8, 30, 32, 'metal');
  b.box('weapon', CX + 9, 20, 32, CX + 10, 24, 33, 'woodDark');
}

function buildAssassin(b) {
  buildHumanCore(b, { legW: 2, torsoH: 8, torsoY: 19, headY: 36, headSize: 4 });

  b.box('torso', CX - 5, 19, 27, CX + 5, 30, 36, 'coal');
  b.box('torso', CX - 3, 21, 28, CX + 3, 29, 35, 'clothDark');
  b.box('head', CX - 4, 36, 29, CX + 4, 41, 36, 'coal');
  b.box('extra', CX - 6, 22, 28, CX - 5, 28, 34, 'coal');
  b.box('extra', CX + 5, 22, 28, CX + 6, 28, 34, 'coal');

  b.box('weapon', CX - 11, 22, 33, CX - 10, 26, 34, 'metalBright');
  b.box('weapon', CX + 10, 21, 33, CX + 11, 25, 34, 'metalBright');
  b.voxel('weapon', CX - 10, 26, 35, 'leather');
  b.voxel('weapon', CX + 11, 25, 35, 'leather');
}

function buildQueen(b) {
  b.box('leftLeg', CX - 4, 8, 29, CX - 2, 15, 33, 'clothDark');
  b.box('rightLeg', CX + 2, 8, 29, CX + 4, 15, 33, 'clothDark');
  b.box('torso', CX - 6, 14, 27, CX + 6, 32, 35, 'cloth');
  b.box('torso', CX - 5, 26, 28, CX + 5, 32, 34, 'accent');
  b.box('leftArm', CX - 9, 22, 29, CX - 7, 30, 33, 'cloth');
  b.box('rightArm', CX + 7, 22, 29, CX + 9, 30, 33, 'cloth');
  b.box('head', CX - 3, 36, 29, CX + 3, 41, 35, 'skin');
  face(b, 36);

  b.box('extra', CX - 4, 41, 29, CX + 4, 43, 35, 'gold');
  b.voxel('extra', CX, 43, 33, 'goldDark');
  b.voxel('extra', CX - 3, 42, 30, 'gold');
  b.voxel('extra', CX + 3, 42, 30, 'gold');

  b.box('extra', CX - 8, 46, 28, CX + 8, 47, 36, 'halo');
  b.box('extra', CX - 6, 48, 30, CX + 6, 49, 34, 'halo');
  b.voxel('extra', CX, 50, 32, 'white');
}

function buildKing(b) {
  const { torsoY } = buildHumanCore(b, { legW: 3, torsoH: 11, torsoY: 15, headY: 38, headSize: 5 });

  b.box('torso', CX - 8, torsoY + 2, 26, CX + 8, torsoY + 12, 27, 'clothDark');
  b.box('extra', CX - 9, torsoY + 1, 25, CX + 9, torsoY + 14, 26, 'accent');

  b.box('head', CX - 4, 40, 29, CX + 4, 42, 35, 'gold');
  b.box('head', CX - 3, 42, 30, CX + 3, 43, 34, 'plume');
  b.box('torso', CX - 6, torsoY, 28, CX + 6, torsoY + 11, 35, 'metal');
  b.box('torso', CX - 4, torsoY + 3, 29, CX + 4, torsoY + 9, 34, 'cloth');

  b.box('weapon', CX + 10, 10, 33, CX + 11, 38, 34, 'woodDark');
  b.box('extra', CX + 8, 36, 31, CX + 12, 40, 35, 'cloth');
  b.box('extra', CX + 9, 39, 32, CX + 11, 41, 34, 'accent');
  b.box('weapon', CX + 10, 38, 32, CX + 11, 40, 35, 'gold');

  b.box('rightArm', CX + 7, torsoY + 4, 30, CX + 10, torsoY + 10, 33, 'leather');
}

function buildChampion(b) {
  b.box('leftLeg', CX - 7, 6, 28, CX - 3, 16, 34, 'metal');
  b.box('rightLeg', CX + 3, 6, 28, CX + 7, 16, 34, 'metal');
  b.box('torso', CX - 9, 14, 26, CX + 9, 30, 36, 'metal');
  b.box('torso', CX - 6, 18, 28, CX + 6, 28, 34, 'metalDark');
  b.box('torso', CX - 4, 20, 29, CX + 4, 26, 33, 'cloth');

  b.box('leftArm', CX - 13, 16, 27, CX - 9, 28, 34, 'metal');
  b.box('rightArm', CX + 9, 16, 27, CX + 13, 28, 34, 'metal');
  b.box('head', CX - 5, 34, 28, CX + 5, 42, 35, 'metal');
  b.voxel('head', CX, 36, 34, 'metalBright');
  b.box('extra', CX - 2, 42, 30, CX + 2, 46, 33, 'plume');

  b.box('weapon', CX + 11, 8, 32, CX + 14, 26, 36, 'metalDark');
  b.box('weapon', CX + 12, 24, 31, CX + 13, 32, 37, 'metal');
  b.voxel('weapon', CX + 12, 30, 34, 'coal');
}

/** Seated throne king for castle balcony — legs tucked, cape, crown, scepter. */
function buildThrone(b) {
  const CX = 32;
  // Throne seat + back
  b.box('extra', CX - 10, 4, 24, CX + 10, 8, 38, 'woodDark');
  b.box('extra', CX - 9, 8, 24, CX + 9, 28, 28, 'wood');
  b.box('extra', CX - 11, 8, 25, CX - 9, 22, 36, 'woodDark');
  b.box('extra', CX + 9, 8, 25, CX + 11, 22, 36, 'woodDark');
  b.box('extra', CX - 8, 26, 24, CX + 8, 30, 28, 'gold');

  // Seated legs (forward)
  b.box('leftLeg', CX - 7, 6, 32, CX - 3, 14, 38, 'clothDark');
  b.box('rightLeg', CX + 3, 6, 32, CX + 7, 14, 38, 'clothDark');
  b.box('leftLeg', CX - 7, 4, 36, CX - 3, 8, 42, 'leather');
  b.box('rightLeg', CX + 3, 4, 36, CX + 7, 8, 42, 'leather');

  // Torso sitting
  b.box('torso', CX - 8, 14, 28, CX + 8, 30, 36, 'cloth');
  b.box('torso', CX - 7, 16, 29, CX + 7, 28, 35, 'metal');
  b.box('torso', CX - 9, 14, 26, CX + 9, 30, 28, 'clothDark'); // cape
  b.box('torso', CX - 4, 20, 35, CX + 4, 26, 37, 'accent');

  // Arms on rests
  b.box('leftArm', CX - 12, 16, 30, CX - 8, 24, 35, 'cloth');
  b.box('rightArm', CX + 8, 16, 30, CX + 12, 24, 35, 'cloth');
  b.box('leftArm', CX - 12, 14, 32, CX - 9, 17, 35, 'skin');
  b.box('rightArm', CX + 9, 14, 32, CX + 12, 17, 35, 'skin');

  // Head + crown
  b.box('head', CX - 5, 30, 29, CX + 5, 40, 36, 'skin');
  face(b, 30);
  b.box('head', CX - 6, 38, 28, CX + 6, 41, 36, 'gold');
  b.box('extra', CX - 5, 41, 30, CX - 3, 45, 34, 'gold');
  b.box('extra', CX - 1, 41, 30, CX + 1, 46, 34, 'plume');
  b.box('extra', CX + 3, 41, 30, CX + 5, 45, 34, 'gold');

  // Scepter
  b.box('weapon', CX + 11, 8, 33, CX + 13, 36, 35, 'woodDark');
  b.box('weapon', CX + 10, 34, 32, CX + 14, 38, 36, 'gold');
}

function buildEscort(b) {
  const { torsoY } = buildHumanCore(b, {
    legW: 2,
    torsoH: 8,
    torsoY: 14,
    headY: 34,
    headSize: 4,
  });

  b.box('head', CX - 4, 36, 29, CX + 4, 38, 35, 'metal');
  b.box('head', CX - 2, 38, 30, CX + 2, 39, 34, 'plume');

  b.box('leftArm', CX - 11, torsoY + 3, 28, CX - 9, torsoY + 9, 33, 'woodDark');
  b.box('extra', CX - 12, torsoY + 1, 29, CX - 10, torsoY + 7, 32, 'metal');

  b.box('weapon', CX + 8, torsoY, 33, CX + 9, torsoY + 16, 34, 'wood');
  b.voxel('weapon', CX + 9, torsoY + 14, 33, 'metal');
  b.box('torso', CX - 3, torsoY + 4, 35, CX + 3, torsoY + 6, 36, 'accent');
}

const RANK_ALIASES = {
  6: 'vanguard',
  vanguard: 'vanguard',
  7: 'raider',
  raider: 'raider',
  8: 'footman',
  footman: 'footman',
  9: 'legion',
  legion: 'legion',
  10: 'peasant',
  peasant: 'peasant',
  jack: 'assassin',
  assassin: 'assassin',
  queen: 'queen',
  king: 'king',
  marshal: 'king',
  ace: 'champion',
  champion: 'champion',
  escort: 'escort',
  throne: 'throne',
};

const BUILDERS = {
  vanguard: buildVanguard,
  raider: buildRaider,
  footman: buildFootman,
  legion: buildLegion,
  peasant: buildPeasant,
  assassin: buildAssassin,
  queen: buildQueen,
  king: buildKing,
  champion: buildChampion,
  escort: buildEscort,
  throne: buildThrone,
};

/**
 * @param {string|number} rank
 * @param {ColorId} colorId
 * @returns {THREE.Group}
 */
export function buildRankModel(rank, colorId) {
  const key = RANK_ALIASES[String(rank).toLowerCase()] ?? 'footman';
  const builder = new VoxelMeshBuilder(colorId);
  const fn = BUILDERS[key] ?? BUILDERS.footman;
  fn(builder);
  return builder.build();
}

export {
  buildVanguard,
  buildRaider,
  buildFootman,
  buildLegion,
  buildPeasant,
  buildAssassin,
  buildQueen,
  buildKing,
  buildChampion,
  buildEscort,
  buildThrone,
};