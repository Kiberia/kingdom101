import { FieldScene } from './FieldScene.js';
import { UnitRegistry } from './UnitRegistry.js';
import { MatchSession } from '../net/MatchSession.js';
import { Hud, buildMenu } from '../ui/Hud.js';
import { UnitActor } from '../voxels/UnitActor.js';

export class GameApp {
  constructor({ canvas, hudRoot, menuRoot }) {
    this.canvas = canvas;
    this.hudRoot = hudRoot;
    this.menuRoot = menuRoot;
    this.scene = new FieldScene(canvas);
    this.registry = new UnitRegistry();
    this.session = null;
    this.hud = null;
    this.menu = null;
    this._running = false;
    this._lastDamage1 = 0;
    this._lastDamage2 = 0;
    this._damageReady = false;
    this._loop = this._loop.bind(this);
  }

  start() {
    this.menu = buildMenu(this.menuRoot, {
      onStart: (opts) => this._join(opts),
    });
    this._running = true;
    requestAnimationFrame(this._loop);
  }

  async _join({ name, serverHttp, vsBot, setStatus }) {
    this._lastJoin = { name, serverHttp, vsBot };
    if (this.session) this.session.stop();
    this.session = new MatchSession();
    this.session.onError = (msg, code) => {
      const text = typeof msg === 'string' ? msg : MatchSession.formatServerError(code || msg);
      if (this.hud) this.hud.showError(code || text);
      else setStatus?.(text);
    };
    this.session.onAssign = (assign) => {
      setStatus?.('Комната найдена');
      this.menu?.hide();
      this.registry.reset();
      this.scene.resetUnits();
      this.scene.applyField(assign);
      // Build every deck unit off-camera before the first wave (teleport on spawn).
      setStatus?.('Сборка армии…');
      this.scene.warmUnitPool();
      if (!this.hud) {
        this.hud = new Hud(this.hudRoot, {
          onPlay: (color, rank, orderColor) => {
            try {
              this.session.playCard(color, rank, orderColor);
            } catch (e) {
              this.hud.showError(String(e.message || e));
            }
          },
          onDraw: () => {
            try {
              this.session.drawCard();
            } catch (e) {
              this.hud.showError(String(e.message || e));
            }
          },
          onRematch: () => this._rematch(),
          onMenu: () => this._backToMenu(),
        });
      } else {
        this.hud.setRematchVisible(false);
      }
      this.hud.setPlayerNames(namesFromAssign(assign, name, this.session.playerId));
      // Server opens the match (and hourglass) only after every seat signals ready.
      // «В бой!» banner fires from Hud on the first BATTLE snapshot.
      try {
        this.session.loadingComplete();
      } catch (e) {
        this.hud.showError(String(e.message || e));
      }
    };
    this.session.onSnapshot = (snap) => this._onSnap(snap);

    try {
      setStatus?.('Соединение…');
      await this.session.start({ serverHttp, name, vsBot });
      setStatus?.(vsBot ? 'Ожидание бота…' : 'В очереди…');
    } catch (e) {
      const why = String(e?.message || e);
      setStatus?.(
        `Ошибка: ${why}. Оставьте поле «Сервер» пустым (прокси Vite) и откройте клиент на порту 5173.`,
      );
      this._backToMenu();
    }
  }

  _rematch() {
    const last = this._lastJoin;
    if (!last) {
      this._backToMenu();
      return;
    }
    this.hud?.setRematchVisible(false);
    this.registry.reset();
    this.scene.resetUnits();
    this._lastDamage1 = 0;
    this._lastDamage2 = 0;
    this._damageReady = false;
    this._join({
      ...last,
      setStatus: (t) => this.hud?.banner(t, 900),
    });
  }

  _backToMenu() {
    this.session?.stop();
    this.session = null;
    this.registry.reset();
    this.scene.resetUnits();
    this._lastDamage1 = 0;
    this._lastDamage2 = 0;
    this._damageReady = false;
    this.hud?.setRematchVisible(false);
    this.hud?.dispose();
    this.hud = null;
    this.hudRoot.innerHTML = '';
    this.menu = buildMenu(this.menuRoot, {
      onStart: (opts) => this._join(opts),
    });
  }

  _onSnap(snap) {
    if (snap.you) this.scene.setLocalPlayer(snap.you);
    this.scene.applyField(snap);
    this.registry.sync(snap.units, snap.discard, snap.notice);
    this.scene.syncUnits(
      snap.units,
      snap.removed,
      (u) => this.registry.resolve(u),
      (rank, color, player, opts) => {
        const withR = {
          ...(opts || {}),
          radius: opts?.radius ?? this.scene.visualRadius(),
        };
        try {
          return new UnitActor(rank, color, player, withR);
        } catch (err) {
          console.error('UnitActor failed', rank, color, err);
          return new UnitActor('8', color || 'red', player, withR);
        }
      },
      { step: snap.step, speed: snap.speed },
    );
    // Truce / saint change wall meters without unit exit — float bulk deltas once.
    this._popupTruceDamage(snap);
    this.hud?.applySnapshot(snap);
  }

  /** @param {Record<string, unknown>} snap */
  _popupTruceDamage(snap) {
    const d1 = Number(snap.damage1) || 0;
    const d2 = Number(snap.damage2) || 0;
    if (this._damageReady && snap.notice === 'truce') {
      const delta1 = d1 - this._lastDamage1;
      const delta2 = d2 - this._lastDamage2;
      if (Math.abs(delta1) > 0.05) this.scene.popupWallDelta(1, delta1);
      if (Math.abs(delta2) > 0.05) this.scene.popupWallDelta(2, delta2);
    }
    this._lastDamage1 = d1;
    this._lastDamage2 = d2;
    this._damageReady = true;
  }

  _loop() {
    if (!this._running) return;
    this.scene.render();
    requestAnimationFrame(this._loop);
  }

  dispose() {
    this._running = false;
    this.session?.stop();
    this.hud?.dispose();
    this.scene.dispose();
  }
}

/**
 * @param {Record<string, unknown>} assign
 * @param {string} fallbackSelf
 * @param {string} playerId
 */
function namesFromAssign(assign, fallbackSelf, playerId) {
  const players = Array.isArray(assign?.players) ? assign.players : [];
  const self =
    players.find((p) => String(p?.playerId || '') === String(playerId || '')) ||
    players.find((p) => Number(p?.playerNumber) === 1) ||
    players[0];
  const foe = players.find((p) => p && p !== self) || players[1];
  return {
    selfName: String(self?.name || fallbackSelf || 'Вы'),
    enemyName: String(foe?.name || 'Враг'),
  };
}
