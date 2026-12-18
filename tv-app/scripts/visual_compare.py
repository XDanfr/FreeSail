#!/usr/bin/env python3
"""Compares two folders made by visual_capture.sh. Needs Pillow (pip install pillow).

    python3 tv-app/scripts/visual_compare.py before after

Prints how much of each screen differs and where, and saves before/after pairs to
after/compare.png. It only reports: a person decides whether a difference is wanted.
Exits with 1 only if a picture is missing or the sizes differ.
"""
import sys
from pathlib import Path

from PIL import Image, ImageChops

if len(sys.argv) != 3:
    sys.exit(__doc__)
before, after = Path(sys.argv[1]), Path(sys.argv[2])
names = sorted({p.name for d in (before, after) for p in d.glob("[0-9][0-9]_*.png")})
if not names:
    sys.exit("no pictures found")
W, H = 800, 450
sheet = Image.new("RGB", (W * 2 + 10, (H + 5) * len(names)), "red")
bad = False
for i, name in enumerate(names):
    if not (before / name).exists() or not (after / name).exists():
        print(f"{name}: missing in one folder")
        bad = True
        continue
    x, y = (Image.open(d / name).convert("RGB") for d in (before, after))
    for col, im in enumerate((x, y)):
        sheet.paste(im.resize((W, H)), (col * (W + 10), i * (H + 5)))
    if x.size != y.size:
        print(f"{name}: sizes differ {x.size} {y.size}")
        bad = True
        continue
    # Differences below 40 of 255 are ignored (antialiasing).
    diff = ImageChops.difference(x, y).convert("L").point(lambda v: 255 if v > 40 else 0)
    changed = diff.histogram()[255]
    print(f"{name}: {100 * changed / (x.width * x.height):.2f}% differs" + (f", inside {diff.getbbox()}" if changed else ""))
sheet.save(after / "compare.png")
print(f"saved {after / 'compare.png'}")
sys.exit(1 if bad else 0)
