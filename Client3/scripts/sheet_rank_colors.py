#!/usr/bin/env python3
"""Offline mirror of Client3 recolorBelly — builds rankN-colors.png contact sheets."""
from __future__ import annotations

import math
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
UNITS = ROOT / "public" / "units"
OUT_ART = Path("/opt/cursor/artifacts")
OUT_DIST = ROOT / "dist"

BELLY_HUE = {"red": 4, "yellow": 48, "green": 128, "blue": 222}
COLORS = ["red", "yellow", "green", "blue"]


def rgb_to_hsl(r, g, b):
    rn, gn, bn = r / 255.0, g / 255.0, b / 255.0
    mx, mn = max(rn, gn, bn), min(rn, gn, bn)
    l = (mx + mn) / 2.0
    if mx == mn:
        return 0.0, 0.0, l
    d = mx - mn
    s = d / (2.0 - mx - mn) if l > 0.5 else d / (mx + mn)
    if mx == rn:
        h = ((gn - bn) / d + (6.0 if gn < bn else 0.0)) * 60.0
    elif mx == gn:
        h = ((bn - rn) / d + 2.0) * 60.0
    else:
        h = ((rn - gn) / d + 4.0) * 60.0
    return h, s, l


def hsl_to_rgb(h, s, l):
    c = (1.0 - abs(2.0 * l - 1.0)) * s
    hp = h / 60.0
    x = c * (1.0 - abs((hp % 2.0) - 1.0))
    if hp < 1:
        r, g, b = c, x, 0.0
    elif hp < 2:
        r, g, b = x, c, 0.0
    elif hp < 3:
        r, g, b = 0.0, c, x
    elif hp < 4:
        r, g, b = 0.0, x, c
    elif hp < 5:
        r, g, b = x, 0.0, c
    else:
        r, g, b = c, 0.0, x
    m = l - c / 2.0
    return (r + m) * 255.0, (g + m) * 255.0, (b + m) * 255.0


def is_cloth_red(r, gch, b):
    h, s, l = rgb_to_hsl(r, gch, b)
    if s < 0.48:
        return False
    if not (h <= 16 or h >= 345):
        return False
    if l > 0.72 or l < 0.04:
        return False
    if r < 35:
        return False
    if gch > r * 0.32:
        return False
    if b > r * 0.32:
        return False
    return True


def is_cloth_seam(r, gch, b):
    if is_cloth_red(r, gch, b):
        return True
    h, s, l = rgb_to_hsl(r, gch, b)
    if not (h <= 22 or h >= 338):
        return False
    if l > 0.55 or l < 0.02:
        return False
    if r < 22:
        return False
    if r <= gch + 12 or r <= b + 12:
        return False
    if gch > r * 0.45 or b > r * 0.45:
        return False
    return s > 0.25


def is_cloth_speck(r, gch, b):
    """Bright pink coat leftovers only — not dark seams (those tint eye sockets)."""
    if is_cloth_red(r, gch, b):
        return True
    h, s, l = rgb_to_hsl(r, gch, b)
    if not (h <= 28 or h >= 330):
        return False
    if s < 0.4 or l < 0.15 or l > 0.7:
        return False
    if r < 150:
        return False
    if r <= gch + 80 or r <= b + 80:
        return False
    if gch > r * 0.55 or b > r * 0.55:
        return False
    return True


def is_skin_or_hair(r, gch, b):
    if is_cloth_red(r, gch, b):
        return False
    h, s, l = rgb_to_hsl(r, gch, b)
    if l >= 0.18 and l <= 0.9 and h >= 5 and h <= 55 and gch > r * 0.22:
        return True
    if l >= 0.08 and l <= 0.5 and (h <= 45 or h >= 340) and gch > max(8, r * 0.18) and gch + 8 >= b:
        return True
    if l <= 0.42 and h >= 5 and h <= 45 and r >= 18 and gch > r * 0.18 and gch < r * 0.75:
        return True
    return False


def dilate_mask(mask, w, h, rad):
    out = bytearray(mask)
    r2 = rad * rad
    for y in range(h):
        for x in range(w):
            if not mask[y * w + x]:
                continue
            for dy in range(-rad, rad + 1):
                yy = y + dy
                if yy < 0 or yy >= h:
                    continue
                span = int(math.floor(math.sqrt(r2 - dy * dy)))
                for dx in range(-span, span + 1):
                    xx = x + dx
                    if 0 <= xx < w:
                        out[yy * w + xx] = 1
    return out


def key_background(im: Image.Image) -> Image.Image:
    im = im.convert("RGBA")
    px = im.load()
    w, h = im.size
    for y in range(h):
        for x in range(w):
            r, gch, b, a = px[x, y]
            pink = r > 180 and b > 110 and gch < 90 and r > gch * 3
            if pink or a < 16:
                px[x, y] = (r, gch, b, 0)
                continue
            spill = min(r, b) - gch
            if spill > 40 and gch < 140:
                keep = max(0.0, 1.0 - (spill - 40) / 90.0)
                px[x, y] = (r, gch, b, int(round(255 * keep)))
    # Fit into 512 like keyBackground
    bbox = None
    for y in range(h):
        for x in range(w):
            if px[x, y][3] > 24:
                if bbox is None:
                    bbox = [x, y, x, y]
                else:
                    bbox[0] = min(bbox[0], x)
                    bbox[1] = min(bbox[1], y)
                    bbox[2] = max(bbox[2], x)
                    bbox[3] = max(bbox[3], y)
    if bbox is None:
        return Image.new("RGBA", (512, 512), (0, 0, 0, 0))
    min_x, min_y, max_x, max_y = bbox
    bw = max(1, max_x - min_x + 1)
    bh = max(1, max_y - min_y + 1)
    crop = im.crop((min_x, min_y, max_x + 1, max_y + 1))
    S = 512
    draw = int(round(S * 0.92))
    fit = draw / max(bw, bh)
    dw = int(round(bw * fit))
    dh = int(round(bh * fit))
    fitted = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    resized = crop.resize((dw, dh), Image.NEAREST)
    fitted.paste(resized, ((S - dw) // 2, (S - dh) // 2))
    return fitted


def find_cloth_paint_mask(data, w, h):
    n = w * h
    cloth = bytearray(n)
    seam = bytearray(n)
    speck = bytearray(n)
    for i in range(n):
        p = i * 4
        if data[p + 3] <= 20:
            continue
        r, gch, b = data[p], data[p + 1], data[p + 2]
        if is_cloth_red(r, gch, b):
            cloth[i] = 1
        elif is_cloth_seam(r, gch, b):
            seam[i] = 1
        elif is_cloth_speck(r, gch, b):
            speck[i] = 1
    bridged = dilate_mask(cloth, w, h, max(4, round(w / 64)))
    seen = bytearray(n)
    best = []
    for i in range(n):
        if seen[i] or not bridged[i]:
            continue
        stack = [i]
        seen[i] = 1
        comp = []
        while stack:
            q = stack.pop()
            comp.append(q)
            qx = q % w
            for nq in (q - 1, q + 1, q - w, q + w):
                if nq < 0 or nq >= n:
                    continue
                nx = nq % w
                if abs(nx - qx) > 1:
                    continue
                if seen[nq] or not bridged[nq]:
                    continue
                seen[nq] = 1
                stack.append(nq)
        if len(comp) > len(best):
            best = comp
    paint = bytearray(n)
    for i in best:
        if cloth[i]:
            paint[i] = 1
    for _pass in range(16):
        added = 0
        for y in range(h):
            for x in range(w):
                i = y * w + x
                if paint[i] or not (cloth[i] or seam[i] or speck[i]):
                    continue
                if (
                    (x > 0 and paint[i - 1])
                    or (x + 1 < w and paint[i + 1])
                    or (y > 0 and paint[i - w])
                    or (y + 1 < h and paint[i + w])
                ):
                    paint[i] = 1
                    added += 1
        if not added:
            break
    near_paint = dilate_mask(paint, w, h, 2)
    for i in range(n):
        if not paint[i] and near_paint[i] and (cloth[i] or seam[i] or speck[i]):
            paint[i] = 1
    min_y = h
    max_y = 0
    min_x = w
    max_x = 0
    count = 0
    sum_x = 0
    sum_y = 0
    for i in range(n):
        if not paint[i]:
            continue
        x = i % w
        y = i // w
        count += 1
        sum_x += x
        sum_y += y
        min_x = min(min_x, x)
        max_x = max(max_x, x)
        min_y = min(min_y, y)
        max_y = max(max_y, y)
    if not count:
        return paint, {"x": 0.5, "y": 0.5, "frac": 0.5}, 0
    return (
        paint,
        {
            "x": sum_x / count / w,
            "y": 1 - sum_y / count / h,
            "frac": max(0.2, min(max_x - min_x + 1, max_y - min_y + 1) / min(w, h)),
        },
        min_y + (max_y - min_y) * 0.36,
    )


def recolor_belly(source: Image.Image, hue: float) -> Image.Image:
    src = source.convert("RGBA")
    w, h = src.size
    data = bytearray(src.tobytes())
    paint, _belly, head_zone = find_cloth_paint_mask(data, w, h)
    paint_min_y = h
    paint_max_y = 0
    for i in range(w * h):
        if not paint[i]:
            continue
        y = i // w
        paint_min_y = min(paint_min_y, y)
        paint_max_y = max(paint_max_y, y)
    head_limit = paint_min_y + (paint_max_y - paint_min_y) * 0.55
    # Only upper-head skin seeds define the face band — belly false-skin must not pull it down.
    face_seed_limit = paint_min_y + (paint_max_y - paint_min_y) * 0.28
    protect = bytearray(w * h)
    face_top = h
    face_bottom = 0
    for y in range(h):
        if y > face_seed_limit:
            continue
        for x in range(w):
            i = (y * w + x) * 4
            if data[i + 3] < 20:
                continue
            if not is_skin_or_hair(data[i], data[i + 1], data[i + 2]):
                continue
            protect[y * w + x] = 1
            face_top = min(face_top, y)
            face_bottom = max(face_bottom, y)
    blocked = dilate_mask(protect, w, h, max(6, round(w / 40)))
    face_mid = (face_top + face_bottom) * 0.5 if face_top < h else head_zone
    chin_bottom = min(head_limit, max(head_zone, face_bottom + round(h * 0.02)))
    for y in range(h):
        for x in range(w):
            p = y * w + x
            if not paint[p]:
                continue
            i = p * 4
            r0, g0, b0 = data[i], data[i + 1], data[i + 2]
            if y <= chin_bottom:
                eye_protect_bottom = (
                    face_mid + round(max(8, (face_bottom - face_top) * 0.15))
                    if face_top < h
                    else face_mid
                )
                core_face = face_top < h and y >= face_top and y <= eye_protect_bottom
                if core_face:
                    # Eye band: only bright mask cloth. Dark cloth-red here is brow/socket shadow.
                    if not (is_cloth_red(r0, g0, b0) and r0 >= 110):
                        continue
                else:
                    if (
                        is_skin_or_hair(r0, g0, b0)
                        and not is_cloth_red(r0, g0, b0)
                        and not is_cloth_speck(r0, g0, b0)
                    ):
                        continue
                    if not is_cloth_red(r0, g0, b0) and not is_cloth_speck(r0, g0, b0):
                        continue
            elif is_skin_or_hair(r0, g0, b0) and not is_cloth_red(r0, g0, b0) and not is_cloth_seam(r0, g0, b0):
                continue
            _, s, l = rgb_to_hsl(r0, g0, b0)
            rr, gg, bb = hsl_to_rgb(hue, min(0.82, s), l)
            data[i] = int(round(rr))
            data[i + 1] = int(round(gg))
            data[i + 2] = int(round(bb))
    out = Image.frombytes("RGBA", (w, h), bytes(data))
    return out


def sheet_for(rank: str):
    src_path = UNITS / f"rank-{rank}.jpg"
    if not src_path.exists():
        raise SystemExit(f"missing {src_path}")
    keyed = key_background(Image.open(src_path))
    thumbs = []
    OUT_ART.mkdir(parents=True, exist_ok=True)
    OUT_DIST.mkdir(parents=True, exist_ok=True)
    for color in COLORS:
        rec = recolor_belly(keyed, BELLY_HUE[color])
        rec.save(OUT_ART / f"rank{rank}-{color}.png")
        thumbs.append(rec.resize((256, 256), Image.NEAREST))
    sheet = Image.new("RGB", (256 * 4, 256), (24, 24, 28))
    for i, th in enumerate(thumbs):
        sheet.paste(th, (i * 256, 0), th)
    sheet.save(OUT_ART / f"rank{rank}-colors.png")
    sheet.save(OUT_DIST / f"rank{rank}-colors.png")
    print(f"wrote rank{rank}-colors.png")


if __name__ == "__main__":
    ranks = sys.argv[1:] or ["7"]
    for rank in ranks:
        sheet_for(rank)
