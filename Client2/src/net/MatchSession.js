import { StompClient, normalizeSockJsUrl } from './stompClient.js';
import {
  isLegalPlayInSnapshot,
  isPlayableInSnapshot,
  queenNeedsOrderColor,
} from '../cards/catalog.js';

/** @type {Record<string, string>} */
export const SERVER_ERRORS = {
  not_your_turn: 'Сейчас ход соперника',
  unknown_card: 'Неизвестная карта',
  missing_card: 'Такой карты нет в руке',
  illegal_card: 'Нужна карта того же цвета или достоинства',
  empty_deck: 'Колода пуста',
  already_drew: 'За ход можно взять только одну карту',
  choose_color: 'Трендосетер: выберите цвет следующей карты',
  must_play: 'Есть чем покрыть шестёрку — ходите этой картой',
  round_closed: 'В этом раунде ходить уже нельзя',
  match_over: 'Матч уже закончен',
  spawning: 'Подождите — юниты ещё выходят из ворот',
  marching: 'Марш ещё идёт — подождите',
};

const JOIN_DELAY_MS = 150;
const SYNC_DELAY_MS = 200;
const QUEUE_PING_MS = 5000;

export class MatchSession {
  constructor() {
    this._stomp = new StompClient();
    this._playerId = MatchSession.generatePlayerId();
    this._roomId = '';
    this._streamKey = '';
    /** @type {Record<string, unknown> | null} */
    this._assign = null;
    /** @type {Record<string, unknown>} */
    this._snapshot = {};
    this._vsBot = false;
    /** @type {ReturnType<typeof setInterval> | null} */
    this._pingTimer = null;
    this._joinGeneration = 0;

    this.onAssign = null;
    this.onSnapshot = null;
    this.onError = null;

    this._stomp.onMessage = (destination, body) => {
      this._routeMessage(destination, body);
    };
    this._stomp.onError = (msg) => {
      this.onError?.(String(msg));
    };
  }

  static generatePlayerId() {
    const bytes = new Uint8Array(16);
    crypto.getRandomValues(bytes);
    let hex = '';
    for (const b of bytes) {
      hex += b.toString(16).padStart(2, '0');
    }
    return `p${hex.slice(0, 8)}`;
  }

  static formatServerError(code) {
    return SERVER_ERRORS[code] ?? code;
  }

  get playerId() {
    return this._playerId;
  }

  get roomId() {
    return this._roomId;
  }

  get streamKey() {
    return this._streamKey;
  }

  get assign() {
    return this._assign;
  }

  get snapshot() {
    return this._snapshot;
  }

  get vsBot() {
    return this._vsBot;
  }

  get connected() {
    return this._stomp.connected;
  }

  get inMatch() {
    return this._roomId !== '' && this._streamKey !== '';
  }

  get inQueue() {
    return this.connected && !this.inMatch && !this._vsBot;
  }

  get fieldConfig() {
    const src =
      Object.keys(this._snapshot).length > 0 ? this._snapshot : this._assign;
    if (!src) return null;
    return pickFieldConfig(src);
  }

  get yourDamage() {
    const you = Number(this._snapshot.you ?? 1);
    return you === 1
      ? Number(this._snapshot.damage1 ?? 0)
      : Number(this._snapshot.damage2 ?? 0);
  }

  get opponentDamage() {
    const you = Number(this._snapshot.you ?? 1);
    return you === 1
      ? Number(this._snapshot.damage2 ?? 0)
      : Number(this._snapshot.damage1 ?? 0);
  }

  /**
   * @param {{ serverHttp?: string, name?: string, vsBot?: boolean, freshPlayerId?: boolean }} opts
   */
  async start({ serverHttp, name = 'Игрок', vsBot = false, freshPlayerId = true } = {}) {
    this.stop();
    if (freshPlayerId) {
      this._playerId = MatchSession.generatePlayerId();
    }
    this._vsBot = vsBot;
    const gen = ++this._joinGeneration;

    const url = normalizeSockJsUrl(serverHttp ?? '');
    await this._stomp.connect(url);
    if (gen !== this._joinGeneration) return;

    this._stomp.subscribe(`/topic/room-assign/${this._playerId}`);

    await delay(JOIN_DELAY_MS);
    if (gen !== this._joinGeneration) return;

    this._stomp.sendJson('/app/join', {
      playerId: this._playerId,
      name: String(name).trim() || 'Игрок',
      vsBot,
    });

    if (!vsBot) {
      this._stomp.sendJson('/app/queue/ping', { playerId: this._playerId });
      this._startQueuePing();
    }
  }

  stop() {
    this._joinGeneration += 1;
    this._stopQueuePing();
    this._stomp.disconnect();
    this._roomId = '';
    this._streamKey = '';
    this._assign = null;
    this._snapshot = {};
  }

  playCard(color, rank, orderColor) {
    if (!this.inMatch) throw new Error('Not in a match');
    const payload = {
      roomId: this._roomId,
      playerId: this._playerId,
      streamKey: this._streamKey,
      color,
      rank,
    };
    if (orderColor != null && orderColor !== '') {
      payload.orderColor = orderColor;
    }
    this._stomp.sendJson('/app/play', payload);
  }

  drawCard() {
    if (!this.inMatch) throw new Error('Not in a match');
    this._stomp.sendJson('/app/draw', {
      roomId: this._roomId,
      playerId: this._playerId,
      streamKey: this._streamKey,
    });
  }

  /** Client finished warmup; server opens battle once every seat has sent this. */
  loadingComplete() {
    if (!this.inMatch) throw new Error('Not in a match');
    this._stomp.sendJson('/app/loadingComplete', {
      roomId: this._roomId,
      playerId: this._playerId,
      streamKey: this._streamKey,
    });
  }

  canPlayCard(color, rank) {
    return isPlayableInSnapshot(this._snapshot, color, rank);
  }

  isLegalCard(color, rank) {
    return isLegalPlayInSnapshot(this._snapshot, color, rank);
  }

  shouldPromptQueenOrder(handSize) {
    const n =
      handSize ??
      (Array.isArray(this._snapshot.hand) ? this._snapshot.hand.length : 0);
    return queenNeedsOrderColor(n);
  }

  _startQueuePing() {
    this._stopQueuePing();
    this._pingTimer = setInterval(() => {
      if (this.inMatch || !this.connected) {
        this._stopQueuePing();
        return;
      }
      try {
        this._stomp.sendJson('/app/queue/ping', { playerId: this._playerId });
      } catch {
        /* ignore */
      }
    }, QUEUE_PING_MS);
  }

  _stopQueuePing() {
    if (this._pingTimer != null) {
      clearInterval(this._pingTimer);
      this._pingTimer = null;
    }
  }

  _routeMessage(destination, body) {
    if (destination.startsWith('/topic/room-assign/')) {
      this._handleAssign(body);
    } else if (destination.startsWith('/topic/room/')) {
      this._handleSnapshot(body);
    }
  }

  _handleAssign(body) {
    let parsed;
    try {
      parsed = JSON.parse(body);
    } catch {
      this.onError?.('Некорректный room-assign');
      return;
    }
    if (!parsed?.roomId) return;

    this._assign = parsed;
    this._roomId = String(parsed.roomId);
    this._streamKey = String(parsed.streamKey ?? '');
    this._stopQueuePing();

    if (!this._streamKey) {
      this.onAssign?.(parsed);
      return;
    }

    // Subscribe before warmup/loadingComplete so the opening BATTLE snapshot is not missed.
    this._stomp.subscribe(`/topic/room/${this._roomId}/${this._streamKey}`);
    this.onAssign?.(parsed);

    const { _roomId: roomId, _streamKey: streamKey, _playerId: playerId } = this;
    const gen = this._joinGeneration;
    delay(SYNC_DELAY_MS).then(() => {
      if (gen !== this._joinGeneration) return;
      if (this._roomId !== roomId || this._streamKey !== streamKey) return;
      this._stomp.sendJson('/app/sync', { roomId, playerId, streamKey });
    });
  }

  _handleSnapshot(body) {
    let parsed;
    try {
      parsed = JSON.parse(body);
    } catch {
      return;
    }
    if (!parsed || typeof parsed !== 'object') return;

    const err = parsed.error;
    const phase = parsed.phase;
    if (err != null && String(err) !== '' && (phase == null || String(phase) === '')) {
      const code = String(err);
      this.onError?.(MatchSession.formatServerError(code), code);
      return;
    }

    this._snapshot = parsed;
    this.onSnapshot?.(parsed);
  }
}

/** @param {Record<string, unknown>} msg */
function pickFieldConfig(msg) {
  const keys = [
    'minX',
    'maxX',
    'minY',
    'maxY',
    'cell',
    'radius',
    'speed',
    'slowSpeed',
    'fastSpeed',
    'stepMs',
    'gateY',
    'waveGapMs',
    'turnSeconds',
    'losingDamage',
  ];
  const out = {};
  for (const k of keys) {
    if (k in msg) out[k] = msg[k];
  }
  return out;
}

function delay(ms) {
  return new Promise((r) => setTimeout(r, ms));
}