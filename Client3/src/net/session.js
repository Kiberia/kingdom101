import { StompSocket } from './stomp.js';

// Presents server snapshots and sends intent. Card legality stays on the server.
export class MatchSession {
    constructor(handlers) {
        this.handlers = handlers;
        this.socket = new StompSocket();
        this.gen = 0;
        this.playerId = '';
        this.roomId = '';
        this.streamKey = '';
        this.name = 'Игрок';
        this.vsBot = false;
        this.deadlineMs = 0;
        this._ping = 0;
        this.socket.onConnected = () => this._joinedSession();
        this.socket.onMessage = (dest, body) => this._onMessage(dest, body);
        this.socket.onFailed = (reason) => this._failed(reason);
    }

    connect({ url, name, vsBot }) {
        this.gen += 1;
        this.playerId = `p${Math.random().toString(16).slice(2, 10)}`;
        this.roomId = '';
        this.streamKey = '';
        this.deadlineMs = 0;
        this.name = name || 'Игрок';
        this.vsBot = Boolean(vsBot);
        this._stopPing();
        this.socket.connect(url);
    }

    close() {
        this.gen += 1;
        this._stopPing();
        this.socket.close();
    }

    play(card, orderColor) {
        if (!this.roomId) return;
        const payload = {
            roomId: this.roomId,
            playerId: this.playerId,
            streamKey: this.streamKey,
            color: card.color,
            rank: card.rank,
        };
        if (orderColor) payload.orderColor = orderColor;
        this.socket.sendJson('/app/play', payload);
    }

    draw() {
        if (!this.roomId) return;
        this.socket.sendJson('/app/draw', {
            roomId: this.roomId,
            playerId: this.playerId,
            streamKey: this.streamKey,
        });
    }

    _joinedSession() {
        const gen = this.gen;
        this.socket.subscribe(`/topic/room-assign/${this.playerId}`);
        window.setTimeout(() => {
            if (gen !== this.gen || this.roomId) return;
            this.socket.sendJson('/app/join', {
                playerId: this.playerId,
                name: this.name,
                vsBot: this.vsBot,
            });
            if (!this.vsBot) this._startPing(gen);
        }, 150);
    }

    _startPing(gen) {
        this._stopPing();
        const send = () => {
            if (gen !== this.gen || this.roomId) {
                this._stopPing();
                return;
            }
            this.socket.sendJson('/app/queue/ping', { playerId: this.playerId });
        };
        send();
        this._ping = window.setInterval(send, 5000);
    }

    _stopPing() {
        if (this._ping) {
            window.clearInterval(this._ping);
            this._ping = 0;
        }
    }

    _onMessage(destination, body) {
        let msg;
        try {
            msg = JSON.parse(body);
        } catch {
            return;
        }
        if (!msg || typeof msg !== 'object') return;
        if (destination.startsWith('/topic/room-assign/')) {
            this._onAssign(msg);
            return;
        }
        if (destination.startsWith('/topic/room/')) this._onState(msg);
    }

    _onAssign(msg) {
        const gen = this.gen;
        this.roomId = String(msg.roomId || '');
        this.streamKey = String(msg.streamKey || '');
        this._stopPing();
        this.handlers.onAssign(msg);
        this.socket.subscribe(`/topic/room/${this.roomId}/${this.streamKey}`);
        window.setTimeout(() => {
            if (gen !== this.gen || !this.streamKey) return;
            this.socket.sendJson('/app/sync', {
                roomId: this.roomId,
                playerId: this.playerId,
                streamKey: this.streamKey,
            });
        }, 200);
    }

    _onState(msg) {
        if (msg.turnDeadlineMs != null) this.deadlineMs = Number(msg.turnDeadlineMs) || 0;
        this.handlers.onState(msg);
    }

    _failed(reason) {
        this._stopPing();
        this.handlers.onFailed(reason);
    }
}
