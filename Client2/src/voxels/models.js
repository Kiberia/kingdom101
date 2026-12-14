import { VoxelMeshBuilder } from './VoxelMesh.js';

const CX = 32;

/** @typedef {import('./palette.js').ColorId} ColorId */

function boots(b, part, x0, x1, z0, z1) {
  b.box(part, x0, 4, z0, x1, 6, z1, 'leatherDark');
  b.box(part, x0, 7, z0, x1, 7, z1, 'leather');
  b.box(part, x0, 5, z1, x1, 6, z1 + 1, 'leatherDark'); // toe
}

function face(b, yBase) {
  b.box('head', CX - 1, yBase + 4, 38, CX + 1, yBase + 5, 38, 'coal');
  b.voxel('head', CX - 2, yBase + 5, 38, 'skin');
  b.voxel('head', CX + 2, yBase + 5, 38, 'skin');
  b.voxel('head', CX, yBase + 3, 38, 'skinShadow');
  b.box('head', CX - 2, yBase + 2, 38, CX + 2, yBase + 2, 38, 'skinShadow'); // mouth line
}

/** Metal helm with visor slit + optional plume. */
function helmet(b, headY, { tall = false, plume = true, dark = false } = {}) {
  const cap = dark ? 'metalDark' : 'metal';
  b.box('head', CX - 5, headY + 2, 28, CX + 5, headY + (tall ? 7 : 5), 36, cap);
  b.box('head', CX - 4, headY + 1, 29, CX + 4, headY + 3, 35, 'metalDark');
  // Visor band + eye slit
  b.box('head', CX - 4, headY + 3, 36, CX + 4, headY + 5, 37, cap);
  b.box('head', CX - 2, headY + 4, 37, CX + 2, headY + 4, 38, 'coal');
  // Cheek guards
  b.box('head', CX - 5, headY + 1, 31, CX - 4, headY + 4, 35, 'metalDark');
  b.box('head', CX + 4, headY + 1, 31, CX + 5, headY + 4, 35, 'metalDark');
  if (plume) {
    b.box('extra', CX - 1, headY + (tall ? 7 : 5), 31, CX + 1, headY + (tall ? 12 : 9), 34, 'plume');
    b.voxel('extra', CX, headY + (tall ? 11 : 8), 33, 'accent');
  }
}

/** Round / heater shield on left arm. */
function shield(b, torsoY, { kite = false } = {}) {
  const y0 = torsoY + (kite ? 0 : 2);
  const y1 = torsoY + (kite ? 12 : 10);
  b.box('leftArm', CX - 14, y0, 27, CX - 10, y1, 34, 'woodDark');
  b.box('extra', CX - 15, y0 + 1, 28, CX - 11, y1 - 1, 33, 'metal');
  b.box('extra', CX - 14, y0 + 3, 29, CX - 12, y1 - 3, 32, 'cloth');
  b.voxel('extra', CX - 13, Math.floor((y0 + y1) / 2), 33, 'accent');
  if (kite) {
    b.box('leftArm', CX - 13, y1 - 1, 29, CX - 11, y1 + 2, 32, 'metalDark');
  }
}

/** Vertical spear / pike in right hand. */
function spear(b, torsoY, { long = false } = {}) {
  const top = torsoY + (long ? 26 : 20);
  b.box('weapon', CX + 9, torsoY - 2, 33, CX + 10, top, 34, 'wood');
  b.box('weapon', CX + 9, top - 2, 32, CX + 10, top + 2, 35, 'metalBright');
  b.voxel('weapon', CX + 9, top + 2, 33, 'metal');
  b.box('weapon', CX + 8, torsoY + 4, 32, CX + 11, torsoY + 6, 35, 'leather'); // grip wrap
}

function buildHumanCore(b, opts = {}) {
  const {
    legW = 3,
    torsoH = 10,
    torsoY = 16,
    headY = 38,
    headSize = 5,
    armored = false,
  } = opts;

  const lx0 = CX - 6;
  const lx1 = CX - 6 + legW - 1;
  const rx0 = CX + 6 - legW + 1;
  const rx1 = CX + 6;

  boots(b, 'leftLeg', lx0, lx1, 29, 33);
  boots(b, 'rightLeg', rx0, rx1, 29, 33);
  b.box('leftLeg', lx0, 8, 29, lx1, 15, 33, armored ? 'metalDark' : 'clothDark');
  b.box('rightLeg', rx0, 8, 29, rx1, 15, 33, armored ? 'metalDark' : 'clothDark');
  // Knee plates
  b.box('leftLeg', lx0 - 1, 11, 30, lx1 + 1, 13, 33, armored ? 'metal' : 'leather');
  b.box('rightLeg', rx0 - 1, 11, 30, rx1 + 1, 13, 33, armored ? 'metal' : 'leather');

  b.box('torso', CX - 5, torsoY, 28, CX + 5, torsoY + torsoH, 35, 'cloth');
  b.box('torso', CX - 5, torsoY + torsoH - 2, 28, CX + 5, torsoY + torsoH, 35, 'clothDark');
  // Belt + buckle
  b.box('torso', CX - 6, torsoY + 2, 28, CX + 6, torsoY + 4, 36, 'leather');
  b.voxel('torso', CX, torsoY + 3, 36, 'gold');
  // Shoulder pads
  b.box('torso', CX - 8, torsoY + torsoH - 3, 29, CX - 5, torsoY + torsoH + 1, 34, armored ? 'metal' : 'leather');
  b.box('torso', CX + 5, torsoY + torsoH - 3, 29, CX + 8, torsoY + torsoH + 1, 34, armored ? 'metal' : 'leather');
  // Neck / collar
  b.box('torso', CX - 2, torsoY + torsoH, 30, CX + 2, torsoY + torsoH + 2, 34, 'clothDark');

  b.box('leftArm', CX - 10, torsoY + 4, 29, CX - 7, torsoY + 11, 33, 'cloth');
  b.box('rightArm', CX + 7, torsoY + 4, 29, CX + 10, torsoY + 11, 33, 'cloth');
  // Gloves
  b.box('leftArm', CX - 10, torsoY + 2, 30, CX - 7, torsoY + 4, 33, 'leather');
  b.box('rightArm', CX + 7, torsoY + 2, 30, CX + 10, torsoY + 4, 33, 'leather');
  b.voxel('leftArm', CX - 10, torsoY + 3, 31, 'leatherDark');
  b.voxel('rightArm', CX + 10, torsoY + 3, 31, 'leatherDark');

  const hs = Math.floor(headSize / 2);
  b.box('head', CX - hs, headY, 29, CX + hs, headY + headSize, 35, 'skin');
  face(b, headY);

  return { torsoY, headY };
}

function buildVanguard(b) {
  const { torsoY, headY } = buildHumanCore(b, {
    legW: 2,
    torsoH: 9,
    torsoY: 17,
    headY: 37,
    headSize: 5,
  });

  b.box('torso', CX - 3, torsoY + 6, 35, CX + 3, torsoY + 10, 37, 'accent');
  b.box('torso', CX - 4, torsoY + 4, 27, CX + 4, torsoY + 9, 28, 'leather'); // backpack
  helmet(b, headY, { plume: true });
  b.box('extra', CX + 4, headY + 5, 34, CX + 6, headY + 9, 36, 'gold'); // horn
  shield(b, torsoY);
  spear(b, torsoY);
}

function buildRaider(b) {
  const { torsoY, headY } = buildHumanCore(b, {
    legW: 2,
    torsoH: 8,
    torsoY: 18,
    headY: 36,
    headSize: 4,
  });

  b.box('torso', CX - 5, 19, 27, CX + 5, 29, 37, 'coal');
  b.box('torso', CX - 3, 22, 29, CX + 3, 27, 35, 'clothDark');
  b.box('torso', CX - 6, 21, 28, CX - 4, 28, 34, 'leather'); // bandolier
  helmet(b, headY, { dark: true, plume: false });
  b.box('extra', CX - 6, headY + 2, 30, CX - 5, headY + 5, 34, 'leather'); // ear flap
  b.box('extra', CX + 5, headY + 2, 30, CX + 6, headY + 5, 34, 'leather');
  // Cleaver
  b.box('weapon', CX + 9, torsoY + 2, 33, CX + 11, torsoY + 8, 35, 'metal');
  b.box('weapon', CX + 10, torsoY + 6, 32, CX + 14, torsoY + 10, 36, 'metalBright');
  b.box('weapon', CX + 9, torsoY, 33, CX + 10, torsoY + 3, 34, 'woodDark');
}

function buildFootman(b) {
  const { torsoY, headY } = buildHumanCore(b, {
    legW: 3,
    torsoH: 10,
    torsoY: 16,
    headY: 38,
    headSize: 5,
    armored: true,
  });

  b.box('torso', CX - 6, torsoY + 1, 28, CX + 6, torsoY + 9, 35, 'metal');
  helmet(b, headY, { plume: true });
  shield(b, torsoY);
  spear(b, torsoY, { long: true });
}

function buildLegion(b) {
  const { torsoY, headY } = buildHumanCore(b, {
    legW: 3,
    torsoH: 11,
    torsoY: 15,
    headY: 38,
    headSize: 5,
    armored: true,
  });

  b.box('torso', CX - 7, torsoY, 27, CX + 7, torsoY + 12, 36, 'metal');
  b.box('torso', CX - 5, torsoY + 2, 28, CX + 5, torsoY + 10, 35, 'cloth');
  b.box('torso', CX - 4, torsoY + 4, 36, CX + 4, torsoY + 8, 37, 'accent'); // tabard
  b.box('leftArm', CX - 11, torsoY + 1, 28, CX - 7, torsoY + 12, 34, 'metal');
  b.box('rightArm', CX + 7, torsoY + 1, 28, CX + 11, torsoY + 12, 34, 'metal');
  helmet(b, headY, { tall: true, plume: true });
  shield(b, torsoY, { kite: true });
  spear(b, torsoY, { long: true });
}

function buildPeasant(b) {
  const { torsoY, headY } = buildHumanCore(b, {
    legW: 3,
    torsoH: 9,
    torsoY: 17,
    headY: 37,
    headSize: 5,
  });

  b.box('torso', CX - 5, 18, 28, CX + 5, 28, 35, 'cloth');
  b.box('torso', CX - 4, 24, 29, CX + 4, 26, 34, 'clothDark');
  b.box('torso', CX - 3, 19, 35, CX + 3, 23, 36, 'leather'); // apron
  // Straw hat
  b.box('extra', CX - 6, headY + 3, 28, CX + 6, headY + 4, 36, 'accent');
  b.box('extra', CX - 3, headY + 4, 30, CX + 3, headY + 6, 34, 'accent');
  // Pitchfork
  b.box('weapon', CX + 9, torsoY, 32, CX + 10, torsoY + 14, 33, 'wood');
  b.box('weapon', CX + 7, torsoY + 13, 31, CX + 12, torsoY + 14, 34, 'metal');
  b.voxel('weapon', CX + 7, torsoY + 14, 32, 'metalBright');
  b.voxel('weapon', CX + 12, torsoY + 14, 32, 'metalBright');
  b.voxel('weapon', CX + 9, torsoY + 15, 32, 'metalBright');
}

function buildAssassin(b) {
  const { torsoY, headY } = buildHumanCore(b, {
    legW: 2,
    torsoH: 8,
    torsoY: 19,
    headY: 36,
    headSize: 4,
  });

  b.box('torso', CX - 5, 19, 27, CX + 5, 30, 36, 'coal');
  b.box('torso', CX - 3, 21, 28, CX + 3, 29, 35, 'clothDark');
  // Hood + mask
  b.box('head', CX - 5, headY, 28, CX + 5, headY + 6, 36, 'coal');
  b.box('head', CX - 4, headY + 1, 36, CX + 4, headY + 4, 38, 'coal');
  b.box('head', CX - 2, headY + 3, 37, CX + 2, headY + 3, 38, 'accent'); // eye slit glow
  b.box('extra', CX - 7, torsoY + 2, 27, CX - 5, torsoY + 10, 35, 'coal'); // cape wing
  b.box('extra', CX + 5, torsoY + 2, 27, CX + 7, torsoY + 10, 35, 'coal');
  // Twin daggers
  b.box('weapon', CX - 12, torsoY + 2, 33, CX - 10, torsoY + 8, 34, 'metalBright');
  b.box('weapon', CX + 10, torsoY + 1, 33, CX + 12, torsoY + 7, 34, 'metalBright');
  b.voxel('weapon', CX - 11, torsoY + 1, 33, 'leather');
  b.voxel('weapon', CX + 11, torsoY, 33, 'leather');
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
  const { torsoY, headY } = buildHumanCore(b, {
    legW: 3,
    torsoH: 11,
    torsoY: 15,
    headY: 38,
    headSize: 5,
    armored: true,
  });

  b.box('torso', CX - 8, torsoY + 2, 26, CX + 8, torsoY + 12, 27, 'clothDark'); // cape
  b.box('extra', CX - 9, torsoY + 1, 25, CX + 9, torsoY + 14, 26, 'accent');
  b.box('torso', CX - 6, torsoY, 28, CX + 6, torsoY + 11, 35, 'metal');
  b.box('torso', CX - 4, torsoY + 3, 29, CX + 4, torsoY + 9, 34, 'cloth');
  b.box('torso', CX - 3, torsoY + 5, 35, CX + 3, torsoY + 9, 37, 'gold'); // chest crest
  // Crown
  b.box('head', CX - 5, headY + 3, 28, CX + 5, headY + 5, 36, 'gold');
  b.box('extra', CX - 5, headY + 5, 30, CX - 3, headY + 8, 34, 'gold');
  b.box('extra', CX - 1, headY + 5, 30, CX + 1, headY + 9, 34, 'plume');
  b.box('extra', CX + 3, headY + 5, 30, CX + 5, headY + 8, 34, 'gold');
  // Banner staff
  b.box('weapon', CX + 10, 8, 33, CX + 11, 40, 34, 'woodDark');
  b.box('extra', CX + 7, 34, 30, CX + 13, 40, 36, 'cloth');
  b.box('extra', CX + 8, 37, 31, CX + 12, 39, 35, 'accent');
  b.box('weapon', CX + 9, 38, 32, CX + 12, 41, 35, 'gold');
}

function buildChampion(b) {
  const { torsoY, headY } = buildHumanCore(b, {
    legW: 4,
    torsoH: 12,
    torsoY: 14,
    headY: 36,
    headSize: 6,
    armored: true,
  });

  b.box('torso', CX - 9, torsoY, 26, CX + 9, torsoY + 14, 36, 'metal');
  b.box('torso', CX - 6, torsoY + 3, 28, CX + 6, torsoY + 11, 34, 'metalDark');
  b.box('torso', CX - 4, torsoY + 5, 29, CX + 4, torsoY + 9, 33, 'cloth');
  b.box('leftArm', CX - 14, torsoY + 1, 27, CX - 9, torsoY + 13, 34, 'metal');
  b.box('rightArm', CX + 9, torsoY + 1, 27, CX + 14, torsoY + 13, 34, 'metal');
  helmet(b, headY, { tall: true, plume: true });
  // Greatshield
  shield(b, torsoY, { kite: true });
  b.box('extra', CX - 16, torsoY + 2, 27, CX - 14, torsoY + 14, 34, 'metalDark');
  // Maul
  b.box('weapon', CX + 12, torsoY - 4, 32, CX + 14, torsoY + 10, 36, 'metalDark');
  b.box('weapon', CX + 11, torsoY + 8, 30, CX + 15, torsoY + 14, 38, 'metal');
  b.voxel('weapon', CX + 13, torsoY + 12, 34, 'coal');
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

  // Torso sitting — cape, fur trim, crest (reference king)
  b.box('torso', CX - 8, 14, 28, CX + 8, 30, 36, 'cloth');
  b.box('torso', CX - 7, 16, 29, CX + 7, 28, 35, 'metal');
  b.box('torso', CX - 10, 12, 24, CX + 10, 30, 28, 'clothDark'); // cape
  b.box('torso', CX - 10, 28, 24, CX + 10, 31, 29, 'white'); // fur collar
  b.box('torso', CX - 4, 20, 35, CX + 4, 26, 37, 'accent');
  b.box('torso', CX - 2, 22, 36, CX + 2, 25, 38, 'gold');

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
  const { torsoY, headY } = buildHumanCore(b, {
    legW: 2,
    torsoH: 8,
    torsoY: 14,
    headY: 34,
    headSize: 4,
    armored: true,
  });

  helmet(b, headY, { plume: true });
  shield(b, torsoY);
  spear(b, torsoY);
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