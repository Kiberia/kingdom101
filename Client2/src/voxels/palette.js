import * as THREE from 'three';

/** @typedef {'yellow'|'green'|'blue'|'red'} ColorId */

export const COLOR_IDS = ['yellow', 'green', 'blue', 'red'];

/** Team paint ramps — primary tabard / plume, darker shade, bright accent. */
export const TEAM_PALETTE = {
  yellow: {
    cloth: 0xf4c430,
    clothDark: 0xc49a18,
    accent: 0xffe566,
    plume: 0xffdd44,
  },
  green: {
    cloth: 0x3daa4a,
    clothDark: 0x2a7a35,
    accent: 0x5fd96e,
    plume: 0x48c858,
  },
  blue: {
    cloth: 0x3b7ddd,
    clothDark: 0x2558a8,
    accent: 0x5ca8ff,
    plume: 0x4a90e8,
  },
  red: {
    cloth: 0xd64545,
    clothDark: 0x9c2f2f,
    accent: 0xff6b6b,
    plume: 0xe85050,
  },
};

/** Shared fantasy voxel paints (not team-tinted). */
export const SHARED_PALETTE = {
  skin: 0xffc9a0,
  skinShadow: 0xe0a878,
  hair: 0x5c4033,
  metal: 0xb8c4d0,
  metalDark: 0x7a8898,
  metalBright: 0xe8f0f8,
  wood: 0x8b5a2b,
  woodDark: 0x5c3d1e,
  leather: 0x7a5230,
  leatherDark: 0x4a321e,
  bone: 0xe8dcc8,
  coal: 0x2a2a30,
  gold: 0xffc840,
  goldDark: 0xc99818,
  white: 0xf0f0f0,
  halo: 0xfff8c8,
};

/**
 * Material slot keys used by voxel models.
 * `cloth` / `clothDark` / `accent` / `plume` receive team colors.
 */
export const MATERIAL_SLOTS = [
  'skin',
  'skinShadow',
  'hair',
  'metal',
  'metalDark',
  'metalBright',
  'wood',
  'woodDark',
  'leather',
  'leatherDark',
  'cloth',
  'clothDark',
  'accent',
  'plume',
  'bone',
  'coal',
  'gold',
  'goldDark',
  'white',
  'halo',
];

/**
 * @param {ColorId} colorId
 * @returns {Record<string, THREE.MeshStandardMaterial>}
 */
export function createMaterialSet(colorId) {
  const team = TEAM_PALETTE[colorId] ?? TEAM_PALETTE.yellow;
  const shared = SHARED_PALETTE;

  const defs = {
    skin: shared.skin,
    skinShadow: shared.skinShadow,
    hair: shared.hair,
    metal: shared.metal,
    metalDark: shared.metalDark,
    metalBright: shared.metalBright,
    wood: shared.wood,
    woodDark: shared.woodDark,
    leather: shared.leather,
    leatherDark: shared.leatherDark,
    cloth: team.cloth,
    clothDark: team.clothDark,
    accent: team.accent,
    plume: team.plume,
    bone: shared.bone,
    coal: shared.coal,
    gold: shared.gold,
    goldDark: shared.goldDark,
    white: shared.white,
    halo: shared.halo,
  };

  /** @type {Record<string, THREE.MeshStandardMaterial>} */
  const materials = {};
  for (const key of MATERIAL_SLOTS) {
    const color = defs[key];
    materials[key] = new THREE.MeshLambertMaterial({
      color,
      flatShading: true,
      emissive: 0x000000,
    });
    materials[key].name = key;
  }
  return materials;
}