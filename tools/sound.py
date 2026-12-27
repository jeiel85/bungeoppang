"""Makes every sound and the music of the game (assets/sound/*.ogg). Nothing is recorded or taken from elsewhere: batter that hisses on hot iron, hooks, coins, a cat, and a small street band (accordion, double bass, guitar, brushes, clarinet) are worked out here.

python tools/sound.py [name ...]     (needs numpy, scipy and ffmpeg)
"""
import subprocess, sys
from pathlib import Path
import numpy as np
from scipy.signal import butter, sosfilt, fftconvolve
R = 44100; OUT = Path(__file__).resolve().parent.parent / "assets/sound"; rng = np.random.default_rng(3)

def t(s): return np.arange(int(R * s)) / R
def noise(s): return rng.standard_normal(int(R * s))
def band(x, lo, hi, order=2):
    lo = max(lo, 20); hi = min(hi, R / 2 - 200); return sosfilt(butter(order, [lo, hi], "band", fs=R, output="sos"), x)
def low(x, f, order=2): return sosfilt(butter(order, f, "low", fs=R, output="sos"), x)
def high(x, f, order=2): return sosfilt(butter(order, f, "high", fs=R, output="sos"), x)
def decay(s, k, attack=.001): x = t(s); return np.exp(-k * x) * np.minimum(1, x / attack)
def mix(*parts):
    """(when, sound, how loud) laid over one another."""
    n = max(int(R * a) + len(x) for a, x, _ in parts); out = np.zeros(n)
    for a, x, g in parts: i = int(R * a); out[i:i + len(x)] += x * g
    return out
def room(x, s=.5, wet=.25, tone=3500):
    ir = low(noise(s) * np.exp(-6.5 / s * t(s)), tone); ir /= np.sqrt((ir ** 2).sum()); return mix((0, x, 1), (.012, fftconvolve(x, ir), wet))
def grains(s, count, lo, hi, k, shape=lambda u: 1):
    """Many tiny clicks: thick at first, then thinning out."""
    out = np.zeros(int(R * s))
    for _ in range(count):
        u = rng.random() ** 1.8; at = int(u * s * R * .9); f = rng.uniform(lo, hi); d = rng.uniform(.01, .05); g = np.sin(2 * np.pi * f * t(d) + rng.random() * 6) * decay(d, k / d, .0004) * rng.uniform(.3, 1) * shape(u); end = min(len(out), at + len(g)); out[at:end] += g[:end - at]
    return out
def boom(f0, f1, s, k): x = t(s); f = f1 + (f0 - f1) * np.exp(-x * 14); return np.sin(2 * np.pi * np.cumsum(f) / R) * decay(s, k, .003)
def pluck(f, s, bright=.5, damp=.996):
    """A string, plucked (Karplus and Strong)."""
    n = int(R / f); buf = low(rng.uniform(-1, 1, n), 800 + bright * 7000); out = np.empty(int(R * s)); prev = 0.0
    whole = len(out) // n + 1; line = buf.copy(); parts = []
    for _ in range(whole): parts.append(line); line = damp * .5 * (line + np.roll(line, 1))
    return np.concatenate(parts)[:len(out)] * np.minimum(1, t(s)[:len(out)] / .001)
def bar(f, s, k=7): x = t(s); return (np.sin(2 * np.pi * f * x) * np.exp(-k * x) + .35 * np.sin(2 * np.pi * f * 3.93 * x) * np.exp(-k * 3 * x) + .1 * np.sin(2 * np.pi * f * 9.2 * x) * np.exp(-k * 7 * x)) * np.minimum(1, x / .0015)
def hz(n): return 440 * 2 ** ((n - 69) / 12)

def save(name, x, peak=.85, loop=False, quality=4):
    x = np.asarray(x, float); x = x / max(1e-9, np.abs(x).max()) * peak
    if not loop: n = min(len(x), 900); x[-n:] *= np.linspace(1, 0, n)
    raw = (np.clip(np.tanh(x * 1.05), -1, 1) * 32000).astype("<i2").tobytes(); path = OUT / f"{name}.ogg"
    subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-f", "s16le", "-ar", str(R), "-ac", "1", "-i", "-", "-c:a", "libvorbis", "-q:a", str(quality), "-map_metadata", "-1", str(path)], input=raw, check=True)
    print(f"{name:10} {len(x) / R:5.2f} s {path.stat().st_size // 1024:4} KB")

def bell(f, s=1.0, hard=.6): x = t(s); return (np.sin(2 * np.pi * f * x) * np.exp(-3.6 * x) + hard * .45 * np.sin(2 * np.pi * f * 2.76 * x) * np.exp(-8 * x) + hard * .3 * np.sin(2 * np.pi * f * 5.4 * x) * np.exp(-19 * x)) * np.minimum(1, x / .001) * np.minimum(1, (s - x) / .02).clip(0, 1)
def smack(hard=1.0, deep=1.0):
    """Something flat dropped on wood: the crack, the air under it, the wood."""
    s = .24; return mix((0, high(noise(.02), 2600) * decay(.02, 190, .0002), 1.1 * hard), (0, band(noise(.07), 700, 3600) * decay(.07, 60, .0004), .9), (.001, boom(210 * deep, 84 * deep, s, 24), .9), (.004, bar(330 * deep, .12, 34), .35))
def wood(f=900, s=.12, k=38, hollow=.5): x = t(s); return mix((0, np.sin(2 * np.pi * f * x) * np.exp(-k * x) + hollow * np.sin(2 * np.pi * f * 1.47 * x) * np.exp(-k * 1.6 * x) + .3 * np.sin(2 * np.pi * f * 2.9 * x) * np.exp(-k * 3 * x), 1), (0, band(noise(.012), 1500, 7000) * decay(.012, 260, .0002), .6))
def clack(f=1.0): return mix((0, wood(1150 * f, .14, 34), .8), (.003, wood(760 * f, .16, 30), .6), (.0, low(noise(.09), 900) * decay(.09, 50, .001), .5))
def coin(f=1.0, s=.34): x = t(s); return (np.sin(2 * np.pi * 2480 * f * x) * np.exp(-13 * x) + .6 * np.sin(2 * np.pi * 3710 * f * x) * np.exp(-17 * x) + .4 * np.sin(2 * np.pi * 5920 * f * x) * np.exp(-26 * x)) * np.minimum(1, x / .0006)
def whoosh(s, lo, hi): x = np.linspace(0, 1, int(R * s)); return (band(noise(s), lo, hi)) * np.sin(np.pi * x) ** 1.6
def sizzle(s, k, g=1.0): """Fat on hot iron: hiss with many tiny cracks in it."""; n = noise(s); return mix((0, high(n, 3800) * decay(s, k, .01), .35 * g), (0, grains(s, int(130 * s / .5), 2600, 9000, 9), .5 * g), (0, band(noise(s), 900, 2600) * decay(s, k * 1.5, .01), .18 * g))
def iron(f=1.0, s=.3, k=16): """Cast iron touched with a hook: short, dull, many tones."""; x = t(s); return sum(a * np.sin(2 * np.pi * h * f * x + a * 5) * np.exp(-k * d * x) for h, a, d in ((612, 1, 1), (1011, .8, 1.3), (1690, .7, 1.7), (2470, .5, 2.2), (3820, .35, 3), (5230, .2, 4))) * np.minimum(1, x / .0006)
def crunch(g=1.0): return mix((0, grains(.10, 60, 1400, 6500, 7), .8 * g), (0, band(noise(.05), 500, 2600) * decay(.05, 60, .001), .5 * g))
def voice(freq, s, form, breath=.08):
    """A throat: a buzzing tone through formants that move. `freq`, `form`: values over the length."""
    n = int(R * s); at = np.linspace(0, 1, n); f = np.interp(at, np.linspace(0, 1, len(freq)), freq); p = 2 * np.pi * np.cumsum(f) / R; y = sum(np.sin(h * p) / h ** .75 for h in range(1, 16)); y += noise(s)[:n] * breath * 4; out = np.zeros(n)
    for w, up in ((1, 1), (.6, 2.1)):
        for i, u in enumerate(form): out += band(y, u * up * .82, u * up * 1.2) * np.clip(1 - abs(at * (len(form) - 1) - i), 0, 1) * w
    return out * np.minimum(1, at / .08) * np.minimum(1, (1 - at) / .25)
def tone(n, s, kind="box", soft=1.0):
    """accordion ("box"): two reeds a little apart, bellows; clarinet ("clar"): odd partials, breath."""
    x = t(s); f = hz(n); env = np.minimum(1, x / (.035 if kind == "box" else .03)) * np.minimum(1, (s - x) / .05).clip(0, 1)
    if kind == "box": y = sum(np.sin(2 * np.pi * f * d * h * x + h) / h ** 1.05 for d in (.9972, 1.0031) for h in range(1, 12)); y = low(y, 3400) * (1 + .05 * np.sin(2 * np.pi * 5.6 * x)); return y * env * .5 * soft
    v = .22 * np.minimum(1, np.maximum(0, x - .18) / .25) * np.sin(2 * np.pi * 5.1 * x); p = 2 * np.pi * np.cumsum(f * 2 ** (v / 12)) / R; return (sum(a * np.sin(h * p) for h, a in ((1, 1), (2, .06), (3, .42), (5, .2), (7, .09), (9, .04))) + band(noise(s), 1500, 5000) * .03) * env * soft
def bass(n, s=.5): return low(pluck(hz(n), s, .22, .994), 900) * np.exp(-3.2 * t(s)) + boom(hz(n) * 1.5, hz(n), s, 7) * .55
def chop(ns, s=.13): return mix(*[(i * .006, pluck(hz(n), s, .55, .985) * decay(s, 16, .001), .5) for i, n in enumerate(ns)])
def brush(s=.16, k=17, g=1.0): return band(noise(s), 2200, 9500) * decay(s, k, .012) * g
def sweep(s): x = np.linspace(0, 1, int(R * s)); return band(noise(s), 1800, 7000) * np.sin(np.pi * x) ** 1.3
def handbell(f=1560, s=1.1): return mix((0, bell(f, s, .5), .7), (.09, bell(f, s - .1, .5), .45), (.18, bell(f, s - .2, .5), .3))

S = {}
S["pour"] = lambda: (mix((0, low(noise(.20), 700) * np.sin(np.pi * np.linspace(0, 1, int(R * .20))), .8), (.05, sizzle(.42, 8), 1.0)), .55)
S["turn"] = lambda: (mix((0, iron(1.0, .26, 20), .55), (.045, iron(.74, .3, 17), .6), (.05, sizzle(.3, 12), .8), (.045, boom(190, 110, .12, 30), .5)), .75)
S["take"] = lambda: (mix((0, iron(1.35, .2, 26), .45), (.03, crunch(), .9), (.05, whoosh(.16, 700, 3200), .5)), .75)
S["golden"] = lambda: (bell(1760, .4, .3), .4)
S["dough"] = lambda: (mix((0, low(noise(.09), 520) * decay(.09, 40, .004), 1), (.0, boom(170, 90, .12, 26), .5)), .5)
S["coal"] = lambda: (mix((0, sizzle(.8, 4.5), 1.0), (0, low(noise(.5), 500) * decay(.5, 7, .03), .8)), .75)
S["scrape"] = lambda: (mix((0, band(noise(.22), 2400, 7600) * (1 + .7 * np.sin(2 * np.pi * 46 * t(.22))) * np.sin(np.pi * np.linspace(0, 1, int(R * .22))), .6), (.15, iron(.9, .22, 22), .5), (.17, crunch(), .5)), .65)
S["full"] = lambda: (mix((0, wood(260, .14, 26, .9), .9), (.09, wood(230, .16, 24, .9), .8)), .55)
S["slip"] = lambda: (mix(*[(k * .09, tone(n, .16, "clar"), .5) for k, n in enumerate((67, 63, 58))]), .5)
S["came"] = lambda: (mix((0, crunch(.8), .5), (.13, crunch(.9), .6), (.2, wood(700, .08, 44), .3)), .42)
S["paid"] = lambda: (mix((0, coin(1.0), .7), (.05, coin(1.2), .7), (.11, coin(.9), .5), (0, wood(400, .1, 40), .5)), .75)
S["tip"] = lambda: (room(mix((0, bell(1320, .5, .4), .5), (.07, bell(1760, .5, .4), .5), (.14, bell(2217, .8, .4), .55)), .35, .2), .65)
S["left"] = lambda: (mix((0, whoosh(.34, 300, 1300), .6), (.05, tone(62, .16, "clar"), .35), (.2, tone(57, .3, "clar"), .4)), .5)
S["meow"] = lambda: (room(voice([520, 760, 700, 430], .55, [700, 1500, 1250, 800]), .3, .12), .6)
S["chased"] = lambda: (mix((0, voice([700, 1150, 900], .28, [1100, 2100, 1500], .3), .7), *[(.2 + .05 * k, wood(520 + 60 * (k % 3), .05, 70), .5) for k in range(6)], (.0, wood(300, .12, 28), .5)), .75)
S["enough"] = lambda: (room(mix(*[(a, tone(n, d), .4) for a, n, d in ((0, 67, .13), (.13, 72, .13), (.26, 76, .13), (.39, 79, .6))], (.39, handbell(2093, .8), .3), (.39, bass(48, .7), .8), (0, brush(), .4), (.26, brush(), .4)), .4, .2), .85)
S["open"] = lambda: (room(mix((0, handbell(), .7), (.02, brush(.2, 12), .3)), .5, .2), .75)
S["won"] = lambda: (room(mix(*[(a, tone(n, d), .34) for a, n, d in ((0, 72, .14), (.15, 76, .14), (.3, 79, .14), (.45, 84, .9), (.45, 79, .9), (.45, 76, .9))], *[(k * .15, bass(n, .4), .8) for k, n in enumerate((48, 52, 55))], (.45, bass(48, 1), 1), *[(k * .15, brush(), .4) for k in range(4)], (.45, handbell(1568, 1.2), .3), (.6, coin(1), .3), (.68, coin(1.2), .3)), .5, .2), .92)
S["lost"] = lambda: (room(mix(*[(a, tone(n, d, "clar"), .5) for a, n, d in ((0, 69, .26), (.28, 67, .26), (.56, 63, .26), (.84, 60, .9))], (.84, bass(36, 1), .8), (0, whoosh(1.6, 200, 900), .35)), .7, .25), .75)
S["over"] = lambda: (room(mix(*[(a, tone(n, d), .32) for a, n, d in ((0, 60, .3), (.3, 64, .3), (.6, 67, .3), (.9, 72, 1.1), (.9, 64, 1.1))], (0, bass(48, .6), .7), (.9, bass(36, 1.1), .8)), .6, .22), .75)
S["part"] = lambda: (mix((0, iron(1.2, .2, 24), .3), (.05, bell(1320, .5, .4), .5), (.13, bell(1976, .8, .4), .5)), .65)
S["wrong"] = lambda: (mix((0, wood(240, .14, 26, .9), .9), (.1, wood(200, .16, 24, .9), .8)), .55)
S["button"] = lambda: (mix((0, wood(640, .08, 50), .8), (0, crunch(.4), .3)), .5)
S["tick"] = lambda: (wood(1200, .07, 60, .3), .45)

def band_(slow):
    """The band at the corner. The stall: a swinging two-step in C minor, bass on the beat, guitar after it, brushes, accordion and clarinet taking turns. The alley: a slow waltz of the same tune, accordion almost alone."""
    global rng; rng = np.random.default_rng(6 if slow else 2); beat = 60 / (92 if slow else 152); per = 3 if slow else 4; bars = 16; total = int(R * beat * per * bars); out = np.zeros(total + R * 4)
    def at(bar_, b, x, g):
        if not slow and b % 1 == .5: b += .12      # (swing)
        i = max(0, int(((bar_ * per + b) * beat + rng.normal(0, .004)) * R)); out[i:i + len(x)] += x[:len(out) - i] * g * rng.uniform(.92, 1.06)
    Cm = (48, (60, 63, 67)); Fm = (41, (60, 65, 68)); G7 = (43, (59, 62, 65)); Ab = (44, (60, 63, 68)); Eb = (51, (58, 63, 67)); Bb = (46, (58, 62, 65)); chords = [Cm, Cm, Fm, Cm, Ab, Eb, G7, G7, Cm, Cm, Fm, Bb, Eb, Ab, G7, Cm]
    # (beat, note, length) of the tune, bar by bar.
    T4 = [[(0, 72, 1), (1, 75, .5), (1.5, 74, .5), (2, 72, 1), (3, 67, 1)], [(0, 72, .5), (.5, 74, .5), (1, 75, 1), (2, 79, 2)], [(0, 77, 1), (1, 80, .5), (1.5, 79, .5), (2, 77, 1), (3, 75, 1)], [(0, 74, .5), (.5, 75, .5), (1, 72, 2.6)], [(0, 72, 1), (1, 80, 1), (2, 79, .5), (2.5, 77, .5), (3, 75, 1)], [(0, 74, .5), (.5, 75, .5), (1, 79, 1.5), (2.5, 75, .5), (3, 70, 1)], [(0, 71, 1), (1, 74, .5), (1.5, 77, .5), (2, 79, 1), (3, 77, 1)], [(0, 74, 1), (1, 71, 1), (2, 67, 1.6)],
          [(0, 72, 1), (1, 75, .5), (1.5, 74, .5), (2, 72, 1), (3, 67, 1)], [(0, 72, .5), (.5, 74, .5), (1, 75, 1), (2, 84, 2)], [(0, 82, .5), (.5, 80, .5), (1, 77, 1), (2, 80, 1), (3, 77, 1)], [(0, 79, .5), (.5, 77, .5), (1, 74, 1), (2, 77, 1), (3, 74, 1)], [(0, 75, 1), (1, 79, .5), (1.5, 82, .5), (2, 79, 2)], [(0, 80, .5), (.5, 79, .5), (1, 75, 1), (2, 72, 1), (3, 75, 1)], [(0, 74, 1), (1, 77, .5), (1.5, 74, .5), (2, 71, 1), (3, 74, 1)], [(0, 72, 2.4)]]
    T3 = [[(0, 72, 2), (2, 75, 1)], [(0, 74, 1), (1, 72, 2)], [(0, 77, 2), (2, 80, 1)], [(0, 79, 1), (1, 75, 2)], [(0, 80, 1.5), (1.5, 79, .5), (2, 77, 1)], [(0, 75, 1), (1, 79, 2)], [(0, 77, 1), (1, 74, 1), (2, 71, 1)], [(0, 67, 2.8)], [(0, 72, 2), (2, 75, 1)], [(0, 74, 1), (1, 79, 2)], [(0, 80, 2), (2, 77, 1)], [(0, 77, 1), (1, 74, 2)], [(0, 75, 1.5), (1.5, 74, .5), (2, 75, 1)], [(0, 72, 1), (1, 68, 2)], [(0, 71, 1), (1, 74, 1), (2, 77, 1)], [(0, 72, 2.8)]]
    for b in range(bars):
        root, ch = chords[b]
        if slow:
            at(b, 0, bass(root, 1.2), .42); [at(b, q, chop(ch, .3), .16) for q in (1, 2)]; [at(b, 0, tone(n - 12 if n > 63 else n, beat * 2.9, soft=.5), .045) for n in ch]
            for q, n, d in T3[b]: at(b, q, tone(n, beat * d * .98), .15 if b < 8 else .10); (b >= 8) and at(b, q, tone(n, beat * d * .98, "clar"), .13)
            at(b, 1, sweep(beat * 1.6), .05)
        else:
            at(b, 0, bass(root), .62); at(b, 2, bass(root + 7 if root < 47 else root - 5), .52); b % 4 == 3 and at(b, 3, bass(root + (4 if root % 12 == 7 else 3), .3), .40); [at(b, q, chop(ch), .30) for q in (1, 3)]; at(b, 1.5, chop(ch, .09), .12)
            [at(b, q, brush(.15, 20), g) for q, g in ((1, .24), (3, .26), (.5, .06), (1.5, .11), (2.5, .06), (3.5, .12))]; at(b, 0, boom(110, 58, .2, 15), .34); at(b, 2, boom(105, 58, .2, 16), .26); [at(b, q, sweep(beat * .9), .05) for q in (0, 2)]
            lead = "box" if b // 4 % 2 == 0 else "clar"
            for q, n, d in T4[b]: at(b, q, tone(n, beat * d * .93, lead), .20 if lead == "box" else .24); b >= 8 and at(b, q, tone(n - (3 if n % 12 in (3, 7, 10) else 4), beat * d * .9, "clar" if lead == "box" else "box"), .07)
            if b % 8 == 7: [at(b, 2 + k * .5, wood(900 + 130 * k, .07, 50), .12) for k in range(4)]
    ir = low(noise(.5) * np.exp(-9 * t(.5)), 4200); ir /= np.sqrt((ir ** 2).sum()); out = out + fftconvolve(out, ir)[:len(out)] * (.24 if slow else .12); loop = out[:total].copy(); tail = out[total:]; m = min(len(tail), len(loop)); loop[:m] += tail[:m]; return loop
S["alley"] = lambda: (band_(True), .6, True, 3)
S["stall"] = lambda: (band_(False), .62, True, 3)

if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    for name in sys.argv[1:] or S: x, peak, *more = S[name](); save(name, x, peak, *more)
