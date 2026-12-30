"""readme-photos.py run [--sheet sheet.png]: makes every picture of the two pages of the README again, all of docs/screenshots.

[run] is a folder with what a run of the Preview leaves on its branch, with variant release and the six groups of the pictures
of the page, on a branch that has them (try/page-shots for 0.8.0, main from 1.0.0), with Android 17:
  only=readme-search-en readme-search-it readme-house-en readme-house-it readme-home-en readme-home-it, api=37.0
To have it, where git does not look for files to commit:
  mkdir -p previews/release && git fetch origin ci/preview-<branch> && git archive FETCH_HEAD | tar -x -C previews/release
Where a picture is not there, or its size or its clock is not the right one, this says which it is and writes nothing. [sheet]
has them all as they are written, with each frame of those that move, and their names: to be looked at together, before they go
to the page. Wants Pillow."""
import argparse
import io
import json
import sys
from itertools import zip_longest
from pathlib import Path
from statistics import StatisticsError, correlation

from PIL import Image, ImageDraw, ImageFont, ImageSequence

OUT = Path(__file__).resolve().parents[2] / "docs" / "screenshots"
SCREEN, ON_PAGE = (1080, 2400), (720, 1600)
# The screen of the emulator: so many pixels a dp.
DP = 2.625
LANGUAGES = "en", "it"

# One search after the other, as it comes: for each, the field with nothing in it for so long, after two or three letters, and all
# of it, in milliseconds. It begins with all of the first one, which a page that shows only one picture has whole, and ends with its
# first letters. Not after the first letter alone: there the results closed on the row of the web, and opened again, three jumps in
# a moment that looked like something wrong.
SEARCHES, EMPTY, THEN, WHOLE = 6, 400, 400, 2400
# Those that go from nothing to all of it, as long as the others, by their place: the measure, whose first letters find nothing yet.
AT_ONCE = {5}
# What is cut out of the screen for it: all its width, from 22 dp over the field to under the two files that cal finds (the keyboard
# of the emulator is not on the screen), and over the apps to download that come under the board of the kitchen.
SEARCH_BOX = 0, 110, 1080, 1410
# The board of the room from the same height, down to so far under its last tiles; who is out, from the same height to so far under
# the end of her row: the field with what was asked, and she alone under it.
UNDER_TILES, AROUND_ROW = 16, 18
# The voice, three moments of one search: the field with nothing in it and the microphone, for so long; the field that listens; the
# sentence that was heard, with its card. All from the same height, down to so far under the board of the results of the last.
VOICE, UNDER_BOARD = (1000, 1600, 3200), 24
# The other seven themes, four and three, each as large as this, with so much between them.
THEMES = "monokai", "amber", "dune", "lagoon", "paper", "sunrise", "velvet"
SMALL, BETWEEN = (300, 667), 16

# Each is seen as a phone: with corners as round as this on a whole screen, and as this on what is cut out of one, in what is
# written; and along its edge a thread of grey, so wide. Without it a dark one has no end on GitHub's page by night, nor has a
# light one by day.
ROUND, ROUND_CUT, THREAD, GREY = 97, 28, 2, (128, 128, 128, 90)

# How much one may weigh, in KB, for the page to be there at once.
MOST = {"search": 700, "search-still": 90, "voice": 250, "voice-still": 90, "house": 90, "people": 40, "home-light": 90, "home-dark": 90,
        "themes": 200}

# The whole screens are at 09:41 with the status bar of System UI's demo mode. This is how it is written there: where, and how much
# of it is in each part (the mean of the nine themes in the two languages).
CLOCK = 79, 54, 169, 82
WRITTEN = """
.+#+#-..+++#-.......-#-..-+#-.
.#...#.-#...#..-....##-..-.+-.
-#...#.-#...#..+...#.+-....+-.
-#...#..#+-+#.....#-.+-....+-.
.#...#....--#....+#++##-...+-.
.#-.-#....-#...-.....+-....+-.
..-+-....--....+.....-.....-..
"""


def right_time(screen):
    """Whether it is 09:41 there, in light on dark or in dark on light, in the status bar of Android 17. The 39 pictures of 0.8.0
    this was tried on are alike by 0.97 or more; 09:44 by 0.82, 09:14 by 0.69, the clock 14 pixels aside by 0.10."""
    written = WRITTEN.split()
    there = screen.convert("L").crop(CLOCK).resize((len(written[0]), len(written)), Image.Resampling.BOX)
    try:
        return abs(correlation(there.tobytes(), [".-+#".index(part) for part in "".join(written)])) > 0.95
    except StatisticsError:
        return False  # All of one colour.


def phone(screen, size, curve=ROUND, of=SCREEN[0]):
    """The [screen] in this [size], with round corners and a thread along the edge: as round as [curve] would be on [of] pixels
    across. Out of them there is nothing: the page is seen."""
    # Drawn four times as large, and made small as the screen is: a curve without steps.
    large = size[0] * 4, size[1] * 4
    edge, curve = (0, 0, large[0] - 1, large[1] - 1), curve * large[0] // of
    inside, thread = Image.new("L", large), Image.new("RGBA", large, (*GREY[:3], 0))
    ImageDraw.Draw(inside).rounded_rectangle(edge, curve, 255)
    ImageDraw.Draw(thread).rounded_rectangle(edge, curve, None, GREY, THREAD * 4)
    picture = screen.convert("RGBA").resize(size, Image.Resampling.LANCZOS)
    picture.alpha_composite(thread.resize(size, Image.Resampling.LANCZOS))
    picture.putalpha(inside.resize(size, Image.Resampling.LANCZOS))
    return picture


def cut(screen, box):
    """A piece of the [screen], made two thirds as large as it is, as the whole screen is on the page, with the corners of a piece."""
    piece = screen.crop(box)
    size = round(piece.width * ON_PAGE[0] / SCREEN[0]), round(piece.height * ON_PAGE[0] / SCREEN[0])
    return phone(piece, size, ROUND_CUT, size[0])


def boxes(file):
    """What was on the screen of that picture, as its group wrote it: [(its names, its box)]."""
    return [(set(names), box) for names, box in json.loads(file.read_text())]


def house_box(said):
    """From over the field down to under the last tiles of the board: those of the radio and of the thermometer, which are in its
    last row."""
    last = [box[3] for names, box in said if any(name.endswith((", Radio", ", Radiolina")) or name in ("Thermometer", "Termometro") or
                                                 name.startswith(("Thermometer", "Termometro")) for name in names)]
    return SEARCH_BOX[0], SEARCH_BOX[1], SEARCH_BOX[2], max(last) + round(UNDER_TILES * DP) if last else None


def people_box(said):
    """From over the field down to the end of the row of the one who is out, as wide as the screen; with the title of the contacts
    over her, and nothing else between."""
    title = [box for names, box in said if names & {"Contacts", "Contatti"}]
    where = [box for names, box in said if any(name.startswith(("Gym · ", "Palestra · ")) for name in names)]
    if not title or not where:
        return None
    middle = (where[0][1] + where[0][3]) // 2
    row = [box for _, box in said if box[1] <= middle <= box[3] and box[3] - box[1] < 300]
    return SEARCH_BOX[0], SEARCH_BOX[1], SEARCH_BOX[2], max(box[3] for box in row) + round(AROUND_ROW * DP)


def board_end(screen, said):
    """Where the board of the results ends on the [screen], under the row of the web, which is its last: the first line under that
    row which is not of the colour of the board any more, but of the wallpaper or of its shadow. None where it has no such row."""
    web = [box for names, box in said if any(name.startswith(("Show results from the web", "Mostra risultati dal web")) for name in names)]
    if not web:
        return None
    picture, x, y = screen.convert("L"), (web[0][0] + web[0][2]) // 2, web[0][3]
    board = picture.getpixel((x, y))
    for under in range(y, min(y + round(40 * DP), SCREEN[1])):
        if abs(picture.getpixel((x, under)) - board) > 12:
            return under
    return None


def sheet(made):
    """Those that were [made], each beside the same one of the other language, on white as the page is by day, with its name under
    it. Of one that moves each frame is there, and under it where it comes, of how many: a frame that comes again is there once,
    with each place where it comes, as the empty field of the searches."""
    tiles = {}
    for file, data in made.items():
        with Image.open(io.BytesIO(data)) as picture:
            count, frames = getattr(picture, "n_frames", 1), {}
            for at, frame in enumerate(ImageSequence.Iterator(picture), 1):
                frame = frame.convert("RGBA")
                frames.setdefault(frame.tobytes(), (frame, []))[1].append(at)
        tiles[file] = [(frame, file if count == 1 else f"{file}: {', '.join(map(str, places))} of {count}")
                       for frame, places in frames.values()]
    # The two languages of one: their names without the language are the same.
    languages = {}
    for file, its in tiles.items():
        languages.setdefault("-".join(part for part in file.split("-") if part not in LANGUAGES), []).append(its)
    shown = [tile for both in languages.values() for pair in zip_longest(*both) for tile in pair if tile]
    for picture, _ in shown:
        picture.thumbnail((900, 900))
    rows = -(-len(shown) // 4)
    whole, letters = Image.new("RGB", (4 * 940 + 20, rows * 960 + 20), "white"), ImageFont.load_default(24)
    for at, (picture, name) in enumerate(shown):
        x, y = 20 + at % 4 * 940, 20 + at // 4 * 960
        whole.paste(picture, (x, y), picture)
        ImageDraw.Draw(whole).text((x + picture.width / 2, y + picture.height + 8), name, "black", letters, "ma")
    return whole


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("run", type=Path)
    parser.add_argument("--sheet", type=Path)
    asked = parser.parse_args()
    wrong = []

    def screen(name, clock=False):
        """A picture of the run. What is wrong with it goes among the [wrong], and there is an empty one in its place."""
        file = asked.run / f"{name}.png"
        if not file.is_file():
            wrong.append(f"{file}: it is not there")
            return Image.new("RGB", SCREEN)
        picture = Image.open(file).convert("RGB")
        if picture.size != SCREEN:
            wrong.append(f"{file}: it is {picture.width} x {picture.height}, and not {SCREEN[0]} x {SCREEN[1]}")
        elif clock and not right_time(picture):
            wrong.append(f"{file}: it doesn't say 09:41 where the others do")
        return picture

    def told(name, box_of):
        """Where to cut the picture of that name, from what its group wrote of its screen."""
        file = asked.run / f"{name}.json"
        box = box_of(boxes(file)) if file.is_file() else None
        if not box:
            wrong.append(f"{file}: it does not say where to cut")
            return SEARCH_BOX
        return box

    pictures, frames = {}, {}
    for language in LANGUAGES:
        # The voice: the three moments in one box, which goes down to under the board of the last.
        voice = f"readme-voice-{language}"
        moments = [screen(f"{voice}-{at}") for at in (1, 2, 3)]
        end = told(f"{voice}-3", lambda said: board_end(moments[2], said))
        box = (*SEARCH_BOX[:3], end + round(UNDER_BOARD * DP)) if isinstance(end, int) else SEARCH_BOX
        frames[f"voice-{language}"] = [(cut(moment, box), time) for moment, time in zip(moments, VOICE)]
        pictures[f"voice-{language}-still"] = cut(moments[2], box)
        search = f"readme-search-{language}"
        # Each search after two or three letters, and all of it; the field with nothing in it is the same for all of them.
        moments = [[cut(screen(f"{search}-{at}-{step}"), SEARCH_BOX) for step in (2, 3)] for at in range(1, SEARCHES + 1)]
        empty = cut(screen(f"{search}-empty"), SEARCH_BOX)
        order = [(moments[0][1], WHOLE)]
        for at in [*range(2, SEARCHES + 1), 1]:
            then, whole = moments[at - 1]
            if at in AT_ONCE:
                order += [(empty, EMPTY), (whole, THEN + WHOLE)]
            else:
                order += [(empty, EMPTY), (then, THEN)] + ([(whole, WHOLE)] if at != 1 else [])
        frames[f"search-{language}"] = order
        pictures[f"search-{language}-still"] = moments[0][1]
        house = f"readme-house-{language}"
        pictures[f"house-{language}"] = cut(screen(house), told(house, house_box))
        people = f"readme-people-{language}"
        pictures[f"people-{language}"] = cut(screen(people), told(people, people_box))
        for theme in "light", "dark":
            pictures[f"home-{theme}-{language}"] = phone(screen(f"readme-home-{theme}-{language}", clock=True), ON_PAGE)
        themes = Image.new("RGBA", (4 * SMALL[0] + 3 * BETWEEN, 2 * SMALL[1] + BETWEEN))
        for at, theme in enumerate(THEMES):
            row, place = divmod(at, 4)
            left = (themes.width - (3 if row else 4) * (SMALL[0] + BETWEEN) + BETWEEN) // 2 + place * (SMALL[0] + BETWEEN)
            themes.paste(phone(screen(f"readme-home-{theme}-{language}", clock=True), SMALL), (left, row * (SMALL[1] + BETWEEN)))
        pictures[f"themes-{language}"] = themes
    if wrong:
        sys.exit("\n".join(wrong + ["Nothing was written."]))

    made = {}
    for file, order in frames.items():
        data = io.BytesIO()
        first, *rest = [picture for picture, _ in order]
        # Each frame whole (kmax=1): made from the one before, a frame keeps faint pieces of it where they are nearly alike, as
        # the empty field kept the bottom of the board of tomorrow in 0.9.
        first.save(data, "WEBP", save_all=True, append_images=rest, duration=[time for _, time in order], loop=0, quality=80, method=6,
                   kmin=0, kmax=1)
        made[file] = data.getvalue()
    for file, picture in pictures.items():
        data = io.BytesIO()
        picture.save(data, "WEBP", quality=86, method=6)
        made[file] = data.getvalue()
    for file, data in made.items():
        (OUT / f"{file}.webp").write_bytes(data)
        size, most = len(data) / 1000, MOST["-".join(part for part in file.split("-") if part not in LANGUAGES)]
        print(f"{file}.webp: {size:.1f} KB" + (f", MORE THAN {most}" if size > most else ""))
    if asked.sheet:
        sheet(made).save(asked.sheet)


if __name__ == "__main__":
    main()
