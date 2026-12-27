"""Turns the drawn pictures in art/new/ into the game's pictures in assets/gfx/.

python tools/art.py [--sheet preview.jpg] [--stand-in]
Things are drawn on flat magenta: that is taken away, with its tint in the soft edges. A sheet holds six things in 3 columns and 2 rows; each is cut to itself.
--stand-in: plain shapes take the place of drawings that do not exist yet, to try the game out (never for a release: bundleRelease stops at the mark it leaves, assets/gfx/stand-in.txt).
"""
import sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFont
from scipy.ndimage import binary_dilation, gaussian_filter, label
ROOT = Path(__file__).resolve().parent.parent; ART = ROOT / "art/new"; OUT = ROOT / "assets/gfx"; OUT.mkdir(parents=True, exist_ok=True); made = []; missing = []

def clear(name):
    rgb = np.asarray(Image.open(ART / f"{name}.png").convert("RGB")).astype(np.float32); ground = np.median(rgb[:6].reshape(-1, 3), axis=0)
    # How magenta a place is: red and blue both well over green.
    pink = np.clip((np.minimum(rgb[..., 0], rgb[..., 2]) - rgb[..., 1]) / max(1.0, min(ground[0], ground[2]) - ground[1]), 0, 1); a = 1 - np.clip((pink - .3) / .5, 0, 1)
    out = np.clip((rgb - (1 - a[..., None]) * ground) / np.maximum(a[..., None], .08), 0, 255)
    edge = binary_dilation(a < .98, iterations=2); spill = np.maximum(0, np.minimum(out[..., 0], out[..., 2]) - out[..., 1]) * edge; out[..., 0] -= spill * .8; out[..., 2] -= spill
    # Steam and smoke: soft over a wide place, where the ground shines through; there nothing stays magenta.
    airy = np.clip(gaussian_filter(((a > .02) & (a < .98)).astype(np.float32), 11) * 7 - .9, 0, 1); spill = np.maximum(0, np.minimum(out[..., 0], out[..., 2]) - out[..., 1]) * airy; out[..., 0] -= spill; out[..., 2] -= spill; out[..., 0] -= np.maximum(0, out[..., 0] - out[..., 1]) * airy * binary_dilation(a < .98, iterations=2)
    a[a < .05] = 0; return np.dstack([out, a * 255]).astype(np.uint8)
def save(im, name): im.save(OUT / f"{name}.png", optimize=True); made.append((name, im.size, (OUT / f"{name}.png").stat().st_size // 1024))
def cells(sheet):
    px = clear(sheet); h, w = px.shape[:2]; solid = px[..., 3] > 40; marks, n = label(solid); sizes = np.bincount(marks.ravel()); ys, xs = np.indices(solid.shape); cut = []
    middle = {k: (xs[marks == k].mean(), ys[marks == k].mean()) for k in range(1, n + 1) if sizes[k] > 60}
    for k in range(6):
        mine = [m for m, (x, y) in middle.items() if int(x * 3 / w) == k % 3 and int(y * 2 / h) == k // 3]; keep = np.isin(marks, mine); q = px.copy(); q[~keep] = 0; yy, xx = np.where(keep)
        cut.append(Image.fromarray(q, "RGBA").crop((int(xx.min()) - 1, int(yy.min()) - 1, int(xx.max()) + 2, int(yy.max()) + 2)))
    return cut
def six(sheet, names, longest, same=False, square=False):
    """The six things of a sheet: all made smaller by one measure (`same`: poses of one figure), or each to its longest side."""
    cut = cells(sheet); one = longest / max(c.height if same else max(c.size) for c in cut)
    for c, name in zip(cut, names):
        if square: q = Image.new("RGBA", (max(c.size),) * 2, (0, 0, 0, 0)); q.paste(c, ((q.width - c.width) // 2, (q.height - c.height) // 2)); c = q      # stones: round, and in the middle
        f = one if same else longest / max(c.size); save(c.resize((max(1, round(c.width * f)), max(1, round(c.height * f))), Image.LANCZOS), name)


INK = [(184, 64, 42), (217, 154, 43), (63, 125, 90), (47, 92, 134), (122, 82, 48), (239, 228, 204)]
def plain(name, w, h, k, word="", round_=.2, nose=False):
    """A stand-in: a rounded shape with a word on it (`nose`: a window at its front, so that one sees where it looks)."""
    im = Image.new("RGBA", (w, h), (0, 0, 0, 0)); d = ImageDraw.Draw(im); d.rounded_rectangle((3, 3, w - 4, h - 4), min(w, h) * round_, fill=INK[k % 6])
    if nose: d.rounded_rectangle((w * .16, h * .10, w * .84, h * .30), 6, fill=(200, 222, 232))
    if word: d.text((w / 2, h / 2), word, (251, 247, 236) if k % 6 != 5 else (35, 52, 67), ImageFont.truetype(str(ROOT / "assets/fonts/title.ttf"), max(14, min(w, h) // 2)), anchor="mm")
    save(im, name)
def have(n): e = (ART / f"{n}.png").exists(); (None if e else missing.append(n)); return e

G = [f"guest{k}" for k in range(6)]
SHEETS = [("guests1", G, 520, True), ("guests1h", [g + "h" for g in G], 520, True), ("guests1a", [g + "a" for g in G], 520, True), ("guests2", ["guest6", "guest6h", "guest6a", "guest7", "guest7h", "guest7a"], 470, False), ("fish", [f"fish{k}" for k in range(6)], 420, False),
          ("stall", ["mould", "hook", "kettle", "tray", "bag", "coin"], 460, False), ("fillings", ["fill0", "fill1", "fill2", "fill3", "flame", "clock"], 220, False), ("knacks1", [f"knack{k}" for k in range(6)], 260, False), ("knacks2", [f"knack{k}" for k in range(6, 12)], 260, False), ("gear", ["gear0", "gear1", "gear2", "gear3", "gear4", "board"], 260, False), ("carts", [f"cart{k}" for k in range(6)], 420, False)]
for sheet, names, size, same in SHEETS:
    if have(sheet): six(sheet, names, size, same)
if have("key-a"): save(Image.open(ART / "key-a.png").convert("RGB"), "title")
for k in range(4):
    if have(f"land{k}"): save(Image.open(ART / f"land{k}.png").convert("RGB").resize((900, 1350), Image.LANCZOS), f"land{k}")
mark = OUT / "stand-in.txt"; mark.unlink(missing_ok=True)
if missing: print("not drawn yet:", ", ".join(missing))
if missing and "--stand-in" in sys.argv:
    def flat(name, w, h, a, b, edge=None):
        g = np.linspace(0, 1, h)[:, None, None]; p = np.broadcast_to(np.array(a) * (1 - g) + np.array(b) * g, (h, w, 3)).copy()
        if edge: y, x = np.mgrid[0:h, 0:w]; t = ((x - w / 2) / (w * .72)) ** 2 + ((y - h * 1.02) / (h * .58)) ** 2 < 1; p[t] = edge
        Image.fromarray(p.astype(np.uint8), "RGB").save(OUT / f"{name}.png")
    if "key-a" in missing: flat("title", 1024, 1536, (30, 24, 40), (120, 60, 34))
    for k, c in enumerate(((44, 60, 99), (70, 60, 90), (36, 52, 70), (80, 44, 60))):
        if f"land{k}" in missing: flat(f"land{k}", 600, 900, c, (23, 19, 26))
    FISH = [(244, 226, 190), (238, 200, 120), (226, 142, 50), (120, 62, 30), (34, 28, 30), (226, 142, 50)]
    for sheet, names, size, same in SHEETS:
        if sheet not in missing: continue
        for k, n in enumerate(names):
            if n.startswith("fish") or n == "mould":
                im = Image.new("RGBA", (420, 244), (0, 0, 0, 0)); d = ImageDraw.Draw(im); c = FISH[k] if n != "mould" else (12, 10, 14)
                if n == "mould": d.rounded_rectangle((0, 0, 419, 243), 24, fill=(46, 42, 50))
                d.ellipse((30, 40, 330, 204), fill=c); d.polygon([(300, 122), (400, 50), (400, 194)], fill=c); d.ellipse((74, 96, 92, 114), fill=(20, 16, 20)) if n != "mould" else None; save(im, n)
            elif n == "tray": plain(n, 460, 96, 5)
            else: plain(n, *((400, 520) if n.startswith("guest") else (size, size)), k, n.strip("abcdefghijklmnopqrstuvwxyz") + {"h": "^", "a": "!"}.get(n[-1] if n.startswith("guest") else "", ""), .3)
    mark.write_text("Some pictures are stand-ins: " + ", ".join(missing) + "\n", newline="\n")
if missing and "--stand-in" not in sys.argv: mark.write_text("Not drawn yet: " + ", ".join(missing) + "\n", newline="\n"); print("NOT DRAWN YET: " + ", ".join(missing))
print("\n".join(f"{n} {s} {k} KB" for n, s, k in made if "--stand-in" not in sys.argv))
if "--sheet" in sys.argv:
    W = 1600; board = Image.new("RGB", (W, 2400), (120, 120, 110)); x = y = row = 0
    for n in dict.fromkeys(m[0] for m in made):
        im = Image.open(OUT / f"{n}.png").convert("RGBA"); im.thumbnail((190, 190))
        if x + im.width > W: x = 0; y += row; row = 0
        board.paste(im, (x, y), im); x += im.width + 8; row = max(row, im.height + 8)
    board.crop((0, 0, W, y + row)).save(sys.argv[sys.argv.index("--sheet") + 1], quality=88)
