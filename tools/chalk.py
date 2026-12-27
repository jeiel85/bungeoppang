"""Draws everything that is not drawn by hand, in soft pastel on black paper: the plates of the buttons (nearly white, coloured in the game), the dark board at the top, and the name of the game, baked golden.
Everything is worked out: strokes of a crayon laid beside one another, broken by the tooth of the paper.

python tools/chalk.py [plates|logo]
"""
import sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFont
from scipy.ndimage import binary_dilation, distance_transform_edt, gaussian_filter, map_coordinates
ROOT = Path(__file__).resolve().parent.parent; OUT = ROOT / "assets/gfx"; OUT.mkdir(parents=True, exist_ok=True); rng = np.random.default_rng(5)

def noise(h, w, s): a = gaussian_filter(rng.standard_normal((h, w)), s, mode="wrap"); return a / a.std()
def tooth(h, w): """The grain of rough paper: small hills that catch the crayon.""" ; return noise(h, w, 1.05) * .75 + noise(h, w, 2.3) * .45
def strokes(h, w, turn=18, wide=15, uneven=1.0):
    """How hard the crayon was pressed: long strokes side by side, each a little lighter or darker, bending."""
    y, x = np.mgrid[0:h, 0:w].astype(float); a = np.deg2rad(turn); v = -x * np.sin(a) + y * np.cos(a) + noise(h, w, 38) * 5; u = x * np.cos(a) + y * np.sin(a); k = np.floor(v / wide).astype(int); k -= k.min(); tone = rng.normal(0, 1, k.max() + 1)[k]; edge = np.abs((v / wide) % 1 - .5) * 2
    return tone * .5 * uneven + (1 - edge ** 3) * .7 + np.sin(u / 60 + tone * 5) * .22
def rounded(w, h, r): im = Image.new("L", (w * 2, h * 2), 0); ImageDraw.Draw(im).rounded_rectangle((0, 0, w * 2 - 1, h * 2 - 1), r * 2, fill=255); return np.asarray(im.resize((w, h), Image.LANCZOS)) / 255
def save(rgb, a, name): Image.fromarray(np.dstack([rgb.clip(0, 255), np.clip(a, 0, 1) * 255]).astype(np.uint8), "RGBA").save(OUT / f"{name}.png", optimize=True); print(name, (OUT / f"{name}.png").stat().st_size // 1024, "KB")

def plate(name, w, h, r):
    """A field rubbed full with the finger, crayon strokes on it, its edge broken by the paper. White: the game colours it."""
    y, x = np.mgrid[0:h, 0:w].astype(float); m = rounded(w - 16, h - 16, r); a = np.zeros((h, w)); a[8:-8, 8:-8] = m; a = map_coordinates(a, [y + noise(h, w, 16) * 1.8, x + noise(h, w, 16) * 1.8], order=1); d = distance_transform_edt(a > .5); t = tooth(h, w); s = strokes(h, w)
    edge = np.clip((d - 2 + t * 1.7) / 1.8, 0, 1) * (d > 0); rim = np.exp(-((d - 7) / 3.2) ** 2); tone = 235 + s * 4.5 + t * 5 + rim * (12 + t * 8) + (1 - y / h) * 14 - 8; save(np.repeat(tone[..., None], 3, 2), edge, name)
def beam():
    w, h = 1080, 260; y = np.mgrid[0:h, 0:w][0]; t = tooth(h, w); s = strokes(h, w, 3, 20); d = h - y + noise(h, w, 30)[-1] * 1.6; rim = np.exp(-((d - 12) / 5) ** 2); save(np.repeat((226 + s * 11 + t * 6 + rim * 18)[..., None], 3, 2), np.clip((d - 3 + t * 3) / 3, 0, 1), "band")
def logo():
    """The name as if it came out of the iron: golden crust with ridges, brown where it lay longer, a crisp seam round it, light from the bulb above."""
    w, h = 1500, 760; im = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    for ch, cx, cy, turn, size in (("붕", 300, 392, 6, 500), ("어", 770, 356, -3, 490), ("빵", 1210, 402, 5, 500)):
        n = 660; font = ImageFont.truetype(str(ROOT / "assets/fonts/title.ttf"), size); q = Image.new("L", (n, n), 0); b = font.getbbox(ch); ImageDraw.Draw(q).text(((n - b[0] - b[2]) / 2, (n - b[1] - b[3]) / 2), ch, 255, font); y, x = np.mgrid[0:n, 0:n].astype(float); a = map_coordinates(np.asarray(q).astype(float) / 255, [y + noise(n, n, 20) * 3, x + noise(n, n, 20) * 3], order=1); core = a > .5; m = binary_dilation(core, iterations=16); d = distance_transform_edt(m); inner = distance_transform_edt(core)
        # Height: a flat crisp seam, then the puffed letter with a scale pattern pressed into it.
        sx = (x + (np.floor(y / 34) % 2) * 22) % 44 - 22; sy = y % 34; scale = np.exp(-((np.hypot(sx, sy * 1.1) - 23) / 2.6) ** 2) * np.clip((inner - 9) / 7, 0, 1); height = np.minimum(d, 5) * .8 + np.sqrt(np.minimum(inner, 30) * 30) * .78 - scale * 3.6 + noise(n, n, 3) * .4; gy, gx = np.gradient(gaussian_filter(height, 1.5)); light = np.clip(gx * .55 + gy * .95, -1.2, 1.2)
        t = tooth(n, n); s = strokes(n, n, 24, 13); brown = np.clip(.42 + noise(n, n, 42) * .28 + (y / n - .5) * .55 + s * .10 - light * .30, 0, 1)[..., None]; gold = np.array([255, 190, 78.]); crust = np.array([176, 88, 34.]); rgb = gold * (1 - brown) + crust * brown; seam = np.clip(1 - inner / 3, 0, 1)[..., None]; rgb = rgb * (1 - seam) + (np.array([222, 140, 58.]) + s[..., None] * 16) * seam
        rgb = rgb * (1 + .48 * np.minimum(light, 0))[..., None] + np.maximum(light, 0)[..., None] * np.array([110, 92, 58.]) + (t * 9)[..., None]; spark = np.clip((light - .55) * 3 + t * .35, 0, 1)[..., None]; rgb = rgb * (1 - spark * .75) + np.array([255, 240, 205.]) * spark * .75; rgb *= np.clip(.62 + d / 7, 0, 1)[..., None]
        al = np.clip((d - .8 + t * 1.3) / 1.6, 0, 1) * (d > 0); piece = Image.fromarray(np.dstack([rgb.clip(0, 255), al * 255]).astype(np.uint8), "RGBA").rotate(turn, Image.BICUBIC)
        glow = Image.fromarray(np.dstack([np.zeros((n, n, 3)) + [12, 8, 12], np.clip(gaussian_filter(np.asarray(piece.split()[3]).astype(float), 11) * .85, 0, 255)]).astype(np.uint8), "RGBA"); im.alpha_composite(glow, (max(0, cx - n // 2 + 8), max(0, cy - n // 2 + 20))); im.alpha_composite(piece, (max(0, cx - n // 2), max(0, cy - n // 2)))
    im = im.crop(im.getbbox()); im.thumbnail((1200, 640), Image.LANCZOS); im.save(OUT / "logo.png", optimize=True); print("logo", im.size, (OUT / "logo.png").stat().st_size // 1024, "KB")

if __name__ == "__main__":
    only = sys.argv[1:]
    if not only or "plates" in only: plate("bar", 640, 150, 26); plate("slab", 640, 800, 40); beam()
    if not only or "logo" in only: logo()
