import * as THREE from 'three';
import { UnitActor } from './voxels/UnitActor.js';

const canvas = document.getElementById('c');
const renderer = new THREE.WebGLRenderer({ canvas, antialias: true });
renderer.setPixelRatio(1);
renderer.setSize(1400, 900, false);
renderer.setClearColor(0x3a4550);

const scene = new THREE.Scene();
scene.add(new THREE.HemisphereLight(0xffffff, 0x445544, 0.9));
const sun = new THREE.DirectionalLight(0xfff5e0, 1.15);
sun.position.set(5, 10, 6);
scene.add(sun);

const cam = new THREE.PerspectiveCamera(32, 1400 / 900, 0.1, 100);
cam.position.set(0, 3.2, 14);
cam.lookAt(0, 1.2, 0);

const ground = new THREE.Mesh(
  new THREE.BoxGeometry(30, 0.2, 18),
  new THREE.MeshLambertMaterial({ color: 0x5a6a50 }),
);
ground.position.y = -0.1;
scene.add(ground);

const ranks = ['6', '7', '8', '9', '10', 'jack', 'queen', 'king', 'ace', 'escort', 'throne'];
const actors = [];
let i = 0;
for (const r of ranks) {
  for (const c of ['red', 'blue']) {
    const seated = r === 'throne';
    const a = new UnitActor(r, c, 1, { seated, escort: r === 'escort' });
    const col = i % 6;
    const row = Math.floor(i / 6);
    a.root.position.set((col - 2.5) * 2.6, 0, (row - 1.2) * 3.2);
    a.setMoving(!seated);
    a.facePlayer(1, 1);
    scene.add(a.root);
    actors.push(a);
    i++;
  }
}

let t = 0;
function frame(now) {
  const dt = Math.min(0.05, (now - (frame._last || now)) / 1000);
  frame._last = now;
  t += dt;
  for (const a of actors) a.update(dt);
  renderer.render(scene, cam);
  if (t < 0.9) requestAnimationFrame(frame);
  else window.__done = true;
}
requestAnimationFrame(frame);
