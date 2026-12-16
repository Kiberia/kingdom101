// Raw STOMP over WebSocket, same framing as Client/scripts/stomp_socket.gd.
// Frames are UTF-8 and end with a 0 byte. Heartbeats are a single newline.

export class StompSocket {
    constructor() {
        this._ws = null;
        this._buf = new Uint8Array(0);
        this._url = '';
        this._subs = 0;
        this._heart = 0;
        this.onConnected = null;
        this.onMessage = null;
        this.onFailed = null;
    }

    connect(url) {
        this.close();
        this._url = url;
        this._buf = new Uint8Array(0);
        let ws;
        try {
            ws = new WebSocket(url, ['v12.stomp']);
        } catch (err) {
            this._fail(err && err.message ? err.message : 'Не удалось открыть сокет');
            return;
        }
        this._ws = ws;
        ws.binaryType = 'arraybuffer';
        ws.onopen = () => {
            this._send('CONNECT', {
                'accept-version': '1.2',
                'heart-beat': '10000,10000',
                host: hostOf(url),
            }, '');
        };
        ws.onmessage = (ev) => this._ingest(ev.data);
        ws.onerror = () => this._fail('Сокет оборвался');
        ws.onclose = (ev) => {
            this._stopHeart();
            if (this._ws !== ws) return;
            const reason = ev.reason || `Сокет закрыт (${ev.code})`;
            this._fail(reason);
        };
    }

    close() {
        this._stopHeart();
        const ws = this._ws;
        this._ws = null;
        if (ws) {
            ws.onopen = null;
            ws.onmessage = null;
            ws.onerror = null;
            ws.onclose = null;
            try { ws.close(); } catch { /* already closing */ }
        }
    }

    subscribe(destination) {
        this._subs += 1;
        this._send('SUBSCRIBE', {
            id: `sub-${this._subs}`,
            destination,
            ack: 'auto',
        }, '');
    }

    sendJson(destination, payload) {
        this._send('SEND', {
            destination,
            'content-type': 'application/json',
        }, JSON.stringify(payload));
    }

    _send(command, headers, body) {
        const ws = this._ws;
        if (!ws || ws.readyState !== WebSocket.OPEN) return;
        let text = command + '\n';
        for (const key of Object.keys(headers)) {
            text += `${key}:${headers[key]}\n`;
        }
        text += '\n' + (body || '');
        const bytes = new TextEncoder().encode(text);
        const frame = new Uint8Array(bytes.length + 1);
        frame.set(bytes, 0);
        frame[bytes.length] = 0;
        ws.send(frame);
    }

    _beat() {
        const ws = this._ws;
        if (!ws || ws.readyState !== WebSocket.OPEN) return;
        ws.send(new Uint8Array([10]));
    }

    _startHeart() {
        this._stopHeart();
        this._heart = window.setInterval(() => this._beat(), 10000);
    }

    _stopHeart() {
        if (this._heart) {
            window.clearInterval(this._heart);
            this._heart = 0;
        }
    }

    _ingest(data) {
        const chunk = typeof data === 'string'
            ? new TextEncoder().encode(data)
            : new Uint8Array(data);
        const buf = new Uint8Array(this._buf.length + chunk.length);
        buf.set(this._buf, 0);
        buf.set(chunk, this._buf.length);
        this._buf = buf;
        while (true) {
            const zero = this._buf.indexOf(0);
            if (zero < 0) break;
            const frame = this._buf.slice(0, zero);
            this._buf = this._buf.slice(zero + 1);
            const text = new TextDecoder().decode(frame).trim();
            if (text) this._handle(text);
        }
    }

    _handle(frame) {
        const split = frame.indexOf('\n\n');
        const head = split >= 0 ? frame.slice(0, split) : frame;
        const body = split >= 0 ? frame.slice(split + 2) : '';
        const lines = head.split('\n');
        const command = lines[0].trim();
        const headers = {};
        for (let i = 1; i < lines.length; i++) {
            const line = lines[i];
            const colon = line.indexOf(':');
            if (colon > 0) headers[line.slice(0, colon)] = line.slice(colon + 1);
        }
        if (command === 'CONNECTED') {
            this._startHeart();
            if (this.onConnected) this.onConnected();
        } else if (command === 'MESSAGE') {
            if (this.onMessage) this.onMessage(headers.destination || '', body);
        } else if (command === 'ERROR') {
            this._fail(body || 'Ошибка STOMP');
        }
    }

    _fail(reason) {
        if (this.onFailed) this.onFailed(reason);
    }
}

function hostOf(url) {
    let host = url;
    if (host.startsWith('ws://')) host = host.slice(5);
    else if (host.startsWith('wss://')) host = host.slice(6);
    const slash = host.indexOf('/');
    if (slash >= 0) host = host.slice(0, slash);
    return host || 'localhost';
}
