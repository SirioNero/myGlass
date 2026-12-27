"""readme-photos.py debug release [--sheet sheet.png]: makes every picture of the README again, all of docs/screenshots.

[debug] and [release] are folders with what a whole Preview leaves on its branch: that of the debug, and that with `variant`
release. To have one, where git does not look for files to commit:
  mkdir -p previews/debug && git fetch origin ci/preview-<branch> && git archive FETCH_HEAD | tar -x -C previews/debug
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
    # The same name before and after the search has the screen for itself: it is the one with contacts and files in it.
    "search": ("release", "search-themes-light"),
    "lock-screen": ("debug", "system-lock-lagoon"),
    "widgets": ("debug", "gallery-more"),
    "editor": ("debug", "editor"),
    "resize": ("release", "resize-left-held"),
    "collections": ("debug", "collections-light"),
    "house": ("release", "house-rooms-kitchen"),
    "private-space": ("debug", "space-locked-light"),
    # What 0.8 brings: what plays, in three sizes, in the light theme; the events over the dark photo that the drawing of the
    # widget had; and the card of an event, found by a word of its title, without the keyboard.
    "playing": ("debug", "playing-theme-light"),
    "agenda": ("debug", "agenda-drawn"),
    "event": ("release", "events-themes-light-card"),
}
# The other six themes, in one picture: as large as this each, with so much between two.
THEMES = "amber", "dune", "lagoon", "paper", "sunrise", "velvet"
SMALL, BETWEEN = (340, 756), 20

# Each is seen as a phone: with corners as round as this on a whole screen, and along its edge a thread of grey, so wide in what
# is written. Without it a dark one has no end on GitHub's page by night, nor has a light one by day.
ROUND, THREAD, GREY = 97, 2, (128, 128, 128, 90)

# How much one may weigh, in KB, for the page to be there at once.
MOST = dict.fromkeys(PHOTOS, 90) | {"themes": 200}

# In every picture of the debug it is 09:41. This is how it is written there: where, and how much of it is in each part. In the
# release the clock is that of the emulator, and there is nothing to compare it with. Nor is there on the lock screen, which has
# the name of the network there: its own clock is the largest thing in the picture.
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


def phone(screen, size):
    """The [screen] in this [size], with the corners and the edge of a phone. Out of them there is nothing: the page is seen."""
    # Drawn four times as large, and made small as the screen is: a curve without steps.
    large = size[0] * 4, size[1] * 4
    edge, curve = (0, 0, large[0] - 1, large[1] - 1), ROUND * large[0] // SCREEN[0]
    inside, thread = Image.new("L", large), Image.new("RGBA", large, (*GREY[:3], 0))
    ImageDraw.Draw(inside).rounded_rectangle(edge, curve, 255)
    ImageDraw.Draw(thread).rounded_rectangle(edge, curve, None, GREY, THREAD * 4)
    picture = screen.convert("RGBA").resize(size, Image.Resampling.LANCZOS)
    picture.alpha_composite(thread.resize(size, Image.Resampling.LANCZOS))
    picture.putalpha(inside.resize(size, Image.Resampling.LANCZOS))
    return picture


def side_by_side(screens):
    """The themes in a row, with nothing between them."""
    row = Image.new("RGBA", ((SMALL[0] + BETWEEN) * len(screens) - BETWEEN, SMALL[1]))
    for place, screen in enumerate(screens):
        row.paste(phone(screen, SMALL), (place * (SMALL[0] + BETWEEN), 0))
    return row


def sheet(made):
    """Those that were [made], five in a row and the themes under them, on white as the page is by day."""
    rows = -(-(len(made) - 1) // 5)
    whole, name = Image.new("RGB", (1920, 860 * rows + 744), "white"), ImageFont.load_default(28)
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
        elif run == "debug" and not name.startswith("system-lock") and not right_time(picture):
            wrong.append(f"{file}: it doesn't say 09:41 where the others do")
        return picture.crop(box) if box else picture

    pictures = {file: phone(screen(*where), ON_PAGE) for file, where in PHOTOS.items()}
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
