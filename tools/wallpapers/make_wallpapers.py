#!/usr/bin/env python3
"""Draws the wallpapers of the built-in themes: python3 make_wallpapers.py [output folder]

Needs: pip install skia-python. No picture is taken from elsewhere: bands.sksl draws every pixel.
"""
import pathlib
import struct
import sys

import skia

HERE = pathlib.Path(__file__).parent
OUT = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else HERE / "../../app/src/main/assets/wallpapers"
W, H = 1440, 3200


def rgb(value, last=1.0):
    value = value.lstrip("#")
    return [int(value[i:i + 2], 16) / 255 for i in (0, 2, 4)] + [last]


# Each sheet is (colour, where its edge sits): 0 is the middle of the screen, 0.5 the bottom.
LOOKS = {
    "light": dict(
        base=("#F6F9FC", "#E9F1F8"), shade=(0.30, 0.44, 0.66),
        angle=-0.42, wave=0.105, shadow=0.26, rim=0.95, lift=0.18, grain=0.006,
        sheets=[("#F1F6FA", -.470), ("#E3EEF6", -.342), ("#CFE3F1", -.214), ("#A9D2EC", -.100), ("#62AEE6", .010),
                ("#FF9170", .105), ("#FFC4A6", .185), ("#FBE7DC", .300), ("#F9F6F3", .430)],
    ),
    "dark": dict(
        base=("#08090C", "#0B0D12"), shade=(0.0, 0.0, 0.02),
        angle=-0.42, wave=0.105, shadow=0.62, rim=0.36, lift=0.09, grain=0.006,
        sheets=[("#0D1015", -.470), ("#11161D", -.342), ("#141D28", -.214), ("#16293B", -.100), ("#20618D", .006),
                ("#FF8A4C", .092), ("#23262C", .162), ("#17191E", .295), ("#101216", .430)],
    ),
    "monokai": dict(
        base=("#1E1F1A", "#272822"), shade=(0.05, 0.05, 0.04),
        angle=-0.42, wave=0.105, shadow=0.34, rim=0.46, lift=0.10, grain=0.006,
        sheets=[("#2B2C26", -.400), ("#33342C", -.270), ("#66D9EF", -.150), ("#A6E22E", -.060), ("#E6DB74", .020),
                ("#FD971F", .090), ("#F92672", .156), ("#AE81FF", .222), ("#272822", .292)],
    ),
}


def draw(look):
    effect = skia.RuntimeEffect.MakeForShader((HERE / "bands.sksl").read_text())
    # In the order bands.sksl declares them.
    values = [W, H] + [look[k] for k in ("angle", "wave", "shadow", "rim", "lift", "grain")] + list(look["shade"])
    for colour, place in look["sheets"]:
        values += rgb(colour, place)
    values += rgb(look["base"][0]) + rgb(look["base"][1])
    data = struct.pack(f"<{len(values)}f", *values)
    surface = skia.Surface(W, H)
    surface.getCanvas().drawPaint(skia.Paint(Shader=effect.makeShader(skia.Data.MakeWithCopy(data))))
    return surface.makeImageSnapshot()


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    for name, look in LOOKS.items():
        target = OUT / f"{name}.webp"
        draw(look).save(str(target), skia.kWEBP, 86)
        print(target, target.stat().st_size // 1024, "KB")
