"""
Synthesized sounds for Golem Garage: golem servos and footsteps, wheels and treads, metal hits, breakdown,
the Garage's lasers and chimes, and Cub chirps. Written as mono OGG (so they're positional) plus sounds.json.
"""
import json
import os
import subprocess
import tempfile
import wave

import numpy as np
from scipy import signal

SR = 44100
MODID = "golemgarage"
rng = np.random.default_rng(1234)


def t_of(dur):
    return np.arange(int(SR * dur)) / SR


def env(dur, attack=0.005, decay=0.2):
    t = t_of(dur)
    a = np.clip(t / max(attack, 1e-4), 0, 1)
    return a * np.exp(-np.maximum(t - attack, 0) / max(decay, 1e-4))


def band(x, lo, hi, order=2):
    nyq = SR / 2
    lo = max(lo, 10) / nyq
    hi = min(hi, nyq - 100) / nyq
    b, a = signal.butter(order, [lo, hi], btype="band")
    return signal.lfilter(b, a, x)


def low(x, f, order=2):
    b, a = signal.butter(order, f / (SR / 2), btype="low")
    return signal.lfilter(b, a, x)


def noise(dur):
    return rng.standard_normal(int(SR * dur))


def pad(x, dur):
    n = int(SR * dur)
    if len(x) >= n:
        return x[:n]
    return np.concatenate([x, np.zeros(n - len(x))])


def mix(*parts):
    n = max(len(p) for p in parts)
    out = np.zeros(n)
    for p in parts:
        out[:len(p)] += p
    return out


def at(x, start, total):
    out = np.zeros(int(SR * total))
    i = int(SR * start)
    j = min(len(out), i + len(x))
    out[i:j] += x[:j - i]
    return out


def sweep(f0, f1, dur, shape="sine", curve="exp"):
    t = t_of(dur)
    if curve == "exp":
        f = f0 * (f1 / f0) ** (t / dur)
    else:
        f = f0 + (f1 - f0) * t / dur
    ph = 2 * np.pi * np.cumsum(f) / SR
    if shape == "sine":
        return np.sin(ph)
    if shape == "tri":
        return 2 / np.pi * np.arcsin(np.sin(ph))
    if shape == "saw":
        return 2 * ((ph / (2 * np.pi)) % 1) - 1
    return np.sign(np.sin(ph))


def tone(f, dur, shape="sine"):
    return sweep(f, f * 1.0001, dur, shape)


def metal(fund, dur, decay=0.25, partials=(1.0, 2.76, 5.40, 8.93), amps=(1, 0.6, 0.35, 0.2)):
    """Inharmonic struck-metal partials."""
    t = t_of(dur)
    x = np.zeros(len(t))
    for p, a in zip(partials, amps):
        x += a * np.sin(2 * np.pi * fund * p * t + rng.random() * 6) * np.exp(-t / (decay / (1 + p * 0.25)))
    return x


def thump(f, dur, decay=0.08):
    t = t_of(dur)
    fdrop = f * (1 + 1.5 * np.exp(-t / 0.02))
    return np.sin(2 * np.pi * np.cumsum(fdrop) / SR) * np.exp(-t / decay)


def servo(f0, f1, dur, level=0.3):
    whir = sweep(f0, f1, dur, "saw") * 0.5 + sweep(f0 * 2, f1 * 2, dur, "sine") * 0.3
    whir = band(whir, 150, 2500)
    e = np.sin(np.pi * np.clip(t_of(dur) / dur, 0, 1)) ** 0.7
    return whir * e * level


def norm(x, peak=0.85):
    m = np.max(np.abs(x)) or 1
    return x / m * peak


def fade(x, fin=0.005, fout=0.03):
    n = len(x)
    a = np.ones(n)
    i = int(SR * fin)
    o = int(SR * fout)
    if i:
        a[:i] = np.linspace(0, 1, i)
    if o:
        a[-o:] = np.linspace(1, 0, o)
    return x * a


# ------------------------------------------------------------------ the sounds
# Golem sounds are kept soft on purpose: rounded low thuds instead of clangs, sine tones instead of
# square beeps, everything low-passed, and quiet peaks, so a yard full of golems stays pleasant.
def soft(x, cutoff=1800):
    return low(x, cutoff, 2)


def golem_step(v):
    d = 0.32
    p = [1.0, 0.92, 1.08][v]
    x = mix(thump(62 * p, d, 0.06) * 1.0,
            low(noise(d), 350) * env(d, 0.004, 0.035) * 0.35,
            at(metal(520 * p, 0.12, 0.05) * 0.06, 0.01, d))
    return fade(norm(soft(x, 1200), 0.42), 0.004, 0.06)


def step_wheels(v):
    d = 0.34
    t = t_of(d)
    r = low(noise(d), 140, 3) * (0.7 + 0.3 * np.sin(2 * np.pi * (24 + v * 3) * t))
    x = r * np.sin(np.pi * t / d) ** 0.8
    return fade(norm(x, 0.3), 0.01, 0.08)


def step_treads(v):
    d = 0.4
    parts = [low(noise(d), 180) * np.sin(np.pi * t_of(d) / d) * 0.6]
    for i, s in enumerate((0.0, 0.13)):
        parts.append(at(thump(140 + 20 * i + v * 10, 0.08, 0.025) * 0.3, s, d))
    return fade(norm(soft(mix(*parts), 900), 0.32), 0.005, 0.08)


def golem_hurt(v):
    d = 0.45
    f = [210, 250][v]
    x = mix(metal(f, d, 0.16, amps=(1, 0.35, 0.12, 0.04)) * 0.8, thump(80, d, 0.07) * 0.7)
    return fade(norm(soft(x, 1600), 0.5), 0.003, 0.1)


def golem_attack():
    d = 0.45
    whoosh = low(noise(d), 1200) * np.sin(np.pi * np.clip(t_of(d) / 0.22, 0, 1)) ** 2
    whoosh[int(0.22 * SR):] = 0
    x = mix(whoosh * 0.35, at(thump(70, 0.25, 0.07), 0.18, d), at(metal(160, 0.2, 0.1, amps=(1, 0.2, 0.05, 0)) * 0.3, 0.18, d))
    return fade(norm(soft(x, 1500), 0.5), 0.004, 0.08)


def golem_breakdown():
    d = 1.5
    down = sweep(520, 60, 1.1, "sine") * np.exp(-t_of(1.1) / 0.8) * 0.6
    clatter = mix(*[at(thump(110 + i * 25, 0.2, 0.05) * 0.5, 1.05 + i * 0.09, d) for i in range(3)])
    x = mix(at(down, 0, d), clatter, at(thump(55, 0.4, 0.12), 1.05, d))
    return fade(norm(soft(x, 1500), 0.55), 0.004, 0.2)


def golem_work():
    d = 0.24
    t = t_of(d)
    whirr = (np.sin(2 * np.pi * np.cumsum(np.linspace(240, 360, len(t))) / SR) * 0.6
             + np.sin(2 * np.pi * np.cumsum(np.linspace(480, 720, len(t))) / SR) * 0.15)
    x = whirr * np.sin(np.pi * t / d) ** 1.5
    return fade(norm(soft(x, 1200), 0.25), 0.01, 0.06)


def golem_ambient(v):
    d = 0.6
    notes = [(523.25, 659.25), (587.33, 783.99)][v]  # C5-E5 / D5-G5: a soft, friendly "boop-bip"
    one = tone(notes[0], 0.16) * env(0.16, 0.012, 0.07)
    two = tone(notes[1], 0.2) * env(0.2, 0.012, 0.09)
    x = mix(at(one, 0, d), at(two, 0.15, d))
    return fade(norm(soft(x, 2500), 0.28), 0.01, 0.1)


def part_fit():
    d = 0.5
    x = mix(thump(80, d, 0.06), metal(700, d, 0.07, amps=(1, 0.3, 0.1, 0.03)) * 0.3)
    for i in range(3):
        x = mix(x, at(low(noise(0.012), 2500) * 0.3, 0.15 + i * 0.05, d))
    return fade(norm(soft(x, 2500), 0.55))


def power_low():
    d = 0.6
    x = mix(tone(659.25, 0.16) * env(0.16, 0.01, 0.08), at(tone(440, 0.26) * env(0.26, 0.01, 0.14), 0.18, d))
    return fade(norm(soft(x, 2200), 0.3), 0.01, 0.1)


def garage_laser():
    d = 2.0
    t = t_of(d)
    trem = 0.75 + 0.25 * np.sin(2 * np.pi * 8 * t)
    hum = (np.sin(2 * np.pi * 220 * t) + 0.5 * np.sin(2 * np.pi * 440 * t) + 0.25 * np.sin(2 * np.pi * 660 * t)) * trem
    whine = np.sin(2 * np.pi * (3100 + 120 * np.sin(2 * np.pi * 0.7 * t)) * t) * 0.12
    sizzle = band(noise(d), 4000, 9000) * 0.08 * (0.6 + 0.4 * np.sin(2 * np.pi * 13 * t))
    x = (hum * 0.5 + whine + sizzle) * np.minimum(1, np.minimum(t / 0.2, (d - t) / 0.3))
    return norm(x, 0.55)


def garage_start():
    d = 1.3
    up = sweep(90, 900, 1.0, "saw")
    up = low(up, 3000) * np.linspace(0.2, 1, len(up)) * 0.6
    x = mix(up, at(metal(400, 0.5, 0.2) * 0.5, 0.95, d), at(thump(60, 0.4, 0.12), 0.0, d))
    return fade(norm(x), 0.01, 0.2)


def repair_done():
    d = 1.6
    notes = [1046.5, 1318.5, 1568.0, 2093.0]
    x = np.zeros(int(SR * d))
    for i, f in enumerate(notes):
        tt = t_of(1.0)
        bell = (np.sin(2 * np.pi * f * tt) + 0.4 * np.sin(2 * np.pi * f * 2.0 * tt) + 0.2 * np.sin(2 * np.pi * f * 3.01 * tt))
        bell *= np.exp(-tt / 0.45)
        x = mix(x, at(bell, i * 0.12, d))
    return fade(norm(x, 0.7), 0.002, 0.2)


def module_install():
    d = 0.4
    zap = band(noise(0.25), 3000, 8000) * env(0.25, 0.002, 0.08)
    x = mix(at(thump(120, 0.15, 0.03), 0, d), at(metal(1600, 0.1, 0.03) * 0.5, 0, d), at(zap * 0.6, 0.05, d),
            at(sweep(800, 2400, 0.15, "tri") * env(0.15, 0.005, 0.1) * 0.4, 0.06, d))
    return fade(norm(x, 0.7))


def cub_chirp(v):
    d = 0.35
    p = [1.0, 1.15, 0.9][v]
    one = sweep(1300 * p, 2500 * p, 0.07, "tri") * env(0.07, 0.004, 0.05)
    two = sweep(1500 * p, 2900 * p, 0.06, "tri") * env(0.06, 0.004, 0.04)
    x = mix(at(one, 0, d), at(two, 0.1 if v != 2 else 0.14, d))
    return fade(norm(x, 0.55))


def cub_happy():
    d = 0.6
    t = t_of(d)
    f = 1700 + 300 * np.sign(np.sin(2 * np.pi * 14 * t)) + 60 * np.sin(2 * np.pi * 6 * t)
    x = np.sin(2 * np.pi * np.cumsum(f) / SR) * np.sin(np.pi * t / d) ** 0.5
    return fade(norm(low(x, 6000), 0.5))


def cub_sleep():
    d = 1.6
    t = t_of(d)
    breath = low(noise(d), 900) * (np.sin(np.pi * t / d) ** 2)
    hum = np.sin(2 * np.pi * 300 * t) * 0.15 * np.sin(np.pi * t / d) ** 3
    return fade(norm(breath + hum, 0.25))


def rig_engine(v):
    """A rough V8 burble: low pulses at the firing rate, a growl on top, a little exhaust hiss."""
    d = 0.9
    t = t_of(d)
    rate = (28, 34)[v]
    pulses = np.maximum(0, np.sin(2 * np.pi * rate * t)) ** 3
    growl = low(np.sign(np.sin(2 * np.pi * rate * 2 * t)) * 0.4 + noise(d) * 0.3, 420)
    rumble = np.sin(2 * np.pi * rate / 2 * t) * 0.5
    hiss = band(noise(d), 1500, 4000) * 0.06
    x = (pulses * 0.8 + growl + rumble) * (0.85 + 0.15 * np.sin(2 * np.pi * 3 * t)) + hiss
    return fade(norm(soft(x, 1400), 0.6), 0.04, 0.08)


def rig_start():
    d = 1.4
    t = t_of(d)
    crank = np.maximum(0, np.sin(2 * np.pi * 9 * t)) ** 4 * (t < 0.55)
    catch = low(noise(d), 300) * np.clip((t - 0.55) * 4, 0, 1) * np.exp(-np.maximum(0, t - 0.7) * 2)
    roar = sweep(40, 95, d) * np.clip((t - 0.55) * 3, 0, 1) * 0.6
    return fade(norm(crank * 0.6 + catch + roar, 0.7))


def rig_nitro():
    d = 1.2
    t = t_of(d)
    whoosh = band(noise(d), 600, 5000) * np.exp(-t * 1.5) * np.clip(t * 20, 0, 1)
    pop = thump(70, d, 0.12) * 0.9
    rise = sweep(200, 900, d) * 0.15 * np.exp(-t * 2)
    return fade(norm(whoosh + pop + rise, 0.8))


def rig_cannon():
    d = 1.6
    t = t_of(d)
    boom = thump(48, d, 0.35) * 1.2
    crack = band(noise(d), 800, 6000) * np.exp(-t * 18)
    tail = low(noise(d), 200) * np.exp(-t * 2.2) * 0.6
    clank = metal(320, d, 0.3) * 0.15 * (t > 0.25)
    return fade(norm(boom + crack + tail + clank, 0.9))


def rig_fan():
    d = 1.0
    t = t_of(d)
    blade = np.sin(2 * np.pi * 52 * t) * 0.4 + np.sin(2 * np.pi * 104 * t) * 0.2
    air = band(noise(d), 300, 2500) * (0.6 + 0.4 * np.sin(2 * np.pi * 26 * t))
    return fade(norm(blade + air * 0.7, 0.5), 0.05, 0.08)


def rig_horn():
    d = 0.7
    t = t_of(d)
    x = (np.sign(np.sin(2 * np.pi * 330 * t)) + np.sign(np.sin(2 * np.pi * 415 * t))) * 0.3
    return fade(norm(soft(x, 2500) * np.clip(t * 30, 0, 1) * np.clip((d - t) * 12, 0, 1), 0.6))


def battery_hum():
    d = 1.2
    t = t_of(d)
    x = np.sin(2 * np.pi * 120 * t) * 0.5 + np.sin(2 * np.pi * 240 * t) * 0.2 + band(noise(d), 2000, 5000) * 0.03
    return fade(norm(x, 0.25), 0.1, 0.2)


# ------------------------------------------------------------------ output
def voice(who, v):
    """Every personality has its own way of talking: a few vowel-like beeps through a small speaker."""
    # base pitch, notes (ratio, length), gap, wave, vowel formants, vibrato
    style = {
        "cheerful": (520, [[(1, .09), (1.33, .09), (1.68, .16)], [(1.5, .08), (1.2, .08), (1.8, .18)], [(1, .07), (1.5, .07), (1, .07), (2, .16)]], .025, "square", (800, 1900), 6),
        "grumpy": (118, [[(1, .22), (0.84, .34)], [(1.05, .12), (1, .12), (0.75, .4)], [(0.8, .5)]], .05, "saw", (420, 1000), 0),
        "lazy": (210, [[(1.1, .5), (0.8, .5)], [(1, .7)], [(0.9, .3), (1.05, .25), (0.7, .6)]], .12, "tri", (520, 1100), 3),
        "brave": (260, [[(1, .12), (1, .12), (1.5, .3)], [(1.5, .12), (1.5, .3)], [(1, .1), (1.25, .1), (1.5, .1), (2, .28)]], .03, "saw", (700, 1400), 0),
        "curious": (390, [[(1, .1), (1.12, .1), (1.6, .22)], [(0.9, .08), (1.7, .26)], [(1, .08), (1.3, .08), (1.1, .08), (1.9, .2)]], .06, "tri", (600, 2300), 9),
    }[who]
    base, lines, gap, shape, (f1, f2), vib = style
    line = lines[v % len(lines)]
    out = []
    for i, (ratio, dur) in enumerate(line):
        t = t_of(dur)
        last = i == len(line) - 1
        bend = {"curious": 1.35, "grumpy": 0.86, "lazy": 0.8, "cheerful": 1.08, "brave": 1.0}[who] if last else 1.0
        f = base * ratio * bend ** (t / dur) * (1 + 0.02 * np.sin(2 * np.pi * vib * t))
        ph = 2 * np.pi * np.cumsum(f) / SR
        x = {"square": np.sign(np.sin(ph)) * 0.6, "saw": signal.sawtooth(ph) * 0.8, "tri": signal.sawtooth(ph, 0.5)}[shape]
        x = 0.35 * x + 1.2 * band(x, f1 * 0.8, f1 * 1.25) + 0.9 * band(x, f2 * 0.85, f2 * 1.2)
        e = np.minimum(1, t / 0.012) * np.minimum(1, (dur - t) / 0.03)
        out += [x * e, np.zeros(int(SR * gap))]
    x = np.concatenate(out)
    x = mix(x, 0.12 * servo(180, 240, len(x) / SR))
    return norm(fade(low(x, 5200)), 0.6)


VOICES = ("cheerful", "grumpy", "lazy", "brave", "curious")


SOUNDS = {
    # event: ([(file, function)], subtitle)
    "golem.step": ([("golem/step%d" % i, lambda i=i: golem_step(i)) for i in range(3)], None),
    "golem.step_wheels": ([("golem/wheels%d" % i, lambda i=i: step_wheels(i)) for i in range(2)], None),
    "golem.step_treads": ([("golem/treads%d" % i, lambda i=i: step_treads(i)) for i in range(2)], None),
    "golem.hurt": ([("golem/hurt%d" % i, lambda i=i: golem_hurt(i)) for i in range(2)], "Golem clanks"),
    "golem.attack": ([("golem/attack", golem_attack)], "Golem strikes"),
    "golem.breakdown": ([("golem/breakdown", golem_breakdown)], "Golem breaks down"),
    "golem.work": ([("golem/work", golem_work)], "Golem works"),
    "golem.ambient": ([("golem/ambient%d" % i, lambda i=i: golem_ambient(i)) for i in range(2)], "Golem beeps"),
    "golem.part_fit": ([("golem/part_fit", part_fit)], "Part fitted"),
    "golem.power_low": ([("golem/power_low", power_low)], "Golem out of power"),
    "golem.module": ([("golem/module", module_install)], "Module installed"),
    "garage.laser": ([("garage/laser", garage_laser)], "Garage lasers hum"),
    "garage.start": ([("garage/start", garage_start)], "Garage powers up"),
    "garage.done": ([("garage/done", repair_done)], "Repair complete"),
    "cub.chirp": ([("cub/chirp%d" % i, lambda i=i: cub_chirp(i)) for i in range(3)], "Cub chirps"),
    "cub.happy": ([("cub/happy", cub_happy)], "Cub trills happily"),
    "cub.sleep": ([("cub/sleep", cub_sleep)], "Cub snoozes"),
    "rig.engine": ([("rig/engine%d" % i, lambda i=i: rig_engine(i)) for i in range(2)], "Engine rumbles"),
    "rig.start": ([("rig/start", rig_start)], "Engine starts"),
    "rig.nitro": ([("rig/nitro", rig_nitro)], "Nitro fires"),
    "rig.cannon": ([("rig/cannon", rig_cannon)], "Cannon fires"),
    "rig.fan": ([("rig/fan", rig_fan)], "Fan whirs"),
    "rig.horn": ([("rig/horn", rig_horn)], "Rig honks"),
    "battery.hum": ([("block/battery_hum", battery_hum)], None),
}
for _w in VOICES:
    SOUNDS["golem.voice.%s" % _w] = ([("golem/voice_%s%d" % (_w, i), lambda w=_w, i=i: voice(w, i)) for i in range(3)], "Golem talks")


def write_ogg(x, path):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    pcm = (np.clip(x, -1, 1) * 32767).astype(np.int16)
    with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as tmp:
        wav = tmp.name
    with wave.open(wav, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(pcm.tobytes())
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav, "-c:a", "libvorbis", "-q:a", "5", path], check=True)
    os.remove(wav)


def generate(assets, lang):
    sdir = os.path.join(assets, "sounds")
    defs = {}
    for event, (files, subtitle) in SOUNDS.items():
        names = []
        for name, fn in files:
            write_ogg(fn(), os.path.join(sdir, name + ".ogg"))
            names.append("%s:%s" % (MODID, name))
        if event.startswith("golem."):
            # Golem sounds fade out sooner than vanilla's 16 blocks, so a busy base isn't a wall of noise.
            entry = {"sounds": [{"name": n, "attenuation_distance": 12} for n in names]}
        else:
            entry = {"sounds": names}
        if subtitle:
            key = "subtitles.%s.%s" % (MODID, event)
            entry["subtitle"] = key
            lang[key] = subtitle
        defs[event] = entry
    import music
    songs = os.path.join(assets, "../../data", MODID, "jukebox_song")
    os.makedirs(songs, exist_ok=True)
    for name, (_, title, power) in music.TRACKS.items():
        ogg = os.path.join(sdir, "music", name + ".ogg")
        if not os.path.exists(ogg):
            music.write(name, ogg)
        defs["music." + name] = {"sounds": [{"name": "%s:music/%s" % (MODID, name), "stream": True}]}
        lang["jukebox_song.%s.%s" % (MODID, name)] = title
        with open(os.path.join(songs, name + ".json"), "w") as fh:
            json.dump({"sound_event": "%s:music.%s" % (MODID, name), "description": {"translate": "jukebox_song.%s.%s" % (MODID, name)},
                       "length_in_seconds": music.seconds(ogg), "comparator_output": power}, fh, indent=2)
            fh.write("\n")
    with open(os.path.join(assets, "sounds.json"), "w") as fh:
        json.dump(defs, fh, indent=2)
        fh.write("\n")
    print("sounds: %d events, %d files" % (len(defs), sum(len(v[0]) for v in SOUNDS.values())))
    return list(SOUNDS.keys())
