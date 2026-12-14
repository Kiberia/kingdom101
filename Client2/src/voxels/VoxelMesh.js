import * as THREE from 'three';
import { mergeGeometries } from 'three/examples/jsm/utils/BufferGeometryUtils.js';
import { createMaterialSet } from './palette.js';

export const GRID_SIZE = 64;

export const PART_NAMES = [
  'torso',
  'head',
  'leftLeg',
  'rightLeg',
  'leftArm',
  'rightArm',
  'weapon',
  'extra',
];

/** Grid-space rotation pivots (voxel coords). Feet center is (32, 0, 32). */
export const PART_PIVOTS = {
  torso: new THREE.Vector3(32, 21, 32),
  head: new THREE.Vector3(32, 33, 32),
  leftLeg: new THREE.Vector3(28, 14, 32),
  rightLeg: new THREE.Vector3(35, 14, 32),
  leftArm: new THREE.Vector3(24, 26, 32),
  rightArm: new THREE.Vector3(39, 26, 32),
  weapon: new THREE.Vector3(40, 20, 32),
  extra: new THREE.Vector3(32, 20, 32),
};

/** Shift so model origin = feet at ground center (not grid corner). */
export const MODEL_ORIGIN = new THREE.Vector3(32, 0, 32);

const _matrix = new THREE.Matrix4();
const _box = new THREE.BoxGeometry(1, 1, 1);

/**
 * Places unit cubes on a 64³ grid and merges geometry per part + material.
 */
export class VoxelMeshBuilder {
  /**
   * @param {import('./palette.js').ColorId} colorId
   */
  constructor(colorId) {
    this.colorId = colorId;
    this.materials = createMaterialSet(colorId);
    /** @type {Record<string, Map<string, Array<{x:number,y:number,z:number}>>>} */
    this._layers = {};
    for (const name of PART_NAMES) {
      this._layers[name] = new Map();
    }
  }

  /**
   * @param {string} part
   * @param {number} x
   * @param {number} y
   * @param {number} z
   * @param {string} materialKey
   */
  voxel(part, x, y, z, materialKey) {
    if (x < 0 || y < 0 || z < 0 || x >= GRID_SIZE || y >= GRID_SIZE || z >= GRID_SIZE) {
      return;
    }
    const layer = this._layers[part];
    if (!layer) return;
    let list = layer.get(materialKey);
    if (!list) {
      list = [];
      layer.set(materialKey, list);
    }
    list.push({ x, y, z });
  }

  /**
   * Filled axis-aligned box [x0,x1] etc inclusive.
   */
  box(part, x0, y0, z0, x1, y1, z1, materialKey) {
    for (let y = y0; y <= y1; y++) {
      for (let z = z0; z <= z1; z++) {
        for (let x = x0; x <= x1; x++) {
          this.voxel(part, x, y, z, materialKey);
        }
      }
    }
  }

  /**
   * @returns {THREE.Group}
   */
  build() {
    const root = new THREE.Group();
    root.name = 'VoxelUnit';

    for (const partName of PART_NAMES) {
      const partGroup = new THREE.Group();
      partGroup.name = partName;
      const pivot = PART_PIVOTS[partName] ?? new THREE.Vector3(32, 32, 32);
      // Keep limb pivots for animation, but subtract MODEL_ORIGIN so the
      // unit stands on (0,0,0) instead of being shifted +32,+32 on XZ.
      partGroup.position.copy(pivot).sub(MODEL_ORIGIN);

      const matMap = this._layers[partName];
      for (const [materialKey, voxels] of matMap.entries()) {
        const material = this.materials[materialKey];
        if (!material || voxels.length === 0) continue;

        const geometries = [];
        for (const { x, y, z } of voxels) {
          const lx = x - pivot.x + 0.5;
          const ly = y - pivot.y + 0.5;
          const lz = z - pivot.z + 0.5;
          _matrix.makeTranslation(lx, ly, lz);
          const geom = _box.clone();
          geom.applyMatrix4(_matrix);
          geometries.push(geom);
        }

        const merged = mergeGeometries(geometries, false);
        for (const g of geometries) g.dispose();

        if (!merged) continue;
        merged.computeVertexNormals();
        const mesh = new THREE.Mesh(merged, material);
        mesh.castShadow = true;
        mesh.receiveShadow = true;
        mesh.name = `${partName}_${materialKey}`;
        partGroup.add(mesh);
      }

      root.add(partGroup);
    }

    return root;
  }
}