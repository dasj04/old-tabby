#!/usr/bin/env python3
"""Regenerates the bundled fonts and icons from their open-source npm packages.

You only need this if you want to change the icon set or the font weights:

    npm i @fontsource-variable/inter lucide-static
    pip install fonttools brotli
    python3 tools/make_assets.py path/to/node_modules
"""
import json, os, re, sys
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
NM = sys.argv[1]
RES = os.path.join(ROOT, "launcher/src/main/res/drawable")
FONTS = os.path.join(ROOT, "launcher/src/main/assets/fonts")

# ---- fonts: static cuts, because Android 5 cannot use variable fonts -------
CUTS = {
    "OldTabby-Text.ttf": (14, 450),
    "OldTabby-TextStrong.ttf": (14, 600),
    "OldTabby-Display.ttf": (32, 600),
    "OldTabby-DisplayLight.ttf": (32, 300),
}
src = os.path.join(NM, "@fontsource-variable/inter/files/inter-latin-opsz-normal.woff2")
for name, (opsz, wght) in CUTS.items():
    f = TTFont(src)
    f.flavor = None
    f = instantiateVariableFont(f, {"opsz": opsz, "wght": wght})
    fam = name[:-4]
    for rec in f["name"].names:
        if rec.nameID in (1, 4, 16):
            rec.string = "Inter " + fam.split("-")[1]
        if rec.nameID == 6:
            rec.string = "Inter-" + fam.split("-")[1]
    f.save(os.path.join(FONTS, name))
    print(name, os.path.getsize(os.path.join(FONTS, name)))

# ---- icons: Lucide outlines -> VectorDrawable paths that API 21 can parse --
ICONS = {
    "plus": "plus", "minus": "minus", "x": "x", "play": "play",
    "pause": "pause", "skip_back": "skip-back", "skip_forward": "skip-forward",
    "chevron_left": "chevron-left", "chevron_right": "chevron-right",
    "chevrons_left": "chevrons-left", "chevrons_right": "chevrons-right",
    "settings": "settings", "grid": "layout-grid",
    "trash": "trash", "resize": "maximize-2", "edit": "sliders-horizontal",
    "clock": "clock", "calendar": "calendar", "hourglass": "hourglass", "timer": "timer",
    "stopwatch": "watch", "list": "list-checks", "droplet": "droplet", "music": "disc-3",
    "image": "image", "info": "info", "home": "house", "flag": "flag", "reset": "rotate-ccw",
    "bluetooth": "bluetooth", "smartphone": "smartphone", "map_pin": "map-pin",
    "w_sun": "sun", "w_moon": "moon", "w_cloud_sun": "cloud-sun", "w_cloud_moon": "cloud-moon",
    "w_cloud": "cloud", "w_fog": "cloud-fog", "w_drizzle": "cloud-drizzle", "w_rain": "cloud-rain",
    "w_snow": "cloud-snow", "w_storm": "cloud-lightning", "dock": "panel-left", "bell": "bell",
}
FILLED = {"play", "pause", "skip_back", "skip_forward", "droplet"}
ARGN = dict(M=2, L=2, H=1, V=1, C=6, S=4, Q=4, T=2, A=7, Z=0)
NUM = re.compile(r"[-+]?(?:\d+\.\d*|\.\d+|\d+)(?:e[-+]?\d+)?")

def fmt(x):
    s = ("%.3f" % x).rstrip("0").rstrip(".")
    return "0" if s in ("-0", "") else s

def norm(d):
    """Android 5's path parser chokes on packed arc flags; write every number out."""
    out = []
    for cmd, body in re.findall(r"([MmLlHhVvCcSsQqTtAaZz])([^MmLlHhVvCcSsQqTtAaZz]*)", d):
        n = ARGN[cmd.upper()]
        if n == 0:
            out.append(cmd); continue
        vals, i, k = [], 0, 0
        while i < len(body):
            if body[i] in " ,\t\n": i += 1; continue
            if cmd in "Aa" and k % 7 in (3, 4):
                vals.append(float(body[i])); i += 1
            else:
                m = NUM.match(body, i); vals.append(float(m.group())); i = m.end()
            k += 1
        for j in range(0, len(vals), n):
            c = cmd
            if j and cmd == "M": c = "L"
            if j and cmd == "m": c = "l"
            out.append(c + " ".join(fmt(v) for v in vals[j:j + n]))
    return "".join(out)

def shape(tag, a):
    g = lambda k, dflt=0: float(a.get(k, dflt))
    if tag == "path": return a["d"]
    if tag == "line": return "M%s %sL%s %s" % (a["x1"], a["y1"], a["x2"], a["y2"])
    if tag in ("polyline", "polygon"):
        return "M" + " ".join(a["points"].replace(",", " ").split()) + ("Z" if tag == "polygon" else "")
    if tag == "circle":
        x, y, r = g("cx"), g("cy"), g("r")
        return f"M{x-r} {y}A{r} {r} 0 1 1 {x+r} {y}A{r} {r} 0 1 1 {x-r} {y}Z"
    if tag == "rect":
        x, y, w, h = g("x"), g("y"), g("width"), g("height"); r = g("rx", a.get("ry", 0))
        if not r: return f"M{x} {y}H{x+w}V{y+h}H{x}Z"
        return (f"M{x+r} {y}H{x+w-r}A{r} {r} 0 0 1 {x+w} {y+r}V{y+h-r}A{r} {r} 0 0 1 {x+w-r} {y+h}"
                f"H{x+r}A{r} {r} 0 0 1 {x} {y+h-r}V{y+r}A{r} {r} 0 0 1 {x+r} {y}Z")
    raise ValueError(tag)

nodes = json.load(open(os.path.join(NM, "lucide-static/icon-nodes.json")))
for out, name in ICONS.items():
    paths = [norm(shape(t, a)) for t, a in nodes[name]]
    fill = ' android:fillColor="#FFFFFFFF"' if out in FILLED else ""
    body = "\n".join(
        f'    <path android:pathData="{p}" android:strokeColor="#FFFFFFFF" android:strokeWidth="2"'
        f' android:strokeLineCap="round" android:strokeLineJoin="round"{fill} />' for p in paths)
    open(os.path.join(RES, f"ic_{out}.xml"), "w").write(
        '<?xml version="1.0" encoding="utf-8"?>\n<!-- Lucide "%s" (ISC licence), see licenses/ -->\n'
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n    android:width="24dp" '
        'android:height="24dp"\n    android:viewportWidth="24" android:viewportHeight="24">\n%s\n</vector>\n' % (name, body))
print(len(ICONS), "icons")
