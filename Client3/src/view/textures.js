import * as THREE from 'three';

const INK = '#1c140e';
const SKIN = '#f3c7a2';
const SKIN_D = '#c88862';
const METAL = '#f7f4ee';
const METAL_D = '#8e8a82';
const BOOT = '#241810';
const GOLD = '#f0d48a';
const WOOD = '#6b3e22';

const ARMOR = {
    yellow: { main: '#f2c726', dark: '#a56b12', light: '#ffe9a0' },
    green: { main: '#3eae45', dark: '#1c6b30', light: '#c6f08a' },
    blue: { main: '#3d78e6', dark: '#1a3f96', light: '#c5d8ff' },
    red: { main: '#e23b34', dark: '#8a1c22', light: '#ffb4a8' },
};

function hash(x, y) {
    const n = Math.sin(x * 127.1 + y * 311.7) * 43758.5453;
    return n - Math.floor(n);
}

function pixelTexture(canvas, wrap) {
    const tex = new THREE.CanvasTexture(canvas);
    tex.colorSpace = THREE.SRGBColorSpace;
    tex.magFilter = THREE.NearestFilter;
    tex.minFilter = THREE.NearestFilter;
    tex.generateMipmaps = false;
    if (wrap) {
        tex.wrapS = THREE.RepeatWrapping;
        tex.wrapT = THREE.RepeatWrapping;
    }
    return tex;
}

export function makeGrassTexture() {
    const w = 256;
    const h = 256;
    const c = document.createElement('canvas');
    c.width = w;
    c.height = h;
    const g = c.getContext('2d');
    const img = g.createImageData(w, h);
    const greens = [
        [78, 148, 48],
        [96, 168, 58],
        [112, 184, 64],
        [64, 124, 40],
        [132, 176, 72],
    ];
    for (let y = 0; y < h; y++) {
        for (let x = 0; x < w; x++) {
            const n = hash(x, y);
            const tuft = hash(x * 3 + 1, y * 5 + 2);
            const path = Math.abs(x - w / 2) < 10;
            let tone = path ? greens[4] : greens[1];
            if (!path && n > 0.82) tone = greens[2];
            else if (!path && n < 0.18) tone = greens[0];
            if (tuft > 0.9) tone = greens[3];
            else if (!path && tuft < 0.06) tone = greens[2];
            const i = (y * w + x) * 4;
            img.data[i] = tone[0];
            img.data[i + 1] = tone[1];
            img.data[i + 2] = tone[2];
            img.data[i + 3] = 255;
        }
    }
    g.putImageData(img, 0, 0);
    return pixelTexture(c, true);
}

export function makePathTexture() {
    const w = 16;
    const h = 64;
    const c = document.createElement('canvas');
    c.width = w;
    c.height = h;
    const g = c.getContext('2d');
    const img = g.createImageData(w, h);
    for (let y = 0; y < h; y++) {
        for (let x = 0; x < w; x++) {
            const n = hash(x + 20, y + 4);
            const tone = n > 0.55 ? [168, 176, 78] : [186, 194, 96];
            const i = (y * w + x) * 4;
            img.data[i] = tone[0];
            img.data[i + 1] = tone[1];
            img.data[i + 2] = tone[2];
            img.data[i + 3] = 255;
        }
    }
    g.putImageData(img, 0, 0);
    const tex = pixelTexture(c, true);
    tex.wrapS = THREE.ClampToEdgeWrapping;
    return tex;
}

export function makeStoneTexture() {
    const w = 48;
    const h = 32;
    const c = document.createElement('canvas');
    c.width = w;
    c.height = h;
    const g = c.getContext('2d');
    g.fillStyle = '#4e5868';
    g.fillRect(0, 0, w, h);
    const bh = 8;
    const bw = 12;
    for (let row = 0, y = 0; y < h; row++, y += bh) {
        const off = (row % 2) * 6;
        for (let x = -bw; x < w; x += bw) {
            const n = hash(x + off, y);
            const shade = 108 + Math.floor(n * 42);
            g.fillStyle = `rgb(${shade - 6}, ${shade + 2}, ${shade + 16})`;
            g.fillRect(x + off + 1, y + 1, bw - 2, bh - 2);
            g.fillStyle = `rgb(${shade + 18}, ${shade + 22}, ${shade + 30})`;
            g.fillRect(x + off + 1, y + 1, bw - 2, 1);
            g.fillStyle = `rgb(${shade - 24}, ${shade - 16}, ${shade - 6})`;
            g.fillRect(x + off + 1, y + bh - 2, bw - 2, 1);
        }
    }
    return pixelTexture(c, true);
}

export function makeBannerTexture(kind) {
    const w = 64;
    const h = 96;
    const c = document.createElement('canvas');
    c.width = w;
    c.height = h;
    const g = c.getContext('2d');
    g.imageSmoothingEnabled = false;
    g.fillStyle = kind === 'azure' ? '#2a4ad0' : '#d6252e';
    g.fillRect(0, 0, w, h);
    g.fillStyle = kind === 'azure' ? '#18328f' : '#8d1520';
    g.fillRect(0, 0, w, 3);
    g.fillRect(0, h - 3, w, 3);
    g.fillStyle = '#f7f4ee';
    const b = (x, y, bw, bh) => g.fillRect(x * 2, y * 2, bw * 2, bh * 2);
    b(6, 16, 16, 7);
    b(20, 12, 7, 6);
    b(25, 14, 5, 3);
    b(21, 9, 3, 4);
    b(18, 15, 4, 4);
    b(8, 23, 2, 9);
    b(12, 23, 2, 9);
    b(16, 23, 2, 8);
    b(20, 23, 2, 9);
    b(3, 14, 3, 6);
    b(2, 10, 2, 5);
    g.fillStyle = kind === 'azure' ? '#10246e' : '#6e1018';
    b(23, 14, 2, 2);
    const tex = pixelTexture(c, true);
    tex.wrapS = THREE.ClampToEdgeWrapping;
    tex.wrapT = THREE.RepeatWrapping;
    return tex;
}

function makeSheet() {
    const W = 32;
    const H = 36;
    const px = new Array(W * H).fill(null);
    const set = (x, y, color) => {
        x = Math.round(x);
        y = Math.round(y);
        if (x < 0 || y < 0 || x >= W || y >= H || !color) return;
        px[y * W + x] = color;
    };
    const rect = (x, y, w, h, color) => {
        for (let yy = 0; yy < h; yy++) {
            for (let xx = 0; xx < w; xx++) set(x + xx, y + yy, color);
        }
    };
    return { W, H, px, set, rect };
}

function outline(px, W, H) {
    const copy = px.slice();
    for (let y = 0; y < H; y++) {
        for (let x = 0; x < W; x++) {
            if (copy[y * W + x]) continue;
            let edge = false;
            for (let dy = -1; dy <= 1 && !edge; dy++) {
                for (let dx = -1; dx <= 1; dx++) {
                    const nx = x + dx;
                    const ny = y + dy;
                    if (nx < 0 || ny < 0 || nx >= W || ny >= H) continue;
                    if (copy[ny * W + nx]) edge = true;
                }
            }
            if (edge) px[y * W + x] = INK;
        }
    }
}

function drawWarrior(color, tier) {
    const sh = makeSheet();
    const { set, rect } = sh;
    const arm = ARMOR[color] || ARMOR.red;
    const shield = color === 'yellow' || tier === 'juggernaut';
    const bow = color === 'green' || tier === 'peasant';
    const horns = color === 'blue' && tier !== 'peasant';
    const feathers = color === 'red' && tier !== 'peasant';
    const wide = tier === 'juggernaut' ? 2 : 0;
    const ox = 6 - wide;

    if (tier === 'commander') {
        rect(ox - 5, 6, 1, 16, WOOD);
        rect(ox - 9, 6, 5, 4, arm.light);
        rect(ox - 9, 6, 5, 1, GOLD);
    }
    if (horns || tier === 'commander') {
        rect(ox - 1, 16, 3, 10, arm.dark);
    }

    rect(ox + 3, 24, 3, 6, arm.dark);
    rect(ox + 8, 24, 3, 6, arm.main);
    rect(ox + 2, 29, 4, 2, BOOT);
    rect(ox + 8, 29, 4, 2, BOOT);

    rect(ox + 1, 15, 12 + wide * 2, 9, arm.main);
    rect(ox + 1, 15, 12 + wide * 2, 2, arm.light);
    rect(ox + 5, 18, 4, 4, arm.dark);
    if (color === 'green') {
        rect(ox + 5, 18, 3, 1, GOLD);
        rect(ox + 6, 17, 1, 3, GOLD);
    }

    rect(ox + 3, 9, 8, 6, SKIN);
    rect(ox + 3, 13, 8, 2, SKIN_D);
    set(ox + 8, 11, METAL);
    set(ox + 9, 11, INK);
    set(ox + 10, 13, '#a85a48');

    if (tier === 'peasant') {
        rect(ox + 3, 7, 8, 3, '#5c3318');
        rect(ox + 3, 7, 8, 1, '#7a4a28');
    } else {
        rect(ox + 2, 6, 10, 4, arm.dark);
        rect(ox + 2, 6, 10, 1, arm.light);
        set(ox + 8, 8, METAL);
        set(ox + 9, 8, INK);
    }

    if (feathers) {
        rect(ox + 4, 2, 2, 5, arm.light);
        rect(ox + 6, 1, 2, 6, GOLD);
        rect(ox + 8, 2, 2, 5, arm.light);
        rect(ox + 7, 0, 1, 2, METAL);
    }
    if (horns) {
        rect(ox + 1, 3, 2, 4, METAL);
        rect(ox + 11, 3, 2, 4, METAL);
        set(ox + 1, 2, METAL);
        set(ox + 12, 2, METAL);
    }
    if (tier === 'commander') {
        rect(ox + 4, 4, 6, 2, GOLD);
        set(ox + 5, 3, GOLD);
        set(ox + 7, 3, GOLD);
        set(ox + 9, 3, GOLD);
    }

    rect(ox + 12 + wide, 16, 4, 3, arm.main);
    rect(ox + 15 + wide, 17, 2, 2, SKIN);

    if (shield) {
        rect(ox - 4, 14, 8, 13, arm.light);
        rect(ox - 2, 16, 4, 9, arm.dark);
        rect(ox - 1, 19, 2, 3, GOLD);
        rect(ox - 4, 14, 8, 1, METAL);
    }

    if (!bow) {
        rect(ox + 16 + wide, 8, 2, 10, METAL);
        rect(ox + 14 + wide, 16, 6, 2, GOLD);
        set(ox + 16 + wide, 6, METAL);
        set(ox + 17 + wide, 5, METAL);
        set(ox + 17 + wide, 4, METAL_D);
        rect(ox + 15 + wide, 7, 4, 1, METAL_D);
    } else {
        for (let i = 0; i < 14; i++) {
            const bend = Math.round(Math.sin((i / 13) * Math.PI) * 3);
            set(ox + 16 + bend, 12 + i, WOOD);
            set(ox + 16, 12 + i, METAL);
        }
        rect(ox + 17, 18, 7, 1, GOLD);
        set(ox + 23, 18, METAL);
    }

    if (tier === 'juggernaut') {
        rect(ox - 1, 14, 3, 3, METAL);
        rect(ox + 12, 14, 3, 3, METAL);
    }

    outline(sh.px, sh.W, sh.H);
    return sh;
}

function paintUnit(color, tier, hits) {
    const sh = drawWarrior(color, tier);
    const scale = 5;
    const src = document.createElement('canvas');
    src.width = sh.W;
    src.height = sh.H;
    const sg = src.getContext('2d');
    const img = sg.createImageData(sh.W, sh.H);
    for (let i = 0; i < sh.px.length; i++) {
        const hex = sh.px[i];
        const o = i * 4;
        if (!hex) continue;
        const n = parseInt(hex.slice(1), 16);
        img.data[o] = (n >> 16) & 255;
        img.data[o + 1] = (n >> 8) & 255;
        img.data[o + 2] = n & 255;
        img.data[o + 3] = 255;
    }
    sg.putImageData(img, 0, 0);

    const size = 220;
    const canvas = document.createElement('canvas');
    canvas.width = size;
    canvas.height = size;
    const g = canvas.getContext('2d');
    g.imageSmoothingEnabled = false;
    const dw = sh.W * (scale + 1);
    const dh = sh.H * (scale + 1);
    g.drawImage(src, (size - dw) / 2, (size - dh) / 2 + 6, dw, dh);

    g.globalCompositeOperation = 'destination-in';
    g.fillStyle = '#fff';
    g.beginPath();
    g.arc(size / 2, size / 2, size / 2 - 14, 0, Math.PI * 2);
    g.fill();
    g.globalCompositeOperation = 'source-over';

    g.fillStyle = INK;
    stampRing(g, size / 2, size / 2, size / 2 - 10, 10);
    g.fillStyle = GOLD;
    stampRing(g, size / 2, size / 2, size / 2 - 16, 5);
    g.fillStyle = GOLD;
    const shown = Math.max(1, Math.min(3, hits | 0));
    for (let i = 0; i < shown; i++) {
        g.fillRect(size / 2 - shown * 7 + i * 14, size - 42, 8, 8);
    }

    return pixelTexture(canvas, false);
}

function stampRing(g, cx, cy, r, thick) {
    const r0 = r - thick;
    for (let y = Math.floor(-r); y <= r; y += 2) {
        for (let x = Math.floor(-r); x <= r; x += 2) {
            const d = Math.hypot(x, y);
            if (d <= r && d >= r0) g.fillRect(cx + x - 1, cy + y - 1, 2, 2);
        }
    }
}

const unitMats = new Map();

// Bind-pose (T-pose-like) masters — see references/STYLE.md. Belly stays red for recolor.
const RANK_FILE = {
    '6': 'rank-6.jpg',
    '7': 'rank-7.jpg',
    '8': 'rank-8.jpg',
    '9': 'rank-9.jpg',
    '10': 'rank-10.jpg',
    jack: 'rank-jack.jpg',
    queen: 'rank-queen.jpg',
    king: 'rank-king.jpg',
    ace: 'rank-ace.jpg',
};

const CARD_COLORS = ['red', 'yellow', 'green', 'blue'];
const BELLY_HUE = { red: 4, yellow: 48, green: 128, blue: 222 };

// Hand-painted cloth. Red stays the master and is recolored at runtime.
const PAINTED = {
    '6': { yellow: 'rank-6-yellow.jpg', green: 'rank-6-green.jpg', blue: 'rank-6-blue.jpg' },
    '7': { yellow: 'rank-7-yellow.jpg', green: 'rank-7-green.jpg', blue: 'rank-7-blue.jpg' },
    '8': { yellow: 'rank-8-yellow.jpg', green: 'rank-8-green.jpg', blue: 'rank-8-blue.jpg' },
    queen: { yellow: 'rank-queen-yellow.jpg', green: 'rank-queen-green.jpg', blue: 'rank-queen-blue.jpg' },
};

function blankMaterial() {
    const mat = new THREE.SpriteMaterial({
        transparent: true,
        depthWrite: false,
        depthTest: false,
    });
    mat.userData.belly = { x: 0.5, y: 0.5, frac: 0.5 };
    return mat;
}

function materialFor(color, rank) {
    const key = `${color}:${rank}`;
    let mat = unitMats.get(key);
    if (!mat) {
        mat = blankMaterial();
        unitMats.set(key, mat);
    }
    return mat;
}

function unusedCutRemoved() {
    const maxW = 0;
    let minY = h;
    let maxY = 0;
    let bellyX0 = 0;
    let bellyX1 = w - 1;
    let bellyY = 0;
    for (let y = 0; y < h; y++) {
        let n = 0;
        let x0 = -1;
        let x1 = -1;
        const row = y * w * 4;
        for (let x = 0; x < w; x++) {
            if (d[row + x * 4 + 3] > 40) {
                n += 1;
                if (x0 < 0) x0 = x;
                x1 = x;
            }
        }
        rows[y] = n;
        if (n > maxW) {
            maxW = n;
            bellyX0 = x0;
            bellyX1 = x1;
            bellyY = y;
        }
        if (n > 8) {
            if (y < minY) minY = y;
            if (y > maxY) maxY = y;
        }
    }
    if (maxW < 20 || maxY <= minY) return;
    const bellyBottom = bellyY + Math.round(maxW * 0.46);
    const bootTop = maxY - Math.round((maxY - minY) * 0.1);
    if (bootTop <= bellyBottom + 4) return;
    const inset = Math.round((bellyX1 - bellyX0) * 0.06);
    for (let y = bellyBottom + 1; y < bootTop; y++) {
        const row = y * w * 4;
        for (let x = bellyX0 + inset; x <= bellyX1 - inset; x++) {
            d[row + x * 4 + 3] = 0;
        }
    }
}

function dropLowerGlove(canvas) {
    const g = canvas.getContext('2d', { willReadFrequently: true });
    const w = canvas.width;
    const h = canvas.height;
    const frame = g.getImageData(0, 0, w, h);
    const d = frame.data;
    const seen = new Uint8Array(w * h);
    const blobs = [];
    const stack = [];
    for (let y = 0; y < h; y++) {
        for (let x = 0; x < w; x++) {
            const p = y * w + x;
            if (seen[p]) continue;
            const i = p * 4;
            const pale = d[i + 3] > 80 && d[i] > 210 && d[i + 1] > 210 && d[i + 2] > 210;
            if (!pale) continue;
            let minY = y;
            let count = 0;
            const pixels = [];
            stack.push(p);
            seen[p] = 1;
            while (stack.length) {
                const q = stack.pop();
                const qx = q % w;
                const qy = (q / w) | 0;
                pixels.push(q);
                count += 1;
                if (qy < minY) minY = qy;
                const neigh = [q - 1, q + 1, q - w, q + w];
                for (const n of neigh) {
                    if (n < 0 || n >= w * h || seen[n]) continue;
                    const nx = n % w;
                    if (Math.abs(nx - qx) > 1) continue;
                    const ni = n * 4;
                    const np = d[ni + 3] > 80 && d[ni] > 210 && d[ni + 1] > 210 && d[ni + 2] > 210;
                    if (!np) continue;
                    seen[n] = 1;
                    stack.push(n);
                }
            }
            if (count > 40) blobs.push({ minY, pixels });
        }
    }
    if (blobs.length < 2) return;
    blobs.sort((a, b) => a.minY - b.minY);
    for (let b = 1; b < blobs.length; b++) {
        for (const p of blobs[b].pixels) d[p * 4 + 3] = 0;
    }
    g.putImageData(frame, 0, 0);
}

function keyBackground(image) {
    const canvas = document.createElement('canvas');
    canvas.width = image.width;
    canvas.height = image.height;
    const g = canvas.getContext('2d', { willReadFrequently: true });
    g.drawImage(image, 0, 0);
    const frame = g.getImageData(0, 0, canvas.width, canvas.height);
    const d = frame.data;
    const w = canvas.width;
    const h = canvas.height;
    for (let i = 0; i < d.length; i += 4) {
        const r = d[i];
        const gch = d[i + 1];
        const b = d[i + 2];
        const pink = r > 180 && b > 110 && gch < 90 && r > gch * 3;
        if (pink || d[i + 3] < 16) {
            d[i + 3] = 0;
            continue;
        }
        const spill = Math.min(r, b) - gch;
        if (spill > 40 && gch < 140) {
            const keep = Math.max(0, 1 - (spill - 40) / 90);
            d[i + 3] = Math.round(255 * keep);
        }
    }
    g.putImageData(frame, 0, 0);

    let minX = w;
    let minY = h;
    let maxX = 0;
    let maxY = 0;
    for (let y = 0; y < h; y++) {
        const row = y * w * 4;
        for (let x = 0; x < w; x++) {
            if (d[row + x * 4 + 3] > 24) {
                if (x < minX) minX = x;
                if (y < minY) minY = y;
                if (x > maxX) maxX = x;
                if (y > maxY) maxY = y;
            }
        }
    }
    const bw = Math.max(1, maxX - minX + 1);
    const bh = Math.max(1, maxY - minY + 1);
    const fitted = document.createElement('canvas');
    const S = 512;
    fitted.width = S;
    fitted.height = S;
    const fg = fitted.getContext('2d', { willReadFrequently: true });
    const draw = Math.round(S * 0.92);
    const fit = draw / Math.max(bw, bh);
    const dw = Math.round(bw * fit);
    const dh = Math.round(bh * fit);
    fg.imageSmoothingEnabled = false;
    fg.drawImage(canvas, minX, minY, bw, bh, Math.round((S - dw) / 2), Math.round((S - dh) / 2), dw, dh);
    const packed = fg.getImageData(0, 0, S, S);

    let best = 0;
    let bestY = Math.floor(S * 0.45);
    let bestX0 = 0;
    let bestX1 = S - 1;
    const pd = packed.data;
    for (let y = 0; y < S; y++) {
        let run = 0;
        let run0 = 0;
        const row = y * S * 4;
        for (let x = 0; x < S; x++) {
            if (pd[row + x * 4 + 3] > 140) {
                if (run === 0) run0 = x;
                run += 1;
            } else if (run > best) {
                best = run;
                bestY = y;
                bestX0 = run0;
                bestX1 = x - 1;
                run = 0;
            } else {
                run = 0;
            }
        }
        if (run > best) {
            best = run;
            bestY = y;
            bestX0 = run0;
            bestX1 = S - 1;
        }
    }
    return {
        canvas: fitted,
        belly: {
            x: (bestX0 + bestX1) / 2 / S,
            y: 1 - bestY / S,
            frac: Math.max(0.2, best / S),
        },
    };
}

function rgbToHsl(r, g, b) {
    const rn = r / 255;
    const gn = g / 255;
    const bn = b / 255;
    const max = Math.max(rn, gn, bn);
    const min = Math.min(rn, gn, bn);
    const l = (max + min) / 2;
    if (max === min) return [0, 0, l];
    const d = max - min;
    const s = l > 0.5 ? d / (2 - max - min) : d / (max + min);
    let h;
    if (max === rn) h = ((gn - bn) / d + (gn < bn ? 6 : 0)) * 60;
    else if (max === gn) h = ((bn - rn) / d + 2) * 60;
    else h = ((rn - gn) / d + 4) * 60;
    return [h, s, l];
}

function hslToRgb(h, s, l) {
    const c = (1 - Math.abs(2 * l - 1)) * s;
    const hp = h / 60;
    const x = c * (1 - Math.abs((hp % 2) - 1));
    let r = 0;
    let g = 0;
    let b = 0;
    if (hp < 1) [r, g, b] = [c, x, 0];
    else if (hp < 2) [r, g, b] = [x, c, 0];
    else if (hp < 3) [r, g, b] = [0, c, x];
    else if (hp < 4) [r, g, b] = [0, x, c];
    else if (hp < 5) [r, g, b] = [x, 0, c];
    else [r, g, b] = [c, 0, x];
    const m = l - c / 2;
    return [(r + m) * 255, (g + m) * 255, (b + m) * 255];
}

/** Card-color cloth: saturated red with little green/blue (not peach skin, not brown hair). */
function isClothRed(r, gch, b) {
    const [h, s, l] = rgbToHsl(r, gch, b);
    if (s < 0.48) return false;
    if (!(h <= 16 || h >= 345)) return false;
    if (l > 0.72 || l < 0.04) return false;
    if (r < 35) return false;
    if (gch > r * 0.32) return false;
    if (b > r * 0.32) return false;
    return true;
}

/** Darker coat seams / stitch lines that should follow the card color too. */
function isClothSeam(r, gch, b) {
    if (isClothRed(r, gch, b)) return true;
    const [h, s, l] = rgbToHsl(r, gch, b);
    if (!(h <= 22 || h >= 338)) return false;
    if (l > 0.55 || l < 0.02) return false;
    if (r < 22) return false;
    if (r <= gch + 12 || r <= b + 12) return false;
    if (gch > r * 0.45 || b > r * 0.45) return false;
    return s > 0.25;
}

/** Bright pinkish JPEG leftovers on the coat edge (too much green for isClothRed).
 *  Does NOT include dark seams — those look like eye-socket shadows in the head zone. */
function isClothSpeck(r, gch, b) {
    if (isClothRed(r, gch, b)) return true;
    const [h, s, l] = rgbToHsl(r, gch, b);
    if (!(h <= 28 || h >= 330)) return false;
    if (s < 0.4 || l < 0.15 || l > 0.7) return false;
    if (r < 150) return false;
    if (r <= gch + 80 || r <= b + 80) return false;
    if (gch > r * 0.55 || b > r * 0.55) return false;
    return true;
}

/** Skin / brown hair seeds — never recolored; dilated only in the head zone. */
function isSkinOrHair(r, gch, b) {
    if (isClothRed(r, gch, b)) return false;
    const [h, s, l] = rgbToHsl(r, gch, b);
    if (l >= 0.18 && l <= 0.9 && h >= 5 && h <= 55 && gch > r * 0.22) return true;
    if (l >= 0.08 && l <= 0.5 && (h <= 45 || h >= 340) && gch > Math.max(8, r * 0.18) && gch + 8 >= b) {
        return true;
    }
    if (l <= 0.42 && h >= 5 && h <= 45 && r >= 18 && gch > r * 0.18 && gch < r * 0.75) return true;
    return false;
}

function dilateMask(mask, w, h, rad) {
    const out = new Uint8Array(mask);
    const r2 = rad * rad;
    for (let y = 0; y < h; y++) {
        for (let x = 0; x < w; x++) {
            if (!mask[y * w + x]) continue;
            for (let dy = -rad; dy <= rad; dy++) {
                const yy = y + dy;
                if (yy < 0 || yy >= h) continue;
                const span = Math.floor(Math.sqrt(r2 - dy * dy));
                for (let dx = -span; dx <= span; dx++) {
                    const xx = x + dx;
                    if (xx >= 0 && xx < w) out[yy * w + xx] = 1;
                }
            }
        }
    }
    return out;
}

/** Largest cloth region, bridging thin belts so the whole gown/coat recolors. */
function findClothPaintMask(data, w, h) {
    const n = w * h;
    const cloth = new Uint8Array(n);
    const seam = new Uint8Array(n);
    const speck = new Uint8Array(n);
    for (let i = 0; i < n; i++) {
        const p = i * 4;
        if (data[p + 3] <= 20) continue;
        const r = data[p];
        const gch = data[p + 1];
        const b = data[p + 2];
        if (isClothRed(r, gch, b)) cloth[i] = 1;
        else if (isClothSeam(r, gch, b)) seam[i] = 1;
        else if (isClothSpeck(r, gch, b)) speck[i] = 1;
    }
    const bridged = dilateMask(cloth, w, h, Math.max(4, Math.round(w / 64)));
    const seen = new Uint8Array(n);
    let best = [];
    for (let i = 0; i < n; i++) {
        if (seen[i] || !bridged[i]) continue;
        const stack = [i];
        seen[i] = 1;
        const comp = [];
        while (stack.length) {
            const q = stack.pop();
            comp.push(q);
            const qx = q % w;
            const qy = (q / w) | 0;
            const neigh = [q - 1, q + 1, q - w, q + w];
            for (const nq of neigh) {
                if (nq < 0 || nq >= n) continue;
                const nx = nq % w;
                if (Math.abs(nx - qx) > 1) continue;
                if (seen[nq] || !bridged[nq]) continue;
                seen[nq] = 1;
                stack.push(nq);
            }
        }
        if (comp.length > best.length) best = comp;
    }
    const paint = new Uint8Array(n);
    for (const i of best) {
        if (cloth[i]) paint[i] = 1;
    }
    // Pull in leftover cloth speckles and dark red stitch seams that touch the painted coat/hat.
    for (let pass = 0; pass < 16; pass++) {
        let added = 0;
        for (let y = 0; y < h; y++) {
            for (let x = 0; x < w; x++) {
                const i = y * w + x;
                if (paint[i] || !(cloth[i] || seam[i] || speck[i])) continue;
                if (
                    (x > 0 && paint[i - 1])
                    || (x + 1 < w && paint[i + 1])
                    || (y > 0 && paint[i - w])
                    || (y + 1 < h && paint[i + w])
                ) {
                    paint[i] = 1;
                    added += 1;
                }
            }
        }
        if (!added) break;
    }
    // One-pixel gaps (JPEG shadow between coat and stitch) — absorb nearby cloth/seam/speck.
    const nearPaint = dilateMask(paint, w, h, 2);
    for (let i = 0; i < n; i++) {
        if (!paint[i] && nearPaint[i] && (cloth[i] || seam[i] || speck[i])) paint[i] = 1;
    }
    let minY = h;
    let maxY = 0;
    let minX = w;
    let maxX = 0;
    let count = 0;
    let sumX = 0;
    let sumY = 0;
    for (let i = 0; i < n; i++) {
        if (!paint[i]) continue;
        const x = i % w;
        const y = (i / w) | 0;
        count += 1;
        sumX += x;
        sumY += y;
        if (x < minX) minX = x;
        if (x > maxX) maxX = x;
        if (y < minY) minY = y;
        if (y > maxY) maxY = y;
    }
    if (!count) {
        return {
            paint,
            belly: { x: 0.5, y: 0.5, frac: 0.5 },
            headZone: 0,
        };
    }
    const bw = maxX - minX + 1;
    const bh = maxY - minY + 1;
    return {
        paint,
        belly: {
            x: sumX / count / w,
            y: 1 - sumY / count / h,
            frac: Math.max(0.2, Math.min(bw, bh) / Math.min(w, h)),
        },
        headZone: minY + (maxY - minY) * 0.36,
    };
}

function recolorBelly(source, hue) {
    const canvas = document.createElement('canvas');
    canvas.width = source.width;
    canvas.height = source.height;
    const g = canvas.getContext('2d', { willReadFrequently: true });
    g.drawImage(source, 0, 0);
    const frame = g.getImageData(0, 0, canvas.width, canvas.height);
    const d = frame.data;
    const w = canvas.width;
    const h = canvas.height;
    const { paint, belly, headZone } = findClothPaintMask(d, w, h);
    let paintMinY = h;
    let paintMaxY = 0;
    for (let i = 0; i < w * h; i++) {
        if (!paint[i]) continue;
        const y = (i / w) | 0;
        if (y < paintMinY) paintMinY = y;
        if (y > paintMaxY) paintMaxY = y;
    }
    const headLimit = paintMinY + (paintMaxY - paintMinY) * 0.55;
    // Only upper-head skin seeds define the face band — belly/coat false-skin must not pull it down.
    const faceSeedLimit = paintMinY + (paintMaxY - paintMinY) * 0.28;
    const protect = new Uint8Array(w * h);
    let faceTop = h;
    let faceBottom = 0;
    for (let y = 0; y < h; y++) {
        if (y > faceSeedLimit) continue;
        for (let x = 0; x < w; x++) {
            const i = (y * w + x) * 4;
            if (d[i + 3] < 20) continue;
            if (!isSkinOrHair(d[i], d[i + 1], d[i + 2])) continue;
            protect[y * w + x] = 1;
            if (y < faceTop) faceTop = y;
            if (y > faceBottom) faceBottom = y;
        }
    }
    // Block only around the face/chin band so hat cloth above the face still recolors.
    const blocked = dilateMask(protect, w, h, Math.max(6, Math.round(w / 40)));
    // Protect only the lower face/chin band. Hat cloth sits above the face midpoint and must recolor.
    const faceMid = faceTop < h ? (faceTop + faceBottom) * 0.5 : headZone;
    const chinBottom = Math.min(
        headLimit,
        Math.max(headZone, faceBottom + Math.round(h * 0.02)),
    );
    for (let y = 0; y < h; y++) {
        for (let x = 0; x < w; x++) {
            const p = y * w + x;
            if (!paint[p]) continue;
            const i = p * 4;
            const r0 = d[i];
            const g0 = d[i + 1];
            const b0 = d[i + 2];
            // Upper head/mask zone: never tint skin/hair or dark seam-like eye shadows.
            // Only saturated mask cloth (isClothRed) or bright pink coat speckles may recolor.
            // Seam-only pixels here are eyelid/hood edge shadows, not coat stitches.
            if (y <= chinBottom) {
                // Slightly below faceMid covers brows; mask folds sit lower and must fully recolor.
                const eyeProtectBottom = faceTop < h
                    ? faceMid + Math.round(Math.max(8, (faceBottom - faceTop) * 0.15))
                    : faceMid;
                const coreFace = faceTop < h && y >= faceTop && y <= eyeProtectBottom;
                if (coreFace) {
                    // Eye band: only bright mask cloth. Dark "cloth red" here is brow / socket shadow.
                    if (!(isClothRed(r0, g0, b0) && r0 >= 110)) continue;
                } else {
                    if (isSkinOrHair(r0, g0, b0) && !isClothRed(r0, g0, b0) && !isClothSpeck(r0, g0, b0)) {
                        continue;
                    }
                    if (!isClothRed(r0, g0, b0) && !isClothSpeck(r0, g0, b0)) continue;
                }
            } else if (isSkinOrHair(r0, g0, b0) && !isClothRed(r0, g0, b0) && !isClothSeam(r0, g0, b0)) {
                // Body below chin: dark coat seams can look brown — keep them as cloth.
                continue;
            }
            const [, s, l] = rgbToHsl(r0, g0, b0);
            const [r, gch, b] = hslToRgb(hue, Math.min(0.82, s), l);
            d[i] = r;
            d[i + 1] = gch;
            d[i + 2] = b;
        }
    }
    g.putImageData(frame, 0, 0);
    const tex = new THREE.CanvasTexture(canvas);
    tex.colorSpace = THREE.SRGBColorSpace;
    tex.magFilter = THREE.NearestFilter;
    tex.minFilter = THREE.NearestFilter;
    tex.generateMipmaps = false;
    tex.userData = tex.userData || {};
    tex.userData.belly = belly;
    return tex;
}

function loadImage(file) {
    return new Promise((resolve, reject) => {
        const img = new Image();
        img.onload = () => resolve(img);
        img.onerror = () => reject(new Error(file));
        img.src = `${import.meta.env.BASE_URL}units/${file}`;
    });
}

function spriteFromCut(cut) {
    const tex = new THREE.CanvasTexture(cut.canvas);
    tex.colorSpace = THREE.SRGBColorSpace;
    tex.magFilter = THREE.NearestFilter;
    tex.minFilter = THREE.NearestFilter;
    tex.generateMipmaps = false;
    tex.userData = { belly: cut.belly };
    return tex;
}

function assignUnit(color, rank, map, fallbackBelly) {
    const mat = materialFor(color, rank);
    mat.map = map;
    mat.userData.belly = map.userData.belly || fallbackBelly;
    mat.needsUpdate = true;
}

export function loadUnitArt() {
    const jobs = [];
    for (const [rank, file] of Object.entries(RANK_FILE)) {
        jobs.push(loadImage(file).then((img) => {
            const cut = keyBackground(img);
            const painted = PAINTED[rank] || {};
            const colorJobs = [];
            for (const color of CARD_COLORS) {
                const paintedFile = painted[color];
                if (!paintedFile) {
                    assignUnit(color, rank, recolorBelly(cut.canvas, BELLY_HUE[color]), cut.belly);
                    continue;
                }
                colorJobs.push(loadImage(paintedFile).then((paintedImg) => {
                    const paintedCut = keyBackground(paintedImg);
                    assignUnit(color, rank, spriteFromCut(paintedCut), paintedCut.belly);
                }));
            }
            return Promise.all(colorJobs);
        }));
    }
    return Promise.all(jobs);
}

export function unitMaterial(color, rank) {
    const mat = materialFor(color, rank);
    if (mat.map) return mat;
    const foot = unitMats.get(`${color}:8`);
    if (foot && foot.map) return foot;
    return mat;
}

export function tierOf(unit) {
    const power = Number(unit.power ?? 1);
    const hits = Number(unit.hits ?? 1);
    if (power >= 2.5 || hits >= 3) return 'juggernaut';
    if (power >= 1.6) return 'commander';
    if (hits <= 1 && power < 0.75) return 'peasant';
    return 'line';
}

// One scale for every rank. Server contact stays `radius` 0.05.
export const UNIT_SIZE = 0.9;

export function makeSoftTexture() {
    const s = 32;
    const c = document.createElement('canvas');
    c.width = s;
    c.height = s;
    const g = c.getContext('2d');
    g.fillStyle = '#f4ecd6';
    g.beginPath();
    g.arc(s / 2, s / 2, s / 2, 0, Math.PI * 2);
    g.fill();
    return pixelTexture(c, false);
}

export function makeDiscTexture() {
    const s = 32;
    const c = document.createElement('canvas');
    c.width = s;
    c.height = s;
    const g = c.getContext('2d');
    g.fillStyle = '#fff';
    g.beginPath();
    g.arc(s / 2, s / 2, s / 2 - 1, 0, Math.PI * 2);
    g.fill();
    return pixelTexture(c, false);
}
