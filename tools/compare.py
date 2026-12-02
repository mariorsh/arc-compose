"""Builds side-by-side comparison sheets: web original (left) vs Compose port (right), plus a per-pixel diff score."""
import sys, os
from PIL import Image, ImageChops, ImageDraw

web, compose, out = sys.argv[1], sys.argv[2], sys.argv[3]
os.makedirs(out, exist_ok=True)
FRAMES = [0, 40, 80, 120, 160, 200, 240, 320, 400, 560]
SCENES = ["segmented", "switch", "switch-press", "button-morph", "button-press", "button-loading"]

def score(a, b):
    d = ImageChops.difference(a.convert("RGB"), b.convert("RGB")).convert("L")
    hist = d.histogram()
    total = sum(hist)
    return sum(i * n for i, n in enumerate(hist)) / total / 255 * 100, sum(n for i, n in enumerate(hist) if i > 32) / total * 100

def sheet(pairs, path, label_w=0):
    w = max(a.width for a, _ in pairs); h = sum(max(a.height, b.height) for a, b in pairs) + 4 * len(pairs)
    s = Image.new("RGB", (w * 2 + 12, h), (255, 0, 255)); y = 0
    for a, b in pairs:
        s.paste(a.convert("RGB"), (0, y)); s.paste(b.convert("RGB"), (w + 12, y)); y += max(a.height, b.height) + 4
    s.save(path)

for theme in ["light", "dark"]:
    a = Image.open(f"{web}/gallery-{theme}.png"); b = Image.open(f"{compose}/gallery-{theme}.png")
    sheet([(a, b)], f"{out}/gallery-{theme}.png")
    print(f"gallery-{theme}: mean diff {score(a, b)[0]:.2f}%  pixels >12% off: {score(a, b)[1]:.2f}%")
    for name in SCENES:
        if not os.path.exists(f"{compose}/{name}-{theme}.png"):
            continue
        strip = Image.open(f"{compose}/{name}-{theme}.png"); fh = (strip.height - 2 * (len(FRAMES) - 1)) // len(FRAMES)
        pairs = []; scores = []
        for i, f in enumerate(FRAMES):
            wf = Image.open(f"{web}/{name}-{theme}-{f:03d}.png")
            cf = strip.crop((0, i * (fh + 2), strip.width, i * (fh + 2) + fh))
            pairs.append((wf, cf)); scores.append(score(wf, cf)[0])
        sheet(pairs, f"{out}/{name}-{theme}.png")
        print(f"{name}-{theme}: mean diff per frame " + " ".join(f"{s:.2f}" for s in scores))
