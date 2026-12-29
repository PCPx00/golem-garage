"""
Banners and framed pictures for the CurseForge page: dark purple panels, a double border with diamond corners and
chunky pixel lettering, over real in-game footage.
Usage: python3 cfpage.py <frames dir> <build.mp4> <silkscreen bold ttf> <minecraft item textures> <out dir>
The frames dir holds 1920x1080 stills named as in SHOTS below.
"""
import math
import os
import random
import subprocess
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

FR, CLIP, TTF, MC, OUT = sys.argv[1:6]
ART = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../../src/main/resources/assets/golemgarage/textures/item")
os.makedirs(OUT, exist_ok=True)
W = 840
N, MS = 24, 80
VIOLET, LILAC, DEEP = (150, 92, 232), (226, 200, 255), (22, 12, 40)


# ------------------------------------------------------------------ pieces
def frame(im, glow=1.0):
    """The double border and its diamonds, drawn straight onto the picture."""
    w, h = im.size
    d = ImageDraw.Draw(im)
    d.rectangle([0, 0, w - 1, h - 1], outline=(66, 32, 116), width=3)
    d.rectangle([3, 3, w - 4, h - 4], outline=VIOLET, width=3)
    d.rectangle([6, 6, w - 7, h - 7], outline=(44, 20, 80), width=3)
    d.rectangle([11, 11, w - 12, h - 12], outline=(104, 62, 170), width=1)
    for x, y in ((11, 11), (w - 12, 11), (11, h - 12), (w - 12, h - 12)):
        for r, c in ((11, (44, 20, 80)), (9, VIOLET), (6, LILAC), (3, (255, 255, 255))):
            d.polygon([(x - r, y), (x, y - r), (x + r, y), (x, y + r)], fill=c)
    return im


M = ("##...##", "###.###", "#######", "##.#.##", "##...##")  # the font's own M looks like an H at this size


def cells(text):
    """The text as a grid of on and off cells, five rows high."""
    f = ImageFont.truetype(TTF, 8)
    cols = []
    for ch in text:
        if ch == " ":
            g = np.zeros((5, 3), bool)
        elif ch == "M":
            g = np.array([[c == "#" for c in r] for r in M])
        else:
            im = Image.new("L", (14, 16))
            ImageDraw.Draw(im).text((1, 2), ch, font=f, fill=255)
            g = np.asarray(im) > 110
            g = g[:, np.where(g.any(0))[0].min():np.where(g.any(0))[0].max() + 1]
            g = g[np.where(g.any(1))[0].min():np.where(g.any(1))[0].max() + 1]
        cols += [g, np.zeros((5, 1), bool)]
    return np.concatenate(cols[:-1], 1)


def lettering(text, k, accent, side=(92, 48, 170), top=(255, 255, 255), low=(206, 170, 255)):
    """Pixel letters k px per cell, with a dark outline, a solid side and a soft glow. Returns (rgba, face mask)."""
    a = cells(text)
    h, w = a.shape
    dep, out, pad = max(3, round(k * .9)), max(2, round(k * .55)), 26
    S = (w * k + pad * 2 + dep, h * k + pad * 2 + dep)
    face = Image.fromarray((np.kron(a, np.ones((k, k))) * 255).astype(np.uint8))
    m = Image.new("L", S)
    m.paste(face, (pad, pad))
    solid = np.zeros((S[1], S[0]), bool)
    ma = np.asarray(m) > 0
    for i in range(dep + 1):
        solid |= np.roll(np.roll(ma, i, 0), i, 1)
    edge = np.asarray(Image.fromarray((solid * 255).astype(np.uint8)).filter(ImageFilter.MaxFilter(out * 2 + 1))) > 0
    halo = np.asarray(Image.fromarray((edge * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(11))).astype(float) / 255
    o = np.zeros((S[1], S[0], 4), np.uint8)
    o[..., :3] = accent
    o[..., 3] = halo * 130
    o[edge] = (20, 8, 38, 255)
    o[solid] = (*side, 255)
    yy, xx = np.mgrid[0:S[1], 0:S[0]]
    u = np.clip((yy - pad) / (h * k), 0, 1)[..., None]
    col = np.array(top) * (1 - u) + np.array(low) * u
    lx, ly = (xx - pad) % k, (yy - pad) % k
    col = np.where(((lx == k - 1) | (ly == k - 1))[..., None], col * .9, col)
    col = np.where(((ly == 0) & (lx < k - 1))[..., None], np.minimum(255, col * 1.05), col)
    o[ma, :3] = col[ma]
    return Image.fromarray(o), ma


def shine(rgba, ma, t):
    """A band of light that crosses the letters."""
    a = np.asarray(rgba).copy()
    h, w = ma.shape
    yy, xx = np.mgrid[0:h, 0:w]
    pos = -60 + t * (w + 260)
    band = np.clip(1 - np.abs((xx + yy * .6) - pos) / 26, 0, 1)[..., None] * ma[..., None]
    a[..., :3] = a[..., :3] * (1 - band * .9) + 255 * band * .9
    return Image.fromarray(a)


def cover(name, w, h, cx=.5, cy=.5, zoom=1.0):
    im = name if isinstance(name, Image.Image) else Image.open(os.path.join(FR, name + ".png")).convert("RGB")
    s = max(w / im.width, h / im.height) * zoom
    cw, ch = w / s, h / s
    x, y = (im.width - cw) * cx, (im.height - ch) * cy
    return im.resize((w, h), Image.LANCZOS, (x, y, x + cw, y + ch))


def violet(im, keep=.2, dark=.6):
    """Tints a picture purple, keeping a little of its own colour."""
    a = np.asarray(im).astype(float) / 255
    l = (a @ [.3, .59, .11])[..., None]
    g = np.where(l < .5, np.array([14, 6, 30]) + (np.array([112, 58, 186]) - [14, 6, 30]) * l * 2,
                 np.array([112, 58, 186]) + (np.array([238, 210, 255]) - [112, 58, 186]) * (l - .5) * 2)
    return Image.fromarray(np.clip((g * (1 - keep) + a * 255 * keep) * dark, 0, 255).astype(np.uint8))


def vignette(im, power=.75, mid=0.0):
    a = np.asarray(im).astype(float)
    h, w = a.shape[:2]
    yy, xx = np.mgrid[0:h, 0:w]
    r = np.sqrt(((xx / w - .5) * 2) ** 2 + ((yy / h - .5) * 2) ** 2)
    return Image.fromarray(np.clip(a * (1 - power * np.clip(r - mid, 0, 1) ** 1.6)[..., None], 0, 255).astype(np.uint8))


def chest():
    """The front of a chest, cut from its entity texture."""
    t = Image.open(os.path.join(MC, "../entity/chest/normal.png")).convert("RGBA").transpose(Image.FLIP_TOP_BOTTOM)
    o = Image.new("RGBA", (16, 16))
    o.paste(t.crop((14, 64 - 19, 28, 64 - 14)), (1, 1))
    o.paste(t.crop((14, 64 - 43, 28, 64 - 33)), (1, 5))
    o.paste(t.crop((1, 64 - 5, 3, 64 - 1)), (7, 4))
    return o


def icon(path, k=2):
    im = chest() if path == "chest" else Image.open(os.path.join(ART, path) if not path.startswith("mc:") else os.path.join(MC, path[3:])).convert("RGBA")
    im = im.crop((0, 0, im.width, im.width))
    k = k * 32 // im.width
    im = im.resize((im.width * k, im.width * k), Image.NEAREST)
    pad = 14
    o = Image.new("RGBA", (im.width + pad * 2, im.height + pad * 2))
    s = Image.new("L", o.size)
    s.paste(im.split()[3], (pad, pad))
    glow = s.filter(ImageFilter.MaxFilter(5)).filter(ImageFilter.GaussianBlur(7)).point(lambda v: int(v * .55))
    o.paste(Image.new("RGBA", o.size, (176, 120, 255, 255)), (0, 0), glow)
    rim = Image.new("RGBA", o.size, (20, 8, 38, 255))
    o.paste(rim, (0, 0), s.filter(ImageFilter.MaxFilter(5)))
    o.alpha_composite(im, (pad, pad))
    return o


class Stars:
    def __init__(self, n, w, h, seed, clear=None):
        r = random.Random(seed)
        self.s = []
        while len(self.s) < n:
            x, y = r.randrange(24, w - 24), r.randrange(20, h - 20)
            if not clear or not (clear[0] < x < clear[2] and clear[1] < y < clear[3]):
                self.s.append((x, y, r.random(), r.choice((1, 1, 2)), r.choice(((255, 255, 255), LILAC, (190, 140, 255)))))

    def draw(self, im, t):
        d = ImageDraw.Draw(im)
        for x, y, ph, big, c in self.s:
            v = math.sin((t + ph) * 2 * math.pi)
            if v < -.2:
                continue
            d.rectangle([x, y, x + 1, y + 1], fill=c)
            if big == 2 and v > .5:
                d.rectangle([x - 4, y, x + 5, y + 1], fill=c)
                d.rectangle([x, y - 4, x + 1, y + 5], fill=c)


def gif(name, ims, ms=MS, colors=160, dither="none"):
    tmp = os.path.join(OUT, "_f")
    os.makedirs(tmp, exist_ok=True)
    for i, im in enumerate(ims):
        im.convert("RGB").save("%s/%03d.png" % (tmp, i), compress_level=1)
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-framerate", str(1000 / ms), "-i", tmp + "/%03d.png", "-vf",
                    "split[a][b];[a]palettegen=max_colors=%d:stats_mode=full[p];[b][p]paletteuse=dither=%s:diff_mode=rectangle" % (colors, dither),
                    "-loop", "0", os.path.join(OUT, name + ".gif")], check=True)
    for i in range(len(ims)):
        os.remove("%s/%03d.png" % (tmp, i))
    os.rmdir(tmp)
    print(name, os.path.getsize(os.path.join(OUT, name + ".gif")) // 1024, "KB")


# ------------------------------------------------------------------ banners
def header():
    h = 470
    src = np.asarray(cover("outro1", W, h - 62, .5, .9, 1.06))
    bg = Image.fromarray(np.concatenate([src[62:0:-1], src]))  # more sky above, for the name
    a = np.asarray(violet(bg, .42, 1.05)).astype(float)
    yy = np.mgrid[0:h, 0:W][0] / h
    a *= (1 - .5 * np.clip(1 - yy * 1.7, 0, 1))[..., None]
    bg = vignette(Image.fromarray(a.astype(np.uint8)), .5, .35)
    rows = [lettering(s, 12, (190, 110, 255)) for s in ("GOLEM", "GARAGE")]
    stars = Stars(26, W, 300, 4, (130, 40, 710, 250))
    out = []
    for i in range(N):
        t = i / N
        im = bg.copy().convert("RGBA")
        stars.draw(im, t)
        y = 6
        for j, (l, m) in enumerate(rows):
            s = shine(l, m, (t * 1.7 - .15 - j * .12))
            im.alpha_composite(s, ((W - s.width) // 2 + 5, y))
            y += 88
        out.append(frame(im))
    gif("header", out, 80, 224, "bayer:bayer_scale=4")


def banner(name, text, left, right, bg, accent=(170, 100, 255), cx=.5, cy=.5, zoom=1.0, seed=1):
    h = 143
    base = vignette(violet(cover(bg, W, h, cx, cy, zoom), .16, .5), .55, .1).filter(ImageFilter.GaussianBlur(1.2))
    a = np.asarray(base).astype(float)
    yy, xx = np.mgrid[0:h, 0:W]
    glow = np.exp(-(((xx - W / 2) / 250) ** 2 + ((yy - h / 2) / 52) ** 2))[..., None]
    a = a * (1 - .55 * glow) + np.array(accent) * .20 * glow
    base = Image.fromarray(np.clip(a, 0, 255).astype(np.uint8))
    k = 7
    while cells(text).shape[1] * k > W - 300:
        k -= 1
    l, m = lettering(text, k, accent)
    li, ri = icon(left), icon(right)
    stars = Stars(12, W, h, seed, (150, 25, 690, 118))
    out = []
    for i in range(N):
        t = i / N
        im = base.copy().convert("RGBA")
        stars.draw(im, t)
        s = shine(l, m, t * 1.8 - .2)
        im.alpha_composite(s, ((W - s.width) // 2 + 2, (h - s.height) // 2 + 1))
        bob = round(2 * math.sin(t * 2 * math.pi))
        im.alpha_composite(li, (36, (h - li.height) // 2 + bob))
        im.alpha_composite(ri, (W - 36 - ri.width, (h - ri.height) // 2 - bob))
        out.append(frame(im))
    gif(name, out)


def bubble(kind, t):
    """A pixel speech bubble: typing dots, then a heart."""
    k, g = 4, ["..###########..", ".#ooooooooooo#.", "#ooooooooooooo#", "#ooooooooooooo#", "#ooooooooooooo#", "#ooooooooooooo#",
               "#ooooooooooooo#", ".#ooooooooooo#.", "..####ooo####..", ".....#oo#......", ".....#o#.......", "......#........"]
    im = Image.new("RGBA", (15 * k, 12 * k))
    d = ImageDraw.Draw(im)

    def px(x, y, c):
        d.rectangle([x * k, y * k, x * k + k - 1, y * k + k - 1], fill=c)
    for y, r in enumerate(g):
        for x, c in enumerate(r):
            if c != ".":
                px(x, y, (20, 8, 38) if c == "#" else (244, 238, 255))
    t = (t + kind * .5) % 1
    if t < .5:
        for i in range(3):
            up = int(t * 2 * 6) % 3 == i
            for dx in (0, 1):
                for dy in (0, 1):
                    px(3 + i * 3 + dx + 1, 4 + dy - up, (88, 101, 242) if up else (160, 150, 200))
    else:
        for y, r in enumerate((".##.##.", "#######", "#######", ".#####.", "..###..", "...#...")):
            for x, c in enumerate(r):
                if c == "#":
                    px(4 + x, 2 + y, (255, 92, 140) if (x, y) != (1, 1) else (255, 214, 226))
    return im


def discord():
    h, blue = 220, (88, 101, 242)
    base = vignette(violet(cover("cubs1", W, h, .5, .35, 1.0), .2, .55), .5, .2).filter(ImageFilter.GaussianBlur(2))
    a = np.asarray(base).astype(float)
    yy, xx = np.mgrid[0:h, 0:W]
    glow = np.exp(-(((xx - W / 2) / 270) ** 2 + ((yy - h / 2) / 90) ** 2))[..., None]
    base = Image.fromarray(np.clip(a * (1 - .6 * glow) + np.array(blue) * .42 * glow, 0, 255).astype(np.uint8))
    small, sm = lettering("JOIN THE", 4, blue)
    big, bm = lettering("DISCORD", 11, blue, side=(66, 72, 190), low=(190, 198, 255))
    label = np.kron(cells("CLICK TO JOIN"), np.ones((3, 3))) > 0
    cubs = [icon("cub/%s.png" % c, 3) for c in ("pink", "light_blue")]
    stars = Stars(16, W, h, 12, (170, 20, 670, 200))
    out = []
    for i in range(36):
        t = i / 36
        im = base.copy().convert("RGBA")
        stars.draw(im, t)
        im.alpha_composite(shine(small, sm, t * 2.2 - .1), ((W - small.width) // 2, 0))
        im.alpha_composite(shine(big, bm, t * 2.2 - .35), ((W - big.width) // 2 + 4, 36))
        d = ImageDraw.Draw(im)
        bw, bh = label.shape[1] + 44, 33
        x, y = (W - bw) // 2, 164
        lit = .5 + .5 * math.sin(t * 2 * math.pi)
        d.rectangle([x - 3, y - 3, x + bw + 2, y + bh + 2], fill=(20, 8, 38))
        d.rectangle([x, y, x + bw - 1, y + bh - 1], fill=tuple(int(c + 24 * lit * (c < 230)) for c in blue))
        d.rectangle([x, y, x + bw - 1, y + 2], fill=(150, 160, 255))
        d.rectangle([x, y + bh - 3, x + bw - 1, y + bh - 1], fill=(56, 64, 170))
        im.paste((255, 255, 255), (x + 22, y + 9), Image.fromarray((label * 255).astype(np.uint8)))
        for j, c in enumerate(cubs):
            hop = -round(7 * abs(math.sin((t * 2 + j * .5) * math.pi)))
            cx = 40 if j == 0 else W - 40 - c.width
            im.alpha_composite(c, (cx, 86 + hop))
            b = bubble(j, t)
            im.alpha_composite(b, (cx + c.width // 2 - 24, 34 + hop))
        out.append(frame(im))
    gif("banner_discord", out, 80, 224)


def logo():
    """The square logo: a golem under a half-open garage door, with the light on behind it."""
    import golem3d
    S, blue = 1024, (90, 240, 255)
    c = 8  # everything behind the golem is drawn in blocks this big
    n = S // c
    yy, xx = np.mgrid[0:n, 0:n]
    rnd = np.random.RandomState(5)
    # light inside the garage, brightest behind the head, in steps like pixel art
    r = np.sqrt(((xx - 64) / 62) ** 2 + ((yy - 50) / 66) ** 2)
    ang = np.arctan2(yy - 50, xx - 64)
    rays = (np.sin(ang * 14) > .25) * .10 * np.clip(r * 1.6, 0, 1)
    v = np.clip(1.12 - r + rays, 0, 1)
    v = np.round(v * 9) / 9
    stops = [(0, (34, 14, 62)), (.3, (98, 38, 140)), (.55, (214, 84, 128)), (.8, (255, 170, 84)), (1, (255, 240, 178))]
    a = np.stack([np.interp(v, [q[0] for q in stops], [q[1][i] for q in stops]) for i in range(3)], -1)
    # walls
    wall = (xx < 13) | (xx >= n - 13)
    brick = ((yy % 8 == 7) | ((xx + (yy // 8 % 2) * 6) % 12 == 0))
    w = np.where(brick[..., None], np.array([26, 14, 46]), np.array([58, 34, 96])) + rnd.randint(-5, 6, (n, n, 1))
    lit = np.clip(1 - np.minimum(abs(xx - 13), abs(xx - (n - 14))) / 7, 0, 1)[..., None]
    a = np.where(wall[..., None], w + lit * np.array([70, 30, 40]), a)
    # the roller door, with a hazard strip along the bottom
    door = (yy < 30) & ~wall
    sl = yy % 5
    d = np.where((sl == 0)[..., None], [150, 132, 190], np.where((sl == 4)[..., None], [48, 36, 76], [104, 88, 146]))
    d = d * (1 - .25 * np.abs(xx - 64) / 64)[..., None]
    a = np.where(door[..., None], d, a)
    strip = (yy >= 24) & (yy < 30) & ~wall
    a = np.where(strip[..., None], np.where((((xx + yy) // 5) % 2 == 0)[..., None], [250, 196, 52], [34, 24, 44]), a)
    a = np.where(((yy == 30) & ~wall)[..., None], a * .45, a)
    a = np.where((((xx == 13) | (xx == n - 14)))[..., None], [24, 12, 42], a)
    back = Image.fromarray(np.clip(a, 0, 255).astype(np.uint8)).resize((S, S), Image.NEAREST).convert("RGBA")

    img, _ = golem3d.render(("visor_head", "plated_chest", "golem_fists", "stub_legs", "redstone_core"), "steel", 820, 22, 6,
                            glow_rgb=blue, paint=(178, 104, 255))
    g = img.convert("RGBA")
    g = g.crop(g.getbbox())
    g = g.resize((g.width * 2, g.height * 2), Image.NEAREST)
    x, y = (S - g.width) // 2 + 4, 92
    layer = Image.new("RGBA", (S, S))
    layer.paste(g.crop((0, 0, g.width, S - y)), (x, y))
    al = layer.split()[3].point(lambda q: 255 if q > 60 else 0)
    f = np.asarray(layer).astype(float).copy()
    f[..., :3] = np.clip((f[..., :3] - 118) * 1.22 + 132, 0, 255)  # more punch, it has to read at 64 px
    layer = Image.fromarray(f.astype(np.uint8))
    out = al.filter(ImageFilter.MaxFilter(17))
    rim = al.filter(ImageFilter.MaxFilter(25)).filter(ImageFilter.GaussianBlur(16)).point(lambda q: int(q * .75))
    back.paste(Image.new("RGBA", (S, S), (255, 214, 140, 255)), (0, 0), rim)
    back.paste(Image.new("RGBA", (S, S), (20, 8, 38, 255)), (0, 0), out)
    back.alpha_composite(layer)
    # what glows on the golem
    f = np.asarray(layer).astype(int)
    eye = (f[..., 2] > 215) & (f[..., 1] > 200) & (f[..., 0] < 150) & (f[..., 3] > 0)
    eye = Image.fromarray((eye * 255).astype(np.uint8))
    halo = eye.filter(ImageFilter.MaxFilter(9)).filter(ImageFilter.GaussianBlur(26))
    # dark floor for the name
    sh = np.clip((np.mgrid[0:S, 0:S][0] - 560) / 210, 0, 1) * 225
    back.paste(Image.new("RGBA", (S, S), (18, 8, 36, 255)), (0, 0), Image.fromarray(sh.astype(np.uint8)))
    rows = [lettering("GOLEM", 23, (190, 110, 255)), lettering("GARAGE", 23, (190, 110, 255))]

    def border(im):
        d = ImageDraw.Draw(im)
        q = 0
        for wd, col in ((8, (40, 18, 74)), (12, VIOLET), (8, (40, 18, 74))):
            d.rectangle([q, q, S - 1 - q, S - 1 - q], outline=col, width=wd)
            q += wd
        for px in (30, S - 31):
            for py in (30, S - 31):
                for rr, col in ((30, (40, 18, 74)), (24, VIOLET), (16, LILAC), (8, (255, 255, 255))):
                    d.polygon([(px - rr, py), (px, py - rr), (px + rr, py), (px, py + rr)], fill=col)
        return im

    def draw(t):
        im = back.copy()
        p = .62 + .38 * math.sin(t * 2 * math.pi) if t is not None else .8
        im.paste(Image.new("RGBA", (S, S), (*blue, 255)), (0, 0), halo.point(lambda q: min(255, int(q * 1.5 * p))))
        im.paste(Image.new("RGBA", (S, S), (214, 255, 255, 255)), (0, 0), eye.point(lambda q: int(q * (.35 + .5 * p))))
        for i, (l, m) in enumerate(rows):
            sn = l if t is None else shine(l, m, t * 2.4 - .3 - i * .15)
            im.alpha_composite(sn, ((S - sn.width) // 2 + 9, 652 + i * 158))
        return border(im)

    im = draw(None).convert("RGB")
    im.save(os.path.join(OUT, "logo_1024.png"))
    im.resize((512, 512), Image.LANCZOS).save(os.path.join(OUT, "logo.png"))
    gif("logo", [draw(i / 30).convert("RGB").resize((400, 400), Image.LANCZOS) for i in range(30)], 80, 240, "bayer:bayer_scale=4")


def divider():
    h, out = 36, []
    for i in range(N):
        im = Image.new("RGBA", (W, h))
        d = ImageDraw.Draw(im)
        for n, x in enumerate(range(34, W - 34, 11)):
            v = max(0, 1 - abs(((x - W / 2) / (W / 2)) ** 2 - i / N) * 5)
            c = tuple(int(a + (b - a) * v) for a, b in zip((94, 56, 176), LILAC))
            d.rectangle([x, 16, x + 5, 19], fill=c)
        for x, r in ((18, 9), (W // 2, 14), (W - 18, 9)):
            for q, c in ((r, (70, 34, 124)), (r - 2, VIOLET), (r - 5, LILAC)):
                d.polygon([(x - q, 18), (x, 18 - q), (x + q, 18), (x, 18 + q)], fill=c)
        out.append(im)
    ims = [im.convert("RGBA") for im in out]
    pal = []
    for im in ims:  # clear background, hard edges
        p = im.convert("RGB").quantize(63)
        p2 = p.point(lambda v: v)
        mask = im.split()[3].point(lambda v: 255 if v < 128 else 0)
        p2.paste(255, mask)
        p2.info["transparency"] = 255
        pal.append(p2)
    pal[0].save(os.path.join(OUT, "divider.gif"), save_all=True, append_images=pal[1:], duration=MS, loop=0, disposal=2, transparency=255)


def shot(name, src, h=420, cx=.5, cy=.5, zoom=1.0):
    frame(cover(src, W, h, cx, cy, zoom)).save(os.path.join(OUT, name + ".jpg"), quality=92, subsampling=0)


def pair(name, a, b, h=300):
    """Two pictures side by side, each in its own frame."""
    im = Image.new("RGBA", (W, h))
    w = (W - 12) // 2
    for i, (src, kw) in enumerate((a, b)):
        im.paste(frame(cover(src, w, h, **kw)), (i * (w + 12), 0))
    im.save(os.path.join(OUT, name + ".png"))


def jobs():
    names = [("FOLLOW", "mc:lead.png", (96, 190, 255)), ("GUARD", "mc:iron_sword.png", (255, 92, 104)), ("STAY", "mc:armor_stand.png", (196, 160, 120)),
             ("FARM", "mc:wheat.png", (242, 200, 84)), ("HAUL", "chest", (232, 146, 74)), ("FISH", "mc:fishing_rod.png", (72, 160, 255)),
             ("BEES", "mc:honey_bottle.png", (255, 176, 46)), ("TRADE", "mc:emerald.png", (74, 222, 128)), ("MEDIC", "repair_kit.png", (255, 110, 140))]
    h, tw, th = 500, 254, 140
    base = vignette(violet(cover("farm3", W, h, .5, .5), .1, .24), .4, .2).filter(ImageFilter.GaussianBlur(3)).convert("RGBA")
    art = [(icon(p, 2), *lettering(n, 5, c), c) for n, p, c in names]
    stars = Stars(16, W, h, 9)
    out = []
    for i in range(N):
        t = i / N
        im = base.copy()
        stars.draw(im, t)
        for j, (ic, l, m, c) in enumerate(art):
            x, y = 27 + j % 3 * (tw + 12), 28 + j // 3 * (th + 12)
            tile = np.zeros((th, tw, 4), np.uint8)
            yy, xx = np.mgrid[0:th, 0:tw]
            g = np.exp(-(((xx - tw / 2) / 90) ** 2 + ((yy - 52) / 50) ** 2))[..., None]
            tile[..., :3] = np.array([26, 14, 46]) * (1 - g * .5) + np.array(c) * g * .34
            tile[..., 3] = 255
            tl = Image.fromarray(tile)
            d = ImageDraw.Draw(tl)
            d.rectangle([0, 0, tw - 1, th - 1], outline=(18, 8, 34), width=2)
            d.rectangle([2, 2, tw - 3, th - 3], outline=tuple(int(v * .78) for v in c), width=2)
            bob = round(2 * math.sin((t + j / 9) * 2 * math.pi))
            tl.alpha_composite(ic, ((tw - ic.width) // 2, 2 + bob))
            s = shine(l, m, t * 9 - j)
            tl.alpha_composite(s, ((tw - s.width) // 2 + 2, 66))
            im.alpha_composite(tl, (x, y))
        out.append(frame(im))
    gif("jobs", out, 80, 200)


def build():
    """The auto-build, sped up."""
    h, n = 380, 34
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", CLIP, "-vf", "fps=4.25,scale=1280:-1", "-f", "rawvideo", "-pix_fmt", "rgb24", "-"],
                         capture_output=True, check=True).stdout
    fr = np.frombuffer(raw, np.uint8).reshape(-1, 720, 1280, 3)[:n]
    ims = [frame(cover(Image.fromarray(f), W, h, .5, .35)) for f in fr]
    gif("build", ims + [ims[-1]] * 9, 110, 128, "bayer:bayer_scale=3")


if __name__ == "__main__":
    only = sys.argv[6:]
    todo = {
        "header": header, "divider": divider, "jobs": jobs, "build": build, "discord": discord, "logo": logo,
        "parts": lambda: banner("banner_parts", "BUILD A GOLEM", "golem/copper.png", "golem/diamond.png", "lineup2", cy=.5, seed=1),
        "jobsb": lambda: banner("banner_jobs", "GIVE IT A JOB", "part/scythe_arms/iron.png", "part/grabber_claws/gold.png", "farm3", (230, 170, 70), cy=.55, seed=2),
        "garage": lambda: banner("banner_garage", "THE GARAGE", "garage_door.png", "garage_blueprint.png", "styles2", (230, 120, 80), cy=.5, seed=3),
        "fights": lambda: banner("banner_fights", "PICK A FIGHT", "link_core.png", "war_horn.png", "fore2", (235, 80, 110), cy=.6, seed=4),
        "rigs": lambda: banner("banner_rigs", "RIGS AND RACES", "tyre.png", "race_flag.png", "rigs1", (240, 140, 60), cy=.7, seed=5),
        "cubsb": lambda: banner("banner_cubs", "CUBS", "cub/pink.png", "cub/light_blue.png", "cubs1", (255, 130, 200), cy=.55, seed=6),
        "start": lambda: banner("banner_start", "GETTING STARTED", "manual.png", "golem_tablet.png", "open1", (110, 170, 255), cy=.6, seed=7),
        "bugs": lambda: banner("banner_bugs", "BUGS AND IDEAS", "scrap.png", "repair_kit.png", "point1", (255, 110, 120), cy=.5, seed=8),
        "shots": lambda: [shot("shot_lineup", "lineup2", 420, .5, .55), shot("shot_farm", "farm3", 420, .5, .8), shot("shot_styles", "styles2", 400, .5, .75, 1.0),
                          shot("shot_rigs", "rigs1", 420, .5, .8), shot("shot_cubs", "cubs1", 380, .62, .62, 1.35),
                          pair("shot_fights", ("col1", dict(cx=.55, cy=.6, zoom=1.35)), ("fore2", dict(cx=.85, cy=.75, zoom=1.35)))],
    }
    for k, f in todo.items():
        if not only or k in only:
            f()
