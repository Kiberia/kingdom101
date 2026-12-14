import { GameApp } from './game/GameApp.js';
import { prewarmAll } from './voxels/cache.js';

const canvas = document.getElementById('game-canvas');
const hudRoot = document.getElementById('hud');
const menuRoot = document.getElementById('menu');

// Build voxel prototypes off the critical path of the first spawn wave.
try {
  prewarmAll();
} catch (e) {
  console.warn('voxel prewarm', e);
}

const app = new GameApp({ canvas, hudRoot, menuRoot });
app.start();
// Dev probe for scale checks (bot screenshots / console)
window.__gameApp = app;

window.addEventListener('beforeunload', () => app.dispose());

// HMR alone leaves the old FieldScene/units alive — force a full reload.
if (import.meta.hot) {
  import.meta.hot.accept(() => {
    location.reload();
  });
}
