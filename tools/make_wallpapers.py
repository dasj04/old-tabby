#!/usr/bin/env python3
"""Draws the built-in wallpapers and app icons from scratch, so nothing here needs a licence.

    pip install numpy pillow
    python3 tools/make_wallpapers.py
"""
import os
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "launcher/src/main/assets/wallpapers")
W, H, S = 1024, 600, 2

def rgb(h): return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], float)
def ramp(t, stops):
    t = np.clip(t, 0, 1)[..., None] * (len(stops) - 1)
    i = np.minimum(t.astype(int), len(stops) - 2)
    c = np.stack([rgb(s) for s in stops])
    f = t - i
    f = f * f * (3 - 2 * f)
    return c[i[..., 0]] * (1 - f) + c[i[..., 0] + 1] * f

def folds(seed, sky, layers, tilt=.25):
    """Overlapping silk-like folds: each has a lit crest that fades into its own shadow."""
    r = np.random.default_rng(seed)
    y, x = np.mgrid[0:H * S, 0:W * S].astype(float)
    x, y = x / (W * S), y / (H * S)
    img = ramp(y * .8 + x * .2, sky)
    n = len(layers)
    for k, cols in enumerate(layers):
        base = .16 + .80 * k / n + r.uniform(-.03, .03)
        a, b, c = r.uniform(.07, .13), r.uniform(.02, .05), r.uniform(0, 6.28)
        crest = base + tilt * (.5 - x) + a * np.sin(x * r.uniform(3.2, 5.2) + c) + b * np.sin(x * r.uniform(7, 10) + c * 1.7)
        d = y - crest
        edge = np.clip(d * H * S / 1.6 + .5, 0, 1)[..., None]
        shade = np.exp(-np.clip(-d, 0, None) * 16) * .34            # shadow cast on the layer behind
        img = img * (1 - (shade[..., None] * (1 - edge)))
        body = ramp(np.clip(d * 1.9 + .25 * (x - .5) * (1 if k % 2 else -1), 0, 1), cols)
        glow = np.exp(-np.clip(d, 0, None) * 26)[..., None] * 46     # light catching the crest
        img = img * (1 - edge) + np.clip(body + glow, 0, 255) * edge
    img = np.clip(img + r.normal(0, 1.1, img.shape[:2])[..., None], 0, 255)   # hides banding
    return Image.fromarray(img.astype("uint8")).resize((W, H), Image.LANCZOS)

PAPERS = {
    "dusk": (4, ["1B1F4B", "4B3A86", "C5688E"], [["8A4FA8", "4C3391"], ["E0708A", "8E3F8C"], ["FF9A6B", "C24D77"], ["5A3FA0", "231F57"]]),
    "lagoon": (11, ["06283D", "0B5C73", "3FB6A8"], [["2CA6A4", "0C5F78"], ["67D3B5", "15808A"], ["1B7FA6", "0A3C63"], ["0E4F78", "061F3A"]]),
    "ember": (23, ["2A0F1E", "7A1F33", "E0643C"], [["B73A3F", "5E1830"], ["F0843F", "A32F3B"], ["FFC062", "D65A36"], ["6E1E3A", "240C1E"]]),
    "aurora": (37, ["071126", "123A4E", "2F8F77"], [["2DA58A", "124A63"], ["79DDA0", "1F7F80"], ["5A6FD8", "27347E"], ["1B2A66", "081230"]]),
    "orchid": (52, ["2B1238", "7C2F78", "F08FB0"], [["C65AA0", "6A2A7C"], ["FFB0B8", "C4588F"], ["9A6BE0", "4A2F99"], ["3C2272", "180F38"]]),
    "graphite": (66, ["15171C", "2B2F38", "5B6270"], [["4A505D", "23262E"], ["7B8493", "3A3F4A"], ["565D6B", "1F2229"], ["2A2D35", "0E0F13"]]),
}

def icon(size, link):
    """A tabby's face on a pane of glass; the phone app's version adds a signal arc."""
    k = 4; n = size * k
    y, x = np.mgrid[0:n, 0:n] / n
    bg = ramp(x * .45 + y * .55, ["4B3A9A", "B4508C", "FF9A6B"] if not link else ["0B4F78", "2CA6A4", "79DDA0"])
    im = Image.fromarray(bg.astype("uint8")).convert("RGBA")
    p = lambda *pts: [(a * n, b * n) for a, b in pts]
    pane = Image.new("RGBA", (n, n)); d = ImageDraw.Draw(pane)
    d.polygon(p((.24, .50), (.255, .20), (.45, .335)), fill=(255, 255, 255, 235))
    d.polygon(p((.76, .50), (.745, .20), (.55, .335)), fill=(255, 255, 255, 235))
    d.ellipse([.215 * n, .30 * n, .785 * n, .80 * n], fill=(255, 255, 255, 235))
    ink = (43, 36, 84, 255) if not link else (8, 52, 80, 255)
    for dx, h in ((-.075, .085), (0, .115), (.075, .085)):
        d.rounded_rectangle([(.5 + dx - .017) * n, .335 * n, (.5 + dx + .017) * n, (.335 + h) * n], .017 * n, fill=(255, 160, 70, 255))
    for cx in (.385, .615):
        d.ellipse([(cx - .035) * n, .50 * n, (cx + .035) * n, .585 * n], fill=ink)
    d.polygon(p((.468, .625), (.532, .625), (.5, .66)), fill=ink)
    for s in (-1, 1):
        d.arc([(.5 + s * .045 - .045) * n, .635 * n, (.5 + s * .045 + .045) * n, .705 * n], 0, 180, fill=ink, width=int(.014 * n))
        for yy in (.62, .67):
            d.line(p((.5 + s * .17, yy), (.5 + s * .245, yy - .012 + (yy - .62) * .6)), fill=ink, width=int(.011 * n))
    if link:
        for q in (.10, .155):
            d.arc([(.80 - q) * n, (.20 - q) * n, (.80 + q) * n, (.20 + q) * n], 270, 360, fill=(255, 255, 255, 255), width=int(.03 * n))
        d.ellipse([.775 * n, .175 * n, .825 * n, .225 * n], fill=(255, 255, 255, 255))
    sh = pane.getchannel("A").filter(ImageFilter.GaussianBlur(n * .02)).point(lambda v: v * .3)
    im.paste((0, 0, 0, 255), (0, int(n * .015)), sh)
    im.alpha_composite(pane)
    mask = Image.new("L", (n, n)); ImageDraw.Draw(mask).rounded_rectangle([n * .03, n * .03, n * .97, n * .97], n * .24, fill=255)
    out = Image.new("RGBA", (n, n)); out.paste(im, mask=mask)
    ring = Image.new("RGBA", (n, n)); ImageDraw.Draw(ring).rounded_rectangle([n * .035, n * .035, n * .965, n * .965], n * .235, outline=(255, 255, 255, 120), width=int(n * .012))
    out.alpha_composite(ring)
    return out.resize((size, size), Image.LANCZOS)

if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    for name, (seed, sky, layers) in PAPERS.items():
        folds(seed, sky, layers).save(os.path.join(OUT, name + ".jpg"), quality=90)
    icon(192, False).save(os.path.join(ROOT, "launcher/src/main/res/drawable-nodpi/ic_launcher.png"), optimize=True)
    icon(192, True).save(os.path.join(ROOT, "companion/src/main/res/drawable-nodpi/ic_launcher.png"), optimize=True)
