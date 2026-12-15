import {
  RANK_RU,
  COLOR_RU,
  rankUnits,
  rankTags,
  tagName,
  isLegalPlayInSnapshot,
  COLORS,
} from '../cards/catalog.js';
import { tipForCard } from '../cards/rulesText.js';

const ERROR_RU = {
  not_your_turn: 'Сейчас ход соперника',
  unknown_card: 'Неизвестная карта',
  missing_card: 'Такой карты нет в руке',
  illegal_card: 'Нужна карта того же цвета или достоинства',
  empty_deck: 'Колода пуста',
  already_drew: 'За ход можно взять только одну карту',
  choose_color: 'Выберите цвет для трендосетера',
  must_play: 'Есть чем покрыть шестёрку — ходите этой картой',
  round_closed: 'В этом раунде ходить уже нельзя',
  match_over: 'Матч уже закончен',
  spawning: 'Подождите — юниты ещё выходят из ворот',
  marching: 'Марш ещё идёт — подождите',
};

/** Perspective notice lines — mirror Client/match.gd `_show_status`. */
function noticeLine(s) {
  const notice = String(s?.notice || '');
  const yours = !!s?.yourTurn;
  const ordered = s?.orderedColor ? COLOR_RU[s.orderedColor] || s.orderedColor : '';
  switch (notice) {
    case 'loading':
      return 'Загрузка…';
    case 'played':
      return 'На поле вышли юниты';
    case 'queen':
      return yours
        ? `Трендосетер: соперник заказал ${ordered}`
        : `Трендосетер: вы заказали ${ordered}`;
    case 'six':
      return yours
        ? 'Застрельщик: покройте его, берите карты, пока не найдётся'
        : 'Соперник кроет Застрельщика';
    case 'seven':
      return yours
        ? 'Агитатор: вы взяли две карты'
        : 'Агитатор: соперник берёт две карты';
    case 'red_king':
      return yours
        ? 'Инфильтратор: вы взяли пять карт'
        : 'Инфильтратор: соперник берёт пять карт';
    case 'ace':
      return yours
        ? 'Диверсант: соперник пропускает ход'
        : 'Диверсант: вы пропускаете ход';
    case 'drew':
      return 'Карта взята в руку';
    case 'passed':
      return 'Нечем ходить';
    case 'timeout':
      return 'Время вышло, взята карта';
    case 'truce':
      return 'Раунд окончен: карты бьют вполовину, юниты ускорились';
    case 'rush':
      return 'Юниты ускорились';
    case 'round':
      return 'Новый раунд';
    default:
      return '';
  }
}

const RANK_EMOJI = {
  '6': '📯',
  '7': '🗡️',
  '8': '🛡️',
  '9': '⚔️',
  '10': '🌾',
  jack: '🥷',
  queen: '👑',
  king: '♜',
  ace: '💀',
};

export class Hud {
  constructor(root, hooks = {}) {
    this.root = root;
    this.hooks = hooks;
    this.snap = null;
    this.selected = null;
    this.pendingQueen = null;
    this._deadline = 0;
    this._yours = false;
    this._lastTurn = null;
    this._selfName = 'ВЫ';
    this._enemyName = 'ВРАГ';
    this._build();
    this._raf = null;
    this._tick = () => {
      this._paintHourglass();
      this._raf = requestAnimationFrame(this._tick);
    };
    this._raf = requestAnimationFrame(this._tick);
  }

  dispose() {
    if (this._raf) cancelAnimationFrame(this._raf);
    this.root.innerHTML = '';
  }

  showError(code) {
    const msg = ERROR_RU[code] || code || 'Ошибка';
    this.noticeEl.textContent = msg;
    this.banner(msg, 1600);
  }

  banner(text, ms = 1400) {
    this.bannerEl.textContent = text;
    this.bannerEl.classList.add('show');
    clearTimeout(this._bannerT);
    this._bannerT = setTimeout(() => this.bannerEl.classList.remove('show'), ms);
  }

  setRematchVisible(visible, title) {
    if (!this.rematchPanel) return;
    this.rematchPanel.hidden = !visible;
    if (visible && this.rematchTitle && title) {
      this.rematchTitle.textContent = title;
    }
  }

  /** @param {{ selfName?: string, enemyName?: string }} names */
  setPlayerNames(names = {}) {
    if (names.selfName) this._selfName = String(names.selfName);
    if (names.enemyName) this._enemyName = String(names.enemyName);
    if (this.playerName) this.playerName.textContent = this._selfName;
    if (this.enemyName) this.enemyName.textContent = this._enemyName;
  }

  applySnapshot(s) {
    this.snap = s;
    if (!s) return;

    const you = s.you || 1;
    const dSelf = you === 1 ? s.damage1 : s.damage2;
    const dEnemy = you === 1 ? s.damage2 : s.damage1;
    const lose = s.losingDamage || 101;
    // Match Client/match.gd: «Армия» is hand size, not units on the field.
    const armySelf = Array.isArray(s.hand) ? s.hand.length : 0;
    const armyEnemy = Number(s.opponentHand) || 0;

    this.playerName.textContent = this._selfName;
    this.enemyName.textContent = this._enemyName;
    this.playerArmy.textContent = `Армия: ${armySelf}`;
    this.enemyArmy.textContent = `Армия: ${armyEnemy}`;
    this.playerWall.textContent = `Урон стены: ${fmtDmg(dSelf)} / ${lose}`;
    this.enemyWall.textContent = `Урон стены: ${fmtDmg(dEnemy)} / ${lose}`;
    this.playerBar.style.width = `${Math.min(100, (dSelf / lose) * 100)}%`;
    this.enemyBar.style.width = `${Math.min(100, (dEnemy / lose) * 100)}%`;

    if (s.phase === 'BATTLE' && !this._wasBattle) {
      this._wasBattle = true;
      this.banner('В бой!', 1200);
    }
    if (s.phase === 'LOADING') this._wasBattle = false;

    let turnText = 'Ожидание…';
    if (s.phase === 'GAMEOVER') {
      const r = s.matchResult;
      turnText = r === 'WIN' ? 'Победа!' : r === 'LOSS' ? 'Поражение' : 'Ничья';
      this.banner(turnText, 5000);
      this.setRematchVisible(true, turnText);
    } else {
      this.setRematchVisible(false);
      if (s.phase === 'LOADING') {
        turnText = 'Загрузка…';
      } else if (s.roundClosed) {
        turnText = 'Раунд закрыт — ускорение';
      } else if (s.spawning) {
        turnText = 'Выход из ворот…';
      } else if (s.yourTurn) {
        turnText = s.mustCover ? 'Покройте застрельщика!' : 'Ваш ход';
      } else if (s.marching) {
        turnText = 'Ход соперника · марш';
      } else {
        turnText = 'Ход соперника';
      }
    }
    this.turnEl.textContent = turnText;

    let notice = noticeLine(s);
    if (s.mustCover && s.notice !== 'six') {
      const cover = s.yourTurn
        ? 'Покройте Застрельщика'
        : 'Соперник кроет Застрельщика';
      notice = notice ? `${notice} · ${cover}` : cover;
    }
    const extra = s.sixChain > 0 ? ` · цепочка ×${s.sixChain}` : '';
    this.noticeEl.textContent = notice + extra;
    if (s.orderedColor && !s.sixChain && s.notice !== 'queen') {
      const base = notice ? notice + ' · заказ: ' : 'Заказ: ';
      this.noticeEl.innerHTML =
        base + `<span class="color-dot color-${s.orderedColor}"></span>`;
    }

    if (
      this._lastTurn !== s.yourTurn &&
      s.yourTurn &&
      s.phase === 'BATTLE' &&
      !s.roundClosed
    ) {
      this.centerEl.classList.add('turn-flash');
      setTimeout(() => this.centerEl.classList.remove('turn-flash'), 1100);
      this.banner(s.mustCover ? 'Покройте застрельщика!' : 'Ваш ход!', 1600);
    }
    this._lastTurn = s.yourTurn;

    this._deadline = s.turnDeadlineMs || 0;
    this._yours = !!s.yourTurn && !s.roundClosed && s.phase === 'BATTLE';
    this._marching = !!s.marching && s.phase === 'BATTLE';
    this._marchUntil = Number(s.marchUntilMs) || 0;
    this._marchMs = Number(s.marchMs) || 5000;

    this.deckCount.textContent = `Колода: ${s.deck ?? '—'}`;
    // Mirror Client/match.gd — do NOT gate draw on `canPlay`.
    // Snapshot `canPlay` means "hand has a legal card", not "may act".
    // After a trendsetter order with no matching card, canPlay is false and
    // that is exactly when the player must be able to draw.
    // Mirror Client/match.gd _apply_enabled — lock outside BATTLE.
    const handLocked =
      !s.yourTurn ||
      !!s.roundClosed ||
      !!s.spawning ||
      s.phase !== 'BATTLE';
    const deckEmpty = !(Number(s.deck) > 0);
    if (s.mustCover) {
      // Covering a six: draw only while no legal cover is in hand (server must_play).
      this.drawBtn.disabled = handLocked || deckEmpty || !!s.canPlay;
    } else {
      this.drawBtn.disabled = handLocked || deckEmpty || !!s.drew;
    }

    this._paintDiscard(s.discard);
    this._paintOrder(s);
    this._paintHand(s);
  }

  _build() {
    this.root.innerHTML = `
      <div class="top-bar">
        <div class="panel king-chip" id="enemy-chip">
          <div class="portrait">🏰</div>
          <div class="meta">
            <div class="name" id="enemy-name">ВРАГ</div>
            <div class="stat" id="enemy-army">Армия: 0</div>
            <div class="stat" id="enemy-wall">Стена: 0 / 101</div>
            <div class="wall-bar"><i id="enemy-bar"></i></div>
          </div>
        </div>
        <div class="panel center-status" id="center-status">
          <div class="turn" id="turn-label">Подключение…</div>
          <div class="notice" id="notice-label"></div>
          <div class="hourglass-row">
            <div class="hourglass"><i id="hourglass-fill"></i></div>
            <div class="hourglass-sec" id="hourglass-sec"></div>
          </div>
        </div>
        <div class="panel king-chip" id="player-chip">
          <div class="portrait">👑</div>
          <div class="meta">
            <div class="name" id="player-name">ВЫ</div>
            <div class="stat" id="player-army">Армия: 0</div>
            <div class="stat" id="player-wall">Стена: 0 / 101</div>
            <div class="wall-bar"><i id="player-bar"></i></div>
          </div>
        </div>
      </div>

      <div class="panel right-panel" id="right-panel">
        <div>
          <div class="section-title">Сброс</div>
          <div class="discard-row">
            <div class="mini-card" id="discard-card"><span class="rank">—</span></div>
            <div class="order-hint" id="order-hint">Сыграйте карту цвета или достоинства сброса</div>
          </div>
        </div>
        <div class="deck-row">
          <span class="count" id="deck-count">Колода: —</span>
          <button class="btn btn-draw" id="draw-btn" type="button">Взять</button>
        </div>
        <div>
          <div class="section-title">Рука</div>
          <div class="hand-list" id="hand-list"></div>
          <div class="color-order" id="color-order">
            ${COLORS.map((c) => `<button type="button" class="${c}" data-color="${c}" aria-label="${COLOR_RU[c]}" title="${COLOR_RU[c]}"></button>`).join('')}
            <button type="button" class="btn btn-ghost order-cancel" id="order-cancel">Отмена</button>
          </div>
        </div>
        <div class="tip-box" id="tip-box">Наведите на карту — здесь правила способностей.
Кнопка «Выпустить» ходит картой.</div>
      </div>

      <div class="panel overlay-banner" id="banner"></div>
      <div class="panel rematch-panel" id="rematch-panel" hidden>
        <div class="rematch-title" id="rematch-title">Матч окончен</div>
        <div class="rematch-actions">
          <button class="btn btn-primary" type="button" id="btn-rematch">Ещё раз</button>
          <button class="btn btn-ghost" type="button" id="btn-menu">В меню</button>
        </div>
      </div>
    `;

    this.enemyName = this.root.querySelector('#enemy-name');
    this.playerName = this.root.querySelector('#player-name');
    this.enemyArmy = this.root.querySelector('#enemy-army');
    this.playerArmy = this.root.querySelector('#player-army');
    this.enemyWall = this.root.querySelector('#enemy-wall');
    this.playerWall = this.root.querySelector('#player-wall');
    this.enemyBar = this.root.querySelector('#enemy-bar');
    this.playerBar = this.root.querySelector('#player-bar');
    this.turnEl = this.root.querySelector('#turn-label');
    this.noticeEl = this.root.querySelector('#notice-label');
    this.centerEl = this.root.querySelector('#center-status');
    this.hourFill = this.root.querySelector('#hourglass-fill');
    this.hourSec = this.root.querySelector('#hourglass-sec');
    this._wasBattle = false;
    this.discardEl = this.root.querySelector('#discard-card');
    this.orderHint = this.root.querySelector('#order-hint');
    this.deckCount = this.root.querySelector('#deck-count');
    this.drawBtn = this.root.querySelector('#draw-btn');
    this.handList = this.root.querySelector('#hand-list');
    this.colorOrder = this.root.querySelector('#color-order');
    this.tipBox = this.root.querySelector('#tip-box');
    this.bannerEl = this.root.querySelector('#banner');
    this.rematchPanel = this.root.querySelector('#rematch-panel');
    this.rematchTitle = this.root.querySelector('#rematch-title');
    this.root.querySelector('#btn-rematch')?.addEventListener('click', () => this.hooks.onRematch?.());
    this.root.querySelector('#btn-menu')?.addEventListener('click', () => this.hooks.onMenu?.());

    this.drawBtn.addEventListener('click', () => this.hooks.onDraw?.());
    this.colorOrder.addEventListener('click', (e) => {
      if (e.target.closest('#order-cancel')) {
        this.pendingQueen = null;
        this.colorOrder.classList.remove('visible');
        this.tipBox.textContent =
          'Наведите на карту — здесь правила способностей.\nКнопка «Выпустить» ходит картой.';
        return;
      }
      const btn = e.target.closest('button[data-color]');
      if (!btn || !this.pendingQueen) return;
      const { color, rank } = this.pendingQueen;
      this.hooks.onPlay?.(color, rank, btn.dataset.color);
      this.pendingQueen = null;
      this.colorOrder.classList.remove('visible');
    });
  }

  _paintDiscard(d) {
    if (!d) {
      this.discardEl.innerHTML = `<span class="rank">—</span>`;
      return;
    }
    this.discardEl.innerHTML = `
      <span class="color-dot color-${d.color}"></span>
      <span class="rank">${RANK_RU[d.rank] || d.rank}</span>
      <span class="units">×${d.units ?? rankUnits(d.rank)}</span>
    `;
    this.discardEl.style.boxShadow = `inset 0 0 0 3px var(--${d.color})`;
  }

  _paintOrder(s) {
    if (s.orderedColor) {
      this.orderHint.innerHTML = `Заказан <span class="color-dot color-${s.orderedColor}"></span> (или трендосетер)`;
    } else if (s.mustCover) {
      this.orderHint.textContent = `Покройте шестёрку цветом или другой шестёркой (цепочка ${s.sixChain || 1})`;
    } else if (!s.discard) {
      this.orderHint.textContent = 'Первый ход раунда — любая карта из руки';
    } else {
      this.orderHint.textContent = 'Цвет или достоинство сброса · дама всегда можно';
    }
  }

  _paintHand(s) {
    const hand = s.hand || [];
    // Mirror match.gd: hand locked outside turn/BATTLE/spawn; play needs canPlay + fits.
    const handLocked =
      !s.yourTurn ||
      !!s.roundClosed ||
      !!s.spawning ||
      s.phase !== 'BATTLE';
    const canAct = !handLocked && !!s.canPlay;

    // Stable key so we only rebuild when the hand composition changes — avoids
    // selection / hover "jumping" every snapshot tick.
    const key = hand.map((c) => `${c.color}:${c.rank}`).join('|');
    const needRebuild = key !== this._handKey;
    this._handKey = key;

    if (needRebuild) {
      this.handList.innerHTML = '';
      hand.forEach((card, idx) => {
        const row = document.createElement('div');
        row.className = 'hand-row';
        row.dataset.idx = String(idx);
        const tags = rankTags(card.rank, card.color)
          .map((t) => tagName(t))
          .join(' · ');
        // Mirror Client/match.gd: checkbox mark + «Выпустить» button + row click.
        row.innerHTML = `
          <div class="swatch color-${card.color}" aria-hidden="true"></div>
          <div class="mark" aria-hidden="true"></div>
          <div class="thumb color-${card.color}">${RANK_EMOJI[card.rank] || '♟'}</div>
          <div class="info">
            <div class="title">${RANK_RU[card.rank]}</div>
            <div class="tags">×${card.units ?? rankUnits(card.rank)}${tags ? ' · ' + tags : ''}</div>
          </div>
          <button class="btn play-btn" type="button" disabled>Выпустить</button>
        `;
        const playBtn = row.querySelector('.play-btn');
        row.addEventListener('mouseenter', () => {
          this.tipBox.textContent = tipForCard(card);
        });
        row.addEventListener('click', (e) => {
          if (e.target.closest('.play-btn')) return;
          this.selected = idx;
          this.tipBox.textContent = tipForCard(card);
          [...this.handList.children].forEach((c, i) =>
            c.classList.toggle('selected', i === idx),
          );
          // Godot: clicking the row plays when the button is enabled.
          if (playBtn && !playBtn.disabled) this._tryPlay(card);
        });
        playBtn.addEventListener('click', (e) => {
          e.stopPropagation();
          this.selected = idx;
          this.tipBox.textContent = tipForCard(card);
          [...this.handList.children].forEach((c, i) =>
            c.classList.toggle('selected', i === idx),
          );
          this._tryPlay(card);
        });
        this.handList.appendChild(row);
      });
    }

    hand.forEach((card, idx) => {
      const row = this.handList.children[idx];
      if (!row) return;
      const legal = isLegalPlayInSnapshot(s, card.color, card.rank);
      const playable = canAct && legal;
      const playBtn = row.querySelector('.play-btn');
      row.classList.toggle('locked', handLocked);
      row.classList.toggle('ok', playable);
      row.classList.toggle('dim', !handLocked && !playable);
      row.classList.toggle('selected', this.selected === idx);
      row.classList.toggle('passive', !playable);
      row.classList.toggle('active', playable);
      row.classList.toggle('legal-mark', playable);
      if (playBtn) playBtn.disabled = !playable;
    });
  }

  _tryPlay(card) {
    const s = this.snap;
    if (!s || !isLegalPlayInSnapshot(s, card.color, card.rank)) return;
    if (card.rank === 'queen') {
      const handLeft = (s.hand || []).length;
      // saint finish: last card — no orderColor
      if (handLeft === 1) {
        this.hooks.onPlay?.(card.color, card.rank, null);
        return;
      }
      this.pendingQueen = { color: card.color, rank: card.rank };
      this.colorOrder.classList.add('visible');
      this.tipBox.textContent = 'Трендосетер: выберите цвет следующей карты';
      return;
    }
    this.hooks.onPlay?.(card.color, card.rank, null);
  }

  _paintHourglass() {
    if (!this.hourFill) return;
    // Mirror Client/match.gd: show turnDeadline whenever set (incl. bot think),
    // not only on your turn; march overlaps as "t · m".
    const now = Date.now();
    const inBattle = this.snap?.phase === 'BATTLE';
    const turnLeft =
      inBattle && this._deadline > 0 ? Math.max(0, this._deadline - now) : 0;
    const marchLeft =
      this._marching && this._marchUntil > now
        ? Math.max(0, this._marchUntil - now)
        : 0;
    if (turnLeft <= 0 && marchLeft <= 0) {
      this.hourFill.style.width = this._yours ? '100%' : '0%';
      if (this.hourSec) this.hourSec.textContent = '';
      return;
    }
    const turnSec = Math.max(1, Number(this.snap?.turnSeconds) || 20);
    if (turnLeft > 0) {
      // Bot think uses a shorter window — scale bar to remaining deadline span.
      const span = this._yours
        ? turnSec * 1000
        : Math.max(turnLeft, 1000);
      this.hourFill.style.width = `${Math.min(1, turnLeft / span) * 100}%`;
    } else {
      this.hourFill.style.width = `${Math.min(1, marchLeft / Math.max(this._marchMs, 1)) * 100}%`;
    }
    if (this.hourSec) {
      const t = Math.ceil(turnLeft / 1000);
      const m = Math.ceil(marchLeft / 1000);
      if (turnLeft > 0 && marchLeft > 0) this.hourSec.textContent = `${t} · ${m}`;
      else if (turnLeft > 0) this.hourSec.textContent = `${t} с`;
      else this.hourSec.textContent = `марш ${m} с`;
    }
  }
}

function fmtDmg(v) {
  const n = Number(v) || 0;
  return Number.isInteger(n) ? String(n) : n.toFixed(1);
}

export function buildMenu(root, { onStart }) {
  root.innerHTML = `
    <div class="menu-screen">
      <div class="panel menu-card">
        <div class="brand">Kingdom101</div>
        <div class="brand-sub">Воксельный двор · три ворота · до 101</div>
        <div class="build-stamp" id="build-stamp">build play-ready</div>
        <div class="menu-form">
          <label for="player-name-input">Имя полководца</label>
          <input id="player-name-input" maxlength="18" value="Danil" autocomplete="off" />
          <label for="server-url-input">Сервер (пусто = этот же адрес, прокси Vite)</label>
          <input id="server-url-input" value="" placeholder="пусто — рекомендуется" autocomplete="off" />
          <div class="menu-actions">
            <button class="btn btn-primary" id="btn-bot" type="button">Играть с ботом</button>
            <button class="btn btn-ghost" id="btn-pvp" type="button">В очередь PvP</button>
          </div>
        </div>
        <div class="menu-hint">Запуск: <code>./scripts/play.sh</code> · сервер пустой · «Играть с ботом». Одна колода, ходы по очереди, пустая рука — перемирие.</div>
        <div class="menu-status" id="menu-status"></div>
      </div>
    </div>
  `;
  const status = root.querySelector('#menu-status');
  const nameInput = root.querySelector('#player-name-input');
  const urlInput = root.querySelector('#server-url-input');
  const start = async (vsBot) => {
    const serverHttp = resolveServerHttp(urlInput.value.trim());
    status.textContent = 'Проверка сервера…';
    const ok = await pingGameServer(serverHttp);
    if (!ok) {
      status.textContent =
        'Сервер не отвечает. Запустите ./scripts/play.sh (или Server: ./mvnw spring-boot:run) и оставьте поле «Сервер» пустым.';
      return;
    }
    status.textContent = 'Подключение…';
    onStart({
      name: nameInput.value.trim() || 'Игрок',
      // Empty / loopback-on-remote → same-origin so Vite proxies /wsjs to :8080.
      // Typing http://127.0.0.1:8080 from a port-forwarded preview hits YOUR laptop, not the VM.
      serverHttp,
      vsBot,
      setStatus: (t) => {
        status.textContent = t;
      },
    });
  };
  root.querySelector('#btn-bot').addEventListener('click', () => {
    void start(true);
  });
  root.querySelector('#btn-pvp').addEventListener('click', () => {
    void start(false);
  });
  // Soft status on open — do not block the menu if the probe fails.
  void pingGameServer(resolveServerHttp(urlInput.value.trim())).then((ok) => {
    if (!status.textContent) {
      status.textContent = ok
        ? 'Сервер на связи. Можно играть.'
        : 'Сервер молчит — сначала ./scripts/play.sh';
    }
  });
  return {
    hide: () => {
      root.innerHTML = '';
    },
    setStatus: (t) => {
      if (status) status.textContent = t;
    },
  };
}

/** @param {string} serverHttp */
async function pingGameServer(serverHttp) {
  try {
    const base = (serverHttp || defaultServer()).replace(/\/$/, '');
    const url = base.endsWith('/wsjs') ? `${base}/info` : `${base}/wsjs/info`;
    const ctrl = new AbortController();
    const t = setTimeout(() => ctrl.abort(), 2500);
    const res = await fetch(url, { signal: ctrl.signal, cache: 'no-store' });
    clearTimeout(t);
    return res.ok;
  } catch {
    return false;
  }
}

function defaultServer() {
  // Always same-origin: Vite proxies /wsjs → game server. Works for local
  // and for Cursor/cloud port-forward of :5173 without exposing :8080.
  return window.location.origin;
}

/** @param {string} raw */
function resolveServerHttp(raw) {
  const v = (raw || '').trim();
  if (!v) return defaultServer();
  try {
    const u = new URL(v, window.location.origin);
    const pageHost = window.location.hostname;
    const pageIsLocal = pageHost === 'localhost' || pageHost === '127.0.0.1';
    const targetIsLoopback = u.hostname === 'localhost' || u.hostname === '127.0.0.1';
    // Remote preview + loopback target would never reach the VM's Spring server.
    if (!pageIsLocal && targetIsLoopback) {
      return defaultServer();
    }
    return u.origin;
  } catch {
    return defaultServer();
  }
}
