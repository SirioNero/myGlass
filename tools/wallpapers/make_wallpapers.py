#!/usr/bin/env python3
"""Draws the wallpapers of the built-in themes: python3 make_wallpapers.py [output folder] [name ...]

Needs: pip install skia-python. No picture is taken from elsewhere: bands.sksl and sheets.sksl draw every pixel.
With names after the folder it draws only those.
"""
import pathlib
import struct
import sys

import skia

HERE = pathlib.Path(__file__).parent
OUT = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else HERE / "../../app/src/main/assets/wallpapers"
W, H = 1440, 3200
# Where the light comes from in sheets.sksl: the same corner the glass of the app takes it from.
LIGHT = (-0.55, -0.835)
# How many sheets sheets.sksl has room for.
ROOM = 12


def rgb(value, last=1.0):
    value = value.lstrip("#")
    return [int(value[i:i + 2], 16) / 255 for i in (0, 2, 4)] + [last]


# bands.sksl: sheets that cross the picture from side to side, all tilted the same way.
# Each sheet is (colour, where its edge sits): 0 is the middle of the screen, 0.5 the bottom.
BANDS = {
    "light": dict(
        base=("#F6F9FC", "#E9F1F8"), shade=(0.30, 0.44, 0.66),
        angle=-0.42, wave=0.105, shadow=0.22, rim=0.80, lift=0.18, grain=0.006,
        sheets=[("#F1F6FA", -.470), ("#E3EEF6", -.342), ("#CFE3F1", -.214), ("#A9D2EC", -.100), ("#62AEE6", .010),
                ("#FF9170", .105), ("#FFC4A6", .185), ("#FBE7DC", .300), ("#F9F6F3", .430)],
    ),
    # The blue and the orange cross below the widgets of the first Home, which lie on the wallpaper: under one of them they
    # would ask for a pane. A name of an app on the orange is still read.
    "dark": dict(
        base=("#08090C", "#0B0D12"), shade=(0.0, 0.0, 0.02),
        angle=-0.42, wave=0.105, shadow=0.44, rim=0.30, lift=0.09, grain=0.006,
        sheets=[("#0D1015", -.470), ("#11161D", -.342), ("#141D28", -.214), ("#16293B", -.100), ("#20618D", .066),
                ("#FF8A4C", .130), ("#23262C", .180), ("#17191E", .295), ("#101216", .430)],
    ),
    # Its six colours are narrow ribbons, all behind the two small widgets of the first Home, whose glass has them in it:
    # there are none under the big clock, which lies on the wallpaper, nor under the names of the apps or the dock.
    "monokai": dict(
        base=("#1E1F1A", "#272822"), shade=(0.05, 0.05, 0.04),
        angle=-0.42, wave=0.035, shadow=0.15, rim=0.36, lift=0.10, grain=0.006,
        sheets=[("#2B2C26", -.400), ("#33342C", -.300), ("#66D9EF", -.170), ("#A6E22E", -.146), ("#E6DB74", -.122),
                ("#FD971F", -.098), ("#F92672", -.074), ("#AE81FF", -.050), ("#272822", -.026)],
    ),
}


def line(colour, y, x=0.0, tilt=0.0, wave=0.0, waves=1.0, start=0.0, pointed=0.0, shadow=1.0, rim=1.0, lift=1.0, halo=0.0):
    """A sheet that is all that lies under a line through (x, y), tilted by [tilt] radians. The line rises and falls
    by [wave], [waves] times across the picture, from [start] radians into a wave; [pointed] from 0 to 1 gives its
    crests a point. The last four are for this sheet alone: times the shadow, the rim and the lift of the picture,
    and a halo of light around its edge."""
    return rgb(colour), [x, y, tilt, 0.0], [wave, waves, start, pointed], [shadow, rim, lift, halo]


def disc(colour, x, y, radius, shadow=1.0, rim=1.0, lift=1.0, halo=0.0):
    """A round sheet."""
    return rgb(colour), [x, y, radius, 1.0], [0.0] * 4, [shadow, rim, lift, halo]


def hole(colour, x, y, radius, shadow=1.0, rim=1.0, lift=1.0):
    """A sheet that covers the whole picture, but for a round hole."""
    return disc(colour, x, y, -radius, shadow, rim, lift)


# sheets.sksl: lines at any tilt, waves, discs and holes, laid one over the other in the order they are written.
# Places are measured from the middle of the picture, in heights of it: y from -0.5 (top) to 0.5 (bottom),
# x from -0.225 to 0.225. ground is what lies under the sheets: two colours, or three with the place of the middle one.
# On the first Home of a tall phone the widgets cover the picture from about y = -0.42 to 0.06, the icons from 0.08
# to 0.29 and the dock from 0.38 down: what gives a theme its character is best put where the glass shows it.
SHEETS = {
    # Black, for screens whose black pixels are off: black discs on black, seen only by the edge the light catches.
    "amber": dict(
        ground=("#000000", "#000000"), shade=(0.0, 0.0, 0.0), glow="#FFC24A",
        shadow=0.0, rim=0.85, lift=0.10, reach=0.035, around=0.0, grain=0.004,
        sheets=[disc("#000000", -.030, -.060, .345, rim=0.45, lift=0.0),
                disc("#000000", .012, -.108, .232, rim=0.70, lift=0.0, halo=0.05),
                disc("#000000", .022, -.098, .212, rim=2.0, lift=0.6, halo=0.30),
                disc("#000000", .056, -.068, .170, rim=0.50, lift=0.0)],
    ),
    # Ridges of sand that cross one another under a pale sky, with the sun low on the left.
    "dune": dict(
        ground=("#BFE0DC", ("#E6EBD9", 0.22), "#F7E7C9"), shade=(0.64, 0.44, 0.32), glow="#FFF6E2", light=(-0.85, -0.527),
        shadow=0.46, rim=0.85, lift=0.60, reach=0.16, around=0.0, grain=0.006,
        sheets=[line("#F3DDB6", -.215, x=.05, tilt=.40, wave=.034, waves=0.5, start=0.3, pointed=0.15),
                line("#ECC993", -.105, x=-.04, tilt=-.48, wave=.034, waves=0.5, start=2.2, pointed=0.15),
                line("#E2B174", .005, x=.08, tilt=.30, wave=.034, waves=0.5, start=4.1, pointed=0.15),
                line("#D69858", .110, x=-.06, tilt=-.40, wave=.034, waves=0.5, start=6.0, pointed=0.15),
                line("#C67E43", .215, x=.03, tilt=.46, wave=.034, waves=0.5, start=7.9, pointed=0.15),
                line("#B26433", .330, x=-.05, tilt=-.30, wave=.034, waves=0.5, start=9.8, pointed=0.15),
                line("#9A4E28", .450, tilt=.22, wave=.034, waves=0.5, start=11.7, pointed=0.15)],
    ),
    # The sea at night: waves from side to side, and the crest of one of them lit. The lit one settles into a
    # colour on which a name of an app can still be read, and has no point: the light would break on it.
    "lagoon": dict(
        ground=("#030B14", ("#051523", 0.3), "#041019"), shade=(0.02, 0.06, 0.12), glow="#8CFFEC",
        shadow=0.55, rim=0.50, lift=0.10, reach=0.035, around=0.15, grain=0.006,
        sheets=[line("#061727", -.345, tilt=.02, wave=.0060, waves=2.300, start=0.6, pointed=0.3),
                line("#07203A", -.275, tilt=-.02, wave=.0075, waves=2.175, start=3.0, pointed=0.3),
                line("#082C4B", -.208, tilt=.02, wave=.0090, waves=2.050, start=5.4, pointed=0.3),
                line("#0A3C5E", -.144, tilt=-.02, wave=.0105, waves=1.925, start=7.8, pointed=0.3),
                line("#0D5273", -.085, tilt=.02, wave=.0120, waves=1.800, start=10.2, pointed=0.3),
                line("#12788C", -.032, tilt=-.02, wave=.0135, waves=1.675, start=12.6, pointed=0.3),
                line("#117D74", .070, tilt=.02, wave=.0150, waves=1.550, start=15.0, rim=1.6, lift=7.0, halo=0.35),
                line("#0F6272", .145, tilt=-.02, wave=.0165, waves=1.425, start=17.4, pointed=0.3),
                line("#0B4658", .230, tilt=.02, wave=.0180, waves=1.300, start=19.8, pointed=0.3),
                line("#083344", .318, tilt=-.02, wave=.0195, waves=1.175, start=22.2, pointed=0.3),
                line("#062634", .408, tilt=.02, wave=.0210, waves=1.050, start=24.6, pointed=0.3)],
    ),
    # White sheets of paper fanned out from below the left corner, and a red dot low on the right: on the first
    # Home half of it shows above the dock, as high as the search pill beside it.
    "paper": dict(
        ground=("#F6F4EF", "#EEEBE5"), shade=(0.62, 0.60, 0.58), glow="#FFFFFF",
        shadow=0.30, rim=0.90, lift=0.50, reach=0.10, around=0.30, grain=0.005,
        sheets=[line("#FBFAF7", .66, x=-.36, tilt=-1.18),
                line("#F3F1EC", .66, x=-.36, tilt=-0.98),
                line("#FAF8F4", .66, x=-.36, tilt=-0.80),
                line("#EFEDE7", .66, x=-.36, tilt=-0.63),
                line("#F8F6F2", .66, x=-.36, tilt=-0.47),
                line("#F1EFEA", .66, x=-.36, tilt=-0.32),
                line("#FBFAF8", .66, x=-.36, tilt=-0.18),
                disc("#E5432D", .140, .380, .045, rim=0.5, lift=0.6)],
    ),
    # The sun coming up behind the hills, in a sky that goes from lilac to peach.
    "sunrise": dict(
        ground=("#B3B6F8", ("#F3C5E0", 0.40), "#FFDCA8"), shade=(0.78, 0.60, 0.80), glow="#FFFBF0",
        shadow=0.22, rim=0.75, lift=0.30, reach=0.10, around=0.35, grain=0.006,
        sheets=[disc("#FFF7DF", .000, -.062, .118, shadow=0.0, rim=0.0, lift=0.0, halo=0.60),
                line("#F6B4C5", .060, tilt=.07, wave=.018, waves=1.0, start=0.9),
                line("#E69BC3", .150, tilt=-.08, wave=.022, waves=0.8, start=3.3),
                line("#CC88C9", .250, tilt=.06, wave=.024, waves=0.7, start=5.2),
                line("#AD7ACC", .350, tilt=-.05, wave=.024, waves=0.6, start=1.9),
                line("#9070CA", .445, tilt=.03, wave=.020, waves=0.7, start=4.4)],
    ),
    # Round openings one inside the other, each a little further down and to the left, and a light at the bottom.
    # The shadows keep their red: they deepen the colours and do not grey them.
    "velvet": dict(
        ground=("#F97FA3", "#F97FA3"), shade=(0.75, 0.10, 0.45), glow="#FFE6EE",
        shadow=0.50, rim=0.42, lift=0.10, reach=0.07, around=0.10, grain=0.006,
        sheets=[hole("#D94A86", .147, -.377, .034, shadow=0.0, lift=2.0),
                hole("#BC3A8B", .121, -.341, .068, shadow=0.3, lift=1.8),
                hole("#9C3190", .095, -.305, .110, shadow=0.5, lift=1.5),
                hole("#7C2B90", .069, -.269, .162, shadow=0.8, lift=1.2),
                hole("#662A8C", .043, -.233, .226),
                hole("#472170", .017, -.197, .305),
                hole("#2F1856", -.009, -.161, .400),
                hole("#20113F", -.035, -.125, .515),
                hole("#160B2C", -.061, -.089, .660),
                disc("#FFF3E2", .150, -.381, .012, shadow=0.0, rim=0.0, lift=0.0)],
    ),
}


def paint(shader, values):
    effect = skia.RuntimeEffect.MakeForShader((HERE / shader).read_text())
    data = struct.pack(f"<{len(values)}f", *values)
    surface = skia.Surface(W, H)
    surface.getCanvas().drawPaint(skia.Paint(Shader=effect.makeShader(skia.Data.MakeWithCopy(data))))
    return surface.makeImageSnapshot()


def bands(look):
    # In the order bands.sksl declares them.
    values = [W, H] + [look[k] for k in ("angle", "wave", "shadow", "rim", "lift", "grain")] + list(look["shade"])
    for colour, place in look["sheets"]:
        values += rgb(colour, place)
    values += rgb(look["base"][0]) + rgb(look["base"][1])
    return paint("bands.sksl", values)


def sheets(look):
    if len(look["sheets"]) > ROOM:
        raise ValueError(f"sheets.sksl has room for {ROOM} sheets, not {len(look['sheets'])}")
    top, *middle, bottom = look["ground"]
    # With two colours, halfway between them halfway down: a plain gradient.
    between = rgb(*middle[0]) if middle else [(a + b) / 2 for a, b in zip(rgb(top, 0.5), rgb(bottom, 0.5))]
    # In the order sheets.sksl declares them.
    values = [W, H] + [look[k] for k in ("shadow", "rim", "lift", "reach", "around", "grain")]
    values += list(look["shade"]) + rgb(look["glow"])[:3] + list(look.get("light", LIGHT))
    values += rgb(top) + between + rgb(bottom)
    filled = look["sheets"] + [([0.0] * 4,) * 4] * (ROOM - len(look["sheets"]))
    for part in range(4):
        for sheet in filled:
            values += sheet[part]
    return paint("sheets.sksl", values)


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    wanted = sys.argv[2:]
    for draw, looks in ((bands, BANDS), (sheets, SHEETS)):
        for name, look in looks.items():
            if wanted and name not in wanted:
                continue
            target = OUT / f"{name}.webp"
            draw(look).save(str(target), skia.kWEBP, 86)
            print(target, target.stat().st_size // 1024, "KB")
