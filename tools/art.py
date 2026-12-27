"""Turns the pictures in art/ into the game's resources.

python tools/art.py [--preview sheet.png]
Each picture was drawn on one plain colour: that colour is taken away (see-through), the picture is cut to the thing itself and made small.
The title's two pictures (upright, and for a screen on its side) are kept whole; only the snow that was drawn in their skies is taken out, as the game lets its own fall there.
"""
import sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageFilter

ROOT = Path(__file__).resolve().parent.parent; ART = ROOT / "art"; RES = ROOT / "app/src/main/res/drawable-nodpi"
RES.mkdir(parents=True, exist_ok=True)

def cut(name, longest, square=False):
    """The thing of a picture without the plain colour around it: see-through where the colour is the ground's, with the ground's tint taken out of the soft edge."""
    rgb = np.asarray(Image.open(ART / f"{name}.png").convert("RGB")).astype(np.float32)
    edge = np.concatenate([rgb[:12].reshape(-1, 3), rgb[-12:].reshape(-1, 3), rgb[:, :12].reshape(-1, 3), rgb[:, -12:].reshape(-1, 3)]); ground = np.median(edge, axis=0)
    far = np.sqrt(((rgb - ground) ** 2).sum(axis=2)); a = np.clip((far - 18) / 30, 0, 1); a = a * a * (3 - 2 * a)
    clear = np.clip((rgb - (1 - a[..., None]) * ground) / np.maximum(a[..., None], .05), 0, 255)
    ys, xs = np.where(a > .04); x0, x1, y0, y1 = xs.min(), xs.max() + 1, ys.min(), ys.max() + 1
    if square:  # a round thing keeps its middle in the middle
        half = max(x1 - x0, y1 - y0) // 2 + 4; cx, cy = (x0 + x1) // 2, (y0 + y1) // 2; x0, x1, y0, y1 = cx - half, cx + half, cy - half, cy + half
    im = Image.fromarray(np.dstack([clear, a * 255]).astype(np.uint8), "RGBA").crop((int(x0), int(y0), int(x1), int(y1)))
    scale = longest / max(im.size); im = im.resize((round(im.width * scale), round(im.height * scale)), Image.LANCZOS)
    out = RES / f"{name.replace('-', '_')}.webp"; im.save(out, "WEBP", quality=90, method=6)
    print(f"{name}: ground #{int(ground[0]):02X}{int(ground[1]):02X}{int(ground[2]):02X}, {im.size}, {out.stat().st_size // 1024} KB"); return im

def street(name, sky, quality):
    """A picture of the title. `sky` is where there is nothing but sky, as boxes (left, top, right, foot): what is brighter there than all that lies around it is a flake, and is filled with what lies around it."""
    im = Image.open(ART / f"{name}.png").convert("RGB"); a = np.asarray(im).astype(np.float32).copy(); flakes = 0
    for box in sky:
        x0, y0, x1, y1 = box; part = im.crop(box); calm = np.asarray(part.filter(ImageFilter.MedianFilter(41))).astype(np.float32); here = a[y0:y1, x0:x1]
        bright = Image.fromarray((((here - calm).mean(axis=2) > 5) * 255).astype(np.uint8)).filter(ImageFilter.MaxFilter(9)).filter(ImageFilter.GaussianBlur(2)); k = np.asarray(bright).astype(np.float32)[..., None] / 255
        here[:] = here * (1 - k) + (calm + np.random.default_rng(1).normal(0, 1.1, calm.shape)) * k; flakes += int((k > .5).sum())
    out = RES / f"{name.replace('-', '_')}.webp"; Image.fromarray(a.clip(0, 255).astype(np.uint8)).save(out, "WEBP", quality=quality, method=6); print(f"{name}: {im.size}, {flakes} points of snow taken out, {out.stat().st_size // 1024} KB")

street("title", [(0, 0, 1024, 238), (110, 238, 380, 322), (625, 238, 930, 300), (840, 296, 930, 340)], 84)
street("title-wide", [(180, 0, 1300, 78), (210, 78, 1180, 122), (0, 0, 98, 38)], 84)
made = [cut("bread", 360), cut("mold", 460), cut("bag", 260), cut("guest-1", 260), cut("guest-2", 260), cut("guest-3", 260)]
if "--preview" in sys.argv:
    # Laid on the app's ground and on a light one, to see the cut edges.
    sheet = Image.new("RGB", (1500, 1000), "#2B3442"); sheet.paste(Image.new("RGB", (1500, 500), "#F1DFC4"), (0, 500))
    for top in (15, 515):
        x = 15
        for im in made: sheet.paste(im, (x, top), im); x += im.width + 12
    sheet.save(sys.argv[sys.argv.index("--preview") + 1])
