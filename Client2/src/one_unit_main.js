import * as THREE from 'three';
import { UnitActor } from './voxels/UnitActor.js';
const canvas = document.getElementById('c');
const renderer = new THREE.WebGLRenderer({ canvas, antialias: true });
renderer.setSize(1000, 800, false);
renderer.setClearColor(0x88aacc);
const scene = new THREE.Scene();
scene.add(new THREE.AmbientLight(0xffffff, 0.7));
const sun = new THREE.DirectionalLight(0xffffff, 1.1);
sun.position.set(2, 5, 3);
scene.add(sun);
const cam = new THREE.PerspectiveCamera(40, 1000 / 800, 0.05, 80);
// Eye-level three-quarter view — NOT top-down
cam.position.set(4.5, 2.2, 5.5);
cam.lookAt(0, 1.7, 0);
const a = new UnitActor('8', 'red', 1, {});
a.setMoving(false);
a.facePlayer(1, 1);
a.root.rotation.y = Math.PI * 0.15;
a.update(0);
scene.add(a.root);
const g = new THREE.Mesh(
  new THREE.BoxGeometry(6, 0.08, 6),
  new THREE.MeshLambertMaterial({ color: 0x4a7a3a }),
);
g.position.y = -0.04;
scene.add(g);
// reference person height marker
const pole = new THREE.Mesh(
  new THREE.BoxGeometry(0.08, 4, 0.08),
  new THREE.MeshBasicMaterial({ color: 0xffff00 }),
);
pole.position.set(-2.2, 2, 0);
scene.add(pole);
renderer.render(scene, cam);
window.__done = true;
