"""
car.png: the rigs' textures (CarMesh.java names the tiles).

Big tiles are 64 pixels for 2.9 units of car, laid straight on from the side or from above, so paint, flames and rust run
on across the panels. In a side tile the car's nose is at the right, the ground at row 37 and the roof at row 8.
Small pictures (32 pixels) fill one face each: gauges, lamps, grilles, wheels.
"""
import math
import os

import numpy as np
from PIL import Image, ImageDraw

S = 64


def _noise(rng, n, cells):
    g = rng.random((cells + 1, cells + 1))
    t = np.linspace(0, cells, n, endpoint=False)
    i = t.astype(int)
    f = (t - i) ** 2 * (3 - 2 * (t - i))
    a = g[i][:, i] * (1 - f)[None, :] + g[i][:, i + 1] * f[None, :]
    b = g[i + 1][:, i] * (1 - f)[None, :] + g[i + 1][:, i + 1] * f[None, :]
    return a * (1 - f)[:, None] + b * f[:, None]


def _fill(rng, col, grain=5, blotch=10):
    a = np.zeros((S, S, 4))
    a[..., :3] = col
    a[..., :3] += ((_noise(rng, S, 6) - 0.5) * 2 * blotch)[..., None] + rng.integers(-grain, grain + 1, (S, S))[..., None]
    a[..., 3] = 255
    return a


def _rust(rng, a, amount, rows=None):
    """Eats rust into a tile: brown patches with an orange edge. amount 0 to 1, rows weights it from top to bottom."""
    n = _noise(rng, S, 9) * 0.6 + _noise(rng, S, 20) * 0.4
    w = np.ones(S) if rows is None else np.asarray(rows)
    k = n + (amount * w)[:, None]
    edge, deep = k > 0.95, k > 1.03
    a[edge, :3] = np.array([122, 70, 42]) + rng.integers(-10, 11, (int(edge.sum()), 1))
    a[deep, :3] = np.array([74, 46, 34]) + rng.integers(-9, 10, (int(deep.sum()), 1))


def _chips(rng, a, n, col):
    for _ in range(n):
        x, y = rng.integers(1, S - 2, 2)
        a[y, x:x + rng.integers(1, 3), :3] = col


def _patches(rng, a, n, rows=(8, 37)):
    """Panels from other cars: a different colour, a dark edge where they meet, rivets along the sides."""
    for _ in range(n):
        w, h = rng.integers(6, 15), rng.integers(4, 9)
        x, y = rng.integers(0, S - w), rng.integers(rows[0], max(rows[0] + 1, rows[1] - h))
        col = np.array([(112, 108, 104), (134, 92, 62), (88, 80, 74), (150, 132, 104)][rng.integers(0, 4)])
        a[y:y + h, x:x + w, :3] = col + rng.integers(-7, 8, (h, w, 1))
        a[y, x:x + w, :3] = col * 1.25
        a[y + h - 1, x:x + w, :3] = col * 0.45
        a[y:y + h, x + w - 1, :3] = col * 0.55
        a[y + 1, x + 1:x + w - 1:3, :3] = (188, 180, 166)
        a[y + h - 2, x + 1:x + w - 1:3, :3] = (52, 46, 42)


def _runs(rng, a, n, top=10):
    """Streaks of rust running down from a seam."""
    for _ in range(n):
        x, y, h = rng.integers(0, S), rng.integers(top, 32), rng.integers(3, 9)
        for k in range(h):
            if y + k < S:
                a[y + k, x, :3] = a[y + k, x, :3] * (0.35 + 0.5 * k / h) + np.array([104, 60, 36]) * (0.65 - 0.5 * k / h)


def _dust(rng, a, side, k=0.6):
    """Sand over everything: thick by the ground on a side, in drifts on top."""
    n = _noise(rng, S, 7)
    for y in range(S):
        f = np.clip((y - 23) / 15.0, 0, 1) * k + 0.08 if side else 0.24 * k
        w = np.clip(f * (0.6 + 0.8 * n[y]), 0, 0.8)[:, None]
        a[y, :, :3] = a[y, :, :3] * (1 - w) + np.array([176, 134, 88]) * w


def paints(rng):
    low = np.clip((np.arange(S) - 24) / 12.0, 0, 1) * np.where(np.arange(S) < 40, 1, 0)  # towards the sills
    out = {}
    # War Rig: desert sand over a dark lower half, rusting from the sills up
    a = _fill(rng, (186, 146, 92), 4, 9)
    a[28:, :, :3] = np.array([58, 54, 52]) + rng.integers(-4, 5, (S - 28, S, 1))
    a[27, :, :3] = (222, 208, 176)
    _rust(rng, a, 0.32, low)
    _chips(rng, a, 26, (120, 92, 60))
    out[0] = a
    a = _fill(rng, (194, 154, 98), 4, 9)
    _rust(rng, a, 0.16)
    _chips(rng, a, 22, (126, 96, 62))
    out[1] = a
    # Interceptor: soot black gone dull in the sun, with what's left of an old red stripe over the top
    a = _fill(rng, (40, 40, 44), 3, 7)
    a[19:22, :, :3] += 9
    a[31:, :, :3] = np.array([30, 28, 30]) + rng.integers(-3, 4, (S - 31, S, 1))
    _chips(rng, a, 30, (78, 76, 76))
    out[2] = a
    a = _fill(rng, (44, 44, 48), 3, 8)
    worn = _noise(rng, S, 14)
    for y0, y1 in ((27, 30), (34, 37)):
        keep = worn[y0:y1] < 0.58
        a[y0:y1, :, :3][keep] = np.array([112, 38, 30]) + rng.integers(-7, 8, (int(keep.sum()), 1))
    _chips(rng, a, 30, (80, 78, 78))
    out[3] = a
    # Juggernaut: olive drab in camouflage
    for i, seed in ((4, 1), (5, 2)):
        a = _fill(rng, (92, 100, 58), 4, 7)
        n1, n2 = _noise(rng, S, 7), _noise(rng, S, 8)
        a[n1 > 0.62, :3] = np.array([56, 62, 40]) + rng.integers(-4, 5, (int((n1 > 0.62).sum()), 1))
        a[n2 > 0.68, :3] = np.array([128, 108, 70]) + rng.integers(-4, 5, (int((n2 > 0.68).sum()), 1))
        _rust(rng, a, 0.2, low if i == 4 else None)
        _chips(rng, a, 20, (140, 138, 120))
        out[i] = a
    # Skimmer: teal over cream with a red boot line
    a = _fill(rng, (38, 130, 134), 4, 7)
    a[27:30, :, :3] = np.array([232, 226, 206]) + rng.integers(-5, 6, (3, S, 1))
    a[30:, :, :3] = np.array([150, 44, 36]) + rng.integers(-5, 6, (S - 30, S, 1))
    _rust(rng, a, 0.2, low)
    out[6] = a
    a = _fill(rng, (44, 140, 142), 4, 7)
    _rust(rng, a, 0.1)
    out[7] = a
    # Spray cans. Flames: licking back from the nose
    a = _fill(rng, (22, 20, 24), 3, 4)
    for y in range(S):
        f = 0.5 + 0.5 * math.sin(y * 0.95) * 0.7 + 0.3 * math.sin(y * 2.1 + 1)
        tip = 12 + 26 * (1 - max(0.0, min(1.0, f)))
        for x in range(S):
            d = x - tip
            if d > 15:
                a[y, x, :3] = (255, 222, 70)
            elif d > 8:
                a[y, x, :3] = (252, 158, 30)
            elif d > 2:
                a[y, x, :3] = (226, 78, 22)
            elif d > 0:
                a[y, x, :3] = (140, 28, 18)
    out[8] = a
    a = _fill(rng, (232, 178, 34), 4, 6)
    for y in range(S):
        for x in range(S):
            if (x + y) % 12 < 6:
                a[y, x, :3] = np.array([30, 28, 30]) + rng.integers(-3, 4)
    out[9] = a
    a = _fill(rng, (136, 72, 36), 8, 18)
    _rust(rng, a, 0.5)
    out[10] = a
    a = _fill(rng, (96, 112, 62), 4, 6)
    for lim, col, c in ((0.6, (54, 66, 38), 8), (0.66, (134, 110, 72), 9), (0.72, (30, 32, 26), 10)):
        n = _noise(rng, S, c)
        a[n > lim, :3] = np.array(col) + rng.integers(-4, 5, (int((n > lim).sum()), 1))
    out[11] = a
    a = _fill(rng, (176, 180, 190), 2, 4)
    for y in range(S):
        k = math.sin(y * 0.55) * 38 + math.sin(y * 0.2 + 2) * 22
        a[y, :, :3] += k
    a[20:22, :, :3] = (246, 248, 252)
    out[12] = a
    a = _fill(rng, (236, 134, 30), 4, 7)
    for x0 in range(-4, S, 9):
        w = rng.uniform(1.6, 3.0)
        ph = rng.uniform(0, 6)
        for y in range(S):
            c = x0 + 2.6 * math.sin(y * 0.3 + ph)
            t = w * (0.5 + 0.5 * abs(math.sin(y * 0.16 + ph)))
            for x in range(S):
                if abs(x - c) < t:
                    a[y, x, :3] = (28, 22, 22)
    out[13] = a
    # Years out in the sand: paint gone to bare metal, odd panels, rust and dust. The spray cans only get a little of it.
    for i in range(8):
        a, side = out[i], i % 2 == 0
        n = _noise(rng, S, 11) * 0.55 + _noise(rng, S, 24) * 0.45
        bare = n > (0.74 if i in (2, 3) else 0.69)
        a[bare, :3] = np.array([104, 98, 92]) + rng.integers(-9, 10, (int(bare.sum()), 1))
        black = i in (2, 3)
        if black:
            # Kept in one piece: no odd panels, but the sills have all but rotted through.
            _rust(rng, a, 0.5, np.clip((np.arange(S) - 24) / 8.0, 0, 1) if side else np.full(S, 0.15))
        else:
            _patches(rng, a, 5, (9, 34) if side else (10, 54))
        _rust(rng, a, 0.2 if black else 0.36, None if not side else np.clip(0.7 + low * 0.55, 0, 1.3))
        _runs(rng, a, 11 if black else 34)
        _dust(rng, a, side, 0.4 if black else 0.6)
    for i in (8, 9, 11, 12, 13):
        _rust(rng, out[i], 0.4 if i == 12 else 0.3)
        _runs(rng, out[i], 30 if i == 12 else 14)
        _dust(rng, out[i], False, 0.5)
    return out


def coats(rng):
    """For any color: bare metal (40 side, 41 top) and white paint with holes in it (42, 43) that's tinted over it."""
    out = {}
    low = np.clip((np.arange(S) - 22) / 14.0, 0, 1)
    for k in range(2):
        a = _fill(rng, (96, 86, 78), 7, 12)
        _rust(rng, a, 0.55)
        _dust(rng, a, k == 0, 0.5)
        out[40 + k] = a
        b = _fill(rng, (226, 226, 226), 5, 14)
        if k == 0:
            b[20:23, :, :3] += 12
            b[30:, :, :3] *= 0.72
        _chips(rng, b, 24, (186, 184, 180))
        n = _noise(rng, S, 9) * 0.6 + _noise(rng, S, 20) * 0.4
        gone = n + ((0.05 + 0.22 * low) if k == 0 else np.full(S, 0.07))[:, None] > 0.72
        if k == 0:
            gone |= rng.random((S, S)) < (0.2 * low ** 2)[:, None]
        b[gone] = 0
        out[42 + k] = b
    return out


def materials(rng):
    out = {}
    a = _fill(rng, (64, 64, 70), 5, 9)
    _rust(rng, a, 0.36)
    _chips(rng, a, 34, (118, 114, 112))
    _dust(rng, a, False, 0.5)
    out[14] = a  # steel
    a = _fill(rng, (150, 146, 142), 5, 12)
    for y in range(S):
        for x in range(S):
            a[y, x, :3] += 24 * math.sin((x + y) * 0.9) + 14 * math.sin((x - y) * 0.37)
    _rust(rng, a, 0.3)
    out[15] = a  # chrome
    for i, c in ((16, (150, 84, 44)), (17, (40, 38, 42))):
        a = _fill(rng, c, 5, 8)
        a[3::7, :, :3] *= 0.72
        a[4::7, :, :3] *= 1.14
        a[:, 5::9, :3] *= 0.86
        out[i] = a  # leather, pleated
    a = _fill(rng, (74, 30, 32), 9, 6)
    out[18] = a  # carpet
    a = _fill(rng, (46, 46, 52), 3, 4)
    a[::2, ::2, :3] += 5
    out[19] = a  # dash
    a = _fill(rng, (30, 30, 33), 3, 4)
    out[20] = a  # rubber
    a = _fill(rng, (142, 106, 66), 6, 12)
    for y in range(0, S, 5):
        a[y, :, :3] *= 0.5
        x = rng.integers(0, S)
        a[y:y + 5, x, :3] *= 0.6
    for y in range(S):
        a[y, :, :3] += 7 * math.sin(y * 1.7)
    out[21] = a  # planks
    a = _fill(rng, (112, 114, 120), 4, 7)
    for y in range(S):
        for x in range(S):
            if (x + 2 * (y // 2 % 2)) % 4 == 0 and y % 2 == 0:
                a[y, x, :3] += 46
            elif (x + 2 * (y // 2 % 2)) % 4 == 1:
                a[y, x, :3] -= 16
    out[22] = a  # tread plate
    a = _fill(rng, (150, 136, 104), 6, 8)
    a[::2, ::2, :3] -= 8
    a[1::2, 1::2, :3] -= 8
    a[:, ::16, :3] *= 0.75
    out[23] = a  # canvas
    a = _fill(rng, (108, 66, 44), 7, 16)
    _rust(rng, a, 0.4)
    out[24] = a  # rust
    a = _fill(rng, (120, 118, 112), 6, 4)
    for y in range(S):
        for x in range(S):
            if x % 4 and y % 4:
                a[y, x] = 0
    out[25] = a  # mesh
    a = _fill(rng, (38, 38, 42), 3, 5)
    a[:, ::5, :3] *= 0.55
    a[:, 2::5, :3] *= 1.35
    out[26] = a  # skirt
    a = np.zeros((S, S, 4))
    a[...] = (150, 196, 206, 30)
    for y in range(S):
        for x in range(S):
            k = (x * 1.0 + y) % 32
            if k < 5 or 8 < k < 10:
                a[y, x] = (226, 244, 248, 48)
    out[27] = a  # glass
    a = _fill(rng, (122, 70, 36), 5, 10)
    a[::3, :, :3] *= 0.86
    out[28] = a  # varnished wood
    a = _fill(rng, (112, 92, 78), 6, 16)
    _rust(rng, a, 0.34)
    for x in range(0, S, 10):
        a[:, x, :3] *= 0.5
        a[2::6, (x + 2) % S, :3] = (196, 188, 172)
    out[29] = a  # scrap plates
    a = _fill(rng, (150, 150, 154), 5, 9)
    a[::3, :, :3] *= 0.74
    out[30] = a  # cast engine
    a = _fill(rng, (74, 72, 72), 6, 8)
    _rust(rng, a, 0.16)
    a[::4, :, :3] *= 0.7
    out[31] = a  # track links
    return out


# ------------------------------------------------------------------ small pictures, drawn at four times the size
D = 32


def _pic(fn, bg=(0, 0, 0, 0), k=4):
    im = Image.new("RGBA", (D * k, D * k), bg)
    d = ImageDraw.Draw(im)
    fn(d, D * k)
    return im.resize((D, D), Image.BOX)


def _circle(d, n, r, col, cx=0.5, cy=0.5):
    d.ellipse([(cx - r) * n, (cy - r) * n, (cx + r) * n - 1, (cy + r) * n - 1], fill=col)


def _hard(im):
    """Cut-out edges, so discs don't get a grey rim."""
    a = np.array(im)
    a[..., 3] = np.where(a[..., 3] > 110, 255, 0)
    return Image.fromarray(a)


def gauge(red0, red1, ticks, needle_hole=True):
    def draw(d, n):
        _circle(d, n, 0.5, (176, 178, 184))
        _circle(d, n, 0.44, (18, 20, 24))
        for i in range(ticks + 1):
            t = i / ticks
            ang = math.radians(-130 + 260 * t)
            hot = red0 <= t <= red1
            r0, r1 = (0.3 if i % 2 == 0 else 0.35), 0.41
            x, y = math.sin(ang), -math.cos(ang)
            d.line([(0.5 + x * r0) * n, (0.5 + y * r0) * n, (0.5 + x * r1) * n, (0.5 + y * r1) * n],
                   fill=(255, 84, 60) if hot else (240, 236, 214), width=max(2, n // 32))
        d.rectangle([0.4 * n, 0.68 * n, 0.6 * n, 0.76 * n], fill=(90, 210, 190))
    return draw


def pictures(rng):
    p = {}

    def lamp(d, n):
        _circle(d, n, 0.5, (150, 146, 130))
        _circle(d, n, 0.45, (236, 226, 178))
        _circle(d, n, 0.3, (255, 250, 222))
        for k in range(5):
            x = (0.2 + k * 0.15) * n
            d.line([x, 0.1 * n, x, 0.9 * n], fill=(214, 202, 156), width=n // 40)
        _circle(d, n, 0.1, (255, 255, 250), 0.38, 0.36)
    p[0] = _pic(lamp, (150, 146, 130, 255))

    def tail(d, n):
        d.rectangle([0, 0, n, n], fill=(84, 16, 16))
        d.rectangle([n * 0.06, n * 0.06, n * 0.94, n * 0.94], fill=(214, 34, 28))
        for k in range(1, 6):
            d.line([0, k * n / 6, n, k * n / 6], fill=(246, 84, 62), width=n // 24)
    p[1] = _pic(tail)

    def amber(d, n):
        d.rectangle([0, 0, n, n], fill=(214, 116, 20))
        for k in range(1, 6):
            d.line([k * n / 6, 0, k * n / 6, n], fill=(252, 172, 60), width=n // 24)
    p[2] = _pic(amber)

    def grille(d, n):
        d.rectangle([0, 0, n, n], fill=(14, 14, 16))
        for k in range(9):
            x = (k + 0.5) / 9 * n
            d.rectangle([x - n * 0.025, 0, x + n * 0.025, n], fill=(168, 170, 176))
            d.rectangle([x - n * 0.025, 0, x - n * 0.008, n], fill=(224, 226, 230))
        d.rectangle([0, n * 0.47, n, n * 0.53], fill=(120, 122, 128))
    p[3] = _pic(grille)
    p[4] = _hard(_pic(gauge(0.82, 1, 12)))
    p[5] = _hard(_pic(gauge(0, 0.2, 8)))

    def radio(d, n):
        d.rectangle([0, 0, n, n], fill=(28, 28, 32))
        d.rectangle([n * 0.24, n * 0.14, n * 0.76, n * 0.5], fill=(70, 196, 150))
        for k, h in enumerate((0.1, 0.22, 0.14, 0.28, 0.18, 0.08)):
            x = (0.3 + k * 0.075) * n
            d.rectangle([x, (0.46 - h) * n, x + n * 0.04, 0.46 * n], fill=(16, 60, 48))
        _circle(d, n, 0.1, (190, 190, 196), 0.12, 0.5)
        _circle(d, n, 0.1, (190, 190, 196), 0.88, 0.5)
        for k in range(5):
            d.rectangle([(0.26 + k * 0.1) * n, 0.66 * n, (0.33 + k * 0.1) * n, 0.84 * n], fill=(206, 200, 180))
    p[6] = _pic(radio)

    def rim(dark, spokes, face):
        def draw(d, n):
            _circle(d, n, 0.5, (122, 104, 90))
            _circle(d, n, 0.44, dark)
            for k in range(spokes):
                a = 2 * math.pi * k / spokes - math.pi / 2
                px, py = -math.sin(a), math.cos(a)
                pts = []
                for r, w in ((0.08, 0.07), (0.46, 0.1), (0.46, -0.1), (0.08, -0.07)):
                    pts.append(((0.5 + math.cos(a) * r + px * w) * n, (0.5 + math.sin(a) * r + py * w) * n))
                d.polygon(pts, fill=face)
                d.line([pts[0], pts[1]], fill=(150, 128, 108), width=n // 40)
            _circle(d, n, 0.17, (98, 64, 46))
            for k in range(spokes):
                a = 2 * math.pi * (k + 0.5) / spokes - math.pi / 2
                _circle(d, n, 0.022, (40, 40, 44), 0.5 + math.cos(a) * 0.12, 0.5 + math.sin(a) * 0.12)
        return draw
    p[7] = _hard(_pic(rim((22, 20, 20), 5, (112, 96, 84))))

    def moon(d, n):
        _circle(d, n, 0.5, (150, 138, 126))
        for k in range(10):
            r = 0.46 - k * 0.04
            v = int(132 + 34 * math.sin(k * 1.3))
            _circle(d, n, r, (v + 8, v, v - 8))
        d.polygon([(0.5 * n, 0.5 * n), (0.1 * n, 0.24 * n), (0.24 * n, 0.1 * n)], fill=(186, 172, 156))
        d.polygon([(0.5 * n, 0.5 * n), (0.9 * n, 0.76 * n), (0.76 * n, 0.9 * n)], fill=(186, 172, 156))
    p[8] = _hard(_pic(moon))

    def side(d, n):
        _circle(d, n, 0.5, (34, 34, 37))
        _circle(d, n, 0.45, (27, 27, 30))
        for k in range(28):
            a = 2 * math.pi * k / 28
            d.line([(0.5 + math.cos(a) * 0.44) * n, (0.5 + math.sin(a) * 0.44) * n, (0.5 + math.cos(a) * 0.49) * n, (0.5 + math.sin(a) * 0.49) * n],
                   fill=(52, 52, 56), width=n // 40)
        for s in (20, 200):
            d.arc([0.12 * n, 0.12 * n, 0.88 * n, 0.88 * n], s, s + 70, fill=(206, 200, 184), width=n // 28)
    p[9] = _hard(_pic(side))

    def jerry(d, n):
        d.rectangle([0, 0, n, n], fill=(168, 30, 24))
        d.rectangle([n * 0.08, n * 0.08, n * 0.92, n * 0.92], outline=(120, 18, 16), width=n // 20)
        d.line([n * 0.12, n * 0.12, n * 0.88, n * 0.88], fill=(122, 18, 16), width=n // 14)
        d.line([n * 0.88, n * 0.12, n * 0.12, n * 0.88], fill=(122, 18, 16), width=n // 14)
        d.line([n * 0.1, n * 0.05, n * 0.9, n * 0.05], fill=(214, 70, 56), width=n // 20)
    p[10] = _pic(jerry)

    def nitro(d, n):
        d.rectangle([0, 0, n, n], fill=(30, 84, 196))
        d.rectangle([0, 0, n, n * 0.14], fill=(210, 212, 218))
        d.rectangle([0, n * 0.36, n, n * 0.68], fill=(240, 240, 240))
        for k in range(4):
            x = (0.06 + k * 0.25) * n
            d.rectangle([x, n * 0.44, x + n * 0.14, n * 0.6], fill=(204, 36, 32))
    p[11] = _pic(nitro)

    def vent(d, n):
        d.rectangle([0, 0, n, n], fill=(70, 70, 76))
        d.rectangle([n * 0.08, n * 0.1, n * 0.92, n * 0.9], fill=(12, 12, 14))
        for k in range(4):
            y = (0.2 + k * 0.19) * n
            d.rectangle([n * 0.08, y, n * 0.92, y + n * 0.07], fill=(104, 104, 110))
    p[12] = _pic(vent)

    def plate(d, n):
        d.rectangle([0, 0, n, n], fill=(226, 218, 188))
        d.rectangle([0, 0, n - 1, n - 1], outline=(60, 54, 48), width=n // 16)
        u = n / 32
        glyph = {"G": ["111", "100", "101", "101", "111"], "3": ["111", "001", "011", "001", "111"], "5": ["111", "100", "111", "001", "111"]}
        for i, ch in enumerate("GG35"):
            for y, row in enumerate(glyph[ch]):
                for x, c in enumerate(row):
                    if c == "1":
                        x0, y0 = (4 + i * 6.4 + x * 1.7) * u, (7 + y * 3.6) * u
                        d.rectangle([x0, y0, x0 + 1.9 * u, y0 + 3.8 * u], fill=(44, 40, 44))
    p[13] = _pic(plate)

    def badge(d, n):
        _circle(d, n, 0.5, (196, 198, 204))
        _circle(d, n, 0.42, (34, 36, 42))
        for k in range(8):
            a = math.pi / 4 * k
            _circle(d, n, 0.07, (224, 150, 50), 0.5 + math.cos(a) * 0.27, 0.5 + math.sin(a) * 0.27)
        _circle(d, n, 0.25, (224, 150, 50))
        _circle(d, n, 0.11, (34, 36, 42))
    p[14] = _hard(_pic(badge))

    def mirror(d, n):
        for y in range(n):
            t = y / n
            c = (int(168 + 50 * t), int(200 + 30 * t), int(222 + 12 * t)) if t < 0.55 else (138, 124, 96)
            d.line([0, y, n, y], fill=c)
        d.polygon([(n * 0.2, 0), (n * 0.34, 0), (n * 0.1, n), (0, n)], fill=(236, 246, 250))
        d.rectangle([0, 0, n - 1, n - 1], outline=(70, 72, 78), width=n // 24)
    p[15] = _pic(mirror)

    def hazard(d, n):
        d.rectangle([0, 0, n, n], fill=(232, 182, 36))
        for k in range(-4, 8):
            x = k * n / 4
            d.polygon([(x, n), (x + n / 8, n), (x + n / 8 + n, 0), (x + n, 0)], fill=(26, 24, 26))
    p[16] = _pic(hazard)

    def speaker(d, n):
        d.rectangle([0, 0, n, n], fill=(36, 36, 40))
        _circle(d, n, 0.46, (88, 88, 94))
        _circle(d, n, 0.4, (16, 16, 18))
        for x in range(10):
            for y in range(10):
                px, py = (x + 0.5) / 10, (y + 0.5) / 10
                if (px - 0.5) ** 2 + (py - 0.5) ** 2 < 0.14:
                    _circle(d, n, 0.02, (96, 96, 102), px, py)
    p[17] = _pic(speaker)

    def blade(d, n):
        d.rectangle([0, 0, n, n], fill=(150, 104, 60))
        for k in range(6):
            d.line([k * n / 6, 0, k * n / 6, n], fill=(128, 86, 48), width=n // 30)
        d.rectangle([0, 0, n, n * 0.12], fill=(232, 190, 50))
        d.rectangle([0, n * 0.12, n, n * 0.15], fill=(60, 40, 26))
        d.rectangle([n * 0.88, 0, n, n], fill=(196, 198, 204))
    p[18] = _pic(blade)

    def switches(d, n):
        d.rectangle([0, 0, n, n], fill=(40, 40, 46))
        cols = ((230, 60, 46), (240, 180, 50), (90, 210, 110), (90, 160, 240))
        for k in range(4):
            x = (0.14 + k * 0.24) * n
            d.rectangle([x - n * 0.07, n * 0.3, x + n * 0.07, n * 0.72], fill=(18, 18, 20))
            d.rectangle([x - n * 0.045, n * (0.34 if k % 2 else 0.5), x + n * 0.045, n * (0.52 if k % 2 else 0.68)], fill=(206, 206, 212))
            _circle(d, n, 0.04, cols[k], 0.14 + k * 0.24, 0.16)
    p[19] = _pic(switches)

    def photo(d, n):
        d.rectangle([0, 0, n, n], fill=(238, 232, 214))
        d.rectangle([n * 0.1, n * 0.08, n * 0.9, n * 0.72], fill=(126, 184, 214))
        d.rectangle([n * 0.1, n * 0.52, n * 0.9, n * 0.72], fill=(112, 150, 72))
        d.rectangle([n * 0.34, n * 0.28, n * 0.62, n * 0.6], fill=(226, 128, 160))
        d.rectangle([n * 0.38, n * 0.38, n * 0.44, n * 0.46], fill=(40, 30, 40))
        d.rectangle([n * 0.52, n * 0.38, n * 0.58, n * 0.46], fill=(40, 30, 40))
        d.polygon([(n * 0.48, n * 0.28), (n * 0.38, n * 0.16), (n * 0.56, n * 0.18)], fill=(86, 168, 76))
    p[20] = _pic(photo)

    def tread(d, n):
        d.rectangle([0, 0, n, n], fill=(36, 36, 39))
        d.rectangle([0, n * 0.46, n, n * 0.54], fill=(14, 14, 16))
        for y0 in (0.0, 0.54):
            d.polygon([(n * 0.1, n * y0), (n * 0.4, n * y0), (n * 0.56, n * (y0 + 0.46)), (n * 0.26, n * (y0 + 0.46))], fill=(54, 54, 58))
            d.polygon([(n * 0.62, n * y0), (n * 0.9, n * y0), (n * 1.06, n * (y0 + 0.46)), (n * 0.78, n * (y0 + 0.46))], fill=(54, 54, 58))
    p[21] = _pic(tread)

    def number(d, n):
        # Brushed on by hand: a rough blot of off-white, the number in black, and it ran.
        for k in range(26):
            a = 2 * math.pi * k / 26
            _circle(d, n, 0.1, (206, 192, 160), 0.5 + math.cos(a) * (0.33 + 0.05 * math.sin(k * 2.7)), 0.45 + math.sin(a) * (0.3 + 0.04 * math.sin(k * 1.9)))
        _circle(d, n, 0.34, (206, 192, 160), 0.5, 0.45)
        for x, y1 in ((0.3, 0.94), (0.52, 0.88), (0.66, 0.99)):
            d.rectangle([x * n, 0.7 * n, (x + 0.035) * n, y1 * n], fill=(206, 192, 160))
        w = n // 9
        ink = (34, 28, 28)
        d.line([0.2 * n, 0.25 * n, 0.44 * n, 0.22 * n, 0.33 * n, 0.43 * n, 0.44 * n, 0.52 * n, 0.4 * n, 0.66 * n, 0.2 * n, 0.68 * n], fill=ink, width=w, joint="curve")
        d.line([0.8 * n, 0.21 * n, 0.57 * n, 0.24 * n, 0.56 * n, 0.43 * n, 0.74 * n, 0.45 * n, 0.77 * n, 0.58 * n, 0.68 * n, 0.68 * n, 0.53 * n, 0.67 * n], fill=ink, width=w, joint="curve")
        d.rectangle([0.71 * n, 0.66 * n, 0.735 * n, 0.82 * n], fill=ink)
    p[22] = _hard(_pic(number))

    def hatch(d, n):
        d.rectangle([0, 0, n, n], fill=(84, 86, 84))
        _circle(d, n, 0.44, (112, 114, 110))
        _circle(d, n, 0.36, (92, 94, 92))
        d.rectangle([n * 0.3, n * 0.46, n * 0.7, n * 0.54], fill=(150, 152, 148))
    p[23] = _pic(hatch)

    def ring(d, n):
        _circle(d, n, 0.5, (214, 64, 40))
        for k in range(4):
            a = 45 + 90 * k
            d.pieslice([0, 0, n - 1, n - 1], a - 14, a + 14, fill=(240, 236, 224))
        _circle(d, n, 0.26, (0, 0, 0, 0))
    p[24] = _hard(_pic(ring))
    p[25] = p[16]

    def bone(d, n):
        d.rectangle([0, 0, n, n], fill=(214, 200, 164))
        for _ in range(34):
            x, y = rng.random() * n, rng.random() * n
            w, h = n * (0.02 + rng.random() * 0.08), n * (0.05 + rng.random() * 0.2)
            c = int(rng.integers(-26, 20))
            d.rectangle([x, y, x + w, y + h], fill=(206 + c, 190 + c, 152 + c))
        d.rectangle([0, n * 0.9, n, n], fill=(150, 126, 90))
        d.line([n * 0.3, 0, n * 0.38, n * 0.3, n * 0.32, n * 0.6], fill=(118, 96, 68), width=n // 32)
    p[26] = _pic(bone)

    def mark(d, n):
        # A cog with a spanner through it, slapped on with a brush.
        col = (224, 214, 190)
        for k in range(8):
            a = math.pi / 4 * k + 0.2
            _circle(d, n, 0.075, col, 0.5 + math.cos(a) * 0.3, 0.46 + math.sin(a) * 0.3)
        _circle(d, n, 0.28, col, 0.5, 0.46)
        _circle(d, n, 0.15, (0, 0, 0, 0), 0.5, 0.46)
        d.line([0.16 * n, 0.8 * n, 0.84 * n, 0.14 * n], fill=col, width=n // 9)
        for x, l in ((0.3, 0.22), (0.47, 0.14), (0.62, 0.26), (0.72, 0.12)):
            d.line([x * n, 0.66 * n, x * n, (0.72 + l) * n], fill=col, width=n // 26)
    p[27] = _hard(_pic(mark))

    def rag(d, n):
        d.rectangle([0, 0, n, n], fill=(128, 34, 26))
        for k in range(9):
            x = k * n / 9
            d.rectangle([x, 0, x + n * 0.04, n], fill=(98, 24, 20) if k % 2 else (150, 48, 34))
        d.rectangle([0, n * 0.84, n, n], fill=(84, 24, 20))
    p[28] = _pic(rag)
    return p


def generate(assets):
    rng = np.random.default_rng(3507)
    im = Image.new("RGBA", (512, 512))
    big = paints(rng)
    big.update(materials(rng))
    big.update(coats(rng))
    for i, a in big.items():
        im.paste(Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), "RGBA"), (i % 8 * S, i // 8 * S))
    for i, q in pictures(rng).items():
        im.paste(q, (i % 16 * D, 256 + i // 16 * D))
    im.save(os.path.join(assets, "textures/entity/car.png"), optimize=True)


if __name__ == "__main__":
    generate(os.path.join(os.path.dirname(__file__), "../../src/main/resources/assets/golemgarage"))
