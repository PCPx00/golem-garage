"""
The animated logo: the real golem model in a small 3D scene (logo3d.html, drawn with three.js in headless Chromium),
then the name and the frame on top.
Usage: python3 logo3d.py <three package dir> <silkscreen bold ttf> <work dir> <out dir> [time ...]
With times it only draws those moments, for checking.
"""
import base64
import functools
import http.server
import io
import json
import math
import os
import shutil
import subprocess
import sys
import threading

HERE = os.path.dirname(os.path.abspath(__file__))
THREE, TTF, WORK, OUT = [os.path.abspath(a) for a in sys.argv[1:5]]
TIMES = [float(a) for a in sys.argv[5:]]
sys.argv = [sys.argv[0], "", "", TTF, "", OUT]
sys.path[:0] = [HERE, os.path.join(HERE, "../golemgen")]
import numpy as np  # noqa: E402
from PIL import Image, ImageDraw, ImageFilter  # noqa: E402
from playwright.sync_api import sync_playwright  # noqa: E402

import cfpage  # noqa: E402
import gen  # noqa: E402
import iconrender as ir  # noqa: E402

SHAPES = ("visor_head", "plated_chest", "golem_fists", "stub_legs", "redstone_core")
MATERIAL, PAINT, EYES = "steel", (186, 104, 255), (70, 232, 255)
S, FPS = 800, 20
TEX = os.path.join(HERE, "../../src/main/resources/assets/golemgarage/textures/entity/golem")


# ------------------------------------------------------------------ the model
def export():
    groups = gen.build_tree()
    gen.pack(groups)
    skin = np.asarray(Image.open(os.path.join(TEX, MATERIAL + ".png")).convert("RGBA")).astype(float)
    pt = np.asarray(Image.open(os.path.join(TEX, "paint.png")).convert("RGBA")).astype(float)
    a = pt[..., 3:] / 255
    skin[..., :3] = skin[..., :3] * (1 - a) + pt[..., :3] / 255 * np.array(PAINT) * a
    gl = np.asarray(Image.open(os.path.join(TEX, "glow.png")).convert("RGBA")).astype(float)
    on = gl[..., 3:] > 0
    em = np.where(on, np.array(EYES) * (.55 + .45 * gl[..., :3].mean(-1, keepdims=True) / 255), 0)
    skin[..., :3] = np.where(on, np.array(EYES), skin[..., :3])
    Image.fromarray(np.clip(skin, 0, 255).astype(np.uint8)).convert("RGB").save(os.path.join(WORK, "skin.png"))
    Image.fromarray(np.clip(em, 0, 255).astype(np.uint8)).save(os.path.join(WORK, "glow.png"))
    th, tw = skin.shape[:2]
    ir.view, ir.view_dir = (lambda p: p), (lambda n: n)  # keep model space
    out = {}

    def add(name, pivot, items, keep, shift=0):
        q = {"pivot": [pivot[0], -pivot[1], -pivot[2]], "pos": [], "nrm": [], "uv": [], "hull": []}
        for sid, part in items:
            if sid not in SHAPES:
                continue
            for b in part["boxes"]:
                if not keep(b):
                    continue
                u, v = gen.uv_of(b)
                e = .5  # a slightly bigger dark box behind each one draws the outline
                for pp, _, _, _ in ir.cube_polys([c - e for c in b["o"]], [c + 2 * e for c in b["s"]], u, v, False, ir.Xf()):
                    for i in (0, 1, 2, 0, 2, 3):
                        q["hull"] += [pp[i][0], -(pp[i][1] - shift), -pp[i][2]]
                for pp, uvs, n, _ in ir.cube_polys(b["o"], b["s"], u, v, bool(b.get("mirror")), ir.Xf()):
                    out_ = np.dot(np.cross(pp[1] - pp[0], pp[2] - pp[0]), n) > 0  # mirrored boxes are wound the other way
                    for i in (0, 1, 2, 0, 2, 3) if out_ else (0, 2, 1, 0, 3, 2):
                        p = pp[i]
                        q["pos"] += [p[0], -(p[1] - shift), -p[2]]
                        q["nrm"] += [n[0], -n[1], -n[2]]
                        q["uv"] += [uvs[i][0] / tw, 1 - uvs[i][1] / th]
        out[name] = q

    for g, (pivot, items) in groups.items():
        if g.endswith("_arm"):  # split at the elbow
            add(g, pivot, items, lambda b: b["o"][1] < 12)
            add(g.replace("arm", "fore"), (0, 12, 0), items, lambda b: b["o"][1] >= 12, 12)
        else:
            add(g, pivot, items, lambda b: True)
    out = {k: v for k, v in out.items()}
    json.dump(out, open(os.path.join(WORK, "model.json"), "w"), default=float)


# ------------------------------------------------------------------ the name and the frame
K = 18
ROWS = []
for text, y in (("GOLEM", 512), ("GARAGE", 636)):
    gl = [cfpage.cells(c) for c in text]
    x = (S - (sum(g.shape[1] for g in gl) + len(gl) - 1) * K) // 2 - 6
    for g in gl:
        ROWS.append((np.kron(g, np.ones((K, K))) > 0, x, y))
        x += (g.shape[1] + 1) * K


def name(im, t, hit, loop):
    m = np.zeros((S, S), bool)
    top = np.zeros((S, S))
    since = t - hit
    for g, x, y in ROWS:
        d = abs(x + g.shape[1] / 2 - S / 2) / S
        s = since - d * .28 - (.05 if y > 600 else 0)
        dy = 0
        if s > 0:
            dy = -abs(math.sin(s * 9.2)) * 44 * math.exp(-s * 3.6)
        dy = int(round(dy + 2.5 * math.sin(t / loop * 4 * math.pi + x / 110)))
        yy = y + dy
        m[yy:yy + g.shape[0], x:x + g.shape[1]] |= g
        top[yy:yy + g.shape[0], x:x + g.shape[1]] = np.arange(g.shape[0])[:, None] / g.shape[0]
    solid = np.zeros_like(m)
    for i in range(17):
        solid |= np.roll(np.roll(m, i, 0), i, 1)
    pic = lambda a: Image.fromarray((a * 255).astype(np.uint8))  # noqa: E731
    edge = np.asarray(pic(solid).filter(ImageFilter.MaxFilter(21))) > 0
    flash = math.exp(-since * 4) if since > 0 else 0
    halo = np.asarray(pic(edge).filter(ImageFilter.GaussianBlur(14))).astype(float)[..., None] / 255
    a = np.asarray(im).astype(float)
    a = a * (1 - halo * .6) + np.array([168, 92, 255]) * (.55 + .5 * flash) * halo * .8
    a[edge] = (18, 7, 34)
    yy, xx = np.mgrid[0:S, 0:S]
    a[solid] = np.array([104, 50, 196]) + np.array([90, 60, 30]) * flash
    u = top[..., None]
    col = np.array([255, 255, 255]) * (1 - u) + np.array([200, 156, 255]) * u
    band = np.clip(1 - np.abs((xx + yy * .6) - (-200 + ((t / loop * 2) % 1) * 1900)) / 50, 0, 1)[..., None]
    col = col * (1 - .12 * ((xx - yy) % K == -1)[..., None])
    col = np.maximum(col, 255 * band) + (np.array([255, 236, 170]) - col) * flash * .8
    a[m] = col[m]
    return Image.fromarray(np.clip(a, 0, 255).astype(np.uint8))


def border(im, t, hit):
    d = ImageDraw.Draw(im)
    f = math.exp(-(t - hit) * 4) if t > hit else 0
    lit = tuple(int(c + (e - c) * f * .8) for c, e in zip(cfpage.VIOLET, (255, 240, 255)))
    q = 0
    for w, c in ((6, (34, 14, 64)), (10, lit), (6, (34, 14, 64))):
        d.rectangle([q, q, S - 1 - q, S - 1 - q], outline=c, width=w)
        q += w
    for x in (24, S - 25):
        for y in (24, S - 25):
            for r, c in ((26, (34, 14, 64)), (21, lit), (14, cfpage.LILAC), (7, (255, 255, 255))):
                d.polygon([(x - r, y), (x, y - r), (x + r, y), (x, y + r)], fill=c)
    return im


def finish(im, t, hit, loop):
    a = np.asarray(im.convert("RGB")).astype(float) / 255
    a = a[..., :1] * .3 + a[..., 1:2] * .59 + a[..., 2:] * .11 + (a - (a[..., :1] * .3 + a[..., 1:2] * .59 + a[..., 2:] * .11)) * 1.42  # richer colour
    a = np.clip(a, 0, 1)
    a = np.clip((a * .55 + (a * a * (3 - 2 * a)) * .45) * 1.04, 0, 1) * 255
    k = np.clip((np.arange(S) - 430) / 190, 0, 1)[:, None, None] * .82
    return border(name(Image.fromarray((a * (1 - k) + np.array([16, 6, 34]) * k).astype(np.uint8)), t, hit, loop), t, hit)


def main():
    os.makedirs(WORK, exist_ok=True)
    os.makedirs(OUT, exist_ok=True)
    export()
    shutil.copy(os.path.join(HERE, "logo3d.html"), os.path.join(WORK, "index.html"))
    if not os.path.exists(os.path.join(WORK, "three")):
        os.symlink(THREE, os.path.join(WORK, "three"))

    class Quiet(http.server.SimpleHTTPRequestHandler):
        def log_message(self, *a):
            pass
    srv = http.server.ThreadingHTTPServer(("127.0.0.1", 0), functools.partial(Quiet, directory=WORK))
    threading.Thread(target=srv.serve_forever, daemon=True).start()
    with sync_playwright() as p:
        b = p.chromium.launch(args=["--use-gl=angle", "--use-angle=swiftshader", "--enable-unsafe-swiftshader", "--no-proxy-server"])
        g = b.new_page(viewport={"width": S, "height": S})
        g.on("console", lambda m: print("page:", m.text) if m.type == "error" else None)
        g.on("pageerror", lambda e: print("page:", e))
        g.goto("http://127.0.0.1:%d/index.html" % srv.server_port)
        g.wait_for_function("window.ready", timeout=60000)
        loop, hit = g.evaluate("[LOOP, HIT]")

        def shoot(t):
            raw = g.evaluate("t => draw(t)", t)
            return finish(Image.open(io.BytesIO(base64.b64decode(raw.split(",")[1]))), t, hit, loop)
        if TIMES:
            for t in TIMES:
                shoot(t).save(os.path.join(OUT, "t%.2f.png" % t))
        else:
            fr = os.path.join(WORK, "frames")
            os.makedirs(fr, exist_ok=True)
            for i in range(round(loop * FPS)):
                shoot(i / FPS).save("%s/%03d.png" % (fr, i), compress_level=1)
        b.close()
    if not TIMES:
        still = Image.open(fr + "/000.png")
        still.save(os.path.join(OUT, "logo_800.png"))
        still.resize((512, 512), Image.LANCZOS).save(os.path.join(OUT, "logo.png"))
        n = str(FPS)
        for size, colors, out in ((400, 256, "logo.gif"), (256, 160, "logo_small.gif")):
            subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-framerate", n, "-i", fr + "/%03d.png", "-vf",
                            "scale=%d:-1:flags=lanczos,split[a][b];[a]palettegen=max_colors=%d:stats_mode=full[p];[b][p]paletteuse=dither=bayer:bayer_scale=4:diff_mode=rectangle" % (size, colors),
                            "-loop", "0", os.path.join(OUT, out)], check=True)
            print(out, os.path.getsize(os.path.join(OUT, out)) // 1024, "KB")


main()
