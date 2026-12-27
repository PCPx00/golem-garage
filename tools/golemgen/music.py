"""
Wasteland music for the Garage Radio and the Foundry, synthesized from scratch: plucked strings, bass, drums and an
old organ. Written once; delete a track's ogg to make it again.
"""
import os
import subprocess
import tempfile
import wave

import numpy as np
from scipy import signal

SR = 44100
A = {"C": -9, "C#": -8, "D": -7, "D#": -6, "E": -5, "F": -4, "F#": -3, "G": -2, "G#": -1, "A": 0, "A#": 1, "B": 2}


def hz(n):
    """'E2' to a frequency."""
    return 440.0 * 2 ** ((A[n[:-1]] + 12 * (int(n[-1]) - 4)) / 12)


class Track:
    def __init__(self, bpm, bars, seed, beats=4):
        self.beat = 60 / bpm
        self.bars, self.beats = bars, beats
        self.length = bars * beats * self.beat + 3.5
        self.out = np.zeros(int(SR * self.length))
        self.rng = np.random.default_rng(seed)
        self.cache = {}

    def put(self, x, bar, beat, vol=1.0):
        i = int(SR * self.beat * (bar * self.beats + beat))
        i = max(0, i + int(self.rng.normal(0, 0.004) * SR))
        j = min(len(self.out), i + len(x))
        if j > i:
            self.out[i:j] += vol * x[:j - i]

    def memo(self, key, fn):
        if key not in self.cache:
            self.cache[key] = fn()
        return self.cache[key]

    # ---- instruments
    def pluck(self, note, dur=1.6, bright=0.55, damp=0.996):
        def make():
            f = hz(note)
            n = max(2, int(SR / f - 0.5))
            x = np.zeros(int(SR * dur))
            burst = self.rng.uniform(-1, 1, n)
            b, a = signal.butter(1, min(0.95, bright))
            x[:n] = signal.lfilter(b, a, burst)
            d = np.zeros(n + 2)
            d[0], d[n], d[n + 1] = 1, -damp * 0.5, -damp * 0.5
            y = signal.lfilter([1], d, x)
            # The string's length is a whole number of samples; stretch it back to the true pitch.
            y = np.interp(np.arange(len(y)) * (n + 0.5) * f / SR, np.arange(len(y)), y, right=0)
            y *= np.minimum(1, np.linspace(dur * 12, 0, len(y)))
            return y / (np.abs(y).max() + 1e-9)
        return self.memo(("pluck", note, dur, bright, damp), make)

    def drive(self, note, dur=0.5, amount=5.0):
        """An overdriven power chord string: pluck, fifth, clipping, cabinet."""
        def make():
            f = hz(note)
            t = np.arange(int(SR * dur)) / SR
            x = sum(signal.sawtooth(2 * np.pi * f * m * t) * v for m, v in ((1, 1), (1.4983, 0.8), (2.003, 0.5)))
            x = np.tanh(amount * x * np.exp(-t * 1.6))
            b, a = signal.butter(2, [90 / (SR / 2), 3000 / (SR / 2)], btype="band")
            x = signal.lfilter(b, a, x) * np.minimum(1, t / 0.004) * np.minimum(1, (dur - t) / 0.03)
            return x / (np.abs(x).max() + 1e-9)
        return self.memo(("drive", note, dur, amount), make)

    def slide(self, a, b, dur):
        """A bottleneck slide from one note to another, with a bit of wobble at the end."""
        def make():
            t = np.arange(int(SR * dur)) / SR
            k = np.clip(t / (dur * 0.28), 0, 1)
            f = hz(a) * (hz(b) / hz(a)) ** (k * k * (3 - 2 * k))
            f = f * (1 + 0.008 * np.sin(2 * np.pi * 5.4 * t) * np.clip((t - dur * 0.35) / 0.3, 0, 1))
            ph = 2 * np.pi * np.cumsum(f) / SR
            x = sum(np.sin(ph * h) / h ** 1.25 for h in range(1, 9))
            x = np.tanh(1.6 * x) * np.minimum(1, t / 0.012) * np.exp(-t * 1.5 / dur) * np.minimum(1, (dur - t) / 0.08)
            return x / (np.abs(x).max() + 1e-9)
        return self.memo(("slide", a, b, dur), make)

    def bass(self, note, dur=0.6):
        def make():
            t = np.arange(int(SR * dur)) / SR
            f = hz(note)
            x = np.sin(2 * np.pi * f * t) + 0.45 * np.sin(4 * np.pi * f * t) + 0.18 * np.sin(6 * np.pi * f * t)
            return np.tanh(1.3 * x) * np.minimum(1, t / 0.006) * np.exp(-t * 2.4) * np.minimum(1, (dur - t) / 0.03)
        return self.memo(("bass", note, dur), make)

    def organ(self, notes, dur):
        def make():
            t = np.arange(int(SR * dur)) / SR
            trem = 1 + 0.14 * np.sin(2 * np.pi * 4.6 * t)
            x = np.zeros(len(t))
            for n in notes:
                f = hz(n)
                for h, v in ((0.5, 0.35), (1, 1), (2, 0.45), (3, 0.2), (4, 0.1)):
                    x += v * np.sin(2 * np.pi * f * h * t + h)
            return x / len(notes) * trem * np.minimum(1, t / 0.25) * np.minimum(1, (dur - t) / 0.35)
        return self.memo(("organ", tuple(notes), dur), make)

    def kick(self):
        def make():
            t = np.arange(int(SR * 0.32)) / SR
            f = 46 + 95 * np.exp(-t * 34)
            return np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-t * 11)
        return self.memo("kick", make)

    def snare(self):
        def make():
            t = np.arange(int(SR * 0.24)) / SR
            b, a = signal.butter(2, [900 / (SR / 2), 7000 / (SR / 2)], btype="band")
            n = signal.lfilter(b, a, self.rng.standard_normal(len(t))) * np.exp(-t * 19)
            return 0.7 * n + 0.5 * np.sin(2 * np.pi * 190 * t) * np.exp(-t * 26)
        return self.memo("snare", make)

    def hat(self, open_=False):
        def make():
            t = np.arange(int(SR * (0.3 if open_ else 0.06))) / SR
            b, a = signal.butter(3, 6500 / (SR / 2), btype="high")
            return signal.lfilter(b, a, self.rng.standard_normal(len(t))) * np.exp(-t * (11 if open_ else 70))
        return self.memo(("hat", open_), make)

    def clang(self, f=310, dur=0.9):
        """Something heavy hit with something else heavy."""
        def make():
            t = np.arange(int(SR * dur)) / SR
            x = sum(v * np.sin(2 * np.pi * f * m * t) * np.exp(-t * (4 + 2.2 * m)) for m, v in ((1, 1), (2.76, 0.7), (5.4, 0.4), (8.93, 0.25)))
            return x * np.minimum(1, t / 0.002)
        return self.memo(("clang", f, dur), make)

    def done(self, room=0.16, wind=0.0):
        x = self.out
        if wind:
            n = self.rng.standard_normal(len(x))
            b, a = signal.butter(2, [220 / (SR / 2), 620 / (SR / 2)], btype="band")
            t = np.arange(len(x)) / SR
            x = x + wind * signal.lfilter(b, a, n) * (0.6 + 0.4 * np.sin(2 * np.pi * t / 11.0))
        # A small, dark room.
        m = int(SR * 0.9)
        ir = self.rng.standard_normal(m) * np.exp(-np.arange(m) / SR * 6.5)
        b, a = signal.butter(1, 2600 / (SR / 2))
        ir = signal.lfilter(b, a, ir)
        ir /= np.sqrt((ir ** 2).sum())
        x = x + room * signal.fftconvolve(x, ir)[:len(x)]
        # Lighter lows, so the tune carries on small speakers and from across a yard.
        b, a = signal.butter(1, 150 / (SR / 2))
        x = x - 0.62 * signal.lfilter(b, a, x)
        x = np.tanh(1.1 * x / np.percentile(np.abs(x), 99.7))
        end = int(SR * 2.5)
        x[-end:] *= np.linspace(1, 0, end)
        return 0.82 * x / np.abs(x).max()


def rust_road():
    """Slow desert blues in E: fingerpicked guitar, a slide lead, brushes."""
    k = Track(84, 28, 11)
    chords = {"E": ["E2", "B2", "E3", "G3", "B3", "E4"], "A": ["A2", "E3", "A3", "C4", "E4", "A4"], "B": ["B2", "F#3", "A3", "D#4", "F#4", "B4"],
              "G": ["G2", "D3", "G3", "B3", "D4", "G4"]}
    prog = ["E", "E", "A", "E", "E", "G", "A", "E", "A", "A", "E", "E", "B", "A", "E", "B"]
    lead = [[(0, "D4", "E4", 1.8), (2.5, "G4", "G4", 0.8), (3.2, "E4", "E4", 1.2)], [(1, "D4", "B3", 1.6)],
            [(0, "G4", "A4", 2.0), (2.5, "G4", "E4", 1.4)], [(0.5, "D4", "E4", 2.4)],
            [(0, "A4", "B4", 1.8), (2, "A4", "G4", 1.0), (3, "E4", "E4", 1.0)], [(0, "F#4", "G4", 2.2)],
            [(0, "G4", "A4", 1.2), (1.5, "G4", "E4", 1.0), (2.5, "D4", "C4", 1.4)], [(0, "D4", "E4", 3.0)]]
    for bar in range(k.bars):
        c = chords[prog[bar % 16]] if bar < k.bars - 1 else chords["E"]
        for i, s in enumerate((0, 3, 1, 4, 2, 5, 1, 3)):
            if bar == k.bars - 1 and i:
                break
            k.put(k.pluck(c[s], 2.0, 0.5), bar, i * 0.5 + (0.08 if i % 2 else 0), 0.42 if i % 2 else 0.55)
        if bar >= 4 and bar < k.bars - 1:
            k.put(k.bass(c[0], 0.9), bar, 0, 0.5)
            k.put(k.bass(c[0], 0.6), bar, 2.5, 0.35)
            k.put(k.kick(), bar, 0, 0.55)
            k.put(k.kick(), bar, 2.5, 0.35)
            for b in (1, 3):
                k.put(k.snare(), bar, b, 0.16)
            for b in range(8):
                k.put(k.hat(), bar, b * 0.5, 0.07 if b % 2 else 0.11)
        if 8 <= bar < 24:
            for b, a, z, d in lead[(bar - 8) % 8]:
                k.put(k.slide(a, z, d), bar, b, 0.3)
    return k.done(0.22, wind=0.05)


def night_shift():
    """A tired waltz-time tune for a garage at 2 a.m.: organ, bass, and a wrench on a pipe."""
    k = Track(92, 36, 23, beats=3)
    prog = [("A2", ["A3", "C4", "E4"]), ("F2", ["A3", "C4", "F4"]), ("D2", ["A3", "D4", "F4"]), ("E2", ["G#3", "B3", "E4"]),
            ("A2", ["A3", "C4", "E4"]), ("G2", ["G3", "B3", "D4"]), ("F2", ["F3", "A3", "C4"]), ("E2", ["G#3", "B3", "D4"])]
    tune = [[(0, "E4"), (2, "A4")], [(0, "C5"), (2, "A4")], [(0, "F4"), (1, "A4"), (2, "D5")], [(0, "B4")],
            [(0, "C5"), (1, "B4"), (2, "A4")], [(0, "G4"), (2, "B4")], [(0, "A4"), (1, "F4")], [(0, "E4"), (1.5, "G#4")]]
    for bar in range(k.bars):
        root, ch = prog[bar % 8]
        if bar == k.bars - 1:
            root, ch = prog[0]
        k.put(k.organ(ch, 3 * k.beat + 0.3), bar, 0, 0.17)
        k.put(k.bass(root, 1.0), bar, 0, 0.55)
        if bar >= 4 and bar < k.bars - 1:
            for b in (1, 2):
                k.put(k.pluck(ch[b], 0.7, 0.35, 0.985), bar, b, 0.3)
                k.put(k.hat(), bar, b, 0.09)
            k.put(k.kick(), bar, 0, 0.4)
            if bar % 4 == 3:
                k.put(k.clang(520, 0.7), bar, 2, 0.09)
                k.put(k.clang(520, 0.7), bar, 2.5, 0.05)
        if 8 <= bar < k.bars - 2:
            for b, n in tune[bar % 8]:
                k.put(k.pluck(n, 1.8, 0.7), bar, b, 0.55)
                if bar >= 24:
                    k.put(k.pluck(n[:-1] + str(int(n[-1]) + 1), 1.4, 0.8), bar, b + 0.03, 0.2)
    return k.done(0.26)


def redline():
    """Flat out: driving drums and an overdriven riff in A."""
    k = Track(152, 48, 37)
    riffs = {"a": [(0, "A2"), (0.5, "A2"), (1, "C3"), (1.5, "A2"), (2, "D3"), (2.5, "A2"), (3, "C3"), (3.5, "G2")],
             "b": [(0, "F2"), (0.5, "F2"), (1.5, "F2"), (2, "G2"), (2.5, "G2"), (3.5, "G2")],
             "c": [(0, "D3"), (0.5, "D3"), (1, "F3"), (1.5, "D3"), (2, "C3"), (2.5, "C3"), (3, "D3"), (3.5, "C3")]}
    lead = [["A4", "C5", "D5", "E5"], ["D5", "C5", "A4", "G4"], ["A4", "C5", "E5", "G5"], ["E5", "D5", "C5", "A4"]]
    for bar in range(k.bars):
        sec = bar // 8
        r = "aaab"[bar % 4] if sec not in (2, 4) else "ccab"[bar % 4]
        if bar == k.bars - 1:
            k.put(k.drive("A2", 2.4), bar, 0, 0.5)
            k.put(k.kick(), bar, 0, 0.8)
            k.put(k.hat(True), bar, 0, 0.3)
            break
        if bar >= 2:
            for b, n in riffs[r]:
                k.put(k.drive(n, 0.17 if b % 1 else 0.19), bar, b, 0.34)
        if bar >= 4:
            for b, n in riffs[r]:
                k.put(k.bass(n[:-1] + str(int(n[-1]) - 1), 0.22), bar, b, 0.42)
        for b in (0, 1, 2, 3) if bar >= 4 else (0, 2):
            k.put(k.kick(), bar, b, 0.7)
        k.put(k.kick(), bar, 2.5, 0.5)
        if bar >= 1:
            for b in (1, 3):
                k.put(k.snare(), bar, b, 0.5)
        for b in range(8):
            k.put(k.hat(), bar, b * 0.5, 0.16 if b % 2 else 0.1)
        if bar % 8 == 7:
            for i in range(6):
                k.put(k.snare(), bar, 2.5 + i * 0.25, 0.25 + 0.05 * i)
        if bar % 8 == 0:
            k.put(k.hat(True), bar, 0, 0.35)
        if sec in (3, 5):
            for i, n in enumerate(lead[bar % 4]):
                k.put(k.slide(n, n, 0.42), bar, i, 0.24)
    return k.done(0.1)


def end_of_shift():
    """The Foundry: hammers on iron, a grinding bass, and an alarm that never stops. Loops as the Foreman's theme."""
    k = Track(112, 40, 53)
    low = ["E1", "E1", "F1", "E1", "E1", "G1", "F1", "D#1"]
    for bar in range(k.bars):
        n = low[bar % 8]
        up = n[:-1] + "2"
        for b in (0, 0.75, 1.5, 2, 2.75, 3.5):
            k.put(k.drive(up, 0.16, 7), bar, b, 0.3 if bar >= 4 else 0.16)
        k.put(k.bass(up, 0.5), bar, 0, 0.6)
        k.put(k.bass(up, 0.5), bar, 2, 0.5)
        for b in (0, 1.5, 2) if bar >= 2 else (0,):
            k.put(k.kick(), bar, b, 0.85)
        for b in (1, 3):
            k.put(k.clang(196, 0.8), bar, b, 0.24)
            if bar >= 4:
                k.put(k.snare(), bar, b, 0.42)
        if bar % 2 == 1:
            k.put(k.clang(523, 0.5), bar, 3.5, 0.13)
        if bar >= 8:
            for b in range(16):
                k.put(k.hat(), bar, b * 0.25, 0.1 if b % 4 else 0.15)
        if (bar // 4) % 2 == 1:
            k.put(k.slide("A#3", "B3", 1.0), bar, 0, 0.17)
            k.put(k.slide("B3", "A#3", 1.0), bar, 2, 0.17)
        if bar >= 16 and (bar // 8) % 2 == 0:
            k.put(k.organ(["E3", "G3", "A#3"] if bar % 4 < 2 else ["D#3", "F#3", "A3"], 4 * k.beat), bar, 0, 0.2)
    return k.done(0.2)


# id: (function, title, comparator signal)
TRACKS = {"rust_road": (rust_road, "xTrip - Rust Road", 3), "night_shift": (night_shift, "xTrip - Night Shift", 5),
          "redline": (redline, "xTrip - Redline", 9), "end_of_shift": (end_of_shift, "xTrip - End of Shift", 13)}


def write(name, path):
    x = TRACKS[name][0]()
    with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as tmp:
        wav = tmp.name
    with wave.open(wav, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes((np.clip(x, -1, 1) * 32767).astype(np.int16).tobytes())
    os.makedirs(os.path.dirname(path), exist_ok=True)
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav, "-c:a", "libvorbis", "-q:a", "2", path], check=True)
    os.remove(wav)


def seconds(path):
    out = subprocess.run(["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", path], capture_output=True, text=True, check=True)
    return round(float(out.stdout), 1)
