"""Makes the test photos in this folder. Needs Pillow (legacy-python/.venv has it).

    legacy-python/.venv/bin/python src/test/resources/images/make_fixtures.py

Every photo is 64x32 pixels in four colour blocks:  red | green  on top, blue | yellow  below.
orientation-N.jpg carries EXIF rotation tag N (1 to 8) and also a GPS position, which the app
must strip. orientation-expected.json says what Python's ImageOps.exif_transpose makes of each
one: the new size, and the colour at the centre of each quarter (top left, top right, bottom
left, bottom right). The Java code has to produce the same.
"""
import json
from pathlib import Path

from PIL import Image, ImageOps

here = Path(__file__).parent
COLOURS = {"red": (220, 20, 20), "green": (20, 200, 20), "blue": (20, 20, 220), "yellow": (230, 220, 20)}


def nearest(pixel):
    return min(COLOURS, key=lambda name: sum((a - b) ** 2 for a, b in zip(COLOURS[name], pixel)))


def quarters(img):
    w, h = img.size
    return [nearest(img.getpixel((x, y))) for y in (h // 4, 3 * h // 4) for x in (w // 4, 3 * w // 4)]


base = Image.new("RGB", (64, 32))
for x in range(64):
    for y in range(32):
        base.putpixel((x, y), COLOURS[("red", "green")[x // 32] if y < 16 else ("blue", "yellow")[x // 32]])

expected = {}
for n in range(1, 9):
    exif = Image.Exif()
    exif[0x0112] = n
    gps = exif.get_ifd(0x8825)
    gps[1], gps[2] = "N", (43.0, 38.0, 0.0)
    gps[3], gps[4] = "W", (79.0, 23.0, 0.0)
    path = here / f"orientation-{n}.jpg"
    base.save(path, "JPEG", quality=95, exif=exif)
    fixed = ImageOps.exif_transpose(Image.open(path))
    expected[str(n)] = {"size": list(fixed.size), "quarters": quarters(fixed)}

(here / "orientation-expected.json").write_text(json.dumps(expected, indent=2) + "\n")
print("wrote 8 photos and orientation-expected.json")
