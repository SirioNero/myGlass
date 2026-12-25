"""readme-photos.py debug release [--sheet sheet.png]: makes every picture of the README again, all of docs/screenshots.

[debug] and [release] are folders with what a whole Preview leaves on its branch: that of the debug, and that with `variant`
release. To have one:
  mkdir debug && git fetch origin ci/preview-<branch> && git archive FETCH_HEAD | tar -x -C debug
Where a picture is not there, or its size or its clock is not the right one, this says which it is and writes nothing. [sheet]
has them all as they are written, with their names: to be looked at together, before they go to the page. Wants Pillow."""
import argparse
import io
import sys
from pathlib import Path
from statistics import StatisticsError, correlation

from PIL import Image, ImageDraw, ImageFont

OUT = Path(__file__).resolve().parents[2] / "docs" / "screenshots"
SCREEN, ON_PAGE = (1080, 2400), (720, 1600)

# For each picture of the page the run it is from, and its name there, which .github/preview.sh gives in the debug and
# .github/preview-release.py in the release. After that, for one that is not a whole screen, the box to cut out of it: left,
# top, right and bottom, 9 wide for every 20 high. None needs it now.
PHOTOS = {
    "home-light": ("debug", "home-light"),
    "home-dark": ("debug", "home-dark"),
    "home-monokai": ("debug", "home-monokai"),
    "photo": ("debug", "turned-light-dark"),
    "look": ("debug", "look-end-dark"),
    # The same name before and after the search has the screen for itself: it is the one with contacts and files in it.
    "search": ("release", "search-themes-light"),
    "editor": ("debug", "editor"),
    "resize": ("release", "resize-left-held"),
    # Not system-colours-restart-quick, which can catch a name while it scrolls, nor the system-quick-* of the debug, which
    # have five signs of the Wi-Fi in the status bar.
    "quick-settings": ("release", "system-colours-quick"),
}
# The other six, in one picture: as wide as this each, with so much between two, and corners as round as this on a whole screen.
THEMES = "amber", "dune", "lagoon", "paper", "sunrise", "velvet"
SMALL, BETWEEN, ROUND = (340, 756), 20, 97

# How much one may weigh, in KB, for the page to be there at once.
MOST = dict.fromkeys(PHOTOS, 90) | {"themes": 200}

# In every picture of the debug it is 09:41. This is how it is written there: where, and how much of it is in each part. In the
# release the clock is that of the emulator, and there is nothing to compare it with.
CLOCK = 79, 54, 169, 82
WRITTEN = """
.-+#+-..-+#+-........+#...-++.
.#-.-#.-#-.+#.......+##..+++#.
-#...#--#..-#-.#-..+++#....+#.
-#...#-.#+-+#-....-#.+#....+#.
-#...#-.-+++#....-#++##+...+#.
.#+.+#...--#+..-..---+#-...+#.
.-+#+-...++-...+-....-+....-+.
"""


def right_time(screen):
    """Whether it is 09:41 there, in light on dark or in dark on light. The thousand pictures this was tried on are alike by
    0.98 or more; one with the clock cut in half, as there have been, by 0.81; other times by 0.91 at the most."""
    written = WRITTEN.split()
    there = screen.convert("L").crop(CLOCK).resize((len(written[0]), len(written)), Image.Resampling.BOX)
    try:
        return abs(correlation(there.tobytes(), [".-+#".index(part) for part in "".join(written)])) > 0.95
    except StatisticsError:
        return False  # All of one colour.


def side_by_side(screens):
    """The themes in a row, with nothing between them and in their corners: there the page is seen, white or black."""
    corners = Image.new("L", SCREEN)
    ImageDraw.Draw(corners).rounded_rectangle((0, 0, SCREEN[0] - 1, SCREEN[1] - 1), ROUND, 255)
    corners = corners.resize(SMALL, Image.Resampling.LANCZOS)
    row = Image.new("RGBA", ((SMALL[0] + BETWEEN) * len(screens) - BETWEEN, SMALL[1]))
    for place, screen in enumerate(screens):
        row.paste(screen.resize(SMALL, Image.Resampling.LANCZOS), (place * (SMALL[0] + BETWEEN), 0), corners)
    return row


def sheet(made):
    """Those that were [made], five in a row and the themes under them, on white as the page is by day."""
    whole, name = Image.new("RGB", (1920, 2464), "white"), ImageFont.load_default(28)
    x = y = BETWEEN
    for file, data in made.items():
        picture = Image.open(io.BytesIO(data)).convert("RGBA")
        picture.thumbnail((1880, 800))
        if x + picture.width > whole.width:
            x, y = BETWEEN, y + 860
        whole.paste(picture, (x, y), picture)
        ImageDraw.Draw(whole).text((x + picture.width / 2, y + picture.height + 10), file, "black", name, "ma")
        x += picture.width + BETWEEN
    return whole


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("debug", type=Path)
    parser.add_argument("release", type=Path)
    parser.add_argument("--sheet", type=Path)
    asked = parser.parse_args()
    wrong = []

    def screen(run, name, box=None):
        """The picture of a run. What is wrong with it goes among the [wrong], and there is an empty one in its place."""
        file = getattr(asked, run) / f"{name}.png"
        if not file.is_file():
            wrong.append(f"{file}: it is not there")
            return Image.new("RGB", SCREEN)
        picture = Image.open(file).convert("RGB")
        if picture.size != SCREEN:
            wrong.append(f"{file}: it is {picture.width} x {picture.height}, and not {SCREEN[0]} x {SCREEN[1]}")
        elif run == "debug" and not right_time(picture):
            wrong.append(f"{file}: it doesn't say 09:41 where the others do")
        return picture.crop(box) if box else picture

    pictures = {file: screen(*where).resize(ON_PAGE, Image.Resampling.LANCZOS) for file, where in PHOTOS.items()}
    pictures["themes"] = side_by_side([screen("debug", f"home-{theme}") for theme in THEMES])
    if wrong:
        sys.exit("\n".join(wrong + ["Nothing was written."]))

    made = {}
    for file, picture in pictures.items():
        data = io.BytesIO()
        picture.save(data, "WEBP", quality=86, method=6)
        made[file] = data.getvalue()
    for file, data in made.items():
        (OUT / f"{file}.webp").write_bytes(data)
        size = len(data) / 1000
        print(f"{file}.webp: {size:.1f} KB" + (f", MORE THAN {MOST[file]}" if size > MOST[file] else ""))
    if asked.sheet:
        sheet(made).save(asked.sheet)


if __name__ == "__main__":
    main()
