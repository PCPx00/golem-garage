"""Garage skin tiles 96-123: materials for the roofs, posts, frames and trim in GarageShell.java."""
import math


def tiles(img, Tile):
    def fill(t, fn):
        for y in range(16):
            for x in range(16):
                t.set(x, y, fn(x, y))

    def jit(t, c, n=4):
        k = t.rng.randint(-n, n)
        return tuple(v + k for v in c)

    def new(i):
        return Tile(img, i, 900 + i)

    # 96: weathered corrugated iron, ribs running up; tiles without a seam
    t = new(96)
    rib = [(150, 142, 132), (128, 120, 110), (98, 90, 82), (120, 112, 102)]
    fill(t, lambda x, y: jit(t, rib[x % 4], 5))
    for _ in range(7):
        x, y, n = t.rng.randint(0, 15), t.rng.randint(0, 15), t.rng.randint(3, 9)
        for k in range(n):
            c = t.get(x, (y + k) % 16)
            t.set(x, (y + k) % 16, (c[0] * 0.92 + 14, c[1] * 0.66, c[2] * 0.46))
    # 97: the same iron gone fully to rust
    t = new(97)
    rib = [(138, 84, 56), (116, 70, 48), (86, 52, 38), (104, 62, 44)]
    fill(t, lambda x, y: jit(t, rib[x % 4], 7))
    for _ in range(5):
        x, y = t.rng.randint(0, 15), t.rng.randint(0, 15)
        for k in range(t.rng.randint(2, 7)):
            t.set(x, (y + k) % 16, jit(t, (84, 44, 28), 4))
    # 98: clean off-white cladding with a fine seam at the bottom
    t = new(98)
    fill(t, lambda x, y: jit(t, (216, 219, 222), 2) if y < 15 else (182, 186, 192))
    # 99: a strip of white-blue light
    t = new(99)
    fill(t, lambda x, y: (214, 244, 255) if 3 < y < 12 else (150, 220, 255))
    # 100: poured concrete
    t = new(100)
    fill(t, lambda x, y: jit(t, (136, 136, 130), 5))
    for _ in range(5):
        t.set(t.rng.randint(0, 15), t.rng.randint(0, 15), (104, 104, 100))
    # 101: concrete with board marks and a pour line
    t = new(101)
    fill(t, lambda x, y: jit(t, (122, 122, 116), 4) if y % 5 else (102, 102, 98))
    # 102: red barn boards, upright, tiling
    t = new(102)
    fill(t, lambda x, y: (112, 28, 24) if x % 4 == 0 else jit(t, (160, 42, 34), 7))
    for _ in range(6):
        x, y = t.rng.randint(0, 15), t.rng.randint(0, 15)
        if x % 4:
            t.set(x, y, (136, 38, 32)); t.set(x, (y + 1) % 16, (136, 38, 32))
    # 103: painted white timber
    t = new(103)
    fill(t, lambda x, y: jit(t, (230, 226, 214), 3))
    for _ in range(4):
        x, y = t.rng.randint(0, 15), t.rng.randint(0, 15)
        for k in range(3):
            t.set((x + k) % 16, y, (208, 202, 188))
    # 104: slate shingles, tiling
    t = new(104)
    for y in range(16):
        for x in range(16):
            row = y // 4
            xx = (x + (2 if row % 2 else 0)) % 4
            c = [(74, 74, 84), (84, 82, 92), (66, 66, 76), (90, 86, 94)][(row * 3 + (x + (2 if row % 2 else 0)) // 4) % 4]
            t.set(x, y, (42, 42, 50) if y % 4 == 3 or xx == 0 else jit(t, c, 3))
    # 105: field stone
    t = new(105)
    pts = [(2, 3), (8, 2), (13, 4), (4, 9), (10, 8), (15, 10), (2, 14), (8, 14), (13, 14)]
    for y in range(16):
        for x in range(16):
            ds = sorted((min(abs(x - px), 16 - abs(x - px)) ** 2 + min(abs(y - py), 16 - abs(y - py)) ** 2, i) for i, (px, py) in enumerate(pts))
            v = 104 + (ds[0][1] * 13) % 38
            t.set(x, y, (70, 68, 64) if ds[1][0] - ds[0][0] < 5 else jit(t, (v, v - 3, v - 8), 4))
    # 106: canvas awning stripes
    t = new(106)
    fill(t, lambda x, y: jit(t, (40, 104, 190), 3) if (x // 4) % 2 else jit(t, (232, 234, 238), 3))
    # 107: sandbags, tiling
    t = new(107)
    for y in range(16):
        for x in range(16):
            row = y // 5 if y < 15 else 2
            bx = (x + (4 if row % 2 else 0)) % 8
            t.set(x, y, (112, 98, 70) if bx == 0 or y % 5 == 4 else jit(t, (174, 156, 116) if y % 5 < 2 else (150, 132, 96), 4))
    # 108: louvred vent
    t = new(108)
    fill(t, lambda x, y: (60, 64, 70) if y % 3 == 2 else (150, 156, 164) if y % 3 == 0 else (118, 124, 132))
    # 109: warm bulb
    t = new(109)
    fill(t, lambda x, y: (255, 224, 150))
    # 110: weathered grey planks, lying down
    t = new(110)
    fill(t, lambda x, y: (70, 56, 42) if y % 4 == 3 else jit(t, (122, 98, 72), 6))
    # 111: dark painted steel
    t = new(111)
    fill(t, lambda x, y: jit(t, (48, 51, 57), 2))
    # 112: a pane of glass: sky at the top, dark below, one bright glint (preview only)
    t = new(112)
    fill(t, lambda x, y: (120 + 5 * (15 - y), 172 + 4 * (15 - y), 196 + 3 * (15 - y)))
    for k in range(5):
        t.set(3 + k, 8 - k, (246, 252, 255)); t.set(4 + k, 8 - k, (246, 252, 255))
    # 113: roller door slats (preview only)
    t = new(113)
    fill(t, lambda x, y: (84, 88, 94) if y % 4 == 3 else (176, 180, 186) if y % 4 == 0 else (150, 154, 160))
    # 114: hazard stripes that tile
    t = new(114)
    fill(t, lambda x, y: jit(t, (222, 170, 40), 4) if ((x + y) // 4) % 2 == 0 else (30, 28, 30))
    # 115: riveted dark iron post
    t = new(115)
    fill(t, lambda x, y: jit(t, (72, 60, 52), 4))
    for y in (2, 10):
        for x in (2, 10):
            t.set(x, y, (126, 104, 86)); t.set(x + 1, y + 1, (40, 32, 28))
    for _ in range(9):
        t.set(t.rng.randint(0, 15), t.rng.randint(0, 15), (118, 64, 36))
    # 116: controller face (preview only)
    t = new(116)
    fill(t, lambda x, y: (70, 74, 80) if x in (0, 15) or y in (0, 15) else (20, 24, 30))
    for y in range(4, 11):
        for x in range(5, 11):
            t.set(x, y, (86, 200, 240))
    # 117: olive-grey concrete with faded camouflage, tiling
    t = new(117)
    for y in range(16):
        for x in range(16):
            v = math.sin(x * math.pi / 8 + 1.1) + math.cos(y * math.pi / 8 + 0.6) + math.sin((x + y) * math.pi / 8)
            t.set(x, y, jit(t, (86, 92, 70) if v > 0.8 else (126, 124, 108) if v < -0.9 else (108, 110, 94), 4))
    # 118: graphite cladding
    t = new(118)
    fill(t, lambda x, y: jit(t, (70, 75, 84), 2) if y < 15 else (50, 54, 61))
    # 119: brass
    t = new(119)
    fill(t, lambda x, y: jit(t, (214, 164, 70), 8))
    # 120: old bone, yellowed, with cracks
    t = new(120)
    fill(t, lambda x, y: jit(t, (206, 190, 152), 9))
    for _ in range(4):
        x, y = t.rng.randint(0, 15), t.rng.randint(0, 15)
        for k in range(t.rng.randint(3, 7)):
            t.set(x, (y + k) % 16, (146, 124, 90)); x = (x + t.rng.choice([0, 0, 1, -1])) % 16
    # 121: a rag, once red
    t = new(121)
    fill(t, lambda x, y: jit(t, (116, 34, 28) if (x + y // 3) % 5 else (88, 24, 22), 7))
    # 122: hides and sacking sewn together
    t = new(122)
    fill(t, lambda x, y: jit(t, (138, 108, 72) if x < 9 else (116, 92, 66), 7))
    for y in range(16):
        t.set(9, y, (62, 46, 34))
        if y % 3 == 0:
            t.set(8, y, (196, 180, 142)); t.set(10, y, (196, 180, 142))
    for x in range(16):
        t.set(x, 11, (90, 68, 46))
    # 123: plates cut out of old cars and welded up
    t = new(123)
    cols = [(122, 62, 40), (112, 106, 98), (150, 122, 84), (78, 90, 86)]
    for y in range(16):
        for x in range(16):
            q = (0 if x < 9 else 1) if y < 7 else (2 if x < 5 else 3)
            t.set(x, y, jit(t, cols[q], 7))
    for x in range(16):
        t.set(x, 7, (48, 38, 34))
    for y in range(16):
        t.set(9 if y < 7 else 5, y, (48, 38, 34))
    for x, y in ((1, 1), (7, 1), (14, 1), (1, 14), (8, 14), (14, 14), (14, 9)):
        t.set(x, y, (190, 176, 150))
    # Weather: rust runs and grime on everything that isn't lit, so nothing out here looks new.
    for i, runs, dust in ((96, 3, 0.1), (98, 3, 0.36), (100, 2, 0.24), (101, 2, 0.24), (102, 5, 0.36), (103, 3, 0.36), (104, 4, 0.16), (111, 6, 0.16), (114, 6, 0.2),
                          (115, 4, 0.1), (117, 4, 0.2), (118, 6, 0.2), (113, 6, 0.24), (108, 5, 0.2), (119, 4, 0.16)):
        t = Tile(img, i, 1700 + i)
        for y in range(16):
            for x in range(16):
                c, k = t.get(x, y), dust * (0.6 + 0.8 * t.rng.random())
                t.set(x, y, tuple(a * (1 - k) + b * k for a, b in zip(c, (150, 112, 74))))
        for _ in range(runs):
            x, y, n = t.rng.randint(0, 15), t.rng.randint(0, 15), t.rng.randint(3, 9)
            for k in range(n):
                c, f = t.get(x, (y + k) % 16), 0.7 - 0.55 * k / n
                t.set(x, (y + k) % 16, tuple(a * (1 - f) + b * f for a, b in zip(c, (104, 58, 34))))
