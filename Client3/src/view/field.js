import * as THREE from 'three';
import {
    makeBannerTexture,
    makeDiscTexture,
    makeGrassTexture,
    makePathTexture,
    makeSoftTexture,
    makeStoneTexture,
    UNIT_SIZE,
    tierOf,
    unitMaterial,
} from './textures.js';

const PREVIEW = [
    { id: 'a', player: 1, color: 'red', rank: '6', x: 1.15, y: 2.05, destX: 12, destY: 1.1, hits: 1, power: 1 },
    { id: 'b', player: 1, color: 'red', rank: 'king', x: 1.85, y: 1.45, destX: 12, destY: 0.7, hits: 1, power: 2 },
    { id: 'c', player: 1, color: 'red', rank: '10', x: 0.75, y: 0.25, destX: 12, destY: 0.15, hits: 1, power: 0.5 },
    { id: 'd', player: 1, color: 'blue', rank: 'queen', x: 2.45, y: 0.55, destX: 12, destY: 0.35, hits: 1, power: 1 },
    { id: 'e', player: 1, color: 'blue', rank: 'jack', x: 3.05, y: -0.05, destX: 12, destY: 0, hits: 1, power: 1 },
    { id: 'f', player: 1, color: 'yellow', rank: '9', x: 2.25, y: -0.6, destX: 12, destY: -0.3, hits: 2, power: 0.5 },
    { id: 'g', player: 1, color: 'red', rank: '7', x: 1.05, y: -1.55, destX: 12, destY: -1.0, hits: 1, power: 1 },
    { id: 'h', player: 1, color: 'green', rank: '8', x: 1.7, y: -2.2, destX: 12, destY: -1.5, hits: 1, power: 1 },
    { id: 'i', player: 1, color: 'yellow', rank: 'ace', x: 3.55, y: 1.25, destX: 12, destY: 0.5, hits: 3, power: 3 },
    { id: 'j', player: 2, color: 'blue', rank: '8', x: 10.7, y: 1.75, destX: 0, destY: 1.0, hits: 1, power: 1 },
    { id: 'k', player: 2, color: 'red', rank: '9', x: 9.45, y: 0.35, destX: 0, destY: 0.15, hits: 2, power: 0.5 },
    { id: 'l', player: 2, color: 'blue', rank: '7', x: 10.45, y: -0.35, destX: 0, destY: -0.2, hits: 1, power: 1 },
    { id: 'm', player: 2, color: 'yellow', rank: 'ace', x: 9.7, y: -1.25, destX: 0, destY: -0.7, hits: 2, power: 3 },
    { id: 'n', player: 2, color: 'green', rank: 'queen', x: 10.85, y: -2.0, destX: 0, destY: -1.3, hits: 1, power: 1 },
    { id: 'o', player: 2, color: 'blue', rank: 'king', x: 8.7, y: 0.95, destX: 0, destY: 0.4, hits: 1, power: 2 },
];

const WALL_W = 1.75;
const WALL_H = 0.72;

function chevronGeometry(dir) {
    const shape = new THREE.Shape();
    const tip = 0.36 * dir;
    shape.moveTo(0, 0.16);
    shape.lineTo(tip, 0);
    shape.lineTo(0, -0.16);
    return new THREE.ShapeGeometry(shape);
}

function trimNum(n) {
    const r = Math.round(Number(n) * 10) / 10;
    return Number.isInteger(r) ? String(r) : r.toFixed(1);
}

function textSprite(text, color) {
    const canvas = document.createElement('canvas');
    canvas.width = 256;
    canvas.height = 128;
    const g = canvas.getContext('2d');
    g.font = '700 72px Segoe UI, sans-serif';
    g.textAlign = 'center';
    g.textBaseline = 'middle';
    g.lineWidth = 12;
    g.strokeStyle = '#1a120c';
    g.strokeText(text, 128, 68);
    g.fillStyle = color;
    g.fillText(text, 128, 68);
    const tex = new THREE.CanvasTexture(canvas);
    tex.colorSpace = THREE.SRGBColorSpace;
    const mat = new THREE.SpriteMaterial({ map: tex, transparent: true, depthTest: false });
    const sprite = new THREE.Sprite(mat);
    sprite.scale.set(1.15, 0.58, 1);
    return sprite;
}

export class BattleView {
    constructor(canvas) {
        this.canvas = canvas;
        this.minX = 0;
        this.maxX = 12;
        this.minY = -3;
        this.maxY = 3;
        this.gateY = [-2, 0, 2];
        this.you = 1;
        this.live = false;
        this.tickSec = 0.25;
        this.units = new Map();
        this.fx = [];
        this.onFrame = null;

        this.scene = new THREE.Scene();
        this.camera = new THREE.OrthographicCamera(-1, 1, 1, -1, 0.1, 80);
        this.look = new THREE.Vector3(6, 0, 0);
        this.renderer = new THREE.WebGLRenderer({ canvas, antialias: true });
        this.renderer.setClearColor(0x4c8f30, 1);
        this.renderer.outputColorSpace = THREE.SRGBColorSpace;
        this.renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 2));

        const disc = makeDiscTexture();
        this._geos = {
            shadow: new THREE.CircleGeometry(0.46, 16),
            pad: new THREE.CircleGeometry(1, 12),
        };
        this._mat = {
            shadow: new THREE.MeshBasicMaterial({ color: 0x000000, transparent: true, opacity: 0.35, depthWrite: false }),
            team1: new THREE.SpriteMaterial({ map: disc, color: 0xd6252e, transparent: true, depthWrite: false }),
            team2: new THREE.SpriteMaterial({ map: disc, color: 0x2a4ad0, transparent: true, depthWrite: false }),
            homeRing: new THREE.SpriteMaterial({ map: disc, color: 0xd8ffe4, transparent: true, depthWrite: false }),
            pink: new THREE.MeshBasicMaterial({ color: 0xf25cad }),
            door: new THREE.MeshBasicMaterial({ color: 0x14181c }),
            pad: new THREE.MeshBasicMaterial({ color: 0x1a2214, transparent: true, opacity: 0.55 }),
            puff: new THREE.SpriteMaterial({ map: makeSoftTexture(), transparent: true, depthWrite: false }),
        };

        this._buildCourt();
        this._place();
        this._resize = () => this.resize();
        window.addEventListener('resize', this._resize);
        this.resize();
    }

    start() {
        this.resize();
        let last = performance.now();
        const loop = (now) => {
            const dt = Math.min(0.05, (now - last) / 1000);
            last = now;
            this._tick(dt);
            this.renderer.render(this.scene, this.camera);
            if (this.onFrame) this.onFrame();
            this._raf = requestAnimationFrame(loop);
        };
        this._raf = requestAnimationFrame(loop);
    }

    setField(msg) {
        if (msg.minX != null) this.minX = Number(msg.minX);
        if (msg.maxX != null) this.maxX = Number(msg.maxX);
        if (msg.minY != null) this.minY = Number(msg.minY);
        if (msg.maxY != null) this.maxY = Number(msg.maxY);
        if (Array.isArray(msg.gateY) && msg.gateY.length) this.gateY = msg.gateY.map(Number);
        if (msg.you === 1 || msg.you === 2) this.you = msg.you;
        if (msg.stepMs != null) this.tickSec = Math.max(Number(msg.stepMs) / 1000, 0.05);
        this._place();
        this.resize();
    }

    showPreview() {
        if (this.live) return;
        this._sync(PREVIEW, []);
    }

    showUnits(units, removed, timing = {}) {
        if (timing.stepMs != null) this.tickSec = Math.max(Number(timing.stepMs) / 1000, 0.05);
        if (!this.live) {
            this.live = true;
            this._dropAll();
        }
        const step = Number(timing.step);
        this._sync(units, removed, Number.isFinite(step) ? step : null);
    }

    resize() {
        const w = this.canvas.clientWidth || window.innerWidth;
        const h = this.canvas.clientHeight || window.innerHeight;
        const aspect = w / Math.max(1, h);
        const spanX = (this.maxX - this.minX) + WALL_W * 2 + 1.2;
        const spanZ = (this.maxY - this.minY) + 2.2;
        const fh = Math.max(spanX / aspect, spanZ);
        this.camera.top = fh / 2;
        this.camera.bottom = -fh / 2;
        this.camera.left = (-fh / 2) * aspect;
        this.camera.right = (fh / 2) * aspect;
        this.camera.updateProjectionMatrix();
        this.renderer.setSize(w, h, false);
    }

    worldX(serverX) {
        return this.you === 2 ? this.minX + this.maxX - serverX : serverX;
    }

    _buildCourt() {
        const hemi = new THREE.HemisphereLight(0xfff6df, 0x5d9a34, 0.95);
        const sun = new THREE.DirectionalLight(0xfff1d0, 1.1);
        sun.position.set(-8, 16, 6);
        const fill = new THREE.DirectionalLight(0xd0dcff, 0.32);
        fill.position.set(10, 8, -6);
        this.scene.add(hemi, sun, fill);

        this.skirt = new THREE.Mesh(
            new THREE.PlaneGeometry(48, 32),
            new THREE.MeshBasicMaterial({ color: 0x4c8f30 }),
        );
        this.skirt.rotation.x = -Math.PI / 2;
        this.skirt.position.y = -0.04;
        this.scene.add(this.skirt);

        this.grass = new THREE.Mesh(
            new THREE.PlaneGeometry(1, 1),
            new THREE.MeshBasicMaterial({ map: makeGrassTexture() }),
        );
        this.grass.rotation.x = -Math.PI / 2;
        this.scene.add(this.grass);

        this.path = new THREE.Mesh(
            new THREE.PlaneGeometry(1, 1),
            new THREE.MeshBasicMaterial({ map: makePathTexture() }),
        );
        this.path.rotation.x = -Math.PI / 2;
        this.scene.add(this.path);

        const stoneMap = makeStoneTexture();
        stoneMap.wrapS = THREE.RepeatWrapping;
        stoneMap.wrapT = THREE.RepeatWrapping;
        stoneMap.repeat.set(2, 5);
        const stone = new THREE.MeshLambertMaterial({ map: stoneMap });
        this.leftWall = new THREE.Mesh(new THREE.BoxGeometry(WALL_W, WALL_H, 1), stone);
        this.rightWall = new THREE.Mesh(new THREE.BoxGeometry(WALL_W, WALL_H, 1), stone);
        this.scene.add(this.leftWall, this.rightWall);

        this.leftBanner = new THREE.Mesh(
            new THREE.PlaneGeometry(1.15, 1),
            new THREE.MeshBasicMaterial({ map: makeBannerTexture('crimson') }),
        );
        this.rightBanner = new THREE.Mesh(
            new THREE.PlaneGeometry(1.15, 1),
            new THREE.MeshBasicMaterial({ map: makeBannerTexture('azure') }),
        );
        this.leftBanner.rotation.x = -Math.PI / 2;
        this.rightBanner.rotation.x = -Math.PI / 2;
        this.scene.add(this.leftBanner, this.rightBanner);

        this.chevrons = [];
        for (let i = 0; i < 4; i++) {
            const left = new THREE.Mesh(chevronGeometry(-1), this._mat.pink);
            const right = new THREE.Mesh(chevronGeometry(1), this._mat.pink);
            left.rotation.x = -Math.PI / 2;
            right.rotation.x = -Math.PI / 2;
            this.scene.add(left, right);
            this.chevrons.push(left, right);
        }

        this.doors = [];
        this.pads = [];
        for (let i = 0; i < 3; i++) {
            const ld = new THREE.Mesh(new THREE.BoxGeometry(0.32, 0.28, 0.55), this._mat.door);
            const rd = new THREE.Mesh(new THREE.BoxGeometry(0.32, 0.28, 0.55), this._mat.door);
            this.scene.add(ld, rd);
            this.doors.push(ld, rd);
            const lp = new THREE.Mesh(this._geos.pad, this._mat.pad);
            const rp = new THREE.Mesh(this._geos.pad, this._mat.pad);
            lp.rotation.x = -Math.PI / 2;
            rp.rotation.x = -Math.PI / 2;
            lp.userData.pulse = 0;
            rp.userData.pulse = 0;
            this.scene.add(lp, rp);
            this.pads.push(lp, rp);
        }
    }

    _place() {
        const x0 = this.minX;
        const x1 = this.maxX;
        const z0 = this.minY;
        const z1 = this.maxY;
        const midX = (x0 + x1) / 2;
        const midZ = (z0 + z1) / 2;
        const spanZ = Math.max((z1 - z0) + 2.4, 15);
        const grassW = (x1 - x0) + WALL_W * 2 + 2.4;

        const grassD = spanZ + 0.8;
        this.grass.scale.set(grassW, grassD, 1);
        this.grass.position.set(midX, 0, midZ);
        this.grass.material.map.wrapS = THREE.ClampToEdgeWrapping;
        this.grass.material.map.wrapT = THREE.ClampToEdgeWrapping;
        this.grass.material.map.repeat.set(1, 1);
        this.path.visible = false;
        this.skirt.position.set(midX, -0.04, midZ);

        const leftX = x0 - WALL_W / 2;
        const rightX = x1 + WALL_W / 2;
        this.leftWall.scale.set(1, 1, spanZ);
        this.rightWall.scale.set(1, 1, spanZ);
        this.leftWall.position.set(leftX, WALL_H / 2, midZ);
        this.rightWall.position.set(rightX, WALL_H / 2, midZ);

        this.leftBanner.scale.set(1, spanZ * 0.92, 1);
        this.rightBanner.scale.set(1, spanZ * 0.92, 1);
        this.leftBanner.position.set(leftX, WALL_H + 0.02, midZ);
        this.rightBanner.position.set(rightX, WALL_H + 0.02, midZ);
        const lion = this.leftBanner.material.map.image;
        const tileLen = 1.15 * (lion.height / lion.width);
        const tiles = Math.max(3, (spanZ * 0.92) / tileLen);
        this.leftBanner.material.map.repeat.set(1, tiles);
        this.rightBanner.material.map.repeat.set(1, tiles);

        const zs = [-4.6, -1.55, 1.55, 4.6];
        for (let i = 0; i < 4; i++) {
            this.chevrons[i * 2].position.set(leftX - WALL_W / 2 + 0.02, WALL_H + 0.03, zs[i]);
            this.chevrons[i * 2 + 1].position.set(rightX + WALL_W / 2 - 0.02, WALL_H + 0.03, zs[i]);
        }

        const gates = this.gateY.slice(0, 3);
        while (gates.length < 3) gates.push(0);
        for (let i = 0; i < 3; i++) {
            const gz = gates[i];
            this.doors[i * 2].position.set(x0 + 0.02, 0.16, gz);
            this.doors[i * 2 + 1].position.set(x1 - 0.02, 0.16, gz);
            this.pads[i * 2].position.set(x0 + 0.42, 0.025, gz);
            this.pads[i * 2 + 1].position.set(x1 - 0.42, 0.025, gz);
            this.pads[i * 2].scale.set(0.2, 0.12, 1);
            this.pads[i * 2 + 1].scale.set(0.2, 0.12, 1);
        }

        this.look.set(midX, 0, midZ);
        this.camera.position.set(midX, 18, midZ + 5.4);
        this.camera.lookAt(this.look);
        this.camera.up.set(0, 1, 0);
    }

    _sync(list, removed, step) {
        const alive = new Map();
        for (const unit of list || []) alive.set(String(unit.id), unit);
        const gone = new Map();
        for (const rem of removed || []) gone.set(String(rem.id), rem);

        for (const [id, rec] of this.units) {
            if (rec.dying) continue;
            if (alive.has(id)) {
                const unit = alive.get(id);
                this._aim(rec, Number(unit.x), Number(unit.y), step);
                this._apply(rec, unit);
                if (gone.has(id) && String(gone.get(id).reason || '') === 'blink') rec.flash = 0.28;
            } else if (gone.has(id)) {
                const rem = gone.get(id);
                this._aim(rec, Number(rem.x), Number(rem.y), step);
                rec.dying = true;
                rec.reason = String(rem.reason || '');
                if (rec.reason === 'exit') {
                    const amount = Number(rem.power || 0);
                    if (amount > 0.05) {
                        const heal = String(rem.color || '') === 'green';
                        const label = heal ? `+${trimNum(amount)}` : `−${trimNum(amount)}`;
                        this._float(rem.x, rem.y, label, heal);
                    }
                }
            } else {
                this._drop(id);
            }
        }
        for (const [id, unit] of alive) {
            if (this.units.has(id)) continue;
            this._spawn(unit, step);
            if (this.live) this._pulseNear(Number(unit.x), Number(unit.y));
        }
    }

    // Linear march across one server tick. A repeated step only retargets.
    _aim(rec, x, y, step) {
        if (step == null) {
            rec.x = x;
            rec.y = y;
            rec.fromX = x;
            rec.fromY = y;
            rec.toX = x;
            rec.toY = y;
            rec.lerp = 1;
            rec.step = null;
            return;
        }
        if (rec.step === step) {
            rec.toX = x;
            rec.toY = y;
            return;
        }
        rec.fromX = rec.x;
        rec.fromY = rec.y;
        rec.toX = x;
        rec.toY = y;
        rec.lerp = 0;
        rec.step = step;
    }

    _spawn(unit, step) {
        const x = Number(unit.x);
        const y = Number(unit.y);
        const rec = {
            id: String(unit.id),
            x,
            y,
            fromX: x,
            fromY: y,
            toX: x,
            toY: y,
            lerp: 1,
            step: step == null ? null : step,
            destX: Number(unit.destX ?? unit.x),
            destY: Number(unit.destY ?? unit.y),
            player: Number(unit.player) || 1,
            color: String(unit.color || 'red'),
            hits: Number(unit.hits ?? 1),
            power: Number(unit.power ?? 1),
            returning: Boolean(unit.returning),
            blinkReady: Boolean(unit.blinkReady),
            rank: String(unit.rank || ''),
            dying: false,
            reason: '',
            flash: 0,
            fade: 0,
            tier: 'line',
            group: this._token(),
        };
        this._apply(rec, unit);
        this.scene.add(rec.group);
        this.units.set(rec.id, rec);
    }

    _token() {
        const g = new THREE.Group();
        const shadow = new THREE.Mesh(this._geos.shadow, this._mat.shadow);
        shadow.rotation.x = -Math.PI / 2;
        shadow.position.set(0, 0.02, 0);
        shadow.scale.set(0.5, 0.5, 1);
        shadow.renderOrder = 2;
        const body = new THREE.Sprite(unitMaterial('red', '8'));
        body.center.set(0.5, 0.5);
        body.position.set(0, 0, 0);
        g.add(shadow, body);
        g.userData = { shadow, body };
        return g;
    }

    _apply(rec, unit) {
        rec.destX = Number(unit.destX ?? rec.destX);
        rec.destY = Number(unit.destY ?? rec.destY);
        rec.player = Number(unit.player ?? rec.player) || 1;
        rec.color = String(unit.color || rec.color);
        rec.hits = Number(unit.hits ?? rec.hits);
        rec.power = Number(unit.power ?? rec.power);
        rec.returning = Boolean(unit.returning);
        rec.blinkReady = Boolean(unit.blinkReady);
        rec.tier = tierOf(rec);
        rec.rank = String(unit.rank || rec.rank || '');
        rec.radius = Number(unit.radius ?? rec.radius ?? 0.05);
        const parts = rec.group.userData;
        const picture = rec.rank || (rec.tier === 'peasant' ? '10' : rec.tier === 'juggernaut' ? 'ace' : '8');
        parts.body.material = unitMaterial(rec.color, picture);
        const belly = parts.body.material.userData.belly || { x: 0.5, y: 0.5, frac: 0.5 };
        parts.body.center.set(belly.x, belly.y);
        rec.bellyFrac = belly.frac;
    }

    _tick(dt) {
        const dur = Math.max(this.tickSec, 0.05);
        for (const [id, rec] of this.units) {
            if (rec.lerp < 1) rec.lerp = Math.min(1, rec.lerp + dt / dur);
            const f = rec.lerp;
            rec.x = rec.fromX + (rec.toX - rec.fromX) * f;
            rec.y = rec.fromY + (rec.toY - rec.fromY) * f;
            const wx = this.worldX(rec.x);
            rec.group.position.set(wx, 0, rec.y);
            const dx = this.worldX(rec.destX) - wx;
            const face = dx < -0.02 ? -1 : 1;
            const fade = rec.fade ? Math.max(0, 1 - rec.fade * 5) : 1;
            const size = UNIT_SIZE * fade;
            const body = rec.group.userData.body;
            const shadow = rec.group.userData.shadow;
            rec.group.scale.set(1, 1, 1);
            body.scale.set(size * face, size, 1);
            body.position.set(0, 0, 0);
            shadow.position.set(0, 0.02, 0);
            shadow.scale.set(0.5, 0.5, 1);
            body.renderOrder = 20 + rec.y;
            if (rec.flash > 0) rec.flash = Math.max(0, rec.flash - dt);
            if (!rec.dying || rec.lerp < 1) continue;
            rec.fade += dt;
            if (rec.fade > 0.16) {
                if (rec.reason === 'collision') this._puff(rec.x, rec.y);
                this._drop(id);
            }
        }
        for (const pad of this.pads) {
            if (pad.userData.pulse > 0) {
                pad.userData.pulse = Math.max(0, pad.userData.pulse - dt * 2.2);
                const m = 1 + pad.userData.pulse * 0.55;
                pad.scale.set(0.2 * m, 0.12 * m, 1);
            }
        }
        this.fx = this.fx.filter((sprite) => {
            sprite.userData.life -= dt;
            if (sprite.userData.vy) sprite.position.y += sprite.userData.vy * dt;
            if (sprite.userData.puff) {
                const u = 1 - sprite.userData.life / sprite.userData.max;
                sprite.scale.setScalar(0.35 + u * 1.15);
            }
            sprite.material.opacity = Math.max(0, sprite.userData.life / sprite.userData.max);
            if (sprite.userData.life > 0) return true;
            this.scene.remove(sprite);
            if (sprite.userData.ownMap && sprite.material.map) sprite.material.map.dispose();
            sprite.material.dispose();
            return false;
        });
    }

    _pulseNear(serverX, serverY) {
        const wx = this.worldX(serverX);
        let best = null;
        let bestD = 1.4;
        for (const pad of this.pads) {
            const d = Math.hypot(pad.position.x - wx, pad.position.z - serverY);
            if (d < bestD) {
                best = pad;
                bestD = d;
            }
        }
        if (best) best.userData.pulse = 1;
    }

    _puff(serverX, serverY) {
        const sprite = new THREE.Sprite(this._mat.puff.clone());
        sprite.position.set(this.worldX(serverX), 0.45, serverY);
        sprite.scale.setScalar(0.35);
        sprite.userData.life = 0.45;
        sprite.userData.max = 0.45;
        sprite.userData.puff = true;
        this.scene.add(sprite);
        this.fx.push(sprite);
    }

    _float(serverX, serverY, text, heal) {
        const sprite = textSprite(text, heal ? '#62e07a' : '#ff7a3c');
        sprite.position.set(this.worldX(serverX) + (Math.random() - 0.5) * 0.3, 0.9, serverY);
        sprite.userData.life = 0.9;
        sprite.userData.max = 0.9;
        sprite.userData.vy = 0.7;
        sprite.userData.ownMap = true;
        this.scene.add(sprite);
        this.fx.push(sprite);
    }

    _drop(id) {
        const rec = this.units.get(id);
        if (!rec) return;
        this.scene.remove(rec.group);
        this.units.delete(id);
    }

    _dropAll() {
        for (const id of [...this.units.keys()]) this._drop(id);
    }
}
