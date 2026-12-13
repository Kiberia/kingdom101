import { Client } from '@stomp/stompjs';
import SockJS from 'sockjs-client';

/**
 * Thin STOMP over SockJS wrapper for the browser (`/wsjs`).
 */
export class StompClient {
  constructor() {
    /** @type {Client | null} */
    this._client = null;

    /** @type {(() => void) | null} */
    this.onConnected = null;
    /** @type {(() => void) | null} */
    this.onDisconnected = null;
    /** @type {((reason: string) => void) | null} */
    this.onError = null;
    /** @type {((destination: string, body: string) => void) | null} */
    this.onMessage = null;
  }

  get connected() {
    return this._client?.connected ?? false;
  }

  /**
   * @param {string} url SockJS HTTP URL, e.g. http://host:8080/wsjs
   * @returns {Promise<void>}
   */
  connect(url) {
    const sockUrl = normalizeSockJsUrl(url);
    this.disconnect();

    return new Promise((resolve, reject) => {
      let settled = false;
      const client = new Client({
        webSocketFactory: () => new SockJS(sockUrl),
        reconnectDelay: 0,
        heartbeatIncoming: 10000,
        heartbeatOutgoing: 10000,
        debug: () => {},
        onConnect: () => {
          this.onConnected?.();
          if (!settled) {
            settled = true;
            resolve();
          }
        },
        onStompError: (frame) => {
          const reason = frame.headers?.message || frame.body || 'STOMP error';
          this.onError?.(reason);
          if (!settled) {
            settled = true;
            reject(new Error(reason));
          }
        },
        onWebSocketClose: () => {
          this.onDisconnected?.();
        },
        onWebSocketError: () => {
          const msg = 'WebSocket error';
          this.onError?.(msg);
          if (!settled) {
            settled = true;
            reject(new Error(msg));
          }
        },
      });

      this._client = client;
      client.activate();
    });
  }

  /**
   * @param {string} destination
   */
  subscribe(destination) {
    if (!this._client?.connected) {
      throw new Error('STOMP not connected');
    }
    this._client.subscribe(destination, (message) => {
      const dest = message.headers?.destination ?? destination;
      const body = message.body ?? '';
      this.onMessage?.(dest, body);
    });
  }

  /**
   * @param {string} destination
   * @param {Record<string, unknown>} payload
   */
  sendJson(destination, payload) {
    if (!this._client?.connected) {
      throw new Error('STOMP not connected');
    }
    this._client.publish({
      destination,
      headers: { 'content-type': 'application/json' },
      body: JSON.stringify(payload),
    });
  }

  disconnect() {
    if (this._client) {
      try {
        this._client.deactivate();
      } catch {
        /* ignore */
      }
      this._client = null;
    }
  }
}

/**
 * @param {string} serverHttp
 * @returns {string}
 */
export function normalizeSockJsUrl(serverHttp) {
  let u = (serverHttp ?? '').trim();
  if (!u) {
    if (typeof globalThis.location !== 'undefined') {
      return `${globalThis.location.origin}/wsjs`;
    }
    return 'http://127.0.0.1:8080/wsjs';
  }
  if (u.endsWith('/wsjs')) {
    return u;
  }
  if (u.startsWith('ws://')) {
    u = `http://${u.slice(5)}`;
  } else if (u.startsWith('wss://')) {
    u = `https://${u.slice(6)}`;
  }
  u = u.replace(/\/$/, '');
  return `${u}/wsjs`;
}