import { VoxelMeshBuilder } from './VoxelMesh.js';

/**
 * Minecraft-style chunky silhouettes on a 64³ grid.
 * Limbs are thin and separated so they still read at match-camera distance.
 * Do NOT fill the whole torso as one mega-box — that collapses to a stick in-game.
 */

const CX = 32;
/** Feet on y=0. Character roughly y=0..48. */
const LEG_H = 14;
const BODY_H = 14;
const HEAD = 10;
const ARM_W = 4;
const LEG_W = 4;
const BODY_W = 10;
const BODY_D = 6;

function skinFace(b, y0) {
  b.box('head', CX - 3, y0 + 4, 36, CX - 2, y0 + 5, 36, 'coal');
  b.box('head', CX + 2, y0 + 4, 36, CX + 3, y0 + 5, 36, 'coal');
  b.voxel('head', CX - 2, y0 + 5, 36, 'white');
  b.voxel('head', CX + 2, y0 + 5, 36, 'white');
  b.box('head', CX - 2, y0 + 2, 36, CX + 2, y0 + 2, 36, 'skinShadow');
}

function legs(b, { armored = false } = {}) {
  const mat = armored ? 'metalDark' : 'clothDark';
  const lx0 = CX - BODY_W / 2;
  const lx1 = lx0 + LEG_W - 1;
  const rx1 = CX + BODY_W / 2 - 1;
  const rx0 = rx1 - LEG_W + 1;
  // boots
  b.box('leftLeg', lx0, 0, 29, lx1, 3, 34, 'leatherDark');
  b.box('rightLeg', rx0, 0, 29, rx1, 3, 34, 'leatherDark');
  b.box('leftLeg', lx0, 3, 29, lx1, LEG_H - 1, 34, mat);
  b.box('rightLeg', rx0, 3, 29, rx1, LEG_H - 1, 34, mat);
  return { lx0, lx1, rx0, rx1, legTop: LEG_H };
}

function torso(b, { armored = false } = {}) {
  const y0 = LEG_H;
  const y1 = LEG_H + BODY_H - 1;
  const x0 = CX - BODY_W / 2;
  const x1 = CX + BODY_W / 2 - 1;
  const z0 = 32 - BODY_D / 2;
  const z1 = 32 + BODY_D / 2 - 1;
  b.box('torso', x0, y0, z0, x1, y1, z1, 'cloth');
  if (armored) {
    b.box('torso', x0 + 1, y0 + 2, z0 + 1, x1 - 1, y1 - 1, z1 - 1, 'metal');
  } else {
    b.box('torso', x0 + 1, y0 + 2, z0 + 1, x1 - 1, y1 - 2, z1 - 1, 'clothDark');
  }
  // belt
  b.box('torso', x0, y0 + 2, z0, x1, y0 + 3, z1 + 1, 'leather');
  b.voxel('torso', CX, y0 + 2, z1 + 1, 'gold');
  // pauldrons sticking OUT past body so silhouette is wide
  b.box('torso', x0 - 3, y1 - 3, z0, x0 - 1, y1 + 1, z1, armored ? 'metal' : 'leather');
  b.box('torso', x1 + 1, y1 - 3, z0, x1 + 3, y1 + 1, z1, armored ? 'metal' : 'leather');
  return { y0, y1, x0, x1, z0, z1 };
}

function arms(b, y0, y1, { armored = false } = {}) {
  const mat = armored ? 'metal' : 'cloth';
  const z0 = 30;
  const z1 = 33;
  // left
  b.box('leftArm', CX - BODY_W / 2 - ARM_W - 1, y0 + 1, z0, CX - BODY_W / 2 - 2, y1 - 1, z1, mat);
  b.box('leftArm', CX - BODY_W / 2 - ARM_W - 1, y0 - 1, z0, CX - BODY_W / 2 - 2, y0 + 2, z1, 'leather');
  // right
  b.box('rightArm', CX + BODY_W / 2 + 1, y0 + 1, z0, CX + BODY_W / 2 + ARM_W, y1 - 1, z1, mat);
  b.box('rightArm', CX + BODY_W / 2 + 1, y0 - 1, z0, CX + BODY_W / 2 + ARM_W, y0 + 2, z1, 'leather');
}

function head(b) {
  const y0 = LEG_H + BODY_H;
  const hs = Math.floor(HEAD / 2);
  b.box('head', CX - hs, y0, 29, CX + hs - 1, y0 + HEAD - 1, 36, 'skin');
  skinFace(b, y0);
  return y0;
}

function helmet(b, headY, { tall = false, plume = true, dark = false } = {}) {
  const cap = dark ? 'metalDark' : 'metal';
  const top = headY + HEAD - 1 + (tall ? 3 : 1);
  b.box('head', CX - 6, headY + 2, 28, CX + 5, top, 36, cap);
  b.box('head', CX - 5, headY + 3, 35, CX + 4, headY + 6, 37, cap);
  b.box('head', CX - 3, headY + 4, 37, CX + 2, headY + 5, 38, 'coal');
  if (plume) {
    b.box('head', CX - 2, top, 31, CX + 1, top + 6, 34, 'plume');
    b.box('head', CX - 1, top + 5, 32, CX, top + 8, 33, 'accent');
  }
}

function shield(b, y0, y1) {
  // Big flat shield on left — reads as a plate from camera
  b.box('leftArm', CX - 18, y0 - 1, 27, CX - BODY_W / 2 - ARM_W - 2, y1 + 2, 35, 'woodDark');
  b.box('leftArm', CX - 17, y0, 28, CX - BODY_W / 2 - ARM_W - 3, y1 + 1, 34, 'metal');
  b.box('leftArm', CX - 15, y0 + 3, 29, CX - BODY_W / 2 - ARM_W - 4, y1 - 2, 33, 'cloth');
  b.voxel('leftArm', CX - 14, Math.floor((y0 + y1) / 2), 34, 'accent');
}

function spear(b, y0) {
  const top = y0 + 28;
  b.box('weapon', CX + BODY_W / 2 + ARM_W + 1, y0 - 4, 31, CX + BODY_W / 2 + ARM_W + 2, top, 33, 'wood');
  b.box('weapon', CX + BODY_W / 2 + ARM_W, top - 2, 30, CX + BODY_W / 2 + ARM_W + 3, top + 3, 34, 'metalBright');
}

function baseSoldier(b, { armored = false } = {}) {
  legs(b, { armored });
  const { y0, y1 } = torso(b, { armored });
  arms(b, y0, y1, { armored });
  const headY = head(b);
  return { y0, y1, headY };
}

function buildVanguard(b) {
  const { y0, y1, headY } = baseSoldier(b, {});
  b.box('torso', CX - 3, y0 + 6, 35, CX + 2, y1 - 1, 37, 'accent');
  helmet(b, headY, { plume: true });
  shield(b, y0, y1);
  spear(b, y0);
}

function buildRaider(b) {
  const { y0, y1, headY } = baseSoldier(b, {});
  b.box('torso', CX - 5, y0, 28, CX + 4, y1, 36, 'coal');
  helmet(b, headY, { dark: true, plume: false });
  b.box('weapon', CX + 8, y0, 31, CX + 10, y0 + 7, 34, 'metal');
  b.box('weapon', CX + 9, y0 + 5, 30, CX + 14, y0 + 11, 36, 'metalBright');
  void y1;
}

function buildFootman(b) {
  const { y0, y1, headY } = baseSoldier(b, { armored: true });
  helmet(b, headY, { plume: true });
  shield(b, y0, y1);
  spear(b, y0);
}

function buildLegion(b) {
  const { y0, y1, headY } = baseSoldier(b, { armored: true });
  b.box('torso', CX - 4, y0 + 4, 35, CX + 3, y1 - 2, 37, 'accent');
  helmet(b, headY, { tall: true, plume: true });
  shield(b, y0, y1);
  spear(b, y0);
}

function buildPeasant(b) {
  const { y0, headY } = baseSoldier(b, {});
  b.box('head', CX - 7, headY + 7, 28, CX + 6, headY + 8, 37, 'accent');
  b.box('head', CX - 4, headY + 8, 30, CX + 3, headY + 10, 35, 'accent');
  b.box('weapon', CX + 8, y0 - 2, 31, CX + 9, y0 + 16, 33, 'wood');
  b.box('weapon', CX + 6, y0 + 15, 30, CX + 12, y0 + 17, 34, 'metal');
}

function buildAssassin(b) {
  const { y0, y1, headY } = baseSoldier(b, {});
  b.box('torso', CX - 5, y0, 27, CX + 4, y1, 36, 'coal');
  b.box('head', CX - 6, headY, 28, CX + 5, headY + HEAD, 36, 'coal');
  b.box('head', CX - 4, headY + 3, 35, CX + 3, headY + 6, 38, 'coal');
  b.box('head', CX - 2, headY + 4, 37, CX + 1, headY + 5, 38, 'accent');
  b.box('weapon', CX - 14, y0 + 2, 31, CX - 11, y0 + 8, 33, 'metalBright');
  b.box('weapon', CX + 10, y0 + 2, 31, CX + 13, y0 + 8, 33, 'metalBright');
}

function buildQueen(b) {
  const { y0, y1, headY } = baseSoldier(b, {});
  b.box('torso', CX - 6, y0, 27, CX + 5, y1 + 2, 36, 'cloth');
  b.box('torso', CX - 5, y1 - 4, 28, CX + 4, y1 + 2, 35, 'accent');
  b.box('head', CX - 5, headY + HEAD - 2, 28, CX + 4, headY + HEAD, 36, 'gold');
  b.voxel('head', CX - 3, headY + HEAD, 30, 'gold');
  b.voxel('head', CX, headY + HEAD + 1, 32, 'goldDark');
  b.voxel('head', CX + 3, headY + HEAD, 30, 'gold');
  b.box('extra', CX - 8, headY + HEAD + 2, 28, CX + 7, headY + HEAD + 3, 37, 'halo');
  b.box('weapon', CX + 9, 4, 31, CX + 10, 40, 33, 'woodDark');
  b.box('weapon', CX + 8, 38, 30, CX + 11, 42, 34, 'gold');
  void y0;
}

function buildKing(b) {
  const { y0, y1, headY } = baseSoldier(b, { armored: true });
  b.box('torso', CX - 8, y0, 24, CX + 7, y1 + 2, 28, 'clothDark');
  b.box('torso', CX - 3, y0 + 5, 35, CX + 2, y1 - 2, 37, 'gold');
  b.box('head', CX - 6, headY + HEAD - 2, 27, CX + 5, headY + HEAD, 36, 'gold');
  b.box('head', CX - 5, headY + HEAD, 29, CX - 3, headY + HEAD + 3, 34, 'gold');
  b.box('head', CX - 1, headY + HEAD, 29, CX, headY + HEAD + 4, 34, 'plume');
  b.box('head', CX + 2, headY + HEAD, 29, CX + 4, headY + HEAD + 3, 34, 'gold');
  // Spear only — no cloth banner / flag on the shaft.
  b.box('weapon', CX + 10, 2, 31, CX + 11, 42, 33, 'woodDark');
  b.box('weapon', CX + 9, 38, 30, CX + 12, 42, 34, 'metal');
  void y0;
  void y1;
}

function buildChampion(b) {
  const { y0, y1, headY } = baseSoldier(b, { armored: true });
  b.box('torso', CX - 7, y0, 27, CX + 6, y1, 36, 'metal');
  helmet(b, headY, { tall: true, plume: true });
  shield(b, y0, y1);
  b.box('weapon', CX + 11, y0 - 4, 30, CX + 14, y0 + 10, 35, 'metalDark');
  b.box('weapon', CX + 10, y0 + 8, 29, CX + 15, y0 + 15, 37, 'metal');
}

function buildEscort(b) {
  const { y0, y1, headY } = baseSoldier(b, { armored: true });
  helmet(b, headY, { plume: true });
  shield(b, y0, y1);
  spear(b, y0);
  b.box('torso', CX - 3, y0 + 5, 35, CX + 2, y0 + 8, 37, 'accent');
}

/** Seated king — clear cape / crown / face, not a white slab. */
function buildThrone(b) {
  // Seat
  b.box('extra', CX - 10, 0, 24, CX + 9, 5, 40, 'woodDark');
  b.box('extra', CX - 9, 5, 24, CX + 8, 26, 28, 'wood');
  b.box('extra', CX - 10, 5, 26, CX - 8, 22, 38, 'woodDark');
  b.box('extra', CX + 7, 5, 26, CX + 9, 22, 38, 'woodDark');

  // Legs forward
  b.box('leftLeg', CX - 7, 3, 33, CX - 3, 12, 40, 'clothDark');
  b.box('rightLeg', CX + 2, 3, 33, CX + 6, 12, 40, 'clothDark');
  b.box('leftLeg', CX - 7, 1, 38, CX - 3, 4, 44, 'leather');
  b.box('rightLeg', CX + 2, 1, 38, CX + 6, 4, 44, 'leather');

  // Body + red cape (team cloth)
  b.box('torso', CX - 7, 10, 29, CX + 6, 28, 37, 'cloth');
  b.box('torso', CX - 6, 12, 30, CX + 5, 26, 35, 'metal');
  b.box('torso', CX - 9, 8, 24, CX + 8, 28, 29, 'clothDark');
  // thin fur trim only
  b.box('torso', CX - 8, 27, 24, CX + 7, 29, 30, 'white');
  b.box('torso', CX - 3, 16, 36, CX + 2, 22, 38, 'gold');

  // Arms
  b.box('leftArm', CX - 12, 12, 31, CX - 8, 22, 35, 'cloth');
  b.box('rightArm', CX + 7, 12, 31, CX + 11, 22, 35, 'cloth');
  b.box('leftArm', CX - 12, 10, 32, CX - 9, 13, 35, 'skin');
  b.box('rightArm', CX + 8, 10, 32, CX + 11, 13, 35, 'skin');

  // Head + crown
  b.box('head', CX - 5, 28, 29, CX + 4, 38, 36, 'skin');
  skinFace(b, 28);
  b.box('head', CX - 6, 36, 28, CX + 5, 38, 36, 'gold');
  b.box('head', CX - 5, 38, 30, CX - 3, 42, 34, 'gold');
  b.box('head', CX - 1, 38, 30, CX, 43, 34, 'plume');
  b.box('head', CX + 2, 38, 30, CX + 4, 42, 34, 'gold');

  // Scepter
  b.box('weapon', CX + 11, 4, 32, CX + 12, 36, 34, 'woodDark');
  b.box('weapon', CX + 10, 34, 31, CX + 13, 38, 36, 'gold');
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

export function buildRankModel(rank, colorId) {
  const key = RANK_ALIASES[String(rank).toLowerCase()] ?? 'footman';
  const builder = new VoxelMeshBuilder(colorId);
  (BUILDERS[key] ?? BUILDERS.footman)(builder);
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
