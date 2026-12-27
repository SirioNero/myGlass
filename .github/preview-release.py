#!/usr/bin/env python3
"""The first minutes of a person with the release APK, in the emulator: R8 is on, and there are no shortcuts to a
screen as in the debug build, so everything is reached by touching what is written on it.

The Preview workflow runs this with variant: release. After each step: a picture, and whether myGlass is still
the same process, never stopped responding, and has nothing in the crash log. What a step did is read in
settings.json, in uiautomator's dump and in the colours of the screen. The verdicts are in previews/checks.txt:
  ok        it did what it should
  FAIL      it did not, or it crashed: the run ends red
  not seen  the emulator could not be brought there, which says nothing about the app

The checks are in groups (STEPS). A run of this script is one group on one emulator, from the install on, so that
the groups run side by side and one can be tried alone:
  preview-release.py home                             the checks of that group
  preview-release.py groups [home ...]                the names of the groups, for the workflow: these, or all but those
                                                      of BY_NAME
  preview-release.py together previews start home ...   the results of those groups, each in a folder of its name
                                                      under previews, made one
Two of the groups, published and published-photo, begin from the version of myGlass that is out, and put this one over it.
Those called apps… try the Home with real apps, which are downloaded, and browser what a real browser asks of it: they run
only when they are named.
"""
import ast
import hashlib
import io
import itertools
import json
import os
import re
import shlex
import struct
import subprocess
import sys
import tarfile
import tempfile
import threading
import time
import traceback
import urllib.error
import urllib.parse
import urllib.request
import zipfile
import zlib
from contextlib import contextmanager, nullcontext
from pathlib import Path

import apk_guard
import real_apps
import sites
import ui
from ui import adb, cutout, settle

APP = "io.github.sirionero.myglass"
# Where Gradle and the signing leave it; the workflow builds it on another machine, and says where it has come.
APK = os.environ.get("APK", "app/build/outputs/apk/release/app-release.apk")
# The version that is published, signed again with the key of this one, or Android would not put one over the other. The
# file .txt beside it says its name, or why there is none.
PUBLISHED = Path(os.environ.get("PUBLISHED", "published.apk"))
SETTINGS = f"/data/user/0/{APP}/files/settings.json"
OUT = Path("previews")
# After this many seconds no other step of a group starts, so that what there is can be published before the job is
# stopped (see timeout-minutes in preview.yml). That is the net. A group is meant to take no more than ROOM, with what
# gets it ready: a new check goes where there is room for it, and when a group has none left the checks are cut into
# one group more, which costs another emulator and nobody's time.
LIMIT = 20 * 60
ROOM = 12 * 60

THEMES = "Aspetto", "Chiudi", "Chiaro", "Scuro", "Monokai"
# The welcome, which the first time opens by itself: its line, and its three cards as they are said to who can't see them,
# on a light phone, where Chiaro is in the middle. Its buttons: the one that begins where myGlass is the Home, the one that
# asks Android for that where it is not, with fewer words where those don't fit, and the one that leaves it for later.
WELCOME = "Scegli un tema. Lo cambi quando vuoi."
CARDS = "Laguna, 1 di 3", "Chiaro, 2 di 3", "Scuro, 3 di 3"
BEGIN, BE_HOME, BE_HOME_SHORT, LATER = "Comincia", "Usa myGlass come Home", "Usa come Home", "Non ora"
DIAL = "Orologio con lancette"
# The name under the icon of myGlass itself, among the apps.
OWN = "myGlass"
# Two apps of the emulator, by the name under their icon and by their package: one that the first Home has, and the
# first of the list.
CLOCK = "Orologio", "com.android.deskclock"
CALENDAR = "Calendario", "com.android.calendar"
# The app of the emulator whose widget has a list in it: the text messages.
MESSAGES = "Messaggi", "com.android.messaging"
# On the page of the widgets, what brings those of the other apps; and what a tile says while its widget is not there.
GUESTS = "Dalle tue app"
PUT_BACK = "Tocca per rimetterlo"
# In the menu of a tile with one of them, what the pane of glass behind it is taken away with, and put there with.
NO_GLASS, GLASS = "Togli il vetro", "Metti un vetro dietro"
# The fourth choice for what is behind a widget of myGlass, in its editor, and what is written under it.
AUTO = "Solo se serve"
AUTO_SAYS = "Il vetro arriva solo dove lo sfondo non lascia leggere. Un colore che lì si legge male diventa quello del testo."
# The theme of myGlass whose panels are white and let nothing through: the list of those widgets is looked at there.
PAPER = "paper"
# What the field over the list of the apps says while nothing is written in it.
FIELD = "Cerca app e altro"
FILE = "prova.json"
# A theme somebody sent, with another wallpaper than the one it takes the place of.
THEME = {
    "id": "prova", "name": {"en": "Prova"}, "dark": False, "wallpaper": "light.webp", "ink": "#101820",
    "accent": "#C2185B", "palette": ["#C2185B", "#00796B", "#F57C00"], "system": ["#C2185B"],
}

# What Android writes on the window about an app that hangs; in English, which is the language of the emulator.
HANGS = re.compile(r"(.+) isn.t responding")

seen = None  # What uiautomator found on the screen, until something is touched.
guest = {}  # The widget of another app that host-add put on the Home, for the steps after it.
published = {}  # What the published version saved and showed, for the steps after this one is put over it.
web = {}  # The browser that a_browser put on the phone, and what gives it its pages.
waited = set()  # The other apps that hung, and were given more time.
pid = ""  # The process of myGlass; it changes only when a step means it to.


class Wrong(Exception):
    """The app did something else."""


class Unseen(Exception):
    """The emulator could not be brought there."""


class NoStart(Unseen):
    """Nor to where the checks after it begin: none of them can be tried, for the same reason."""


class Gone(Exception):
    """The emulator does not answer any more."""


# The screen.

def screen():
    """With no idle moment uiautomator finds nothing, and is asked again. So it is when Android's window about another
    app that hangs, as they do on a busy emulator, was covering the screen."""
    global seen
    for _ in range(4):
        seen = seen or list(ui.nodes())
        if seen and not close_window():
            break
    return seen or []


def close_window():
    """Closes the window about an app that hangs, if there is one. If it is myGlass, that is what went wrong."""
    app = next((match[1] for names, _ in seen for match in map(HANGS.fullmatch, names) if match), None)
    if not app:
        return False
    if "myglass" in app.lower():
        raise Wrong("Android says that myGlass isn't responding")
    # Without System UI there is no screen for a minute, and then it is locked.
    button = "Close app" if app in waited and app != "System UI" else "Wait"
    box = next((box for names, box in seen if button in names), None)
    if not box:
        return False
    print(f"{app} isn't responding: {button}", flush=True)
    waited.add(app)
    touch("swipe", *centre(box) * 2, 60)
    return True


def find(text):
    return next((box for names, box in screen() if len(box) == 4 and any(text.lower() == n.lower() for n in names)), None)


def views(**wanted):
    """The boxes of what is on the screen now, by what uiautomator says of it besides its words: the package, which
    for the views of a widget of another app is that of its app; the id of a button of Android, whatever the language
    it speaks. A key is written with _ for its -."""
    wanted = {key.replace("_", "-"): value for key, value in wanted.items()}
    boxes = (list(map(int, re.findall(r"\d+", node.get("bounds", "")))) for node in ui.dump() if all(node.get(key) == value for key, value in wanted.items()))
    return [box for box in boxes if len(box) == 4]


def words():
    return ", ".join(sorted(n[:30] for names, _ in screen() for n in names)[:25]) or "nothing"


def until(done, within=10):
    end = time.monotonic() + within
    while not done():
        if time.monotonic() > end:
            return False
        time.sleep(0.4)
    return True


def on_screen(done, within=15):
    """Like until, for what is on the screen: looks again each time. A look takes some three seconds."""
    def look_again():
        global seen
        if done():
            return True
        seen = None
        return False
    return until(look_again, within)


def wait(*texts, within=15):
    return on_screen(lambda: all(map(find, texts)), within)


def touch(*args):
    global seen
    seen = None
    adb("shell", "input", *map(str, args))


def drag(start, end):
    """A finger that goes from one point to another and stops where it arrives, as a person's does: what it moves while
    it is lifted doesn't count, and in a swipe on a slow emulator that is a fifth of the way."""
    half = tuple((a + b) // 2 for a, b in zip(start, end))
    for what, where in (("DOWN", start), ("MOVE", half), ("MOVE", end), ("MOVE", end), ("MOVE", end), ("UP", end)):
        touch("motionevent", what, *where)
        time.sleep(0.2)
    # The next one starts from where this one left things, which needs a frame.
    time.sleep(1.5)


def centre(box):
    return (box[0] + box[2]) // 2, (box[1] + box[3]) // 2


def tap(text, near=None, ms=60):
    """Touches the text; with [near], the one of these texts at the height of that other text."""
    box = find(text)
    if not box:
        raise Unseen(f"{text} is not on the screen, but: {words()}")
    if near:
        height = centre(find(near))[1]
        box = min((box for names, box in screen() if text in names), key=lambda box: abs(centre(box)[1] - height))
    touch("swipe", *centre(box) * 2, ms)


def go(do, *texts, fault=Unseen, within=15):
    """Does something that brings these texts on the screen; twice if needed, because a slow emulator loses touches."""
    for _ in range(2):
        do()
        if wait(*texts, within=within):
            return
    raise fault(f"{' and '.join(texts)} did not come on the screen, but: {words()}")


def bring(text):
    """Scrolls down until the text is on the screen, away from the bar at the bottom. Slowly: with a frame a second, a
    finger that takes half a second moves the page by a tenth of its way."""
    still = 0
    for _ in range(12):
        before = screen()
        if find(text) and centre(find(text))[1] < 2200:
            return
        touch("swipe", 540, 1900, 540, 700, 1500)
        time.sleep(1)
        # Not at once: the first one that moves nothing may have been lost.
        still = still + 1 if screen() == before else 0
        if still == 2:
            break
    if not find(text):
        raise Unseen(f"{text} is not on this page. At its end: {words()}")


# What a finger needs of something that is pushed, however small it is drawn: 48 dp each way, in the pixels of the emulator.
FINGER = 126


def finger_room(*names):
    """These things that are pushed have room for a finger, as uiautomator has them: said for each, in pixels."""
    boxes = {name: find(name) for name in names}
    small = {name: box for name, box in boxes.items() if not box or min(box[2] - box[0], box[3] - box[1]) < FINGER}
    if small:
        raise Wrong(f"too small for a finger, which needs {FINGER} px each way: {small}")
    return ", ".join(f"{name} {box[2] - box[0]} by {box[3] - box[1]} px" for name, box in boxes.items())


def read_aloud(text):
    """What a switch or a choice with this text in it says of itself to who has the screen read aloud, as uiautomator
    has it: "on", "off", or None if it says nothing. The state is on the thing that is touched, around the text."""
    box = find(text)
    if not box:
        raise Unseen(f"{text} is not on the screen, but: {words()}")
    x, y = centre(box)
    for node in ui.dump():
        around = list(map(int, re.findall(r"\d+", node.get("bounds", ""))))
        if node.get("package") != APP or len(around) != 4 or not (around[0] <= x <= around[2] and around[1] <= y <= around[3]):
            continue
        if node.get("checkable") == "true" or node.get("selected") == "true":
            return "on" if "true" in (node.get("checked"), node.get("selected")) else "off"
    return None


def colours(raw=None):
    """Some points of the screen between the two bars, or of a picture of it that screencap has given. Two pictures of the
    same theme are less than 10 apart, two themes more than 40, and one theme with other things on the Home up to 25."""
    raw = raw or adb("exec-out", "screencap", binary=True)
    if len(raw) < 1000:
        raise Unseen("the emulator gives no picture")
    wide, high = struct.unpack("<II", raw[:8])
    start = len(raw) - wide * high * 4
    points = [start + (y * wide + x) * 4 for y in range(160, high - 160, 40) for x in range(20, wide, 40)]
    return [raw[at + i] for at in points for i in range(3)]


def apart(some, others):
    return sum(abs(a - b) for a, b in zip(some, others)) / len(some)


def lights(*boxes):
    """How light the screen is in each of these boxes, from 0 for black to 1 for white."""
    raw = adb("exec-out", "screencap", binary=True)
    if len(raw) < 1000:
        raise Unseen("the emulator gives no picture")
    wide, high = struct.unpack("<II", raw[:8])
    start = len(raw) - wide * high * 4
    found = []
    for left, top, right, bottom in boxes:
        points = [start + (y * wide + x) * 4 for y in range(top, bottom, 8) for x in range(left, right, 8)]
        found.append(sum(0.2126 * raw[at] + 0.7152 * raw[at + 1] + 0.0722 * raw[at + 2] for at in points) / len(points) / 255)
    return found


def picture(name):
    """Taken when two in a row are the same: without a graphics card the emulator draws about a frame a second. And
    again, if in the end there was Android's window about an app that hangs."""
    global seen
    for _ in range(3):
        last = None
        for _ in range(12):
            now = adb("exec-out", "screencap", "-p", binary=True)
            if now == last:
                break
            last = now
            time.sleep(0.8)
        (OUT / f"{name}.png").write_bytes(last or b"")
        seen = list(ui.nodes())
        try:
            if not close_window():
                break
        except Wrong:
            break  # It is myGlass: health() says so, and why.


# The app.

def running():
    return adb("shell", "pidof", APP).strip()


def settings():
    """What myGlass saved. A value that is still the first one is not in the file."""
    for _ in range(5):
        try:
            return json.loads(adb("shell", "cat", SETTINGS))
        except ValueError:
            time.sleep(0.4)
    raise Wrong("settings.json is not there, or can't be read")


def theme_of(saved):
    return saved.get("theme", "dark")


def widgets(saved):
    return [tile["widget"] for tile in saved.get("home", {}).get("tiles", []) if tile.get("widget")]


def saves(do, done, what):
    """Does something that myGlass must save, twice if needed."""
    for again in (False, True):
        try:
            do()
        except Unseen:
            if not again:
                raise
            break
        if until(lambda: done(settings())):
            return
    raise Wrong(f"{what} is not in settings.json")


def first_time(apk=None):
    """The APK, or another one, on a phone that never had it, in Italian, and as the Home."""
    global pid
    pid = ""
    install(apk)
    adb("shell", f"cmd locale set-app-locales {APP} --user 0 --locales it-IT")
    adb("shell", f"cmd role add-role-holder android.app.role.HOME {APP} 0")


def made():
    """How many times Android made a MainActivity, a new one or the one there was again. Its tag is chosen by logcat
    itself, with no grep."""
    return adb("shell", "logcat -d -b events -s wm_on_create_called").count(f"{APP}.MainActivity")


def told_to_all():
    """What Android told every app that has changed, each time that it did, as a number of its log: -2147483648 is what
    apps draw with, the colours and the bars; 1073741824 is how large the letters are."""
    return re.findall(r"configuration_changed: (-?\d+)", adb("shell", "logcat -d -b events -s configuration_changed"))


def repainted():
    """How many times Android did."""
    return len(told_to_all())


def launch():
    """What the icon of myGlass does in another launcher, or the button that opens it once installed."""
    global pid, seen
    adb("shell", "am", "start", "-W", "-a", "android.intent.action.MAIN", "-c", "android.intent.category.LAUNCHER",
        "-f", "0x10200000", "-n", f"{APP}/{APP}.MainActivity")
    pid, seen = pid or running(), None


def homes():
    """The MainActivity that Android has, from the top: {task: its type}. The type is home for the one that the Home
    button opens, standard for the one of the icon."""
    dump = adb("shell", "dumpsys", "activity", "activities")
    types = dict(re.findall(r"Task\{\S+ #(\d+) type=(\w+)", dump))
    return {task: types.get(task, "unknown") for task in re.findall(rf"ActivityRecord\{{\S+ u0 {re.escape(APP)}/\.MainActivity t(\d+)", dump)}


def say_homes():
    return "MainActivity: " + (", ".join(f"one in task {task} ({type})" for task, type in homes().items()) or "none")


def install(apk=None):
    """The APK, or another one, over the one that is there, if there is one. Then another app is opened first, as when an
    update comes from a store: with the Home on the screen Android 17 may start it again from the APK that is going away.
    It ends there, before any code of myGlass, and Android asks again which Home to use.

    Not this version if it asks of Android, or opens to the other apps, anything but what .github/apk_guard.txt says: the
    Release would not let it out."""
    refused = "" if apk else apk_guard.refused(APK)
    if refused:
        raise Wrong(refused)
    if adb("shell", "pm", "path", APP).strip():
        adb("shell", "am", "start", "-W", "-a", "android.settings.SETTINGS")
        if not until(lambda: front() == "com.android.settings", 20):
            raise Unseen(f"Android's settings did not open before the update. In front: {front()}")
    done = subprocess.run(["adb", "install", "-r", apk or APK], capture_output=True, text=True, timeout=120)
    if "Success" not in done.stdout:
        raise Wrong(f"Android refused the APK: {(done.stdout + done.stderr).strip()[-300:]}")


def restart(end=lambda: adb("shell", "am", "force-stop", APP), begin=lambda: touch("keyevent", "KEYCODE_HOME")):
    """Ends myGlass, and waits for it to come back: it is the Home."""
    global pid, seen
    old = running()
    end()
    begin()
    back = until(lambda: running() not in ("", old), 30)
    pid, seen = running(), None
    if not back:
        raise Wrong("it did not start again")


def start_with(saved, *begin):
    """Settings written by hand, and myGlass started again with them, with the Home button or as [begin] says. It is held
    still while they are written, so that it can't write its own over them. (Not a force-stop: that takes the wallpaper
    away.)"""
    old = running()
    restart(lambda: adb("shell", f"kill -STOP {old}; cat > {SETTINGS}; kill -9 {old}", input=json.dumps(saved)), *begin)


def home(fault=Unseen):
    go(lambda: touch("keyevent", "KEYCODE_HOME"), "Cerca", fault=fault, within=20)


def edit():
    """The Home while it is changed, with its buttons: held where there is nothing, beside the search. Two of them are
    only a sign, and are known by what they say to who can't see them."""
    if find("Fine") and find("Widget"):
        return
    if not find("Cerca"):
        home()
    y = centre(find("Cerca"))[1]
    go(lambda: touch("swipe", 150, y, 150, y, 1200), "Fine", "Widget", "Aspetto")


def look():
    if find("Aspetto") and find("Chiudi"):
        return
    edit()
    go(lambda: tap("Aspetto"), "Aspetto", "Chiudi")


def second_page(fault=Unseen):
    if find("Cerca") and find(DIAL):
        return
    if not find("Cerca"):
        home()
    y = centre(find("Cerca"))[1]
    go(lambda: touch("swipe", 960, y, 120, y, 1500), DIAL, fault=fault)


# The steps.

def welcome(when, its_home=True):
    """The welcome, that the first time is there by itself with its themes, and not Aspetto: the card in the middle and
    those beside it, which are two, or one where the theme in use is at an end of the row. Where myGlass is the Home its
    button begins, and nothing is in the place of Non ora; where it is not, the button asks Android for that, and Non ora
    is there."""
    global seen
    seen = None
    if not on_screen(lambda: find(WELCOME) and middle_card() and sum(1 for card in CARDS if find(card)) >= 2, 60):
        raise Wrong(f"{when}, the welcome is not there with its themes. {say_homes()}. On the screen: {words()}")
    if find("Chiudi"):
        raise Wrong(f"{when}, Aspetto is there with the welcome. On the screen: {words()}")
    buttons = [word for word in (BEGIN, BE_HOME, BE_HOME_SHORT, LATER) if find(word)]
    if buttons != ([BEGIN] if its_home else [next((word for word in buttons if word in (BE_HOME, BE_HOME_SHORT)), BE_HOME), LATER]):
        raise Wrong(f"{when}, with myGlass {'' if its_home else 'not '}the Home, the welcome has the buttons {buttons or 'none'}. On the screen: {words()}")


def middle_card():
    """Which card of the welcome is in the middle of the screen, by what it says to who can't see it; None while one is
    on its way there."""
    return next((card for card in CARDS if find(card) and abs(centre(find(card))[0] - 540) < 60), None)


def to_middle(card, theme, move=None):
    """A card of the welcome is brought to the middle, by a touch on it or as [move] says, a second time if the first is
    lost: then its theme is put on, which is what is saved."""
    before = middle_card()
    for _ in range(2):
        (move or (lambda: tap(card)))()
        if on_screen(lambda: middle_card() not in (before, None), 15):
            break
    if middle_card() != card:
        raise Wrong(f"{card} did not come to the middle of the welcome, but {middle_card()}. On the screen: {words()}")
    if not until(lambda: theme_of(settings()) == theme, 20):
        raise Wrong(f"{card} is in the middle of the welcome, and the theme that is saved is {theme_of(settings())}")


def past_welcome(do, when):
    """Does what closes the welcome, twice if needed: then the Home is there alone, which is in the tree under it before."""
    for _ in range(2):
        do()
        if on_screen(lambda: find("Cerca") and not find(WELCOME), 20):
            return
    raise Wrong(f"{when}, the welcome did not go. {say_homes()}. On the screen: {words()}")


def another_home():
    """The Home button, that opens another MainActivity than the icon did."""
    for _ in range(2):
        touch("keyevent", "KEYCODE_HOME")
        if until(lambda: "home" in homes().values()):
            return
    raise Unseen(f"the Home button did not open another MainActivity. {say_homes()}")


def closed(when):
    global seen
    seen = None
    if not on_screen(lambda: find("Cerca") and not find("Chiudi") and not find(WELCOME), 20):
        raise Wrong(f"{when}, there is not the Home alone. {say_homes()}. On the screen: {words()}")


def opened():
    """Gets a group ready that begins after first-run: myGlass started for the first time, Scuro chosen in the welcome
    and the welcome closed, as that check leaves them. What it looks at on the way is not looked at here."""
    launch()
    welcome("At the first start")
    to_middle(CARDS[2], "dark")
    past_welcome(lambda: find(BEGIN) and tap(BEGIN), "With Comincia")
    another_home()
    closed("Closed, and with the Home button")


def first_run():
    """The welcome on a light phone, in the place of Aspetto: Chiaro in the middle, and on; another theme chosen with a
    finger and with a touch; and then the Home, with its widgets and that theme. What the screen has as soon as Android
    says that the first frame is drawn is in first-run-first.png, to be looked at: the welcome, and not an empty window."""
    launch()
    first = adb("exec-out", "screencap", binary=True)
    if len(first) > 1000:
        (OUT / "first-run-first.png").write_bytes(packed(first))
    welcome("At the first start")
    picture("first-run-look")
    if not all(map(find, CARDS)):
        raise Wrong(f"on a light phone the welcome begins with Chiaro in the middle and a theme beside it on each side. On the screen: {words()}")
    order = sorted(CARDS, key=lambda card: centre(find(card))[0])
    if order != list(CARDS) or middle_card() != CARDS[1]:
        raise Wrong(f"on a light phone the welcome has its themes as {', '.join(order)}, with {middle_card()} in the middle")
    if theme_of(settings()) != "light":
        raise Wrong(f"on a light phone the first theme is {theme_of(settings())}, and not light")
    # A finger that slides the one in the middle away, and stops; then a touch on the one at the side, and on the other.
    y = centre(find(CARDS[1]))[1]
    to_middle(CARDS[2], "dark", lambda: drag((840, y), (140, y)))
    picture("first-run-chosen")
    to_middle(CARDS[1], "light")
    to_middle(CARDS[2], "dark")
    past_welcome(lambda: find(BEGIN) and tap(BEGIN), "With Comincia")
    missing = [name for name in ("Orologio grande", "Batteria", "Oggi") if not find(name)]
    if missing or not settings().get("home", {}).get("dock"):
        raise Wrong(f"the first Home has no {', '.join(missing) or 'dock'}")
    if theme_of(settings()) != "dark" or settings().get("welcome"):
        raise Wrong(f"past the welcome the theme is {theme_of(settings())}, and the welcome is {'still' if settings().get('welcome') else 'no longer'} to be shown")
    another_home()
    closed("Closed, and with the Home button")


def first_run_home():
    """Before the welcome is closed: the Home button, which opens another MainActivity than the icon did; larger letters,
    for which Android makes the activity again; what it puts over every app, for which it does not have to; and the end
    of the process. The welcome must be there each time, until it is closed in one of them."""
    global pid
    adb("uninstall", APP)
    first_time()
    settle(60)
    launch()
    welcome("At the first start")
    icon = homes()
    another_home()
    welcome("With the Home button")
    picture("first-run-home-second")
    both, first = homes(), settings().get("home")

    # An overlay on Android's own resources, as for the other navigation bar, is also how it takes the colours of a
    # new wallpaper: it does that by itself a few seconds after it starts, and when the user chooses one from Aspetto.
    # The Home takes it as it is: made again, it would lose what the user is doing in it.
    larger, bar = "settings put system font_scale {}", "cmd overlay enable-exclusive --category com.android.internal.systemui.navbar.{}"
    for what, there, back, sign in (("the letters", larger.format(1.15), larger.format(1.0), made), ("the navigation bar", bar.format("threebutton"), bar.format("gestural"), repainted)):
        homes_made = made()
        try:
            for change in (there, back):
                before = sign()
                adb("shell", change)
                if not until(lambda: sign() > before, 20):
                    raise Unseen(f"nothing that Android writes says that it changed {what}")
        finally:
            adb("shell", back)
        welcome(f"After Android changed {what}")
        if sign is repainted and made() != homes_made:
            raise Wrong(f"Android made the Home again for {what}")

    old, pid = running(), ""
    adb("shell", "am", "force-stop", APP)
    launch()
    welcome("After the end of the process")
    if pid == old:
        raise Unseen("the process did not end")
    picture("first-run-home-restart")

    # The Home button again: it may only bring to the Home from the other one, and there it closes the welcome. The Home
    # is in the tree under it: what tells the one from the other is the line of the welcome.
    past_welcome(lambda: touch("keyevent", "KEYCODE_HOME"), "With the Home button")
    closed("With the Home button on the welcome")
    launch()
    closed("Closed in the Home, and opened from the icon")
    restart()
    closed("Closed, and after the end of the process")
    again = json.dumps(settings() | {"welcome": True})
    adb("shell", f"cat > {SETTINGS}", input=again)
    pid = ""
    adb("shell", "am", "force-stop", APP)
    launch()
    welcome("With settings.json as if it was not closed")
    # The theme that a new install had before the welcome, for the checks after this one.
    to_middle(CARDS[2], "dark")
    # Where myGlass is the Home, Back is Comincia.
    touch("keyevent", "KEYCODE_BACK")
    closed("With Back on the welcome")
    if settings().get("home") != first:
        raise Wrong("the first Home was made again")
    tasks = lambda some: ", ".join(f"{task} ({type})" for task, type in some.items())
    return f"From the icon it was in task {tasks(icon)}, with the Home button in {tasks(both)}"


# Android's question about the Home, in the language of the emulator: its two buttons, and what it offers from the second
# time on, written with an apostrophe of either kind. Within how many milliseconds an answer that is no comes from Android
# itself, and not from a person, for the welcome: as it is written in ui/Welcome.kt.
NO_HOME, YES_HOME = "Cancel", "Set as default"
NEVER_AGAIN = re.compile(r"don.t ask again", re.I)
UNASKED = int(re.search(r"ANSWERED_UNASKED = (\d+)L", Path("app/src/main/java/io/github/sirionero/myglass/ui/Welcome.kt").read_text())[1])


def home_answers():
    """What myGlass wrote of each answer of Android about the Home: (milliseconds, yes or no), the last at the end."""
    return [(int(ms), what) for ms, what in re.findall(r"Android answered about the Home in (\d+) ms: (yes|no)", adb("shell", "logcat", "-d", "-s", "myGlass:I"))]


def asked_home():
    """With another Home on the phone the welcome has the button that asks Android for it, and Non ora. Non ora is the Home
    of myGlass as an app, and the welcome is gone; Back leaves the app, and the welcome is there the next time. Asked, Android
    puts its question, a person says no, and the welcome is there as it was; the second time Android offers not to ask again,
    and that is ticked: first with its Cancel, then with its other button, which says no for good once it is ticked. From
    then on Android says no by itself, at once: the welcome opens Android's page where the Home is chosen, myGlass is chosen
    there, and once that page has gone, by itself or with Back, the welcome goes into the Home by itself. How long each
    answer took is what myGlass writes in the log."""
    said = adb("shell", "cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME")
    another = [package for package in re.findall(r"^\s*([\w.]+)/\S+\s*$", said, re.M) if package not in (APP, PHONE_SETTINGS[1])]
    if not another:
        raise Unseen(f"there is no other Home on the phone: {said.strip()}")
    default = lambda whose: adb("shell", f"cmd role add-role-holder android.app.role.HOME {whose} 0")
    holds = lambda: APP in adb("shell", "cmd role get-role-holders --user 0 android.app.role.HOME")
    saved, asked, told, ways, page, stayed = settings(), 0, [], [], None, False
    try:
        default(another[0])
        if not until(lambda: not holds(), 10):
            raise Unseen(f"{another[0]} was not made the Home")
        start_with(saved | {"welcome": True}, launch)
        welcome("With another Home", its_home=False)
        picture("first-run-ask-welcome")
        past_welcome(lambda: find(LATER) and tap(LATER), "With Non ora")
        if front() != APP or settings().get("welcome"):
            raise Wrong(f"past Non ora {front()} is in front, and the welcome is {'still' if settings().get('welcome') else 'no longer'} to be shown")

        start_with(saved | {"welcome": True}, launch)
        welcome("With another Home, once more", its_home=False)
        touch("keyevent", "KEYCODE_BACK")
        if not until(lambda: front() == another[0], 20) or not settings().get("welcome"):
            raise Wrong(f"Back on the welcome brought {front()} in front, and the welcome is {'still' if settings().get('welcome') else 'no longer'} to be shown")
        launch()
        welcome("Opened again after Back", its_home=False)

        for _ in range(5):
            before = len(home_answers())
            tap(BE_HOME if find(BE_HOME) else BE_HOME_SHORT)
            # Its question, or its page with the Home apps, which is of its settings or of what asks for permissions.
            came = lambda: "asks" if find(NO_HOME) and find(YES_HOME) else "page" if front() not in (APP, None) and find(OWN) else None
            if not on_screen(came, 20):
                late = home_answers()[before:]
                if late:
                    raise Wrong(f"Android said {late[-1][1]} by itself in {late[-1][0]} ms, after {asked} questions, and the welcome opened nothing:"
                                f" it waits for {UNASKED}. On the screen: {words()}")
                raise Unseen(f"Android neither put its question nor said anything. On the screen: {words()}")
            if came() == "page":
                page = front()
                break
            asked += 1
            never = next((box for names, box in screen() if len(box) == 4 and any(NEVER_AGAIN.fullmatch(n.strip()) for n in names)), None)
            if never and asked >= 2:
                touch("swipe", *centre(never) * 2, 60)
                time.sleep(2)
            # In the picture, the box as it is when one of the buttons is touched.
            picture(f"first-run-ask-{asked}")
            way = NO_HOME if not never or asked < 2 or f"{NO_HOME}, ticked" not in ways else YES_HOME
            ways.append(f"{way}, ticked" if never and asked >= 2 else way)
            tap(way)
            if not until(lambda: len(home_answers()) > before, 20):
                raise Wrong("Android was told no, and myGlass did not hear of it")
            if home_answers()[-1][1] != "no":
                raise Unseen(f"Android was told {ways[-1]}, and made myGlass the Home")
            told.append(home_answers()[-1][0])
            welcome(f"Android was told no {asked} times", its_home=False)
        else:
            raise Wrong(f"Android put its question {asked} times ({', '.join(ways)}), and asked again")
        alone = home_answers()[-1]
        picture("first-run-ask-settings")
        if alone[1] != "no" or alone[0] >= UNASKED:
            raise Wrong(f"the page of the Home apps opened after Android said {alone[1]} in {alone[0]} ms")
        tap(OWN)
        if not until(holds, 20):
            raise Wrong(f"myGlass was chosen on Android's page of the Home apps, and is not the Home. On the screen: {words()}")
        # The page may go by itself once a Home is chosen there; if it stays, Back leaves it.
        time.sleep(3)
        stayed = front() == page
        if stayed:
            touch("keyevent", "KEYCODE_BACK")
        if not on_screen(lambda: front() == APP and find("Cerca") and not find(WELCOME), 30):
            raise Wrong(f"back from Android's page, where myGlass is now the Home, the welcome is still there. {say_homes()}. On the screen: {words()}")
        if settings().get("welcome"):
            raise Wrong("the welcome went into the Home, and is still to be shown")
        picture("first-run-ask-home")
    finally:
        default(APP)
        if page:
            leave(page)
    home()
    return (f"Android put its question {asked} times, and the person said no in {', '.join(map(str, told))} ms ({', '.join(ways)}); then it said no"
            f" by itself in {alone[0]} ms (the welcome waits for {UNASKED}), and the welcome opened its page of the Home apps, of {page}, which"
            f" {'stayed once myGlass was chosen there, and was left with Back' if stayed else 'went by itself once myGlass was chosen there'}")


def in_list():
    """The list of the apps is over the Home, whose own search is then out of reach, and it has apps in it. The Home
    while it is changed has no search either: a swipe that begins late is a finger held down."""
    if find("Cerca") or find("Fine"):
        return False
    return bool(find(FIELD) or find("Impostazioni"))


def app_list():
    """The list of the apps, pulled up from where the Home has nothing: beside its search."""
    for _ in range(2):
        home()
        y = centre(find("Cerca"))[1]
        touch("swipe", 150, y, 150, y - 1000, 1500)
        if on_screen(in_list):
            return
    raise Unseen(f"the list of the apps did not open. On the screen: {words()}")


def own_icon():
    """The icon of myGlass in the list of the apps, in sight. If the list ends without it, that is what went wrong."""
    try:
        bring(OWN)
    except Unseen as unseen:
        if in_list():
            raise Wrong(f"myGlass is not among the apps. {unseen}")
        raise


def opens_look(where, before):
    """The icon of myGlass, touched: Aspetto must open there, in the MainActivity there was. A touch can be lost, or
    come as a long one, which opens the menu: then the next one closes that."""
    for _ in range(3):
        tap(OWN)
        if wait(*THEMES, within=12) or not find(OWN):
            break
    if not wait("Aspetto", "Chiudi", within=20):
        raise Wrong(f"{where}, the icon of myGlass did not open Aspetto. {say_homes()}. On the screen: {words()}")
    if homes() != before:
        raise Wrong(f"{where}, the icon of myGlass started another MainActivity. {say_homes()}")


def own_entry():
    """Whoever made myGlass the Home looks for it among the apps. Its icon there opens Aspetto in the Home that is on
    the screen: started as another app is, it would be a second MainActivity, in a task of its own."""
    first = settings().get("home", {})
    put = [key for key in [tile.get("app") for tile in first.get("tiles", [])] + first.get("dock", []) if key and key.startswith(f"{APP}/")]
    if put:
        raise Wrong(f"the Home has the icon of myGlass, that nobody put there: {', '.join(put)}")
    # Only the Home's MainActivity is left: the one of the icon, which the steps before opened as another launcher
    # does, is where a second one would go unseen.
    restart()
    app_list()
    before = homes()
    if list(before.values()) != ["home"]:
        raise Unseen(f"after a restart there is not one MainActivity alone, the Home's. {say_homes()}")
    own_icon()
    picture("own-entry-list")
    opens_look("In the list of the apps", before)
    picture("own-entry-look")
    # Closed, it leaves the Home, and not the list it was opened from.
    for _ in range(2):
        if find("Chiudi"):
            tap("Chiudi")
        if on_screen(lambda: find("Cerca") and not find("Chiudi")):
            return
    raise Wrong(f"With Aspetto closed there is not the Home alone. On the screen: {words()}")


def own_menu():
    """The menu of the icon of myGlass in the list of the apps, where it is held for it."""
    app_list()
    own_icon()
    for _ in range(3):
        tap(OWN, ms=900)
        if wait("Informazioni app", within=10):
            return
    raise Unseen(f"the menu of the icon of myGlass did not open. On the screen: {words()}")


def own_entry_home():
    """Held, the icon of myGlass has the menu of every app. Put on the Home from there, it opens Aspetto as it does in
    the list. It stays on the Home for the steps that follow."""
    own_menu()
    before = homes()
    missing = [choice for choice in ("Aggiungi alla Home", "Informazioni app", "Disinstalla") if not find(choice)]
    if missing:
        raise Wrong(f"the menu of the icon of myGlass has no {', '.join(missing)}")
    picture("own-entry-menu")
    tiles = lambda saved: [tile for tile in saved.get("home", {}).get("tiles", []) if (tile.get("app") or "").startswith(f"{APP}/")]
    saves(lambda: tap("Aggiungi alla Home"), tiles, "the icon of myGlass on the Home")
    if not wait("Cerca"):
        raise Unseen(f"the Home did not come back from the list of the apps. On the screen: {words()}")
    if not wait("Cerca", OWN):
        if not tiles(settings()):
            raise Wrong("the icon of myGlass was put on the Home, and then taken away")
        raise Wrong(f"the icon of myGlass is on the Home, and the Home did not go to its page. On the screen: {words()}")
    picture("own-entry-tile")
    opens_look("On the Home", before)


def front(activities=None):
    """The package of the app in front: the first activity that Android says is resumed, from the top, or else the
    one of the window that has the focus. None while an app is on its way there."""
    activities = activities or adb("shell", "dumpsys", "activity", "activities")
    found = re.search(r"^ *(?:topResumedActivity=|ResumedActivity: )ActivityRecord\{\S+ u\d+ ([\w.]+)/", activities, re.M)
    found = found or re.search(r"mCurrentFocus=Window\{\S+ u\d+ ([\w.]+)/", adb("shell", "dumpsys window | grep mCurrentFocus="))
    return found[1] if found else None


def opens(where, name, touch_it, package):
    """Something touched that must open that app: Android must have an activity of it, and myGlass must not be in
    front any more. Not that very activity in front: an app may begin by asking for a permission, with a window that
    is of Android. A touch can be lost, or come as a long one, which opens a menu that the next one closes.

    Meanwhile Android is asked to go there ten times slower, and what is on the screen is kept: nothing is asked of
    those pictures, they are the only way to see here where an app opens from."""
    def there():
        activities = adb("shell", "dumpsys", "activity", "activities")
        return bool(re.search(rf"ActivityRecord\{{\S+ u\d+ {re.escape(package)}/", activities)) and front(activities) not in (APP, None)

    pace = "transition_animation_scale"
    usual = adb("shell", "settings", "get", "global", pace).strip()
    for _ in range(3):
        adb("shell", "settings", "put", "global", pace, "10")
        try:
            touch_it()
            for at in range(1, 6):
                (OUT / f"{name}-{at}.png").write_bytes(adb("exec-out", "screencap", "-p", binary=True))
                time.sleep(0.5)
        finally:
            adb("shell", "settings", *(("put", "global", pace, usual) if re.fullmatch(r"[\d.]+", usual) else ("delete", "global", pace)))
        # Another app in front is an answer too, and touching again would not change it.
        if until(lambda: there() or front() not in (APP, None), 20):
            break
    if not until(there, 20):
        raise Wrong(f"{where}, the app did not open: Android has no activity of {package}, or in front there is still myGlass. In front: {front()}. On the screen: {words()}")
    picture(name)
    home()


def docked():
    """The boxes of the icons of the dock, from the left: they show no name, and are known by their place, under the search."""
    pill = find("Cerca")
    return sorted((box for names, box in screen() if names and len(box) == 4 and box[1] >= pill[3]), key=lambda box: box[0]) if pill else []


def apps_open():
    """Another app opens from each of the three places that have its icon: the dock, the Home, the list of the apps.
    How it comes in is up to Android, and here can only be looked at in the pictures: what is asked is that it
    opens."""
    home()
    if front() != APP:
        said = adb("shell", "dumpsys activity activities | grep -E 'ResumedActivity' | head -n 4; dumpsys window | grep mCurrentFocus=")
        raise Unseen(f"with the Home on the screen, Android says that in front there is {front()}: {' | '.join(said.split())[:400]}")
    first = settings().get("home", {})
    dock = [key.split("/")[0] for key in first.get("dock", [])]
    if not dock or not any((tile.get("app") or "").startswith(f"{CLOCK[1]}/") for tile in first.get("tiles", [])):
        raise Unseen(f"the Home has no dock, or not the clock of the emulator: {dock}, {[tile.get('app') for tile in first.get('tiles', [])]}")

    def first_in_dock():
        for box in docked()[:1]:
            touch("swipe", *centre(box) * 2, 60)

    # Not tap: what is touched may be gone, when the touch before only seemed lost.
    named = lambda label: lambda: find(label) and touch("swipe", *centre(find(label)) * 2, 60)
    opens("In the dock", "apps-open-dock", first_in_dock, dock[0])
    opens("On the Home", "apps-open-home", named(CLOCK[0]), CLOCK[1])
    app_list()
    bring(CALENDAR[0])
    opens("In the list of the apps", "apps-open-list", named(CALENDAR[0]), CALENDAR[1])
    if front() != APP:
        raise Unseen(f"the Home did not come back in front, but {front()}")
    # Apps.launch says so when Android refuses the rectangle of the icon: then the app opens as it did before.
    if "without its animation" in adb("shell", "logcat", "-d", "-s", "myGlass:W"):
        raise Wrong("the apps opened, but not from their icon: see log.txt")
    return f"From the dock {dock[0]}, from the Home {CLOCK[1]}, from the list {CALENDAR[1]}"


# The widgets of the other apps.

def guests(saved):
    """The tiles of the Home with a widget of another app."""
    return [tile for tile in saved.get("home", {}).get("tiles", []) if tile.get("guest")]


def guest_tile(saved=None, id=None):
    """The tile of the widget that these steps are about, or of another one, as it is saved, or None."""
    return next((tile for tile in guests(saved or settings()) if tile["id"] == (id or guest.get("tile"))), None)


def kept():
    """The widgets that Android keeps for myGlass: {id: the provider, or None if Android gave the id no widget}."""
    said = adb("shell", "dumpsys", "appwidget")
    (OUT / "appwidget.txt").write_text(said)
    found = re.findall(r"\] id=(\d+)\s+host=HostId\{([^}]*)\}(?:\s+provider=ProviderId\{[^\n]*?cmp:ComponentInfo\{([^}]*)\})?", said)
    return {int(id): provider or None for id, host, provider in found if host.endswith(f"pkg:{APP}")}


def provides(package):
    """The widgets that Android says this app offers, as it wrote them the last time kept() asked."""
    return re.findall(rf"provider ProviderId\{{[^\n]*cmp:ComponentInfo\{{({re.escape(package)}/[^}}]*)\}}", (OUT / "appwidget.txt").read_text())


def need_guest():
    if not guest:
        raise Unseen("there is no widget of another app on the Home: host-add, or what gets this group ready, put none")


def to_offers():
    """The page of the widgets, on those of the other apps: those of myGlass, with the button to make one, give way."""
    edit()
    go(lambda: tap("Widget"), "Nuovo widget", GUESTS)
    for _ in range(2):
        tap(GUESTS)
        if on_screen(lambda: not find("Nuovo widget"), 10):
            return
    raise Unseen(f"{GUESTS} did not bring the widgets of the other apps. On the screen: {words()}")


def offered(app, package, like="", widest=False):
    """Brings in sight the widgets that [app] offers, in the list of them, and says one as its row does: the words of
    the row, the name of the widget, its cells. One with [like] in its name, if there is; or the [widest] of them."""
    kept()
    if not provides(package):
        raise Unseen(f"Android says that {package} offers no widget on this emulator")
    try:
        bring(app)
    except Unseen as unseen:
        raise Wrong(f"{app} is not among the apps with widgets, and Android says it offers {provides(package)}. {unseen}")
    # Each widget of the list says its name and the cells it takes. Those of an app are under its name, as many as
    # the number beside the name says: under them there may be those of the next app.
    offer = re.compile(r"(.+), (\d+) × (\d+)")

    def offers():
        name = find(app)
        if not name:
            return []
        y = centre(name)[1]
        many = next((int(n) for names, box in screen() if len(box) == 4 and abs(centre(box)[1] - y) < 40 for n in names if n.isdigit()), 9)
        found = [(match, box) for names, box in screen() if len(box) == 4 for match in map(offer.fullmatch, names) if match]
        return sorted((row for row in found if row[1][1] > y), key=lambda row: row[1][1])[:many]

    def higher():
        """The name of the app goes up the screen, which leaves room for what is under it."""
        for _ in range(2):
            y = centre(find(app))[1]
            if y <= 900:
                return
            touch("swipe", 540, y, 540, 600, 1500)
            time.sleep(1)

    higher()
    if not on_screen(offers, 6):
        # With many widgets on the phone each app opens on its own.
        tap(app)
        if not on_screen(offers, 12):
            higher()
            if not on_screen(offers, 12):
                raise Wrong(f"touched, {app} shows no widget in the list. On the screen: {words()}")
    rows = offers()
    match = next((match for match, _ in rows[:2] if like and like in match[1].lower()), rows[0][0])
    if widest:
        match = max((match for match, _ in rows), key=lambda match: int(match[2]))
    bring(match[0])
    return match[0], match[1], (int(match[2]), int(match[3]))


def puts(do, done, what):
    """Does something that puts a widget of another app on the Home, through Android's question, whether myGlass may
    show them: the first time it asks, and the answer here is yes, always. True if it asked."""
    asked = False
    for again in (False, True):
        try:
            do()
        except Unseen:
            if not again:
                raise
        end = time.monotonic() + 40
        while time.monotonic() < end:
            if done(settings()):
                return asked
            yes = views(resource_id="android:id/button1", package="com.android.settings")
            if not yes:
                time.sleep(1)
                continue
            if not asked:
                always = views(resource_id="android:id/alwaysUse", checked="false")
                if always:
                    touch("swipe", *centre(always[0]) * 2, 60)
            asked = True
            touch("swipe", *centre(yes[0]) * 2, 60)
            end = time.monotonic() + 40
            # Not again at once: as soon as Android has heard, where its button was there is the Home.
            until(lambda: done(settings()), 8)
    raise Wrong(f"{what} is not in settings.json. On the screen: {words()}")


def tile_page(id, there, fault=Unseen):
    """The page of the Home with that tile, which is on the screen when [there] says so."""
    global seen
    seen = None
    if find("Cerca") and there():
        return
    for _ in range(2):
        home()
        tile = guest_tile(id=id)
        if not tile:
            raise fault(f"the tile {id} of a widget of another app is not in settings.json")
        y = centre(find("Cerca"))[1]
        for _ in range(tile.get("page", 0)):
            touch("swipe", 960, y, 120, y, 1500)
            time.sleep(2)
        if on_screen(lambda: find("Cerca") and there(), 10):
            return
    raise fault(f"the page of the Home with the tile {id} did not come. On the screen: {words()}")


def guest_page(text=None, fault=Unseen):
    """The page of the Home with the tile of the widget of these steps, known on the screen by its name, or by [text]."""
    tile_page(guest["tile"], lambda: find(text or guest["label"]), fault)


def drawn(when):
    """The widget is in its tile with what it shows: Android made its views there, and they are of its app. And
    Android keeps it for myGlass, under the id that is saved."""
    if find(PUT_BACK):
        raise Wrong(f"{when}, the tile waits for its widget to be put back")
    if not until(lambda: views(package=CLOCK[1]), 40):
        raise Wrong(f"{when}, the tile of the widget is on the Home, but nothing of {CLOCK[1]} is drawn in it. On the screen: {words()}")
    tile, now = guest_tile(), kept()
    if not tile or tile["guest"].get("id", 0) != guest["id"]:
        raise Wrong(f"{when}, the tile is saved as {tile}, and not with the widget {guest['id']}")
    if now.get(guest["id"]) != guest["provider"].split("#")[0]:
        raise Wrong(f"{when}, the tile has the widget {guest['id']} of {guest['provider']}, and Android keeps for myGlass {now}")
    if set(now) - {guest["id"]}:
        raise Wrong(f"{when}, Android keeps for myGlass widgets that no tile has: {now}")


def drawn_views():
    """The views that the widget of the clock writes in, as Android lists those of the Home: each has a number of its
    own, and another one is another view. myGlass itself draws its words without any view."""
    return set(re.findall(r"android\.widget\.Text\w+\{(\w+)", adb("shell", "dumpsys", "activity", f"{APP}/{APP}.MainActivity")))


def wears(id):
    """Starts myGlass again with one of its themes on, as what is saved says; None is Scuro, which is not written. Not from
    the card of the theme in Aspetto, which other steps touch: this is to see something else under that theme."""
    saved = settings()
    if saved.get("theme") == id:
        return
    if id:
        saved["theme"] = id
    else:
        saved.pop("theme", None)
    adb("shell", f"cat > {SETTINGS}", input=json.dumps(saved))
    restart()
    home()


def leave(package):
    """Takes away the task of an app that a step opened, as a swipe on it among the recent apps does: the steps that
    follow find the phone as it was."""
    activities = adb("shell", "dumpsys", "activity", "activities")
    for task in sorted(set(re.findall(rf"ActivityRecord\{{\S+ u\d+ {re.escape(package)}/\S+ t(\d+)", activities))):
        adb("shell", "am", "stack", "remove", task)


def emulator(*words):
    """Tells the emulator itself something, as its console takes it; what comes back is what went wrong, if anything."""
    done = subprocess.run(["adb", "emu", *words], capture_output=True, timeout=60, encoding="utf-8", errors="replace")
    return (done.stdout + done.stderr).strip()


def clock():
    """The time of the emulator now, as logcat takes it."""
    return adb("shell", "date '+%m-%d %H:%M:%S.000'").strip()


def written(since, wanted):
    """The lines that Android wrote after [since], a time of the emulator, with [wanted] in them. Chosen here: they are
    few, and the grep of the emulator crashes."""
    try:
        log = adb("shell", f"logcat -d -b main,system,events,crash -t '{since}'")
    except subprocess.TimeoutExpired:
        return ""
    return "".join(line for line in log.splitlines(True) if re.search(wanted, line))


def crashed(package, since):
    """How another app crashed after [since], as Android wrote it; or None."""
    lines = written(since, r" AndroidRuntime *:| DEBUG *:").splitlines()
    for at, line in enumerate(lines):
        if f"Process: {package}," in line or f">>> {package} <<<" in line:
            return " | ".join(re.sub(r"^.*?(AndroidRuntime|DEBUG) *: +", "", one).strip() for one in lines[at + 1:at + 4])
    return None


def held(page, at, fault=Unseen):
    """The menu of a tile with the widget of another app, held as every tile is, on its [page] and where [at] says.
    The widget must not have that touch for itself: a tap would open its app. Once is not enough to say that it had:
    a busy emulator makes a short touch of a long one."""
    took = 0
    for _ in range(3):
        page()
        touch("swipe", *at() * 2, 900)
        if wait("Rimuovi dalla Home", within=12):
            return
        in_front = front()
        if in_front not in (APP, None):
            took += 1
            home()
            leave(in_front)
            if took == 2:
                raise Wrong(f"held twice, the widget took the touch for itself both times: in front there was {in_front}")
    raise fault(f"held, the tile of the widget did not open its menu. On the screen: {words()}")


def guest_held(fault=Unseen):
    held(guest_page, lambda: centre(find(guest["label"])), fault)


def a_guest():
    """Gets a group ready that begins after the checks that put a widget of another app on the Home: one of the
    emulator's clock, by the way of host-gone, which is the short one. A tile that waits for it is written in
    settings.json, on a page after the others, and a touch puts the widget back, through Android's question. What
    host-add and host-gone look at on their way is not looked at here."""
    saved, now = settings(), kept()
    tiles = saved.get("home", {}).get("tiles", [])
    if not tiles:
        raise Unseen("settings.json has no Home yet, to put a widget on")
    if guests(saved) or now:
        raise Unseen(f"there are widgets of other apps already: on the Home {guests(saved)}, kept by Android {now}")
    offers = provides(CLOCK[1])
    if not offers:
        raise Unseen(f"Android says that {CLOCK[1]} offers no widget on this emulator")
    # The one with the time in letters, as host-add chooses.
    provider = next((one for one in offers if "digital" in one.lower()), offers[0]) + "#0"
    page = max(tile.get("page", 0) for tile in tiles) + 1
    tiles.append({"id": "a-guest", "guest": {"id": 987654, "provider": provider}, "page": page, "row": 4, "w": 3, "h": 2})
    adb("shell", f"cat > {SETTINGS}", input=json.dumps(saved))
    restart()
    guest.update(tile="a-guest", id=0, provider=provider, cells=(3, 2))
    guest_page(PUT_BACK)
    has = lambda saved=None: (guest_tile(saved) or {}).get("guest", {}).get("id", 0)
    # The id that was written is not one of Android's: the tile is saved without it before it is given another.
    if not until(lambda: guest_tile() and not has(), 20):
        raise Unseen(f"the tile written in settings.json does not wait for its widget: it is saved as {guest_tile()}")
    puts(lambda: tap(PUT_BACK), has, "the widget put back")
    guest.update(id=has())

    def says():
        """The name of the widget, which the tile says once it has it: the tile is the smallest thing of myGlass with a
        name that is around what the clock draws."""
        things = [(node, list(map(int, re.findall(r"\d+", node.get("bounds", ""))))) for node in ui.dump()]
        theirs = [box for node, box in things if node.get("package") == CLOCK[1] and len(box) == 4]
        around = [(node["content-desc"], box) for node, box in things if node.get("package") == APP and node.get("content-desc") and len(box) == 4
                  and any(box[0] <= one[0] and box[1] <= one[1] and box[2] >= one[2] and box[3] >= one[3] for one in theirs)]
        named = min(around, key=lambda one: (one[1][2] - one[1][0]) * (one[1][3] - one[1][1]), default=None)
        if named:
            guest.update(label=named[0])
        return bool(named)

    if not until(says, 40):
        raise Unseen(f"the widget is put back as {guest['id']}, and no tile on the screen has what {CLOCK[1]} draws. On the screen: {words()}")
    drawn("Put on the Home")


def host_add():
    """A widget of the emulator's clock, from the page of the widgets to the Home. Android asks whether myGlass may
    show the widgets of other apps: yes, always.

    Under Carta, whose panels are white and let nothing through: the widgets of this clock are drawn in white, to lie
    on a wallpaper, and in the list they are seen there only on the stage that such a picture is given. The picture of
    the list is to look at that. The theme of before is put back by host-restart, which starts myGlass again anyway;
    here only if the widget did not get to the Home."""
    if guests(settings()) or kept():
        raise Unseen(f"there are widgets of other apps already: on the Home {guests(settings())}, kept by Android {kept()}")
    was = settings().get("theme")
    under = PAPER if Path(f"app/src/main/assets/themes/{PAPER}.json").exists() else was
    done = False
    try:
        wears(under)
        to_offers()
        # One with the time in letters, if it is there: it says more in a picture.
        row, label, cells = offered(*CLOCK, like="digital")
        picture("host-offers")
        asked = puts(lambda: tap(row), guests, "the widget of the clock")
        tile = guests(settings())[0]
        id, provider = tile["guest"].get("id", 0), tile["guest"].get("provider", "")
        if not id or not provider.startswith(f"{CLOCK[1]}/"):
            raise Wrong(f"the tile is saved with {tile['guest']}")
        if (tile.get("w", 1), tile.get("h", 1)) != cells:
            raise Wrong(f"the list said {cells[0]} × {cells[1]} cells, and the tile has {tile.get('w', 1)} × {tile.get('h', 1)}")
        guest.update(label=label, id=id, provider=provider, tile=tile["id"], cells=cells)
        # The Home goes to the page of the new widget, and is still being changed.
        if not wait(label, "Fine", within=20):
            raise Wrong(f"the widget is saved, but it is not on the Home. On the screen: {words()}")
        go(lambda: tap("Fine"), "Cerca", label)
        drawn("Added")
        always = f"package={APP}" in (OUT / "appwidget.txt").read_text().partition("Grants:")[2]
        done = True
        return (f"{label}, {cells[0]} × {cells[1]}: widget {id} of {provider}, added under the theme {under or 'of a new phone'}. "
                f"Android {'asked' if asked else 'did not ask'}, and {'will not' if always else 'will'} ask again")
    finally:
        if done:
            guest["theme"] = was
        else:
            # Whatever happened: the theme of before, which the steps that follow count on.
            try:
                wears(was)
            except (Wrong, Unseen, ValueError, OSError):
                pass


def host_glass():
    """Still under Carta, where the white widget of host-add would not be seen: myGlass has put a dark pane of glass
    behind it. The menu of the tile takes the pane away, which starting myGlass again does not undo, and puts it back:
    the choice is then what myGlass does by itself, and nothing is saved of it. While there is that menu what the widget
    shows is as light as it was, over a darker wallpaper."""
    need_guest()
    if theme_of(settings()) != PAPER:
        raise Unseen(f"the theme is {theme_of(settings())} and not {PAPER}, which host-add should have left on")
    guest_page()
    left, _, right, bottom = find(guest["label"])
    # The bottom of the tile, where the widget writes nothing, and the wallpaper further down, out of the shadow.
    ground, wallpaper = ((left + 150, y, right - 150, y + 60) for y in (bottom - 130, bottom + 140))
    chosen = lambda saved: (guest_tile(saved) or {}).get("guest", {}).get("panel", "auto")
    bare = []

    def darker():
        """How much darker the tile is than the wallpaper: under Carta some 0.7 with the pane, and nothing without."""
        tile, around = lights(ground, wallpaper)
        return around - tile

    def choose(choice, panel):
        box = widget_box(guest["label"])
        was = pixels(box)
        guest_held()
        if not find(choice):
            raise Wrong(f"the menu of the widget has no {choice}, but: {words()}")
        picture("host-glass-menu" if choice == NO_GLASS else "host-glass-menu-bare")
        if choice == GLASS:
            right, seen_ = says_whose(box, was, thread=True)
            if not right:
                raise Wrong(f"{guest['label']} has nothing behind it, and its menu does not say whose it is: {seen_}")
            bare.append(seen_)
        saves(lambda: tap(choice), lambda saved: chosen(saved) == panel, f"the widget after {choice}")

    if not until(lambda: darker() > 0.5, 20):
        raise Wrong(f"{guest['label']} is drawn in white, and under {PAPER} there is no dark pane behind it: its tile is {darker():.2f} darker than the wallpaper")
    was = darker()
    choose(NO_GLASS, "off")
    if not until(lambda: abs(darker()) < 0.1, 20):
        raise Wrong(f"after {NO_GLASS} the tile is still {darker():.2f} darker than the wallpaper")
    restart()
    guest_page(fault=Wrong)
    drawn("Without its pane, after a force-stop")
    picture("host-glass-off")
    if chosen(settings()) != "off" or abs(darker()) >= 0.1:
        raise Wrong(f"after a force-stop the choice is saved as {chosen(settings())}, and the tile is {darker():.2f} darker than the wallpaper")
    choose(GLASS, "auto")
    if not until(lambda: darker() > 0.5, 20):
        raise Wrong(f"after {GLASS} the tile is only {darker():.2f} darker than the wallpaper")
    return f"with the pane the tile is {was:.2f} darker than the wallpaper; without it, also after a force-stop, as light. Under its menu, there, {bare[0]}"


def host_restart():
    """Android keeps the widget, by the id that is saved: it is there with what it shows after the APK is installed over
    itself, as an update of myGlass is. That ends the process too: its end alone is not tried apart, for the time it
    takes. The theme that was on before host-add is put back here, in what myGlass reads when it starts."""
    need_guest()
    try:
        saved = settings()
        before = guests(saved)
        if "theme" in guest and saved.get("theme") != guest["theme"]:
            if guest["theme"]:
                saved["theme"] = guest["theme"]
            else:
                saved.pop("theme", None)
            adb("shell", f"cat > {SETTINGS}", input=json.dumps(saved))
        restart(install)
        home(fault=Wrong)
        guest_page(fault=Wrong)
        drawn("After installing the APK over itself")
        if guests(settings()) != before:
            raise Wrong(f"after installing the APK over itself the widget is saved as {guests(settings())}, and it was {before}")
    finally:
        # Whatever happened: the theme of before, which the steps that follow count on.
        if "theme" in guest:
            try:
                wears(guest.pop("theme"))
            except (Wrong, Unseen, ValueError, OSError):
                pass


def host_resize():
    """From its menu the frame around the widget, on a Home that is only used; and a finger that takes the side below a
    cell up, within what the widget says it can be. The tile is drawn there while the finger is still on it, and the
    widget is told how large it is as soon as that finger rests: once, whatever it went through on the way. What is saved
    is saved when it leaves. A touch beside the frame closes it, and does nothing else."""
    need_guest()
    guest_page()
    box = Theirs(find(guest["label"]))
    before, told = laid(), [told_size(guest["id"])]
    page, col, row, wide, tall = before[guest["tile"]]
    if tall < 2 or not told[0]:
        raise Unseen(f"the widget is saved {wide} by {tall} cells, and Android was told that it is {told[0]} dp: see host-told.txt. There is no cell to take from it")
    guest_held()
    picture("host-menu")
    if not find("Ridimensiona"):
        touch("keyevent", "KEYCODE_BACK")
        kept()
        says = re.search(rf"cmp:ComponentInfo\{{{re.escape(guest['provider'].split('#')[0])}\}}\}}\s*\n([^\n]*)", (OUT / "appwidget.txt").read_text())
        raise Unseen(f"the menu of this widget has no Ridimensiona: no other size fits these cells. Android says of it: {says[1].strip() if says else 'nothing'}")
    framed(guest["label"], box, lambda: tap("Ridimensiona"))
    picture("host-resize-frame")
    high = (box[3] - box[1]) // tall
    below = dots(box)["bottom"]
    meanwhile = []

    def rests(_):
        snap("host-resize-held")
        until(lambda: told_size(guest["id"]) != told[0])
        told.append(told_size(guest["id"]))
        meanwhile.append(laid())

    carry(below, (below[0], below[1] - high), at=rests, held=0)
    after = {**before, guest["tile"]: (page, col, row, wide, tall - 1)}
    if not until(lambda: laid() == after):
        raise Wrong(f"a finger took the side below of the widget a cell up, and the Home is saved as {laid()}: it should be {after}")
    if meanwhile != [before]:
        raise Wrong(f"with the finger still there the Home was saved already, as {meanwhile}")
    told.append(told_size(guest["id"]))
    cell = high * 160 / dp(160)
    if not told[1] or told[1] != told[2] or told[1][0] != told[0][0] or abs(told[0][1] - told[1][1] - cell) > 2:
        raise Wrong(f"Android was told that the widget is {told[0]} dp, with the finger still there {told[1]}, and after {told[2]}: a cell is {cell:.0f} dp high")
    smaller = Theirs((box[0], box[1], box[2], box[3] - high))
    # On a side of a single cell there are only the corners.
    if not until(lambda: {"bottom left", "bottom right"} <= dotted(smaller) <= set(dots(smaller)) - {"left", "right"}, 15):
        raise Wrong(f"around a widget that is a cell high now the frame has dots on {sorted(dotted(smaller))}")
    picture("host-resize-done")
    # Where there is nothing: under the last row, beside the search.
    y = centre(find("Cerca"))[1]
    touch("swipe", 150, y, 150, y, 60)
    if not until(lambda: not dotted(smaller)):
        raise Wrong("a touch beside the frame did not close it")
    if not on_screen(lambda: find("Cerca") and find(guest["label"]) and not find("Fine")):
        raise Wrong(f"the touch that closed the frame did something else too. On the screen: {words()}")
    seen_now = find(guest["label"])
    if off(seen_now, smaller) > 4:
        raise Wrong(f"the widget is a cell less high, and the tile on the screen went from {box} to {seen_now}")
    drawn("Resized")
    return f"from {tall} to {tall - 1} cells, and on the screen from {box} to {seen_now}; Android was told {told[0]} dp, and with the finger still there {told[1]}"


def host_hold():
    """Held, the tile of the widget has the menu of every tile, and the widget does not have the touch. Taken away
    from there, its id goes back to Android."""
    need_guest()
    guest_held(fault=Wrong)
    missing = [choice for choice in ("Modifica Home", "Rimuovi dalla Home") if not find(choice)]
    if missing:
        raise Wrong(f"the menu of the widget has no {', '.join(missing)}")
    saves(lambda: tap("Rimuovi dalla Home"), lambda saved: not guests(saved), "a Home without the widget of the other app")
    if not until(lambda: not kept(), 15):
        raise Wrong(f"the tile is gone, but Android still keeps for myGlass {kept()}")
    return f"Android no longer keeps the widget {guest['id']}"


def host_gone():
    """settings.json as a backup brings it to another phone: a widget under an id that Android does not have, and one
    of an app that is not there. The first waits in its tile, and a touch puts it back; the second goes away."""
    need_guest()
    saved = settings()
    tiles = saved.setdefault("home", {}).setdefault("tiles", [])
    if guests(saved) or kept():
        raise Unseen(f"there are widgets of other apps already: on the Home {guests(saved)}, kept by Android {kept()}")
    # On the last page, at the left: the swipes of the next step begin on it.
    page = max([tile.get("page", 0) for tile in tiles] + [1])
    taken = {(tile.get("col", 0) + i, tile.get("row", 0) + j) for tile in tiles if tile.get("page", 0) == page for i in range(tile.get("w", 1)) for j in range(tile.get("h", 1))}
    w, h = min(guest["cells"][0], 3), min(guest["cells"][1], 2)
    row = next((row for row in range(6 - h, -1, -1) if not any((i, row + j) in taken for i in range(4) for j in range(h))), None)
    if row is None:
        raise Unseen(f"the last page of the Home has no free rows for a widget of {w} × {h} cells and one beside it")
    tiles += [
        {"id": "host-gone", "guest": {"id": 987654, "provider": guest["provider"]}, "page": page, "row": row, "w": w, "h": h},
        {"id": "host-nowhere", "guest": {"id": 987655, "provider": "com.example.nowhere/com.example.nowhere.Widget#0"}, "page": page, "col": 3, "row": row},
    ]
    adb("shell", f"cat > {SETTINGS}", input=json.dumps(saved))
    restart()
    guest.update(tile="host-gone", id=0)
    guest_page(PUT_BACK, fault=Wrong)
    there = lambda saved=None: {tile["id"]: tile["guest"].get("id", 0) for tile in guests(saved or settings())}
    if not until(lambda: there() == {"host-gone": 0}, 20):
        raise Wrong(f"the widget that Android does not have should wait without an id, and the one of no app be gone: the tiles are {there()}")
    if kept():
        raise Wrong(f"Android keeps for myGlass {kept()}, and no tile has a widget")
    picture("host-gone-waits")
    asked = puts(lambda: tap(PUT_BACK), lambda saved: there(saved).get("host-gone"), "the widget put back")
    guest.update(id=there()["host-gone"])
    if not wait("Cerca", guest["label"], within=20):
        raise Wrong(f"the widget is put back, but its tile does not say so. On the screen: {words()}")
    drawn("Put back")
    return f"put back as the widget {guest['id']}; Android {'asked again' if asked else 'did not ask again'}"


def host_touch():
    """What a finger does on the widget of another app. A swipe to the side that begins on it turns the page, and one
    upwards opens the list of the apps, as anywhere on the Home: this widget has nothing that scrolls. A tap is the
    widget's own: this one opens the clock."""
    need_guest()
    guest_page()
    left, top, right, bottom = find(guest["label"])
    x, y = centre((left, top, right, bottom))
    if guest_tile().get("page", 0) < 1 or left > 300 or y < 1250:
        raise Unseen(f"the widget is not where these swipes can begin on it: {guest_tile()}, on the screen {(left, top, right, bottom)}")

    def swipes(to, done, what):
        for _ in range(2):
            guest_page()
            touch("swipe", left + 60, y, *to, 1500)
            if on_screen(done, 15):
                return
        raise Wrong(f"a swipe {what}. On the screen: {words()}")

    # The page before: the first one is known by a widget it has had since the first start.
    before = (lambda: find("Batteria")) if guest_tile().get("page", 0) == 1 else (lambda: find("Cerca"))
    swipes((min(left + 900, 1040), y), lambda: before() and not find(guest["label"]), "to the side that began on the widget did not turn the page")
    swipes((left + 60, y - 1000), in_list, "upwards that began on the widget did not open the list of the apps")
    for _ in range(3):
        guest_page()
        touch("swipe", x, y, x, y, 60)
        if until(lambda: front() == CLOCK[1], 15):
            break
        # A touch may be lost, or come as a long one: then the next one closes the menu.
    else:
        raise Wrong(f"a tap on the widget did not open its app: in front there is {front()}. On the screen: {words()}")
    home()
    leave(CLOCK[1])


def host_twice():
    """Who touches twice what closes the search wants the Home: the second touch is not for the widget that has come under
    it. This one opens the clock with a touch, and Android's own view of it is not of myGlass: it has to be told that the
    touch was taken."""
    need_guest()
    guest_page()
    left, top, right, bottom = find(guest["label"])
    # Over the keyboard, and far under what the search has.
    x, y = (left + right) // 2, min((top + bottom) // 2, 1440)
    if not max(top, 800) < y < bottom:
        raise Unseen(f"the widget is not where the search has nothing: on the screen {(left, top, right, bottom)}")
    # From this page, and not from the one that the Home button opens.
    go(lambda: find("Cerca") and tap("Cerca"), FIELD)
    if not until(writing, 15):
        raise Unseen("the search is open, and the keyboard did not come")
    gap = two_touches((x, y))
    if not on_screen(lambda: find("Cerca") and find(guest["label"]) and not find(FIELD), 15):
        if front() != CLOCK[1]:
            raise Unseen(f"two touches outside the search did not bring back the page of the widget. In front: {front()}. On the screen: {words()}")
    time.sleep(3)
    if front() == CLOCK[1]:
        soon(gap)
        leave(CLOCK[1])
        raise Wrong("the second of two quick touches, the first of which closed the search, was the widget's: its app is open")
    return f"the second came {gap} ms after the first was over"


def host_scroll():
    """A list inside the widget of another app scrolls under the finger, and the list of the apps stays closed; to the
    side, a swipe that begins on the list turns the page of the Home; held, the list has the menu of every tile. The
    widget is the list of the conversations of the emulator's text messages, with more of them than it has room for:
    the emulator is told to receive a message from each of a dozen numbers. The messages stay on the phone, and the
    widget goes away at the end.

    Not the widget of the emulator's calendar, which was tried first: with an event to show it crashes by itself, in
    any Home. Its Kotlin takes the id of a row from a Long cast to an Int, which is an exception there (seen in the
    log), and wants a String for the place of an event, which may be null (read in its source)."""
    need_guest()
    kept()
    if not any(one.endswith("BugleWidgetProvider") for one in provides(MESSAGES[1])):
        raise Unseen(f"Android says that {MESSAGES[1]} offers no list of the conversations on this emulator: {provides(MESSAGES[1])}")
    since = clock()
    said = lambda: [node.get("text", "") for node in ui.dump() if node.get("package") == MESSAGES[1] and node.get("text")]
    shown = lambda: sorted(text for text in said() if text.startswith("Prova"))
    lists = lambda: views(**{"package": MESSAGES[1], "class": "android.widget.ListView"})
    there = lambda: views(package=MESSAGES[1])
    arrived = lambda: sorted(set(re.findall(r"body=(Prova\d\d)", adb("shell", "content query --uri content://sms/inbox --projection body"))))
    heads = adb("shell", "settings get global heads_up_notifications_enabled").strip()
    tile = None
    try:
        # The app that takes the text messages of the phone, with what it needs to read them: it is so on a new
        # emulator, and here it is made sure.
        if MESSAGES[1] not in adb("shell", "cmd role get-role-holders android.app.role.SMS"):
            adb("shell", f"cmd role add-role-holder android.app.role.SMS {MESSAGES[1]}")
        for permission in ("READ_SMS", "RECEIVE_SMS", "READ_PHONE_STATE", "READ_CONTACTS"):
            adb("shell", "pm", "grant", MESSAGES[1], f"android.permission.{permission}")
        # No message comes down over the top of the screen while it is being touched.
        adb("shell", "settings put global heads_up_notifications_enabled 0")
        answers = {emulator("sms", "send", f"55501{n:02d}", f"Prova{n:02d}") for n in range(1, 13)}
        # They take a while to come in; and if Android does not say that they did, the widget may still have them.
        until(lambda: len(arrived()) == 12, 60)
        before = {one["id"] for one in guests(settings())}
        to_offers()
        # Of the two widgets of that app the list is the wider one; the other asks which conversation to show.
        row, label, cells = offered(*MESSAGES, widest=True)
        try:
            puts(lambda: tap(row), lambda saved: [one for one in guests(saved) if one["id"] not in before], "the widget of the messages")
        except Wrong:
            if front() == MESSAGES[1]:
                adb("shell", "input", "keyevent", "KEYCODE_BACK")
                raise Unseen(f"{row} asks something in a window of its app: it is not the list of the conversations")
            raise
        tile = next(one for one in guests(settings()) if one["id"] not in before)
        if "BugleWidgetProvider" not in tile["guest"].get("provider", ""):
            raise Unseen(f"the widget that was added is not the list of the conversations: {tile['guest']}")
        page = lambda: tile_page(tile["id"], there)
        if not wait("Fine", within=20):
            raise Unseen(f"with the widget saved, the Home is not the one being changed. On the screen: {words()}")
        go(lambda: tap("Fine"), "Cerca")
        page()
        # The conversations come from the app a little after the widget.
        if not until(lambda: lists() and shown(), 60):
            picture("host-scroll-waits")
            why = crashed(MESSAGES[1], since)
            raise Unseen(f"the widget of the messages shows no list of those made for it. It says: {said()}. Of the 12 messages that the emulator "
                         f"was told to receive, Android has {arrived()}; to that the emulator answered {sorted(answers)}. "
                         + (f"The app of the messages crashed: {why}" if why else "The app of the messages did not crash: host-scroll-log.txt has what Android wrote of it"))
        first, (left, top, right, bottom) = shown(), lists()[0]
        if bottom - top < 150:
            raise Unseen(f"the list in the widget of the messages is too short for a swipe: {(left, top, right, bottom)}")
        x = (left + right) // 2
        for _ in range(2):
            page()
            touch("swipe", x, bottom - 30, x, top + 30, 1500)
            if until(lambda: shown() not in ([], first), 12):
                break
        now = shown()
        if in_list() or not find("Cerca"):
            raise Wrong(f"a swipe upwards on the list in the widget opened the list of the apps. On the screen: {words()}")
        # Other messages, and not none: the widget is still there, on its page.
        if not now or now == first:
            raise Wrong(f"a swipe upwards on the list in the widget did not scroll it: it showed {first}, and now {now}. On the screen: {words()}")
        picture("host-scroll-after")
        # To the side, a swipe that begins on the list is the Home's, as on a widget with nothing in it that scrolls:
        # the page turns, to the one before if there is one. Not from the very edge, where a swipe is Android's own.
        y, back = (top + bottom) // 2, tile.get("page", 0) > 0
        ends = (max(left + 60, 120), min(left + 900, 1040)) if back else (min(right - 60, 960), max(right - 900, 40))
        for _ in range(2):
            page()
            touch("swipe", ends[0], y, ends[1], y, 1500)
            if on_screen(lambda: find("Cerca") and not there(), 15):
                break
        else:
            raise Wrong(f"a swipe to the side that began on the list in the widget did not turn the page. On the screen: {words()}")
        # The page of the widget again, by the way it went: beside the search, where there is nothing. If this one is
        # lost, the page is brought as it always is.
        beside = centre(find("Cerca"))[1]
        touch("swipe", *((960, beside, 120, beside) if back else (120, beside, 960, beside)), 1500)
        time.sleep(2)
        page()
        mirrored = scroll_mirrored((left + right) // 2, there, tile.get("page", 0))
        # Held on its list, it has the menu of every tile, and goes away from there.
        held(page, lambda: centre(lists()[0]))
        saves(lambda: tap("Rimuovi dalla Home"), lambda saved: not guest_tile(saved, tile["id"]), "a Home without the widget of the messages")
        if not until(lambda: set(kept()) == {guest["id"]}, 15):
            raise Wrong(f"the tile of the messages is gone, but Android keeps for myGlass {kept()}")
        return f"{label}, {cells[0]} × {cells[1]}: the list went from {first} to {now}, and a swipe to the side on it turned the page. {mirrored}"
    except (Wrong, Unseen):
        # To understand it: what Android wrote of the messages, of the widgets and of what crashed, since this began.
        (OUT / "host-scroll-log.txt").write_text(written(since, r"(?i)messaging|bugle|InboundSms|AndroidRuntime *:| DEBUG *:|RemoteViews|AppWidget| myGlass *:"))
        raise
    finally:
        # Whatever happened: the phone as it was, for the steps that follow.
        adb("shell", f"settings put global heads_up_notifications_enabled {heads}" if heads.isdigit() else "settings delete global heads_up_notifications_enabled")
        try:
            if tile and guest_tile(id=tile["id"]):
                held(lambda: tile_page(tile["id"], there), lambda: centre(max(there(), key=lambda box: (box[2] - box[0]) * (box[3] - box[1]))))
                tap("Rimuovi dalla Home")
            home()
        except (Wrong, Unseen, ValueError):
            pass
        leave(MESSAGES[1])


def scroll_mirrored(middle, there, page):
    """For a phone in a language that is written from the right an app lays its widget out from there, and so it is on this
    Home too, which goes from left to right for everyone. The widget is that of the messages, on the screen now, with its
    [middle] so far across: at the end of each of its rows there is the time of the message, as wide as it is written."""
    def times():
        rows = [node for node in ui.dump() if node.get("package") == MESSAGES[1] and re.fullmatch(r"\d\d?:\d\d.*", node.get("text", ""))]
        return [centre(list(map(int, re.findall(r"\d+", node["bounds"]))))[0] for node in rows]

    language = lambda which: adb("shell", f"cmd locale set-app-locales {APP} --user 0 --locales {which}")
    usual = times()
    if not usual or min(usual) < middle:
        raise Unseen(f"the times of the messages are at {usual} across, with the middle of their widget at {middle}: they are not where its rows end")
    try:
        # Android makes the Home anew for it. myGlass has no words of that language: they are the English ones.
        language("he-IL")
        if not wait("Search", within=40):
            raise Unseen(f"in another language the Home did not come back. On the screen: {words()}")
        if not on_screen(there, 20):
            y = centre(find("Search"))[1]
            for _ in range(page):
                touch("swipe", 960, y, 120, y, 1500)
                time.sleep(2)
        if not until(times, 30):
            raise Unseen(f"in another language the widget of the messages did not come back with its list. On the screen: {words()}")
        picture("host-scroll-mirrored")
        now = times()
        if not now or max(now) > middle:
            raise Wrong(f"in a language written from the right the rows of the messages still end on the right, with their times at {now}: see host-scroll-mirrored.png")
    finally:
        language("it-IT")
        wait("Cerca", within=40)
    return f"In a language written from the right its rows end on the left: at {now} across, where they were at {usual}"


def host_relaunch():
    """The colours of the phone change while the page with the widget of another app is on the screen, and nothing is
    touched. The Home is the one it was, on the page it was on: Android does not make it anew, as it does for an app
    that does not say it takes them by itself. The widget is the one it was: the same id in the same tile, and what it
    shows. Its views are others: what was in the old ones was drawn with the colours of before. That is read in the
    list of the views, because this clock is white whatever the colours are."""
    need_guest()
    guest_page()
    drawn("Before the colours of the phone change")
    one, old = guest_tile(), set()
    if not until(lambda: old.update(drawn_views()) or old, 20):
        raise Unseen("Android lists no view of the widget among those of the Home")

    def again():
        """While the old ones go away there may be none."""
        views = drawn_views()
        return views and not views & old

    before, was, colour = made(), style(), palette()
    try:
        picks(styled(color_source="preset", system_palette=PICKED, accent_color=PICKED))
        new, now = until(again, 30), palette()
        if made() != before:
            raise Wrong(f"Android made the Home anew for the colours of the phone, from {colour} to {now}")
        if not on_screen(lambda: find("Cerca") and find(guest["label"])):
            raise Wrong(f"the colours of the phone changed, and the Home is no longer on the page of the widget. On the screen: {words()}")
        drawn("After the colours of the phone changed")
        if guests(settings()) != [one]:
            raise Wrong(f"the Home had the widget {guest['id']} in the tile {guest['tile']}, and now it has {guests(settings())}")
        if not new:
            raise Wrong("the widget still shows what was drawn with the colours of before")
    finally:
        restyle(was)
    return f"from {colour} to {now} the Home stayed on the page it was on, and the widget {guest['id']} is the one it was, drawn again"


# The colours of the rest of the phone. What the group of Aspetto about them says, beside its title and in it:
CARD = "Su tutto il telefono"
ALL_SET, ONE_LEFT = "A posto", "1 cosa da fare"
WALLPAPER = "Sfondo di myGlass"
BOTH = "Sulla Home e sul blocco schermo."
IN_USE = "In uso."
ALMOST_STOCK = "In uso, quasi quelli di serie."
ARRIVING = "Arrivano quando blocchi lo schermo."
UNSURE = "Non arrivano? Sceglili in Sfondo e stile."
FAINT = "Colori tenui"
OTHER = "In Sfondo e stile c’è un altro colore."
# Where Android keeps what the user picks on its own screen for the wallpaper and the colours of the phone, and a
# colour to be picked there: a red, far from every colour the check gives.
STYLE, STYLE_KEY = "theme_customization_overlay_packages", "android.theme.customization."
PICKED = "B3261E"
# Where Android asks which app is to do something.
LISTS = ("android", "com.android.intentresolver")
# A colour of the dark theme that is not its own accent, and far from the one Android builds the palette from.
ACCENT = "#C3A6FF"
# A picture to put as the wallpaper, and the button for it: most of it is in a colour far from the ones of the
# themes that are put on here, the rest in another.
PHOTO = "Scegli una foto"
OPEN_FILE = "Apri un file"
# Two cards of Aspetto that are closed until they are touched: the themes that come and go in files, and everything the
# user made and chose, in one.
EXCHANGE, COPY = "Scambia temi", "Tutto in un file"
PICTURE = "system-colours.png"
MOST, REST = "#12A5A0", "#F2C230"
# How System UI, which builds the palette of the phone from the first colour of the wallpaper, writes the colours it
# gets from one: the ones it takes at once, and the ones it keeps for when the screen goes off.
COLOURS = r"\[WallpaperColors: ((?:[0-9a-f]+ )+)h: \d+\]"
TOLD = re.compile(rf"(got new colors|colors received; processing deferred until screen off): {COLOURS}")


def told():
    """Each time Android got colours from a wallpaper, the last one last: (the colours, whether it took them at once).
    `dumpsys wallpaper` says whose the wallpaper is and where, and on Android 15 nothing of its colours: they are read
    in the log of System UI."""
    return [(colours.split(), how.startswith("got")) for how, colours in TOLD.findall(adb("shell", "logcat -d -s ThemeOverlayController"))]


def system_ui():
    """What System UI says about the palette of the phone: the colour it builds it from, the colours it has from the
    wallpaper, and its own words. None for what it does not say, as it may on another Android than 15."""
    said = adb("shell", "dumpsys activity service com.android.systemui/.SystemUIService ThemeOverlayController")
    lines = [line.strip() for line in said.splitlines() if re.match(r"\s*m(SystemColors|MainWallpaperColor|ThemeStyle|AcceptColorEvents)=", line)]
    seed, has = re.search(r"mMainWallpaperColor=([0-9a-f]+)", said), re.search(rf"mSystemColors=.*?{COLOURS}", said)
    return (seed[1] if seed else None), (has[1].split() if has else None), lines


def palette():
    """The main colour of the palette of the phone, as every app finds it."""
    return adb("shell", "cmd overlay lookup android android:color/system_accent1_500").strip()


def style():
    """What the user picked on Android's own screen for the wallpaper and the colours, as Android keeps it."""
    return adb("shell", f"settings get secure {STYLE}").strip()


def styled(**values):
    """The same, written as that screen writes it."""
    return json.dumps({STYLE_KEY + name: value for name, value in values.items()}, separators=(",", ":"))


def restyle(setting):
    adb("shell", f"settings put secure {STYLE} '{setting}'" if setting.startswith("{") else f"settings delete secure {STYLE}")


def picks(setting):
    """Writes the setting, and waits for the palette of the phone to be another."""
    before = palette()
    restyle(setting)
    if not until(lambda: palette() not in ("", before), 40):
        raise Unseen(f"Android's setting was written, and the palette of the phone stayed as it was. System UI: {'; '.join(system_ui()[2])}")


def quick_settings(name):
    """A picture of Android's quick settings, which have the colours of the phone."""
    adb("shell", "cmd statusbar expand-settings")
    time.sleep(3)
    (OUT / f"{name}.png").write_bytes(adb("exec-out", "screencap", "-p", binary=True))
    adb("shell", "cmd statusbar collapse")


def screen_off(done):
    """The screen goes off until [done], which is when Android takes the colours it was given meanwhile, and on again."""
    global seen
    touch("keyevent", "KEYCODE_SLEEP")
    until(done, 25)
    adb("shell", "input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard")
    seen = None
    time.sleep(2)


# On Android's own screen for a live wallpaper: the button that takes it, and then the one that puts it on both screens.
TAKE_IT = "Set wallpaper", "Apply"
ON_BOTH = "Home screen and lock screen", "Home and lock screens", "Home & lock screens"


def set_wallpaper(ask, name):
    """myGlass's wallpaper set on Android's own screen, which [ask] opens, where the user sees it and says where it
    goes. On the way, the pictures [name]-ask and [name]-where."""
    global seen
    first = lambda texts: next((text for text in texts if find(text)), None)
    for _ in range(2):
        ask()
        if on_screen(lambda: first(TAKE_IT), 25):
            break
    else:
        raise Unseen(f"Android's screen for the wallpaper did not open. On the screen: {words()}")
    picture(f"{name}-ask")
    for _ in range(2):
        if first(TAKE_IT) and not first(ON_BOTH):
            tap(first(TAKE_IT))
        if on_screen(lambda: first(ON_BOTH) or front() == APP, 20):
            break
    else:
        raise Unseen(f"Android did not ask where to put the wallpaper. On the screen: {words()}")
    if first(ON_BOTH):
        picture(f"{name}-where")
    for _ in range(2):
        if first(ON_BOTH):
            tap(first(ON_BOTH))
        if until(lambda: front() == APP, 20):
            break
        seen = None
    else:
        raise Unseen(f"Android's screen for the wallpaper did not close. On the screen: {words()}")
    seen = None
    if not until(lambda: is_wallpaper(f"{name}-wallpaper.txt"), 15):
        raise Unseen(f"Android has not myGlass's wallpaper on the Home and on the lock screen: see {name}-wallpaper.txt")


def is_wallpaper(file):
    """Whether the wallpaper is myGlass's on the Home and on the lock screen, as Android says, which is kept in [file]."""
    dump = adb("shell", "dumpsys", "wallpaper")
    (OUT / file).write_text(dump)
    on_home = dump.partition("System wallpaper state:")[2].partition("Lock wallpaper state:")[0]
    on_lock = dump.partition("Lock wallpaper state:")[2].partition("Fallback wallpaper state:")[0]
    own = f"mWallpaperComponent=ComponentInfo{{{APP}/"
    return own in on_home and ("mWhich=3" in on_home or own in on_lock)


def of_theme(id):
    """The colours a built-in theme has for the rest of the phone, written as Android writes a colour."""
    return ["ff" + colour[1:].lower() for colour in json.loads(Path(f"app/src/main/assets/themes/{id}.json").read_text())["system"]]


def swatch(id, colour):
    """What Aspetto calls this colour among those of a built-in theme, as TalkBack reads it: which one of them it is."""
    look = json.loads(Path(f"app/src/main/assets/themes/{id}.json").read_text())
    colours = list(dict.fromkeys([look["accent"], *look["palette"]]))
    return f"Colore {colours.index(colour) + 1} di {len(colours)}"


# Ways to move a colour, in levels of its red and of its blue, in the order in which the app tries them.
MOVES = sorted(((red, blue) for blue in range(-15, 16) for red in range(-15, 16)), key=lambda move: move[0] ** 2 + move[1] ** 2)


def given(first, *others):
    """What the wallpaper gives Android for these colours, by the rule of the app (`systemColours`): the first as it is,
    and the next two a hair off. None of them is then, as Android writes colours, one that was or will be the first, nor
    comes before it when Android reads them again."""
    def told(other):
        red, green, blue = bytes.fromhex(other[2:])
        moved = (f"ff{red + r:02x}{green:02x}{blue + b:02x}" for r, b in MOVES if 0 <= red + r <= 255 and 0 <= blue + b <= 255)
        return next(colour for colour in moved if colour not in (first, *others) and place(colour) >= place(first))

    return [first, *map(told, others[:2])]


def alike(colour, other, by=12):
    """Two colours as Android writes them, that a picture kept smaller and packed again would not tell apart."""
    return bool(colour) and all(abs(int(colour[at:at + 2], 16) - int(other[at:at + 2], 16)) <= by for at in (2, 4, 6))


def flat_picture(file, width, height, bands):
    """A PNG in flat bands, one under the other: [(the colour, how many rows in a hundred)]."""
    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))

    rows = b"".join((b"\0" + bytes.fromhex(colour[1:]) * width) * (height * share // 100) for colour, share in bands)
    head = struct.pack(">IIBBBBB", width, len(rows) // (1 + 3 * width), 8, 2, 0, 0, 0)
    Path(file).write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", head) + chunk(b"IDAT", zlib.compress(rows)) + chunk(b"IEND", b""))


def to_gallery():
    """The picture put among the photos of the emulator."""
    with tempfile.TemporaryDirectory() as folder:
        flat_picture(Path(folder) / PICTURE, 1080, 2400, [(MOST, 70), (REST, 30)])
        adb("push", str(Path(folder) / PICTURE), f"/sdcard/Pictures/{PICTURE}")
    adb("shell", "am", "broadcast", "-a", "android.intent.action.MEDIA_SCANNER_SCAN_FILE", "-d", f"file:///storage/emulated/0/Pictures/{PICTURE}")
    if not until(lambda: PICTURE in adb("shell", "content query --uri content://media/external/images/media --projection _display_name"), 30):
        raise Unseen("the gallery of the emulator did not take the picture")


def pick_photo(theme, name):
    """The picture picked in Android's picker, from Aspetto, as the wallpaper of the theme that is on. The picker is in
    the picture [name]."""
    global seen
    bring(PHOTO)
    # In Android's picker a picture has no name: it says what it is, and when it was taken.
    shown = lambda: next((box for names, box in screen() if len(box) == 4 and any(re.search(r"(?i)\btaken\b|^photo\b", name) for name in names)), None)
    for _ in range(2):
        if find(PHOTO):
            tap(PHOTO)
        if on_screen(lambda: front() != APP and shown(), 30):
            break
    else:
        raise Unseen(f"Android's picker did not show the picture. In front: {front()}. On the screen: {words()}")
    picture(name)
    kept = lambda: settings().get("photos", {}).get(theme)
    for _ in range(2):
        if shown():
            touch("swipe", *centre(shown()) * 2, 60)
        if until(lambda: front() == APP and kept(), 25):
            break
        seen = None
    else:
        raise Unseen(f"the picture did not come back from Android's picker. In front: {front()}. On the screen: {words()}")
    seen = None


def unfold(title, inside):
    """Opens a card of Aspetto that is closed until its title is touched, and brings in sight something that is in it."""
    bring(title)
    # It opens under the finger, and comes whole into sight by itself.
    go(lambda: find(inside) or tap(title), inside)
    bring(inside)


def pick_file(button, name):
    """A file of the downloads, chosen in Android's picker, which a button of Aspetto opens. It is left there to be
    touched."""
    tap(button)
    if not wait(name, within=20):
        if find(button):
            tap(button)
        # Android's picker opens on the recent files: if it is not among them, it is in its folder.
        wait("Show roots")
        go(lambda: tap("Show roots"), "Downloads")
        go(lambda: tap("Downloads"), name)


def downloaded(name, content):
    """A file put among the downloads of the emulator."""
    with tempfile.TemporaryDirectory() as folder:
        (Path(folder) / name).write_bytes(content)
        adb("push", str(Path(folder) / name), f"/sdcard/Download/{name}")
    adb("shell", "am", "broadcast", "-a", "android.intent.action.MEDIA_SCANNER_SCAN_FILE", "-d", f"file:///storage/emulated/0/Download/{name}")


def card_on_top():
    """Aspetto, with the group about the rest of the phone under the title of the page, where all of it is on the
    screen, open or closed as it is. Wherever the page was left: it may be above."""
    for _ in range(8):
        look()
        box = find(CARD)
        if box and 300 <= box[1] <= 560:
            return
        # A finger that goes down brings back what is above.
        by = max(-1000, min(1000, box[1] - 420)) if box else -1000
        touch("swipe", 540, 1300, 540, 1300 - by, 1500)
        time.sleep(1)
    raise Unseen(f"the card {CARD} did not come under the title of Aspetto. On the screen: {words()}")


def whole_card():
    """All that the group about the rest of the phone says. With nothing left to do in it it is closed, and a touch opens it."""
    for _ in range(3):
        card_on_top()
        if find(WALLPAPER):
            return
        tap(CARD)
        # It comes whole into sight by itself, and then its title may be elsewhere.
        on_screen(lambda: find(WALLPAPER), 8)
    raise Unseen(f"the card {CARD} did not open with a touch on its title. On the screen: {words()}")


def card_says():
    """What is written on the card, from its title to that of the part of the page under it."""
    top, end = find(CARD), find("Personalizza")
    if not top:
        return []
    return [name for names, box in screen() if len(box) == 4 and top[1] <= box[1] < (end[1] if end else 9999) for name in sorted(names)]


def system_colours():
    """The card "Su tutto il telefono", used as a person does: myGlass's wallpaper is set from there, on Android's own
    screen, and then the colours are chosen in Aspetto: a theme, an accent, a photo as the wallpaper. What Android got
    from the wallpaper each time, and what it built its palette from, is read on Android's side; what the card says is
    read on the screen, and photographed in the three themes.

    Android 15 builds the palette at once only for a wallpaper that was just set; after that, when the screen goes
    off. Each time it does the Home takes the new colours as it is: Android never makes it again, which would close
    Aspetto.

    At the end, what the card says of what is picked on Android's own screen for the colours. That screen is not the
    same on every Android, and nothing is picked on it by touching: what it writes in Android's setting when a
    person picks there is written in its place, and the screen the card leads to is only photographed."""
    global seen
    light, dark, monokai = given(*of_theme("light")), of_theme("dark"), of_theme("monokai")
    accent, most = "ff" + ACCENT[1:].lower(), "ff" + MOST[1:].lower()
    # The accent chosen by hand comes first, and the theme's own colours after it.
    chosen = given(accent, *dark)
    homes_made = made()
    stopped = lambda: adb("shell", "logcat -d -b events -s wm_on_stop_called").count(f"{APP}.MainActivity")
    said = lambda events: "; ".join(" ".join(colours) for colours, _ in events) or "nothing"
    only = lambda wanted: lambda colours: colours == wanted
    # The colours of the photo: the one most of it is first, and after it none that came first before, which Android
    # would keep, nor the one that would come first without the photo.
    of_photo = lambda colours: bool(colours) and alike(colours[0], most) and not {light[0], accent, monokai[0]} & set(colours)

    def record(stage):
        """All there is to read at this point, for who reads the results: the card, and Android's side."""
        greys = adb("shell", "cmd overlay lookup android android:color/system_neutral2_500").strip()
        with (OUT / "system-colours.txt").open("a") as file:
            file.write(f"{stage}\n  the card: {' | '.join(card_says()) or 'not on the screen'}\n"
                       f"  colours from a wallpaper since the card was first read: {said(told()[start:])}\n"
                       f"  System UI: {'; '.join(system_ui()[2]) or 'says nothing'}\n  Android's setting: {style()}\n"
                       f"  system_accent1_500 and system_neutral2_500: {palette()} {greys}\n"
                       f"  a Home made since the check began: {made() - homes_made}\n")

    def gets(fit, since, within=40):
        """Android gets colours that fit from the wallpaper: its log says so, or else System UI has them."""
        return until(lambda: any(fit(one) for one, _ in told()[since:]) or fit(system_ui()[1]), within)

    def builds(fit, within):
        """Android builds its palette from a colour that fits. Where System UI does not say what from, its log must
        at least have taken colours that begin with one."""
        def done():
            seed = system_ui()[0]
            return fit(seed) if seed else any(took and fit(colours[0]) for colours, took in told()[start:])
        return until(done, within)

    def has(fit):
        """Android has taken colours that fit."""
        return lambda: any(took and fit(one) for one, took in told()[start:]) or fit(system_ui()[1])

    def built(fit, what, got):
        """Waits for Android to build its palette from a colour that fits, with the screen off and on if that is what
        it waits for, and says which of the two it took."""
        if got and builds(fit, 20):
            return "at once"
        if not fit(system_ui()[0]):
            screen_off(has(lambda colours: bool(colours) and fit(colours[0])))
        if not builds(fit, 40):
            record(f"The wallpaper gave {what}, and Android does not build from it")
            raise Unseen(f"Android got {what} and builds its palette from {system_ui()[0]}: see system-colours.txt")
        return "when the screen went off"

    def reads(*texts, within=25):
        """Waits for the card to say one of these texts, and gives the one it says. Wherever the page was left, and
        with Aspetto opened if it was closed."""
        unseen = None
        for _ in range(3):
            try:
                whole_card()
            except Unseen as error:
                unseen = error
                continue
            unseen = None
            if on_screen(lambda: any(map(find, texts)), within):
                return next(text for text in texts if find(text))
        if unseen:
            raise unseen
        return None

    def page_top(text):
        """The top of Aspetto, where the themes are."""
        for _ in range(8):
            if find(text):
                return
            touch("swipe", 540, 900, 540, 1900, 1500)
            time.sleep(1)

    def stands(left, open_):
        """That the group says how much is left to do, beside its title, and is open or closed as it should be, before
        anybody touches it."""
        card_on_top()
        if not on_screen(lambda: find(left) and bool(find(WALLPAPER)) == open_, 15):
            raise Wrong(f"{CARD} should say {left}, and be {'open' if open_ else 'closed'}, with nobody touching it. On the screen: {words()}")

    def shut():
        """The group closed by who has read it, with a touch on its title."""
        for _ in range(2):
            if find(WALLPAPER):
                tap(CARD)
            if on_screen(lambda: find(CARD) and not find(WALLPAPER), 10):
                return
        raise Wrong(f"a touch on {CARD} does not close it. On the screen: {words()}")

    def close():
        """Aspetto closed with its own button, as a person who has finished choosing: the Home is under it, still as
        it was to open Aspetto."""
        for _ in range(2):
            if find("Chiudi"):
                tap("Chiudi")
            if on_screen(lambda: not find("Chiudi") and (find("Fine") or find("Cerca"))):
                return
        raise Unseen(f"Aspetto did not close. On the screen: {words()}")

    def stayed(when):
        """What the card says of the new colours is read in the app: it has them, and Android did not make the Home
        again to give them to it."""
        if made() != homes_made:
            raise Wrong(f"Android made the Home again {when}: what was open in it is lost")

    def held(since, has, what):
        """Android was told nothing while the colours were still being chosen: it has what it had."""
        early = told()[since:]
        if early or (not logged and not has(system_ui()[1])):
            raise Wrong(f"Android got colours while {what}: {said(early)}. System UI: {'; '.join(system_ui()[2])}")

    # The light theme first: its colours are almost the ones Android comes with, which the card says.
    home()
    look()
    saves(lambda: tap("Chiaro"), lambda saved: theme_of(saved) == "light", "the theme light")
    stands(ONE_LEFT, True)
    whole_card()
    start = len(told())
    # What Android has from the wallpaper there was: setting another, it may be told these once more.
    old = system_ui()[1]
    if not (find("Imposta") and find(WALLPAPER)):
        raise Unseen(f"the card has no button for the wallpaper. It says: {' | '.join(card_says())}")
    picture("system-colours-before")
    record("Before: another wallpaper, the light theme")

    set_wallpaper(lambda: find("Imposta") and find(WALLPAPER) and tap("Imposta", near=WALLPAPER), "system-colours")

    # What the wallpaper gave for the theme, and what Android made of it.
    if not gets(only(light), start):
        record("The wallpaper is myGlass's, and Android has not the theme's colours")
        others = [event for event in told()[start:] if event[0] != old]
        if others:
            raise Wrong(f"with the light theme, Android got {said(others)} from the wallpaper, and not {' '.join(light)}")
        raise Unseen(f"this Android does not say what colours it gets from a wallpaper. System UI: {'; '.join(system_ui()[2]) or 'nothing'}")
    logged = any(colours == light for colours, _ in told()[start:])
    how = built(only(light[0]), " ".join(light), True)
    # Aspetto, from where the wallpaper was set, is still open under Android's new colours.
    if not on_screen(lambda: find("Aspetto") and find("Chiudi")):
        raise Wrong(f"Android took the colours of the light theme, and Aspetto is no longer open. On the screen: {words()}")
    # The last thing to do was done there: it says so, and does not go away under the eyes of who did it.
    stands(ALL_SET, True)
    says = reads(ALMOST_STOCK)
    lines = card_says()
    picture("system-colours-light")
    record(f"The wallpaper set from the card, the light theme: Android built from it {how}")
    if BOTH not in lines:
        raise Wrong(f"Android has myGlass's wallpaper on the Home and on the lock screen, and the card says: {' | '.join(lines)}")
    if not says:
        raise Wrong(f"Android builds its palette from the light theme's {light[0]}, and the card says: {' | '.join(lines)}")
    stayed("for the colours of the light theme")
    # That row is there only when the app could read what Android holds about its colours.
    reading = "the app reads Android's setting" if FAINT in lines else "the app does not read Android's setting, or the setting names no source"

    # Other themes and another accent, tried one after the other with Aspetto open: Android is told nothing yet.
    heard = len(told())
    page_top("Monokai")
    saves(lambda: tap("Monokai"), lambda saved: theme_of(saved) == "monokai", "the theme monokai")
    says = reads(ARRIVING, UNSURE, within=15)
    picture("system-colours-monokai")
    record("Monokai chosen, Aspetto still open")
    if not says:
        raise Wrong(f"Android builds from the light theme's colour, Monokai is chosen, and the card says: {' | '.join(card_says())}")
    page_top("Scuro")
    saves(lambda: tap("Scuro"), lambda saved: theme_of(saved) == "dark", "the theme dark")
    bring(swatch("dark", ACCENT))
    saves(lambda: tap(swatch("dark", ACCENT)), lambda saved: saved.get("tunings", {}).get("dark", {}).get("accent") == ACCENT, f"the accent {ACCENT}")
    says = reads(ARRIVING, UNSURE, within=15)
    picture("system-colours-dark")
    record(f"The dark theme with the accent {ACCENT}, Aspetto still open")
    if not says:
        raise Wrong(f"Android builds from the light theme's colour, the dark theme with {ACCENT} is chosen, and the card says: {' | '.join(card_says())}")
    held(heard, only(light), "the theme and the accent were still being chosen")

    # Aspetto closed: now Android gets them, once, with the accent first.
    close()
    if not gets(only(chosen), heard):
        record("Aspetto closed, and Android has not the colours with the accent")
        got = told()[heard:]
        if got or logged:
            raise Wrong(f"with the accent {ACCENT} on the dark theme and Aspetto closed, Android got {said(got)} from the wallpaper, and not {' '.join(chosen)}")
        # Its log never said what it got, and System UI has new colours only when the screen goes off.
        screen_off(has(only(chosen)))
        if system_ui()[1] != chosen:
            raise Wrong(f"with the accent {ACCENT} on the dark theme, System UI has {system_ui()[1]} from the wallpaper, and not {' '.join(chosen)}")
    got = told()[heard:]
    if any(colours != chosen for colours, _ in got):
        raise Wrong(f"with the accent {ACCENT} on the dark theme, Android got {said(got)} from the wallpaper, and not only {' '.join(chosen)}")
    how_accent = built(only(accent), " ".join(chosen), any(took for _, took in got))
    stands(ALL_SET, False)
    picture("system-colours-closed")
    says = reads(IN_USE)
    picture("system-colours-accent")
    record(f"Aspetto closed: Android built from the accent {how_accent}")
    if not says:
        raise Wrong(f"Android builds its palette from the accent {accent}, and the card says: {' | '.join(card_says())}")
    stayed("for the accent")

    # Outside myGlass: the quick settings, in the colour chosen.
    home()
    adb("shell", "cmd statusbar expand-settings")
    time.sleep(3)
    picture("system-colours-quick")
    adb("shell", "cmd statusbar collapse")
    seen = None
    when = "only once Aspetto was closed" if logged else "when, this Android does not write"
    proven = (f"For the light theme Android got {' '.join(light)} and built its palette from the first {how}; with {ACCENT} chosen on the dark "
              f"theme it got {' '.join(chosen)}, {when}, and built from it {how_accent}; {reading}")

    # A photo as the wallpaper of a theme whose accent nobody chose: the colour most of it is comes first. It is picked
    # in Android's own picker, opened from Aspetto after another theme was chosen: Android is told nothing meanwhile,
    # or the whole phone would change its colours under the picker, for a theme that is still being made. The group about
    # the phone is closed all the while, but for what it says to be read: it is the page that holds the colours, and lets
    # them go.
    try:
        to_gallery()
        heard = len(told())
        stands(ALL_SET, False)
        page_top("Monokai")
        saves(lambda: tap("Monokai"), lambda saved: theme_of(saved) == "monokai", "the theme monokai")
        # Android's picker for a file first: it covers the whole screen, and the Home under it is stopped, as it is
        # when the user leaves it. It is left with the Back button, with no file picked.
        stops = stopped()
        unfold(EXCHANGE, OPEN_FILE)
        for _ in range(2):
            if find(OPEN_FILE):
                tap(OPEN_FILE)
            if until(lambda: front() != APP, 20):
                break
            seen = None
        else:
            raise Unseen(f"Android's picker for a file did not open. On the screen: {words()}")
        covered = until(lambda: stopped() > stops, 20)
        time.sleep(3)
        seen = None
        picture("system-colours-file")
        for _ in range(4):
            # One Back at a time, and time for it to be taken: one too many would close Aspetto.
            if front() == APP:
                break
            touch("keyevent", "KEYCODE_BACK")
            until(lambda: front() == APP, 8)
        seen = None
        if not on_screen(lambda: front() == APP and find("Chiudi"), 20):
            raise Unseen(f"Aspetto was not there after Android's picker for a file. In front: {front()}. On the screen: {words()}")
        held(heard, only(chosen), "the theme was chosen and Android's picker for a file was open")
        under = "which stopped the Home under it" if covered else "under which the Home was not seen to stop"
        # What picks it is looked for further down, and the page is at its end.
        page_top(CARD)
        pick_photo("monokai", "system-colours-picker")
        says = reads(ARRIVING, UNSURE, within=15)
        picture("system-colours-photo-chosen")
        record("Monokai with a photo as its wallpaper, Aspetto still open")
        if not says:
            raise Wrong(f"Android builds from the accent, Monokai with a photo is chosen, and the card says: {' | '.join(card_says())}")
        shut()
        held(heard, only(chosen), f"the theme and the photo were still being chosen, Android's picker open in between, and {CARD} was closed")
        close()
        if not gets(of_photo, heard):
            record("Aspetto closed, and Android has not the colours of the photo")
            got = told()[heard:]
            if got or logged:
                raise Wrong(f"with a photo that is {MOST} for the most part as the wallpaper of Monokai, Android got {said(got)} from the wallpaper")
            screen_off(has(of_photo))
            if not of_photo(system_ui()[1]):
                raise Wrong(f"with a photo that is {MOST} for the most part as the wallpaper of Monokai, System UI has {system_ui()[1]} from the wallpaper")
        got = told()[heard:]
        if not all(of_photo(colours) for colours, _ in got):
            raise Wrong(f"with a photo that is {MOST} for the most part as the wallpaper of Monokai, Android got {said(got)} from the wallpaper")
        gave = " ".join(got[-1][0] if got else system_ui()[1])
        how_photo = built(lambda colour: alike(colour, most), gave, any(took for _, took in got))
        says = reads(IN_USE)
        picture("system-colours-photo")
        record(f"Aspetto closed: Android built from the photo {how_photo}")
        if not says:
            raise Wrong(f"Android builds its palette from the photo's {gave.split()[0]}, and the card says: {' | '.join(card_says())}")
        stayed("for the colours of the photo")
        home()
        adb("shell", "cmd statusbar expand-settings")
        time.sleep(3)
        picture("system-colours-quick-photo")
        adb("shell", "cmd statusbar collapse")
        seen = None
    except Unseen as error:
        # Not left in Android's picker, for the picture that is taken after every check.
        touch("keyevent", "KEYCODE_HOME")
        raise Unseen(f"{proven}. But the photo: {error}")
    home()
    proven = (f"{proven}; with a photo that is {MOST} for the most part as the wallpaper of Monokai it got {gave}, and built from it {how_photo}; "
              f"nothing while Android's pickers were open, the one for a file, {under}, and the one for a photo")

    # What the user picks on Android's own screen for the wallpaper and the colours is written in a setting, which the
    # card reads. The setting is written here as that screen writes it, and System UI builds the palette anew from it,
    # as it does then.
    was = style()
    part = "what is picked on Android's own screen"
    try:
        # A more vivid variant of the colours of the wallpaper, taken while the card is on the screen: it says so where
        # it stands, and nothing is touched. They are in use as before, and no longer faint.
        whole_card()
        picks(styled(color_source="home_wallpaper", color_both="1", theme_style="VIBRANT"))
        says = on_screen(lambda: find(IN_USE) and not find(FAINT), 25)
        picture("system-colours-vivid")
        record("A more vivid variant written in Android's setting")
        if not says:
            raise Wrong(f"Android builds a more vivid palette from the wallpaper, and the card says: {' | '.join(card_says()) or f'nothing, but there is {words()}'}")
        # Another colour than the wallpaper's: Android keeps it whatever the wallpaper gives, and the card says where
        # to change that.
        home()
        picks(styled(color_source="preset", system_palette=PICKED, accent_color=PICKED))
        stands(ONE_LEFT, True)
        says = reads(OTHER)
        picture("system-colours-other")
        record("Another colour than the wallpaper's written in Android's setting")
        if not says:
            raise Wrong(f"another colour than the wallpaper's is picked in Android's setting, and the card says: {' | '.join(card_says())}")
        # As it was: the colours of the wallpaper again, in the way Android starts with.
        home()
        picks(was)
        says = reads(IN_USE)
        record("Android's setting as it was")
        if not says or not find(FAINT):
            raise Wrong(f"Android's setting is as it was, with the colours of the wallpaper, and the card says: {' | '.join(card_says())}")
        stayed("for what was written in its setting")
        proven = (f"{proven}; with a more vivid variant written in Android's setting, as its own screen for the colours writes it, the card no "
                  "longer says that the colours are faint; with another colour picked there it says so")
        # The button of the card leads to Android's screen for wallpaper and colours: at once where that is the app
        # myGlass asks by name, and through Android's list of the apps that set a wallpaper where it is not. Last, and
        # with everything as it was: that screen is Android's, and draws both screens of the phone before it answers.
        part = "the button of the card"
        tap("Apri")
        led = until(lambda: front() not in (APP, None), 15)
        time.sleep(3)
        seen = None
        picture("system-colours-style")
        if not led:
            leads = "opens nothing on this Android"
        elif front() in LISTS:
            leads = "opens Android's list of the apps that set a wallpaper"
        else:
            leads = f"opens {front()}"
        part = f"the Home after the button of the card, which {leads}"
        touch("keyevent", "KEYCODE_HOME")
        until(lambda: front() == APP, 15)
        seen = None
        home()
    except Unseen as error:
        touch("keyevent", "KEYCODE_HOME")
        raise Unseen(f"{proven}. But {part}: {error}")
    finally:
        if style() != was:
            restyle(was)
    return f"{proven}; the button of the card {leads}; and Android, that took other colours six times, never made the Home again"


# The theme that myGlass finds saved when it starts again: its colours are far from those the check before leaves, and as
# they are written Android would read them again beginning with another one.
AFTER_RESTART = "sunrise"
# Where Android writes the colours of the wallpaper, each time the wallpaper's service connects. It reads them again
# when the phone starts.
SAVED = "/data/system/users/0/wallpaper_info.xml"


def place(colour, table=16):
    """Where a colour falls in the table of one of Android's maps, which give their keys back by this, and not in the
    order they were put in. The colours of a wallpaper are the keys of such a map."""
    value = int(colour, 16)
    return (value ^ value >> 16) & (table - 1)


def as_saved(colours):
    """The order in which Android writes the colours that a live wallpaper gave it."""
    return sorted(colours, key=place)


def read_again(saved):
    """The order in which Android has them when the phone starts and it reads what it wrote. They go through a map made
    for as many as they are, and through two more while it looks for the main ones, which with no count of the pixels of
    each stay as the last map gives them. The first is the one the palette of the phone is built from."""
    table = 1
    while len(saved) > table * 3 // 4:
        table *= 2
    return sorted(sorted(saved, key=lambda colour: place(colour, table)), key=place)


def saved_colours():
    """What Android wrote of the colours of the wallpaper of the Home: the main ones, in the order the wallpaper gave
    them, and all of them, which are the ones it reads again."""
    home = re.search(r"<wp [^>]*>", adb("shell", f"abx2xml {SAVED} - 2> /dev/null || cat {SAVED}"))
    values = dict(re.findall(r' (\w+)="(-?\d+)"', home[0])) if home else {}
    return [[f"{int(values[f'{kind}{at}']) & 0xFFFFFFFF:08x}" for at in range(int(values.get(count, 0)))]
            for kind, count in (("colorValue", "colorsCount"), ("allColorsValue", "allColorsCount"))]


def system_colours_restart():
    """The process of myGlass is killed, as Android does when it needs the memory, with another theme just written in
    settings.json: it starts again as after an update, or when the phone starts. Its wallpaper must give Android the
    colours of that theme. Android asks a wallpaper for its colours when it has none; Android 15 also when it starts
    again, and later ones do not: there it must say them by itself.

    Each time the wallpaper's service connects Android writes the colours it has, and when the phone starts it reads
    them again in the order of its maps. Whatever the wallpaper gave must still begin with the same colour then; and
    what Android wrote must be in the order that this counts on.

    The widget of another app is looked at on the Home of the new process. Then the screen goes off and on, which is
    when Android takes the new colours: it does not make the Home anew for them."""
    old, saved, began = running(), settings(), time.monotonic()
    if not old or f"mWallpaperComponent=ComponentInfo{{{APP}/" not in adb("shell", "dumpsys", "wallpaper"):
        raise Unseen("myGlass is not the wallpaper: system-colours did not get to set it")
    wanted, had, start = given(*of_theme(AFTER_RESTART)), system_ui()[1], len(told())
    if not had or had == wanted:
        raise Unseen(f"before this, Android says that it has {had} from the wallpaper")
    since = lambda: [colours for colours, _ in told()[start:]]
    said = lambda several: "; ".join(map(" ".join, several)) or "nothing"

    was, saved["theme"] = theme_of(saved), AFTER_RESTART
    start_with(saved)
    started = time.monotonic()
    if theme_of(settings()) != AFTER_RESTART:
        raise Unseen(f"myGlass was killed and started again, and it has the theme {theme_of(settings())}")

    faults, notes = [], []
    try:
        need_guest()
        guest_page()
        drawn("After myGlass was killed and started again")
    except Unseen as unseen:
        notes.append(f"the widget of another app was not seen after that ({unseen})")
    except Wrong as wrong:
        faults.append(str(wrong))
    homes_made = made()
    if until(lambda: wanted in since(), 20):
        notes.append(f"Android got {' '.join(wanted)} within {time.monotonic() - started:.0f} s of the start")

    # For Android to take what it got.
    screen_off(lambda: system_ui()[1] == wanted)
    built, has = system_ui()[:2]
    if has != wanted:
        faults.append(f"myGlass was killed and started again with the theme {AFTER_RESTART}, whose colours are {' '.join(wanted)}. Since then "
                      f"Android got {said(since())} from the wallpaper, and it has {' '.join(has or ['nothing'])}")
    elif built != wanted[0]:
        faults.append(f"Android has {' '.join(has)} from the wallpaper, and builds its palette from {built}")
    else:
        notes.append(f"it builds its palette from {built}")
        # Outside myGlass: the quick settings, in the colour of the theme.
        quick_settings("system-colours-restart-quick")
        if made() != homes_made:
            faults.append("Android made the Home again for the colours it took")

    # When the phone starts, what the wallpaper gave must begin with the same colour.
    for colours in dict.fromkeys(map(tuple, [had, has or had] + since())):
        again = read_again(as_saved(colours))
        if again[0] != colours[0]:
            faults.append(f"the wallpaper gave {' '.join(colours)}, which Android reads again as {' '.join(again)} when the phone starts: its palette "
                          f"would be built from {again[0]}")
    main, every = saved_colours()
    if not every:
        notes.append(f"there are no colours in what Android wrote of the wallpaper: {SAVED}")
    elif every != as_saved(main):
        faults.append(f"Android wrote the colours {' '.join(main)} as {' '.join(every)}, and not as {' '.join(as_saved(main))}: the order it reads "
                      "them again in is not the one this check counts on")
    elif read_again(every)[0] != main[0]:
        faults.append(f"Android wrote the colours {' '.join(main)} as {' '.join(every)}, and reads them again beginning with {read_again(every)[0]}")
    else:
        notes.append(f"of the colours it had before, {' '.join(main)}, it wrote {' '.join(every)}, which read again begin with {read_again(every)[0]}")

    with (OUT / "system-colours-restart.txt").open("a") as record:
        record.write(f"Android {adb('shell', 'getprop ro.build.version.release').strip()}: {was}, then {AFTER_RESTART} written just before myGlass was killed\n"
                     f"  from the wallpaper Android had: {' '.join(had)}\n"
                     f"  the theme's colours, as the wallpaper gives them: {' '.join(wanted)}\n"
                     f"  colours from the wallpaper since myGlass was killed: {said(since())}\n"
                     f"  System UI: {'; '.join(system_ui()[2])}\n"
                     f"  Android wrote, the main colours and all of them: {' '.join(main)} | {' '.join(every)}\n"
                     f"  read again when the phone starts: {said(read_again(as_saved(colours)) for colours in [had] + since())}\n"
                     f"  {time.monotonic() - began:.0f} seconds, {started - began:.0f} of them to start again\n")
    if faults:
        raise Wrong("; ".join(faults + notes))
    if not every:
        raise Unseen("; ".join(notes))
    return "; ".join(notes)


def theme(name, id):
    def run():
        if not find("Cerca"):
            home()
        before = colours()
        look()
        saves(lambda: tap(name), lambda saved: theme_of(saved) == id, f"the theme {id}")
        home()
        if not until(lambda: apart(colours(), before) > 30, 20):
            raise Wrong("the theme is saved, but the Home has the colours of the one before")
    return run


def ready_widget():
    edit()
    go(lambda: tap("Widget"), "Nuovo widget")
    bring(DIAL)
    picture("widget-gallery")
    saves(lambda: tap(DIAL), lambda saved: any(one.get("name", {}).get("it") == DIAL for one in widgets(saved)), "the widget")
    if not wait(DIAL, "Fine"):
        raise Wrong("the widget is saved, but it is not on the Home")


def made_widget():
    edit()
    go(lambda: tap("Widget"), "Nuovo widget")
    go(lambda: tap("Nuovo widget"), "Salva", "Anello")
    go(lambda: tap("Anello"), "Salva", "Batteria")
    picture("widget-editor")
    ours = lambda one: not one.get("name") and {part["kind"] for part in one["parts"]} == {"text", "ring"}
    saves(lambda: tap("Salva"), lambda saved: any(map(ours, widgets(saved))), "the widget made in the editor")
    go(lambda: tap("Fine"), "Cerca", DIAL)


def full_page():
    """The first page of the Home with something in each of its cells, and no other page, as whoever put there all they
    use has it: what is added then takes a page more, that was not there."""
    saved = settings()
    tiles = [tile for tile in saved.get("home", {}).get("tiles", []) if not tile.get("page")]
    app = next((tile["app"] for tile in tiles if tile.get("app")), None)
    if not app:
        raise Unseen("the first page of the Home has no app to fill it with")
    taken = {(tile.get("col", 0) + i, tile.get("row", 0) + j) for tile in tiles for i in range(tile.get("w", 1)) for j in range(tile.get("h", 1))}
    tiles += [{"id": f"full-{col}-{row}", "app": app, "col": col, "row": row} for row in range(6) for col in range(4) if (col, row) not in taken]
    saved["home"]["tiles"] = tiles
    start_with(saved)
    home()


@contextmanager
def moving(pace):
    """The apps move meanwhile, this many times slower than on a phone. The action that starts the emulator takes their
    movements away: each is then over in its first frame. And as long as frames are being drawn, a second each, a finger
    is seen late: it must be down for longer to count as one that holds."""
    lines = {"settings {} global animator_duration_scale {}": pace, "settings {} secure long_press_timeout {}": 6000}
    usual = {line: adb("shell", line.format("get", "")).strip() for line in lines}
    for line, value in lines.items():
        adb("shell", line.format("put", value))
    try:
        time.sleep(2)
        yield
    finally:
        for line, value in usual.items():
            adb("shell", line.format("put", value) if re.fullmatch(r"[\d.]+", value) else line.format("delete", ""))


@contextmanager
def no_hold():
    """Meanwhile a finger that stays down doesn't count as one that holds. At a frame a second a finger that moves is seen
    late, and passes for one held still: on a page of the Home that begins to change it, and all its tiles are worked
    out for that, which is not what is looked at."""
    line = "settings {} secure long_press_timeout {}"
    usual = adb("shell", line.format("get", "")).strip()
    adb("shell", line.format("put", 6000))
    try:
        time.sleep(2)
        yield
    finally:
        adb("shell", line.format("put", usual) if re.fullmatch(r"[\d.]+", usual) else line.format("delete", ""))


def tap_moving(text):
    """Touches the text while the apps move as on a phone: a movement that something stops right there goes nowhere on a
    phone, and here, over in its first frame, it arrives all the same. Only for as long as it takes: a Home that is being
    changed never rests, and uiautomator finds nothing on it."""
    with moving(1):
        tap(text)
        time.sleep(6)


def went_to(name, tile, *beside):
    """What was just added, which is this [tile] of the Home, is on the page after the full one, and the Home has gone
    there by itself: its [name] is on the screen with what is [beside] it, and nothing of the first page is."""
    page = tile.get("page", 0)
    if page != 1:
        raise Unseen(f"the first page of the Home was full, and {name} is on page {page + 1}")
    if not wait(name, *beside):
        raise Wrong(f"{name} is on the second page of the Home, and the Home did not go there. On the screen: {words()}")
    if find("Orologio grande"):
        raise Wrong(f"the Home stopped between its first page and that of {name}")


def added_widget():
    """Whoever adds a widget and doesn't see it thinks that nothing happened."""
    full_page()
    edit()
    go(lambda: tap("Widget"), "Nuovo widget")
    bring(DIAL)
    dials = lambda saved: [tile for tile in saved["home"]["tiles"] if ((tile.get("widget") or {}).get("name") or {}).get("it") == DIAL]
    saves(lambda: tap_moving(DIAL), dials, "the widget")
    went_to(DIAL, dials(settings())[0], "Fine")


def added_icon():
    """The same with an app, from its menu in the list of all of them."""
    full_page()
    own_menu()
    icons = lambda saved: [tile for tile in saved["home"]["tiles"] if (tile.get("app") or "").startswith(f"{APP}/")]
    saves(lambda: tap_moving("Aggiungi alla Home"), icons, "the icon of myGlass on the Home")
    went_to(OWN, icons(settings())[0], "Cerca")


def comes_back(end):
    """The same theme and the same widgets after [end]: in the file, and on the screen."""
    def run():
        second_page()
        saved, before = settings(), colours()
        restart(end)
        home(fault=Wrong)
        if not wait("Orologio grande", "Batteria", "Oggi", within=10):
            raise Wrong(f"the first page lost its widgets. On the screen: {words()}")
        second_page(fault=Wrong)
        now = settings()
        if (theme_of(now), now.get("home")) != (theme_of(saved), saved.get("home")):
            raise Wrong("settings.json has another theme or another Home")
        if not until(lambda: apart(colours(), before) < 15, 20):
            raise Wrong(f"the second page does not look as it did: {apart(colours(), before):.0f} apart")
    return run


def import_theme():
    downloaded(FILE, json.dumps(THEME).encode())
    look()
    unfold(EXCHANGE, OPEN_FILE)
    pick_file(OPEN_FILE, FILE)
    picture("theme-picker")
    has = lambda saved: theme_of(saved) == THEME["id"] and any(one["id"] == THEME["id"] for one in saved.get("imported", []))
    saves(lambda: tap(FILE), has, "the imported theme")


def delete_theme():
    """The theme on the screen goes away under it: this used to crash."""
    note = ""
    if theme_of(settings()) != THEME["id"]:
        saved = settings() | {"imported": [THEME], "theme": THEME["id"]}
        adb("shell", f"cat > {SETTINGS}", input=json.dumps(saved))
        restart()
        note = "with the theme written in settings.json by hand"
    home()
    picture("theme-imported")
    look()
    unfold(EXCHANGE, "Elimina")
    saves(lambda: tap("Elimina"), lambda saved: theme_of(saved) == "dark" and not saved.get("imported"), "a Home without the theme")
    return note


def ended_behind():
    """Android ends myGlass while a selector of its own is over it, as it does when it needs the memory for what is on
    the screen. All it has of myGlass then is what myGlass gave it to keep as it left the screen."""
    global pid
    old = running()
    time.sleep(3)
    adb("shell", "am", "kill", APP)
    if not until(lambda: running() != old, 10):
        raise Unseen(f"Android did not end myGlass behind its selector. In front: {front()}")
    pid = running()


def chosen_later():
    """What is chosen in Android's selector of files comes to myGlass also when Android has ended it meanwhile: the copy
    of everything is in the file that was asked for, and a theme is put on. And the page is there again, with the button
    that was touched. Lost, nobody would hear of it; and the file for the copy would be there, with nothing in it.

    And a copy is read by who has left the welcome for another app, where the copy was looked for, and is back with the
    Home button: the welcome has stayed, also when Android has ended myGlass meanwhile, and what is chosen past it, in
    Aspetto, is for the same one."""
    global pid
    lost = []
    home()
    look()
    unfold(COPY, "Esporta")
    go(lambda: find("Save") or tap("Esporta"), "Save", within=25)
    ended_behind()
    tap("Save")
    copies = lambda: [int(line.split()[0]) for line in adb("shell", "stat -c '%s %n' /sdcard/Download/myGlass-*.zip").splitlines() if line[:1].isdigit()]
    if not until(lambda: any(copies()), 40):
        lost.append(f"the file for the copy has nothing in it ({copies()} bytes)")
    if not wait("Il file è salvato.", within=20):
        lost.append(f"nothing says that the copy is saved. On the screen: {words()}")
    picture("chosen-later-copy")

    downloaded(FILE, json.dumps(THEME).encode())
    home()
    look()
    unfold(EXCHANGE, OPEN_FILE)
    pick_file(OPEN_FILE, FILE)
    ended_behind()
    tap(FILE)
    if not until(lambda: theme_of(settings()) == THEME["id"], 40):
        lost.append(f"the theme of the file is not put on, but {theme_of(settings())}")
    if not wait("Aspetto", "Chiudi", OPEN_FILE, within=20):
        lost.append(f"the page is not there again. On the screen: {words()}")

    if any(copies()):
        copy = adb("shell", "ls /sdcard/Download/myGlass-*.zip").split()[0].rpartition("/")[2]
        adb("shell", f"cat > {SETTINGS}", input=json.dumps(settings() | {"theme": "dark", "welcome": True}))
        pid = ""
        adb("shell", "am", "force-stop", APP)
        launch()
        welcome("With settings.json as the first time")
        # The Home button closes the welcome where it is in front: it is not touched before the welcome is stopped behind
        # the other app. And twice: what it opens the first time may be another MainActivity than the icon did. The third
        # time Android has ended myGlass meanwhile: the one that it makes again has to know that it comes from outside.
        stopped = lambda: adb("shell", "logcat -d -b events -s wm_on_stop_called").count(f"{APP}.MainActivity")
        for ended in False, False, True:
            stops = stopped()
            adb("shell", "am", "start", "-W", "-a", "android.settings.SETTINGS")
            if not until(lambda: front() == "com.android.settings" and stopped() > stops, 20):
                raise Unseen(f"Android's settings did not come over the page of the first time. In front: {front()}")
            if ended:
                ended_behind()
            touch("keyevent", "KEYCODE_HOME")
            welcome("Back from another app with the Home button" + (", with myGlass ended meanwhile" if ended else ""))
        # Who has a copy from another phone goes past the welcome, and finds it in Aspetto: here myGlass is the Home.
        past_welcome(lambda: find(BEGIN) and tap(BEGIN), "Back from another app, with Comincia")
        look()
        unfold(COPY, "Importa")
        pick_file("Importa", copy)
        ended_behind()
        tap(copy)
        if not wait("Annulla", "Sostituisci", within=40):
            lost.append(f"the copy that was chosen past the welcome, found again with the Home button, is not read. On the screen: {words()}")
        picture("chosen-later-first")
        leave("com.android.settings")
    pid = running()
    if lost:
        raise Wrong(f"with myGlass ended behind Android's selector, what was chosen there is lost: {'; '.join(lost)}")
    return f"a copy of {copies()[0] // 1024} KB, the theme {THEME['id']}, and that copy read past the welcome"


# What can be chosen in Aspetto besides the theme.

# A shape for the icons, round but for one corner: by what is read aloud for it, and by its name in settings.json.
DROP = "Goccia", "drop"
# The button that opens the screen where the wallpaper is laid; one that is only there; the switch for the same photo
# with every theme; what the wallpaper is darkened with.
ADJUST, UNDO, EVERY, DARKEN = "Regola", "Togli le modifiche", "Con tutti i temi", "Scurimento"
# In the middle of the bar at the top, where Android writes nothing and the Home shows only its wallpaper.
BARE = 440, 12, 640, 52
# Where the bar at the bottom begins: it is 24 dp high.
BAR = 2400 - 63


def pixels(box):
    """What the screen has in a box now: its rows, four bytes for each point."""
    raw = adb("exec-out", "screencap", binary=True)
    if len(raw) < 1000:
        raise Unseen("the emulator gives no picture")
    wide, high = struct.unpack("<II", raw[:8])
    start = len(raw) - wide * high * 4
    left, top, right, bottom = box
    return [raw[start + (y * wide + left) * 4:start + (y * wide + right) * 4] for y in range(top, bottom)]


def quarters(before, after):
    """How much of each quarter of a box changed between two [pixels] of it: top left, top right, bottom left, bottom
    right."""
    high, wide, changed = len(before), len(before[0]) // 4, [0] * 4
    for y, (row, other) in enumerate(zip(before, after)):
        for x in range(wide):
            if any(abs(row[x * 4 + i] - other[x * 4 + i]) > 24 for i in range(3)):
                changed[2 * (2 * y >= high) + (2 * x >= wide)] += 1
    return [many / (wide * high / 4) for many in changed]


def look_shape():
    """Another shape for the icons: they are cut to it at once on the Home, where a drop keeps its top right corner and
    loses the other three, and still are when myGlass starts again. On the last icon of the dock, the camera, which has a
    colour of its own up to the edge: the plate behind the drawing of an old one is near the colour of the dock."""
    wears("dark")
    home()
    icon = next(reversed(docked()), None)
    if not icon or settings().get("iconShape"):
        raise Unseen(f"there is no icon in the dock, or the icons have already the shape {settings().get('iconShape')}")
    was = pixels(icon)
    look()
    bring(DROP[0])
    saves(lambda: tap(DROP[0]), lambda saved: saved.get("iconShape") == DROP[1], f"the shape {DROP[1]}")
    picture("look-shape-chosen")

    def cut():
        """Whether the icon has changed at three corners and not at the fourth, and by how much at each."""
        left, right, *low = quarters(was, pixels(icon))
        return min(left, *low) > 0.02 and right < min(left, *low) / 2, " ".join(f"{part:.3f}" for part in (left, right, *low))

    home()
    if not until(lambda: cut()[0], 20):
        raise Wrong(f"the shape is saved, and the last icon of the dock is not cut to it: its corners changed by {cut()[1]}")
    restart()
    home(fault=Wrong)
    if settings().get("iconShape") != DROP[1] or not until(lambda: cut()[0], 20):
        raise Wrong(f"after a force-stop the shape is saved as {settings().get('iconShape')}, and the corners of the icon are {cut()[1]} apart from the first shape")
    return f"the corners of an icon changed by {cut()[1]}, the top right one less than the others"


def look_wallpaper():
    """A photo in place of the wallpaper of the light theme, then behind every theme; laid with a finger and darkened on
    the screen that is there for it. The Home is darker at once, with another theme too, and when myGlass starts again."""
    to_gallery()
    wears("light")
    look()
    pick_photo("light", "look-wallpaper-picker")
    bring(EVERY)
    saves(lambda: tap(EVERY), lambda saved: saved.get("photo") and saved["photo"] == saved.get("photos", {}).get("light"), "the photo for every theme")
    home()
    # The top of the picture is in one colour, which is what the bare wallpaper is to have.
    colour = [int(MOST[at:at + 2], 16) for at in (1, 3, 5)]
    top = lambda: list(pixels(BARE)[20][400:403])
    if not until(lambda: max(abs(a - b) for a, b in zip(top(), colour)) < 16, 20):
        raise Wrong(f"the photo is saved, and at its top the Home has the colour {top()} and not {colour}")
    bright = lights(BARE)[0]

    look()
    bring(ADJUST)
    go(lambda: tap(ADJUST), DARKEN, UNDO)
    laid = lambda saved: saved.get("lays", {}).get(saved["photo"], {})

    def slide(title, part):
        """A finger takes the knob of a slider to a part of its way. The sliders are out of sight while a finger moves the
        photo, and come back once it is lifted: they are waited for."""
        boxes = next(filter(None, (views(content_desc=title) for _ in range(6))), None)
        if not boxes:
            raise Unseen(f"the slider {title} is not on the screen, but: {words()}")
        left, top, right, bottom = min(boxes, key=lambda box: box[3] - box[1])
        # The middle of the knob stops 12 dp from either end.
        y, at = (top + bottom) // 2, lambda part: round(left + dp(12) + (right - left - 2 * dp(12)) * part)
        drag((at(0), y), (at(part), y))

    saves(lambda: slide("Ingrandimento", 1 / 3), lambda saved: 1.6 < laid(saved).get("zoom", 1) < 2.4, "the photo twice as large")
    # The picture goes with the finger, up and to the left: what comes to the middle is what was below it and to its right.
    saves(lambda: drag((800, 1000), (500, 600)), lambda saved: laid(saved).get("x", 0.5) > 0.55 and laid(saved).get("y", 0.5) > 0.55, "where the photo was moved to")
    saves(lambda: slide(DARKEN, 0.75), lambda saved: 0.65 < laid(saved).get("dark", 0) < 0.85, "the photo darkened")
    picture("look-wallpaper-laid")
    lay = laid(settings())
    go(lambda: tap("Fine", near="Sfondo"), "Aspetto", "Chiudi")
    home()
    # At the end of its way the slider leaves a fifth of the light, as `shade` of the app says.
    dimmed = lambda: abs(lights(BARE)[0] - bright * (1 - 0.8 * lay["dark"])) < 0.05
    if not until(dimmed, 20):
        raise Wrong(f"the photo is saved as {lay}, and the wallpaper of the Home went from {bright:.2f} to {lights(BARE)[0]:.2f}")
    picture("look-wallpaper-home")
    # Over this photo the names of the apps are white, and the dark writing of the theme would need a sheet that hides it
    # (0.92 and more): a white dock on a dark Home. So the Home is turned: the dock, the folders and the search are a veil
    # of the colour of that writing, with white on it, which is read there at 4.5 to 1 up to 0.45. And no more of a veil
    # than that takes: the light of the photo is still seen in it. Looked at where nothing is on it, between the first two
    # icons of the dock, and beside the dock, where the photo is bare.
    icons = [centre(box) for box in docked()[:2]]
    if len(icons) < 2:
        raise Unseen(f"the dock doesn't have two icons, but: {words()}")
    middle, high = (icons[0][0] + icons[1][0]) // 2, icons[0][1]
    glass, bare = lights((middle - 28, high - 40, middle + 28, high + 40), (2, high - 40, 18, high + 40))
    if glass > 0.45 or glass > bare + 0.05:
        raise Wrong(f"over that photo the Home of a light theme is to be written in white on a veil: the dock is as light as {glass:.2f}, and the photo beside it {bare:.2f}")
    if glass < bare * 0.4:
        raise Wrong(f"over that photo the dock of a light theme is a slab and not a veil: it is as light as {glass:.2f}, and the photo beside it {bare:.2f}")
    # With another theme, and in another process: the photo is behind it too, laid as it was.
    wears("monokai")
    if not until(dimmed, 20) or laid(settings()) != lay:
        raise Wrong(f"with another theme the photo is laid as {laid(settings())}, it was {lay}, and the wallpaper is {lights(BARE)[0]:.2f}")
    return (f"laid as {lay}: the wallpaper went from {bright:.2f} to {lights(BARE)[0]:.2f}, with another theme too, and the dock of a light one over it is as light as {glass:.2f}, "
            f"where the photo is {bare:.2f}")


def look_search():
    """The page that says where to search, from Aspetto. Contacts and files are turned on, and Android, which is asked
    each time, is told no: they stay off, and the page says why. The web is turned off. All that was wanted is saved."""
    if looks():
        raise Unseen(f"where to search was already chosen: {looks()}")
    look()
    bring("Ricerca")
    go(lambda: find("Cosa trova") or tap("Ricerca"), "Cosa trova", fault=Wrong)
    no = lambda: views(resource_id="com.android.permissioncontroller:id/permission_deny_button")
    page = lambda: views(package="com.android.settings", checkable="true")
    answers = ("Contatti", no, lambda: touch("swipe", *centre(no()[0]) * 2, 60)), ("File", page, lambda: touch("keyevent", "KEYCODE_BACK"))
    for place, asked, answer in answers:
        bring(place)
        for _ in range(2):
            tap(place)
            if until(asked, 20):
                break
        else:
            raise Wrong(f"{place} was turned on, and Android did not ask. In front: {front()}. On the screen: {words()}")
        answer()
        if not on_screen(lambda: place in refused(), 25):
            raise Wrong(f"Android was told no for {place}, and the page says so of {sorted(refused()) or 'nothing'}. On the screen: {words()}")
    # Of the first it still says so, further up than the screen reaches by now.
    for _ in range(3):
        if find(answers[0][0]):
            break
        touch("swipe", 540, 900, 540, 1900, 1500)
        time.sleep(1)
    says_no(*(place for place, _, _ in answers))
    picture("look-search-refused")
    bring("Sul web")
    # A switch says whether it is on to who has the screen read aloud: this one is, before it is touched.
    before = read_aloud("Sul web")
    for _ in range(2):
        tap("Sul web")
        if until(lambda: looks() == {"People": True, "Files": True, "Web": False}, 8):
            break
    else:
        raise Wrong(f"contacts and files were turned on and the web off, and what is saved is {looks()}")
    if (before, read_aloud("Sul web")) != ("on", "off"):
        raise Wrong(f"the web was on and is off, and its switch said {before} and now says {read_aloud('Sul web')}")
    # Closed, there is Aspetto again, where it was left. As long as it is not, that row is there.
    go(lambda: find("Sul web") and tap("Chiudi"), "Aspetto", "Ricerca", fault=Wrong)


def look_copy():
    """Everything out to a file and back in from it. In between it is another myGlass: another theme, no photo, a Home
    without most of its things, nothing chosen for the search. What comes back is all as it was, the photo too, and the
    widget of another app is the one Android has. A file cut short changes nothing. The contacts and the files that the
    copy looks in are not allowed here, as on another phone: Android is not asked by itself, and their page says so. A
    place to search that this version does not know, as a copy of a later one may have, comes back with the others."""
    need_guest()
    home()
    before, places, folder = settings(), looks(), SETTINGS.rpartition("/")[0] + "/photos"
    photo = before.get("photo")
    if not photo or before.get("iconShape") != DROP[1] or not places:
        raise Unseen(f"there is no photo, no shape or no place to search to take along: {photo}, {before.get('iconShape')}, {places}")
    places["Someday"] = True
    old = running()
    restart(lambda: adb("shell", f"kill -STOP {old}; cat > {LOOKS}; kill -9 {old}", input=json.dumps({"groups": places})))
    look()
    unfold(COPY, "Esporta")
    # Android asks where to keep it, and under which name.
    go(lambda: find("Save") or tap("Esporta"), "Save", within=25)
    picture("look-copy-where")
    copies = lambda: adb("shell", "ls /sdcard/Download/myGlass-*.zip").split()
    for _ in range(2):
        if find("Save"):
            tap("Save")
        if until(lambda: front() == APP, 20):
            break
    if not wait("Il file è salvato.", within=20) or len(copies()) != 1:
        raise Wrong(f"the card does not say that the file is saved, or it is not there: {copies()}. On the screen: {words()}")
    file = copies()[0]
    copy = subprocess.run(["adb", "exec-out", "cat", file], capture_output=True, timeout=60).stdout
    (OUT / "look-copy.zip").write_bytes(copy)
    with zipfile.ZipFile(io.BytesIO(copy)) as inside:
        has = {name: inside.read(name) for name in inside.namelist()}
    saved, searched = (json.loads(has.get(name, "null")) for name in ("settings.json", "search.json"))
    # And nothing else: how often each app is opened is promised to stay on the phone.
    if saved != before or not searched or searched.get("groups") != places or set(has) != {"myglass.json", "search.json", "settings.json", f"photos/{photo}"}:
        raise Wrong(f"the file has {list(has)}, its settings are {'the same' if saved == before else 'others'}, and it searches as in {searched}: see look-copy.zip")

    # Another myGlass: only the widget of another app is still on its Home, and the photo is gone from its folder.
    other = {"ready": True, "theme": "paper", "home": {"tiles": guests(before)}}
    adb("shell", f"rm {folder}/* {LOOKS}; cat > {SETTINGS}", input=json.dumps(other))
    restart()
    home()

    def bring_in(name):
        look()
        unfold(COPY, "Importa")
        pick_file("Importa", name)
        go(lambda: find(name) and tap(name), "Aspetto", "Chiudi", within=25)

    downloaded("rovinata.zip", copy[:len(copy) * 2 // 3])
    bring_in("rovinata.zip")
    if not on_screen(lambda: any(name.startswith("Questa non è una copia") for names, _ in screen() for name in names), 20):
        raise Wrong(f"a file cut short is not refused. On the screen: {words()}")
    picture("look-copy-refused")
    if theme_of(settings()) != "paper" or len(settings()["home"]["tiles"]) != len(guests(before)) or looks():
        raise Wrong(f"a file cut short was refused, and it changed what there is: {settings()}, {looks()}")
    home()
    bring_in(file.rpartition("/")[2])
    if not wait("Annulla", "Sostituisci", within=20) or not any(name.startswith("Copia del ") for names, _ in screen() for name in names):
        raise Wrong(f"before it changes everything it does not ask. On the screen: {words()}")
    # Where the card was there was no room for the question: the page moves by itself, until it is above Android's bar.
    if not on_screen(lambda: (find("Sostituisci") or [2400])[-1] < BAR):
        raise Wrong(f"the button that says yes is under the bar of Android, at {find('Sostituisci')}")
    picture("look-copy-asks")
    saves(lambda: find("Sostituisci") and tap("Sostituisci"), lambda saved: saved == before, "all that there was")
    if not wait("Fatto: è tutto come nella copia.", within=20):
        raise Wrong(f"it is all back, and the card does not say so. On the screen: {words()}")
    if adb("shell", "ls", folder).split() != [photo]:
        raise Wrong(f"the photo {photo} is not back: in its folder there is {adb('shell', 'ls', folder).split()}")
    if looks() != places:
        raise Wrong(f"it is all back, but it searches in {looks()}, and not in {places}")
    home()
    if not wait("Orologio grande", "Batteria", "Oggi", within=20):
        raise Wrong(f"the first page has not its widgets back. On the screen: {words()}")
    picture("look-copy-home")
    guest_page(fault=Wrong)
    drawn("After the copy was put back")
    app_list()
    go(on(OPTIONS), "Cosa trova", fault=Wrong)
    # They are on in the copy, and not allowed here.
    says_no("Contatti", "File")
    return f"{file.rpartition('/')[2]}, {len(copy) // 1024} KB: {', '.join(has)}"


def look_moved():
    """The same copy as another user of the phone would have made it, whose apps have another number, and with two apps on
    its Home that are not here, one with its icon and one with its widget. It is put back from Aspetto, past the welcome of
    a new phone. Before, it says how many are missing. After, every icon is that of the app that is here,
    nothing is left of those two, the widget of the other app waits to be touched, and the page is still there to say so,
    also once the theme of the copy has come."""
    need_guest()
    try:
        with zipfile.ZipFile(OUT / "look-copy.zip") as inside:
            has = {name: inside.read(name) for name in inside.namelist()}
    except OSError:
        raise Unseen("there is no copy to change: look-copy made none")
    cover, was, there = (json.loads(text) for text in (has["myglass.json"], has["settings.json"], has["settings.json"].replace(b'#0"', b'#10"')))
    if cover.get("profile") != "0" or there == was:
        raise Wrong(f"the copy does not say which user made it, or has no app: {cover}")
    there["home"]["tiles"] += [
        {"id": "gone", "app": "org.example.gone/.Main#10", "page": 8},
        {"id": "gone-too", "guest": {"id": 987656, "provider": "org.example.too/.Widget#10"}, "page": 8, "row": 1, "w": 2, "h": 2},
    ]
    has |= {"myglass.json": json.dumps(cover | {"profile": "10"}).encode(), "settings.json": json.dumps(there).encode()}
    file, name = io.BytesIO(), "altrove.zip"
    with zipfile.ZipFile(file, "w", zipfile.ZIP_DEFLATED) as out:
        for entry, content in has.items():
            out.writestr(entry, content)
    downloaded(name, file.getvalue())

    # Not with the Home button, which closes the welcome. Past it, as myGlass is the Home here, with Comincia.
    start_with({}, launch)
    welcome("Started as on a new phone")
    past_welcome(lambda: find(BEGIN) and tap(BEGIN), "Started as on a new phone, with Comincia")
    look()
    unfold(COPY, "Importa")
    pick_file("Importa", name)
    go(lambda: find(name) and tap(name), "Aspetto", "Chiudi", within=25)
    # All of it above Android's bar: what goes on under it is not read.
    says = lambda start, end="": any(one.startswith(start) and one.endswith(end) and len(box) == 4 and box[3] < BAR for names, box in screen() for one in names)
    if not on_screen(lambda: says("App della copia che qui non ci sono: 2."), 20) or not find("Sostituisci"):
        raise Wrong(f"two apps of the copy are not here, and the question does not say so. On the screen: {words()}")
    picture("look-moved-asks")
    # As it was, but for the id of the widget, which Android gave for another user. The welcome is closed already, and
    # the copy leaves it as it is.
    wanted = dict(was)
    for tile in guests(wanted):
        tile["guest"].pop("id", None)
    saves(lambda: find("Sostituisci") and tap("Sostituisci"), lambda saved: saved == wanted, "the Home of the copy with the apps that are here")
    answer = "Fatto, ma senza le app che qui non ci sono.", "per rimetterli."
    on_screen(lambda: says(*answer), 20)
    # What counts is what can be read when nothing moves any more: the theme of the copy comes after its settings, with its
    # wallpaper, and the rows it adds to the page have pushed off the screen an answer that was there already.
    picture("look-moved-says")
    if not says(*answer) or not find("Chiudi"):
        raise Wrong(f"in the end the page does not say how it went, or is no longer there. On the screen: {words()}")
    # Aspetto was opened from the Home while it is changed, and goes back there.
    go(lambda: find("Chiudi") and tap("Chiudi"), "Fine", fault=Wrong)
    go(lambda: find("Fine") and tap("Fine"), "Cerca", fault=Wrong)
    if not wait("Orologio grande", "Batteria", "Oggi", within=20):
        raise Wrong(f"the first page has not its widgets back. On the screen: {words()}")
    guest_page(PUT_BACK, fault=Wrong)
    picture("look-moved-waits")
    if kept():
        raise Wrong(f"Android keeps for myGlass {kept()}, and no tile has a widget")
    return f"{len(was['home'].get('dock', []))} icons of the dock and {len(was['home']['tiles'])} tiles are as they were, and two were left out"


# The measure of the Home: its grid, its dock, how large its icons and their names are, and the lock. The first Home of
# the emulator has its first page full, three widgets over two rows of icons, and four apps in the dock.

# The title of the card of the grid in Aspetto, which the drawing of the list of the apps in a grid has too, in the block
# over it: the card is opened by what it says beside its title (grid_now).
GRID = "Griglia"
NUMBERS = {"Colonne": "cols", "Righe": "rows", "Posti nel dock": "dock"}
LOCK = "Blocca la Home"
LOCKED = "Sblocca la Home"
SIZE = "Grandezza delle icone: {}%"
# Under where the size of the icons is chosen, when that ends at what the places of the dock have room for.
DOCK_ENDS = "Più grandi non stanno nel dock."
# Under the pages: what a touch does on a page that the Home button doesn't open, and what the same button says on the one it opens.
OPEN_HERE = "Apri la Home qui"
OPENS_HERE = "La Home si apre qui"
REMOVE_PAGE = "Rimuovi la pagina"


def shape_of(saved=None):
    """The measure of the Home that is saved. What is still as at first is not in the file."""
    shape = (saved or settings()).get("home", {}).get("shape", {})
    return {"cols": shape.get("cols", 4), "rows": shape.get("rows", 6), "dock": shape.get("dock", 4)}


def on_home(saved):
    """Everything that a Home has, wherever it has it: the apps of its pages, of its dock and of the folders of both, and
    its widgets by the ids of their tiles."""
    first = saved.get("home", {})
    apps = [tile["app"] for tile in first.get("tiles", []) if tile.get("app")] + [entry for entry in first.get("dock", []) if not entry.startswith("folder:")]
    apps += [app for folder in folders(saved).values() for app in folder.get("apps", [])]
    return sorted(apps), sorted(tile["id"] for tile in first.get("tiles", []) if tile.get("widget") or tile.get("guest"))


def out_of_place(saved):
    """What a Home has where it can't be, in its measure: off its grid, one thing over another, more in the dock than
    there are places."""
    shape, first, taken, wrong = shape_of(saved), saved.get("home", {}), {}, []
    for tile in first.get("tiles", []):
        col, row, w, h = tile.get("col", 0), tile.get("row", 0), tile.get("w", 1), tile.get("h", 1)
        if min(col, row) < 0 or col + w > shape["cols"] or row + h > shape["rows"]:
            wrong.append(f"{tile['id']} is off the grid, {w} by {h} at {col},{row}")
        for place in ((tile.get("page", 0), col + i, row + j) for i in range(w) for j in range(h)):
            if place in taken:
                wrong.append(f"{tile['id']} is over {taken[place]} at {place}")
            taken[place] = tile["id"]
    if len(first.get("dock", [])) > shape["dock"]:
        wrong.append(f"the dock has {len(first['dock'])} things in {shape['dock']} places")
    return wrong


def grid_now():
    """What the card of the grid says beside its title, its columns and its rows: a touch there opens it, as one on the
    title does. Not the title, which is also the name of the drawing of the list of the apps in a grid, over the card."""
    shape = shape_of()
    return f"{shape['cols']} × {shape['rows']}"


def grid_card():
    """The card of the grid in Aspetto, open. From the top of the page, wherever that was left: it only scrolls down."""
    if find("Colonne +") and find("Posti nel dock +"):
        return
    home()
    look()
    unfold(grid_now(), "Colonne +")


def measure(**wanted):
    """Brings the numbers of the card of the grid to these, a touch at a time as a person does, each saved before the
    next. A touch that only seemed lost counts twice: then it is taken back."""
    grid_card()
    for name, key in NUMBERS.items():
        for _ in range(10):
            was = shape_of()[key]
            if key not in wanted or was == wanted[key]:
                break
            step = f"{name} {'+' if wanted[key] > was else '−'}"
            bring(step)
            saves(lambda: tap(step), lambda saved: shape_of(saved)[key] != was, step)
        else:
            raise Wrong(f"{name} did not get to {wanted[key]}: it is {shape_of()[key]}")


def shape_grid():
    """Another measure for the Home, chosen in Aspetto. A larger one moves nothing. In a smaller one everything is still
    there, on the grid and with nothing over anything else; the widget of another app is the one Android has, and is
    drawn as large as its cells are now; its page, which was in front and is one page further, still is. The measure of
    before is the Home of before, as it was saved."""
    need_guest()
    home()
    first = settings()
    if list(shape_of(first).values()) != [4, 6, 4] or first.get("locked"):
        raise Unseen(f"the Home has another measure already, or is locked: {shape_of(first)}")
    guest_page()
    was = find(guest["label"])
    measure(cols=5, rows=7, dock=5)
    picture("shape-card-5x7")
    larger = settings()["home"]
    if larger.get("tiles") != first["home"].get("tiles") or larger.get("dock") != first["home"].get("dock") or larger.get("was"):
        raise Wrong(f"five columns, seven rows and five places in the dock have room for everything, and something moved: {larger.get('was')}")
    home()
    picture("shape-home-5x7")
    # From the page of the widget, not from the first one: what has no more room on the first is on a page after it,
    # and that of the widget is the third.
    guest_page()
    look()
    unfold(grid_now(), "Posti nel dock +")
    measure(cols=3, rows=4, dock=3)
    picture("shape-card-3x4")
    small = settings()
    wrong = out_of_place(small)
    if wrong or on_home(small) != on_home(first):
        raise Wrong(f"with three columns, four rows and three places in the dock {'; '.join(wrong) or 'something is lost'}: there were {on_home(first)}, and there are {on_home(small)}")
    pages = max(tile.get("page", 0) for tile in small["home"]["tiles"]) + 1
    if guest_tile(small).get("page") != 2:
        raise Unseen(f"with three columns the widget of another app is not on the third page, which this is about: {guest_tile(small)}")
    go(lambda: tap("Chiudi"), "Fine", fault=Wrong)
    go(on("Fine"), "Cerca")
    if not wait(guest["label"], within=10):
        raise Wrong(f"the page of the widget was in front when three columns were chosen, and now that it is the third the Home is on another. On the screen: {words()}")
    drawn("In a Home of three columns")
    now = find(guest["label"])
    picture("shape-guest-3x4")
    if not now or now[2] - now[0] <= was[2] - was[0]:
        raise Wrong(f"three cells of three are wider than three of four, and the tile of the widget went from {was} to {now}")
    beyond = [box for box in views(package=CLOCK[1]) if box[0] < now[0] or box[1] < now[1] or box[2] > now[2] or box[3] > now[3]]
    if beyond:
        raise Wrong(f"the widget draws outside its tile, which is at {now}: {beyond}")
    home()
    picture("shape-home-3x4")
    measure(cols=4, rows=6, dock=4)
    back = settings()
    if back.get("home") != first.get("home"):
        (OUT / "shape-grid-first.json").write_text(json.dumps(first.get("home"), indent=1))
        (OUT / "shape-grid-back.json").write_text(json.dumps(back.get("home"), indent=1))
        raise Wrong("the measure of before is not the Home of before: see shape-grid-first.json and shape-grid-back.json")
    home()
    picture("shape-home-back")
    guest_page(fault=Wrong)
    drawn("Back in the Home of four columns")
    return f"in 3 by 4 with 3 in the dock the Home has {pages} pages and all its {len(on_home(first)[0])} apps and {len(on_home(first)[1])} widgets; the tile of the widget of another app went from {was} to {now}; back at 4 by 6 it is saved as it was"


def shape_dock():
    """A dock of six, and then of three places: the three that have no place any more go on the Home, in the dock the
    first three stay, and with six places again the dock is the one it was."""
    home()
    first = settings()
    line = first["home"].get("dock", [])
    more = [tile for tile in first["home"]["tiles"] if tile.get("app") and not tile.get("page")][-2:]
    if len(line) != 4 or len(more) != 2 or list(shape_of(first).values()) != [4, 6, 4]:
        raise Unseen(f"the Home is not the first one: its dock has {len(line)} things, and its measure is {shape_of(first)}")
    six = json.loads(json.dumps(first))
    six["home"]["tiles"] = [tile for tile in first["home"]["tiles"] if tile not in more]
    six["home"]["dock"] = line + [tile["app"] for tile in more]
    six["home"]["shape"] = {"dock": 6}
    start_with(six)
    home()
    if len(docked()) != 6:
        raise Wrong(f"six apps are saved in a dock of six places, and under the search there are {len(docked())} things: {docked()}")
    picture("shape-dock-6")
    # Six places are narrower than four columns, and every icon of the Home is as large as one of the dock can be: where
    # the size is chosen, the choice ends there, and says why. The size that was chosen before is still saved.
    def size_said():
        """What the card says where the size of the icons is chosen, with what is under that in sight."""
        grid_card()
        bring("Grandezza dei nomi")
        said = icon_slider()[1]
        if said is None:
            raise Unseen(f"the card of the grid doesn't say how large the icons are. On the screen: {words()}")
        return said

    said = size_said()
    picture("shape-dock-6-card")
    if said >= 100 or not find(DOCK_ENDS) or settings().get("iconSize", 1) != 1:
        raise Wrong(f"with six places in the dock and four columns the icons can't be as large as at first: where their size is chosen it says {said}%, {'and why' if find(DOCK_ENDS) else 'and not why'}, and {settings().get('iconSize', 1)} is saved")
    measure(dock=3)
    if size_said() != 100 or find(DOCK_ENDS):
        raise Wrong(f"with three places in the dock nothing is in the way of the icons, and where their size is chosen it says {icon_slider()[1]}%. On the screen: {words()}")
    three = settings()
    apps = [tile.get("app") for tile in three["home"]["tiles"]]
    out = [app for app in six["home"]["dock"][3:] if app not in apps]
    if three["home"].get("dock") != six["home"]["dock"][:3] or out or out_of_place(three) or on_home(three) != on_home(six):
        raise Wrong(f"with three places the dock has {three['home'].get('dock')}; not on a page: {out}; {'; '.join(out_of_place(three))}")
    home()
    if len(docked()) != 3:
        raise Wrong(f"three apps are saved in the dock, and under the search there are {len(docked())} things")
    picture("shape-dock-3")
    measure(dock=6)
    again = settings()
    if again.get("home") != six.get("home"):
        (OUT / "shape-dock-six.json").write_text(json.dumps(six.get("home"), indent=1))
        (OUT / "shape-dock-again.json").write_text(json.dumps(again.get("home"), indent=1))
        raise Wrong("with six places again the Home is not the one it was: see shape-dock-six.json and shape-dock-again.json")
    home()
    picture("shape-dock-6-again")
    start_with(first)
    home()
    return f"of six in the dock, three places keep the first three and the Home has the others; six places have them all back, in their order; with six the size of the icons ends at {said}%, and says why"


def shape_lock():
    """The lock, turned on in the card of the grid. A long touch where there is nothing doesn't begin to change the
    Home: it says that it is locked. After a force-stop it still is: the menu of an icon has nothing that would change
    the Home, and says the same, and an icon that a finger carries away stays where it was. The line that says so
    unlocks."""
    home()
    before = settings()
    grid_card()
    bring(LOCK)
    saves(lambda: tap(LOCK), lambda saved: saved.get("locked") is True, "the lock")
    picture("shape-lock-card")
    home()
    y = centre(find("Cerca"))[1]
    go(lambda: touch("swipe", 150, y, 150, y, 1200), LOCKED, fault=Wrong)
    if find("Fine") or find("Modifica Home"):
        raise Wrong(f"held where there is nothing, a locked Home can be changed. On the screen: {words()}")
    picture("shape-lock-held")
    go(lambda: touch("keyevent", "KEYCODE_BACK"), "Cerca", CALENDAR[0])
    # A locked Home is locked when myGlass starts again: what follows is asked of the one that came back.
    restart()
    home(fault=Wrong)
    if settings().get("locked") is not True or not wait("Cerca", CALENDAR[0]):
        raise Wrong(f"after a force-stop the lock is saved as {settings().get('locked')}, and on the screen there is: {words()}")
    for _ in range(2):
        touch("swipe", *icon_in(find(CALENDAR[0])) * 2, 900)
        if wait("Informazioni app", LOCKED, within=10):
            break
    else:
        raise Wrong(f"held, an icon of a locked Home has not its menu with the line that says so. On the screen: {words()}")
    changing = [text for text in ("Modifica Home", "Rimuovi dalla Home", "Metti in una cartella") if find(text)]
    if changing:
        raise Wrong(f"the menu of an icon of a locked Home has {' and '.join(changing)}")
    picture("shape-lock-menu")
    go(lambda: touch("keyevent", "KEYCODE_BACK"), "Cerca", CALENDAR[0])
    start = icon_in(find(CALENDAR[0]))
    carry(start, (start[0] + dp(110), start[1] - dp(260)))
    snap("shape-lock-carried")
    if find(LOCKED):
        touch("keyevent", "KEYCODE_BACK")
    if not wait("Cerca", CALENDAR[0]) or find("Fine") or settings().get("home") != before.get("home"):
        raise Wrong(f"an icon was carried away on a locked Home, and the Home changed, or can be changed now. On the screen: {words()}")
    unlock()
    edit()
    go(on("Fine"), "Cerca")
    return "locked, also after a force-stop, the Home keeps its icons where they are, and their menu says why; its own line unlocks it"


def unlock():
    """A locked Home, held where there is nothing, has a menu with the line that unlocks it."""
    y = centre(find("Cerca"))[1]
    go(lambda: touch("swipe", 150, y, 150, y, 1200), LOCKED, fault=Wrong)
    saves(lambda: find(LOCKED) and tap(LOCKED), lambda saved: not saved.get("locked"), "the Home unlocked")


def shape_pages():
    """The pages of the Home all together, from the Home while it is changed. One is added, and stays though it is
    empty; moved among the others with the button, and then by a finger that holds another and carries it; the Home
    button opens the one that is chosen. A page with something on it asks before it goes and says where that goes:
    nothing is lost, and on the empty page that takes it everything is where it was. An empty one goes at once. With
    more pages than the card shows, the one just added is whole in sight, and so is what adds another."""
    need_guest()
    home()
    first = settings()
    total = lambda saved=None: max([tile.get("page", 0) for tile in (saved or settings())["home"]["tiles"]] + (saved or settings())["home"].get("kept", [])) + 1
    empty = lambda saved=None: (saved or settings())["home"].get("kept", [])
    opens = lambda saved=None: (saved or settings())["home"].get("first", 0)
    its = lambda saved=None: guest_tile(saved).get("page", 0)
    if total(first) != 2 or empty(first) or its(first) != 1:
        raise Unseen(f"the Home has not its first page and that of the widget of another app, and no other: {total(first)} pages, {empty(first)} empty")
    edit()
    go(lambda: tap("Pagine e griglia"), "Pagine", "Pagina 1", "Pagina 2", "Aggiungi una pagina")
    picture("shape-pages-all")
    try:
        saves(lambda: tap("Aggiungi una pagina"), lambda saved: empty(saved) == [2], "the page added after the others")
        go(lambda: tap("Pagina 3"), "Sposta prima", REMOVE_PAGE)
        saves(lambda: tap("Sposta prima"), lambda saved: empty(saved) == [1] and its(saved) == 2, "the new page before the last one")
        # On a page that the Home button doesn't open the button says what it does; once it has done it, that it is so.
        saves(lambda: tap(OPEN_HERE), lambda saved: opens(saved) == 1, "the page that the Home button opens")
        if not wait(OPENS_HERE) or find(OPEN_HERE):
            raise Wrong(f"the Home button opens the page that is chosen, and its button does not say {OPENS_HERE}. On the screen: {words()}")
        picture("shape-pages-moved")
        # Held and carried to the place of the next one: the first page is the second, and the Home still opens the empty one.
        start = centre(find("Pagina 1"))
        carry(start, (start[0] + dp(96), start[1]), at=lambda number: snap("shape-pages-carried"))
        if not until(lambda: empty() == [0] and opens() == 0 and its() == 2 and all(tile.get("page") == 1 for tile in settings()["home"]["tiles"] if tile.get("app"))):
            raise Wrong(f"the first page was carried to the place of the second: the empty one is {empty()}, the Home opens {opens()}, and the apps are on {sorted({tile.get('page', 0) for tile in settings()['home']['tiles'] if tile.get('app')})}")
        go(lambda: tap("Pagina 2"), REMOVE_PAGE)
        go(lambda: tap(REMOVE_PAGE), "Rimuovere la pagina 2?", "Annulla", "Rimuovi", fault=Wrong)
        if not find("Quello che c’è va nella pagina 1."):
            raise Wrong(f"a page with something on it is asked about, and it is not said where that goes. On the screen: {words()}")
        picture("shape-pages-asks")
        saves(lambda: find("Rimuovi") and tap("Rimuovi"), lambda saved: total(saved) == 2, "the page taken away")
        after = settings()
        if out_of_place(after) or on_home(after) != on_home(first) or its(after) != 1:
            raise Wrong(f"a page was taken away with what was on it: {'; '.join(out_of_place(after)) or 'something is lost, or the other page is not the second'}. There were {on_home(first)}, there are {on_home(after)}")
        # The page that took it was empty: everything is where it was, on a page that is the first again.
        places = lambda saved: sorted((tile["id"], *(tile.get(key, least) for key, least in (("page", 0), ("col", 0), ("row", 0), ("w", 1), ("h", 1)))) for tile in saved["home"]["tiles"])
        if places(after) != places(first):
            raise Wrong(f"an empty page took what the other had, and not where it was: {[now for now in places(after) if now not in places(first)]}")
        # Five pages are more than the card shows at a time. Each new one is the one chosen, whole in sight after
        # those that are, and what adds another has not gone anywhere.
        wide = lambda number: (lambda box: box[2] - box[0] if box else 0)(find(f"Pagina {number}"))
        for number in (3, 4, 5):
            saves(lambda: tap("Aggiungi una pagina"), lambda saved: total(saved) == number, f"the page {number} added")
            if not on_screen(lambda: wide(number) and wide(number) == wide(number - 1) and find("Aggiungi una pagina") and find(REMOVE_PAGE)):
                picture("shape-pages-many")
                raise Wrong(f"the page {number} was added, and it is not whole in sight with what adds another: it is {wide(number)} wide, the one before it {wide(number - 1)}. On the screen: {words()}")
        picture("shape-pages-many")
        # The last one is the one chosen, and each that goes leaves the one before it chosen: empty, they go at once.
        for number in (4, 3, 2):
            saves(lambda: tap(REMOVE_PAGE), lambda saved: total(saved) == number, "an empty page taken away at once")
            if find("Annulla"):
                raise Wrong(f"an empty page is asked about before it goes. On the screen: {words()}")
        go(lambda: tap("Pagina 2"), OPEN_HERE)
        saves(lambda: tap(OPEN_HERE), lambda saved: opens(saved) == 1, "the page of the widget as the one that the Home button opens")
        picture("shape-pages-chosen")
        go(lambda: tap("Chiudi"), "Fine", fault=Wrong)
        go(on("Fine"), "Cerca")
        touch("keyevent", "KEYCODE_HOME")
        if not wait(guest["label"], "Cerca"):
            raise Wrong(f"the Home button opens the second page, and the widget that is on it is not on the screen: {words()}")
        picture("shape-pages-home")
    finally:
        start_with(first)
        home()
    return "a page added, moved by its button and by a finger, taken away with what was on it and empty; the fifth is in sight with what adds another; the Home button opens the one chosen"


def icon_slider():
    """Where the size of the icons is chosen in the card of the grid: its box, and how many per cent it says."""
    for names, box in reversed(screen()):
        said = next((re.fullmatch(SIZE.format(r"(\d+)"), name) for name in names if re.fullmatch(SIZE.format(r"(\d+)"), name)), None)
        if said and len(box) == 4:
            return box, int(said[1])
    return None, None


def shape_restart():
    """A measure, larger icons, larger names and the names in the dock, chosen in Aspetto: after a force-stop they are
    saved as they were, and the icons are where they were on the screen. The size of the icons is chosen twice, one
    touch after the other with the card left open: the Home has the second one too."""
    measure(cols=5, rows=7, dock=5)
    bring("Grandi")
    saves(lambda: tap("Grandi"), lambda saved: saved.get("lettering") == "large", "the larger names")
    bring("Nomi anche nel dock")
    saves(lambda: tap("Nomi anche nel dock"), lambda saved: saved.get("dockNames") is True, "the names in the dock")
    box, per_cent = icon_slider()
    if not box:
        raise Unseen(f"the card of the grid has nothing to choose the size of the icons with. On the screen: {words()}")
    # A touch near its beginning, and then one near its end: each time the size goes there, and the Home has it as the
    # finger is lifted. Five places in the dock are not more than the columns: nothing ends the choice before its end.
    for part, right, what in ((1, lambda size: size < 0.95, "the smaller icons"), (9, lambda size: size > 1.1, "the larger icons, chosen after the smaller ones")):
        at = box[0] + (box[2] - box[0]) * part // 10, (box[1] + box[3]) // 2
        saves(lambda: touch("swipe", *at, *at, 60), lambda saved: right(saved.get("iconSize", 1)), what)
        if not on_screen(lambda: right((icon_slider()[1] or 100) / 100)):
            raise Wrong(f"the icons are saved {settings().get('iconSize')} times as large, and the card says {icon_slider()[1]}%")
    grid_card()
    picture("shape-card-chosen")
    home()
    chosen, places = settings(), [find(name) for name in (CALENDAR[0], "Impostazioni")]
    if not all(places) or len(docked()) < 4:
        raise Unseen(f"the icons of the first Home are not on the screen. On the screen: {words()}")
    picture("shape-chosen")
    restart()
    home(fault=Wrong)
    now = settled(lambda: [find(name) for name in (CALENDAR[0], "Impostazioni")])
    if settings() != chosen or now != places:
        raise Wrong(f"after a force-stop the measure is {shape_of()}, the icons {settings().get('iconSize')} times as large, and two of them went from {places} to {now}")
    return f"5 by 7 with 5 in the dock, icons at {round(chosen.get('iconSize', 1) * 100)}%, large names, in the dock too: saved and on the screen as before the force-stop"


def outer(found):
    """Of these boxes, those that are in no other of them: an icon that shows its name is two, the name in the icon."""
    inside = lambda box, other: box != other and other[0] <= box[0] and other[1] <= box[1] and other[2] >= box[2] and other[3] >= box[3]
    return [box for box in found if not any(inside(box, other) for other in found)]


def seen_home(first, cols, rows, dock):
    """A Home of this measure with its first page full: the first widget of the Home across its top, and under it an
    icon in every cell, of the apps that the Home has; a second page, to turn to, with a row of them; the dock full. A
    widget of another app keeps a page of its own, or Android would take it back."""
    tiles = first["home"]["tiles"]
    apps = [tile["app"] for tile in tiles if tile.get("app")]
    widget = next(tile for tile in tiles if tile.get("widget"))
    top = {**widget, "page": 0, "col": 0, "row": 0, "w": min(widget.get("w", 1), cols), "h": 2}
    icons = [{"id": f"seen-{col}-{row}", "app": apps[(col + row * cols) % len(apps)], "col": col, "row": row} for row in range(2, rows) for col in range(cols)]
    more = [{"id": f"seen-more-{col}", "app": apps[col % len(apps)], "page": 1, "col": col} for col in range(cols)]
    others = [{**tile, "page": 2, "col": 0, "row": 0} for tile in guests(first)]
    line = list(dict.fromkeys(first["home"].get("dock", []) + apps))[:dock]
    return {"tiles": [top] + icons + more + others, "dock": line, "shape": {"cols": cols, "rows": rows, "dock": dock}}


# The measures that are looked at, each under a theme with the icons as pictures or of glass, at their largest or at
# their smallest, with the names in one of their sizes, and in the dock or not.
SEEN = (
    (3, 4, 3, "light", "colour", 1.3, "large", False),
    (3, 4, 3, "dark", "glass", 0.7, "small", True),
    (3, 4, 3, PAPER, "glass", 1.3, "usual", True),
    (5, 7, 5, "light", "glass", 0.7, "usual", False),
    (5, 7, 5, "dark", "colour", 1.3, "large", True),
    (5, 7, 5, PAPER, "colour", 0.7, "small", False),
    (6, 8, 6, "light", "colour", 1.3, "large", True),
    (6, 8, 6, "dark", "glass", 1.3, "usual", False),
    (6, 8, 6, PAPER, "glass", 0.7, "small", False),
    # And one with the size that nobody chose, which is what whoever only asks for more columns gets.
    (6, 8, 6, "light", "colour", 1.0, "usual", False),
    # And one with a size that its rows have no room for: the icons are as large as the card says that they can be there,
    # and the dock is no higher than those need.
    (3, 8, 3, "light", "colour", 1.3, "usual", False),
)


def shape_seen():
    """Pictures of a full Home in the smallest measure, in one in between and in the largest, under a light theme, a dark
    one and the one with white panels, with the icons as pictures and of glass, at their largest and at their smallest;
    and of the card of the grid, where the same Home is drawn in small. What is counted is only that every cell and
    every place of the dock has its icon on the screen: whether they look right is for whoever looks at the pictures."""
    home()
    first = settings()
    if not [tile for tile in first.get("home", {}).get("tiles", []) if tile.get("app")]:
        raise Unseen("the Home has no app to fill a page with")
    said = []
    try:
        for cols, rows, dock, id, icons, size, letters, named in SEEN:
            name = f"shape-seen-{cols}x{rows}-{id}-{icons}-{round(size * 100)}"
            start_with(first | {"theme": id, "icons": icons, "iconSize": size, "lettering": letters, "names": True, "dockNames": named, "home": seen_home(first, cols, rows, dock)})
            home()
            pill = find("Cerca")
            here = outer([box for names, box in screen() if names and len(box) == 4 and box[3] <= pill[1]])
            below = outer(docked())
            picture(name)
            if len(here) != cols * (rows - 2) + 1 or len(below) != dock:
                raise Wrong(f"{name}: a page of {cols} by {rows} is full under a widget of two rows, and over the search there are {len(here)} things; in a dock of {dock} there are {len(below)}")
            said.append(f"{cols}x{rows}")
            # The same Home drawn in small: once under each theme, and the one where the choice of the size ends earlier.
            if (cols, id) in ((3, "light"), (5, "dark"), (6, PAPER)):
                grid_card()
                picture(f"{name}-card")
    finally:
        start_with(first)
        home()
    return f"{len(said)} pictures: {' '.join(sorted(set(said)))}"


def looks_apps(first):
    """The apps that the first Home has, on its pages and in its dock, each once."""
    return list(dict.fromkeys([tile["app"] for tile in first["home"]["tiles"] if tile.get("app")] + [key for key in first["home"].get("dock", []) if "/" in key]))


def looks_home(first):
    """The first Home with five pages, more than the row of them shows at a time: on the second a small folder and a large
    one, to see them drawn in small; the others empty, and kept."""
    tiles = first["home"]["tiles"]
    apps = looks_apps(first)
    more = [
        {"id": "looks-small", "page": 1, "folder": {"apps": apps[:2]}},
        {"id": "looks-large", "page": 1, "col": 1, "w": 2, "h": 2, "folder": {"apps": apps[2:7], "name": "Insieme"}},
    ]
    return first["home"] | {"tiles": [tile for tile in tiles if not tile.get("page")] + more, "kept": [2, 3, 4]}


def shape_looks():
    """Pictures of what the measure of the Home added to it, for whoever looks at them: the Home while it is changed, with
    its bar of four buttons; the pages all together, five of them, with a folder and a large one drawn in small, and the
    choices under them; the menu of a locked Home. Under a light theme and under the one with white panels; and then
    with the letters of the phone twice as large, where a word that is cut is one that can't be read. What is counted is
    only that everything can be reached there."""
    home()
    first = settings()
    if len(looks_apps(first)) < 7:
        raise Unseen(f"the Home has not seven apps to make two folders of: {looks_apps(first)}")
    larger = "settings put system font_scale {}"

    def pictures(name):
        """From a locked Home: its menu, and then, unlocked from there, the bar, the pages and what is under them; locked
        again from that page, for the next."""
        home()
        y = centre(find("Cerca"))[1]
        go(lambda: touch("swipe", 150, y, 150, y, 1200), LOCKED, fault=Wrong)
        picture(f"shape-looks-locked-{name}")
        saves(lambda: find(LOCKED) and tap(LOCKED), lambda saved: not saved.get("locked"), "the Home unlocked")
        edit()
        picture(f"shape-looks-edit-{name}")
        go(lambda: tap("Pagine e griglia"), "Pagine", "Pagina 1", fault=Wrong)
        picture(f"shape-looks-pages-{name}")
        bring(LOCK)
        picture(f"shape-looks-grid-{name}")
        saves(lambda: tap(LOCK), lambda saved: saved.get("locked") is True, "the lock, from the page of the pages")

    try:
        for name, id, letters in (("light", "light", None), (PAPER, PAPER, None), ("letters-200", PAPER, 2.0)):
            if letters:
                adb("shell", larger.format(letters))
                time.sleep(3)
            # Started again each time, also for the letters: Android makes the Home anew for them, and a page that was open
            # then opens the next time where it had been scrolled to, with its top out of sight.
            start_with(first | {"theme": id, "locked": True, "home": looks_home(first)})
            pictures(name)
    finally:
        adb("shell", larger.format(1.0))
        time.sleep(3)
        start_with(first)
        home()
    return "the locked menu, the bar of the Home being changed, five pages and the choices under them: light, on white panels, and with letters twice as large"


def shape_wide():
    """A widget of myGlass can be as wide as a page of the Home is, and no wider. With six columns a finger takes its right
    side to the last of them, past the four that there used to be, and its tile is as wide as the page; nothing else has
    moved, and its editor has it as large. With three it fills them already: taken to the edge of the screen its side
    comes back, and a cell in it has two. The finger begins where, without the frame, it would be Back."""
    home()
    first = settings()
    edge = 1079

    def placed(cols, rows, dock):
        """The widget across the top of a Home of this measure, with the frame around it: the id of its tile, its name, its
        box, and how wide a cell is."""
        start_with(first | {"home": seen_home(first, cols, rows, dock)})
        home()
        tile = next(tile for tile in settings()["home"]["tiles"] if tile.get("widget"))
        name = tile["widget"].get("name", {}).get("it")
        if not name or not wait(name):
            raise Unseen(f"the widget across the top of the Home has no name to find it by, or is not there: {tile['widget'].get('name')}. On the screen: {words()}")
        box = settled(lambda: find(name))
        edit()
        framed(name, box, lambda: tap(name), "right")
        return tile["id"], name, box, (box[2] - box[0]) // tile.get("w", 1)

    def saved_as(id):
        """How wide its tile is, and how wide the widget says it is: two cells are what it has when it says nothing."""
        tile = next((tile for tile in settings()["home"]["tiles"] if tile["id"] == id), {})
        return tile.get("w", 1), tile.get("widget", {}).get("w", 2)

    try:
        id, name, box, _ = placed(6, 8, 6)
        was, others = saved_as(id), {other: at for other, at in laid().items() if other != id}
        if was[0] >= 6:
            raise Unseen(f"with six columns the widget has {was[0]} cells before a finger has done anything")
        x, y = dots(box)["right"]
        carry((x, y), (edge, y), held=0)
        if not until(lambda: saved_as(id) == (6, 6)):
            raise Wrong(f"with six columns the right side of a widget {was[0]} cells wide was taken to the edge of the screen, and it is saved with {saved_as(id)}")
        box = find(name)
        picture("shape-wide-6")
        if not box or box[2] - box[0] < dp(340):
            raise Wrong(f"the widget is saved six cells wide in a Home of six columns, and on the screen it is at {box}")
        if {other: at for other, at in laid().items() if other != id} != others:
            raise Wrong(f"there was room beside the widget, and what is under it moved: from {others} to {laid()}")
        go(on(name), "Salva", "Aggiungi", fault=Wrong)
        picture("shape-wide-6-editor")
        go(lambda: touch("keyevent", "KEYCODE_BACK"), "Fine", fault=Wrong)
        id, name, box, cell = placed(3, 4, 3)
        before = laid()
        x, y = dots(box)["right"]
        carry((x, y), (edge, y), held=0, at=lambda _: snap("shape-wide-3-held"))
        if laid() != before or not find("Fine"):
            raise Wrong(f"with three columns a widget that fills them was pulled past the last, and the Home is saved as {laid()}, where it was {before}. On the screen: {words()}")
        carry((x, y), (x - cell, y), held=0)
        if not until(lambda: saved_as(id) == (2, 2)):
            raise Wrong(f"with three columns the right side of a widget that fills them was taken a cell in, and it is saved with {saved_as(id)}")
        picture("shape-wide-3")
    finally:
        start_with(first)
        home()
    return f"at six columns from {was[0]} cells to 6, with nothing else moved; at three, from three to two, and never a fourth"


def shape_panes():
    """How much glass is drawn while the list of the apps opens and while a page turns, with icons of glass on a full page
    of four columns by six rows and on one of six by eight. The numbers are for whoever reads them: with twice the icons
    there is twice the glass to draw, and what must not be is a Home worked out again for it, or a shader made."""
    home()
    first = settings()
    x, y = centre(find("Cerca"))
    said = []

    def recorded(move, after=lambda: None):
        """Ten seconds of Home with this movement in them, in the numbers of the page that comes back by itself."""
        def record():
            look()
            bring("Misure")
            go(lambda: tap("Misure"), "Registra 10 secondi", "Memoria in uso")
            # For as long as the finger moves, one that is seen late is not one that holds: see no_hold.
            with no_hold():
                tap("Registra 10 secondi")
                time.sleep(2)
                move()
                time.sleep(1)
            after()

        go(record, "Dieci secondi di Home", fault=Wrong, within=30)
        return measured()

    def turned():
        """A page turned under a finger, and nothing else: the numbers of it. While it is measured a finger that is seen
        late can't pass for one held still, which would begin to change the Home (no_hold). The Home is still looked at
        afterwards, as it was left: what was measured of another movement is measured again, and said."""
        for _ in range(3):
            home()
            numbers = recorded(lambda: touch("swipe", 960, y, 120, y, 1500))
            # Out of the two pages that are over the Home, one touch each, and not one more.
            for _ in range(4):
                if on_screen(lambda: find("Cerca") or find("Fine"), 6):
                    break
                if find("Chiudi"):
                    tap("Chiudi")
            else:
                raise Wrong(f"the Home is not under the page of the measures and Aspetto. On the screen: {words()}")
            if find("Fine"):
                again.append(f"the finger passed for one held still, and the Home began to be changed, its tiles worked out {numbers[2]} times")
                go(on("Fine"), "Cerca")
            elif any(re.fullmatch(r"2/\d+", name) for names, _ in screen() for name in names):
                return numbers
            else:
                again.append(f"the page did not turn, the tiles of the Home worked out {numbers[2]} times")
        raise Unseen(f"three times the finger that turns the page did something else, and it is not a page turning that was measured: {'; '.join(again)}. So far: {'; '.join(said)}")

    try:
        for cols, rows, dock in ((4, 6, 4), (6, 8, 6)):
            start_with(first | {"theme": "dark", "icons": "glass", "home": seen_home(first, cols, rows, dock)})
            home()
            # The list goes up from the search, where a finger held still does nothing, and away with the Home button.
            opens = lambda: recorded(lambda: touch("swipe", x, y, x, y - 1000, 1500), lambda: touch("keyevent", "KEYCODE_HOME"))
            for what, numbers in (("the list opens", opens), ("a page turns", turned)):
                again = []
                frames, homes, tiles, panes, shaders = numbers()
                said.append(f"{cols}x{rows}, {what}: {panes} panes in {frames} frames, {panes // max(frames, 1)} a frame")
                if again:
                    said[-1] += f" (measured again, because {' and then '.join(again)})"
                if homes > 1 or tiles > 1 or shaders:
                    raise Wrong(f"{cols}x{rows}, while {what} the Home was worked out again {homes} times and its tiles {tiles}, and {shaders} shaders were made")
                if frames < 4 or not panes:
                    raise Unseen(f"{cols}x{rows}, while {what} there were {frames} frames and {panes} panes: nothing was seen to move")
                home()
    finally:
        start_with(first)
        home()
    return "; ".join(said)


def licenses():
    look()
    bring("Licenze")
    go(lambda: tap("Licenze"), "Licenze", "AGPL-3.0", "OFL-1.1", "Apache-2.0")
    for label, line in (("OFL-1.1", "This Font Software"), ("Apache-2.0", "January 2004"), ("AGPL-3.0", "19 November 2007")):
        for _ in range(2):
            tap(label)
            if on_screen(lambda: any(line in name for names, _ in screen() for name in names), 10):
                break
        else:
            raise Wrong(f"the text of {label} does not come. On the screen: {words()}")
        picture(f"licenses-{label}")
    # The way out is drawn 40 dp wide and has room for a finger; and who has the screen read aloud is told which licence
    # is the one chosen, which is the last one touched.
    room = finger_room("Chiudi")
    said = {label: read_aloud(label) for label in ("AGPL-3.0", "OFL-1.1", "Apache-2.0")}
    if said["AGPL-3.0"] != "on" or "on" in (said["OFL-1.1"], said["Apache-2.0"]):
        raise Wrong(f"AGPL-3.0 is the licence chosen, and what the three say of themselves is {said}")
    # For the last picture, a text that is not at its beginning.
    touch("swipe", 540, 1900, 540, 900, 1500)
    return f"touched over {room}; the chosen licence says that it is"


def measured():
    """What the page of the measures says when it is there again: the frames, how many times the Home was worked out again
    and its tiles, the panes of glass that were drawn, the shaders that were made."""
    def number(name):
        """The one at the height of these words, after them; as a person reads it, with its thousands apart."""
        box = find(name)
        said = [n for names, other in screen() if box and len(other) == 4 and other[0] > box[0] and abs(centre(other)[1] - centre(box)[1]) < 15 for n in names]
        if not said or not re.sub(r"\D", "", said[0]):
            raise Wrong(f"the page of the measures gives no number for {name}. On the screen: {words()}")
        return int(re.sub(r"\D", "", said[0]))

    return list(map(number, ("Fotogrammi disegnati", "Home rifatta", "Icone e widget rifatti", "Vetri disegnati", "Shader creati")))


def measures():
    """The page of the measures, which a person opens from the end of Aspetto to see how myGlass moves on their phone: the
    Home comes back, to be moved for ten seconds, and then the page is there again by itself with the numbers. At a frame
    a second they say nothing of how fluid it is. But what a movement makes myGlass do is the same as on a phone, and
    that is looked at here: the list of the apps goes up and away, and the Home under it is not worked out again."""
    home()
    x, y = centre(find("Cerca"))
    still, before, moved = colours(), len(told_to_all()), 0

    def opened():
        """There is no time to ask uiautomator what is on the screen: that it is no longer the Home is seen by its colours.
        The same Home twice is less than one apart, a Home that is being changed some 10, and the open list 50."""
        nonlocal moved
        moved = apart(colours(), still)
        return moved > 20

    def record():
        look()
        bring("Misure")
        go(lambda: tap("Misure"), "Registra 10 secondi", "Memoria in uso")
        tap("Registra 10 secondi")
        # It begins when the page has gone. The list is pulled up from the search: there a finger that is told of late, and
        # passes for one held still, does nothing.
        time.sleep(2)
        touch("swipe", x, y, x, y - 1000, 1500)
        until(opened, 3)
        (OUT / "measures-list.png").write_bytes(adb("exec-out", "screencap", "-p", binary=True))
        touch("keyevent", "KEYCODE_HOME")

    go(record, "Dieci secondi di Home", fault=Wrong, within=30)
    frames, homes, tiles, panes, shaders = measured()
    said = f"{frames} frames: the Home worked out again {homes} times and its tiles {tiles}, {panes} panes of glass drawn, {shaders} shaders made"
    if told_to_all()[before:]:
        said += f"; Android told every app that something had changed: {' '.join(told_to_all()[before:])}"
    # Once may be for something else that changed meanwhile. A Home that follows the list is worked out at every frame, and
    # one that comes back to be changed, and not to be used, has all its tiles worked out as soon as it is let go.
    if homes > 1 or tiles > 1 or shaders:
        raise Wrong(f"while the list of the apps moved, myGlass did what it should not. {said}")
    if frames < 4 or not panes or moved < 20:
        raise Unseen(f"the list was not seen to open while it was measured: the screen was {moved:.0f} apart from the Home. {said}")
    return said


def menu_moves():
    """The menu of an app, held while the page of the measures records, and closed with Back: what comes behind it and goes
    is drawn, and the Home is worked out again only as the menu comes and as it goes, its tiles not at all."""
    home()
    name = PHONE_SETTINGS[0]
    if not find(name):
        raise Unseen(f"{name} is not on the Home to be held. On the screen: {words()}")
    at = centre(find(name))
    still = colours()
    moved, menu = 0, False

    def record():
        nonlocal moved, menu
        look()
        bring("Misure")
        go(lambda: tap("Misure"), "Registra 10 secondi", "Memoria in uso")
        tap("Registra 10 secondi")
        # It begins when the page has gone.
        time.sleep(2)
        touch("swipe", *at * 2, 900)
        menu = wait("Informazioni app", within=5)
        raw = adb("exec-out", "screencap", binary=True)
        moved = apart(colours(raw), still)
        (OUT / "menu-moves-open.png").write_bytes(packed(raw))
        touch("keyevent", "KEYCODE_BACK")

    go(record, "Dieci secondi di Home", fault=Wrong, within=30)
    frames, homes, tiles, panes, shaders = measured()
    said = f"{frames} frames: the Home worked out again {homes} times and its tiles {tiles}, {panes} panes of glass drawn, {shaders} shaders made; the screen {moved:.0f} apart from the Home with the menu"
    if not menu:
        raise Unseen(f"the menu did not open while it was measured. {said}")
    # Once as the menu comes and once as it goes: what it is of, and the shade of the rest, are drawn where they are.
    if homes > 2 or tiles > 1 or shaders:
        raise Wrong(f"while a menu came and went, myGlass did what it should not. {said}")
    return said


def inset(ground, framed):
    """How far in from its edge a widget lays its parts out, in dp: `Base.inset` in widget/Stand.kt, the one place that
    says so in myGlass. Only one with no ground of its own, on the pane of the theme that came under it."""
    return 16 if framed and ground in ("auto", "none") else 0


# The memory. Two say what myGlass holds: Android, of the whole process (dumpsys meminfo), and the library that draws
# for it, of what it keeps on the graphics card (dumpsys gfxinfo): the pictures that were drawn, each as large as it
# is, and the layers that something is drawn into before it gets to the screen. The emulator has no graphics card, and
# for Android what is on one there is not memory of the process: the second is the one that counts here, and it counts
# pixels as a phone does, four bytes each.

def megabytes(amount, unit):
    return float(amount) * {"bytes": 1 / 1048576, "KB": 1 / 1024, "MB": 1.0, "GB": 1024.0}[unit]


def on_card(gfx):
    """What the library says that it keeps on the graphics card, in megabytes: {(of which kind, what): (how much, how many
    of them)}; all of it; and how much of that nothing is using, and goes when room is needed. Image is a picture that was
    drawn, and stays for as long as the app keeps the picture; Scratch is what was made to draw into."""
    caches, _, total = gfx.partition("GPU Caches:")[2].partition("Total GPU memory usage:")
    found, kind = {}, ""
    for line in caches.splitlines():
        item = re.fullmatch(r"\s+(.+?): ([\d.]+) (bytes|KB|MB|GB) \((\d+) entr\w+\)\s*", line)
        if item:
            found[kind, item[1]] = megabytes(item[2], item[3]), int(item[4])
        elif line.strip().endswith(":"):
            kind = line.strip()[:-1]
    all_of_it = re.search(r"(\d+) bytes, [\d.]+ \w+ \(([\d.]+) (bytes|KB|MB|GB) is purgeable\)", total)
    if not all_of_it:
        return found, None, None
    return found, int(all_of_it[1]) / 1048576, megabytes(all_of_it[2], all_of_it[3])


def of_letters(gfx):
    """How much the pictures of the letters that were drawn take in the process, in megabytes, as the same library says:
    one for each letter in each size it was seen in. On the graphics card they lie on sheets: see sheets_more."""
    said = re.search(r"Glyph Cache: ([\d.]+) (bytes|KB|MB|GB)", gfx)
    return megabytes(*said.groups()) if said else 0.0


def surfaces(gfx):
    """The buffers that Android gave the process to draw into, as the same library lists them: {whose they are: (how many,
    megabytes)}. Each window has some as large as itself, and so has the wallpaper of the phone; a picture that is kept
    on the graphics card only is one too. Four bytes for each of their pixels. Android 17 writes their rows further in."""
    found = {}
    for wide, high, whose in re.findall(r"^ *0x\w+ \|[^|]*\| *(\d+) \([^)]*\) x *(\d+) \|[^|]*\|[^|]*\|[^|]*\| (.+?) *$", gfx, re.M):
        whose = re.sub(r"#\d+\(BLAST Consumer\)\d+| pid \[\d+\]", "", whose)
        many, size = found.get(whose, (0, 0.0))
        found[whose] = many + 1, size + int(wide) * int(high) * 4 / 1048576
    return found


def of_process(info):
    """What Android says of the process, in megabytes: the rows of its table by their name, and the lines of its summary
    with their colon. And how many things of a kind there are, as it counts them."""
    rows = {name: int(size) / 1024 for name, size in re.findall(r"^ *([A-Za-z.][A-Za-z. ]*?) +(\d+)(?: +\d+)+ *$", info, re.M)}
    rows.update((name + ":", int(size) / 1024) for name, size in re.findall(r"(Java Heap|Native Heap|Graphics|TOTAL PSS): +(\d+)", info))
    return rows, {name: int(count) for name, count in re.findall(r"(Views|ViewRootImpl|Activities|AppContexts): +(\d+)", info)}


# The most that myGlass may have on the graphics card, in megabytes, on the screen of the emulator: 1080 by 2400, where a
# picture as large as the screen is 9.9. Each is what was found on 24 and 25 December 2026, once the largest things were
# gone, and a fifth more. In twelve runs of the 24th, seven on Android 15 and five on 17, a place where nothing moves was
# the same to 1.8 (the page of the measures, from 24.1 to 25.9) and one where a page is half way to 3.4 (from 24.3 to
# 27.7): a picture as large as the screen, which is what these are here to find, is far from both. Once all of a start had
# 2 more: the sheet of the letters (see sheets_more) was of 4 and not of 2. The library makes it for a screen of 1080 by
# 1920 when the process draws before Android has told it of the true one.
# On the way through the list of the apps, Aspetto and its pages, and back on the Home: from 25.1 to 27.7 found at the
# most, always where Aspetto is going away, and up to 6 of them are sheets of letters. From 25.9 to 28.7 while every tile
# of the Home had its glass, and 51.3 before.
TOUR = 33
# Of that, back on the Home, what something still uses, which is the wallpaper of the Home, the icons and the letters:
# from 13.9 to 14.5 found, and as much before. A picture as large as the screen that stays is 9.9 more.
HELD = 17
# With another app in front, when nothing of myGlass is to be seen: from 16.5 to 16.7 found, and from 15.3 to 15.6 with
# myGlass as the wallpaper of the phone, where it was 51.2 before. While the wallpaper of a theme that was left could
# stay (memory-theme), it was from 26.5 to 26.7 in five of the eight runs made until then.
AWAY = 20
# After five rounds of a person on the Home: from 34.1 to 35.1 found in eighteen runs, and 36.1 in one, with a second sheet
# of letters; 55.7 before. A picture as large as the screen that stays is 44.0 at the least: this is about half way
# between the two. It was 36.1 once the pages had their plane, and 37.1 once the plate of an old icon was not the same in every
# theme: those drawn on the plate of a theme that was tried, 10 icons of 1.0 MB in all, stay with the others until the Home
# leaves the screen, where memory-away has them gone. So 39.1 with a second sheet of letters, and that is no fault.
USED = 40
# What a round leaves behind, which a day of them goes on adding. Of what something still uses, which is all that is
# there but what is to spare, the fifth round has no more than the first: from -0.1 to 0.1 found, and 2.5, 2.8 and 1.6
# while the shadow of an icon was blurred anew at every size it was drawn in. Of all that is there, the fifth has no
# more than the second: what is to spare comes and goes by 0.6, which is one texture, and by more after the first
# round, where it was the highest of the five in eleven runs of fourteen. From -0.6 to 0.6 found; 2.0, 2.0 and 1.1
# before, the last of which the fifth compared with the first, of 1.5 at most, let through.
LEFT = 0.5
GROWN = 1.2

# What was found at each stage that was weighed: the megabytes on the graphics card ("card") and those of them that nothing
# uses ("spare"), what is there by kind ("found", as on_card gives it), what the letters take ("letters", as of_letters
# gives it), the buffers ("surfaces", as surfaces gives them), and how many things draw on the graphics card for myGlass,
# with how many of them stopped ("drawing").
weighed = {}


def weigh(stage):
    """What myGlass holds at this point, once it has drawn what it is to draw: a line in memory.txt, and all that was
    said in a file with the name of the stage. Gives back what is on the graphics card, as on_card does."""
    time.sleep(5)
    info, gfx = adb("shell", "dumpsys", "meminfo", APP), adb("shell", "dumpsys", "gfxinfo", APP)
    # Not its long rows of numbers about each frame.
    said = "\n".join(line for line in gfx[gfx.find("Pipeline="):].splitlines() if len(line) < 200)
    (OUT / f"memory-{stage}.txt").write_text(f"{info}\n{said}\n")
    rows, counts = of_process(info)
    found, card, spare = on_card(gfx)
    if card is None:
        raise Unseen(f"Android does not say what myGlass has on the graphics card: see memory-{stage}.txt")
    kinds = "; ".join(f"{kind} {what} {size:.1f} ({many})" for (kind, what), (size, many) in sorted(found.items(), key=lambda one: -one[1][0]))
    buffers = surfaces(gfx)
    drawn_into = "; ".join(f"{many} of {whose} {size:.1f}" for whose, (many, size) in sorted(buffers.items(), key=lambda one: -one[1][1]))
    line = (f"{stage:<16}card {card:6.1f} MB, {spare:5.1f} of them to spare: {kinds or 'nothing'}"
            f" | surfaces {sum(size for _, size in buffers.values()):5.1f} MB: {drawn_into or 'none'}"
            f" | process {rows.get('TOTAL PSS:', 0):4.0f} MB: native {rows.get('Native Heap', 0):.0f}, Java {rows.get('Dalvik Heap', 0):.0f},"
            f" graphics {rows.get('Graphics:', 0):.0f}, devices {rows.get('Gfx dev', 0) + rows.get('Other dev', 0):.0f}"
            f" | {counts.get('Activities', 0)} activities")
    print(line, flush=True)
    with (OUT / "memory.txt").open("a") as file:
        file.write(line + "\n")
    drawing = re.search(r"Contexts: (\d+) \(stopped = (\d+)\)", gfx)
    weighed[stage] = {"card": card, "spare": spare, "found": found, "letters": of_letters(gfx), "surfaces": buffers,
                      "drawing": (int(drawing[1]), int(drawing[2])) if drawing else None}
    return found, card, spare


def beside(name):
    """What is written after these words, at their height, as on the page of the measures: nothing if it is not there."""
    box = find(name)
    return next((n for names, other in screen() if box and len(other) == 4 and other[0] > box[0] and abs(centre(other)[1] - centre(box)[1]) < 15 for n in names), "")


def keeps(where):
    """What myGlass says that it keeps, by what it is for: {the kind: (how many pictures, megabytes)}, and a line in
    memory.txt. It is asked through its activity, which sends the garbage collector round first: what comes after is
    lighter than it would be for a person, so this is asked last."""
    said = re.search(r"myGlass keeps (.+)", adb("shell", "dumpsys", "activity", APP))
    if not said:
        raise Unseen("myGlass does not say what pictures it keeps")
    kept = {kind: (int(many), int(size) / 1048576) for kind, many, size in re.findall(r"(\w+) (\d+) of (\d+) bytes", said[1])}
    line = f"{where:<16}keeps " + "; ".join(f"{kind} {many} of {size:.1f} MB" for kind, (many, size) in kept.items())
    print(line, flush=True)
    with (OUT / "memory.txt").open("a") as file:
        file.write(line + "\n")
    return kept


# Where the lock screen shows nothing but the wallpaper of the phone: under its clock, which with no notification is as
# large as half the screen, and over its padlock.
UNDER_CLOCK = 100, 1660, 980, 1960


def packed(raw):
    """A picture of the screen as screencap gives it without packing it, which is the quickest to take, as a PNG."""
    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))

    wide, high = struct.unpack("<II", raw[:8])
    start = len(raw) - wide * high * 4
    rows = b"".join(b"\0" + raw[start + y * wide * 4:start + (y + 1) * wide * 4] for y in range(high))
    head = struct.pack(">IIBBBBB", wide, high, 8, 6, 0, 0, 0)
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", head) + chunk(b"IDAT", zlib.compress(rows)) + chunk(b"IEND", b"")


# What memory_tour saw of Aspetto on its way over the Home and off it, for page_whole: three pictures of the screen for each
# of the two ways, as screencap gives them; and the page at rest, with where its title is and the X at the other end of
# the same line.
on_its_way = {}
# How much lower a page begins as it comes, in pixels: a fourteenth of the screen.
RISES = 172
# Of a title, what is less than this much there was not seen: in twelve pictures of the Home with no page over it the
# rule found up to 0.14 of one, which is the numbers of the clock behind it.
HARDLY = 0.25
# How many times slower than on a phone the page goes for page_whole, which looks at it on its way: it fades out in 160 ms.
# Thirty times slower, as in memory_tour, it is there in the first picture and all but gone in the second, some three
# seconds later: of the seven runs of 25 December 2026 one alone saw it half way.
SLOWLY = 100


def drawn_there(raw, rest, box, lower=0):
    """How much of what the page has in this box when it is at [rest] is there in the picture [raw], where the page is so
    many pixels [lower]: from 0 for none of it to 1 for all of it. Asked of the points that are light there and of those
    that are dark: a page that is pale has them nearer to each other, and one that is cut off has them alike."""
    wide, high = struct.unpack("<II", rest[:8])
    start = len(rest) - wide * high * 4
    light = lambda picture, at: 0.2126 * picture[at] + 0.7152 * picture[at + 1] + 0.0722 * picture[at + 2]
    points = [start + (y * wide + x) * 4 for y in range(box[1], box[3], 3) for x in range(box[0], box[2], 3)]
    there = [light(rest, at) for at in points]
    middle = (min(there) + max(there)) / 2

    def between(picture, by):
        sides = [], []
        for at, was in zip(points, there):
            sides[was > middle].append(light(picture, at + by * wide * 4))
        return sum(sides[1]) / len(sides[1]) - sum(sides[0]) / len(sides[0])

    return between(raw, lower) / between(rest, 0)


def page_whole():
    """A page that comes over the Home, and one that goes, is whole all the way: it is only paler, and a little lower as
    it comes. What lays it out would by itself let it grow from the upper left corner of the screen, and shrink back
    there, and cut off what is outside meanwhile: so it was in all the versions until 0.4.0, each time that Aspetto
    opened. Where the title of the page is seen the X on the same line is seen as much: in the pictures of memory_tour, and
    in four more as it goes, taken here with its movements slower than there. A way on which no picture has the page there
    in part was not seen, whatever the other says."""
    if "rest" not in on_its_way:
        raise Unseen("memory-tour did not get as far as a page that moves")
    rest, title, cross = on_its_way["rest"]
    look()
    at, going = centre(find("Chiudi")), []
    with moving(SLOWLY):
        touch("swipe", *at * 2, 60)
        for _ in range(4):
            going.append(adb("exec-out", "screencap", binary=True))
            time.sleep(1)
        # The Home comes back for longer than the page goes, and nothing else can be asked meanwhile.
        time.sleep(18)
    for step, raw in enumerate(going, 1):
        (OUT / f"page-whole-going-{step}.png").write_bytes(packed(raw))
    home()
    numbered = lambda name, pictures: [(f"{name}-{step}", raw) for step, raw in enumerate(pictures, 1)]
    ways = {"comes": numbered("memory-look-moving", on_its_way["look-moving"]),
            "goes": numbered("memory-back-moving", on_its_way.get("back-moving", [])) + numbered("page-whole-going", going)}
    said, cut, unseen = [], [], []
    for way, pictures in ways.items():
        half = False
        for name, raw in pictures:
            lower = max(range(0, RISES, 2), key=lambda down: drawn_there(raw, rest, title, down))
            left, right = drawn_there(raw, rest, title, lower), drawn_there(raw, rest, cross, lower)
            if left < HARDLY:
                continue
            half = half or left < 0.97 or lower > 0
            said.append(f"{name} {left:.2f} and {right:.2f}")
            if right < left / 2:
                cut.append(f"{name}.png")
        if not half:
            unseen.append(way)
    what = f"of the title of Aspetto and of the X beside it there is, from 0 to 1: {'; '.join(said) or 'nothing in any picture'}"
    if cut:
        raise Wrong(f"the page is cut off on its way: {what}. See {', '.join(cut)}")
    if unseen:
        raise Unseen(f"in no picture the page is half way as it {' nor as it '.join(unseen)}: {what}")
    return what


def behind_lock(name):
    """How light the lock screen is where it shows nothing but the wallpaper of the phone, from 0 to 255, and a picture
    of it. And the same as the screen comes on, in three pictures taken one after the other, [name]-wake-1 to 3, each with
    how many seconds it came after: a wallpaper that is drawn after the lock screen would be seen there, with the clock
    over nothing. Those are to be looked at, and nothing is asked of them: the emulator draws a frame a second, and in
    the first the screen may still be off."""
    global seen
    adb("shell", "locksettings set-disabled false")
    early = []
    try:
        touch("keyevent", "KEYCODE_SLEEP")
        time.sleep(6)
        adb("shell", "input keyevent KEYCODE_WAKEUP")
        woke = time.monotonic()
        for _ in range(3):
            raw = adb("exec-out", "screencap", binary=True)
            early.append((time.monotonic() - woke, raw))
            time.sleep(0.5)
        time.sleep(6)
        (OUT / f"{name}.png").write_bytes(adb("exec-out", "screencap", "-p", binary=True))
        some = [row[at:at + 3] for row in pixels(UNDER_CLOCK)[::4] for at in range(0, (UNDER_CLOCK[2] - UNDER_CLOCK[0]) * 4, 16)]
    finally:
        adb("shell", "locksettings set-disabled true; wm dismiss-keyguard")
        seen = None
        time.sleep(3)
    waking = []
    left, top, right, bottom = UNDER_CLOCK
    for step, (after, raw) in enumerate(early, 1):
        if len(raw) < 1000:
            waking.append(f"no picture after {after:.1f} s")
            continue
        (OUT / f"{name}-wake-{step}.png").write_bytes(packed(raw))
        wide, high = struct.unpack("<II", raw[:8])
        start = len(raw) - wide * high * 4
        points = [start + (y * wide + x) * 4 for y in range(top, bottom, 4) for x in range(left, right, 4)]
        waking.append(f"{sum(raw[at] + raw[at + 1] + raw[at + 2] for at in points) / (3 * len(points)):.0f} after {after:.1f} s")
    return sum(sum(point) for point in some) / (3 * len(some)), waking


def memory_tour():
    """The Home as it starts, and then where a person goes from it: the list of the apps, Aspetto with its row of themes,
    the screen where the wallpaper is laid, the page of the measures, and the Home again."""
    restart()
    home()
    _, first, _ = weigh("start")
    app_list()
    weigh("list")
    home()
    weigh("list-closed")
    look()
    weigh("look")
    bring(ADJUST)
    go(lambda: tap(ADJUST), DARKEN, UNDO)
    weigh("adjust")
    go(lambda: tap("Fine", near="Sfondo"), "Aspetto", "Chiudi")
    bring("Misure")
    go(lambda: tap("Misure"), "Registra 10 secondi", "Memoria in uso")
    # Where the memory goes, as the page says it: it counts a moment after it has come, when Aspetto is gone from under it.
    wait("Sfondo", "Icone")
    says = beside("Sfondo")
    picture("memory-measures")
    # Where the person was who read the memory there.
    weigh("measures")
    home()
    _, last, spare = weigh("back")
    # Once more as on a phone, where a page takes a moment to come and to go, and is half there meanwhile: here each
    # movement is over in its first frame. The Home that is being changed never rests while things move: what is touched
    # is found before.
    edit()
    for text, stage in (("Aspetto", "look-moving"), ("Chiudi", "back-moving")):
        at = centre(find(text))
        with moving(30):
            touch("swipe", *at * 2, 60)
            # Three pictures of the way, to be looked at, and for page_whole: the page is half there in them, over the Home
            # or what is left of it.
            on_its_way[stage] = []
            for _ in range(3):
                on_its_way[stage].append(adb("exec-out", "screencap", binary=True))
                time.sleep(1)
            for step, raw in enumerate(on_its_way[stage], 1):
                (OUT / f"memory-{stage}-{step}.png").write_bytes(packed(raw))
            time.sleep(10)
        if text == "Aspetto":
            if not wait("Aspetto", "Chiudi"):
                raise Unseen(f"Aspetto did not open while things moved. On the screen: {words()}")
            # The title, and not the button of the Home behind it, which is called the same: the one beside the X.
            cross = find("Chiudi")
            title = min((box for names, box in screen() if "Aspetto" in names), key=lambda box: abs(centre(box)[1] - centre(cross)[1]))
            on_its_way["rest"] = adb("exec-out", "screencap", binary=True), title, cross
        weigh(stage)
    home()
    kept = keeps("tour")
    way = {stage: weighed[stage]["card"] for stage in ("list", "list-closed", "look", "adjust", "measures", "back", "look-moving", "back-moving")}
    # Where the wallpaper is laid, the picture under the fingers is on the graphics card and nowhere else. Android 17 counts
    # it with what the library keeps there, and Android 15 as one more picture of no size: 43 of them on both, 27.6 MB on
    # one and 17.7 on the other, with 17.3 in Aspetto before. So that a number says the same on both, it is taken out of
    # where it was counted, and looked at by itself.
    buffers = weighed["adjust"]["surfaces"]
    if not buffers:
        raise Unseen("Android does not list the buffers of myGlass as it did, and the picture that is laid is one of them: see memory-adjust.txt")
    laid = sum(size for whose, (_, size) in buffers.items() if whose.startswith("AHardwareBuffer"))
    windows, of_windows = buffers.get("VRI[MainActivity]", (0, 0.0))
    pictures = lambda stage: weighed[stage]["found"].get(("Image", "Texture"), (0.0, 0))[0]
    if pictures("adjust") - pictures("look") > laid / 2:
        way["adjust"] -= laid
    most = max(way, key=way.get)
    if way[most] > TOUR:
        raise Wrong(f"on the graphics card {way[most]:.1f} MB at \"{most}\", and {TOUR} is the most for a round of the Home, the list of the"
                    f" apps and Aspetto ({first:.1f} as the Home starts): memory.txt has what is there at each place, by kind")
    # The wallpaper of a theme has the shape of this screen: laid, it is kept as large as the screen and no larger.
    if windows and laid > of_windows / windows * 1.02:
        raise Wrong(f"the picture that is laid is {laid:.1f} MB on the graphics card, and the screen is {of_windows / windows:.1f}: the wallpaper"
                    f" of a theme, which has the shape of the screen, is kept larger than it is drawn. See memory-adjust.txt")
    if last - spare > HELD:
        raise Wrong(f"back on the Home {last - spare:.1f} MB on the graphics card are still in use, and {HELD} is the most ({first:.1f} as the Home"
                    f" starts): something that was made on the way is kept. See memory-back.txt, and memory.txt for where it came")
    # The page of the measures is there for a person to see where the memory goes: of the wallpaper it says what the Home
    # keeps. Opened from Aspetto, it counted with it the wallpapers of all the themes in small: 18 more pictures, which
    # were still kept 12 seconds after Aspetto was gone, and no longer once uiautomator had read the screen again.
    told = re.fullmatch(r"\d+ MB, (\d+) immagin\w", says)
    if not told or int(told[1]) != kept["wallpaper"][0]:
        raise Wrong(f"of the wallpaper the page of the measures says \"{says}\", and the Home keeps {kept['wallpaper'][0]} pictures of it,"
                    f" {kept['wallpaper'][1]:.1f} MB: see memory-measures.png")
    return (f"on the graphics card {first:.1f} MB as the Home starts, {way[most]:.1f} at most on the way (at \"{most}\", of {TOUR}), and {last:.1f}"
            f" back from the list and from Aspetto, {spare:.1f} of them to spare; where the wallpaper is laid {way['adjust']:.1f}, and {laid:.1f}"
            f" more of the picture under the fingers, which is only there; it keeps {sum(size for _, size in kept.values()):.1f} MB of pictures,"
            f" and its page of the measures says \"{says}\" of the wallpaper")


# Of what something uses on the graphics card, what the Home past the welcome may have more than the same Home started
# without it, in megabytes: a second sheet of the letters (see sheets_more), which its title can bring, is 2 of them; a
# picture of a card, or the layer it is drawn in, 3.9.
WELCOME_LEFT = 2.5


def memory_welcome():
    """The welcome, with the first Home in small in three themes: each card has the wallpaper of its theme as large as
    itself, and icons as large as no Home has them. All of that goes with it: past it, the Home uses as much on the
    graphics card as the same Home started without it, and myGlass keeps as many pictures of the wallpaper, and no more
    icons. While it is there it has no more than a round of the Home, the list of the apps and Aspetto may have."""
    saved = settings()
    # Not a force-stop, which takes the wallpaper away.
    start_with(saved)
    home()
    # The icons are drawn one after the other.
    time.sleep(8)
    _, card, spare = weigh("welcome-home")
    before = keeps("welcome-home")
    # Ended in front, the Home is started again by Android itself, and a Home button after that comes to it as a new
    # intent, which closes the welcome: it is pressed only if Android has not.
    old = running()
    start_with(saved | {"welcome": True}, lambda: until(lambda: running() not in ("", old), 15) or touch("keyevent", "KEYCODE_HOME"))
    welcome("Started with the welcome to be shown")
    time.sleep(5)
    picture("memory-welcome-cards")
    _, there, _ = weigh("welcome")
    shown = keeps("welcome")
    past_welcome(lambda: find(BEGIN) and tap(BEGIN), "With Comincia")
    _, after, after_spare = weigh("welcome-gone")
    left = keeps("welcome-gone")
    pictures = lambda kept, kind: kept.get(kind, (0, 0.0))
    if after - after_spare > card - spare + WELCOME_LEFT:
        raise Wrong(f"past the welcome {after - after_spare:.1f} MB on the graphics card are in use, and {card - spare:.1f} on the same Home started"
                    f" without it: something of the welcome is kept. See memory-welcome-gone.txt")
    if pictures(left, "wallpaper")[0] > pictures(before, "wallpaper")[0] or pictures(left, "icons")[0] > pictures(before, "icons")[0]:
        raise Wrong(f"past the welcome myGlass keeps {left}, and on the same Home started without it {before}")
    if there > TOUR:
        raise Wrong(f"with the welcome {there:.1f} MB on the graphics card, and {TOUR} is the most for a round of the Home, the list of the apps"
                    f" and Aspetto: see memory-welcome.txt")
    wallpaper = pictures(shown, "wallpaper")
    return (f"on the graphics card {card:.1f} MB on the Home ({card - spare:.1f} in use), {there:.1f} with the welcome (of {TOUR}), and {after:.1f}"
            f" past it ({after - after_spare:.1f} in use); with the welcome {wallpaper[0]} pictures of the wallpaper, {wallpaper[1]:.1f} MB, and"
            f" {pictures(before, 'wallpaper')[0]} on the Home before and {pictures(left, 'wallpaper')[0]} past it")


# What something still uses with a full Home in its largest measure, in the card of the grid and with the pages all together:
# from 13.2 to 21.1 found on 25 December 2026, and a fifth more.
SHAPED = 25
# All that is there at those three places, with what is to spare: from 27.9 to 31.1 found at the last of them, where a
# person has been in Aspetto and has tried four sizes of the icons, and a fifth more. What is in use there is the same to
# 0.1: what changes is what is to spare, which Android takes away in its own time. It was from 35.9 to 37.3 while every
# tile of the Home had its glass.
TRIED = 37
# Of the icons, what may be there after something was tried and left that was not there before, in megabytes: the shadow
# under an icon is a picture too, one for each size it was drawn in, and the last eight stay. The largest are 0.06 each.
SHADOWS = 0.5


def off_screen(where):
    """What myGlass keeps once another app has been in front for a while: Android's settings, which go again."""
    adb("shell", "am", "start", "-W", "-a", "android.settings.SETTINGS")
    if not until(lambda: front() == "com.android.settings", 20):
        raise Unseen(f"Android's settings did not open. In front: {front()}")
    time.sleep(10)
    kept = keeps(where)
    home()
    leave("com.android.settings")
    return kept


def shape_memory():
    """The measure of the Home. A full one of six columns by eight rows with its icons at their largest, all of them drawn
    again for it. The card of the grid, where the page that was in front is drawn in small on a wallpaper of its own while
    five columns are tried, and then one size of the icons after another: under Aspetto the Home has each of them, and so
    has the list of the apps. And the page where all its pages are drawn together. None of it is to stay: the wallpapers
    go with the drawings, and the icons of what was only tried go once another app is in front."""
    home()
    first = settings()
    if list(shape_of(first).values()) != [4, 6, 4] or first.get("iconSize", 1) != 1:
        raise Unseen(f"the Home is not the first one: its measure is {shape_of(first)}, and its icons {first.get('iconSize')} times as large")
    start_with(first | {"iconSize": 1.3, "home": seen_home(first, 6, 8, 6)})
    home()
    weigh("shape-6x8")
    start_with(first)
    home()
    # The icons are drawn one after the other, those of the list of the apps too: all of them, before they are counted.
    time.sleep(8)
    before = keeps("shape-before")
    try:
        measure(cols=5)
        weigh("shape-card")
        measure(cols=4)
        bring("Grandezza dei nomi")
        box, _ = icon_slider()
        if not box:
            raise Unseen(f"the card of the grid has nothing to choose the size of the icons with. On the screen: {words()}")
        # A touch near its beginning, one near its end, and one in the middle, which is where it was.
        sizes = (1, lambda size: size < 0.95, "smaller"), (9, lambda size: size > 1.1, "larger"), (5, lambda size: abs(size - 1) < 0.05, "as large as at first")
        for part, right, what in sizes:
            at = box[0] + (box[2] - box[0]) * part // 10, (box[1] + box[3]) // 2
            saves(lambda: touch("swipe", *at, *at, 60), lambda saved: right(saved.get("iconSize", 1)), f"the icons {what}")
            time.sleep(6)
        home()
        edit()
        go(lambda: tap("Pagine e griglia"), "Pagine", "Pagina 1")
        weigh("shape-pages")
        go(lambda: tap("Chiudi"), "Fine")
        go(on("Fine"), "Cerca")
        tried = keeps("shape-tried")
        away = off_screen("shape-away")
    finally:
        start_with(first)
        home()
    way = {stage: weighed[stage]["card"] for stage in ("shape-6x8", "shape-card", "shape-pages")}
    most = max(way, key=way.get)
    if way[most] > TRIED:
        raise Wrong(f"on the graphics card {way[most]:.1f} MB at \"{most}\", and {TRIED} is the most: memory.txt has what is there at each place, by kind")
    used = {stage: weighed[stage]["card"] - weighed[stage]["spare"] for stage in way}
    most = max(used, key=used.get)
    if used[most] > SHAPED:
        raise Wrong(f"on the graphics card {used[most]:.1f} MB are in use at \"{most}\", and {SHAPED} is the most: memory.txt has what is there at"
                    f" each place, by kind")
    if tried["wallpaper"][0] > before["wallpaper"][0]:
        raise Wrong(f"the Home was drawn in small, and once the drawings are gone myGlass keeps {tried['wallpaper'][0]} pictures of wallpapers,"
                    f" {tried['wallpaper'][1]:.1f} MB, where there were {before['wallpaper'][0]} of {before['wallpaper'][1]:.1f}")
    if tried["icons"][1] < before["icons"][1] + 2 * SHADOWS:
        raise Unseen(f"icons in other sizes were not drawn, which this is about: {tried['icons'][1]:.1f} MB of them, and {before['icons'][1]:.1f} before")
    if away["icons"][1] > before["icons"][1] + SHADOWS:
        raise Wrong(f"with another app in front myGlass keeps {away['icons'][0]} icons, {away['icons'][1]:.1f} MB, and it had {before['icons'][0]} of"
                    f" {before['icons'][1]:.1f} before other sizes were tried ({tried['icons'][0]} of {tried['icons'][1]:.1f} then): they were to go")
    return (f"in use on the graphics card {used['shape-6x8']:.1f} MB with a full Home of 6 by 8 and icons at 130%, {used['shape-card']:.1f} in the card"
            f" of the grid, {used['shape-pages']:.1f} with the pages all together (of {SHAPED}; {way['shape-pages']:.1f} with what is to spare, of {TRIED});"
            f" {before['icons'][0]} icons kept before five columns and two more sizes were tried, {tried['icons'][0]} of {tried['icons'][1]:.1f} MB after, and"
            f" {away['icons'][0]} of {away['icons'][1]:.1f} with another app in front")


def memory_folder():
    """With folders on the Home, and with one of them open."""
    count = many_folders()
    _, closed, _ = weigh("folders")
    open_folder("Tutte quante", count)
    _, opened, _ = weigh("folder-open")
    go(lambda: touch("keyevent", "KEYCODE_BACK"), "Cerca")
    weigh("folder-closed")
    return f"on the graphics card {closed:.1f} MB with the folders on the Home, and {opened:.1f} with one of {count} apps open"


def memory_menu():
    """With the menu of an app open, held on the Home and in the list of all of them: what comes behind a menu is drawn as it
    comes, and is no picture of its own. Each once the menu has gone again too."""
    name = PHONE_SETTINGS[0]
    home()
    _, closed, spare = weigh("menu-closed")
    held_menu(name, "Informazioni app", fault=Unseen)
    _, opened, spare_open = weigh("menu-open")
    picture("memory-menu-open")

    def back():
        touch("keyevent", "KEYCODE_BACK")
        if not on_screen(lambda: not find("Informazioni app")):
            raise Unseen(f"Back did not close the menu of {name}. On the screen: {words()}")

    back()
    _, gone, _ = weigh("menu-gone")
    app_list()
    _, listed, spare_list = weigh("menu-list")
    held_menu(name, "Informazioni app", fault=Unseen)
    _, listed_open, spare_list_open = weigh("menu-list-open")
    picture("memory-menu-list-open")
    back()
    home()
    return (f"on the graphics card {closed:.1f} MB on the Home ({closed - spare:.1f} in use), {opened:.1f} with the menu of {name} open"
            f" ({opened - spare_open:.1f} in use) and {gone:.1f} once it has gone; in the list of the apps {listed:.1f} ({listed - spare_list:.1f}"
            f" in use), and {listed_open:.1f} with its menu open ({listed_open - spare_list_open:.1f} in use)")


def memory_guest():
    """With a widget of another app, which Android draws in views of its own."""
    home()
    _, before, _ = weigh("no-guest")
    a_guest()
    _, after, _ = weigh("guest")
    return f"on the graphics card {before:.1f} MB before the widget, and {after:.1f} with it on the screen"


def theme_in_a_hurry(name, theme):
    """A theme touched in Aspetto, and the Home button a moment after. Aspetto is gone before the wallpaper of that theme is
    read, and the theme comes on the Home when nothing else is to leave the screen after it: what the icons of glass had
    drawn stayed then, each of them (see AppIcon), and not where the theme comes first. That was seen by chance, on the
    machines that were slow."""
    global seen
    for moment in (0.15, 0.4, 0.8):
        look()
        box = find(name)
        if not box:
            raise Unseen(f"{name} is not on the screen, but: {words()}")
        x, y = centre(box)
        seen = None
        adb("shell", f"input swipe {x} {y} {x} {y} 60 & sleep {moment}; input keyevent KEYCODE_HOME; wait")
        if until(lambda: theme_of(settings()) == theme):
            return home()
    raise Unseen(f"with the Home button right after it, the theme {theme} is not in settings.json: Aspetto was gone before the finger was on it")


def tried_icons(own, two, one):
    """A theme whose icons are of glass, tried and left: its icons were drawn, and are kept with those of the theme in
    use. How many icons myGlass keeps before, how many then, and how many once another app has been in front for a while.
    The names are those of the three lines in memory.txt."""
    mine = theme_of(settings())
    name = {"light": "Chiaro", "dark": "Scuro"}.get(mine)
    if not name:
        raise Unseen(f"the theme is {mine}, and this was written for the light one and the dark one")
    before = keeps(own)["icons"][0]
    look()
    saves(lambda: tap("Monokai"), lambda saved: theme_of(saved) == "monokai", "the theme monokai")
    home()
    theme_in_a_hurry(name, mine)
    # The theme has its wallpaper to read first.
    time.sleep(5)
    both = keeps(two)["icons"][0]
    adb("shell", "am", "start", "-W", "-a", "android.settings.SETTINGS")
    if not until(lambda: front() == "com.android.settings", 20):
        raise Unseen(f"Android's settings did not open for the icons. In front: {front()}")
    time.sleep(10)
    with_one = keeps(one)["icons"][0]
    home()
    leave("com.android.settings")
    return before, both, with_one


def own_wallpaper(name):
    """myGlass as the wallpaper of the phone, asked of Android and not from the card of Aspetto."""
    service = re.search(rf"{re.escape(APP)}/[\w.]+", adb("shell", "cmd package query-services --brief -a android.service.wallpaper.WallpaperService"))
    if not service:
        raise Unseen("Android finds no wallpaper in myGlass")
    set_wallpaper(lambda: adb("shell", "am", "start", "-W", "-a", "android.service.wallpaper.CHANGE_LIVE_WALLPAPER", "--ecn",
                              "android.service.wallpaper.extra.LIVE_WALLPAPER_COMPONENT", service[0]), name)


def memory_wallpaper():
    """With myGlass as the wallpaper of the phone: its engine is in the same process, with a surface of its own that is
    as large as the screen. Once as it is set, and once in a process that starts with it, as after the phone is turned on."""
    home()
    _, before, _ = weigh("no-wallpaper")
    own_wallpaper("memory-wallpaper")
    home()
    _, after, _ = weigh("wallpaper")
    # Not a force-stop, which takes the wallpaper away.
    start_with(settings())
    home()
    _, again, _ = weigh("wallpaper-start")
    if not is_wallpaper("memory-wallpaper.txt"):
        raise Unseen("the wallpaper is no longer myGlass's after its process was ended: see memory-wallpaper.txt")
    # And with another app in front, when the Home has nothing to show and the wallpaper is all that is left of myGlass.
    look()
    home()
    weigh("wallpaper-used")
    adb("shell", "am", "start", "-W", "-a", "android.settings.SETTINGS")
    if not until(lambda: front() == "com.android.settings", 20):
        raise Unseen(f"Android's settings did not open. In front: {front()}")
    time.sleep(20)
    _, away, _ = weigh("wallpaper-away")
    home()
    leave("com.android.settings")
    # It is drawn once, and not kept: what was drawn has to be there still.
    light, waking = behind_lock("memory-wallpaper-lock")
    home()
    # The icons of a theme that was only tried go when the Home leaves the screen. They used to go only when Android
    # said that nothing of myGlass is to be seen, which it does not say to the wallpaper of the phone: 48 of 48 stayed
    # here then (Android 15), and 32 of 50 in memory-away, where the wallpaper is not myGlass's.
    own, both, one = tried_icons("wallpaper-own", "wallpaper-two", "wallpaper-one")
    # The wallpaper is on the screen behind every app. If it drew on the graphics card, Android would never tell myGlass
    # that nothing of it is to be seen, and all that the Home drew would stay there.
    drawing = weighed["wallpaper-away"]["drawing"]
    if drawing and drawing[1] < drawing[0]:
        raise Wrong(f"with another app in front {drawing[0] - drawing[1]} of the {drawing[0]} things that draw for myGlass on the graphics card"
                    f" did not stop, and {away:.1f} MB stay there: see memory-wallpaper-away.txt")
    if away > AWAY:
        raise Wrong(f"with another app in front, and myGlass as the wallpaper, {away:.1f} MB on the graphics card: {AWAY} is the most. See memory-wallpaper-away.txt")
    # The wallpaper of the dark theme, which is the one OPENED chooses in the welcome, is 31 there, on Android 15 and on 17: the same in
    # six runs. Where the box was before, the minutes of the clock were in it, and it was from 60 to 64 as they changed.
    if light < 15:
        raise Wrong(f"the lock screen is black where the wallpaper of the theme is to be seen ({light:.0f} of 255, and it is 31 with it): see memory-wallpaper-lock.png")
    if one >= both or one > own:
        raise Wrong(f"with myGlass as the wallpaper it keeps {one} icons with another app in front, {both} before, and {own} before a theme was"
                    f" tried and left: those of that theme, whose icons are drawn in another way, were to go")
    still = "nothing of it draws there then" if drawing else "Android does not say what draws there then"
    return (f"on the graphics card {before:.1f} MB before the wallpaper was myGlass's, {after:.1f} after, {again:.1f} in a process that starts with it,"
            f" and {away:.1f} with another app in front (of {AWAY}; {still}); behind the lock screen it is {light:.0f} of 255 light, and as the"
            f" screen comes on {', '.join(waking)} (memory-wallpaper-lock-wake-1…3.png, to be looked at); of {both} icons kept after a theme"
            f" with other icons was tried, {one} with another app in front, and {own} before that theme")


def sheets_more(now, then):
    """How many megabytes more are on the graphics card at one point than at another because the letters lie on more sheets
    there, or fewer, which is less than nothing. The library keeps the letters it has drawn on a sheet, which is all that
    was made to draw into as the Home starts. Each size of a letter is a picture of its own, and the Home that goes away
    has another at every frame: when a sheet is full there is a second one, as large, and once little of it is seen it
    goes by itself, to spare first and then for good. It came in the second round of one run and in the fourth of
    another, with 2.2 and 3.4 MB of letters where a sheet is 2. Only that is set aside: so many more things, each as
    large as the first sheet to a hundredth, and letters for them. Whatever else a round leaves is still counted."""
    kind = "Scratch", "Texture"
    sheet, alone = weighed["use-0"]["found"].get(kind, (0.0, 0))
    (size, many), (was, were) = (weighed[stage]["found"].get(kind, (0.0, 0)) for stage in (now, then))
    more = many - were
    # A sheet is full before all of it is letters.
    letters = weighed[now if more > 0 else then]["letters"] > abs(more) * sheet * 0.75
    return more * sheet if alone == 1 and letters and abs(size - was - more * sheet) < 0.03 else 0.0


def memory_use():
    """Five minutes of a person on the Home: the list of the apps pulled up and scrolled, the pages turned, a folder opened,
    another theme put on in Aspetto. After each round what is held is weighed: what a round leaves behind adds up."""
    count = many_folders()
    # A second page, with a widget on it that has a name.
    saved = settings()
    saved["home"]["tiles"].append(MADE)
    start_with(saved)
    home()
    _, first, _ = weigh("use-0")
    last = spare = 0
    for lap in range(1, 6):
        app_list()
        touch("swipe", 540, 1900, 540, 700, 1500)
        home()
        y = centre(find("Cerca"))[1]
        go(lambda: touch("swipe", 960, y, 120, y, 1500), MADE["widget"]["name"]["it"])
        go(lambda: touch("swipe", 120, y, 960, y, 1500), said("Tutte quante", count))
        open_folder("Tutte quante", count)
        go(lambda: touch("keyevent", "KEYCODE_BACK"), "Cerca")
        other = ("Chiaro", "light") if theme_of(settings()) != "light" else ("Scuro", "dark")
        look()
        saves(lambda: tap(other[0]), lambda saved: theme_of(saved) == other[1], f"the theme {other[1]}")
        home()
        _, last, spare = weigh(f"use-{lap}")
    # The first round makes what the others find made. What a round after it adds, a day of them adds too: looked for in
    # what something still uses, where two runs are the same to 0.1, and in all that is there.
    in_use = lambda stage: weighed[stage]["card"] - weighed[stage]["spare"]
    sheets = sheets_more("use-5", "use-2")
    grown = last - weighed["use-2"]["card"] - sheets
    left = in_use("use-5") - in_use("use-1")
    # A second sheet of letters is in use for a round, and then to spare.
    if sheets > 0 and left > sheets - LEFT:
        left -= sheets
    if left > LEFT:
        raise Wrong(f"each round leaves something on the graphics card that is still in use: {left:.1f} MB more after the fifth than after the"
                    f" first ({in_use('use-5'):.1f}), and {LEFT} is the most. memory.txt has what is there after each, by kind")
    if grown > GROWN:
        raise Wrong(f"each round leaves something on the graphics card: {grown:.1f} MB more after the fifth than after the second ({last:.1f}),"
                    f" and {GROWN} is the most. memory.txt has what is there after each, by kind")
    if last > USED:
        raise Wrong(f"on the graphics card {last:.1f} MB after five rounds, and {USED} is the most ({first:.1f} before them): memory.txt has what is there, by kind")
    return (f"on the graphics card {first:.1f} MB before, and {last:.1f} after five rounds (of {USED}), {spare:.1f} of them to spare;"
            f" of what is in use the last four added {left:.1f} (of {LEFT}), and of all that is there the last three {grown:.1f} (of {GROWN})"
            + (f", besides {sheets:+.1f} of the sheets of the letters" if sheets else ""))


def memory_away():
    """With another app in front for a while, and then with the Home back: what is not on the screen, and is made again
    in a moment, is not to be held meanwhile."""
    home()
    _, before, _ = weigh("home")
    adb("shell", "am", "start", "-W", "-a", "android.settings.SETTINGS")
    if not until(lambda: front() == "com.android.settings", 20):
        raise Unseen(f"Android's settings did not open. In front: {front()}")
    time.sleep(20)
    _, away, _ = weigh("away")
    home()
    _, back, _ = weigh("home-again")
    leave("com.android.settings")
    # A theme whose icons are of glass, tried and left: with nothing of myGlass on the screen its icons go.
    own, both, one = tried_icons("own-look", "two-looks", "one-look")
    if away > AWAY:
        raise Wrong(f"with another app in front {away:.1f} MB on the graphics card, and {AWAY} is the most ({before:.1f} on the Home before): see memory-away.txt")
    if one >= both or one > own:
        raise Wrong(f"myGlass keeps {one} icons with another app in front, {both} before, and {own} before a theme was tried and left: those of"
                    f" that theme, whose icons are drawn in another way, were to go")
    return (f"on the graphics card {before:.1f} MB on the Home, {away:.1f} with another app in front (of {AWAY}), and {back:.1f} on the Home again;"
            f" of {both} icons kept after a theme with other icons was tried, {one} with another app in front, and {own} before that theme")


def memory_theme():
    """The wallpaper of a theme that was left, which is as large as the screen. What goes out of sight in the pages of the
    Home and in the list of the apps is put aside as it is, to be used again, by what lays them out; and as it is, it
    still has the wallpaper there was then. The page that the Home has only while it is changed is put aside when that
    ends: a theme chosen after that, with the Home as it is, found it there with the wallpaper of the theme before."""
    names = {"light": "Chiaro", "dark": "Scuro"}
    mine = theme_of(settings())
    if mine not in names:
        raise Unseen(f"the theme is {mine}, and this was written for the light one and the dark one")
    other = "dark" if mine == "light" else "light"
    edit()
    home()
    looked = colours()
    before = keeps("one-theme")["wallpaper"]
    # Aspetto from the icon of myGlass among the apps, and not from the Home that is being changed.
    app_list()
    own_icon()
    try:
        opens_look("In the list of the apps", homes())
    except Wrong as wrong:
        # It is own-entry that says whether the icon does what it should: here it is the way to Aspetto.
        raise Unseen(str(wrong))
    saves(lambda: tap(names[other]), lambda saved: theme_of(saved) == other, f"the theme {other}")
    home()
    if not until(lambda: apart(colours(), looked) > 30, 20):
        raise Unseen("the theme is saved, but the Home has the colours of the one before")
    after = keeps("theme-left")["wallpaper"]
    left = ""
    if after[0] > before[0]:
        # Changed again, the Home makes that page anew, with the wallpaper there is now: if it was the one, nothing is left.
        edit()
        home()
        then = keeps("theme-changed")["wallpaper"]
        left = (f"myGlass keeps {after[0]} pictures of wallpapers, {after[1]:.1f} MB, after another theme was chosen, and {before[0]} before,"
                f" {before[1]:.1f} MB: that of the theme that was left is still there. Once the Home was changed again, {then[0]} of {then[1]:.1f} MB")
    # The theme there was, for what comes after.
    look()
    saves(lambda: tap(names[mine]), lambda saved: theme_of(saved) == mine, f"the theme {mine}")
    home()
    if left:
        raise Wrong(left)
    return (f"{before[0]} pictures of wallpapers kept, {before[1]:.1f} MB, with one theme, and {after[0]} of {after[1]:.1f} MB after another one"
            f" was chosen with the Home as it is")


def memory_second():
    """With the Home that the icon opens, in another launcher or from the button that opens myGlass once it is installed, and
    then the one of the Home button, which is another MainActivity with all that a Home has. Android has the two
    together for a moment only: the task of the first is not among the recent ones, and it ends it as soon as the other
    covers it (recent-task-trimmed in the log, on Android 15 and on 17). Its wallpaper is to go with it."""
    # The icon first, in a process that starts with it, and then the Home button, as after an update that ends with the
    # button that opens myGlass: with the Home there already, Android brings that one to the front for the icon too. And
    # with another app in front meanwhile, or Android starts the Home again by itself as soon as its process ends.
    adb("shell", "am", "start", "-W", "-a", "android.settings.SETTINGS")
    if not until(lambda: front() == "com.android.settings", 20):
        raise Unseen(f"Android's settings did not open. In front: {front()}")
    restart(begin=launch)
    if not wait("Cerca"):
        raise Unseen(f"the Home that the icon opens is not on the screen, but: {words()}")
    if list(homes().values()) != ["standard"]:
        raise Unseen(f"the icon did not open a Home in a task of its own. {say_homes()}")
    one = keeps("icon-home")["wallpaper"]
    _, first, _ = weigh("icon-home")
    touch("keyevent", "KEYCODE_HOME")
    if not until(lambda: "home" in homes().values(), 20):
        raise Unseen(f"the Home button opened no other MainActivity. {say_homes()}")
    ended = until(lambda: list(homes().values()) == ["home"], 20)
    left = say_homes()
    if not wait("Cerca"):
        raise Wrong(f"the Home of the Home button is not on the screen, but: {words()}")
    two = keeps("button-home")["wallpaper"]
    # What the first had there is still on the graphics card, with nobody to use it: Android takes it away when it likes.
    _, second, spare = weigh("button-home")
    leave("com.android.settings")
    said = (f"with the Home that the icon opens {one[0]} pictures of wallpapers, {one[1]:.1f} MB, and {first:.1f} MB on the graphics card;"
            f" with the one of the Home button in its place {two[0]} of {two[1]:.1f} MB, and {second:.1f}, {spare:.1f} of them to spare")
    if not ended:
        # Then they are two Homes, each with its own: only numbers.
        return f"Android did not end the first Home ({left}): {said}"
    # The two are of the same theme on the same screen: as many pictures, and as large.
    if two[0] > one[0] or two[1] > one[1] * 1.05:
        raise Wrong(f"the Home that Android ended left its wallpaper behind: {said}")
    return said


def memory_follow():
    """With one theme for the day and another for the night, whose icons are drawn in another way. The phone goes from one
    to the other by itself: the icons of both stay while another app is in front, and a Home that comes back as the night
    falls does not wait for them."""
    before = settings()
    if "yes" in adb("shell", "cmd uimode night"):
        raise Unseen("the phone is dark already, and this begins by day")
    start_with({**before, "follow": True, "day": "light", "night": "monokai"})
    home()
    try:
        looked = colours()
        # The icons are drawn one after the other, those of the list of the apps too: all of them, before they are counted.
        time.sleep(8)
        day = keeps("day")["icons"][0]
        adb("shell", "cmd uimode night yes")
        if not until(lambda: apart(colours(), looked) > 30, 30):
            if "yes" not in adb("shell", "cmd uimode night"):
                raise Unseen("Android was told to go dark, and did not")
            raise Wrong("Android went dark, and the Home did not put on the theme of the night")
        time.sleep(8)
        adb("shell", "cmd uimode night no")
        if not until(lambda: apart(colours(), looked) < 10, 30):
            if "yes" in adb("shell", "cmd uimode night"):
                raise Unseen("Android was told to go light again, and did not")
            raise Wrong("Android went light again, and the Home did not put the theme of the day back")
        both = keeps("day-and-night")["icons"][0]
        adb("shell", "am", "start", "-W", "-a", "android.settings.SETTINGS")
        if not until(lambda: front() == "com.android.settings", 20):
            raise Unseen(f"Android's settings did not open. In front: {front()}")
        time.sleep(10)
        away = keeps("day-night-away")["icons"][0]
    finally:
        adb("shell", "cmd uimode night no")
    home()
    leave("com.android.settings")
    # The Home as it was found, for what comes after.
    start_with(before)
    home()
    if both <= day:
        raise Unseen(f"myGlass keeps {both} icons after a night, and {day} before it: those of the theme of the night were not drawn")
    if away < both:
        raise Wrong(f"with a theme for the day and another for the night myGlass keeps {away} icons with another app in front, and {both} before:"
                    f" those of the theme that is not on were let go, and are to be drawn again each time the phone goes dark or light")
    return f"{day} icons kept by day, {both} after a night and a day, and {away} with another app in front"


# A widget of the user's own with a photo over most of it, as its editor saves one: the name of a file among the photos
# of myGlass. On the second page, where the widget of memory_use leaves it room.
SNAP = "a-snap.png"
WITH_PHOTO = {"id": "a-photo-one", "page": 1, "col": 2, "row": 2, "w": 2, "h": 2, "widget": {
    "name": {"it": "Con una foto", "en": "With a photo"},
    "parts": [{"kind": "photo", "photo": SNAP, "x": 0.1, "y": 0.1, "w": 0.8, "h": 0.8, "thick": 0.2}],
}}


def memory_photo():
    """A photo in a widget. Its file is as large as myGlass keeps the photos chosen for one, 1600 pixels: what a widget as
    large as the page would need. It is read as large as it is drawn in this one, and it is seen there."""
    before = settings()
    folder = os.path.dirname(SETTINGS)
    with tempfile.TemporaryDirectory() as made:
        flat_picture(Path(made) / SNAP, 1600, 1200, [(MOST, 50), (REST, 50)])
        adb("shell", f"mkdir -p {folder}/photos; cat > {folder}/photos/{SNAP}; chown -R $(stat -c %U:%G {folder}) {folder}/photos;"
            f" chcon -R $(stat -c %C {folder}) {folder}/photos", input=(Path(made) / SNAP).read_bytes(), binary=True)
    saved = settings()
    saved["home"]["tiles"].append(WITH_PHOTO)
    start_with(saved)
    home()
    name = WITH_PHOTO["widget"]["name"]["it"]
    y = centre(find("Cerca"))[1]
    go(lambda: touch("swipe", 960, y, 120, y, 1500), name)
    left, top, right, bottom = find(name)
    wide, high = right - left, bottom - top
    if wide < 300 or high < 300:
        raise Unseen(f"the widget with the photo is {wide} by {high} pixels on the screen, and it was written as two cells by two")
    # The upper half of the picture is in one colour and the lower in another, and so is the middle of the widget.
    colours = [[int(colour[at:at + 2], 16) for at in (1, 3, 5)] for colour in (MOST, REST)]
    spot = lambda part: list(pixels((left + wide // 2, top + int(high * part), left + wide // 2 + 1, top + int(high * part) + 1))[0][:3])
    seen_there = lambda: all(max(abs(a - b) for a, b in zip(spot(part), colour)) < 16 for part, colour in zip((0.3, 0.7), colours))
    there = until(seen_there, 20)
    upper, lower = spot(0.3), spot(0.7)
    picture("memory-photo-widget")
    many, size = keeps("photo").get("photos", (0, 0.0))
    # The Home as it was found, for what comes after.
    adb("shell", f"rm {folder}/photos/{SNAP}")
    start_with(before)
    home()
    if not there:
        raise Wrong(f"the photo of the widget is not seen on the Home: its upper half is {upper} and not {colours[0]}, or the lower"
                    f" {lower} and not {colours[1]}. See memory-photo-widget.png")
    # Read at half its size or less, a picture is never twice as wide or as high as its place: four times its pixels.
    most = 4 * wide * high * 4 / 1048576
    if not many:
        raise Wrong("the photo is seen in the widget, and myGlass does not count it among the pictures it keeps")
    if size > most:
        raise Wrong(f"the photo is kept as {size:.1f} MB in {many} pictures, for a widget of {wide} by {high} pixels: {most:.1f} MB is four"
                    f" times all of the widget. Its file is 1600 by 1200, which whole is 7.3 MB")
    return f"a photo of 1600 by 1200 pixels, 7.3 MB whole, is kept as {size:.1f} MB for a widget of {wide} by {high} (of {most:.1f} at most), and is seen in it"


def thin_part():
    """A part as thin as it can be, taken to the edge of its widget and pulled there: this used to crash."""
    second_page()
    go(lambda: tap(DIAL, ms=900), "Modifica widget")
    go(lambda: tap("Modifica widget"), "Salva", "Aggiungi")
    left, top, right, bottom = find("widget")
    # The widget is drawn 24 dp inside the box that takes the touches; its parts are in fractions of it. The editor shows
    # a widget on no pane that came: nothing lays its parts further in.
    dpi = int(re.findall(r"\d+", adb("shell", "wm", "density"))[-1])
    room = (24 + inset("auto", framed=False)) * dpi / 160
    at = lambda x, y: (round(left + room + x * (right - left - 2 * room)), round(top + room + y * (bottom - top - 2 * room)))
    # The dial goes from 0.05 to 0.95 both ways. The first touch chooses it; its corner is what stretches it.
    go(lambda: touch("swipe", *at(0.5, 0.5) * 2, 60), "Lancetta dei secondi")
    drag(at(0.95, 0.95), at(0.02, 0.95))
    drag(at(0.06, 0.25), at(1.05, 0.25))
    drag(at(1, 0.95), at(1, 0.6))
    picture("widget-thin")
    go(lambda: tap("Salva"), "Cerca", fault=Wrong)
    dial = lambda: next(one for one in widgets(settings()) if one.get("name", {}).get("it") == DIAL)["parts"][0]
    until(lambda: dial().get("w", 0.8) != 0.9, 5)
    part = {side: round(dial().get(side, first), 3) for side, first in (("x", 0.1), ("y", 0.1), ("w", 0.8), ("h", 0.3))}
    if part["x"] < 0.97 or part["w"] > 0.03 or part["h"] > 0.75:
        raise Unseen(f"the gestures did not take the part to the edge: it is at {part}")
    return f"the part ended at {part}"


# The glass under the widgets of myGlass.

BIG_CLOCK, BATTERY, TODAY = "Orologio grande", "Batteria", "Oggi"
# On pages of their own, the big clock where the first Home has it, and the battery with nothing beside it.
UPPER, ALONE = "clock-upper", "battery-alone"
# What is in the colour of the text of Monokai is lighter than this, and nothing else there is: not its green, not its
# ribbons, not the light on the edge of a pane.
WRITTEN = 0.9


def light_of(row, x):
    return (0.2126 * row[x * 4] + 0.7152 * row[x * 4 + 1] + 0.0722 * row[x * 4 + 2]) / 255


def widget_box(name):
    """Where a widget of myGlass is drawn: 7 dp inside its tile."""
    box = find(name)
    if not box:
        raise Unseen(f"{name} is not on the screen: {words()}")
    left, top, right, bottom = box
    room = dp(7)
    return left + room, top + room, right - room, bottom - room


def rim(name):
    """How sharp the edge of a widget of the Home is."""
    return edge_of(widget_box(name))


def edge_of(box):
    """How sharp the edge of a widget drawn there is: the largest step of light between two points side by side, across
    where its pane would end on the left and on the right, halfway down. A pane has a lit edge and a shadow, some 0.1 and
    never less than 0.03 in any theme; a wallpaper of myGlass with nothing on it changes by less than 0.01."""
    left, top, right, bottom = box
    rows = top + (bottom - top) * 35 // 100, top + (bottom - top) * 65 // 100
    sharp = []
    # More outside than inside: what a widget with no pane writes may begin a few points from its edge.
    for across in ((left - 12, left + 8), (right - 8, right + 12)):
        steps = []
        for row in pixels((across[0], rows[0], across[1], rows[1]))[::4]:
            seen_ = [light_of(row, x) for x in range(across[1] - across[0])]
            steps.append(max(abs(a - b) for a, b in zip(seen_, seen_[1:])))
        sharp.append(sorted(steps)[len(steps) // 2])
    return max(sharp)


def light_in(box):
    """How light it is in a widget that is drawn there, in a band beside its left edge and halfway down, where it writes
    nothing. On a Home that is being changed its edge doesn't say whether it has a pane: what has none has a thread there."""
    left, top, right, bottom = box
    rows = pixels((left + dp(5), top + (bottom - top) * 35 // 100, left + dp(19), top + (bottom - top) * 65 // 100))[::4]
    return [light_of(row, x) for row in rows for x in range(0, dp(14), 4)]


def says_whose(box, was, thread):
    """Whether the menu of a widget that has nothing behind it says whose it is, and what was seen in its [box], which [was] so
    before. What the widget shows is as it was, and the wallpaper behind it has got darker as everywhere: there is no box of
    light around it, as if it had a pane. On its edge there is a [thread], or nothing."""
    same = darker = many = 0
    for row, other in zip(was[::2], pixels(box)[::2]):
        for x in range(0, len(row), 8):
            before, now = row[x:x + 3], other[x:x + 3]
            same += max(abs(one - two) for one, two in zip(before, now)) < 4
            darker += sum(now) < 0.95 * sum(before)
            many += 1
    same, darker, edge = same / many, darker / many, edge_of(box)
    right = 0.02 < same < 0.4 and darker > 0.5 and (edge > 0.1 if thread else edge < 0.02)
    return right, f"{same:.1%} of it is as it was, {darker:.1%} has got darker, and its edge is {edge:.3f} sharp"


def begins(name, from_, to, over):
    """The first point from the left that is lighter than [over] in a band of a widget, given in parts of its height:
    where what is written there begins, on a wallpaper darker than that."""
    left, top, right, bottom = widget_box(name)
    high = bottom - top
    rows = pixels((left - 20, round(top + from_ * high), right, round(top + to * high)))[::2]
    firsts = [next((x for x in range(right - left + 20) if light_of(row, x) > over), None) for row in rows]
    return min((left - 20 + x for x in firsts if x is not None), default=None)


def widget_bare():
    """The widgets of the first Home have glass only where it is needed. On the wallpaper of Monokai, where that Home puts
    it, the big clock lies right on the wallpaper, and what it writes begins in line with the first column of icons;
    three rows further down, over the coloured ribbons of that wallpaper, the pane of the theme has come under it, and
    its parts are further in. A row above where that Home has the two small ones the ribbons are under Oggi, and hardly
    under Batteria: Oggi has the pane, and so has Batteria, which is as high and beside it, and keeps it while a finger
    holds Oggi; it has none in the same place on a page where there is nothing beside it."""
    saved = settings()
    tiles = saved.get("home", {}).get("tiles", [])
    of = lambda name: next((tile for tile in tiles if (tile.get("widget") or {}).get("name", {}).get("it") == name), None)
    clock, battery, today = map(of, (BIG_CLOCK, BATTERY, TODAY))
    if not clock or not battery or not today:
        raise Unseen(f"the Home has no {BIG_CLOCK}, {BATTERY} and {TODAY} of the first time: {[tile.get('id') for tile in tiles]}")
    other = [f"{tile['widget']['name']['it']}: {tile['widget'].get('base')}" for tile in (clock, battery, today) if tile["widget"].get("base", {}).get("ground") != "auto"]
    if other:
        raise Wrong(f"of the first Home not every widget has glass only where it is needed: {'; '.join(other)}")
    # The first page with those three alone, over the ribbons, and two of them again, each on a page of its own.
    first = [dict(battery, page=0, col=0, row=1), dict(today, page=0, col=2, row=1), dict(clock, page=0, col=0, row=3)]
    upper = dict(clock, id=UPPER, page=1, col=0, row=0, widget=dict(clock["widget"], name={"it": "Orologio in alto", "en": "Clock at the top"}))
    alone = dict(battery, id=ALONE, page=2, col=0, row=1, widget=dict(battery["widget"], name={"it": "Batteria sola", "en": "Battery alone"}))
    for tile in first + [upper, alone]:
        tile.pop("panel", None)
    saved["home"]["tiles"] = first + [upper, alone]
    saved.update(theme="monokai", follow=False)
    for photo in ("photo", "photos", "lays", "tunings"):
        saved.pop(photo, None)
    start_with(saved)
    home(fault=Wrong)

    def digits_of(name):
        return begins(name, 0.4, 0.8, WRITTEN)

    # What says how they stand comes a moment after the Home.
    until(lambda: min(map(rim, (BATTERY, TODAY, BIG_CLOCK))) >= 0.03, 20)
    picture("widget-bare-ribbons")
    pair = rim(BATTERY), rim(TODAY)
    if min(pair) < 0.03:
        raise Wrong(f"under {TODAY} there are the ribbons of the wallpaper of Monokai: it should have a pane, and so should {BATTERY} beside it. The edge of {BATTERY} is {pair[0]:.3f} sharp, that of {TODAY} {pair[1]:.3f}")
    low, low_digits = rim(BIG_CLOCK), digits_of(BIG_CLOCK)
    if low < 0.03:
        raise Wrong(f"over the ribbons of the wallpaper of Monokai {BIG_CLOCK} has no pane: its edge is {low:.3f} sharp")
    # How they stand is worked out when the Home is left, and not again because one of them is in a finger.
    box, start, held = widget_box(BATTERY), centre(find(TODAY)), []
    before = light_in(box)

    def beside(number):
        if number == 1:
            snap("widget-bare-held")
            now = light_in(box)
            held.append(sum(abs(one - other) for one, other in zip(now, before)) / len(before))

    for _ in range(3):
        held.clear()
        carry(start, (start[0], start[1] + dp(24)), start, at=beside)
        if wait("Fine", within=6):
            break
        home()
    else:
        raise Unseen(f"{TODAY} was not lifted by a finger that holds it. On the screen: {words()}")
    # With its pane it is as it was, less than 0.001 apart; where the wallpaper is seen as it is, 0.019.
    if held[0] > 0.008:
        raise Wrong(f"with {TODAY} in the finger {BATTERY}, beside it, has lost its pane: in it the light has changed by {held[0]:.4f}")
    used()
    if not to_page(saved, 1):
        raise Unseen(f"the page with the clock at the top did not come. On the screen: {words()}")
    high = "Orologio in alto"
    date_of = lambda: begins(high, 0.125, 0.23, 0.5)
    until(lambda: rim(high) < 0.02 and date_of(), 20)
    picture("widget-bare-upper")
    edge, date, digits, line = rim(high), date_of(), digits_of(high), dp(33)
    if edge >= 0.02 or date is None or digits is None:
        raise Wrong(f"on the wallpaper of Monokai {BIG_CLOCK} is not right on the wallpaper where the first Home puts it: its edge is {edge:.3f} sharp, its date begins at {date} and its digits at {digits}")
    if abs(date - line) > 6 or not line - 6 <= digits <= line + 20:
        raise Wrong(f"{BIG_CLOCK} does not begin in line with the first column of icons, {line} px from the left: its date begins at {date} and its digits at {digits}")
    further = dp(inset("auto", framed=True))
    if low_digits is None or not further - 8 <= low_digits - digits <= further + 8:
        raise Wrong(f"on its pane the parts of {BIG_CLOCK} should be {further} px further in: its digits begin at {low_digits}, and at {digits} without")
    if not to_page(saved, 2):
        raise Unseen(f"the page with the battery alone did not come. On the screen: {words()}")
    until(lambda: rim("Batteria sola") < 0.02, 20)
    picture("widget-bare-alone")
    single = rim("Batteria sola")
    if single >= 0.02:
        raise Wrong(f"with nothing beside it {BATTERY} is read on the wallpaper of Monokai, and should have no pane: its edge is {single:.3f} sharp")
    home()
    return (f"where the first Home puts it its edge is {edge:.3f} sharp, its date begins at {date} px and its digits at {digits}, with the first column of "
            f"icons at {line}; three rows down its edge is {low:.3f} sharp and its digits begin at {low_digits}; the edge of {BATTERY} is {pair[0]:.3f} beside {TODAY}, "
            f"which has {pair[1]:.3f}, and {single:.3f} alone; with that in a finger the light in its pane changes by {held[0]:.4f}")


def widget_glass():
    """The glass of a widget of myGlass is taken away and put back from its menu, like that of a widget of another app.
    The battery, on the Home that widget-bare left under Monokai: without its glass it is read on the wallpaper, also
    after a force-stop, and Oggi beside it keeps its own; the choice that is what the Home does by itself is not saved."""
    saved = settings()
    if theme_of(saved) != "monokai" or not any(tile.get("id") == UPPER for tile in saved.get("home", {}).get("tiles", [])):
        raise Unseen("the Home is not the one that widget-bare leaves")
    chosen = lambda now: next((tile.get("panel", "auto") for tile in now["home"]["tiles"] if (tile.get("widget") or {}).get("name", {}).get("it") == BATTERY), None)

    def choose(choice, panel, shot=None):
        home()
        for _ in range(3):
            touch("swipe", *centre(find(BATTERY)) * 2, 900)
            if wait("Rimuovi dalla Home", within=12):
                break
            home()
        else:
            raise Unseen(f"held, {BATTERY} did not open its menu. On the screen: {words()}")
        if not find(choice):
            raise Wrong(f"the menu of {BATTERY} has no {choice}, but: {words()}")
        if shot:
            picture(shot)
        saves(lambda: tap(choice), lambda now: chosen(now) == panel, f"{BATTERY} after {choice}")
        home()

    def number():
        """Whether the number in the middle of the ring is seen."""
        return begins(BATTERY, 0.42, 0.58, WRITTEN) is not None

    home(fault=Wrong)
    was = rim(BATTERY)
    if was < 0.03:
        raise Wrong(f"{BATTERY} has no glass to take away: its edge is {was:.3f} sharp")
    choose(NO_GLASS, "off", "widget-glass-menu")
    if not until(lambda: rim(BATTERY) < 0.02, 20):
        raise Wrong(f"after {NO_GLASS} the edge of {BATTERY} is still {rim(BATTERY):.3f} sharp")
    picture("widget-glass-off")
    if not number():
        raise Wrong(f"without its glass the number of {BATTERY} is not seen on the wallpaper")
    if rim(TODAY) < 0.03:
        raise Wrong(f"the glass of {BATTERY} was taken away, and that of {TODAY} beside it is gone too: its edge is {rim(TODAY):.3f} sharp")
    restart()
    home(fault=Wrong)
    if not until(lambda: find(BATTERY) and rim(BATTERY) < 0.02, 20) or chosen(settings()) != "off" or not number():
        raise Wrong(f"after a force-stop the choice is saved as {chosen(settings())}, the edge of {BATTERY} is {rim(BATTERY):.3f} sharp, and its number is {'seen' if number() else 'not seen'}")
    choose(GLASS, "auto")
    if not until(lambda: rim(BATTERY) >= 0.03, 20):
        raise Wrong(f"after {GLASS} the edge of {BATTERY} is only {rim(BATTERY):.3f} sharp")
    return f"with its glass the edge of {BATTERY} is {was:.3f} sharp; without, also after a force-stop, {NO_GLASS} leaves none and its number is read"


def widget_ground():
    """In its editor the big clock has the fourth choice for what is behind it, glass only if needed, with what that means
    written under it, and is drawn there with nothing behind it. With glass of its own the same clock is on a pane, and
    the editor has its colour and its transparency to choose; back to the fourth choice, it is saved as it was."""
    saved = settings()
    if theme_of(saved) != "monokai" or not any(tile.get("id") == UPPER for tile in saved.get("home", {}).get("tiles", [])):
        raise Unseen("the Home is not the one that widget-bare leaves")
    ground = lambda now: next((tile["widget"].get("base", {}).get("ground", "glass") for tile in now["home"]["tiles"]
                               if (tile.get("widget") or {}).get("name", {}).get("it") == BIG_CLOCK), None)
    home()
    for _ in range(3):
        touch("swipe", *centre(find(BIG_CLOCK)) * 2, 900)
        if wait("Modifica widget", within=12):
            break
        home()
    else:
        raise Unseen(f"held, {BIG_CLOCK} did not open its menu. On the screen: {words()}")
    go(lambda: tap("Modifica widget"), "Salva", "Aggiungi")
    # The choices scroll under the widget, in the lower half of the screen, and what is behind it is chosen at their end.
    # A finger beside them, where there is nothing to push or to slide.
    still = 0
    for _ in range(12):
        before = screen()
        touch("swipe", 40, 2100, 40, 1650, 1500)
        time.sleep(1)
        # Not at once: the first one that moves nothing may have been lost.
        still = still + 1 if screen() == before else 0
        if still == 2:
            break
    if not find(AUTO):
        raise Unseen(f"{AUTO} is not at the end of the choices of the editor. There: {words()}")
    if not find(AUTO_SAYS):
        raise Wrong(f"under what is behind {BIG_CLOCK} the editor does not say what {AUTO} means, but: {words()}")
    # The widget is drawn 24 dp inside the box that takes the touches, above the choices, which scroll under it.
    left, top, right, bottom = find("widget")
    room = dp(24)
    scene = left + room, top + room, right - room, bottom - room
    # A name of its own: the picture taken after this check, of the Home, has the name of the check.
    picture("widget-ground-editor")
    bare = edge_of(scene)
    if bare >= 0.02:
        raise Wrong(f"in its editor {BIG_CLOCK}, with glass only if needed, is drawn on a pane: its edge is {bare:.3f} sharp")
    # Glass of its own has a colour and a transparency to choose, which the glass that comes by itself has not.
    go(lambda: tap("Vetro", near=AUTO), "Trasparenza", fault=Wrong)
    if find(AUTO_SAYS):
        raise Wrong(f"with glass of its own the editor of {BIG_CLOCK} still says what {AUTO} means")
    if not until(lambda: edge_of(scene) >= 0.03, 15):
        raise Wrong(f"with glass of its own {BIG_CLOCK} is drawn on no pane in its editor: its edge is {edge_of(scene):.3f} sharp")
    own = edge_of(scene)
    go(lambda: tap(AUTO), AUTO_SAYS, fault=Wrong)
    if find("Trasparenza") or not until(lambda: edge_of(scene) < 0.02, 15):
        raise Wrong(f"back to {AUTO}, the editor of {BIG_CLOCK} draws it with an edge {edge_of(scene):.3f} sharp, and says: {words()}")
    go(lambda: tap("Salva"), "Cerca", fault=Wrong)
    if not until(lambda: ground(settings()) == "auto", 10):
        raise Wrong(f"saved from its editor, {BIG_CLOCK} has {ground(settings())} behind it and not glass only if needed")
    return f"in its editor its edge is {bare:.3f} sharp with {AUTO}, and {own:.3f} with glass of its own"


# The version that is published, and this one put over it as an update is.

# What the published version is given to keep: for each thing that is saved, another value than that of a new phone, which
# would not be in the file. It is written in its settings.json, as that version writes it when it is chosen on its
# screens: their words and their places are those of that version, and this script goes with this one. A choice that is
# new in this version can be added here at once: the published one does not know it and leaves it out, which the
# check says, and from the next Release on it counts. Its theme is far from the two of a new phone, and its wallpaper is
# the same picture in both versions: over one that was drawn again since, the Home could not look as it did.
CHOSEN = {
    "theme": "amber", "follow": True, "day": "amber", "night": "light",
    "tunings": {"amber": {"clear": 0.7, "frost": 0.3, "relief": 0.8, "accent": ACCENT}, "light": {"clear": 0.2}},
    "icons": "glass", "iconInk": "palette", "iconShape": "drop", "names": False, "tilt": False, "imported": [THEME],
    # The lock too: until the last check nothing here changes the Home with a finger, and that one unlocks it first.
    "lettering": "large", "dockNames": True, "collections": True, "iconSize": 1.2, "locked": True,
    # The dots of the notifications, from 0.8.0.
    "dots": "number",
    # Only the names of the photos are looked for, and there are no such files: the wallpaper of the theme that is on is
    # seen in place of the one behind every theme, and lies as that one would.
    "photos": {"light": "a-photo.webp"}, "photo": "one-for-all.webp",
    "lays": {
        "one-for-all.webp": {"x": 0.4, "y": 0.6, "zoom": 1.5, "blur": 0.2, "dark": 0.3},
        "amber": {"x": 0.7, "y": 0.2, "zoom": 2.5, "blur": 0.6, "dark": 0.1},
    },
    "faintRead": True,
}
# What is chosen on another phone, as many are: the light theme and a dark photo behind it, written as that version does
# when one is picked under that theme, and this one is really there (put_photos). All the rest is as it was the first day.
# No other Home looks as different after the update: what was a light sheet over the photo is a veil, or nothing.
DARK_PHOTO = {"theme": "light", "photos": {"light": "night.png"}}
# Of what is given, what must have been kept: without it there is nothing to find again after the update.
NEEDED = "theme", "tunings", "photos", "home"
# A widget of the user's own, with a name, by which it is found on the screen.
MADE = {"id": "a-made-one", "page": 1, "w": 2, "h": 2, "panel": "off", "widget": {
    "name": {"it": "Fatto a mano", "en": "Made by hand"},
    "parts": [{"kind": "text", "text": "Prova"}, {"kind": "ring", "y": 0.45, "h": 0.45, "colour": "accent"}],
}}
# Of the Home, what a version before 0.5.0 doesn't know and leaves out: its glass taken away from the menu of that widget.
NEWER = ("home.tiles.a-made-one.panel",)
WIDGETS = Path("app/src/main/assets/widgets")
# The measure of its Home, another than that of a new phone, with room for all that is put on it here; an empty page that
# is kept after the two it has; and the second as the one that the Home button opens. They are in the Home, which is
# needed: but a version that doesn't know them leaves them out like any choice it doesn't know, and its Home is whole.
MEASURE = {"cols": 5, "rows": 7, "dock": 5}
PAGES = {"kept": [2], "first": 1}


def lost(was, now, place=""):
    """What [was] has, and [now] has otherwise or has not: [where, and how]. What only [now] has does not count: a newer
    version saves more things."""
    if isinstance(was, list) and isinstance(now, list) and all(isinstance(one, dict) and "id" in one for one in was + now):
        # Tiles, or themes: one that is gone is told by itself.
        was, now = ({one["id"]: one for one in some} for some in (was, now))
    if isinstance(was, dict) and isinstance(now, dict):
        return [one for key, value in was.items() for one in lost(value, now.get(key), f"{place}.{key}" if place else key)]
    if isinstance(was, list) and isinstance(now, list) and len(was) == len(now):
        return [one for at, value in enumerate(was) for one in lost(value, now[at], f"{place}[{at}]")]
    numbers = all(isinstance(one, (int, float)) and not isinstance(one, bool) for one in (was, now))
    if was == now or numbers and abs(was - now) < 0.0001:
        return []
    short = lambda value: "nothing" if value is None else json.dumps(value, ensure_ascii=False)[:120]
    return [f"{place} was {short(was)} and is {short(now)}"]


def version():
    return ", ".join(re.findall(r"version(?:Name|Code)=\S+", adb("shell", "dumpsys", "package", APP))[:2])


def stamp():
    """Another one each time settings.json is written."""
    return adb("shell", "stat", "-c", "%i-%y", SETTINGS).strip()


def saves_again():
    """The Home is left for another app, which is when myGlass writes all it has, and come back to. False if it did not
    write."""
    last = stamp()
    adb("shell", "am", "start", "-W", "-a", "android.settings.SETTINGS")
    wrote = until(lambda: stamp() not in ("", last), 20)
    touch("keyevent", "KEYCODE_HOME")
    return until(lambda: front() == APP, 20) and wrote


# What follows is for any version: nothing that is written on its screens, but the names of the widgets, which are saved
# with them, and what uiautomator says of the Home. It works the same on both, or what it finds could not be compared.

def things():
    """What has a name on the Home, which are its tiles and the apps of its dock: [(the name, its box)]. The number of
    the page has one too, and is left out. With no idle moment uiautomator finds nothing, and is asked again."""
    for _ in range(4):
        boxes = ((node["content-desc"], list(map(int, re.findall(r"\d+", node.get("bounds", ""))))) for node in ui.dump()
                 if node.get("package") == APP and node.get("content-desc"))
        found = [(name, box) for name, box in boxes if len(box) == 4 and box[0] < box[2] and not re.fullmatch(r"\d+/\d+", name)]
        if found:
            return found
    raise Unseen(f"nothing on the Home has a name. On the screen: {words()}")


def missing(was, now):
    """The names of the [things] that are not where they were, within a third of a cell."""
    now, gone = list(now), []
    for name, box in was:
        near = lambda other: all(abs(a - b) < 80 for a, b in zip(centre(box), centre(other)))
        found = next((one for one in now if one[0] == name and near(one[1])), None)
        now.remove(found) if found else gone.append(name)
    return gone


def names(saved, page):
    """The widgets of a page of the Home that have a name, by the one they have in Italian."""
    tiles = [tile for tile in saved["home"]["tiles"] if tile.get("page", 0) == page]
    named = [(tile.get("widget") or {}).get("name") for tile in tiles]
    return {name.get("it") or name.get("en") for name in named if name}


def to_page(saved, page):
    """Brings a page of the Home on the screen, from the one that the Home button opens: the first, or in a version that
    has that choice the one that was chosen. Which one is there is known by its widgets. A swipe turns to the next one, or
    to the one before, over the dock and under the tiles, where it holds nothing."""
    pages = {one: names(saved, one) for one in {tile.get("page", 0) for tile in saved["home"]["tiles"]}}
    others = set().union(*(some for one, some in pages.items() if one != page)) - pages[page]
    shown = lambda: next((one for one, some in sorted(pages.items()) if some and all(map(find, some))), None)
    for _ in range(3):
        touch("keyevent", "KEYCODE_HOME")
        on_screen(lambda: shown() is not None, 20)
        opens = shown() or 0
        for _ in range(abs(page - opens)):
            boxes = [box for _, box in things()]
            low = max((centre(box)[1] for box in boxes), default=2230)
            y = min((box[1] for box in boxes if low - centre(box)[1] < 60), default=2112) - 80
            touch("swipe", *((960, y, 120, y) if page > opens else (120, y, 960, y)), 1500)
            time.sleep(2)
        if on_screen(lambda: all(map(find, pages[page])) and not any(map(find, others)), 10):
            return True
    return False


def all_otherwise(left):
    """On the Home that is [left] everything is chosen otherwise than on a new phone. The last widget and the last app of the
    first Home are on a second page, with a widget of the user's own, and the dock is in another order."""
    left.update(CHOSEN)
    tiles = left["home"]["tiles"]
    widget = next((tile for tile in reversed(tiles) if (tile.get("widget") or {}).get("name")), None)
    icon = next((tile for tile in reversed(tiles) if tile.get("app")), None)
    if not widget or not icon or len(names(left, 0)) < 2:
        raise Unseen(f"its first Home has not two widgets with a name and an app: {tiles}")
    widget["page"] = icon["page"] = 1
    tiles.append(MADE)
    left["home"]["dock"].reverse()
    left["home"]["shape"] = MEASURE
    left["home"].update(PAGES)


def a_dark_photo(left):
    """The Home that is [left] is as it was the first day, but for the photo behind it, and for a second page, with a widget
    of the user's own: on glass, which is what such a widget has when nobody chose anything else."""
    put_photos()
    left.update(DARK_PHOTO)
    left["home"]["tiles"].append({key: value for key, value in MADE.items() if key != "panel"})


def published_used(group="published", choose=all_otherwise, wallpaper=True):
    """Gets the group ready: the published version, installed on a new phone and used, as [choose] says. Whatever goes wrong
    here says nothing about this version: then there is nothing to begin from. What it leaves beside the checks begins with
    the name of the [group]."""
    published.update(group=group)
    beside = PUBLISHED.with_suffix(".txt")
    name = beside.read_text().strip() if beside.exists() else "the workflow brought none"
    if not PUBLISHED.exists():
        raise NoStart(f"There is no published version to begin from: {name}")
    why = None
    try:
        left = use_published(name, choose)
        if wallpaper:
            published_behind(name)
        leave_published(name, left)
    except (Wrong, Unseen) as error:
        why = str(error)
    # Asked here, in a file of its own: a crash of that version is not one of this.
    why = "; ".join(filter(None, (why, health(f"{group}-crash.txt"))))
    if why:
        raise NoStart(f"The published version, {name}, could not be got ready: {why}")


def published_over_a_photo():
    """The same with a dark photo behind the light theme. The wallpaper of that phone is not myGlass's: the other group is
    for that."""
    published_used("published-photo", a_dark_photo, wallpaper=False)


def published_folder(left):
    """The last two apps of the first page of the Home that is [left], in a folder on the second, if that version has
    them."""
    tiles = left["home"]["tiles"]
    two = [tile for tile in tiles if tile.get("app") and not tile.get("page")][-2:]
    folder = {"id": "a-folder", "page": 1, "col": 3, "folder": {"apps": [tile["app"] for tile in two], "name": "Insieme"}}
    tiles[:] = [tile for tile in tiles if tile not in two] + [folder]
    start_with(left)
    saved = lambda: next((one for one in settings()["home"]["tiles"] if one["id"] == folder["id"]), None)
    if not saves_again() or lost(folder, saved()):
        raise Unseen(f"it saves one as {saved()}")


def published_guest(left):
    """A widget of another app on the second page of the Home that is [left], if that version has them: one of the
    emulator's clock, by the short way of a_guest. Its tile waits for it, and is touched at its place, which is known by
    that of MADE: what is written on it may change."""
    kept()
    offers = provides(CLOCK[1])
    if not offers:
        raise Unseen(f"Android says that {CLOCK[1]} offers no widget on this emulator")
    provider = next((one for one in offers if "digital" in one.lower()), offers[0]) + "#0"
    tile = {"id": "a-guest", "page": 1, "row": 4, "w": 3, "h": 2, "guest": {"provider": provider}}
    left["home"]["tiles"].append(tile)
    start_with(left)
    saved = lambda: next((one for one in settings()["home"]["tiles"] if one["id"] == tile["id"]), None)
    if not saves_again() or lost(tile, saved()):
        raise Unseen(f"it saves one as {saved()}")
    if not to_page(left, 1):
        raise Unseen(f"the page with its tile did not come. On the screen: {words()}")
    box = next((box for name, box in things() if name in MADE["widget"]["name"].values()), None)
    if not box:
        raise Unseen(f"{MADE['widget']['name']['it']} is not on its page")
    # From two cells by two in the corner of the page to three by two at its bottom.
    at = box[0] + (box[2] - box[0]) * 3 // 4, box[1] + (box[3] - box[1]) * 5 // 2
    puts(lambda: touch("swipe", *at, *at, 60), lambda _: saved()["guest"].get("id"), "the widget of another app")
    published["guest"] = kept()


def use_published(name, choose):
    """Installs it, has all chosen on it that [choose] writes, and adds a folder and a widget of another app. Gives the
    settings that it was left with."""
    published.update(version=f"{name} ({prepare(str(PUBLISHED))})", notes=[])
    launch()

    def saved():
        try:
            return settings()
        except Wrong:
            return {}

    if not until(lambda: saved().get("home", {}).get("tiles"), 60) or not on_screen(screen, 30):
        raise Unseen(f"it saved no first Home: {saved()}")
    # What opens by itself the first time is closed with a key: its button is one of the things that may change.
    closes = lambda: until(lambda: not saved().get("welcome"), 10)
    if not any(touch("keyevent", key) or closes() for key in ("KEYCODE_BACK", "KEYCODE_HOME") * 2):
        published["notes"].append(f"what {name} opens the first time was closed in its settings, and not with a key")

    left = settings()
    left.pop("welcome", None)
    choose(left)
    start_with(left)
    # On its first page, or on the second where that version opens the one that was chosen.
    if not on_screen(lambda: any(all(map(find, names(left, page))) for page in (0, 1)), 30):
        raise Unseen(f"its Home did not come back with what was chosen. On the screen: {words()}")
    # What is compared after the update is what this version writes by itself.
    if not saves_again():
        raise Unseen("it did not write its settings when the Home was left")
    unknown = lost(left, settings())
    if any(one.startswith(NEEDED) and not one.startswith((*NEWER, "home.shape ", *(f"home.{key} " for key in PAGES))) for one in unknown):
        raise Unseen(f"it saves its settings in another way than CHOSEN and MADE are written in this script: {'; '.join(unknown)}")
    if unknown:
        published["notes"].append(f"{name} did not keep, of what it was given: {'; '.join(unknown)}")
    for add, what in (published_folder, "a folder"), (published_guest, "a widget of another app"):
        without = json.dumps(left)
        try:
            add(left)
        except (Wrong, Unseen) as error:
            published["notes"].append(f"{name} was left without {what}: {error}")
            left = json.loads(without)
            start_with(left)
    return left


def published_behind(name):
    """Its wallpaper, on both screens. After the restarts: Android takes it away from an app that is stopped by force."""
    try:
        service = re.search(rf"{re.escape(APP)}/[\w.]+", adb("shell", "cmd package query-services --brief -a android.service.wallpaper.WallpaperService"))
        if not service:
            raise Unseen("Android finds no wallpaper in it")
        old = palette()
        set_wallpaper(lambda: adb("shell", "am", "start", "-W", "-a", "android.service.wallpaper.CHANGE_LIVE_WALLPAPER", "--ecn",
                                  "android.service.wallpaper.extra.LIVE_WALLPAPER_COMPONENT", service[0]), "published-before")
        accent = "ff" + ACCENT[1:].lower()
        if not until(lambda: system_ui()[0] == accent, 40):
            screen_off(lambda: system_ui()[0] == accent)
        # System UI says the colour as soon as it begins to build from it: the palette comes a moment later.
        until(lambda: palette() != old, 20)
        published.update(seed=system_ui()[0], palette=palette())
    except Unseen as unseen:
        published["no wallpaper"] = f"the wallpaper of {name} was not set: {unseen}"
    quick_settings("published-before-quick")


def leave_published(name, left):
    """The Home as it is left: what each of its pages has and how it looks, and all that is saved. After a new wallpaper
    Android has made it anew, for the colours."""
    published["pages"] = {}
    for page in (0, 1):
        if to_page(left, page):
            picture(f"{published['group']}-before-{page + 1}")
            published["pages"][page] = things(), colours()
        else:
            published["notes"].append(f"the page {page + 1} of the Home of {name} was not seen: on the screen there was {words()}")
    if not saves_again():
        raise Unseen("it did not write its settings when the Home was left again")
    published.update(settings=settings(), since=clock(), told=len(told()))
    (OUT / f"{published['group']}-settings-before.json").write_text(json.dumps(published["settings"], indent=1, ensure_ascii=False))


def redrawn(theme):
    """Whether the wallpaper of a built-in theme is another picture in this version than in the published one."""
    name = "assets/wallpapers/" + json.loads(Path(f"app/src/main/assets/themes/{theme}.json").read_text())["wallpaper"]
    with zipfile.ZipFile(PUBLISHED) as apk:
        return name not in apk.namelist() or apk.read(name) != (Path("app/src/main") / name).read_bytes()


def same_colours(page, looked):
    """The page of the Home that is on the screen has the colours that it [looked] in before the update: those of the same
    theme."""
    far = apart(colours(), looked)
    if far > 30:
        why = f"after the update the page {page + 1} of the Home has other colours than with the published version: {far:.0f} apart"
        if redrawn(CHOSEN["theme"]):
            raise Unseen(f"{why}. But the wallpaper of {CHOSEN['theme']} was drawn again since: CHOSEN needs a theme whose wallpaper was not")
        raise Wrong(why)
    return (f"looks {far:.1f} apart"
            + (f", which is worth a look: published-before-{page + 1}.png and published-after-{page + 1}.png" if far > 10 else ""))


# How much lighter than the photo beside it a thing on that Home may be, from 0 for black to 1 for white. The light sheets of
# 0.4.0 are 0.44 to 0.68 lighter; with what is written on it in white, a widget on a veil or on nothing is 0.08 at most.
LIGHTER = 0.25


def no_light_sheet(page, looked):
    """The page of the Home that is on the screen is over the photo that was there before the update, laid as it was, and
    nothing on it is a light sheet: neither the dock, looked at between its first two icons, nor the search, over its word,
    nor what is as wide as a widget, nor a folder, under its two small icons."""
    # Down the left edge of the screen there is only the photo: of those points, the first of each row.
    row = 3 * len(range(20, 1080, 40))
    bare = lambda points: [points[at + i] for at in range(0, len(points), row) for i in range(3)]
    far = apart(bare(colours()), bare(looked))
    if far > 3:
        raise Wrong(f"after the update the photo is not the one that was behind the page {page + 1} of the Home, or not as it was: {far:.1f} apart")
    icons = [centre(box) for box in docked()[:2]]
    if len(icons) < 2:
        raise Unseen(f"the dock doesn't have two icons, but: {words()}")
    (middle, high), (word, y) = ((icons[0][0] + icons[1][0]) // 2, icons[0][1]), centre(find("Cerca"))
    on_it = {"the dock": (middle - 28, high - 40, middle + 28, high + 40), "the search": (word - 40, y - 36, word + 40, y - 20)}
    for name, box in things():
        if box[2] - box[0] > 400:
            on_it[name] = box
        elif name == said("Insieme", 2):
            x, y = icon_in(box)
            on_it[name] = x - 40, y + 10, x + 40, y + 50
    found = lights(*on_it.values(), *((2, box[1], 18, box[3]) for box in on_it.values()))
    each = list(zip(on_it, found, found[len(on_it):]))
    say = ", ".join(f"{name} {light:.2f} on {photo:.2f}" for name, light, photo in each)
    if any(light - photo > LIGHTER for _, light, photo in each):
        raise Wrong(f"after the update there is a light sheet over the dark photo, on the page {page + 1} of the Home. How light each thing is, and the photo beside it: {say}")
    return f"is over the same photo ({far:.1f} apart), with no light sheet: {say}"


def published_home(alike=same_colours):
    """This version is put over the published one, and opened both ways there are: with the Home button, and from the
    icon, as the installer does. Each time there is the Home, with none of what opens the first time, and on both of
    its pages the same things in the same places; how they look is for [alike] to say."""
    try:
        restart(install)
    except Wrong as wrong:
        if "VERSION_DOWNGRADE" in str(wrong):
            raise NoStart(f"The published version, {published['version']}, is newer than this one, and Android puts no older one over it")
        raise
    now, found = version(), []
    home(fault=Wrong)
    closed("After the update")
    for page in sorted({tile.get("page", 0) for tile in published["settings"]["home"]["tiles"]}):
        if not to_page(published["settings"], page):
            raise Wrong(f"after the update the page {page + 1} of the Home did not come, with {', '.join(names(published['settings'], page))}. On the screen: {words()}")
        picture(f"{published['group']}-after-{page + 1}")
        if page not in published["pages"]:
            continue
        was, looked = published["pages"][page]
        gone = missing(was, things())
        if gone:
            raise Wrong(f"after the update the page {page + 1} of the Home has not {', '.join(gone)} where the published version had it. On the screen: {words()}")
        found.append(f"page {page + 1} has its {len(was)} things where they were and {alike(page, looked)}")
    if published.get("guest"):
        # Its page is the last one, still on the screen.
        if not until(lambda: views(package=CLOCK[1]), 40):
            raise Wrong(f"after the update nothing of {CLOCK[1]} is drawn in the tile of its widget. On the screen: {words()}")
        if kept() != published["guest"]:
            raise Wrong(f"Android kept for myGlass the widgets {published['guest']}, and after the update {kept()}")
        found.append("the widget of another app shows what it did")
    launch()
    closed("After the update, opened from the icon")
    return "; ".join([f"From {published['version']} to {now}", *found, *published["notes"]])


def renewed(tiles):
    """The tiles that have a ready-made widget as it was published, never changed: {the id of the tile: (the name of its
    file, the widget in that file now)}. This version puts the one of now in its place (`renewed` in widget/Stock.kt),
    if its one switch says so. A copy on a Home has not what is as the app would have it anyway: all that it has is in its
    file, with the same parts."""
    like = lambda copy, file: copy.get("name") == file.get("name") and len(copy.get("parts", [])) == len(file.get("parts", [])) and not lost(copy, file)
    before = {file.name: json.loads(file.read_text()) for file in sorted((WIDGETS / "before").glob("*.json"))}
    found = {}
    for tile in tiles:
        name = next((name for name, old in before.items() if tile.get("widget") and like(tile["widget"], old)), None)
        if name:
            found[tile["id"]] = name, json.loads((WIDGETS / name).read_text())
    return found


def stock_as_saved(widget):
    """A ready-made widget as a Home saves it: without what it would be anyway, which widget/WidgetSpec.kt says."""
    source = Path("app/src/main/java/io/github/sirionero/myglass/widget/WidgetSpec.kt").read_text()

    def said(thing, kind):
        fields = re.search(rf"data class {kind}\((.*?)\n\)", source, re.S)[1]
        unsaid = dict(re.findall(r'val (\w+): .+? = (?:[A-Z]\w+\.)?"?([\w.]*?)f?"?,', fields))
        same = lambda value, other: value == float(other) if re.fullmatch(r"[\d.]+", other) else str(value).lower() == other.lower()
        return {key: value for key, value in thing.items() if key not in unsaid or not same(value, unsaid[key])}
    return {**widget, "base": said(widget.get("base", {}), "Base"), "parts": [said(part, "Part") for part in widget["parts"]]}


def published_settings():
    """What the published version had saved is there with the same values once this one has written it again, and nothing
    was left out on the way, or put aside as something that can't be read. But the ready-made widgets that nobody changed:
    those are now what their files are in this version, each where it was. One made by hand is as it was."""
    if not saves_again():
        raise Unseen("this version did not write its settings when the Home was left")
    now = settings()
    (OUT / f"{published['group']}-settings-after.json").write_text(json.dumps(now, indent=1, ensure_ascii=False))
    was = json.loads(json.dumps(published["settings"]))
    switch = re.search(r"const val RENEWS = (true|false)", Path("app/src/main/java/io/github/sirionero/myglass/widget/Stock.kt").read_text())
    if not switch:
        raise Unseen("widget/Stock.kt no longer says whether the ready-made widgets of a Home become those of now")
    stock = renewed(was["home"]["tiles"]) if switch[1] == "true" else {}
    if MADE["id"] in stock:
        raise Unseen(f"the widget made by hand is taken for the ready-made {stock[MADE['id']][0]}")
    faults, become = [], []
    for tile in was["home"]["tiles"]:
        if tile["id"] in stock:
            name, file = stock[tile["id"]]
            after = next((one.get("widget") for one in now.get("home", {}).get("tiles", []) if one.get("id") == tile["id"]), None)
            if not after or lost(after, file) or lost({key: stock_as_saved(file)[key] for key in ("name", "base", "parts")}, after):
                faults.append(f"the tile {tile['id']} had {name} as it was published, and has not the one of now: {json.dumps(after, ensure_ascii=False)[:300]}")
            # Where it is, its cells and its pane are compared below, with all the rest.
            del tile["widget"]
            become.append(name)
    faults += lost(was, now)
    aside = [file for file in adb("shell", "ls", SETTINGS.rpartition("/")[0]).split() if "unreadable" in file]
    if aside:
        faults.append(f"there is {', '.join(aside)}, where what can't be read is put aside")
    said = re.findall(r"myGlass *: (.*can't be .*)", written(published["since"], "myGlass"))
    if said:
        faults.append(f"it wrote in the log: {'; '.join(said)}")
    home()
    if faults:
        raise Wrong(f"{len(faults)} things are not as {published['version']} had saved them: {'; '.join(faults)[:1500]}")
    more = sorted(set(now) - set(published["settings"]))
    return (f"{', '.join(sorted(published['settings']))}: as they were" + (f". New: {', '.join(more)}" if more else "")
            + (f". The ready-made widgets that nobody had changed are those of now ({', '.join(sorted(become))}), each where it was; the one made by hand is as it was" if become else ""))


def published_wallpaper():
    """The wallpaper is still myGlass's on both screens. This version gives Android its colours anew, which can be
    others after the first, and the palette of the phone is still built from the same one, also once the screen went off,
    which is when Android 15 takes them."""
    if "no wallpaper" in published:
        raise Unseen(published["no wallpaper"])
    if not until(lambda: is_wallpaper("published-after-wallpaper.txt"), 15):
        raise Wrong("after the update the wallpaper is not myGlass's any more on both screens: see published-after-wallpaper.txt")
    first = "ff" + ACCENT[1:].lower()
    wanted = given(first, *of_theme(CHOSEN["theme"]))
    since = lambda: [colours for colours, _ in told()[published["told"]:]]
    until(lambda: wanted in since(), 20)
    screen_off(lambda: system_ui()[1] == wanted)
    seed, has, lines = system_ui()
    said = "; ".join(map(" ".join, since())) or "nothing"
    (OUT / "published-colours.txt").write_text(
        f"With {published['version']} the palette was built from {published['seed']}, and system_accent1_500 was {published['palette']}\n"
        f"Since the update Android got from the wallpaper: {said}\nSystem UI: {'; '.join(lines)}\nsystem_accent1_500: {palette()}\n")
    quick_settings("published-after-quick")
    if any(colours[0] != first for colours in since()):
        raise Wrong(f"since the update Android got {said} from the wallpaper, and the accent chosen by hand is {first}")
    if published["seed"] != first:
        raise Unseen(f"with the published version Android built the palette from {published['seed']}, and not from the accent chosen by hand, {first}")
    if (seed, palette()) != (published["seed"], published["palette"]):
        raise Wrong(f"the palette of the phone was built from {published['seed']} ({published['palette']}), and after the update from {seed} ({palette()})")
    if has != wanted:
        raise Wrong(f"after the update Android has {' '.join(has or ['nothing'])} from the wallpaper, and not {' '.join(wanted)}")
    return f"Android has {' '.join(has)}, and builds from {seed} as before"


def published_new():
    """Something that this version opens for the first time on that phone: the page of the widgets, on those of the
    other apps. It is left open, for the picture. A Home that the published version left locked is still locked after
    the update, and is unlocked first, from its own menu: the page of the widgets is reached by changing the Home."""
    was = settings().get("locked")
    if was:
        home()
        unlock()
    to_offers()
    return "the Home was still locked, and its menu unlocked it" if was else None


def photo_used():
    """With what came from the published version each place opens, one after the other, with a picture of it: the list of
    the apps, what the search finds, the menu of an app, a folder, the menu of the widget of another app, and Aspetto from
    the Home that is being changed. Each is left as on a phone that has no buttons: a finger from the side of the screen
    inwards is Back. That myGlass is the same process all along is looked at after every check (health)."""
    if adb("shell", "settings get secure navigation_mode").strip() != "2":
        raise Unseen("this emulator is not navigated by gestures")
    saved, again, looked = settings(), [], []
    # The folder is open when an app of it is on the screen. Its name is there while it is closed too, under it.
    inside, package = "Search", "com.android.quicksearchbox"
    if package not in packages(folders(saved).get("a-folder", {})) or not guest_tile(saved, "a-guest"):
        raise Unseen(f"on the Home there is not the folder with {inside} in it, or not the widget of another app: photo-home says what the published version was left without")

    def leaves(name, opens, only_there="", back_to="Cerca"):
        """[opens] it, takes its picture, and goes Back: to where there is [back_to], and not what is written [only_there].
        A slow emulator loses the gesture as it loses touches: then it is all done once more from the Home, and said. Not
        the gesture by itself, or a place that wants two of them would pass."""
        for _ in range(2):
            opens()
            picture(f"published-photo-{name}")
            carry((5, 1200), (500, 1200), held=0)
            if on_screen(lambda: find(back_to) and not find(only_there)):
                return
            there = words()
            again.append(name)
            home(fault=Wrong)
        raise Wrong(f"twice a finger from the side inwards did not go back to {back_to} from what is in published-photo-{name}.png. On the screen there was: {there}")

    def second():
        if not to_page(saved, 1):
            raise Unseen(f"the second page of the Home, which photo-home has seen, did not come. On the screen: {words()}")

    def folder():
        second()
        open_folder("Insieme", 2, inside)

    def widget():
        # Nothing else on that page is as wide.
        held(second, lambda: centre(max((box for _, box in things()), key=lambda box: box[2] - box[0])))

    def aspetto():
        home()
        look()

    def search():
        """What it finds is over the dark photo too: neither its field nor the pane under it is a light sheet. Each is looked
        at where nothing is written on it, and beside it there is the photo, darker by the veil that the search has there."""
        look_for("cal", CALENDAR[0])
        (x, y), title = centre(find("cal")), next(filter(None, map(find, ("Dentro le app", "Impostazioni di Android", "Da scaricare", on_web("cal")))), None)
        if not title:
            raise Unseen(f"cal found nothing that goes on the pane. On the screen: {words()}")
        # Between the name of a group and that of the store, at the end of the same line; and after the words of the web.
        on_it = {"the field": (x, y - 12, x + 160, y + 12), "what is found": (680, title[1], 790, title[3])}
        found = lights(*on_it.values(), *((2, box[1], 18, box[3]) for box in on_it.values()))
        each = list(zip(on_it, found, found[len(on_it):]))
        looked[:] = [f"{name} {light:.2f} on {photo:.2f}" for name, light, photo in each]
        if any(light - photo > LIGHTER for _, light, photo in each):
            picture("published-photo-found")
            raise Wrong(f"after the update there is a light sheet over the dark photo, in the search. How light each thing is, and the photo beside it: {', '.join(looked)}")

    # Under the list, and under a folder, a screen reader doesn't find the search of the Home.
    leaves("list", app_list)
    leaves("found", search)
    leaves("menu", lambda: held_menu(PHONE_SETTINGS[0], "Modifica Home"), "Modifica Home")
    leaves("folder", folder)
    leaves("guest-menu", widget, "Modifica Home")
    leaves("look", aspetto, "Chiudi", "Fine")
    leaves("edit", edit, "Fine")
    lost = f". The gesture was lost once from: {', '.join(again)}" if again else ""
    return f"No light sheet in the search: {', '.join(looked)}{lost}"


# The search, from its button on the Home; its field in the list of the apps is for focus_list. What it remembers beside
# settings.json: where it looks, and how much each app is opened.
LOOKS = f"/data/user/0/{APP}/files/search.json"
COUNTED = f"/data/user/0/{APP}/no_backup/opened.json"
# What is there to be found: somebody in the address book, a text with something to read in it, a picture.
PEOPLE = "content://com.android.contacts"
PERSON, NUMBER = "Calogero Prova", "055 123456"
TEXT, INSIDE, PHOTO_FILE = "Calcolo bolletta.txt", "Acqua e luce di gennaio", "Calendario scuola.png"


def on_web(typed):
    """The row that looks for these words on the web: there is one. Its title is over it only where it is not the first."""
    return f"Cerca “{typed}” sul web"


# What no app, no page and no file is called: only the web can have it.
NOTHING = "qwz"
ON_WEB = on_web(NOTHING)
MOST_OPENED = "Più usate"
# The row at the end of what is found, that turns the files on, and what it says once somebody has chosen about the music.
MORE_FILES, FILES_TOO = "Cerca anche tra file e musica", "Cerca anche nei file"
# The signs at the end of the field: what takes away all that is written, there when something is, and the page that says
# where to look.
CLEAR, OPTIONS = "Cancella", "Impostazioni della ricerca"


def type_in(text):
    """A letter for each command: all those of one command have the time of the first, and as the emulator takes some
    two seconds for each, Android throws away the last ones, which are more than ten seconds old."""
    global seen
    seen = None
    adb("shell", "; ".join(f"input text {shlex.quote(letter.replace(' ', '%s'))}" for letter in text))


def writing():
    """The keyboard is there: Android says it of itself, with no need of a screen at rest."""
    return "mInputShown=true" in adb("shell", "dumpsys", "input_method")


def begin_to_scroll(field):
    """What a person does to look at what was found: the finger moves the list a little, and the keyboard goes, with the
    caret. That one blinks twice a second, and with much glass on the screen the emulator takes longer than that to
    draw it again: uiautomator would never find it at rest. The finger begins under the [field], where nothing can be
    held by mistake."""
    y = centre(field)[1] + 40 * int(re.findall(r"\d+", adb("shell", "wm", "density"))[-1]) // 160
    for _ in range(3):
        touch("swipe", 540, y, 540, y - 50, 800)
        if until(lambda: not writing(), 6):
            break


def look_for(typed, *texts, within=20, read=True):
    """The search, from its button on the Home, with these words typed in its field; and what must be found."""
    home()
    go(lambda: find("Cerca") and tap("Cerca"), FIELD)
    found_for(typed, *texts, within=within, read=read)


def found_for(typed, *texts, within=20, read=True):
    """These words typed in the field of the search, which has nothing in it; and what must be found. Not to [read] is for
    what still needs the keyboard."""
    field = find(FIELD)
    for again in (False, True):
        if again:
            touch("swipe", *centre(field) * 2, 60)
            time.sleep(3)
        type_in(typed)
        if read:
            begin_to_scroll(field)
        if on_screen(lambda: not find(FIELD), 12):
            break
    if not wait(typed, within=12):
        raise Unseen(f"in the field there is not {typed}. On the screen: {words()}")
    if not wait(*texts, within=within):
        raise Wrong(f"{typed} did not find {' and '.join(text for text in texts if not find(text))}. On the screen: {words()}")


def on(label):
    """A touch on this text, if it is there: when the touch before only seemed lost, it is not there any more."""
    return lambda: find(label) and touch("swipe", *centre(find(label)) * 2, 60)


def where_to_look(fault=Wrong):
    """The page that says where to look, from the sign at the end of the field. That is there as long as nothing is written:
    what is goes first, with the sign that is in its place then."""
    if find(CLEAR):
        go(on(CLEAR), FIELD, OPTIONS, fault=fault)
    go(on(OPTIONS), "Cosa trova", fault=fault)


def back_to_search():
    """That page closed: under it there is the search, with nothing written."""
    go(lambda: find("Chiudi") and tap("Chiudi"), FIELD, fault=Wrong)


def who_opens(*ask):
    """The package that Android would open for this."""
    said = adb("shell", "cmd", "package", "resolve-activity", "--brief", *ask)
    found = re.search(r"^([\w.]+)/", said, re.M)
    if not found or found[1] == "android":
        raise Unseen(f"no app of this emulator opens {' '.join(ask)}")
    return found[1]


def browser():
    return who_opens("-a", "android.intent.action.VIEW", "-c", "android.intent.category.BROWSABLE", "-d", "https://example.org")


def search_typo():
    """An app found with a wrong letter, and opened with Go on the keyboard. It was opened: it is counted."""
    look_for("caled", CALENDAR[0], read=False)
    picture("search-typo-found")
    opens("With Go on the keyboard", "search-typo-open", lambda: touch("keyevent", "KEYCODE_ENTER"), CALENDAR[1])
    if not until(lambda: f"{CALENDAR[1]}/" in adb("shell", "cat", COUNTED), 10):
        raise Wrong(f"the calendar was opened, and is not counted: {adb('shell', 'cat', COUNTED)[:200]}")


def search_page():
    """A page of Android's settings, by a word that is not in its name."""
    look_for("audio", "Impostazioni di Android", "Suoni e vibrazione")
    picture("search-page-found")
    opens("In the results", "search-page-open", on("Suoni e vibrazione"), "com.android.settings")


def search_sum():
    """The result of a sum, that a touch copies: it is then pasted in the field, after what is written there."""
    look_for("12*3", "Risultato", "36")
    picture("search-sum-found")
    for _ in range(2):
        tap("36")
        time.sleep(2)
        field = find("12*3")
        if not field:
            continue
        # The caret comes back with this touch, and with the caret the screen can't be read.
        touch("swipe", *centre(field) * 2, 60)
        time.sleep(3)
        touch("keyevent", "KEYCODE_MOVE_END")
        touch("keyevent", "KEYCODE_PASTE")
        begin_to_scroll(field)
        if wait("12*336", within=10):
            return
    raise Wrong(f"36 was touched, and what is pasted after it is not 36. On the screen: {words()}")


def search_web():
    """What nothing on the phone is called is looked for on the web. The browser of this emulator takes no words from other
    apps, and no search engine is written: the row says to choose one, and a touch opens the page of the search on its field,
    with the keyboard. Done on the keyboard sends that away, and the page says why the row has nowhere to look."""
    if browser() in takes_words():
        raise Unseen(f"the browser of this emulator, {browser()}, takes the words of other apps: the row would not ask for a search engine")
    look_for(NOTHING, ON_WEB, PICK_ENGINE)
    picture("search-web-found")
    to_the_engine("In the results", "search-web-engine-keyboard")
    picture("search-web-engine")
    if not starting(ENGINE_NONE):
        raise Wrong(f"with nothing written, the page does not say that the row has nowhere to look. On the screen: {words()}")
    return f"{PICK_ENGINE}, and the page of the search on its field"


# The search engine written by hand on the page of the search, where the row of the web looks when the browser takes no words:
# what the row says without one, the field, and what the page says under it. One of nobody, so that nothing is asked of a real
# one: what it gives is not looked at, only that the browser was asked for it.
PICK_ENGINE, ENGINE = "Scegli un motore di ricerca", "Motore di ricerca"
ENGINE_NONE, ENGINE_NOW = "Vuoto, “Cerca sul web” non sa dove cercare", "“Cerca sul web” apre "
ENGINE_WRITTEN = "https://example.org/?q=%s"


def takes_words():
    """The apps that take words from other apps to look for them on the web."""
    said = adb("shell", "cmd", "package", "query-activities", "--brief", "-a", "android.intent.action.WEB_SEARCH")
    return {found[1] for found in re.finditer(r"^\s*([\w.]+)/", said, re.M)}


def chosen():
    """What the search remembers, as it is saved: only what was changed."""
    try:
        return json.loads(adb("shell", "cat", LOOKS))
    except ValueError:
        return {}


def starting(text):
    """What on the screen begins with these words."""
    return next((box for names, box in screen() if len(box) == 4 and any(name.startswith(text) for name in names)), None)


def to_the_engine(where, name, typed=""):
    """A touch on the row of the web that opens the page of the search on the field of the search engine: it has the keyboard,
    and with its caret the screen can't be read. What is [typed] goes in it; the picture [name] is taken then, with the
    keyboard, and Done on the keyboard sends both away."""
    for _ in range(3):
        if find(ON_WEB):
            touch("swipe", *centre(find(ON_WEB)) * 2, 60)
        if until(writing, 10):
            break
    else:
        raise Wrong(f"{where}, a touch on the row of the web did not open a field with the keyboard. In front: {front()}. On the screen: {words()}")
    if typed:
        type_in(typed)
    picture(name)
    done_writing()
    if not wait(ENGINE, within=15):
        raise Wrong(f"{where}, the row of the web did not open the page of the search on its search engine. On the screen: {words()}")


def done_writing():
    """Done on the keyboard of the field of the search engine: the field lets go, with its caret, and the keyboard goes."""
    for _ in range(2):
        touch("keyevent", "KEYCODE_ENTER")
        if until(lambda: not writing(), 8):
            return
    raise Wrong(f"Done on the keyboard did not send it away from the field of the search engine. On the screen: {words()}")


# The results of the web, which a touch on their row asks Wikipedia for: the one thing for which myGlass uses the network. The
# row is called so for who has the screen read; in sight it says what it would send, and to whom.
FROM_WEB, FROM_WEB_SAYS, WEB_FILL = "Mostra risultati dal web: manda il testo a Wikipedia", "Dal web", "Scrivi nel campo"
WEB_SILENT, WEB_NO_WAY, WEB_NOTHING = "Il web non risponde", "Il telefono non arriva a internet", "Niente dal web per"
# Words for which Wikipedia in Italian has a page with a picture, and the phone has nothing.
MOUNTAIN = "Monte Bianco"
# What the results offer at their end, under the block: rows that are not of the web.
OFFERED = ("Cerca anche nei contatti", "Cerca anche tra file e musica", "Cerca anche nei file", "Cerca anche negli SMS",
           "Cerca anche tra le notifiche", "Cerca anche in casa")
# The map of the apps that dumpsys netstats prints: the line over its rows, and the one it has in their place when it has none.
UID_STATS, NO_UID_STATS = "uid rxBytes rxPackets txBytes txPackets", "mAppUidStatsMap is empty"


def uid_of(package=APP):
    said = re.search(rf"^package:{re.escape(package)} uid:(\d+)", adb("shell", "pm", "list", "packages", "-U", package), re.M)
    if not said:
        raise Unseen(f"Android does not say the uid of {package}")
    return int(said[1])


def carried(uid):
    """What the network has carried for this uid since the phone started, received and sent, in bytes, as the kernel counts it
    for Android: the map of the apps that dumpsys netstats prints, mAppUidStatsMap, which nobody empties. An app that never used
    the network is not in it. None where that map is not there. What the dump says of it goes to web-netstats.txt."""
    lines = [line.strip() for line in adb("shell", "dumpsys", "netstats").splitlines()]
    said = None
    if NO_UID_STATS in lines:
        said = 0, 0
    elif UID_STATS in lines:
        said = 0, 0
        for line in lines[lines.index(UID_STATS) + 1:]:
            numbers = line.split()
            if len(numbers) != 5 or not all(number.isdigit() for number in numbers):
                break
            if int(numbers[0]) == uid:
                said = int(numbers[1]), int(numbers[3])
    about = [line for line in lines if "mAppUidStatsMap" in line or "rxBytes" in line]
    with (OUT / "web-netstats.txt").open("a") as record:
        record.write(f"uid {uid}: {'no map' if said is None else f'{said[0]} received, {said[1]} sent'}. Of the dump: {' | '.join(about)}\n")
    return said


def web_counted(uid):
    said = carried(uid)
    if said is None:
        raise Unseen(f"dumpsys netstats has no map of the apps with the line \"{UID_STATS}\": what it has is in web-netstats.txt")
    return said


def boxes_of(text):
    return [box for names, box in screen() if len(box) == 4 and any(text.lower() == name.lower() for name in names)]


def pictured(box):
    """Whether there is a picture in this box of the screen: a photo has many colours, or some that are not a grey. Where there
    is none there are the colour of the pane, its thread, and at most the lines of a sign in the colour of the text."""
    sampled = in_sight(box)
    colours = [tuple(sampled[at:at + 3]) for at in range(0, len(sampled) - 2, 3)]
    distinct = {tuple(value >> 5 for value in colour) for colour in colours}
    vivid = sum(max(colour) - min(colour) > 48 for colour in colours)
    return len(distinct) > 12 or vivid > len(colours) // 10


def web_rows():
    """The rows of what came from the web, from the top: those under its title, as wide as the pane, until what the results
    offer under them. With what each is: the card is the first, and higher than its picture; a suggestion has the button that
    writes it in the field; the others are pages."""
    title = find(FROM_WEB_SAYS)
    if not title:
        return []
    inside = lambda inner, outer: outer[0] <= centre(inner)[0] <= outer[2] and outer[1] <= centre(inner)[1] <= outer[3]
    offered = [box for text in OFFERED for box in boxes_of(text)]
    fills = boxes_of(WEB_FILL)
    rows = []
    for box in sorted((box for box in views(clickable="true") if box[1] >= title[3] - 4 and box[2] - box[0] > 700), key=lambda box: box[1]):
        if any(inside(other, box) for other in offered):
            break
        kind = "suggestion" if any(inside(fill, box) for fill in fills) else "card" if not rows and box[3] - box[1] >= dp(88) else "page"
        rows.append((box, kind))
    return rows


def frame_of(row, kind):
    """Inside the frame of the picture of a row of the web, away from its round corners: 16 dp from the side of the row, 72 dp
    a side and 12 from the top on the card, 40 on a page and in its middle."""
    left, side = row[0] + dp(16), dp(72 if kind == "card" else 40)
    top = row[1] + dp(12) if kind == "card" else centre(row)[1] - side // 2
    return left + dp(4), top + dp(4), left + side - dp(4), top + side - dp(4)


class Stays(urllib.request.HTTPRedirectHandler):
    """As myGlass, which does not follow an answer that sends somewhere else."""
    def redirect_request(self, *args):
        return None


def web_to_the_runner():
    """What Wikipedia answers the runner for the same words, asked as myGlass asks them (WebPlaces.kt): where something did not
    come to the emulator, whether there was anything to give. Its pages are in web-runner.json. A picture is asked as myGlass
    asks it, without the words that Wikipedia adds to say where it gave it."""
    words = urllib.parse.quote(MOUNTAIN)
    wiki = (f"https://it.wikipedia.org/w/api.php?action=query&format=json&formatversion=2&generator=search&gsrsearch={words}"
            "&gsrlimit=3&prop=pageimages%7Cdescription%7Cextracts%7Cinfo&piprop=thumbnail&pithumbsize=250&exintro=1&explaintext=1"
            "&exsentences=2&exlimit=3&inprop=url")
    titles = (f"https://it.wikipedia.org/w/api.php?action=opensearch&format=json&formatversion=2&search={words}&namespace=0&limit=8"
              "&redirects=resolve")
    opener = urllib.request.build_opener(Stays)
    named = (re.findall(r"versionName=(\S+)", adb("shell", "dumpsys", "package", APP)) or ["0"])[0]
    agent = f"myGlass/{named} (+https://github.com/SirioNero/myGlass)"

    def asked(url):
        request = urllib.request.Request(url, headers={"User-Agent": agent})
        try:
            with opener.open(request, timeout=20) as answer:
                return answer.status, answer.read()
        except urllib.error.HTTPError as e:
            return e.code, b""
        except Exception as e:
            return type(e).__name__, b""

    said = []
    code, body = asked(wiki)
    try:
        pages = json.loads(body)["query"]["pages"] if body else None
    except (ValueError, KeyError, TypeError):
        pages = None
    if pages is None:
        said.append(f"Wikipedia answers {code}" + (", with something else than its pages" if body else ""))
    else:
        (OUT / "web-runner.json").write_bytes(body)
        thumbs = [page["thumbnail"]["source"] for page in pages if "source" in page.get("thumbnail", {})]
        said.append(f"Wikipedia gives {len(thumbs)} pictures for {len(pages)} pages")
        if thumbs:
            first = urllib.parse.urlsplit(thumbs[0])
            kept = "&".join(part for part in first.query.split("&") if part and not part.startswith("utm_"))
            said.append(f"the first picture, on {first.hostname}, answers {asked(urllib.parse.urlunsplit(first._replace(query=kept, fragment='')))[0]}")
    code, body = asked(titles)
    try:
        suggested = json.loads(body)[1] if body else None
    except (ValueError, IndexError, TypeError):
        suggested = None
    said.append(f"what it suggests {code}" if suggested is None else f"it suggests {len(suggested)} titles")
    return "To the runner " + ", ".join(said)


def web_quiet():
    """Before a touch on its row, myGlass has sent nothing to the network, nor received anything: not since it was installed,
    not as it started, not while letters were typed and the row was on the screen. The kernel counts it for its uid. This one
    has to be ok in every run: it says nothing of Wikipedia."""
    look_for(MOUNTAIN, FROM_WEB)
    # The time somebody takes to read the results: nothing goes meanwhile either.
    time.sleep(8)
    me = uid_of()
    got, sent = web_counted(me)
    if got or sent:
        raise Wrong(f"before any touch on its row, the kernel counted {got} bytes received and {sent} sent for myGlass (uid {me})")
    return f"0 bytes for uid {me}, with {MOUNTAIN} written and the row of the results of the web on the screen"


def web_results():
    """A touch on the row asks Wikipedia, and what it has takes its place: under its title a card, its other pages and the
    titles that it suggests, with their pictures. Only now has the kernel counted bytes for myGlass: with them, what web-quiet
    says is worth something. Where the network of the emulator, or Wikipedia, doesn't answer, that is not seen."""
    if not find(FROM_WEB):
        look_for(MOUNTAIN, FROM_WEB)
    me = uid_of()
    go(on(FROM_WEB), FROM_WEB_SAYS, within=25)
    if find(WEB_SILENT):
        raise Unseen(f"Wikipedia did not answer the emulator in time. On the screen: {words()}")
    if any(name.startswith(WEB_NOTHING) for names, _ in screen() for name in names):
        raise Unseen(f"Wikipedia had nothing for {MOUNTAIN}. On the screen: {words()}")
    rows = web_rows()
    if not rows:
        raise Wrong(f"the title of the results of the web is there, and no row under it. On the screen: {words()}")
    framed = [(kind, frame_of(box, kind)) for box, kind in rows if kind != "suggestion" and frame_of(box, kind)[3] < 2200]
    on_screen(lambda: any(pictured(frame) for _, frame in framed), 12)
    # The others, which may come a moment later, and fade in.
    time.sleep(2)
    shown = [kind for kind, frame in framed if pictured(frame)]
    picture("web-came")
    got, sent = web_counted(me)
    kinds = [kind for _, kind in rows]
    said = (f"{kinds.count('card')} card, {kinds.count('page')} pages and {kinds.count('suggestion')} suggestions in sight; pictures on "
            f"{shown.count('card')} card and {shown.count('page')} pages; {got} bytes received and {sent} sent")
    if not got or not sent:
        raise Unseen(f"what came from the web is on the screen, and the kernel counted nothing for myGlass: what web-quiet says of the "
                     f"bytes is worth nothing. {said}")
    if "card" not in kinds:
        raise Unseen(f"no card: the pages did not come in time. {said}")
    if not shown:
        raise Unseen(f"no picture came. {said}. {web_to_the_runner()}")
    return said


def web_letter():
    """A letter more takes away what came for the words before, and the row is there again to ask: nothing goes out for it,
    not even in the seconds after. Each connection was closed as soon as its answer was read, and a request would carry more
    than what one that ends late still may."""
    if not find(FROM_WEB_SAYS):
        raise Unseen("nothing came from the web in web-results")
    me = uid_of()
    time.sleep(5)
    before = web_counted(me)
    # The highest: the card may have the same title.
    field = min(boxes_of(MOUNTAIN), key=lambda box: box[1], default=None)
    if not field:
        raise Unseen(f"{MOUNTAIN} is not in the field. On the screen: {words()}")
    touch("swipe", *centre(field) * 2, 60)
    time.sleep(3)
    touch("keyevent", "KEYCODE_MOVE_END")
    type_in("s")
    begin_to_scroll(field)
    if not on_screen(lambda: find(FROM_WEB) and not find(FROM_WEB_SAYS), 15):
        raise Wrong(f"after one letter more, what came for {MOUNTAIN} is still there, or the row that asks is not. On the screen: {words()}")
    time.sleep(8)
    after = web_counted(me)
    more = after[0] - before[0], after[1] - before[1]
    if max(more) > 300:
        raise Wrong(f"after one letter more, and no touch, {more[0]} bytes came for myGlass and {more[1]} went")
    return f"{more[0]} bytes received and {more[1]} sent in the 8 seconds after the letter"


def web_offline():
    """With no network at all, here airplane mode, a touch on the row has the block say that the web isn't answering, and that
    the phone can't reach the internet, with what to look at."""
    global seen
    adb("shell", "cmd", "connectivity", "airplane-mode", "enable")
    try:
        if not until(lambda: adb("shell", "settings", "get", "global", "airplane_mode_on").strip() == "1", 10):
            raise Unseen("airplane mode did not come on")
        time.sleep(3)
        seen = None
        if not find(FROM_WEB):
            look_for(MOUNTAIN, FROM_WEB)
        go(on(FROM_WEB), WEB_SILENT, within=20)
        if not any(name.startswith(WEB_NO_WAY) for names, _ in screen() for name in names):
            raise Wrong(f"with airplane mode on the block does not say that the phone can't reach the internet. On the screen: {words()}")
        picture("web-no-way")
        return "the web isn't answering, and the phone can't reach the internet"
    finally:
        adb("shell", "cmd", "connectivity", "airplane-mode", "disable")


def web_engine():
    """A search engine written by hand on the page of the search, which the row of the web opens where the browser takes no
    words: it is saved, the page says what the row opens, and the row says it too, and opens the browser on it with the words.
    Emptied, the field takes it away again. Nothing of it goes to the network from myGlass: only the browser is asked."""
    if browser() in takes_words():
        raise Unseen(f"the browser of this emulator, {browser()}, takes the words of other apps: the row would not ask for a search engine")
    look_for(NOTHING, ON_WEB, PICK_ENGINE)
    me = uid_of()
    before = web_counted(me)
    # Written in the field that the row opens, which has the keyboard.
    to_the_engine("With nothing written", "web-engine-writing", ENGINE_WRITTEN)
    if not until(lambda: chosen().get("engine") == ENGINE_WRITTEN, 10):
        raise Wrong(f"{ENGINE_WRITTEN} was written in the field, and what is saved is {chosen()}")
    if not wait(ENGINE_NOW + "example.org", within=15):
        raise Wrong(f"with {ENGINE_WRITTEN} written, the page does not say that the row opens example.org. On the screen: {words()}")
    picture("web-engine-written")
    # From the search again, which reads it where it lists the rows.
    look_for(NOTHING, ON_WEB)
    if not on_screen(lambda: starting("example.org, con "), 15):
        raise Wrong(f"with a search engine written, the row of the web does not say that it looks there. On the screen: {words()}")
    picture("web-engine-row")
    at = clock()
    opens("With a search engine written", "web-engine-open", on(ON_WEB), browser())
    began = written(at, rf"START u\d+ .*{re.escape(browser())}")
    if "dat=https://example.org/" not in began:
        raise Wrong(f"the browser opened, and not on the search engine that was written: Android was asked for {began.strip() or 'nothing of it'}")
    if web_counted(me) != before:
        raise Wrong(f"while a search engine was written and opened, the kernel counted bytes for myGlass: {before} before, {web_counted(me)} after")
    # Emptied, it is no more: the row has nowhere to look again.
    look_for(NOTHING, ON_WEB)
    where_to_look()
    bring(ENGINE_WRITTEN)
    for _ in range(3):
        field = find(ENGINE_WRITTEN)
        if field:
            touch("swipe", *centre(field) * 2, 60)
        if until(writing, 8):
            break
    else:
        raise Wrong(f"the field with the search engine does not take the keyboard. On the screen: {words()}")
    touch("keyevent", "KEYCODE_MOVE_END")
    touch("keyevent", *["KEYCODE_DEL"] * (len(ENGINE_WRITTEN) + 4))
    done_writing()
    if not until(lambda: "engine" not in chosen(), 10):
        raise Wrong(f"the field was emptied, and what is saved is {chosen()}")
    if not on_screen(lambda: starting(ENGINE_NONE), 15):
        raise Wrong(f"with the field emptied, the page does not say that the row has nowhere to look. On the screen: {words()}")
    picture("web-engine-emptied")
    return f"saved, said on the page and on the row, opened in {browser()} as {began.split('dat=')[1].split()[0]}, and taken away again; no bytes for myGlass"


def search_downloads():
    """An app that is not on the phone, from the list of F-Droid. Without a store it opens in the browser, and says so."""
    look_for("fenn", "Da scaricare", "Fennec F-Droid", "Apre f-droid.org")
    picture("search-downloads-found")
    opens("In the results", "search-downloads-open", on("Fennec F-Droid"), browser())


def download_mark(name, about):
    """Where the row of the app to download [name], which says [about] under it, has its mark; how much of the mark is of the
    colours of a picture, that is of a colour and far from the ground of the pane beside it; and how much of it stands out of
    that ground at all. The first letter of a name, which an app has without its icon, is grey, on a ground a little greyer
    than the pane."""
    title, under = find(name), find(about)
    if not title or not under:
        raise Unseen(f"the row of {name} is not there, with {about} under its name. On the screen: {words()}")
    # 40 dp, 12 dp before the words, in the middle of them.
    right, middle = title[0] - dp(12), (title[1] + under[3]) // 2
    box = right - dp(40), middle - dp(20), right, middle + dp(20)
    ground = sorted(bytes(row[at:at + 3]) for row in pixels((box[0] - dp(8), box[1], box[0] - dp(2), box[3])) for at in range(0, len(row), 4))
    ground = ground[len(ground) // 2]
    points = [row[at:at + 3] for row in pixels(box) for at in range(0, len(row), 4)]

    def far(rgb):
        return sum(abs(a - b) for a, b in zip(rgb, ground))

    coloured = sum(1 for rgb in points if max(rgb) - min(rgb) > 64 and far(rgb) > 90)
    out = sum(1 for rgb in points if far(rgb) > 120)
    return box, coloured / len(points), out / len(points)


def search_download_icon():
    """The row of an app to download has the icon that the app has on F-Droid, and not the first letter of its name, which
    it had before. How large the APK is with the icons in it is said too, and that they are in it as they are, not packed
    again: so each one is read where it is."""
    with zipfile.ZipFile(APK) as apk:
        icons = apk.getinfo("assets/fdroid-icons.pack")
    weight = f"the APK is {os.path.getsize(APK) / 1e6:.2f} MB, {icons.compress_size / 1e6:.2f} of them the icons"
    if icons.compress_type != zipfile.ZIP_STORED:
        raise Wrong(f"the icons are packed again in the APK, and none can be read where it is: {weight}")
    look_for("fenn", "Da scaricare", "Fennec F-Droid", "Naviga sul web")
    # The icon comes a moment after the row, over the letter.
    time.sleep(2)
    box, coloured, _ = download_mark("Fennec F-Droid", "Naviga sul web")
    picture("search-download-icon-found")
    if coloured < 0.1:
        raise Wrong(f"the row of Fennec F-Droid has its letter, or another mark: {coloured:.0%} of its mark, at {box}, is of a colour")
    return f"{coloured:.0%} of the mark of Fennec F-Droid, at {box}, is of a colour; {weight}, as they are"


def search_download_letter():
    """An app to download that has no icon on F-Droid has the first letter of its name, in the shape of the icons."""
    look_for("kodi", "Da scaricare", "Kodi", "Centro multimediale")
    time.sleep(2)
    box, coloured, out = download_mark("Kodi", "Centro multimediale")
    picture("search-download-letter-found")
    seen_ = f"{coloured:.0%} of the mark of Kodi, at {box}, is of a colour, and {out:.0%} stands out of the pane"
    if coloured > 0.02 or out < 0.02:
        raise Wrong(f"the row of Kodi, which has no icon on F-Droid, has not its letter: {seen_}")
    return seen_


def search_download_icon_dense():
    """The icon of an app to download on a screen with finer points, as a phone has them at its full resolution: there it is
    drawn larger than it is in the APK, and the picture shows how sharp it is. That of Kore fills all of its shape, where
    that of Fennec F-Droid lies smaller on a plate; and Kodi, above it, has its letter."""
    adb("shell", "wm density 560")
    try:
        look_for("kodi", "Da scaricare", "Kore", "Kore, Official Remote for Kodi")
        time.sleep(2)
        box, coloured, _ = download_mark("Kore", "Kore, Official Remote for Kodi")
        picture("search-download-icon-dense-found")
    finally:
        adb("shell", "wm density reset")
        home()
    if coloured < 0.1:
        raise Wrong(f"at 560 dpi the row of Kore has a letter, or another mark: {coloured:.0%} of its mark, at {box}, is of a colour")
    return f"at 560 dpi {coloured:.0%} of the mark of Kore, at {box}, is of a colour"


def in_sight(box):
    """The colours in this box of the screen, as colours() has those of all of it, closer together."""
    raw = adb("exec-out", "screencap", binary=True)
    if len(raw) < 1000:
        raise Unseen("the emulator gives no picture")
    wide, high = struct.unpack("<II", raw[:8])
    start = len(raw) - wide * high * 4
    left, top, right, bottom = box
    return [raw[start + (y * wide + x) * 4 + i] for y in range(top, bottom, 10) for x in range(left, right, 10) for i in range(3)]


def came_late():
    """On a screen at rest, whether the apps to download are under the row of the web. They are when they answered after
    the search had stopped waiting for them: what comes then goes under what is there, so that nothing moves under a
    finger. That is how the app means it, and then nothing came in over the others."""
    apps, web = find("Da scaricare"), find(on_web("pdf"))
    return bool(apps and web and apps[1] > web[1])


def top_typed():
    """What search-top looks at, once. False if there was nothing to look at, as the apps to download came late one of
    the two times that their letters were typed."""
    look_for("pdf", "Da scaricare", on_web("pdf"))
    if came_late():
        return False
    field = find("pdf")
    box = 40, find("Da scaricare")[1], 1040, find(on_web("pdf"))[1]
    rest = in_sight(box)
    touch("swipe", *centre(field) * 2, 60)
    if not until(writing, 15):
        raise Unseen("the field was touched, and the keyboard did not come back")
    touch("keyevent", "KEYCODE_MOVE_END")
    touch("keyevent", "KEYCODE_DEL")
    if not until(lambda: apart(in_sight(box), rest) > 15, 20):
        raise Unseen("the last letter was taken away, and what is found stayed the same")
    type_in("f")
    far = lambda: apart(in_sight(box), rest)
    same = until(lambda: far() < 5, 20)
    picture("search-top-typed")
    if not writing():
        raise Unseen("the keyboard left by itself")
    if same:
        return True
    # Behind the field, which is the fault this is here for; or under the row of the web, late this time. Only the
    # screen at rest says which, and it is the fault unless that row is read over them there.
    away = far()
    begin_to_scroll(field)
    wait("Da scaricare", on_web("pdf"), within=20)
    if not came_late():
        raise Wrong(f"with the keyboard there, the apps to download are not under the field: {away:.0f} apart from where they are without it")
    return False


def search_top():
    """A group that comes in over the others is in sight, with the keyboard there: with the last letter of "pdf" come the
    apps to download, when the row of the web is there already. The caret blinks, and only a picture can be had: these
    apps must be where they are without the keyboard, read from the screen at rest. In a list that keeps its place they
    are behind the field.
    They come in over that row only when they answer within the 150 ms that the search waits for them (PATIENCE in
    Results.kt), and now and then the emulator takes longer: their letters are typed again, three times at most."""
    tries = 3
    for late in range(tries):
        if top_typed():
            return f"Typed {late + 1} times: before the last one the apps to download were under the row of the web, where they go when they answer late (search-top-late.png)" if late else None
        print(f"search-top, time {late + 1}: the apps to download are under the row of the web, where they go when they answer late", flush=True)
        picture("search-top-late")
    raise Unseen(f"{tries} times in {tries} the apps to download were under the row of the web, where they go when they answer late: nothing came in over the others (search-top-late.png)")


def a_person(name=None):
    """Somebody in the address book, with a number."""
    adb("shell", f"content insert --uri {PEOPLE}/raw_contacts --bind account_type:n: --bind account_name:n:")
    ids = re.findall(r"_id=(\d+)", adb("shell", f"content query --uri {PEOPLE}/raw_contacts --projection _id"))
    if not ids:
        raise Unseen("the address book of the emulator took nobody")
    for kind, value in (("name", name or PERSON), ("phone_v2", NUMBER)):
        adb("shell", f"content insert --uri {PEOPLE}/data --bind raw_contact_id:i:{ids[-1]} --bind mimetype:s:vnd.android.cursor.item/{kind} --bind data1:s:{shlex.quote(value)}")


def some_files():
    """A text and a picture, in folders where a person has them."""
    adb("shell", f"mkdir -p /sdcard/Documents/Casa; cat > /sdcard/Documents/Casa/{shlex.quote(TEXT)}", input=INSIDE + "\n")
    with tempfile.TemporaryDirectory() as folder:
        flat_picture(Path(folder) / "picture.png", 640, 480, [(MOST, 60), (REST, 40)])
        adb("push", str(Path(folder) / "picture.png"), f"/sdcard/Pictures/{PHOTO_FILE}")
    adb("shell", "content call --uri content://media --method scan_volume --arg external_primary")
    if not until(lambda: TEXT in adb("shell", "content query --uri content://media/external/file --projection _display_name"), 30):
        raise Unseen("Android's list of the files does not have the one that was put there")


def search_people():
    """Somebody of the address book, once the row at the end of the results is touched and Android's question answered."""
    a_person()
    look_for("calog", "Cerca anche nei contatti")
    picture("search-people-offer")
    yes = lambda: views(resource_id="com.android.permissioncontroller:id/permission_allow_button")
    for _ in range(2):
        on("Cerca anche nei contatti")()
        if until(yes, 15):
            break
    else:
        raise Wrong(f"touched, the row did not bring Android's question. On the screen: {words()}")
    picture("search-people-question")
    for _ in range(2):
        if yes():
            touch("swipe", *centre(yes()[0]) * 2, 60)
        if wait("Contatti", PERSON, within=20):
            break
    else:
        raise Wrong(f"Android said yes, and {PERSON} is not found. On the screen: {words()}")
    picture("search-people-found")
    opens("In the results", "search-people-open", on(PERSON), who_opens("-a", "android.intent.action.VIEW", "-t", "vnd.android.cursor.item/contact", "-d", f"{PEOPLE}/contacts/1"))
    look_for("calog", PERSON)
    opens("Beside the name", "search-people-call", on(f"Chiama {PERSON}"), who_opens("-a", "android.intent.action.DIAL", "-d", "tel:1"))


def search_files():
    """A file, once Android's page was opened from the results and the files allowed there. With the Back button from
    that page the search is as it was left, and finds the file. It opens in the app for its kind, which can read it;
    held, it has a menu, from which the keyboard is away, and that shows its folder. A photo in a folder with .nomedia, as
    those sent in a chat, opens too: for Android it is a file and no picture, and asked for among the pictures it is not
    there. That one with Go on the keyboard, which has to wait for the files, and not to take the row of the web, that is
    there before them."""
    sent, chat = "Scontrino lavatrice.png", "/sdcard/Pictures/Ricevute"
    adb("shell", f"mkdir -p {chat}; touch {chat}/.nomedia")
    with tempfile.TemporaryDirectory() as folder:
        flat_picture(Path(folder) / "picture.png", 640, 480, [(MOST, 60), (REST, 40)])
        adb("push", str(Path(folder) / "picture.png"), f"{chat}/{sent}")
    some_files()
    listed = adb("shell", "content query --uri content://media/external/file --projection _display_name:media_type")
    if f"_display_name={sent}, media_type=0" not in listed:
        raise Unseen(f"Android has not {sent} as a file and no picture: {re.findall(rf'.*{re.escape(sent)}.*', listed)}")
    look_for("bolle", MORE_FILES)
    switch = lambda **more: views(package="com.android.settings", checkable="true", **more)
    for _ in range(2):
        on(MORE_FILES)()
        if until(switch, 20):
            break
    else:
        raise Wrong(f"touched, the row did not bring Android's page about the files. In front: {front()}. On the screen: {words()}")
    picture("search-files-page")
    for _ in range(2):
        if switch(checked="false"):
            touch("swipe", *centre(switch(checked="false")[0]) * 2, 60)
        if until(lambda: switch(checked="true"), 12):
            break
    else:
        raise Unseen(f"the switch of Android's page did not turn. On the screen: {words()}")
    touch("keyevent", "KEYCODE_BACK")
    if not wait("bolle", "File", TEXT, within=30):
        raise Wrong(f"back from Android's page, the search does not find {TEXT}. In front: {front()}. On the screen: {words()}")
    picture("search-files-found")
    viewer = who_opens("-a", "android.intent.action.VIEW", "-t", "text/plain", "-d", "content://media/external_primary/file/1")
    opens("In the results", "search-files-open", on(TEXT), viewer)
    look_for("bolle", TEXT, read=False)
    go(lambda: find(TEXT) and tap(TEXT, ms=900), "Mostra la cartella", "Condividi", fault=Wrong)
    picture("search-files-menu")
    if writing():
        raise Wrong("with a file held the keyboard is still there, where its menu may be")
    opens("In the menu of the file", "search-files-folder", on("Mostra la cartella"), "com.android.documentsui")
    look_for("scontr", "File", sent, read=False)
    picture("search-files-sent")
    gallery = who_opens("-a", "android.intent.action.VIEW", "-t", "image/png", "-d", "content://media/external_primary/file/1")
    opens("With Go on the keyboard", "search-files-sent-open", lambda: touch("keyevent", "KEYCODE_ENTER"), gallery)
    return f"The text opened in {viewer}, and the photo that Android has only among the files in {gallery}"


def looks():
    """Where the search looks, as it is saved: only what was changed."""
    try:
        return json.loads(adb("shell", "cat", LOOKS)).get("groups", {})
    except ValueError:
        return {}


def refused():
    """The places that the page of the search says that Android does not allow, of those on the screen: each has its name right over
    those words. Of a row that is half out of the screen the words may be as low as what is between the two: they are no name."""
    words = "Android non lo permette ancora: accendi per chiederlo di nuovo"
    there = [(names, box) for names, box in screen() if len(box) == 4]
    said = [box for names, box in there if words in names]
    return {name for names, box in there if words not in names for name in names if any(box[0] == one[0] and abs(one[1] - box[3]) < 13 for one in said)}


def says_no(*places):
    """The page of the search says of these, and of nothing else on the way from one to the next, that Android does not allow them.
    There are more places than the screen has room for: each is looked at where it is."""
    said = set()
    for place in places:
        bring(place)
        on_screen(lambda: place in refused())
        said |= refused()
    if said != set(places):
        raise Wrong(f"the page of the search says that Android does not allow {sorted(said) or 'nothing'}, and it is {list(places)}. On the screen: {words()}")


def search_options():
    """The page that says where to look, from the sign at the end of the field: the web turned off there is not in the
    results any more, and is there again once it is turned on. That sign is there as long as nothing is written, and then in
    its place the one that clears the field."""
    look_for(NOTHING, ON_WEB)
    for wanted in (False, True):
        if find(OPTIONS) or not find(CLEAR):
            raise Wrong(f"with {NOTHING} written, at the end of the field there is not {CLEAR} alone. On the screen: {words()}")
        where_to_look()
        bring("Sul web")
        for _ in range(2):
            tap("Sul web")
            if until(lambda: looks().get("Web") == wanted, 8):
                break
        else:
            raise Wrong(f"the web was turned {'on' if wanted else 'off'}, and what is saved is {looks()}")
        if not wanted:
            picture("search-options-off")
        back_to_search()
        found_for(NOTHING)
        # Turned off, the row of the web goes, and the one that asks for its results, which is a source of its own, stays.
        there = lambda: bool(find(ON_WEB)) == wanted and (wanted or find(FROM_WEB))
        if not on_screen(there, 15):
            raise Wrong(f"with the web turned {'on' if wanted else 'off'}, on the screen there is: {words()}")


def search_taken_back():
    """Android takes back the files and the contacts while some are on the screen: it ends the app for that, and as the
    Home myGlass is there again at once. The rest is found as ever, the results offer to look there too, and the page of
    the search says that Android does not allow it."""
    look_for("cal", PERSON, TEXT)
    for line in (f"appops set --uid {APP} MANAGE_EXTERNAL_STORAGE deny", f"pm revoke {APP} android.permission.READ_CONTACTS"):
        restart(lambda: adb("shell", line))
    offers = "Cerca anche nei contatti", MORE_FILES
    look_for("caled", CALENDAR[0], *offers)
    picture("search-taken-back-found")
    where_to_look()
    says_no("Contatti", "File")


def opened_more(count):
    """The first apps of the Home, this many, are the ones that were opened more, the first of them most of all: written
    by hand, and myGlass started again to read it."""
    first = settings().get("home", {})
    keys = first.get("dock", []) + [tile["app"] for tile in first.get("tiles", []) if tile.get("app")]
    keys = list(dict.fromkeys(keys))[:count]
    if len(keys) < count:
        raise Unseen(f"the Home has only these apps: {keys}")
    folder, now = os.path.dirname(COUNTED), int(adb("shell", "date", "+%s")) * 1000
    adb("shell", f"cat > {COUNTED}; chown $(stat -c %U:%G {folder}) {COUNTED}; chcon $(stat -c %C {folder}) {COUNTED}",
        input=json.dumps({key: {"score": 9.0 - at, "at": now} for at, key in enumerate(keys)}))
    if len(re.findall("score", adb("shell", "cat", COUNTED))) != count:
        raise Unseen(f"the apps that were opened could not be written in {COUNTED}")
    restart()


def under(text):
    """What is under these words on the screen, by its names, from the left and row after row. Each name once: an app says
    its own on all of its place, and has it written there too."""
    title = find(text)
    there = [(box[1], box[0], "/".join(sorted(names))) for names, box in screen() if title and names and len(box) == 4 and box[1] > centre(title)[1]]
    return list(dict.fromkeys(name for _, _, name in sorted(there)))


def search_alone(*texts, fault=Wrong):
    """The search opened with a touch: its field with nothing written in it, and the keyboard."""
    home()
    go(lambda: find("Cerca") and tap("Cerca"), FIELD, *texts, fault=fault)
    if not until(writing, 15):
        raise fault("the search is open, and the keyboard did not come")


def search_most():
    """Opened with a touch, the search has its field, the keyboard and the apps opened more, also when they are only two:
    and nothing else, no list of all the apps. Pulled up, that list is there, and those opened more are not over it."""
    for count in (2, 4):
        opened_more(count)
        search_alone(MOST_OPENED)
        if len(under(MOST_OPENED)) != count:
            raise Wrong(f"{count} apps were opened more than the others, and under {MOST_OPENED} there is: {under(MOST_OPENED)}")
    picture("search-most-search")
    app_list()
    if find(MOST_OPENED) or not find(CALENDAR[0]):
        raise Wrong(f"pulled up, the list has {MOST_OPENED} over it, or has not {CALENDAR[0]}. On the screen: {words()}")


def search_themes():
    """Pictures, to be looked at: all that is found for some letters, and the page that says where, on a light, a dark
    and a white ground. What it looks in is allowed here by the short way: how a person does it is for other steps."""
    a_person()
    some_files()
    folder, slow = os.path.dirname(LOOKS), "settings {} secure long_press_timeout {}"
    adb("shell", f"pm grant {APP} android.permission.READ_CONTACTS; appops set --uid {APP} MANAGE_EXTERNAL_STORAGE allow")
    adb("shell", f"cat > {LOOKS}; chown $(stat -c %U:%G {folder}) {LOOKS}; chcon $(stat -c %C {folder}) {LOOKS}",
        input=json.dumps({"groups": {"People": True, "Files": True}}))
    was, usual = settings().get("theme"), adb("shell", slow.format("get", "")).strip()
    # A finger that scrolls, seen late, must not count as one that holds a row.
    adb("shell", slow.format("put", 2000))
    try:
        for id in ("light", "dark", PAPER):
            wears(id)
            look_for("cal", CALENDAR[0], PERSON, TEXT)
            picture(f"search-themes-{id}")
            touch("swipe", 540, 1900, 540, 700, 1500)
            time.sleep(1)
            picture(f"search-themes-{id}-more")
            where_to_look(fault=Unseen)
            picture(f"search-themes-{id}-options")
    finally:
        adb("shell", slow.format("put", usual) if usual.isdigit() else slow.format("delete", ""))
        wears(was)


# The search with nothing else on the screen: its field, and under it the apps opened more, or what was found.

# How far a finger goes here, in dp: never far enough for anything, far enough to open the search, and to close it.
TOO_LITTLE, TO_OPEN, TO_CLOSE = 60, 130, 220
# Three letters that find an app and a page of Android's settings, and what the pages of the settings are under.
BOTH_KINDS, OF_ANDROID = "oro", "Impostazioni di Android"


def stroke(start, down):
    """A finger that goes this many dp down, or up when less than zero, and stands still before it leaves. It goes by
    steps: of a swipe the emulator may tell the app only the end. For no_hold(), as a step may be long in coming."""
    drag(start, (start[0], start[1] + dp(down)))


def on_veil():
    """Where the search has nothing: far under what it shows here, and over the keyboard."""
    return 540, dp(440)


def keyboard_top():
    """Where the keyboard begins on the screen, as Android says it of the insets of the display, in either of the two ways it
    writes them: None without a keyboard, or if Android does not say it. Of the part of it that is seen, where it says that."""
    for line in adb("shell", "dumpsys", "window").splitlines():
        if re.search(r"(?:\btype|\bmType)=ime\b", line) and re.search(r"(?:\bvisible|\bmVisible)=true", line):
            said = re.search(r"(?:\bvisibleFrame|\bmVisibleFrame)=\[\d+,(\d+)\]", line) or re.search(r"(?:\bframe|\bmFrame)=\[\d+,(\d+)\]", line)
            if said:
                return int(said[1])
    return None


def off_found():
    """Where the search has nothing with something found under the field: on_veil(), or further down where the rows of what
    is found come down there (the row of the web, the one that asks it for its first results and those that offer more
    places), past the strip under them in which a touch is for what it has missed by little (untaken in home/Focus.kt, 24
    dp). Never on the keyboard: where it leaves no room, that is not seen."""
    x, y = on_veil()
    field = find(FIELD)
    rows = [box for box in views(clickable="true")
            if box[2] - box[0] > 700 and (not field or box[1] >= field[3]) and box[3] - box[1] < dp(200)]
    lowest = max((box[3] for box in rows), default=None)
    if lowest is not None:
        y = max(y, lowest + dp(48))
    if writing():
        top = keyboard_top()
        if top is None and y > on_veil()[1]:
            raise Unseen(f"with the keyboard there, Android does not say where it begins, and what is found comes down to {lowest} px")
        if top is not None and y > top - dp(12):
            raise Unseen(f"what is found comes down to {lowest} px, and the keyboard begins at {top}: there is no place between them")
    return x, y


def back():
    touch("keyevent", "KEYCODE_BACK")


def row_of(text):
    """All of the row that this text is in, which is what a finger touches."""
    x, y = centre(find(text))
    return min((box for box in views(clickable="true") if box[0] <= x <= box[2] and box[1] <= y <= box[3]), key=lambda box: box[3] - box[1], default=find(text))


def highest(text):
    """Where this text is: the highest one, because an app that is on the phone is over one to download with its name."""
    return min((box for names, box in screen() if len(box) == 4 and text in names), key=lambda box: box[1], default=None)


def search_there(after, *texts, keyboard=True):
    """The search is as it was after something that must not close it: its field, and these texts."""
    time.sleep(1)
    if not on_screen(lambda: all(map(find, texts or [FIELD])) and not find("Cerca"), 12):
        raise Wrong(f"{after}, the search is not there as it was. On the screen: {words()}")
    if keyboard and not until(writing, 12):
        raise Wrong(f"{after}, the search is there and the keyboard is not")


def search_gone(how, do, at):
    """What closes the search leaves the Home, with its own button [at] the same place, and no keyboard. Where nothing at
    all has changed the touch was lost, and it is done once more."""
    before = writing()
    for _ in range(2):
        do()
        if on_screen(lambda: find("Cerca") == at and not find(FIELD), 12):
            if until(lambda: not writing(), 8):
                return
            raise Wrong(f"{how}: the Home is back, and the keyboard is still over it")
        if writing() != before:
            break
    raise Wrong(f"{how}: the search is not closed, and the keyboard is {'there' if writing() else 'away'}. On the screen: {words()}")


def keyboard_gone(how, do, *texts, field=None):
    """What sends only the keyboard away: the search, or the list, is there with these texts. The caret stays, and blinks:
    where there is much to draw uiautomator finds no moment of rest, and under the [field] a finger takes it away first."""
    for _ in range(2):
        do()
        if until(lambda: not writing(), 8):
            break
    else:
        raise Wrong(f"{how}: the keyboard is still there. On the screen: {words()}")
    if field:
        begin_to_scroll(field)
    search_there(how, *texts, keyboard=False)


def two_touches(at, apart=0):
    """Two touches on the same point, from one command: between two commands there is more time than Android gives to who
    touches twice. Android has the second one come as soon as the app is done with the first, or so many seconds [apart]:
    how much later, in milliseconds, as Android counts them."""
    global seen
    seen = None
    x, y = at
    said = adb("shell", f"input tap {x} {y}; cat /proc/uptime; {f'sleep {apart}; ' if apart else ''}input tap {x} {y}; dumpsys input")
    downs = [int(when) / 1e6 for when in re.findall(r"MotionEvent\([^\n]*?eventTime=(\d+)[^\n]*?action=DOWN", said)]
    if not downs or not re.match(r"[\d.]+ ", said):
        raise Unseen(f"Android does not say when the two touches came: {said[:200]}")
    return round(downs[-1] - float(said.split()[0]) * 1000)


def at_edge(*steps):
    """A finger where Android's way back begins, on the left edge of the screen and over the keyboard, by steps: what it
    does, and how far from the edge. All from one command: of a finger that rests there for a quarter of a second Android
    thinks that it is there for something else."""
    global seen
    seen = None
    adb("shell", "; ".join(f"input motionevent {what} {x} {dp(400)}" for what, x in steps))


def soon(gap):
    """That the second of two touches did something is a fault only if it came as soon as a person's: Android gives 300 ms,
    and the first had been seen to a moment before they began to be counted here."""
    if not -50 < gap < 200:
        raise Unseen(f"the second touch came {gap} ms after the first was over: too late to be one of two")


def at_once(at):
    """A touch as soon as the Home is back, when myGlass has just started: there is nothing to touch until its wallpaper is
    made, and myGlass says when it is. One that came too soon all the same goes to nobody, and is done again. Whether the
    first was seen to do its work."""
    made = f"dumpsys activity {APP} | grep -q 'myGlass keeps wallpaper 2 of'"
    said = adb("shell", f"for n in $(seq 80); do {made} && echo made && break; sleep 0.02; done; sleep 0.1; input tap {at[0]} {at[1]}")
    if until(writing, 8):
        return "made" in said
    touch("tap", *at)
    return False


def focus_open():
    """Opened with a touch, and pulled down: its field, the keyboard, those opened more, and no other app. Who touches the
    button twice has it all the same, and so has who touches it as soon as the Home is back after myGlass was ended: the
    list of the apps, which the field is in, is worked out a moment after the Home. An app that is found is where those
    opened more were, over all the rest that is; and once what is written is cleared, they are back, and the keyboard with
    them. A finger that pulls the Home down only a little leaves it there, and no keyboard comes."""
    # The emulator of Android 17 has a keyboard of its own, and there Android's is only a bar at the bottom. For all the
    # checks of this group it is a whole one, as on a phone: half of what they look at is how it comes and goes.
    adb("shell", "settings put secure show_ime_with_hard_keyboard 1")
    opened_more(2)
    home()
    button = find("Cerca")
    beside = 150, centre(button)[1]

    def alone(how):
        search_there(how, FIELD, MOST_OPENED)
        if len(under(MOST_OPENED)) != 2 or find(CALENDAR[0]):
            raise Wrong(f"{how}, under {MOST_OPENED} there are not the two apps that were opened more and nothing else, but: {under(MOST_OPENED)}")
        if find(CLEAR):
            raise Wrong(f"{how}, there is {CLEAR} in the field, and nothing to clear")

    search_alone(MOST_OPENED)
    alone("Opened with a touch")
    picture("focus-open-touched")
    home()
    gap = two_touches(centre(button))
    try:
        alone("With two quick touches on its button")
    except Wrong:
        soon(gap)
        raise
    field = find(FIELD)
    type_in(BOTH_KINDS)
    begin_to_scroll(field)
    if not wait(CLOCK[0], OF_ANDROID, within=25):
        raise Wrong(f"{BOTH_KINDS} did not find {CLOCK[0]} and something under {OF_ANDROID}. On the screen: {words()}")
    clock = highest(CLOCK[0])
    if clock[3] > find(OF_ANDROID)[1]:
        raise Wrong(f"the app that was found is not over the rest: {CLOCK[0]} at {clock}, {OF_ANDROID} at {find(OF_ANDROID)}")
    picture("focus-open-found")
    go(on(CLEAR), MOST_OPENED, fault=Wrong)
    alone(f"With {CLEAR} touched")
    with no_hold():
        home()
        stroke(beside, TO_OPEN)
        alone(f"Pulled down by {TO_OPEN} dp")
        picture("focus-open-pulled")
        home()
        stroke(beside, TOO_LITTLE)
        if not on_screen(lambda: find("Cerca") == button and not find(FIELD), 12):
            raise Wrong(f"pulled down by {TOO_LITTLE} dp and let go, the Home is not as it was. On the screen: {words()}")
        if writing():
            raise Wrong(f"pulled down by {TOO_LITTLE} dp and let go, the Home has the keyboard over it")
    restart()
    early = at_once(centre(button))
    alone("With its button touched as soon as the Home is back")
    return f"the second of two touches came {gap} ms after the first was over; the one as soon as the Home was back {'opened it' if early else 'was not seen to, and was done again'}"


def focus_close():
    """All that closes it, each time from the start: the Home is back with its button where it was, and no keyboard. With
    something written Back and a touch outside send the keyboard away first, and what was found stays to be read."""
    opened_more(2)
    home()
    at = find("Cerca")
    outside = lambda: touch("swipe", *off_found() * 2, 60)

    def written():
        """With the keyboard, and under the field the rows of the web, the one that asks it for its first results and those
        that offer more places; then the veil."""
        search_alone()
        type_in(NOTHING)
        if not wait(NOTHING, ON_WEB, within=25):
            raise Unseen(f"{NOTHING} was typed, and there is not only the row of the web. On the screen: {words()}")

    search_alone()
    search_gone("One Back with nothing written", back, at)
    written()
    keyboard_gone("The first Back with something written", back, NOTHING, ON_WEB)
    search_gone("The second Back", back, at)
    search_alone()
    search_gone("The Home button", lambda: touch("keyevent", "KEYCODE_HOME"), at)
    search_alone()
    search_gone("A touch outside with nothing written", outside, at)
    written()
    keyboard_gone("The first touch outside with something written", outside, NOTHING, ON_WEB)
    search_gone("The second touch outside", outside, at)
    with no_hold():
        search_alone()
        search_gone(f"Pulled down by {TO_CLOSE} dp from where it has nothing", lambda: stroke(on_veil(), TO_CLOSE), at)
        search_alone()
        field = centre(find(FIELD))
        search_gone(f"Pulled down by {TO_CLOSE} dp from its field", lambda: stroke(field, TO_CLOSE), at)
        written()
        row = centre(find(ON_WEB))
        search_gone(f"Pulled down by {TO_CLOSE} dp from what was found", lambda: stroke(row, TO_CLOSE), at)
    search_alone()
    field = find(FIELD)
    type_in(BOTH_KINDS)
    begin_to_scroll(field)
    if not wait(CLOCK[0], within=25):
        raise Unseen(f"{BOTH_KINDS} did not find {CLOCK[0]}. On the screen: {words()}")
    clock = centre(highest(CLOCK[0]))
    stops = lambda: adb("shell", "logcat -d -b events -s wm_on_stop_called").count(f"{APP}.MainActivity")
    stopped = stops()
    for _ in range(2):
        touch("swipe", *clock * 2, 60)
        if until(lambda: front() not in (APP, None), 15):
            break
    if front() != CLOCK[1]:
        raise Unseen(f"touched, {CLOCK[0]} did not open. In front: {front()}. On the screen: {words()}")
    # The search closes once the app has covered the Home, which Android says when it stops it: seconds later on a slow
    # machine. Back before then is a finger that thought better of it, and finds the search where it left it.
    if not until(lambda: stops() > stopped, 30):
        raise Unseen(f"{CLOCK[0]} is in front, and under it the Home was not seen to stop")
    # An app that is still starting may lose the key. It is pressed again only as long as that app is in front: a search
    # that had stayed open would be closed by it, and nobody would know.
    for _ in range(2):
        back()
        if until(lambda: front() == APP, 12):
            break
    if not on_screen(lambda: find("Cerca") == at and not find(FIELD), 20):
        raise Wrong(f"back from the app that was found there is not the Home. In front: {front()}. On the screen: {words()}")


def focus_stays():
    """What must not close it, nor take its keyboard away for good: a touch that has missed something by little, a finger
    that thinks better of pulling it down, one that goes up, Go with nothing written, the notifications pulled down over
    it, under which Android leaves the keyboard where it is, and the menu of an app, which sends it away: with Back that
    menu is closed, and the keyboard is there again.
    Who touches outside twice has the Home, and has opened nothing there. And from Android 17 on Back is a finger from the
    edge of the screen: with nothing written the keyboard begins to leave under it, and the search goes with that only if
    the finger is let go there, and not if it takes itself back to the edge."""
    global seen
    opened_more(2)
    home()
    button, behind = find("Cerca"), find(CALENDAR[0])
    if not behind:
        raise Unseen(f"{CALENDAR[0]} is not on the Home. On the screen: {words()}")
    search_alone(MOST_OPENED)
    apps, title = under(MOST_OPENED), find(MOST_OPENED)
    here = lambda *at: touch("swipe", *at * 2, 60)
    here(540, title[1] - dp(12))
    search_there("After a touch between the field and what is under it", FIELD, MOST_OPENED)
    # Two apps, in a row that has room for four.
    here(900, find(apps[0])[1] + dp(30))
    search_there("After a touch where the row has no app", FIELD, MOST_OPENED)
    with no_hold():
        stroke(on_veil(), TOO_LITTLE)
        search_there(f"Pulled down by {TOO_LITTLE} dp and let go", FIELD, MOST_OPENED)
        stroke(on_veil(), -TO_OPEN)
        search_there("After a finger that went up", FIELD, MOST_OPENED)
    touch("keyevent", "KEYCODE_ENTER")
    search_there("After Go with nothing written", FIELD, MOST_OPENED)
    type_in(NOTHING)
    # The last of the rows, once all have answered.
    last = MORE_FILES
    if not wait(NOTHING, ON_WEB, last, within=25):
        raise Unseen(f"{NOTHING} was typed, and there are not only the row of the web and the two that offer more. On the screen: {words()}")
    here(540, row_of(last)[3] + dp(16))
    search_there("After a touch a little under what was found", NOTHING, ON_WEB)
    home()
    search_alone(MOST_OPENED)
    adb("shell", "cmd statusbar expand-notifications")
    over = until(lambda: "NotificationShade" in adb("shell", "dumpsys window | grep mCurrentFocus="), 10)
    time.sleep(2)
    (OUT / "focus-stays-shade.png").write_bytes(adb("exec-out", "screencap", "-p", binary=True))
    adb("shell", "cmd statusbar collapse")
    seen = None
    search_there("With the notifications pulled down and gone again", FIELD, MOST_OPENED)
    home()
    search_alone(MOST_OPENED)
    go(lambda: find(apps[0]) and tap(apps[0], ms=900), "Informazioni app")
    picture("focus-stays-menu")
    back()
    search_there("With the menu of an app closed", FIELD, MOST_OPENED)
    # Over the keyboard, and under the finger there is the icon of an app of the Home.
    gap = two_touches((centre(behind)[0], behind[1] + dp(16)))
    try:
        if not on_screen(lambda: find("Cerca") == button and not find(FIELD), 12):
            raise Wrong(f"with two quick touches outside there is not the Home. On the screen: {words()}")
        time.sleep(3)
        if front() != APP:
            raise Wrong(f"the second of two quick touches outside opened an app of the Home: {front()}")
    except Wrong:
        soon(gap)
        raise
    said_so = f"the second of two touches came {gap} ms after the first was over"
    said_so += "; the notifications came over it, and went" if over else "; the notifications were not seen to come over it"
    if int(adb("shell", "getprop", "ro.build.version.sdk").strip() or 0) < 37:
        return said_so
    search_alone(MOST_OPENED)
    at_edge(("DOWN", 2), ("MOVE", 60), ("MOVE", 160), ("MOVE", 300))
    (OUT / "focus-stays-gesture.png").write_bytes(adb("exec-out", "screencap", "-p", binary=True))
    at_edge(("MOVE", 120), ("MOVE", 4), ("UP", 4))
    search_there("After Android's way back was begun, and taken back,", FIELD, MOST_OPENED)
    at_edge(("DOWN", 2), ("MOVE", 60), ("MOVE", 160), ("MOVE", 300), ("UP", 300))
    if not on_screen(lambda: find("Cerca") == button and not find(FIELD), 15):
        # With the keyboard still there Android has not seen it as its way back at all.
        raise (Unseen if writing() else Wrong)(f"after Android's way back, from the edge, there is not the Home. On the screen: {words()}")
    if front() != APP:
        raise Wrong(f"Android's way back closed the search, and then something else: in front there is {front()}")
    return f"{said_so}; Android's way back from the edge was begun and taken back, and then let go"


def focus_keyboards():
    """Another keyboard in the place of the first, as with the key that goes from one to the other, or the one that listens.
    Android writes down which one it is, and only then takes the first off the screen: until the other comes there is none,
    and the search with nothing written in it is not over for that. This emulator has only one. Told of another, that is
    not there, it does the same up to that point: it writes it down, and takes the first away. After that the first is the
    one again, for the search opened anew, and Android's way back closes both."""
    global seen
    kept, another = "settings {} secure default_input_method", f"{APP}/.AnotherKeyboard"
    first = adb("shell", kept.format("get")).strip()
    home()
    at = find("Cerca")
    search_alone()
    try:
        adb("shell", f"{kept.format('put')} {another}")
        if not until(lambda: "InputMethod}" not in adb("shell", "dumpsys", "window", "windows"), 10):
            raise Unseen(f"told of another keyboard, Android did not take {first} off the screen")
        # For as long as a search that has no more to do would take to go.
        time.sleep(3)
        seen = None
        if adb("shell", kept.format("get")).strip() != another:
            raise Unseen(f"Android did not take the word for another keyboard, and has {adb('shell', kept.format('get')).strip()}")
        (OUT / "focus-keyboards-none.png").write_bytes(adb("exec-out", "screencap", "-p", binary=True))
        search_there("With the keyboard gone for another one", FIELD, keyboard=False)
    finally:
        adb("shell", f"{kept.format('put')} {first}")
    search_alone(fault=Unseen)
    search_gone("One Back, with the first keyboard there again", back, at)


def focus_list():
    """The other way in, the list of the apps pulled up: with something written there is what was found, and no other app.
    Back sends the keyboard away and the list stays, also with nothing written. And back from Android's question about the
    contacts there is the list again, with its words, and not the search alone."""
    opened_more(2)
    app_list()
    field = find(FIELD)

    def write():
        for _ in range(2):
            touch("swipe", *centre(field) * 2, 60)
            if until(writing, 10):
                return
        raise Unseen("the field of the list was touched, and the keyboard did not come")

    def all_apps(when):
        if not on_screen(lambda: find(FIELD) and find(CALENDAR[0]) and not find("Cerca"), 15):
            raise Wrong(f"{when} there is not the list of the apps. On the screen: {words()}")
        if find(MOST_OPENED):
            raise Wrong(f"{when} the list has {MOST_OPENED} over it")

    if not field:
        raise Unseen(f"the list of the apps has no field. On the screen: {words()}")
    write()
    keyboard_gone("Back with nothing written in the list", back, FIELD)
    all_apps("With the keyboard sent away")
    write()
    type_in(BOTH_KINDS)
    begin_to_scroll(field)
    if not wait(BOTH_KINDS, CLOCK[0], OF_ANDROID, CLEAR, within=25):
        raise Wrong(f"{BOTH_KINDS}, written in the list, did not find {CLOCK[0]} and something under {OF_ANDROID}. On the screen: {words()}")
    if find(CALENDAR[0]):
        raise Wrong(f"with {BOTH_KINDS} written in the list, {CALENDAR[0]} is still there")
    clear = centre(find(CLEAR))
    picture("focus-list-found")
    write()
    keyboard_gone("Back with something written in the list", back, BOTH_KINDS, CLOCK[0], field=field)
    write()
    go(lambda: touch("swipe", *clear * 2, 60), FIELD, fault=Wrong)
    all_apps(f"With {CLEAR} touched")
    if not writing():
        raise Wrong(f"{CLEAR} was touched in the list, and the keyboard went away")
    type_in(NOTHING)
    begin_to_scroll(field)
    if not wait(NOTHING, "Cerca anche nei contatti", within=20):
        raise Unseen(f"under {NOTHING} there is not the row that offers the contacts. On the screen: {words()}")
    no = lambda: next((box for id in ("permission_deny_button", "permission_deny_and_dont_ask_again_button") for box in views(resource_id=f"com.android.permissioncontroller:id/{id}")), None)
    for _ in range(2):
        on("Cerca anche nei contatti")()
        if until(no, 15):
            break
    else:
        raise Unseen(f"touched, the row did not bring Android's question. On the screen: {words()}")
    touch("swipe", *centre(no()) * 2, 60)
    if not on_screen(lambda: find(NOTHING) and find(ON_WEB) and not find("Cerca"), 25):
        raise Wrong(f"back from Android's question there is not the list with its words. In front: {front()}. On the screen: {words()}")
    go(on(CLEAR), FIELD, fault=Wrong)
    all_apps(f"Back from Android's question, with {CLEAR} touched,")


def focus_forgets():
    """Under the field there are the apps opened more and nothing else, and they are what there is now, also for whom is
    already there: one that is taken off the phone goes at once, and all of them once they are forgotten, on the page that
    says where to look. That page comes from the sign in the field, and leaves the search open behind it, with its keyboard
    once it is closed. Turned off is for Android the same as uninstalled."""
    opened_more(4)
    search_alone(MOST_OPENED)
    there, app = under(MOST_OPENED), settings()["home"]["dock"][3].split("/")[0]
    try:
        adb("shell", "pm", "disable-user", "--user", "0", app)
        if not on_screen(lambda: under(MOST_OPENED) == there[:3], 40):
            raise Wrong(f"{there[3]} is no longer on the phone, and under {MOST_OPENED} there is: {under(MOST_OPENED)}")
    finally:
        adb("shell", "pm", "enable", app)
    go(on(OPTIONS), "Cosa trova", fault=Wrong)
    bring("Dimentica")
    for _ in range(2):
        tap("Dimentica")
        if on_screen(lambda: not find("Dimentica"), 12):
            break
    else:
        raise Wrong(f"touched, Dimentica is still there. On the screen: {words()}")
    go(lambda: find("Chiudi") and tap("Chiudi"), FIELD, fault=Wrong)
    search_there("With the page that says where to look closed", FIELD)
    if find(MOST_OPENED):
        raise Wrong(f"they were forgotten, and under {MOST_OPENED} there is still: {under(MOST_OPENED)}")


# The panes of glass drawn while the search opens and then stands there: 2 or 3 in every run. One that was drawn again each
# time that the caret blinks would make twenty more.
STILL = 6
# And while it opens, three letters are typed, the keyboard goes, and a finger scrolls what they have found: 6. One that was
# drawn again at each step of that finger would make one more for each, and there are STEPS_SEEN at the least.
SCROLLED = 9
STEPS_SEEN = 5
# And for each frame while it is on its way between its button and its field: one, the glass that goes, and none while nothing
# moves. Opened with a touch there are two for some ten frames on a phone: the button too, which nobody sees any more, as it
# goes back to the size that it has without a finger. On 26 December 2026 that made from 0.59 to 0.84 in all, in eight counts,
# touched and under a finger, with Android 15 and with 17. With one more that is drawn again at each step, the pane of the
# dock, it was from 1.32 to 1.41. This is half way between the two.
ON_ITS_WAY = 1.08
# And with the search closed, while the light goes after a phone that turns: the two of the Home, its dock and the button, and
# two or three more as the recording begins. One of the search too would make three.
CLOSED = 2.5


def recorded(do, then=lambda: None, pace=None):
    """What the page of the measures says of the ten seconds for which it records, with something to [do] on the Home, and
    [then] something else once they are over, before the page is read. With a [pace] the apps move meanwhile (see moving):
    not before, as on the way to that page the Home is being changed, and never rests while things move."""
    def record():
        look()
        bring("Misure")
        go(lambda: tap("Misure"), "Registra 10 secondi", "Memoria in uso")
        with moving(pace) if pace else nullcontext():
            tap("Registra 10 secondi")
            # It begins when the page has gone.
            time.sleep(2)
            do()

    go(record, "Dieci secondi di Home", fault=Wrong, within=30)
    then()
    # Down to its last line.
    on_screen(lambda: find("Shader creati"))
    return measured()


def focus_still():
    """The search is opened with a touch, and stands still with nothing written in it, while the page of the measures
    records. All that changes then is the caret, which blinks twice a second, also here where nothing else moves: the Home
    is not worked out again for it, nor for the keyboard that comes, no shader is made, and the glass is not drawn again."""
    opened_more(4)
    home()
    at, there = centre(find("Cerca")), False

    def stand():
        nonlocal there
        touch("swipe", *at, *at, 60)
        there = until(writing, 5)
        (OUT / "focus-still-measured.png").write_bytes(adb("exec-out", "screencap", "-p", binary=True))

    frames, homes, tiles, panes, shaders = recorded(stand)
    said_so = f"{frames} frames: the Home worked out again {homes} times and its tiles {tiles}, {panes} panes of glass drawn, {shaders} shaders made"
    if homes > 1 or tiles > 1 or shaders or panes > STILL:
        raise Wrong(f"with the search open and still, myGlass did what it should not. {said_so}")
    if not there or frames < 4:
        raise Unseen(f"the search was not seen to open, or not to stand there with its caret, while it was measured. {said_so}")
    return said_so


def focus_scrolls():
    """What is found lies on a pane of glass, and its rows go up and down on it while it stays as it is: it is not drawn
    again for a finger that scrolls them, and nothing is worked out for that. With all of the screen larger, as a person
    can choose it in Android, there is not the room for them all."""
    opened_more(4)
    # myGlass has just started, and the search makes itself ready when it is opened the first time: until then it finds
    # less, which may have all the room that it needs. So it is opened once before, and has found all there is.
    search_alone()
    field = find(FIELD)
    type_in(BOTH_KINDS)
    begin_to_scroll(field)
    if not wait(CLOCK[0], OF_ANDROID, within=25):
        raise Unseen(f"{BOTH_KINDS} did not find {CLOCK[0]} and something under {OF_ANDROID}. On the screen: {words()}")
    home()
    adb("shell", "wm density 540")
    pictures, steps = [], 0

    def scroll():
        """A finger that goes by steps for as long as there is time. Each waits for the app to be done with the one before,
        which here is half a second or more: far up, and then down and up again, never back to where the list begins, or
        it would have the search in its hand. The two pictures are of the way up."""
        nonlocal steps
        begun, low, high = time.monotonic(), 1300, 900
        adb("shell", f"input swipe {at[0]} {at[1]} {at[0]} {at[1]} 60; sleep 0.7; input text {BOTH_KINDS}; input motionevent DOWN 540 {low}")
        for y in itertools.chain(range(low - 50, high - 1, -50), itertools.cycle((950, 1000, 1050, 1000, 950, 900))):
            if time.monotonic() - begun > 8:
                break
            adb("shell", f"input motionevent MOVE 540 {y}")
            steps += 1
            if steps in (2, 5):
                pictures.append(adb("exec-out", "screencap", binary=True))
        adb("shell", f"input motionevent UP 540 {high}")

    def colours(raw, box):
        """One point in nine of what a picture has in this box."""
        wide, high = struct.unpack("<II", raw[:8])
        first = len(raw) - wide * high * 4
        return [raw[at:at + 3] for y in range(box[1], box[3], 3) for x in range(box[0], box[2], 3) for at in [first + (y * wide + x) * 4]]

    def recording(raw):
        """There is the red point that is at the top while the page records."""
        return any(red > 180 and max(green, blue) < 120 for red, green, blue in colours(raw, (380, 130, 700, 200)))

    def climbed(before, after):
        """How much higher up the second picture has something that is written in the first, between the top of the pane and
        the keyboard, in pixels. Zero if it has nothing of that: there was nothing written there yet, or it is not the
        same, or it has not moved."""
        def strip(raw, top):
            return [sum(point) for point in colours(raw, (120, top, 900, top + 60))]

        for top in range(1040, 1290, 40):
            here = strip(before, top)
            ground = sorted(here)[len(here) // 2]
            if sum(abs(light - ground) > 120 for light in here) * 30 > len(here):
                for by in range(20, top - 860):
                    if sum(abs(one - other) > 120 for one, other in zip(here, strip(after, top - by))) * 100 < len(here):
                        return by
        return 0

    def as_it_was():
        """With all so large there is not always the room for the last lines of the page either. It keeps its numbers."""
        global seen
        seen = None
        adb("shell", "wm density reset")

    try:
        home()
        at = centre(find("Cerca"))
        frames, homes, tiles, panes, shaders = recorded(scroll, as_it_was)
    finally:
        as_it_was()
    for number, raw in enumerate(pictures, 1):
        (OUT / f"focus-scrolls-{number}.png").write_bytes(packed(raw))
    climb = climbed(*pictures) if len(pictures) == 2 else 0
    said_so = (f"{frames} frames, and {steps} steps of the finger, with the rows {climb} pixels higher up after the first five: the Home worked out"
               f" again {homes} times and its tiles {tiles}, {panes} panes of glass drawn, {shaders} shaders made")
    # The panes say something only of rows that scroll: where they can't, a finger that comes down has all the search in its
    # hand, and its glass is drawn at each step, as it has to be.
    if homes > 1 or tiles > 1 or shaders or climb and panes > SCROLLED:
        raise Wrong(f"while a finger scrolled what was found, myGlass did what it should not. {said_so}")
    if steps < STEPS_SEEN or not climb or not all(map(recording, pictures)):
        raise Unseen(f"what was found was not seen to scroll while it was measured (focus-scrolls-1.png, focus-scrolls-2.png). {said_so}")
    return said_so


# The search on its way: its button on the Home becomes its field, and the field its button.

def by_steps(start, *does):
    """A finger that comes down at a point, goes by steps, each so many dp down from there or up when less than zero, and
    leaves where the last one is. A text among them is something else for the phone to do then, such as to wait; one that
    is before all the steps is before the finger too. All of it is one command."""
    global seen
    seen = None
    (x, y), line, down, way = start, [], False, 0
    for one in does:
        if isinstance(one, str):
            line.append(one)
            continue
        if not down:
            line.append(f"input motionevent DOWN {x} {y}")
        down, way = True, one
        line.append(f"input motionevent MOVE {x} {y + dp(way)}")
    adb("shell", "; ".join([*line, f"input motionevent UP {x} {y + dp(way)}"]))


def over_keyboard(raw=None):
    """The colours of what is over the keyboard, whether that is there yet or not: it comes when it likes."""
    points = colours(raw)
    return points[:len(points) * 2 // 5]


def focus_moves():
    """The button of the search on its way to be the field, and back. First as the page of the measures records it, opened
    with a touch and closed with the Home button, and then in the hands of a finger that pulls the Home down, and the field
    after it: the Home goes and comes back and is not worked out again, no shader is made, and the glass that is drawn at
    each step is that of the one thing that moves. Then slower than on a phone, for the pictures: opened, closed, and
    opened again before it has got there."""
    # As for the group before.
    adb("shell", "settings put secure show_ime_with_hard_keyboard 1")
    opened_more(4)
    home()
    at = centre(find("Cerca"))
    beside, closed_look, looks = (150, at[1]), over_keyboard(), {}
    search_alone(MOST_OPENED)
    open_look = over_keyboard()
    home()

    def halfway(name):
        raw = adb("exec-out", "screencap", binary=True)
        looks[name] = over_keyboard(raw)
        (OUT / f"focus-moves-{name}.png").write_bytes(packed(raw))

    def touched():
        touch("swipe", *at, *at, 60)
        time.sleep(3)
        halfway("touched")
        touch("keyevent", "KEYCODE_HOME")
        time.sleep(2.5)

    def pulled():
        by_steps(beside, 20, 45, 70, 100, TO_OPEN)
        time.sleep(1.5)
        halfway("pulled")
        by_steps(on_veil(), 20, 60, 100, 160, TO_CLOSE)
        time.sleep(1.5)

    said, faults, unseen = [], [], []
    for name, do in (("touched", touched), ("pulled", pulled)):
        frames, homes, tiles, panes, shaders = recorded(do, pace=3)
        said.append(f"{name}: {frames} frames, the Home worked out again {homes} times and its tiles {tiles}, {panes} panes of glass drawn, {shaders} shaders made")
        if homes > 1 or tiles > 1 or shaders or panes > frames * ON_ITS_WAY:
            faults.append(name)
        # There is no time then to ask uiautomator what is on the screen: its colours say whether it was the search.
        if frames < 4 or name not in looks or apart(looks[name], open_look) > apart(looks[name], closed_look):
            unseen.append(name)
        home()
    with moving(20):
        touch("swipe", *at, *at, 60)
        burst("focus-moves-opens", 9)
        time.sleep(2)
        touch("keyevent", "KEYCODE_HOME")
        burst("focus-moves-closes", 5)
        # Its button is not there yet, but it is touched where it was.
        touch("swipe", *at, *at, 60)
        burst("focus-moves-again", 6)
    search_there("Touched again on its way back", FIELD, MOST_OPENED)
    home()
    said_so = "; ".join(said)
    if faults:
        raise Wrong(f"while the search was on its way, myGlass did what it should not ({', '.join(faults)}). {said_so}")
    if unseen:
        raise Unseen(f"the search was not seen to open while it was measured ({', '.join(unseen)}). {said_so}")
    return said_so


def focus_early():
    """Who closes the search and goes on at once wants the Home, and what a finger brings from there: the list of the apps
    if it goes up, and the search with its keyboard if it goes down, every time and not only the first. That finger is on
    the screen before the search is gone, and has to do nothing again. The apps move six times slower than on a phone: here
    a finger that is as quick as a person's comes in time only so. And it comes down where there was no keyboard: that has its
    window for some seconds more, and every touch there."""
    opened_more(2)
    home()
    beside, still, came = on_veil(), colours(), []
    kept = "/data/local/tmp/early.raw"

    def early(way):
        """The search closed, and a finger that goes this way: a little at once, and the rest when the search is gone."""
        search_alone()
        rest = [way * step // 10 for step in range(1, 11)]
        by_steps(beside, "input keyevent KEYCODE_HOME", "sleep 0.4", rest[0], f"screencap {kept}", "sleep 3", *rest[1:], "sleep 0.3")
        raw = adb("exec-out", "cat", kept, binary=True)
        (OUT / f"focus-early-{len(came) + 1}.png").write_bytes(packed(raw))
        came.append(apart(colours(raw), still))

    try:
        with moving(6):
            for turn in ("first", "second"):
                early(-TO_CLOSE)
                if not on_screen(in_list, 15) or not find(FIELD) or not find(CALENDAR[0]):
                    raise Wrong(f"the {turn} time that the search was closed and a finger went up at once, there is not the list of the apps. On the screen: {words()}")
                if writing():
                    raise Wrong(f"the {turn} time that the search was closed and a finger went up at once, there is the keyboard over the list")
                home()
                early(TO_CLOSE)
                search_there(f"The {turn} time that it was closed and a finger went down at once", FIELD, MOST_OPENED)
    except Wrong:
        if came[-1] < 2:
            raise Unseen(f"the finger came when the search was gone already: the screen was {came[-1]:.1f} apart from the Home. On the screen: {words()}")
        raise
    finally:
        adb("shell", "rm", "-f", kept)
        home()
    if min(came) < 2:
        raise Unseen(f"a finger came when the search was gone already: the screen was so far apart from the Home, each time: {came}")
    return f"as each finger came the screen was {', '.join(f'{one:.0f}' for one in came)} apart from the Home"


def focus_closed():
    """With the search closed nothing of it is drawn, though all of it is there, ready to come. The phone turns in the hand
    while the page of the measures records, and the light goes after it: at each frame the glass that is drawn is that of
    the Home, and no more."""
    home()
    was = re.search(r"acceleration = (\S+)", emulator("sensor", "get", "acceleration"))

    def turn():
        for way in (4, -4) * 3:
            emulator("sensor", "set", "acceleration", f"{way}:8:3")
            time.sleep(1)

    try:
        frames, homes, tiles, panes, shaders = recorded(turn)
    finally:
        emulator("sensor", "set", "acceleration", was[1] if was else "0:9.8:0")
    said_so = f"{frames} frames: the Home worked out again {homes} times and its tiles {tiles}, {panes} panes of glass drawn, {shaders} shaders made"
    if homes > 1 or tiles > 1 or shaders or panes > frames * CLOSED:
        raise Wrong(f"with the search closed and the phone turning in the hand, myGlass did what it should not. {said_so}")
    if frames < 8 or panes < frames:
        raise Unseen(f"the light was not seen to go after the phone while it was measured. {said_so}")
    return said_so


def meanwhile(line, more):
    """The pictures of the screen that the phone takes by itself, one right after the other, from before it does this until it
    has so many more. Asked for from here, the first would come when what a touch sets off can be over."""
    global seen
    seen = None
    one, done = "/data/local/tmp/meanwhile", "/data/local/tmp/meanwhile-done"
    taken = adb("shell", f"rm -f {one}-*; (sleep 0.5; {line}; touch {done}) & all=0; left={more}; while [ $left -gt 0 ] && [ $all -lt 40 ]; do"
                         f" all=$((all + 1)); screencap {one}-$all; [ -e {done} ] && left=$((left - 1)); done; wait; echo $all")
    pictures = [adb("exec-out", "cat", f"{one}-{number}", binary=True) for number in range(1, int(taken.split()[-1]) + 1)]
    adb("shell", f"rm -f {one}-*")
    return pictures


def with_room(seconds):
    """Waits, if the minute of the emulator has less than so many [seconds] left. At its end the large clock of the first
    Home goes on by a minute, and that alone puts a picture of the Home 2 to 4 apart from one of the minute before."""
    left = 60 - int(adb("shell", "date +%S").strip())
    if left < seconds:
        time.sleep(left + 1)


def focus_unmoved():
    """Who has Android take the movements away has none of this one either: there is the button or the field in its place,
    and never something between the two. It is so in the emulator from the start. A movement would be over in half a second:
    the phone takes the pictures by itself, from before the touch, and opens and closes the search twice.

    The pictures of a way are measured against the first and the last of them, which are the one it comes from and the one it
    goes to as they are then, and a way begins in a minute that has room for all of them: the clock of the Home goes on now
    and then. Measured against a Home taken once at the beginning, on 26 December with Android 17 all the 19 pictures of the
    Home that came after its minute had gone on were taken for something between the two."""
    off = adb("shell", "settings get global animator_duration_scale").strip()
    if not re.fullmatch(r"0(\.0*)?", off):
        raise Unseen(f"here Android has not taken the movements away: animator_duration_scale is {off}")
    opened_more(4)
    home()
    at = centre(find("Cerca"))
    take = lambda: over_keyboard(adb("exec-out", "screencap", binary=True))
    closed_look = take()
    search_alone(MOST_OPENED)
    open_look = take()
    home()
    # Two pictures of the same in the same minute are as good as one. Of those on their way, with a search that moved all the
    # same (a trial, Android 15), the nearest to the one or the other was 6 apart.
    near = 1.5
    told, between, unseen = [], [], []
    for turn in (1, 2):
        for way, line, ends in (
            ("opens", f"input swipe {at[0]} {at[1]} {at[0]} {at[1]} 60", (closed_look, open_look)),
            ("closes", "input keyevent KEYCODE_HOME", (open_look, closed_look)),
        ):
            # A way has some ten pictures, and forty at the most: it is over in a few seconds.
            with_room(20)
            pictures = meanwhile(line, 8)
            looks = [over_keyboard(raw) for raw in pictures]
            first, last = looks[0], looks[-1]
            far = [(apart(look, first), apart(look, last)) for look in looks]
            before, after = (sum(both[which] <= near for both in far) for which in (0, 1))
            told.append(f"{way}, {before} pictures of before and {after} of after")
            for number, both in enumerate(far, 1):
                if min(both) > near:
                    between.append((way, tuple(round(one, 1) for one in both)))
                    (OUT / f"focus-unmoved-{way}-{turn}-{number}.png").write_bytes(packed(pictures[number - 1]))
            # Which of the two the first and the last are says the look of each, whatever the clock has on it: those are some
            # 30 apart.
            if not (apart(first, ends[0]) < apart(first, ends[1]) and apart(last, ends[1]) < apart(last, ends[0])):
                unseen.append(way)
            if way == "opens" and not until(writing, 10):
                raise Unseen("its button was touched, and the search did not open")
        # The window of the keyboard is there for some seconds more, and a touch on the button would be for that.
        time.sleep(5)
    said_so = "; ".join(told)
    if between:
        raise Wrong(f"with the movements taken away the search was seen on its way: {len(between)} pictures of neither the button nor the field, so far apart from the one before and the one after: {between}. {said_so}")
    if unseen:
        raise Unseen(f"the pictures don't go from the one to the other ({', '.join(unseen)}). {said_so}")
    return said_so


# What the search finds that is of other apps: the songs of the phone, and the conversations that an app tells Android
# about. No app of the emulator has any, so there is the friend (tools/friend): the Preview compiles it, and signs it with
# the key of the myGlass that it tries.

FRIEND = Path(os.environ.get("FRIEND", "friend.apk"))
FRIENDLY = "io.github.sirionero.myglass.friend"
IN_APPS, IN_CHATS, IN_MUSIC, IN_FILES = "Dentro le app", "Conversazioni", "Musica", "File"
# Its conversations. The first is published three times over, the second with a picture that is far too large, and the
# third is only kept by Android, for a notification. And what it does that is no conversation.
CHATTING = "Zoe Prova", "Olmo Prova", "Ines Prova"
DOING = "New note"
# A song, who made it, whom nothing else here is called, and its record; the file that it is in; one in no folder, that does
# not say its record, and who made that; what a song is called that says nothing of itself; and what only sounds like one, a
# recording and a voice in the folder of a chat.
SONG, MAKER, RECORD, SONG_FILE = "Onde corte", "Zufoli di Prova", "Primo album", "onde.mp3"
BARE_SONG, BARE_MAKER = "Bonaccia", "Zufoli soli"
NO_WORDS = "Pioggia in prova"
VOICES = "Intervista in prova.mp3", "Vocale in prova.mp3"
# What the page that says where to search says of the music, and what of the permission as long as it needs one.
SONGS_SAID, ALLOW_THERE = "Le canzoni salvate sul telefono, per titolo, artista e album", "Lo permetti nella pagina di Android"
# The folder that Android gives the friend for what its chats receive: there is the voice.
FRIENDS_MEDIA = f"/sdcard/Android/media/{FRIENDLY}/Voice Notes"


def put_app(file, name):
    """An app that is not myGlass, on the phone with all that it asks of Android."""
    done = subprocess.run(["adb", "install", "-r", "-g", str(file)], capture_output=True, text=True, timeout=120)
    if "Success" not in done.stdout:
        raise Unseen(f"Android refused {name}: {(done.stdout + done.stderr).strip()[-300:]}")


def a_friend():
    """The friend is on the phone, and has told Android about its conversations."""
    put_app(FRIEND, "the friend")
    friend_says()


# What the friend has published when it is opened: as many apps do, as Telegram does, and as Telegram with a passcode of
# its own. Each time there is also Ines, of whom Android has only what it keeps for her message.
FRIEND_TELLS = {
    None: {"zoe", "zoe-again", "zoe-too", "olmo", "note"},
    "telegram": {"note", "ines-share", "zoe-share"},
    "telegram-locked": {"note"},
}


def friend_says(like=None):
    """The friend is opened, and tells Android about its conversations, as an app of messages does each time. Of Ines it
    takes back what it had told, a moment after it has said that she has written: then only Android has her."""
    adb("shell", "am", "start", "-W", "-n", f"{FRIENDLY}/.FriendActivity", *(["--es", "like", like] if like else []))
    signs = lambda: shortcuts_of(FRIENDLY)
    published = lambda: {id for id, sign in signs().items() if "Dyn" in sign}
    if not until(lambda: published() == FRIEND_TELLS[like] and "ines" in signs(), 40):
        raise Unseen(f"the friend, as {like or 'many apps'}, did not publish {', '.join(sorted(FRIEND_TELLS[like]))}. Android has of it: {signs()}")


def mp3(title="", maker="", record="", cover=b""):
    """Two seconds in which nothing is heard, and at their beginning what a song says of itself, if it says anything."""
    def frame(kind, content):
        return kind + struct.pack(">I", len(content)) + bytes(2) + content

    words = b"".join(frame(kind, b"\1" + said.encode("utf-16")) for kind, said in ((b"TIT2", title), (b"TPE1", maker), (b"TALB", record)) if said)
    if cover:
        words += frame(b"APIC", b"\0image/png\0\3\0" + cover)
    head = b"ID3\3\0\0" + bytes(len(words) >> by & 127 for by in (21, 14, 7, 0)) + words if words else b""
    # 128 kbit a second and 44100 samples: four bytes that say so for each 417, and in the others nothing, which is silence.
    return head + (b"\xff\xfb\x90\x00" + bytes(413)) * 78


def some_songs():
    """A song with its cover, one in no folder, one that says nothing of itself, and what only sounds like one, which Android
    has among its music too if it is in the folder of a chat."""
    with tempfile.TemporaryDirectory() as folder:
        cover, file = Path(folder) / "cover.png", Path(folder) / "song.mp3"
        flat_picture(cover, 300, 300, [(MOST, 60), (REST, 40)])
        for path, said in {
            f"/sdcard/Music/Zufoli/{SONG_FILE}": (SONG, MAKER, RECORD, cover.read_bytes()),
            f"/sdcard/{BARE_SONG}.mp3": (BARE_SONG, BARE_MAKER),
            f"/sdcard/Music/{NO_WORDS}.mp3": (),
            f"/sdcard/Recordings/{VOICES[0]}": (),
            f"{FRIENDS_MEDIA}/{VOICES[1]}": (),
        }.items():
            file.write_bytes(mp3(*said))
            adb("shell", f"mkdir -p {shlex.quote(os.path.dirname(path))}")
            adb("push", str(file), path)
    adb("shell", "content call --uri content://media --method scan_volume --arg external_primary")
    titles = {f"title={title}" for title in (SONG, BARE_SONG, NO_WORDS, *(voice[:-4] for voice in VOICES))}
    listed = lambda: set(re.findall(r"title=.*", adb("shell", "content query --uri content://media/external/file --projection title")))
    if not until(lambda: titles <= listed(), 30):
        raise Unseen(f"Android's list of the files does not have {', '.join(titles - listed())}, that was put there")


def turned(place, group, wanted):
    """The switch of this place, on the page that says where to search, touched until what is saved has it on or off."""
    bring(place)
    for _ in range(2):
        tap(place)
        if until(lambda: looks().get(group) == wanted, 8):
            return
    raise Wrong(f"{place} was turned {'on' if wanted else 'off'}, and what is saved is {looks()}")


def turned_on(*places):
    """Those of these places on that page, all of them in sight, that have their switch on."""
    on = views(package=APP, checkable="true", checked="true")
    at = {place: centre(find(place)) for place in places if find(place)}
    if len(at) < len(places):
        raise Unseen(f"on the page there is not all of {', '.join(places)}. On the screen: {words()}")
    return [place for place, (x, y) in at.items() if any(box[0] <= x <= box[2] and box[1] <= y <= box[3] for box in on)]


def page_shut(typed, *texts):
    """That page closed, and what the search under it finds now for these letters. From the sign at the end of the field, which
    is there only as long as nothing is written, they are written again; from a row of the results they are still in the field."""
    for _ in range(2):
        if find("Chiudi"):
            tap("Chiudi")
        if on_screen(lambda: not find("Chiudi") and (find(FIELD) or find(typed)), 15):
            break
    else:
        raise Wrong(f"the page of the search was closed, and the search is not under it. On the screen: {words()}")
    if find(FIELD):
        found_for(typed, *texts)
    elif not wait(*texts, within=20):
        raise Wrong(f"{typed} did not find {' and '.join(text for text in texts if not find(text))}. On the screen: {words()}")


def music_files():
    """The music alone is turned on, on the page that says where to search, and allowed on Android's page for the files. A
    song is found by who made it, with its name, that and its record, and a touch opens the player. Then the files are
    turned on too, with no more questions: what only sounds is among them, and a song is not there a second time. Go on
    the keyboard, with that song at the top, neither plays it nor opens the row of the web under it: the keyboard goes, and
    what was found is there."""
    maker = MAKER.split()[0].lower()
    some_songs()
    look_for(maker, MORE_FILES)
    if find(SONG):
        raise Wrong("a song is found before anybody has allowed the files")
    where_to_look()
    bring(IN_MUSIC)
    if not find(f"{SONGS_SAID}. {ALLOW_THERE}."):
        raise Wrong(f"the page does not say of the music that Android has to allow it. On the screen: {words()}")
    switch = lambda **more: views(package="com.android.settings", checkable="true", **more)
    for _ in range(2):
        tap(IN_MUSIC)
        if until(switch, 20):
            break
    else:
        raise Wrong(f"{IN_MUSIC} was turned on, and Android's page about the files is not there. In front: {front()}. On the screen: {words()}")
    for _ in range(2):
        if switch(checked="false"):
            touch("swipe", *centre(switch(checked="false")[0]) * 2, 60)
        if until(lambda: switch(checked="true"), 12):
            break
    else:
        raise Unseen(f"the switch of Android's page did not turn. On the screen: {words()}")
    touch("keyevent", "KEYCODE_BACK")
    if not wait("Cosa trova", IN_MUSIC, within=25) or not turned_on(IN_MUSIC) or looks() != {"Music": True}:
        raise Wrong(f"the music was allowed, and it is not on: {looks()}. On the screen: {words()}")
    if not find(SONGS_SAID):
        raise Wrong(f"the music is allowed, and the page still says more of it than what it finds. On the screen: {words()}")
    picture("music-files-page")
    # Further down, where the screen may not reach.
    bring(IN_FILES)
    if turned_on(IN_FILES):
        raise Wrong(f"only the music was turned on, and the files are on too: {looks()}. On the screen: {words()}")
    # Where a song does not say its record Android says the folder: of the one in none that is a number, which is not shown.
    page_shut(maker, IN_MUSIC, SONG, f"{MAKER} · {RECORD}", BARE_SONG, BARE_MAKER, on_web(maker), FILES_TOO)
    if find(IN_FILES):
        raise Wrong(f"only the music is on, and there are files. On the screen: {words()}")
    picture("music-files-found")
    # Their list is read for the first time for these letters. Where that takes longer than the others wait for it, as here now
    # and then, the songs are under the row of the web, and stay there. But not once it has been read.
    under_the_web = lambda: centre(find(SONG))[1] > centre(find(on_web(maker)))[1]
    if under_the_web():
        look_for(maker, SONG, on_web(maker))
        if under_the_web():
            raise Wrong("the songs that were found are under the row of the web, as if they had come late, and their list had been read already")
    player = who_opens("-a", "android.intent.action.VIEW", "-t", "audio/mpeg", "-d", "content://media/external_primary/audio/media/1")
    opens("In the results", "music-files-open", on(SONG), player)

    look_for("prova", IN_MUSIC, SONG, NO_WORDS)
    if any(map(find, VOICES)):
        raise Wrong(f"what somebody recorded or said is among the songs. On the screen: {words()}")
    if find("Music"):
        raise Wrong(f"under a song that says nothing of itself there is the folder that every phone has. On the screen: {words()}")
    where_to_look()
    turned(IN_FILES, "Files", True)
    if front() != APP:
        raise Wrong(f"the files were allowed already, and with them turned on {front()} is in front")
    page_shut("prova", IN_MUSIC, SONG, NO_WORDS, IN_FILES, *VOICES)
    if find(SONG_FILE) or find(f"{NO_WORDS}.mp3"):
        raise Wrong(f"a song is there twice, among the files too. On the screen: {words()}")
    picture("music-files-apart")

    look_for(maker, IN_MUSIC, SONG, read=False)
    field = find(maker)
    picture("music-files-typed")
    adb("shell", "am", "force-stop", player)
    keyboard_gone("Go on the keyboard, with a song at the top", lambda: touch("keyevent", "KEYCODE_ENTER"), maker, IN_MUSIC, SONG, on_web(maker), field=field)
    picture("music-files-go")
    if front() != APP or adb("shell", "pidof", player).strip():
        raise Wrong(f"Go on the keyboard, with a song at the top, opened something. In front: {front()}. The process of {player}: {adb('shell', 'pidof', player).strip() or 'none'}")
    return f"A song opens in {player}"


def chats():
    """The conversations of the friend are under their own name, and not among what the apps do. Each is there once: the
    one that is published three times, the one whose picture is far too large, and the one that Android only keeps, which a
    touch opens. Go on the keyboard opens one too. The picture that is only an address is not asked for by myGlass, that
    would have to read all of it, while the friend would know that somebody types. With Android 17 its own Home asks.
    Then the friend is as Telegram, that publishes no conversation: who has written is there, only from what Android keeps.
    With a passcode in there it publishes nobody at all, and then Android's is not shown either."""
    before = running()
    rows = lambda: {name: sum(name in names for names, _ in screen()) for name in CHATTING}
    look_for("prova", IN_CHATS, *CHATTING)
    there = rows()
    if set(there.values()) != {1} or find("Zoe P.") or find(IN_APPS):
        raise Wrong(f"each conversation is to be there once, by its whole name and only as a conversation: {there}. On the screen: {words()}")
    picture("chats-found")
    look_for(DOING.lower(), IN_APPS, DOING)
    if find(IN_CHATS):
        raise Wrong(f"{DOING} is something that the friend does, and there are conversations. On the screen: {words()}")
    picture("chats-doing")
    look_for("ines", IN_CHATS, CHATTING[2])
    go(on(CHATTING[2]), f"Chat with {CHATTING[2]}", fault=Wrong)
    look_for("zoe", IN_CHATS, CHATTING[0], read=False)
    picture("chats-typed")
    go(lambda: touch("keyevent", "KEYCODE_ENTER"), f"Chat with {CHATTING[0]}", fault=Wrong)
    shown = {}
    for like in ("telegram", "telegram-locked"):
        friend_says(like)
        # What takes longer to find is there too: by then the conversations have long been looked through.
        look_for("prova", IN_MUSIC, SONG)
        picture(f"chats-{like}")
        shown[like] = rows()
    # As before, for the checks after this one: only then is it said what was wrong.
    friend_says()
    # The first of them has not written: there is only the one to share with, among what the app does.
    if shown != {"telegram": dict(zip(CHATTING, (1, 0, 1))), "telegram-locked": dict.fromkeys(CHATTING, 0)}:
        raise Wrong(f"who has written is to be found as long as the friend is as Telegram, and not when that has a passcode: {shown} (chats-telegram.png, chats-telegram-locked.png)")
    not_asked_for()
    if running() != before:
        raise Wrong(f"the process of myGlass was {before}, and is {running()}")


def not_asked_for():
    """The friend writes in the log who asks for a picture of which it gave only the address."""
    asked = re.findall(rf"The picture \d+ is asked for by {re.escape(APP)}\s*$", adb("shell", "logcat", "-d", "-s", "Friend"), re.M)
    if asked:
        raise Wrong(f"the picture that is only an address was asked for: {asked}")


def chats_home():
    """The conversation whose picture is only an address, on the Home as a copy brings it, and in the menu of its app. It has
    the icon of the app, and its picture is not asked for: it would be read whole in there, at every start, and take the
    Home with it."""
    home()
    saved = settings()
    app, chat = f"{FRIENDLY}/.FriendActivity#0", f"{FRIENDLY}/shortcut:olmo#0"
    spare = [tile for tile in saved["home"]["tiles"] if tile.get("app") and not tile.get("page")]
    if len(spare) < 2:
        raise Unseen(f"the first page has not two apps to write them in place of: {[tile.get('app') for tile in saved['home']['tiles']]}")
    spare[0]["app"], spare[1]["app"] = app, chat
    start_with(saved)
    home()
    name = CHATTING[1].split()[0]
    if not wait("Cerca", "Friend", of_app(name, "Friend"), within=20) or not until(lambda: counted(FRIENDLY) == {"olmo"}, 30):
        raise Wrong(f"{name} is not on the Home, or Android does not count that: {counted()}. On the screen: {words()}")
    if not until(lambda: chat in pin_kept()[0], 20):
        raise Wrong(f"myGlass does not keep the name of {name}: {pin_kept()}")
    # Android was asked for all that it has of it before that was kept.
    not_asked_for()
    picture("chats-home-icon")
    held_menu("Friend", "Informazioni app")
    if not on_screen(lambda: name in [row for row, _ in menu_rows()], 20):
        raise Wrong(f"{name} is not in the menu of the friend: {[row for row, _ in menu_rows()]}")
    picture("chats-home-menu")
    not_asked_for()
    if pin_kept()[1]:
        raise Wrong(f"{name} has no picture that may be read, and there is one: {pin_kept()}")


def sources_off():
    """A source turned off on that page finds nothing any more for the same letters, typed again as soon as the page is
    closed. The conversations are not among what the apps do either; a song is a file again. Turned on once more they are all
    back, and the search was never left."""
    look_for("prova", IN_CHATS, *CHATTING, IN_MUSIC, SONG)
    where_to_look()
    turned(IN_CHATS, "Chats", False)
    turned(IN_MUSIC, "Music", False)
    picture("sources-off-page")
    # With the music off a song is among the files, by what it is called as one: who made the other song is known only while the
    # music is on. That row is waited for before anything that is not to be there is looked for: the first screen with the
    # letters may come before the rows, and then nothing would be seen of what was left on by mistake.
    page_shut("prova", IN_FILES, f"{NO_WORDS}.mp3")
    left = [text for text in (IN_CHATS, *CHATTING, IN_APPS, IN_MUSIC, SONG) if find(text)]
    if left:
        raise Wrong(f"with the conversations and the music turned off, there is still {', '.join(left)}")
    picture("sources-off-found")
    where_to_look()
    turned(IN_CHATS, "Chats", True)
    turned(IN_MUSIC, "Music", True)
    page_shut("prova", IN_CHATS, *CHATTING, IN_MUSIC, SONG)


# What sources_themes looks at: the name of its pictures, the theme, the photo behind it, and how large the letters are.
SOURCES_ON = (("light", "light", None, 1.0), ("dark", "dark", None, 1.0), (PAPER, PAPER, None, 1.0),
              ("light-on-a-dark-photo", "light", "night.png", 1.0), ("letters-200", "light", "night.png", 2.0))


def sources_themes():
    """Pictures, to be looked at: conversations, somebody of the address book, songs and files that are found for the same
    word, with the keyboard and without, on a light, a dark and a white ground, and with the light theme over a dark photo.
    There with letters twice as large too, where all that does not fit at once: it is scrolled, and so is the page that says
    where to search. What it looks in is allowed by the short way."""
    a_person()
    some_songs()
    folder = os.path.dirname(LOOKS)
    adb("shell", f"pm grant {APP} android.permission.READ_CONTACTS; appops set --uid {APP} MANAGE_EXTERNAL_STORAGE allow")
    adb("shell", f"cat > {LOOKS}; chown $(stat -c %U:%G {folder}) {LOOKS}; chcon $(stat -c %C {folder}) {LOOKS}",
        input=json.dumps({"groups": {"People": True, "Music": True, "Files": True}}))
    put_photos()
    first, larger = settings(), "settings put system font_scale {}"
    try:
        for name, id, behind, letters in SOURCES_ON:
            large = letters > 1
            if large:
                adb("shell", larger.format(letters))
                time.sleep(3)
            start_with({**first, "theme": id, "photo": behind})
            look_for("prova", IN_CHATS, *(() if large else CHATTING), read=False)
            # As long as it is known: with the caret there, after the picture the screen may not rest enough to be read again.
            field = find("prova")
            picture(f"sources-themes-{name}-typed")
            begin_to_scroll(field)
            if not large and not wait(PERSON, IN_MUSIC, SONG, IN_FILES, within=20):
                raise Unseen(f"there is not somebody, a song and a file together. On the screen: {words()}")
            picture(f"sources-themes-{name}-found")
            if large:
                with no_hold():
                    bring(VOICES[0])
                    picture(f"sources-themes-{name}-more")
                    where_to_look(fault=Unseen)
                    bring(IN_MUSIC)
                    picture(f"sources-themes-{name}-page")
    finally:
        adb("shell", larger.format(1.0))
        time.sleep(3)
        start_with(first)
        home()


# What people write: the text messages of the phone, and the messages that are in the notifications of any app. Nobody here is
# anybody. In the text messages there are no digits: what looks like a code Android hides for hours from who only reads them.
IN_TEXTS, IN_NOTICES = "SMS", "Tra le notifiche"
MORE_TEXTS, MORE_NOTICES = "Cerca anche negli SMS", "Cerca anche tra le notifiche"
STUCK, ALLOW_LIMITED = "Android non lo permette ancora: tocca per vedere cosa puoi fare", "Allow restricted settings"
TEXTED = {
    "5550101": "Al molo dopo la regata", "5550102": "Porta le vele nuove", "5550103": "La cena si fredda",
    "5550104": "Il gatto dorme sul tetto", "5550105": "Ho finito il pane", "5550106": "Passa a prendermi in stazione",
    "5550107": "Stasera niente vento", "5550108": "Serve altra vernice", "5550109": "Arrivo tra poco",
    "5550110": "Compra il sale grosso", "5550111": "Domani pulisco lo scafo",
    "5550112": "Ieri sera dal terrazzo, con tutti gli altri, abbiamo visto il faro acceso",
}
RACE = "5550101", TEXTED["5550101"]
# What the friend is written (tools/friend, Writer.kt): in a conversation that Android knows of, in one that nobody knows of, and
# with little said of it. And the numbers of its notifications, with what stands for others and what nobody wrote.
OLMO, ELIA, BANK = ("Olmo Prova", "Si parte dal molo vecchio"), ("Elia Prova", "Al molo ci porta il fornaio"), ("Banca Prova", "Il codice per il molo scade")
FRIEND_HAS, ELIA_IS, POISON_IS, COPY_IS = {2, 3, 4, 5, 6}, 3, 7, 8
# Notices of a group, that nobody wrote: Android's shade gets the first nine of a group ready to be seen, and doesn't read the others.
CROWD_IS = set(range(20, 32))
SUMMARY, NEWS = "2 messaggi", "Avviso"
# One that comes later as a text message, and that the friend has a notification of.
LATE = "5550113", "Il pontile resta chiuso"
LISTENS = f"{APP}/{APP}.notices.Listener"


def looks_in(**said):
    """Where the search looks, written by hand, and myGlass started again to read it."""
    folder = os.path.dirname(LOOKS)
    adb("shell", f"cat > {LOOKS}; chown $(stat -c %U:%G {folder}) {LOOKS}; chcon $(stat -c %C {folder}) {LOOKS}", input=json.dumps(said))
    restart()


def texted(said):
    """These text messages come to the phone, each from its number: {number: words}. The app that takes them has what it needs, as
    on a phone where it was opened once, and what it says of them doesn't come down over the screen."""
    if MESSAGES[1] not in adb("shell", "cmd role get-role-holders android.app.role.SMS"):
        adb("shell", f"cmd role add-role-holder android.app.role.SMS {MESSAGES[1]}")
    for permission in ("READ_SMS", "RECEIVE_SMS", "READ_PHONE_STATE", "READ_CONTACTS", "POST_NOTIFICATIONS"):
        adb("shell", "pm", "grant", MESSAGES[1], f"android.permission.{permission}")
    adb("shell", "settings put global heads_up_notifications_enabled 0")
    answers = {emulator("sms", "send", number, one) for number, one in said.items()}
    there = lambda: set(re.findall(r"body=(.*)", adb("shell", "content query --uri content://sms/inbox --projection body")))
    if not until(lambda: set(said.values()) <= {one.strip() for one in there()}, 60):
        raise Unseen(f"the emulator was told to receive {len(said)} text messages, and answered {sorted(answers)}: Android has {sorted(there())}")


def noticed(package):
    """The numbers of the notifications that are there of an app, as it calls them."""
    said = adb("shell", "dumpsys", "notification", "--noredact")
    return {int(id) for id in re.findall(rf"NotificationRecord\(\S+ pkg={re.escape(package)} \S+ id=(\d+)", said)}


def writes(what, there, gone=frozenset()):
    """People write to the friend, or what they wrote goes, with what is on the screen left as it is."""
    adb("shell", "am", "broadcast", "-f", "32", "-n", f"{FRIENDLY}/.Writer", "--es", "writes", what)
    if not until(lambda: set(there) <= noticed(FRIENDLY) and not set(gone) & noticed(FRIENDLY), 25):
        raise Unseen(f"the friend was told {what}, and its notifications are {sorted(noticed(FRIENDLY))}")


def listening():
    """Whether Android brings the notifications to myGlass now: it says who is bound, after who may be and before who has asked to
    be left alone."""
    said = adb("shell", "dumpsys", "notification")
    live = re.search(r"Live notification listeners(.*?)Snoozed notification listeners", said, re.S)
    return bool(live and LISTENS in live[1])


def allowed_to(ask, name, *found):
    """Android's window for a permission, after [ask], and a yes; then what is [found] with it."""
    yes = lambda: views(resource_id="com.android.permissioncontroller:id/permission_allow_button")
    for _ in range(2):
        ask()
        if until(yes, 15):
            break
    else:
        raise Wrong(f"Android's question did not come. In front: {front()}. On the screen: {words()}")
    picture(f"{name}-question")
    for _ in range(2):
        if yes():
            touch("swipe", *centre(yes()[0]) * 2, 60)
        if wait(*found, within=20):
            return
    raise Wrong(f"Android said yes, and there is not {' and '.join(text for text in found if not find(text))}. On the screen: {words()}")


def let_in(ask, name):
    """Android's page about the notifications for myGlass, after [ask]: its switch, its question and a yes. It is left there."""
    switch = lambda **more: views(resource_id="com.android.settings:id/switchWidget", **more)
    yes = lambda: views(resource_id="com.android.settings:id/allow_button")
    for _ in range(2):
        ask()
        if until(switch, 20):
            break
    else:
        raise Wrong(f"Android's page about the notifications did not come. In front: {front()}. On the screen: {words()}")
    picture(f"{name}-page")
    for _ in range(2):
        if switch(checked="false"):
            touch("swipe", *centre(switch(checked="false")[0]) * 2, 60)
        if until(yes, 12):
            break
    else:
        raise Unseen(f"the switch of Android's page asked nothing. On the screen: {words()}")
    picture(f"{name}-question")
    touch("swipe", *centre(yes()[0]) * 2, 60)
    if not until(lambda: switch(checked="true"), 15):
        raise Unseen(f"with a yes the switch of Android's page is not on. On the screen: {words()}")


def goes_nowhere(typed, title, *texts):
    """Go on the keyboard, with these letters typed and a row at the top that it may not open: the keyboard goes, and that is all."""
    look_for(typed, title, *texts, read=False)
    field = find(typed)
    keyboard_gone(f"Go on the keyboard for {typed}", lambda: touch("keyevent", "KEYCODE_ENTER"), typed, title, *texts, field=field)
    time.sleep(2)
    if front() != APP:
        raise Wrong(f"Go on the keyboard for {typed}, that was found only in {title}, opened {front()}")


def texts_found():
    """The text messages, once the row at the end of the results is touched and Android's question answered: before that none is found.
    One is found by a word of it, alone, with who wrote it; a touch opens its conversation, and Go on the keyboard does not, as
    nobody asked for who wrote it. What myGlass writes of that in the log is how long it took."""
    begun = clock()
    # Of all the places that it offers it shows two: those that come before are said no to.
    looks_in(quiet=["People", "Files"])
    texted(TEXTED)
    number, said = RACE
    look_for("regata", MORE_TEXTS, MORE_NOTICES)
    if find(said):
        raise Wrong("a text message is found before anybody has allowed it")
    picture("sms-offer")
    allowed_to(on(MORE_TEXTS), "sms", IN_TEXTS, number, said)
    if looks() != {"Sms": True}:
        raise Wrong(f"the text messages were allowed, and what is saved is {looks()}")
    others = [one for one in TEXTED.values() if one != said and find(one)]
    if others:
        raise Wrong(f"there are also text messages without that word: {others}")
    picture("sms-found")
    for _ in range(2):
        on(said)()
        if until(lambda: front() == MESSAGES[1], 20):
            break
    else:
        raise Wrong(f"touched, the text message did not open in the app that has them. In front: {front()}. On the screen: {words()}")
    there = lambda within: on_screen(lambda: find(said) and front() == MESSAGES[1], within)
    # Android 17 says first that this app is an old one.
    if not there(15) and find("OK"):
        tap("OK")
    there = there(20)
    picture("sms-open")
    if not there:
        raise Unseen(f"the app of the text messages is open, and its conversation is not to be read. On the screen: {words()}")
    goes_nowhere("regata", IN_TEXTS, said)
    picture("sms-go")
    look_for("vel nuo", IN_TEXTS, TEXTED["5550102"])
    # One that is long is shown from near the word that it was found for.
    look_for("faro", IN_TEXTS)
    piece = [name for names, _ in screen() for name in names if name.startswith("…") and TEXTED["5550112"].endswith(name[1:])]
    if not piece or "faro" not in piece[0]:
        raise Wrong(f"of a long text message the row does not show where the word is. On the screen: {words()}")
    spent = re.findall(r"text messages were read in (\d+) ms", written(begun, " myGlass *: "))
    if not spent:
        raise Wrong("the log does not say how long the text messages took")
    return f"{len(TEXTED)} text messages were read in {', '.join(spent)} ms"


def notices_found():
    """The messages that are in the notifications, once myGlass is let in on Android's own page. A touch opens the conversation where
    Android knows of it, and what the notification opens where nobody does; Go on the keyboard only the first of the two, and for who
    wrote it. What stands for others is no row, nor what nobody wrote. One that was read is not found any more."""
    writes("messages", FRIEND_HAS)
    look_for("fornaio", MORE_NOTICES)
    if find(ELIA[1]) or listening():
        raise Wrong("a notification is found, or Android brings them, before anybody has allowed it")
    let_in(on(MORE_NOTICES), "notes")
    touch("keyevent", "KEYCODE_BACK")
    if not wait("fornaio", IN_NOTICES, *ELIA, within=30):
        raise Wrong(f"back from Android's page, the search does not find what {ELIA[0]} wrote. In front: {front()}. On the screen: {words()}")
    picture("notes-found")
    go(on(ELIA[0]), "What Elia wrote", fault=Wrong)
    look_for("parte", IN_NOTICES, *OLMO)
    go(on(OLMO[0]), f"Chat with {OLMO[0]}", fault=Wrong)
    look_for("molo", IN_TEXTS, IN_NOTICES, *BANK, *ELIA)
    if find(SUMMARY) or find(NEWS):
        raise Wrong(f"what stands for other messages, or what nobody wrote, is among them. On the screen: {words()}")
    picture("notes-all")
    goes_nowhere("elia", IN_NOTICES, *ELIA)
    # Where the conversation has a row of its own that is enough; without that one, this is it.
    look_for("olmo", IN_CHATS, OLMO[0])
    if find(IN_NOTICES):
        raise Wrong(f"{OLMO[0]} is there twice, for a name that has a conversation. On the screen: {words()}")
    where_to_look()
    turned(IN_CHATS, "Chats", False)
    page_shut("olmo", IN_NOTICES, *OLMO)
    look_for("olmo", IN_NOTICES, *OLMO, read=False)
    picture("notes-typed")
    go(lambda: touch("keyevent", "KEYCODE_ENTER"), f"Chat with {OLMO[0]}", fault=Wrong)
    look_for("olmo", IN_NOTICES)
    where_to_look()
    turned(IN_CHATS, "Chats", True)
    page_shut("olmo", IN_CHATS)

    writes("less", FRIEND_HAS - {ELIA_IS}, {ELIA_IS})
    look_for("fornaio", on_web("fornaio"))
    if find(ELIA[1]):
        raise Wrong(f"the notification of {ELIA[0]} is not there any more, and it is still found")


def message_once():
    """A text message that has a notification too has one row, among the text messages. With those turned off it is among the
    notifications."""
    number, said = LATE
    texted({number: said})
    writes("copy", {COPY_IS})
    look_for("pontile", IN_TEXTS, said)
    if find(IN_NOTICES):
        raise Wrong(f"the same message is there twice. On the screen: {words()}")
    picture("messages-once-row")
    where_to_look()
    turned(IN_TEXTS, "Sms", False)
    page_shut("pontile", IN_NOTICES, said)
    if find(IN_TEXTS):
        raise Wrong(f"with the text messages turned off there are still some. On the screen: {words()}")
    picture("messages-once-without")
    where_to_look()
    turned(IN_TEXTS, "Sms", True)
    page_shut("pontile", IN_TEXTS, said)


def notices_off():
    """Turned off on the page of the search, Android brings the notifications to myGlass no more, though it still may, and what was
    found in them is gone. Turned on again they are there, and Android asks nothing."""
    look_for("molo", IN_TEXTS, IN_NOTICES, *BANK)
    if not listening():
        raise Unseen("what was in a notification was found, and Android does not say who brings them")
    where_to_look()
    turned(IN_NOTICES, "Notices", False)
    if not until(lambda: not listening(), 15):
        raise Wrong("the notifications are turned off, and Android still brings them to myGlass")
    page_shut("molo", IN_TEXTS)
    if find(IN_NOTICES) or find(BANK[1]):
        raise Wrong(f"the notifications are turned off, and are still found. On the screen: {words()}")
    where_to_look()
    turned(IN_NOTICES, "Notices", True)
    if not until(listening, 20):
        raise Wrong(f"the notifications are turned on again, and Android does not bring them. In front: {front()}. On the screen: {words()}")
    page_shut("molo", IN_NOTICES, *BANK)


def in_memory(texts):
    """Those of these texts, all of them of plain letters, that are in what myGlass has in its memory now, once what nobody holds is
    thrown away."""
    file = "/data/local/tmp/heap.hprof"
    adb("shell", f"rm -f {file}; am dumpheap -g {APP} {file}")
    held = adb("exec-out", "cat", file, binary=True)
    adb("shell", "rm", "-f", file)
    if len(held) < 1 << 20:
        raise Unseen(f"Android did not say what is in the memory of myGlass: {len(held)} bytes")
    return {text for text in texts if text.encode() in held or text.encode("utf-16-be") in held}


def messages_gone():
    """What people wrote is in the memory of myGlass while somebody looks for something in it, and a minute later it is not: neither
    what had a row on the screen nor what was only looked through. With another app in front, as after touching one of those rows:
    the Home does not draw itself there, and what is not drawn again is held as it was."""
    texts = {RACE[1], TEXTED["5550102"], TEXTED["5550112"], OLMO[1], BANK[1], on_web("molo")}
    home()
    go(lambda: find("Cerca") and tap("Cerca"), FIELD)
    # Nobody reads the screen from here on: what Compose has ready for who does is not what this is about.
    type_in("molo")
    time.sleep(4)
    (OUT / "messages-gone-rows.png").write_bytes(adb("exec-out", "screencap", "-p", binary=True))
    there = in_memory(texts)
    if there != texts:
        raise Unseen(f"while the rows are there, all of it should be in the memory of myGlass, and there is only {sorted(there)}")
    adb("shell", "am", "start", "-W", "-a", "android.settings.SETTINGS")
    time.sleep(70)
    left = in_memory(texts)
    if left:
        raise Wrong(f"more than a minute after the search was left there is still in the memory of myGlass: {sorted(left)}")


def messages_taken_back():
    """Android takes back both while what they found is on the screen. The notifications without ending myGlass: their rows go by
    themselves, and the text messages stay; let in again, it finds them for the words that are there, with nobody who touches
    anything. Both with its end: it is there again, finds the rest, says that Android does not allow them any more, and nothing of
    what somebody wrote is left on the screen."""
    look_for("molo", IN_TEXTS, RACE[1], IN_NOTICES, *BANK)
    before = running()
    adb("shell", "cmd", "notification", "disallow_listener", LISTENS)
    if not on_screen(lambda: not find(IN_NOTICES) and not find(BANK[1]) and not find(ELIA[1]), 20):
        raise Wrong(f"myGlass is not let in any more, and what was in the notifications is still on the screen: {words()}")
    if not find(RACE[1]) or running() != before:
        raise Wrong(f"with the notifications taken back, the text messages went too, or the process: {before}, {running()}. On the screen: {words()}")
    picture("messages-taken-back-first")
    adb("shell", "cmd", "notification", "allow_listener", LISTENS)
    if not wait("molo", RACE[1], IN_NOTICES, *BANK, within=20):
        raise Wrong(f"myGlass is let in again, and what is in the notifications is not found until somebody types. On the screen: {words()}")
    if find(MORE_NOTICES) or running() != before:
        raise Wrong(f"let in again, the search still offers the notifications, or the process is another one: {before}, {running()}. On the screen: {words()}")
    picture("messages-taken-back-again")
    restart(lambda: adb("shell", f"cmd notification disallow_listener {LISTENS}; pm revoke {APP} android.permission.READ_SMS"))
    look_for("molo", on_web("molo"), MORE_TEXTS, MORE_NOTICES, STUCK)
    left = [one for one in (*TEXTED.values(), OLMO[1], ELIA[1], BANK[1], IN_TEXTS, IN_NOTICES) if find(one)]
    if left:
        raise Wrong(f"Android has taken back both, and there is still: {left}")
    picture("messages-taken-back-found")
    where_to_look()
    says_no(IN_TEXTS, IN_NOTICES)
    picture("messages-taken-back-page")


def messages_limited():
    """An app that has come from a file, and not from a store, Android may keep from the messages: it asks nobody, and says that the
    setting is restricted. The row that offers them opens then the page of the search, on what can be done; from there Android's page
    for myGlass, where in the menu at the top it can be allowed; and then Android asks as ever."""
    adb("shell", f"cmd notification disallow_listener {LISTENS}; pm revoke {APP} android.permission.READ_SMS")
    looks_in(quiet=["People", "Files"])
    adb("shell", f"pm clear-permission-flags {APP} android.permission.READ_SMS user-set user-fixed; appops set {APP} ACCESS_RESTRICTED_SETTINGS deny")
    try:
        look_for("regata", MORE_TEXTS, MORE_NOTICES)
        on(MORE_TEXTS)()
        if not until(lambda: front() != APP, 20):
            raise Unseen(f"kept from the text messages, myGlass was answered nothing by Android. On the screen: {words()}")
        time.sleep(2)
        picture("limited-asked")
        if views(resource_id="com.android.permissioncontroller:id/permission_allow_button"):
            raise Unseen("this emulator asks for the text messages also where Android keeps an app from them")
        for _ in range(3):
            if front() == APP and find(MORE_TEXTS):
                break
            touch("keyevent", "KEYCODE_BACK")
            time.sleep(3)
        if not wait("regata", MORE_TEXTS, STUCK, within=20):
            raise Wrong(f"refused, the search does not say so where it offers the text messages. In front: {front()}. On the screen: {words()}")
        picture("limited-offer")
        go(on(MORE_TEXTS), "Ricerca", IN_TEXTS, "Apri", fault=Wrong)
        told = [name for names, _ in screen() for name in names if "Consenti impostazioni con limitazioni" in name]
        if not told:
            raise Wrong(f"the page does not say what can be done. On the screen: {words()}")
        picture("limited-page")
        go(on("Apri"), "App info", fault=Wrong)
        if front() != "com.android.settings":
            raise Wrong(f"Apri opened {front()}, and not Android's page for myGlass")
        picture("limited-android")
        menu = lambda: find("More options")
        if not menu():
            raise Unseen(f"on Android's page for myGlass there is no menu to allow it from. On the screen: {words()}")
        go(on("More options"), ALLOW_LIMITED)
        picture("limited-menu")
        on(ALLOW_LIMITED)()
        if not until(lambda: "allow" in adb("shell", f"appops get {APP} ACCESS_RESTRICTED_SETTINGS").partition(";")[0], 15):
            raise Unseen(f"it was touched, and Android says {adb('shell', f'appops get {APP} ACCESS_RESTRICTED_SETTINGS').strip()}. On the screen: {words()}")
        for _ in range(3):
            if front() == APP:
                break
            touch("keyevent", "KEYCODE_BACK")
            time.sleep(3)
        if not wait("Ricerca", IN_TEXTS, within=20):
            raise Wrong(f"back from Android's pages, the page of the search is not there. In front: {front()}. On the screen: {words()}")
        allowed_to(on(IN_TEXTS), "limited-after", "Ricerca", IN_TEXTS)
        page_shut("regata", IN_TEXTS, RACE[1])
        picture("limited-found")
    finally:
        adb("shell", f"appops set {APP} ACCESS_RESTRICTED_SETTINGS allow")


def notices_spoiled():
    """With a notification whose messages nobody else can read myGlass is the same process, says in the log that there is something
    it can't read, and finds the others; also when it starts with that one there. If Android's own shade falls for it, and covers
    everything, that is what this says."""
    adb("shell", "cmd", "notification", "allow_listener", LISTENS)
    looks_in(groups={"Notices": True}, quiet=["People", "Files", "Sms"])
    writes("messages", FRIEND_HAS)
    writes("crowd", FRIEND_HAS | CROWD_IS)
    look_for("fornaio", IN_NOTICES, *ELIA)
    before, begun, there = running(), clock(), FRIEND_HAS | CROWD_IS | {POISON_IS}
    try:
        writes("poison", there)
        look_for("fornaio", IN_NOTICES, *ELIA)
        if running() != before:
            raise Wrong(f"with it there the process of myGlass went from {before} to {running() or 'none'}")
        kinds = {kind.strip() for kind in re.findall(r"Something of the notifications can't be read: (.*)", written(begun, " myGlass *: "))}
        if not kinds:
            raise Unseen("myGlass does not say in the log that it could not read something: that notification tried nothing")
        look_for("avvelenato", on_web("avvelenato"))
        restart(lambda: adb("shell", f"kill -9 {before}"))
        if not until(listening, 40):
            raise Wrong("started again, myGlass is not brought the notifications")
        now = running()
        look_for("fornaio", IN_NOTICES, *ELIA)
        time.sleep(5)
        if running() != now:
            raise Wrong(f"started with it there, the process of myGlass went from {now} to {running() or 'none'}")
        if not there <= noticed(FRIENDLY):
            raise Unseen(f"it did not stay: the notifications there are {sorted(noticed(FRIENDLY))}")
    except Unseen as error:
        shade = crashed("com.android.systemui", begun)
        raise Unseen(f"Android's own shade fell for it: {shade}. {error}") if shade else error
    finally:
        adb("shell", "am", "broadcast", "-f", "32", "-n", f"{FRIENDLY}/.Writer", "--es", "writes", "cure")
    return f"What myGlass met there: {', '.join(sorted(kinds))}"


def messages_themes():
    """Pictures, to be looked at: text messages and notifications that are found for the same word, with the keyboard and without, on
    the same grounds as the other sources. With letters twice as large the page that says where to search is there too, with what
    it says when Android has said no to both. Somebody of the address book has one of them. All is allowed by the short way."""
    texted({**TEXTED, NUMBER.replace(" ", ""): "Ti aspetto al molo con la cena"})
    writes("messages", FRIEND_HAS)
    adb("shell", f"pm grant {APP} android.permission.READ_CONTACTS; pm grant {APP} android.permission.READ_SMS; cmd notification allow_listener {LISTENS}")
    looks_in(groups={"People": True, "Sms": True, "Notices": True}, quiet=["Files"])
    put_photos()
    first, larger = settings(), "settings put system font_scale {}"
    try:
        for name, id, behind, letters in SOURCES_ON:
            large = letters > 1
            if large:
                adb("shell", larger.format(letters))
                time.sleep(3)
            start_with({**first, "theme": id, "photo": behind})
            look_for("molo", IN_TEXTS, PERSON, read=False)
            field = find("molo")
            picture(f"messages-themes-{name}-typed")
            begin_to_scroll(field)
            if not large and not wait(PERSON, RACE[1], IN_NOTICES, *BANK, *ELIA, within=20):
                raise Unseen(f"there are not two text messages and two notifications together. On the screen: {words()}")
            picture(f"messages-themes-{name}-found")
            if large:
                adb("shell", "cmd", "notification", "disallow_listener", LISTENS)
                restart(lambda: adb("shell", f"pm revoke {APP} android.permission.READ_SMS"))
                look_for("molo", MORE_NOTICES)
                with no_hold():
                    where_to_look(fault=Unseen)
                    bring(IN_NOTICES)
                    picture(f"messages-themes-{name}-page")
    finally:
        adb("shell", larger.format(1.0))
        time.sleep(3)
        start_with(first)
        home()


def messages_quiet():
    """Nothing of what people wrote, nor who they are, is in what myGlass has written in the log, nor in any file of its own; nor what
    was typed to find it. The files of myGlass are copied at one moment, read here and looked through for the same whole words as
    grep -iw finds, in UTF-8 and in UTF-16: what is in their bytes is the verdict. The grep of the emulator of Android 15 can't
    judge them: with -i it looks up each byte over 127 far beyond the table of a set of letters (bionic's regex2.h, mended in
    Android 16), and falls (SIGSEGV, in base.art, which ART writes), or reads what happens to be there and finds what isn't;
    and with -w it sees only the first match of a line. It still looks through the copy, once, as a witness: what it says is
    in messages-quiet.txt, and fails nothing. That file says how grep ended, then each file that either found, with its size,
    whether it is text, the words with where they are and the bytes around them, and a copy of it beside; then every file of
    the copy."""
    secret = {"molo", "regata", "fornaio", "pontile", "vecchio", "avvelenato", "scade", "faro", "vele", "Olmo", "Elia", "Banca", "Ugo", *TEXTED, LATE[0]}
    said = nothing_told(secret)
    copy = "/data/local/tmp/quiet"
    places = {f"{copy}/ce": f"/data/user/0/{APP}", f"{copy}/de": f"/data/user_de/0/{APP}"}
    # From a path in the copy to the path of the file of myGlass, and back.
    theirs = lambda path: next((place + path[len(copied):] for copied, place in places.items() if path.startswith(copied + "/")), path)
    copied_of = lambda path: next((copied + path[len(place):] for copied, place in places.items() if path.startswith(place + "/")), path)

    def grep(flags, words, *where, binary=False):
        """What grep says, with these flags, of these words in these files of the copy: its lines; its exit status, which is 0 if
        it found them, 1 if not, 2 for a trouble and 128 and more for the signal that ended it (139 is SIGSEGV), or None if it
        did not get to say; and what it said of its troubles."""
        told = adb("shell", f"grep {flags} {shlex.quote('|'.join(sorted(words)))} {' '.join(map(shlex.quote, where))} 2> {copy}.errors; ended=$?;"
                   f" echo; echo '--- grep ended with' $ended; cat {copy}.errors", binary=binary)
        lines, _, end = (told.decode("utf-8", "backslashreplace") if binary else told).rpartition("\n--- grep ended with ")
        status, _, errors = end.partition("\n")
        return [line for line in lines.splitlines() if line], int(status) if status.strip().isdigit() else None, errors.strip()

    def kind(inside):
        """Whether these bytes are text: none of them NUL, and all of them UTF-8."""
        if bytes(1) in inside:
            return "binary: it has NUL bytes"
        try:
            inside.decode("utf-8")
        except UnicodeDecodeError:
            return "binary: it is not UTF-8"
        return "text"

    def rows(inside, begin, end):
        """These bytes, sixteen to a row: where the row begins, the bytes in hex, and those that are letters as letters."""
        begin, end = max(0, begin) // 16 * 16, min(len(inside), end)
        return [f"    {at:>10}  {inside[at:min(at + 16, end)].hex(' '):<47}  {''.join(chr(c) if 32 <= c < 127 else '.' for c in inside[at:min(at + 16, end)])}"
                for at in range(begin, end, 16)]

    try:
        trouble = adb("shell", f"rm -rf {copy} {copy}.errors; {{ mkdir {copy} && cp -r /data/user/0/{APP} {copy}/ce; cp -r /data/user_de/0/{APP} {copy}/de; }} 2>&1").strip()
        listed, status, errors = grep("-rliwE", secret, *places)
        listed = [theirs(one) for one in listed]
        # The order in which grep -r reads them, which is the one of find: grep falls at the first line with a byte over 127 that
        # its matcher reads, so the first such file in this order is where it fell, if it fell.
        order = [theirs(one) for one in adb("shell", f"find {' '.join(places)} -type f").splitlines() if one]
        packed = adb("exec-out", f"tar -c -C {copy} ce de 2> /dev/null", binary=True)
        try:
            with tarfile.open(fileobj=io.BytesIO(packed)) as every:
                files = {theirs(f"{copy}/{one.name}"): every.extractfile(one).read() for one in every if one.isfile()}
        except tarfile.TarError as e:
            raise Unseen(f"the copy of the files of myGlass can't be read, of which there are {len(packed)} bytes: {e}")
        if b"quiet" not in files.get(LOOKS, b""):
            raise Unseen(f"the copy of the files of myGlass that was read has not search.json with its own word: {sorted(files)[:20]}; the copy said {trouble!r}")
        # Whole words, as grep -w finds them: with no letter, digit or _ of ASCII just before or after.
        longest = sorted(secret, key=len, reverse=True)
        plain, wide = (b"|".join(re.escape(word.encode(way)) for word in longest) for way in ("utf-8", "utf-16-le"))
        words = re.compile(rb"(?<![0-9A-Za-z_])(?:%b)(?![0-9A-Za-z_])|(?<![0-9A-Za-z_]\x00)(?:%b)(?![0-9A-Za-z_]\x00)" % (plain, wide), re.I)
        found = {name: hits for name, inside in sorted(files.items()) if (hits := list(words.finditer(inside)))}
        lines = [f"grep -rliwE of the words, only a witness, on a copy of the files of myGlass taken just before: it ended with {status}"
                 f" (0 found, 1 nothing, 2 a trouble, 128 and more a signal: 139 is SIGSEGV), and listed {len(listed)} files.",
                 *(f"  grep said: {line}" for line in errors.splitlines()[:20]), *(f"  the copy said: {line}" for line in trouble.splitlines()[:20]),
                 f"Here, the same whole words, in UTF-8 and in UTF-16, are in {len(found)} of the {len(files)} files of the copy: this is the verdict.", ""]
        shown = []
        for number, name in enumerate([*listed, *(name for name in found if name not in listed)], 1):
            inside, hits = files.get(name), found.get(name, [])
            said_by = ("listed by grep" if name in listed else "NOT listed by grep") + ("" if hits else "; none of the words is in its bytes, here")
            shown.append(f"{name} ({said_by}{': ' if hits else ''}{', '.join(sorted({hit[0].replace(bytes(1), b'').decode().lower() for hit in hits}))})")
            if inside is None:
                lines += [f"{name}: {said_by}; it is not in the copy that was read here", ""]
                continue
            beside = f"messages-quiet-{number}-{Path(name).name}"
            if kind(inside) == "text" or len(inside) <= 1 << 20:
                (OUT / beside).write_bytes(inside)
            else:
                beside = "not copied: it is binary, and larger than a MB"
            lines.append(f"{name}: {len(inside)} bytes, {kind(inside)}; {said_by}; {beside}")
            for hit in hits[:12]:
                way = "UTF-16" if bytes(1) in hit[0] else "UTF-8"
                lines += [f"  {hit[0].replace(bytes(1), b'').decode()} in {way}, at byte {hit.start()}:", *rows(inside, hit.start() - 32, hit.end() + 32)]
            if len(hits) > 12:
                lines.append(f"  and {len(hits) - 12} more")
            if number <= 12:
                matched, ended, _ = grep("-obaiwE", secret, copied_of(name), binary=True)
                lines += [f"  grep -obaiwE on it ended with {ended}, and said:", *(f"    {line[:200]}" for line in matched[:12])]
            if kind(inside) != "text":
                lines += ["  its first 64 bytes:", *rows(inside, 0, 64)]
            lines.append("")
        over = lambda inside: len(inside) - len(inside.translate(None, bytes(range(128, 256))))
        lines.append("Every file of the copy, in the order in which grep reads them: its size, whether it is text, its bytes over 127:")
        lines += [f"{len(files[name]):>10}  {kind(files[name]):<25}  {over(files[name]):>9}  {name}"
                  for name in [*(one for one in order if one in files), *sorted(set(files) - set(order))]]
        (OUT / "messages-quiet.txt").write_text("\n".join(lines) + "\n")
    finally:
        adb("shell", f"rm -rf {copy} {copy}.errors")
    if found:
        raise Wrong(f"something that somebody wrote, or that was typed, is in the files of myGlass: {[one for one in shown if 'none of the words' not in one]}"
                    f"{'' if status in (0, 1) else f'; grep ended with {status}'}. See messages-quiet.txt")
    witness = "" if status == 1 else f"; grep, a witness, ended with {status} ({errors or 'and said nothing'})"
    if listed:
        witness += f"; grep, a witness, listed {listed}, where none of the words is"
    return f"{said}; nor is it in any of its {len(files)} files{witness}"


def quiet_log():
    """Nothing of what was typed in the checks before this one, and none of the names and titles that it found, is in the
    log on any line that myGlass has written since it is on the phone, whatever part of it wrote it."""
    return nothing_told({MAKER.split()[0], "prova", DOING, *(name.split()[0] for name in CHATTING), SONG, RECORD, BARE_SONG, NO_WORDS, *(voice.split()[0] for voice in VOICES)})


def nothing_told(secret):
    """None of these words is in the log, on any line that myGlass has written since it is on the phone."""
    who = adb("shell", "stat", "-c", "%u", f"/data/user/0/{APP}").strip()
    lines = adb("shell", "logcat", "-d", "-b", "main,system,events,crash", f"--uid={who}").splitlines()
    written = [line for line in lines if re.match(r"\d\d-\d\d ", line)]
    if len(written) < 20:
        raise Unseen(f"the log has only {len(written)} lines of myGlass, whose number is {who}")
    told = [line for line in written if re.search(rf"\b({'|'.join(map(re.escape, secret))})\b", line, re.I)]
    if told:
        (OUT / "quiet-log-told.txt").write_text("\n".join(told))
        raise Wrong(f"{len(told)} lines of the {len(written)} that myGlass wrote have something that was typed or found: see quiet-log-told.txt")
    return f"{len(written)} lines of myGlass, and none has any of {len(secret)} words"


# What plays, in the widget of myGlass that shows it. It is the friend that plays (tools/friend, Player.kt), with a session as every
# app of music has one; and these are its songs, that nobody has written, each with the colour of its cover.
PLAYING = "In riproduzione"
MAY_I, NOT_NOW, GO_ON, NOTHING_PLAYS = "Far vedere cosa suona?", "Non ora", "Continua", "Niente in riproduzione"
# Its last two words stay on one line, with a space that doesn't break.
NOT_ALLOWED = f"{PLAYING}. Android non lo permette ancora: tocca per\u00a0chiederlo."
TRAIN, SNOW, ORCHESTRA = "Il treno delle sei e dieci", "Neve sul tetto rosso", "Orchestra del Molo"
COVERS = {TRAIN: (224, 88, 46), SNOW: (43, 95, 184)}
# The word that is only in the name of its record.
RECORDED = "Pontile"


def friend_plays(what):
    """The friend plays this, or stops to, with what is on the screen left as it is."""
    adb("shell", "am", "start-foreground-service", "-n", f"{FRIENDLY}/.Player", "--es", "plays", what)


def player_asked():
    """What the friend was asked for, in the order: through its session, or by a key of the headphones, of which there is the number."""
    return re.findall(r"(?:The player is asked|A key asks the player to go on): (\w+)", adb("shell", "logcat", "-d", "-s", "Friend"))


def plays(title, paused=False, artist=ORCHESTRA):
    """What the widget says to who has the screen read aloud."""
    return f"{PLAYING}: {', '.join(filter(None, (title, artist)))}{'. In pausa' if paused else ''}"


def shows_playing(said_, after, within=25):
    """The widget says this, or it is wrong."""
    if not wait(said_, within=within):
        raise Wrong(f"{after} the widget does not say: {said_}. On the screen: {words()}")


def in_player(said_):
    """Where the cover is in the widget of four cells by two that says this, and the middle of each of its keys, in pixels
    (playing/PlayingLayout.kt). On a pane they are 8 dp further in than right on the wallpaper: this is half way."""
    left, top, right, bottom = widget_box(said_)
    left, top, right, bottom = left + dp(12), top + dp(12), right - dp(12), bottom - dp(12)
    # Without a song there is one, in the corner that the icon leaves.
    if said_.startswith(NOTHING_PLAYS):
        return (left, top, left + dp(64), top + dp(64)), {"play": (right - dp(13), top + dp(32))}
    high, column = bottom - top, left + bottom - top + dp(16)
    y = bottom - dp(15)
    return (left, top, left + high, bottom), {"previous": (column + dp(12), y), "play": ((column + right) // 2, y), "next": (right - dp(12), y)}


def cover_of(said_):
    """The song whose cover is in the widget that says this, by the colour of its lower left corner; or None, with that colour."""
    (left, top, right, bottom), _ = in_player(said_)
    x, y = left + (right - left) // 4, top + (bottom - top) * 3 // 4
    row = pixels((x, y, x + 4, y + 1))[0]
    found = tuple(row[:3])
    return next((title for title, colour in COVERS.items() if max(abs(a - b) for a, b in zip(colour, found)) < 12), None), found


def need_cover(title, said_):
    seen_ = []

    def there():
        seen_.append(cover_of(said_))
        return seen_[-1][0] == title
    if not until(there, 15):
        raise Wrong(f"in the widget there is not the cover of {title}, but a colour of {seen_[-1][1]}")


def push_key(key, said_, *asks):
    """A finger on a key of the widget that says this: the friend is asked for these things, in this order, and for nothing else."""
    for _ in range(2):
        before = player_asked()
        touch("swipe", *in_player(said_)[1][key] * 2, 60)
        until(lambda: len(player_asked()) >= len(before) + max(len(asks), 1), 12)
        found = player_asked()[len(before):]
        # A slow emulator loses a touch; one that is there twice is no fault of its.
        if found or not asks:
            break
    if found != list(asks):
        raise Wrong(f"a finger on the key {key} asked the friend for {found or 'nothing'}, and not for {list(asks) or 'nothing'}")


def back_from_android():
    """Back from a page of Android's to myGlass. The step that is one too many would be myGlass's, and close what is there."""
    for _ in range(3):
        touch("keyevent", "KEYCODE_BACK")
        if until(lambda: front() == APP, 25) or front() != "com.android.settings":
            return


def playing_asked():
    """From the page of the widgets the widget of what plays goes on the Home, and at once myGlass asks whether it may know that. With
    Non ora it stays there, and says what is missing; a touch on it asks again. Continua opens Android's page about the
    notifications; to who comes back with nothing allowed the question says what may be in the way."""
    edit()
    go(lambda: tap("Widget"), "Nuovo widget")
    bring(PLAYING)
    picture("playing-gallery")
    saves(lambda: tap(PLAYING), lambda saved: any(one.get("name", {}).get("it") == PLAYING for one in widgets(saved)), "the widget")
    if not wait(MAY_I, NOT_NOW, GO_ON):
        raise Wrong(f"the widget is saved, and nobody was asked. On the screen: {words()}")
    picture("playing-question")
    go(lambda: tap(NOT_NOW), "Fine", NOT_ALLOWED, fault=Wrong)
    go(lambda: tap("Fine"), "Cerca", NOT_ALLOWED)
    picture("playing-not-allowed")
    go(lambda: tap(NOT_ALLOWED), MAY_I, GO_ON, fault=Wrong)
    if find("Apri"):
        raise Wrong("the question speaks of what may be in the way before anybody was asked")
    for _ in range(2):
        tap(GO_ON)
        # Until it is seen: a step back that comes before it is still myGlass's, and closes the question.
        if until(lambda: views(resource_id="com.android.settings:id/switchWidget"), 20):
            break
    else:
        raise Wrong(f"Continua opened {front()}, and not Android's page about the notifications")
    back_from_android()
    if not wait(MAY_I, "Apri", GO_ON):
        raise Wrong(f"back with nothing allowed, the question does not say what can be done. On the screen: {words()}")
    if not any("Consenti impostazioni con limitazioni" in name for names, _ in screen() for name in names):
        raise Wrong(f"it does not say how what is limited is allowed. On the screen: {words()}")


def playing_allowed():
    """Allowed on Android's page, the question goes by itself, and the widget has the song, who plays it and its cover. For that
    Android brings myGlass no notification: the search is not turned on for them, and nobody else wants them."""
    friend_plays("song")
    if not find(MAY_I):
        go(lambda: tap(NOT_ALLOWED), MAY_I, GO_ON)
    let_in(lambda: tap(GO_ON), "playing-android")
    back_from_android()
    shows_playing(plays(TRAIN), "allowed on Android's page,")
    if find(MAY_I):
        raise Wrong("it is allowed, and the question is still there")
    need_cover(TRAIN, plays(TRAIN))
    if not until(lambda: not listening(), 30):
        raise Wrong("allowed for the widget, Android brings the notifications to myGlass, and the search does not look in them")


def playing_keys():
    """A finger on a key asks the app that plays for that, and the widget changes when the app says that it did: paused, the next
    song with its cover, the one before. Beside the keys the app opens; and that it was opened from there is not counted."""
    # From here on it is at the top of the first page, where the Home button leads, in the place of the widgets that were there.
    saved = settings()
    tiles = saved["home"]["tiles"]
    player = next(tile for tile in tiles if (tile.get("widget") or {}).get("name", {}).get("it") == PLAYING)
    saved["home"]["tiles"] = [dict(player, page=0, col=0, row=0), *(tile for tile in tiles if tile.get("app") and not tile.get("page") and tile.get("row", 0) > 1)]
    start_with(saved)
    home(fault=Wrong)
    friend_plays("song")
    shows_playing(plays(TRAIN), "with the friend that plays")
    push_key("play", plays(TRAIN), "pause")
    shows_playing(plays(TRAIN, paused=True), "paused,")
    picture("playing-paused")
    push_key("next", plays(TRAIN, paused=True), "next")
    shows_playing(plays(SNOW, paused=True), "with another song")
    need_cover(SNOW, plays(SNOW, paused=True))
    push_key("play", plays(SNOW, paused=True), "play")
    shows_playing(plays(SNOW), "going on")
    push_key("previous", plays(SNOW), "previous")
    shows_playing(plays(TRAIN), "with the song before")
    need_cover(TRAIN, plays(TRAIN))
    # A radio chooses by itself: its keys are pale, and a finger on them does nothing, nor does it open anything.
    friend_plays("radio")
    time.sleep(3)
    push_key("next", plays(TRAIN))
    if front() != APP:
        raise Wrong(f"a key that the app has no answer for opened {front()}")
    picture("playing-radio")
    (left, top, right, bottom), _ = in_player(plays(TRAIN))
    for _ in range(2):
        touch("swipe", *centre((left, top, right, bottom)) * 2, 60)
        if until(lambda: front() == FRIENDLY, 15):
            break
    else:
        raise Wrong(f"a touch on the cover opened {front()}, and not the app that plays")
    home()
    if FRIENDLY in adb("shell", "cat", COUNTED):
        raise Wrong("the app opened from what plays is counted among those opened more")


def playing_last():
    """The app that played is closed, and its session is gone: the widget says that nothing plays, and which app it was, with what
    Android tells of the keys of the headphones. A finger on its key, and nothing else, has it go on."""
    home()
    friend_plays("song")
    shows_playing(plays(TRAIN), "with the friend that plays")
    before = player_asked()
    friend_plays("gone")
    nothing = f"{NOTHING_PLAYS}, Friend"
    if not wait(nothing, within=25):
        said_ = [name for names, _ in screen() for name in names if name.startswith((NOTHING_PLAYS, PLAYING))]
        raise Wrong(f"with the app closed the widget says {said_}, and not: {nothing}")
    picture("playing-nothing")
    time.sleep(5)
    if player_asked() != before:
        raise Wrong(f"nobody touched anything, and the friend was asked for {player_asked()[len(before):]}")
    # 126 is the key of the headphones that plays.
    push_key("play", nothing, "126")
    shows_playing(plays(TRAIN), "with the key of what played last")
    need_cover(TRAIN, plays(TRAIN))


def playing_spoiled():
    """What an app says badly, or by mistake, takes nothing down: a song with no title, or with ten thousand letters, a cover of
    twelve million points, one that is only an address, and one that can't be read at all."""
    home()
    adb("shell", "settings put global hidden_api_policy 1; am force-stop " + FRIENDLY)
    try:
        for what, says_, cover in (
            ("bare", plays(TRAIN), None), ("untitled", plays(""), None), ("huge", plays(TRAIN), TRAIN), ("unreadable", plays(""), None), ("song", plays(TRAIN), TRAIN),
        ):
            friend_plays(what)
            shows_playing(says_, f"told of a song that is {what},")
            if cover:
                need_cover(cover, says_)
            elif not until(lambda: cover_of(says_)[0] is None, 15):
                raise Wrong(f"of a song that is {what} there is a cover, that of {cover_of(says_)[0]}")
            picture(f"playing-song-{what}")
        friend_plays("endless")
        long = lambda: [name for names, _ in screen() for name in names if name.startswith(f"{PLAYING}: {TRAIN} {TRAIN}")]
        if not on_screen(long, 25):
            raise Wrong(f"of a song of ten thousand letters the widget says nothing. On the screen: {words()}")
        letters = len(long()[0])
        if letters > 400:
            raise Wrong(f"of a song of ten thousand letters the widget says {letters} of them")
        picture("playing-song-endless")
        friend_plays("nameless")
        shows_playing(f"{NOTHING_PLAYS}, Friend", "with an app that says neither what it plays nor who plays it,")
    finally:
        adb("shell", "settings delete global hidden_api_policy")
        friend_plays("song")
    return f"of ten thousand letters it says {letters}"


def drawn_frames():
    return int(re.search(r"Total frames rendered: (\d+)", adb("shell", "dumpsys", "gfxinfo", APP))[1])


def followed():
    """How many ask Android which apps play, and how many follow the friend's session: myGlass, while its widget is in view, and
    the system by itself."""
    said_ = adb("shell", "dumpsys", "media_session")
    asks = re.search(r"(\d+) sessions listeners", said_)
    one = re.search(rf"friend {re.escape(FRIENDLY)}/friend.*?controllers: *(\d+)", said_, re.S)
    (OUT / "playing-sessions.txt").write_text(said_)
    if not asks or not one:
        raise Unseen("Android does not say who follows what plays: see playing-sessions.txt")
    return int(asks[1]), int(one[1])


def playing_still():
    """An app that says four times a second where its song is has nothing drawn again; and with another app in front myGlass
    follows nothing that plays, until the Home is back."""
    friend_plays("ticks")
    home()
    shows_playing(plays(TRAIN), "with a song that says where it is")
    time.sleep(3)
    before = drawn_frames()
    time.sleep(12)
    drawn = drawn_frames() - before
    here = followed()
    adb("shell", "am", "start", "-W", "-a", "android.settings.SETTINGS")
    if not until(lambda: front() == "com.android.settings", 20):
        raise Unseen(f"Android's settings did not open. In front: {front()}")
    until(lambda: followed() != here, 20)
    away = followed()
    home()
    shows_playing(plays(TRAIN), "with the Home back")
    until(lambda: followed() == here, 20)
    back = followed()
    said_ = f"{drawn} frames in twelve seconds of a song that said forty-eight times where it was; who asks for what plays, and who follows it: {here} with the Home, {away} without, {back} back on it"
    # Of twelve seconds one may have a new minute in it.
    if drawn > 2:
        raise Wrong(f"while nothing changed the Home was drawn again: {said_}")
    if away != (here[0] - 1, here[1] - 1) or back != here:
        raise Wrong(f"myGlass should follow what plays only while the Home is there: {said_}")
    return said_


def playing_keeps():
    """Of all that has played one cover is kept, as large as it is on the screen; and none of what it was made from."""
    home()
    shows_playing(plays(TRAIN), "with the friend that plays")
    kept = keeps("playing").get("photos", (0, 0.0))
    if kept[0] != 1 or kept[1] > 1.01:
        raise Wrong(f"of the covers there are {kept[0]} pictures of {kept[1]:.2f} MB, and there should be one of less than 1")
    return f"one picture of {kept[1]:.2f} MB"


def playing_quiet():
    """Nothing of what has played is in what myGlass wrote in the log, nor in any file of its own; nor which app it was."""
    words = {TRAIN, SNOW, ORCHESTRA, RECORDED}
    said_ = nothing_told({*words, "treno", "tetto", "Orchestra"})
    # Of the app only what myGlass writes: Android writes in its name that an app was installed, and that it has done with the pictures of one.
    own = [line for line in adb("shell", "logcat", "-d", "-s", "myGlass").splitlines() if "friend" in line.lower()]
    if own:
        raise Wrong(f"myGlass wrote in the log which app played: {own[0][:300]}")
    files = kept_by(APP)
    if not any(name.endswith("/settings.json") for name in files):
        raise Unseen(f"the files of myGlass that were read have no settings.json: {sorted(files)[:20]}")
    found = sorted({name for name, inside in files.items() for word in {*words, FRIENDLY} for way in ("utf-8", "utf-16-le") if word.encode(way) in inside})
    if found:
        raise Wrong(f"something of what has played is in the files of myGlass: {', '.join(found)}")
    return f"{said_}; nor in the {len(files)} files that it has"


# The events of the calendar, which the search reads only for who allows it (impegni.md). Made up, in a calendar that is only on
# the phone, as one of an account of its own (LOCAL): put there from the shell as the appointments of the real apps are
# (real_things), at hours of the emulator's own day.
IN_EVENTS, TRY_EVENTS = "Impegni", "Cerca anche negli impegni"
DENTIST, COFFEE, EVE, TENNIS, MOUNTAINS = "Dentista", "Caffè con Elena", "Cena della vigilia", "Tennis", "Ferie in montagna"
DENTIST_AT, COFFEE_AT, EVE_AT, TENNIS_AT = "Studio Rossi", "Bar Centrale", "Via dei Mille 8", "Circolo Tennis Lame"
CALENDARS, EVENTS = "content://com.android.calendar/calendars", "content://com.android.calendar/events"
# The colours that a calendar app gives some of them, as Android keeps them; the others have that of their calendar.
EVENT_COLOURS = {DENTIST: 0x3F51B5, COFFEE: 0xF6BF26, EVE: 0xD50000, TENNIS: 0x616161}
# The words of the events and of what was typed for them: none of them is to be anywhere but in the calendar.
EVENT_WORDS = {"Dentista", "Rossi", "Elena", "Centrale", "vigilia", "Mille", "Tennis", "Lame", "montagna", "Ottone", "Zanzibar", "Bislacco"}
# The midnight of the day on which they were made, and their calendar: what is tomorrow for them is so until the next midnight.
MADE_ON = []


def a_calendar():
    """The number of the calendar of the events, which is made the first time."""
    ours = lambda: re.search(r"_id=(\d+), calendar_displayName=Prova\b", adb("shell", f"content query --uri {CALENDARS} --projection _id:calendar_displayName"))
    if not ours():
        adb("shell", f"content insert --uri '{CALENDARS}?caller_is_syncadapter=true&account_name=Prova&account_type=LOCAL' --bind account_name:s:Prova"
            " --bind account_type:s:LOCAL --bind name:s:Prova --bind calendar_displayName:s:Prova --bind calendar_color:i:-16739862"
            " --bind calendar_access_level:i:700 --bind ownerAccount:s:Prova --bind visible:i:1 --bind sync_events:i:1")
    one = ours()
    if not one:
        raise Unseen(f"the emulator made no calendar: {adb('shell', f'content query --uri {CALENDARS} --projection _id:calendar_displayName')[:300]}")
    return one[1]


def emulator_day():
    """The moment it is on the emulator, in seconds; its last midnight, by its own time zone; and how far that zone is from UTC."""
    now, offset = adb("shell", "date +%s; date +%z").split()
    zone = (1 if offset[0] == "+" else -1) * (int(offset[1:3]) * 3600 + int(offset[3:5]) * 60)
    return int(now), int(now) - (int(now) + zone) % 86400, zone


def an_event(title, begin, end, place=None, rule=None, days=0):
    """An event from [begin] to [end], in seconds; one that repeats has its [rule], and lasts as long each time. One of some whole
    [days] begins at [begin], a midnight of UTC, as Android writes those. What the shell said of it, which is nothing if it went well."""
    binds = [f"calendar_id:i:{MADE_ON[1] if MADE_ON else a_calendar()}", f"dtstart:l:{begin * 1000}", "eventTimezone:s:UTC"]
    if title is not None:
        binds.append(f"title:s:{shlex.quote(title)}")
    if days:
        binds += [f"dtend:l:{(begin + days * 86400) * 1000}", "allDay:i:1"]
    else:
        binds += [f"duration:s:P{end - begin}S", f"rrule:s:{rule}"] if rule else [f"dtend:l:{end * 1000}"]
    if place:
        binds.append(f"eventLocation:s:{shlex.quote(place)}")
    if title in EVENT_COLOURS:
        binds.append(f"eventColor:i:{(0xFF000000 | EVENT_COLOURS[title]) - (1 << 32)}")
    return adb("shell", f"content insert --uri {EVENTS} " + " ".join(f"--bind {one}" for one in binds) + " 2>&1").strip()


def some_events():
    """The events that the checks look for, made once: a coffee that is going on now, a dentist and a dinner tomorrow, a dentist of
    more than a month ago, tennis every week, some days in the mountains."""
    if MADE_ON:
        return
    calendar = a_calendar()
    now, midnight, zone = emulator_day()
    MADE_ON[:] = midnight, calendar
    hour, day = 3600, 86400
    said = [an_event(COFFEE, now - hour // 2, now + hour + hour // 4, COFFEE_AT),
            an_event(DENTIST, midnight + day + 12 * hour + hour // 2, midnight + day + 13 * hour, DENTIST_AT),
            an_event(EVE, midnight + day + 20 * hour + hour // 2, midnight + day + 23 * hour, EVE_AT),
            an_event(DENTIST, midnight - 40 * day + 18 * hour, midnight - 40 * day + 18 * hour + hour // 2),
            an_event(TENNIS, midnight - 19 * day + 18 * hour, midnight - 19 * day + 19 * hour, TENNIS_AT, rule="FREQ=WEEKLY"),
            an_event(MOUNTAINS, midnight + zone + 3 * day, 0, days=3)]
    have = adb("shell", f"content query --uri {EVENTS} --projection title")
    missing = [title for title in (COFFEE, DENTIST, EVE, TENNIS, MOUNTAINS) if f"title={title}" not in have]
    if missing:
        MADE_ON.clear()
        raise Unseen(f"the calendar of the emulator did not take {missing}: {' '.join(one for one in said if one)[:300]}")


def same_day():
    """Tomorrow is still the day after the one on which the events were made: past midnight a check would expect something else."""
    if MADE_ON and emulator_day()[1] != MADE_ON[0]:
        raise Unseen("midnight came while the checks ran, and tomorrow is another day")


def event_said(title):
    """The card or the row of the event with this [title], as who has the screen read hears it, all in one: what it says, and where
    it is. None if there is none."""
    return next(((said, box) for names, box in screen() for said in names if said.startswith(f"{title}. ") and len(box) == 4), None)


def height_dp(box):
    """How high a box of the screen is, in dp."""
    return (box[3] - box[1]) * 160 / int(re.findall(r"\d+", adb("shell", "wm", "density"))[-1])


def our_log():
    """The lines that myGlass has written in the log since it is on the phone."""
    who = adb("shell", "stat", "-c", "%u", f"/data/user/0/{APP}").strip()
    return [line for line in adb("shell", "logcat", "-d", "-b", "main,system,events,crash", f"--uid={who}").splitlines() if re.match(r"\d\d-\d\d ", line)]


def calendar_read(since=None):
    """What myGlass has said in the log of each time it read the calendar, since it is on the phone or [since] a time of the
    emulator: how many times of events it had, and in how long. Of the events nothing else is ever there."""
    lines = our_log() if since is None else written(since, r" myGlass *: ").splitlines()
    return [found[1] for line in lines if (found := re.search(r" myGlass *: (The calendar.*)", line))]


def calendar_asked():
    """What Android says of the calendar for myGlass: whether it is allowed, and whether the person was ever asked."""
    said = re.search(r"android\.permission\.READ_CALENDAR: granted=(\w+)(?:, flags=\[([^\]]*)\])?", adb("shell", "dumpsys", "package", APP))
    return (said[1] == "true", "USER_SET" in (said[2] or "")) if said else (False, False)


def events_unasked():
    """On a new phone, where the events are off until somebody turns them on: no event is found, Android has asked nothing, and
    myGlass has not read the calendar, not even when it started. Who types the words of a day has the events offered first."""
    some_events()
    look_for("dentista", on_web("dentista"), within=30)
    if find(IN_EVENTS) or event_said(DENTIST):
        raise Wrong(f"with the events off, an event is found. On the screen: {words()}")
    look_for("domani", TRY_EVENTS, within=30)
    picture("events-unasked-offer")
    people = find(TRY_PEOPLE)
    if people and centre(people)[1] < centre(find(TRY_EVENTS))[1]:
        raise Wrong(f"for the words of a day, {TRY_PEOPLE} is offered before {TRY_EVENTS}. On the screen: {words()}")
    read, asked = calendar_read(), calendar_asked()
    if read or asked != (False, False):
        raise Wrong(f"with the events off the calendar was read ({read}), or Android asked for it (allowed, asked: {asked})")
    return f"{len(our_log())} lines of myGlass, none of the calendar; Android asked nothing"


def events_asked():
    """Turned on from the page that says where to look, Android asks: after a no the page says so, they are saved as on, and the
    calendar is not read; nor does Android ask again by itself while somebody types. The row at the end of the results asks again,
    and after a yes the events of tomorrow are under its name, which they do not say again."""
    same_day()
    home()
    go(lambda: find("Cerca") and tap("Cerca"), FIELD)
    where_to_look()
    bring(IN_EVENTS)
    no = lambda: next((box for id in ("permission_deny_button", "permission_deny_and_dont_ask_again_button") for box in views(resource_id=f"com.android.permissioncontroller:id/{id}")), None)
    yes = lambda: views(resource_id="com.android.permissioncontroller:id/permission_allow_button")
    for _ in range(2):
        tap(IN_EVENTS)
        if until(no, 20):
            break
    else:
        raise Wrong(f"the events were turned on, and Android did not ask. In front: {front()}. On the screen: {words()}")
    picture("events-asked-question")
    touch("swipe", *centre(no()) * 2, 60)
    if not on_screen(lambda: IN_EVENTS in refused(), 25):
        raise Wrong(f"Android was told no, and the page says that it does not allow {sorted(refused()) or 'nothing'}. On the screen: {words()}")
    picture("events-asked-refused")
    if looks().get("Events") is not True or calendar_read():
        raise Wrong(f"after a no the events are saved as {looks()}, and the calendar was read: {calendar_read()}")
    back_to_search()
    found_for("domani", TRY_EVENTS, within=30)
    if yes() or no():
        raise Wrong("Android asked again for the calendar by itself, while somebody typed")
    for _ in range(2):
        on(TRY_EVENTS)()
        if until(yes, 15):
            break
    else:
        raise Wrong(f"touched, the row did not bring Android's question again. In front: {front()}. On the screen: {words()}")
    touch("swipe", *centre(yes()[0]) * 2, 60)
    title = lambda: said_as(r"Domani · \w+ \d+ \w+")
    if not on_screen(lambda: title() and event_said(DENTIST) and event_said(EVE), 30):
        raise Wrong(f"Android said yes, and tomorrow is not found under its name with {DENTIST} and {EVE}. On the screen: {words()}")
    picture("events-asked-tomorrow")
    dentist, eve = event_said(DENTIST)[0], event_said(EVE)[0]
    if dentist != f"{DENTIST}. Dalle 12:30 alle 13:00. {DENTIST_AT}" or eve != f"{EVE}. Dalle 20:30 alle 23:00":
        raise Wrong(f"under {title()} the events are to say only their hours: they say {dentist!r} and {eve!r}")
    if looks().get("Events") is not True or calendar_asked() != (True, True):
        raise Wrong(f"after a yes the events are saved as {looks()}, and Android has them as (allowed, asked) {calendar_asked()}")
    return f"{title()}: {dentist}; {eve}. In the log: {'; '.join(calendar_read())}"


def events_card():
    """The first event found for a word of it is a card, with its day, its hours and its place, as high as a card; the one of the same
    name that is over is a row, under Mostra altri."""
    same_day()
    look_for("dentista", IN_EVENTS, within=30)
    if not on_screen(lambda: event_said(DENTIST) and find("Mostra altri"), 20):
        raise Wrong(f"{DENTIST} is not found, with Mostra altri under it. On the screen: {words()}")
    card = event_said(DENTIST)[0]
    if card != f"{DENTIST}. Domani, dalle 12:30 alle 13:00. {DENTIST_AT}":
        raise Wrong(f"the card is to say tomorrow from 12:30 to 13:00, at {DENTIST_AT}: it says {card!r}")
    picture("events-card-found")
    tap("Mostra altri")
    both = lambda: sorted(((said, box) for names, box in screen() for said in names if said.startswith(f"{DENTIST}. ") and len(box) == 4), key=lambda one: one[1][1])
    if not on_screen(lambda: len(both()) == 2, 15):
        raise Wrong(f"Mostra altri does not show the {DENTIST} that is over. On the screen: {words()}")
    picture("events-card-more")
    (_, card_box), (row, row_box) = both()
    if not re.fullmatch(rf"{DENTIST}\. \d+ \w+, dalle \d\d:\d\d alle \d\d:\d\d", row) or height_dp(card_box) < 90 or not 56 <= height_dp(row_box) < height_dp(card_box):
        raise Wrong(f"the one that is over is to be a row lower than the card, with its date: it says {row!r}, and is {height_dp(row_box):.0f} dp high, the card {height_dp(card_box):.0f}")
    return f"{card}, {height_dp(card_box):.0f} dp high; {row}, {height_dp(row_box):.0f} dp"


def events_map():
    """The arrow beside the place on the card opens the map of the phone there, with only the words of the calendar."""
    same_day()
    if not way_to(DENTIST_AT):
        look_for("dentista", IN_EVENTS, within=30)
    arrow = way_to(DENTIST_AT) if on_screen(lambda: way_to(DENTIST_AT), 20) else None
    if not arrow or arrow[0] != f"Indicazioni per raggiungere {DENTIST_AT}, con Friend":
        maps = adb("shell", "cmd", "package", "query-activities", "--brief", "-a", "android.intent.action.VIEW", "-d", "geo:0,0?q=0,0")
        raise Wrong(f"the arrow beside {DENTIST_AT} is {arrow}, and the maps of this emulator are {' '.join(maps.split())}. On the screen: {words()}")
    touch("tap", *centre(arrow[1]))
    place = f"A place: geo:0,0?q={urllib.parse.quote(DENTIST_AT, safe='')}"
    if not wait(place, within=15) or front() != FRIENDLY:
        raise Wrong(f"the arrow did not open the map on {DENTIST_AT}. In front: {front()}. On the screen: {words()}")
    picture("events-map-open")
    return f"{arrow[0]}: {place}"


def event_given():
    """What the friend says that it was given as the calendar of the phone: the event, and from when to when, in milliseconds. None
    while it says nothing of an event."""
    for names, _ in screen():
        for name in names:
            given = re.fullmatch(rf"An event: {re.escape(EVENTS)}/(\d+) from (-?\d+) to (-?\d+)", name)
            if given:
                return tuple(map(int, given.groups()))
    return None


def events_titled(title):
    """The events that have this [title] in the calendar of the emulator: of each, when it first begins, and its id."""
    said = adb("shell", f"content query --uri {EVENTS} --projection _id:dtstart --where {shlex.quote(f'title={chr(39)}{title}{chr(39)}')}")
    return {int(begin): int(event) for event, begin in re.findall(r"_id=(\d+), dtstart=(\d+)", said)}


def events_open():
    """A touch on an event opens it in the calendar of the phone on its own day: of one that repeats, the next time, which its card
    says, and not the first. Go on the keyboard opens the first that was found. The calendar of the emulators falls over what
    Android documents for this, and myGlass sends: it takes the id at the end of the address for a number, and it is a word. So
    meanwhile it is turned off, and the friend is the calendar, and says what it was given."""
    same_day()
    _, midnight, _ = emulator_day()
    hour = 3600 * 1000
    tennis, dentist = (midnight + 2 * 86400) * 1000 + 18 * hour, (midnight + 86400) * 1000 + 12 * hour + hour // 2
    try:
        adb("shell", "pm", "disable-user", "--user", "0", CALENDAR[1])
        calendar = who_opens("-a", "android.intent.action.VIEW", "-t", "vnd.android.cursor.item/event", "-d", f"{EVENTS}/1")
        if calendar != FRIENDLY:
            raise Unseen(f"with {CALENDAR[1]} turned off, an event is opened by {calendar}, and not by the friend")
        look_for("tennis", IN_EVENTS, within=30)
        if not on_screen(lambda: event_said(TENNIS), 20):
            raise Wrong(f"{TENNIS} is not found. On the screen: {words()}")
        card, box = event_said(TENNIS)
        for _ in range(2):
            touch("swipe", *centre(box) * 2, 60)
            if until(lambda: front() == FRIENDLY, 20):
                break
        else:
            raise Wrong(f"a touch on {TENNIS} did not open the calendar. In front: {front()}. On the screen: {words()}")
        on_screen(event_given, 15)
        picture("events-open-calendar")
        given, ids = event_given(), events_titled(TENNIS)
        if not given or given[0] not in ids.values() or given[1:] != (tennis, tennis + hour):
            raise Wrong(f"{TENNIS}, the event {ids}, is to open at its next time, as its card says ({card!r}), from {tennis} to"
                        f" {tennis + hour}: the calendar was given {given}. On the screen: {words()}")
        look_for("dentista", IN_EVENTS, within=30, read=False)
        if not on_screen(lambda: event_said(DENTIST), 20):
            raise Wrong(f"{DENTIST} is not found. On the screen: {words()}")
        # Not with opens(), which goes back to the Home before what the friend says is read.
        touch("keyevent", "KEYCODE_ENTER")
        if not until(lambda: front() == FRIENDLY, 20):
            raise Wrong(f"with Go on the keyboard the calendar did not open. In front: {front()}. On the screen: {words()}")
        on_screen(lambda: event_given() and event_given()[1] != tennis, 15)
        picture("events-open-go")
        gone, ids = event_given(), events_titled(DENTIST)
        if not gone or gone[1:] != (dentist, dentist + hour // 2) or ids.get(dentist) != gone[0]:
            raise Wrong(f"Go is to open the first {DENTIST} that was found, the event {ids.get(dentist)}, from {dentist} to"
                        f" {dentist + hour // 2}: the calendar was given {gone}. On the screen: {words()}")
    finally:
        adb("shell", "pm", "enable", CALENDAR[1])
    return f"{card}: the calendar was given the event {given[0]} from {given[1]}, its next time; Go gave it the {DENTIST} of tomorrow"


def events_change():
    """An event that its calendar changes while it is found changes on the screen too, with nothing typed."""
    same_day()
    look_for("vigilia", IN_EVENTS, within=30)
    if not on_screen(lambda: event_said(EVE), 20):
        raise Wrong(f"{EVE} is not found. On the screen: {words()}")
    which = re.search(r"_id=(\d+)", adb("shell", f"content query --uri {EVENTS} --projection _id:title --where {shlex.quote(f'title={chr(39)}{EVE}{chr(39)}')}"))
    if not which:
        raise Unseen(f"the calendar of the emulator does not have {EVE}")
    changed = f"{EVE} da Ottone"
    adb("shell", f"content update --uri {EVENTS}/{which[1]} --bind title:s:{shlex.quote(changed)}")
    try:
        if not on_screen(lambda: event_said(changed) and not event_said(EVE), 30):
            raise Wrong(f"the calendar changed {EVE} into {changed}, and the search shows {event_said(EVE)}. On the screen: {words()}")
        picture("events-change-after")
        return event_said(changed)[0]
    finally:
        adb("shell", f"content update --uri {EVENTS}/{which[1]} --bind title:s:{shlex.quote(EVE)}")


def events_off():
    """Turned off on the page that says where to look, with Android that still allows them, the events are not found, and the calendar
    is not read: not when myGlass starts, not while somebody types, not when it changes."""
    home()
    go(lambda: find("Cerca") and tap("Cerca"), FIELD)
    where_to_look()
    turned(IN_EVENTS, "Events", False)
    since = clock()
    restart()
    look_for("dentista", on_web("dentista"), within=30)
    now = emulator_day()[0]
    an_event("Ottone", now, now + 3600)
    look_for("ottone", on_web("ottone"), within=30)
    found = [one for one in (DENTIST, "Ottone") if event_said(one)] + [IN_EVENTS] * bool(find(IN_EVENTS))
    read = calendar_read(since)
    if found or read:
        raise Wrong(f"with the events off there is {found}, and myGlass read the calendar: {read}")
    if calendar_asked()[0] is not True:
        raise Unseen("Android does not allow the calendar any more: this is about a source turned off where it is allowed")
    return "nothing was found or read, with the calendar allowed"


def events_quiet():
    """Nothing of the events, nor what was typed for them, is in what myGlass has written in the log, or in any of its files."""
    said, files = nothing_told(EVENT_WORDS), kept_by(APP)
    if f"data/user/0/{APP}/files/search.json" not in files:
        raise Unseen(f"of the files of myGlass only these were read: {sorted(files)[:20]}")
    ways = [word.lower().encode(way) for word in EVENT_WORDS for way in ("utf-8", "utf-16-le")]
    kept = [name for name, inside in files.items() if any(word in inside.lower() for word in ways)]
    if kept:
        raise Wrong(f"there is something of the events in {kept}")
    return f"{said}; nor any of its {len(files)} files"


def an_agenda():
    """The events are in the calendar, and the search looks there: allowed by the short way."""
    some_events()
    adb("shell", f"pm grant {APP} android.permission.READ_CALENDAR")
    looks_in(groups={"Events": True})


# How many events of the long calendar repeat every week: each has some 105 times in the two years that the search reads.
WEEKLY = 20


def events_many():
    """With more than 2,000 times of events the apps are found for their letters, and the events come under them. How long the
    calendar took to be read, and how many times it had, is what myGlass writes in the log."""
    _, midnight, _ = emulator_day()
    for n in range(WEEKLY):
        an_event(f"Zanzibar {n:02d}", midnight - 371 * 86400 + n * 3600, midnight - 371 * 86400 + n * 3600 + 1800, rule="FREQ=WEEKLY")
    since = clock()
    look_for("zanzibar", IN_EVENTS, within=45)
    if not on_screen(lambda: said_as(r"Zanzibar \d\d\. .+"), 20):
        raise Wrong(f"none of the {WEEKLY} events that repeat is found. On the screen: {words()}")
    picture("events-many-found")
    read = calendar_read(since)
    times = [int(one) for line in read for one in re.findall(r"(\d+) times", line)]
    if not times or max(times) < 2000:
        raise Wrong(f"the calendar was read with fewer than 2,000 times of events: {read}")
    # What a person sees of that, here where a frame takes a second: the letters of an app find it as they do anywhere else.
    began = time.monotonic()
    look_for("cal", CALENDAR[0], read=False)
    return f"{'; '.join(read)}; {CALENDAR[0]} was found for its letters {time.monotonic() - began:.0f} s after the search was opened"


def events_long():
    """An event whose title has 10,000 letters, and its place 2,000, as another app may write them: its card says the first ones, it is
    as high as a card, and myGlass is the same all the time. One with no title says that it has none."""
    _, midnight, _ = emulator_day()
    was = running()
    an_event("Bislacco " + "a" * 9991, midnight + 4 * 86400 + 9 * 3600, midnight + 4 * 86400 + 10 * 3600, "Ottone " + "b" * 1993)
    an_event(None, midnight + 2 * 86400 + 9 * 3600, midnight + 2 * 86400 + 10 * 3600)
    look_for("bislacco", IN_EVENTS, within=30)
    long = lambda: next(((said, box) for names, box in screen() for said in names if said.startswith("Bislacco aaaa") and len(box) == 4), None)
    if not on_screen(long, 20):
        raise Wrong(f"the event of 10,000 letters is not found by its first word. On the screen: {words()}")
    picture("events-long-found")
    said, box = long()
    if running() != was or len(said) > 400 or height_dp(box) > 200:
        raise Wrong(f"with a title of 10,000 letters myGlass is {running()} (it was {was}), its card says {len(said)} letters and is {height_dp(box):.0f} dp high")
    look_for("dopodomani", within=30)
    if not on_screen(lambda: event_said("Senza titolo"), 20):
        raise Wrong(f"the event without a title is not there the day after tomorrow, as one with no title. On the screen: {words()}")
    picture("events-long-untitled")
    return f"the card says {len(said)} letters of it, and is {height_dp(box):.0f} dp high; {event_said('Senza titolo')[0]}"


def events_taken_back():
    """Android takes the calendar back while some events are found, and ends myGlass: it is there again, finds the rest, offers to look
    there too, and its page says that Android does not allow it. Allowed again, they are found."""
    look_for("dentista", IN_EVENTS, within=30)
    was = running()
    restart(lambda: adb("shell", f"pm revoke {APP} android.permission.READ_CALENDAR"))
    look_for("domani", TRY_EVENTS, within=30)
    if said_as(r"Domani · .+") or event_said(DENTIST) or event_said(EVE):
        raise Wrong(f"with the calendar taken back an event is still found. On the screen: {words()}")
    picture("events-taken-back-offer")
    where_to_look()
    says_no(IN_EVENTS)
    picture("events-taken-back-page")
    adb("shell", f"pm grant {APP} android.permission.READ_CALENDAR")
    restart()
    look_for("dentista", IN_EVENTS, within=30)
    return f"myGlass was {was}, then {running()}"


# Where the pictures of the events are taken: the themes and grounds of the others, Monokai too, and letters twice as large.
EVENTS_ON = (("light", "light", None, 1.0), ("dark", "dark", None, 1.0), (PAPER, PAPER, None, 1.0), ("monokai", "monokai", None, 1.0),
             ("light-on-a-dark-photo", "light", "night.png", 1.0), ("letters-200", "light", "night.png", 2.0))
# And what else is looked for in some of them: one that repeats, one of more days, one that is going on.
EVENTS_TOO = {"light": ("tennis", "oggi"), "dark": ("ferie",), "monokai": ("tennis",), "light-on-a-dark-photo": ("ferie",), "letters-200": ("tennis",)}


def events_themes():
    """Pictures, to be looked at: the card of an event with the keyboard, which marks it for Go, and without; the events of tomorrow
    under its name, a card and a row; in some, the card of one that repeats, of one of more days, of one that is going on. On a light,
    a dark and a white ground, in Monokai, with the light theme over a dark photo, and there with letters twice as large."""
    put_photos()
    first, larger = settings(), "settings put system font_scale {}"
    try:
        for name, id, behind, letters in EVENTS_ON:
            if letters > 1:
                adb("shell", larger.format(letters))
                time.sleep(3)
            start_with({**first, "theme": id, "photo": behind})
            look_for("dentista", IN_EVENTS, within=30, read=False)
            field = find("dentista")
            on_screen(lambda: event_said(DENTIST), 20)
            picture(f"events-themes-{name}-typed")
            begin_to_scroll(field)
            picture(f"events-themes-{name}-card")
            for typed in ("domani", *EVENTS_TOO.get(name, ())):
                look_for(typed, within=30)
                on_screen(lambda: find(IN_EVENTS) or said_as(r"(Oggi|Domani) · .+"), 20)
                picture(f"events-themes-{name}-{typed}")
    finally:
        adb("shell", larger.format(1.0))
        time.sleep(3)
        start_with(first)
        home()


# The widget of the events, «Agenda» (impegni.md, widget.md). On a new phone nobody has let myGlass read the calendar: its question
# comes when the widget is put on the Home. Its events are made up, in the calendar of the events (a_calendar), at hours of the
# emulator's own day: a breakfast that is going on, a lunch tomorrow, a birthday all day the day after; and while a check looks,
# a call that begins and ends.
AGENDA = "Agenda"
AGENDA_MAY_I = "Far vedere i tuoi impegni?"
# Its last two words stay on one line, with a space that doesn't break.
AGENDA_REFUSED = f"{AGENDA}. Android non lo permette ancora: tocca per\u00a0chiederlo."
BRUNA, OTTAVIA, OTTAVIA_LATE, UGO, IVO = "Colazione con Bruna", "Pranzo dalla zia Ottavia", "Merenda dalla zia Ottavia", "Compleanno di Ugo", "Telefonata a Ivo"
# The words of those events, none of which is to be anywhere but in the calendar: in the log all of them, in the files the longer
# ones, which no picture and no compiled code has by chance.
AGENDA_KEPT = {"Bruna", "Ottavia", "Merenda", "Colazione", "Compleanno", "Telefonata", "Zibaldone", "Ripasso"}
AGENDA_WORDS = AGENDA_KEPT | {"Ugo", "Ivo"}
WEEKDAYS = "lunedì", "martedì", "mercoledì", "giovedì", "venerdì", "sabato", "domenica"
# The midnight of the day on which they were made: what is tomorrow for them is so until the next one.
AGENDA_MADE = []


def agenda_ready():
    """The events of the widget, made once: a breakfast that began twenty minutes ago, a lunch tomorrow, a birthday all day after it."""
    if AGENDA_MADE:
        return
    now, midnight, zone = emulator_day()
    hour, day = 3600, 86400
    said_ = [an_event(BRUNA, now - hour // 3, now + hour + hour // 6), an_event(OTTAVIA, midnight + day + 13 * hour, midnight + day + 14 * hour + hour // 2),
             an_event(UGO, midnight + zone + 2 * day, 0, days=1)]
    have = adb("shell", f"content query --uri {EVENTS} --projection title")
    missing = [title for title in (BRUNA, OTTAVIA, UGO) if f"title={title}" not in have]
    if missing:
        raise Unseen(f"the calendar of the emulator did not take {missing}: {' '.join(one for one in said_ if one)[:300]}")
    AGENDA_MADE[:] = [midnight]


def agenda_on():
    """The events are there, myGlass may read the calendar, and the widget of the events is at the top of the first page, where the
    Home button leads: all by the short way."""
    agenda_ready()
    adb("shell", f"pm grant {APP} android.permission.READ_CALENDAR")
    saved = settings()
    tiles = [tile for tile in saved["home"]["tiles"] if tile.get("app") and not tile.get("page") and tile.get("row", 0) > 1]
    saved["home"]["tiles"] = [{"id": "agenda", "widget": json.loads((WIDGETS / "11-agenda.json").read_text()), "col": 0, "row": 0, "w": 4, "h": 2}, *tiles]
    start_with(saved)
    home(fault=Wrong)


def agenda_day():
    """Tomorrow is still the day after the one on which the events were made: past midnight a check would expect something else."""
    if AGENDA_MADE and emulator_day()[1] != AGENDA_MADE[0]:
        raise Unseen("midnight came while the checks ran, and tomorrow is another day")


def agenda_today():
    """How the widget begins what it says when it knows the calendar: the day of the week and of the month, «Giovedì 24.»"""
    weekday, day = adb("shell", "date '+%u %d'").split()
    return f"{WEEKDAYS[int(weekday) - 1].capitalize()} {int(day)}."


def agenda_said():
    """What may be a widget of the events, as it is said to who has the screen read aloud, and where it is: [(what, box)]. Another
    widget may begin with the day too."""
    begins = re.compile(rf"({AGENDA}$|{AGENDA}\. |({'|'.join(WEEKDAYS)}) \d+\. )", re.I)
    return [(said, box) for names, box in screen() for said in names if len(box) == 4 and begins.match(said)]


def agenda_says(wanted, after, within=25):
    """A widget of the events says something that is [wanted], or it is wrong: what it says, and where it is."""
    seen_ = [[]]

    def there():
        seen_.append(agenda_said())
        return any(wanted(said) for said, _ in seen_[-1])
    if not on_screen(there, within):
        raise Wrong(f"{after} the widget says {[said for said, _ in seen_[-1]]!r}. On the screen: {words()}")
    return next((said, box) for said, box in seen_[-1] if wanted(said))


def calendar_buttons():
    """Android's question for the calendar: where its no is, and where its yes; each None while it isn't asking."""
    no = lambda: next((box for id in ("permission_deny_button", "permission_deny_and_dont_ask_again_button") for box in views(resource_id=f"com.android.permissioncontroller:id/{id}")), None)
    yes = lambda: next(iter(views(resource_id="com.android.permissioncontroller:id/permission_allow_button")), None)
    return no, yes


def calendar_watched():
    """How many times myGlass listens to the calendar of the phone for changes, as Android says it."""
    who, said_ = running(), adb("shell", "dumpsys", "content")
    (OUT / "agenda-observers.txt").write_text(said_)
    if not who or ": pid=" not in said_:
        raise Unseen("Android does not say who listens to what: see agenda-observers.txt")
    return len(re.findall(rf"com\.android\.calendar\S*: pid={who}\b", said_))


def until_moment(at):
    """Waits for the clock of the emulator to be at [at], in seconds."""
    left = at - emulator_day()[0]
    if left > 0:
        time.sleep(left)


def agenda_asked():
    """From the page of the widgets the widget of the events goes on the Home, and at once myGlass asks whether it may read the
    calendar. With Non ora it stays there and says what is missing: Android was asked nothing, and the calendar was not read. A
    touch on it asks again."""
    edit()
    go(lambda: tap("Widget"), "Nuovo widget")
    bring(AGENDA)
    picture("agenda-gallery")
    saves(lambda: tap(AGENDA), lambda saved: any(one.get("name", {}).get("it") == AGENDA for one in widgets(saved)), "the widget")
    if not wait(AGENDA_MAY_I, NOT_NOW, GO_ON):
        raise Wrong(f"the widget is saved, and nobody was asked. On the screen: {words()}")
    picture("agenda-question")
    go(lambda: tap(NOT_NOW), "Fine", AGENDA_REFUSED, fault=Wrong)
    go(lambda: tap("Fine"), "Cerca", AGENDA_REFUSED)
    picture("agenda-not-allowed")
    if calendar_asked() != (False, False) or calendar_read():
        raise Wrong(f"with Non ora Android has the calendar as (allowed, asked) {calendar_asked()}, and myGlass read it: {calendar_read()}")
    go(lambda: tap(AGENDA_REFUSED), AGENDA_MAY_I, GO_ON, fault=Wrong)
    return f"the widget is at {find(AGENDA_REFUSED)}, and says: {AGENDA_REFUSED}"


def agenda_no():
    """Continua brings Android's question. After its no the widget still says what is missing, and nothing asks again by itself,
    not even when myGlass starts again; the calendar was not read."""
    # From here on it is at the top of the first page, where the Home button leads, in the place of the widgets that were there:
    # after a new start the Home is there.
    saved = settings()
    tiles = saved["home"]["tiles"]
    mine = next(tile for tile in tiles if (tile.get("widget") or {}).get("name", {}).get("it") == AGENDA)
    saved["home"]["tiles"] = [dict(mine, page=0, col=0, row=0), *(tile for tile in tiles if tile.get("app") and not tile.get("page") and tile.get("row", 0) > 1)]
    start_with(saved)
    home(fault=Wrong)
    no, _ = calendar_buttons()
    go(lambda: tap(AGENDA_REFUSED), AGENDA_MAY_I, GO_ON)
    for _ in range(2):
        tap(GO_ON)
        if until(no, 20):
            break
    else:
        raise Wrong(f"Continua did not bring Android's question. In front: {front()}. On the screen: {words()}")
    picture("agenda-android")
    touch("swipe", *centre(no()) * 2, 60)
    if not wait("Cerca", AGENDA_REFUSED, within=20) or find(AGENDA_MAY_I):
        raise Wrong(f"after Android's no the Home does not say what is missing, or asks again. On the screen: {words()}")
    restart()
    home(fault=Wrong)
    time.sleep(5)
    if find(AGENDA_MAY_I) or no() or not find(AGENDA_REFUSED):
        raise Wrong(f"started again after a no, myGlass asked by itself, or its widget does not say what is missing. On the screen: {words()}")
    picture("agenda-refused-again")
    if calendar_asked() != (False, True) or calendar_read():
        raise Wrong(f"after a no Android has the calendar as (allowed, asked) {calendar_asked()}, and myGlass read it: {calendar_read()}")
    return "Android asked once, and was told no"


def agenda_yes():
    """A touch on it asks again; after Android's yes it has the events, the one going on until when it ends, and tomorrow's under its
    name. The yes is for the search too, which looks among the events from then on."""
    agenda_day()
    _, yes = calendar_buttons()
    go(lambda: tap(AGENDA_REFUSED), AGENDA_MAY_I, GO_ON)
    for _ in range(2):
        tap(GO_ON)
        if until(yes, 20):
            break
    else:
        raise Wrong(f"Continua did not bring Android's question again. In front: {front()}. On the screen: {words()}")
    touch("swipe", *centre(yes()) * 2, 60)
    today = agenda_today()
    said_, _ = agenda_says(lambda said: said.startswith(f"{today} {BRUNA}, fino a") and f"Domani: {OTTAVIA}, dalle 13:00 alle 14:30." in said, "allowed,", 30)
    picture("agenda-allowed")
    if find(AGENDA_MAY_I):
        raise Wrong("it is allowed, and the question is still there")
    if looks().get("Events") is not True or calendar_asked() != (True, True):
        raise Wrong(f"after a yes the events of the search are saved as {looks()}, and Android has the calendar as (allowed, asked) {calendar_asked()}")
    return f"{said_} In the log: {'; '.join(calendar_read())}"


def agenda_taps():
    """A touch on an event opens it in the calendar of the phone, from when to when it is; one beside the events, under today, opens
    the calendar. Neither is counted among the apps opened more. The calendar of the emulators falls over an event opened as
    Android documents it (events_open): for the first touch it is turned off, and the friend is the calendar, and says what it was
    given."""
    home(fault=Wrong)
    _, (left, top, right, bottom) = agenda_says(lambda said: said.startswith(f"{agenda_today()} {BRUNA}"), "at the top of the first page,")
    # (AgendaLayout) The widget is 7 dp in its tile, and its words 16 dp in it on a pane, 8 with none, where they are a sixth larger:
    # the column of today is 100 dp wide, or 117, and a row 37 dp high, or 43. These points are in both.
    event, beside = (left + dp(7 + 16 + 118 + 30), top + dp(7 + 30)), (left + dp(7 + 30), bottom - dp(7 + 25))
    calendar, breakfast = CALENDAR[1], events_titled(BRUNA)
    try:
        adb("shell", "pm", "disable-user", "--user", "0", calendar)
        opener = who_opens("-a", "android.intent.action.VIEW", "-t", "vnd.android.cursor.item/event", "-d", f"{EVENTS}/1")
        if opener != FRIENDLY:
            raise Unseen(f"with {calendar} turned off, an event is opened by {opener}, and not by the friend")
        for _ in range(2):
            touch("swipe", *event * 2, 60)
            if until(lambda: front() == FRIENDLY, 15):
                break
        else:
            raise Wrong(f"a touch on the first event opened {front()}, and not the calendar")
        on_screen(event_given, 15)
        picture("agenda-event")
        given = event_given()
        # (agenda_ready) The breakfast lasts an hour and a half.
        if not given or breakfast.get(given[1]) != given[0] or given[2] - given[1] != 5400 * 1000:
            raise Wrong(f"{BRUNA}, the event {breakfast}, is to open from when it began to an hour and a half after: the calendar was"
                        f" given {given}. On the screen: {words()}")
        home()
        leave(FRIENDLY)
    finally:
        adb("shell", "pm", "enable", calendar)
    home()
    for _ in range(2):
        touch("swipe", *beside * 2, 60)
        if until(lambda: front() == calendar, 15):
            break
    else:
        raise Wrong(f"a touch beside the events opened {front()}, and not the calendar")
    picture("agenda-calendar")
    home()
    if calendar in adb("shell", "cat", COUNTED):
        raise Wrong(f"the calendar opened from the widget is counted among the apps opened more: {adb('shell', 'cat', COUNTED)[:200]}")
    return f"the first event at {event}, given to the calendar as {given[0]} from {given[1]} to {given[2]}; the calendar from {beside}"


def agenda_quiet():
    """Nothing of the events of the widget is in what myGlass wrote in the log, nor in any of its files."""
    said_, files = nothing_told(AGENDA_WORDS), kept_by(APP)
    if f"data/user/0/{APP}/files/settings.json" not in files:
        raise Unseen(f"of the files of myGlass only these were read: {sorted(files)[:20]}")
    ways = [word.lower().encode(way) for word in AGENDA_KEPT for way in ("utf-8", "utf-16-le")]
    kept = [name for name, inside in files.items() if any(word in inside.lower() for word in ways)]
    if kept:
        raise Wrong(f"there is something of the events in {kept}")
    return f"{said_}; nor any of its {len(files)} files"


def agenda_changes():
    """An event that begins in less than a minute is said with its hours; when it begins, until when it goes on; when it is over it is
    gone. One that changes in the calendar changes on the widget. Nobody touched anything, the calendar was read only then, and in a
    minute with nothing changing it was not read at all."""
    agenda_day()
    now, midnight, _ = emulator_day()
    if now + 300 > midnight + 86400:
        raise Unseen("it is too near midnight for an event that begins and ends in the next two minutes")
    since, begin, end = clock(), now + 45, now + 105
    an_event(IVO, begin, end)
    agenda_says(lambda said: f"{IVO}, dalle " in said, "with an event that begins in 45 seconds,")
    picture("agenda-soon")
    until_moment(begin)
    agenda_says(lambda said: f"{IVO}, fino alle " in said, "once it began,", 20)
    picture("agenda-begun")
    until_moment(end)
    agenda_says(lambda said: IVO not in said and BRUNA in said, "once it was over,", 20)
    which = re.search(r"_id=(\d+)", adb("shell", f"content query --uri {EVENTS} --projection _id:title --where {shlex.quote(f'title={chr(39)}{OTTAVIA}{chr(39)}')}"))
    if not which:
        raise Unseen(f"the calendar of the emulator does not have {OTTAVIA}")
    adb("shell", f"content update --uri {EVENTS}/{which[1]} --bind title:s:{shlex.quote(OTTAVIA_LATE)}")
    said_, _ = agenda_says(lambda said: f"Domani: {OTTAVIA_LATE}, " in said, "with its event changed in the calendar,", 20)
    picture("agenda-changed")
    reads = calendar_read(since)
    quiet = clock()
    time.sleep(65)
    more = calendar_read(quiet)
    done = f"read {len(reads)} times from the new event to the change, and {len(more)} in the minute after: {'; '.join(reads + more)}"
    # Once each for the new event, its beginning, its end and the change; and once more if a change is told twice, far apart.
    if len(reads) > 6 or more:
        raise Wrong(f"the calendar is read when nothing changed: {done}")
    return f"{said_} The calendar {done}"


def agenda_still():
    """While nothing changes the widget of the events has nothing drawn again; with another app in front myGlass doesn't listen to
    the calendar any more, until the Home is back."""
    home()
    agenda_says(lambda said: BRUNA in said, "on the Home,")
    time.sleep(3)
    before = drawn_frames()
    time.sleep(12)
    drawn = drawn_frames() - before
    here = calendar_watched()
    adb("shell", "am", "start", "-W", "-a", "android.settings.SETTINGS")
    if not until(lambda: front() == "com.android.settings", 20):
        raise Unseen(f"Android's settings did not open. In front: {front()}")
    until(lambda: calendar_watched() != here, 20)
    away = calendar_watched()
    home()
    until(lambda: calendar_watched() == here, 20)
    back = calendar_watched()
    said_ = f"{drawn} frames in twelve seconds; myGlass listens to the calendar {here} times on the Home, {away} with another app in front, {back} back on it"
    # Of twelve seconds one may have a new minute in it, for a clock on the Home.
    if drawn > 2:
        raise Wrong(f"while nothing changed the Home was drawn again: {said_}")
    if not here or away or back != here:
        raise Wrong(f"myGlass should listen to the calendar only while the Home is there: {said_}")
    return said_


def agenda_spoiled():
    """What another app may write in the calendar takes nothing down: an event with no title says that it has none, one of 10,000
    letters is said in few, and more than two hundred times in the week leave the widget with what it has room for. myGlass is the
    same all the time, and says in the log only how many it read, and in how long."""
    agenda_day()
    now, _, _ = emulator_day()
    was, since = running(), clock()
    an_event(None, now + 600, now + 2400)
    an_event("Zibaldone " + "z" * 9990, now + 900, now + 2700)
    said_, _ = agenda_says(lambda said: "Senza titolo, dalle " in said and "Zibaldone zzz" in said, "with an event with no title and one of 10,000 letters,")
    picture("agenda-untitled")
    if len(said_) > 700:
        raise Wrong(f"of a title of 10,000 letters the widget says {len(said_)} letters")
    # Every day: of twelve every two hours the calendar of the emulator gave no time at all.
    for n in range(30):
        an_event(f"Ripasso {n:02d}", now - 86400 + n * 300, now - 86400 + n * 300 + 1800, rule="FREQ=DAILY")
    agenda_says(lambda said: "Ripasso " in said, "with more than two hundred times of events in the week,", 40)
    picture("agenda-many")
    read = calendar_read(since)
    if running() != was:
        raise Wrong(f"myGlass started again: it is {running()}, and it was {was}")
    local = "caller_is_syncadapter=true&account_name=Prova&account_type=LOCAL"
    adb("shell", f"content delete --uri '{EVENTS}?{local}' --where {shlex.quote(chr(39).join(('title LIKE ', 'Ripasso%', ' OR title LIKE ', 'Zibaldone%', ' OR title IS NULL')))}")
    agenda_says(lambda said: "Ripasso" not in said and "Zibaldone" not in said and BRUNA in said, "with those events gone again,")
    return f"{len(said_)} letters said with the long one; in the log: {'; '.join(read)}"


def agenda_taken_back():
    """Android takes the calendar back, and ends myGlass: it is there again with the Home as it was, the widget says what is missing,
    and nothing asks by itself."""
    before = settings()["home"]
    restart(lambda: adb("shell", f"pm revoke {APP} android.permission.READ_CALENDAR"))
    home(fault=Wrong)
    if not wait(AGENDA_REFUSED, within=20):
        raise Wrong(f"with the calendar taken back the widget does not say what is missing. On the screen: {words()}")
    time.sleep(4)
    if find(AGENDA_MAY_I) or calendar_buttons()[0]():
        raise Wrong("with the calendar taken back, myGlass asked by itself")
    picture("agenda-taken")
    after = settings()["home"]
    if after != before:
        raise Wrong(f"with the calendar taken back the Home is not as it was: {[tile.get('id') for tile in before['tiles']]} and now {[tile.get('id') for tile in after['tiles']]}")
    return f"the widget says: {AGENDA_REFUSED}"


# The things of a house, that another app has and gives to the search (docs/SOURCES.md): in the emulator it is the friend, once
# it is opened to be like one with a house. It writes in the log each time that somebody asks it for something. Beside it
# there may be the same app twice more, as the two that myGlass must not believe, with a key of their own: one that nobody
# knows, and one with the name of Plancia; and the Plancia that people have.

STRANGER, IMPOSTOR, PLANCIA = (Path(os.environ.get(name, f"{name.lower()}.apk")) for name in ("STRANGER", "IMPOSTOR", "PLANCIA"))
STRANGE, KNOWN = f"{FRIENDLY}.stranger", "it.plancia.ha"
IN_HOUSE, IN_PEOPLE, TRY_HOUSE, TRY_PEOPLE = "Casa", "Contatti", "Cerca anche in casa", "Cerca anche nei contatti"
# What it has: in one room a lamp, a sensor and a blind; a lamp that never says what became of it, and a plug, in another; and
# outside what may open the house, for which it offers something to do all the same.
VERANDA, LOFT = "Veranda", "Soppalco"
LAMP, WARM, BLIND = "Luce veranda", "Temperatura veranda", "Tapparella veranda"
SLOW_LAMP, PLUG = "Faretto bacheca", "Presa acquario"
OUTSIDE = "Cancello vialetto", "Basculante rimessa", "Serratura portone"
LET_IN, NO_ANSWER, NOT_SEEN = "Let myGlass in", "Friend non risponde", "Inviato, nessuna conferma"
# In its kitchen a lamp that dims and one that does not, a player that plays something, and how warm it is; and two people who
# live in the house, of whom it says where one is. The search never shows them as things.
KITCHEN, ISLAND, SHELF, SPEAKER, THERMOMETER = "Cucina", "Lampada isola", "Pensile", "Altoparlante", "Termometro"
TUNE, LIVING, GYM, WHERE = "Maree di vetro · Banda Nebbiolina", ("Ginevra", "Ottavio"), "Palestra", ("45.070312", "7.686856")
# And a second player there, which plays too: the bar of the music is for the first, and stays with it once a hand pauses it.
RADIO, RADIO_TUNE = "Radiolina", "Onde di sale · Coro Brezzamarina"
# The board of the kitchen, as who reads the screen hears it: the button of its lights, and its two bars.
LIGHTS_OFF, LIGHTS_ON, BRIGHTNESS, VOLUME = f"Spegni le luci di {KITCHEN}", f"Accendi le luci di {KITCHEN}", "Luminosità", "Volume"
# Where the two people are, as their rows say it; the contact that has the name of one, with a mobile number; and what the
# friend writes when it is opened as the map of the phone, which the emulators have no other of.
AT_GYM, AT_HOME, CONTACT, MOBILE = f"{GYM} · da 2 ore", r"In casa · da \d+ (min|ora|ore)", "Ginevra Bianchi", "Cellulare"
PLACE = f"A place: geo:{WHERE[0]},{WHERE[1]}?q={WHERE[0]},{WHERE[1]}({LIVING[0]})"
# What the row of somebody says where the house does not tell where its people are.
UNTOLD = "Friend non dice dove si trova"
# Which app may be asked for a house was said with a finger here, and is kept where no copy goes.
GRANTED = f"/data/user/0/{APP}/no_backup/granted.json"


def house_is(like, app=FRIENDLY):
    """This app, the friend or one like it, is opened to be like one with a house: from then on Android has its door. Its
    process begins again, and with it whoever has never had an answer from it."""
    adb("shell", "am", "force-stop", app)
    adb("shell", "am", "start", "-W", "-n", f"{app}/{FRIENDLY}.FriendActivity", "--es", "like", like)
    if not until(lambda: f"{FRIENDLY}.House" in adb("shell", "dumpsys", "package", app).partition("enabledComponents:")[2], 30):
        raise Unseen(f"{app} was opened to have a house, and Android has no door of it")


def asked_house(app=FRIENDLY):
    """What myGlass has asked the house of this app for since the emulator is there, as that app has written it."""
    log = adb("shell", "logcat", "-d", "-s", "Friend")
    return re.findall(rf"The house of {re.escape(app)} is asked by {re.escape(APP)}: (\w+)\s*$", log, re.M)


def told_to_do():
    """How many times the friend was told to do something in its house."""
    return asked_house().count("act")


def told_last():
    """What the friend was last told to do there."""
    return (re.findall(r"The house is told: (\w+)", adb("shell", "logcat", "-d", "-s", "Friend")) or [None])[-1]


def house_page():
    """The page that says where to look, from the search. The sign for it may be there only while nothing is written."""
    if not find(OPTIONS):
        go(on(CLEAR), FIELD, OPTIONS, fault=Wrong)
    go(on(OPTIONS), "Cosa trova", fault=Wrong)


def push_of(thing):
    """The button of this thing: what it says now, and where it is. None if it has none. Only a row has one: the name of the
    thing alone may be what is typed in the field."""
    return next(((name.partition(", ")[0], box) for names, box in screen() for name in names if name.endswith(f", {thing}") and len(box) == 4), None)


def need_push(thing, word):
    """Where the button is that says this for this thing."""
    if not on_screen(lambda: (push_of(thing) or [None])[0] == word, 12):
        raise Wrong(f"the button of {thing} is to say {word}, and it is {push_of(thing)}. On the screen: {words()}")
    return push_of(thing)[1]


def warmth():
    """How warm it is in the room of the friend, as it is written on the screen."""
    said = next((name for names, _ in screen() for name in names if re.fullmatch(rf"{VERANDA} · [\d,]+ °C", name)), None)
    return float(re.search(r"[\d,]+", said)[0].replace(",", ".")) if said else None


def house_on():
    """As long as no app has a house nothing says that there could be one. Then the search offers it before the rest, and a
    touch there opens that app, where somebody lets myGlass in; before that it was asked for nothing. Back from there what was
    asked for is found: the board of the room that it names, and the things by their name, their room and what they are. While
    somebody looks at one that is old it is asked for again, and is written anew where it is."""
    look_for("veranda", TRY_PEOPLE, MORE_FILES)
    house_page()
    bring(IN_MUSIC)
    if find(IN_HOUSE):
        raise Wrong(f"there is no app with a house, and the page has {IN_HOUSE}. On the screen: {words()}")
    put_app(FRIEND, "the friend")
    house_is("house")
    look_for("veranda", TRY_HOUSE, TRY_PEOPLE)
    if find(MORE_FILES) or centre(find(TRY_HOUSE))[1] > centre(find(TRY_PEOPLE))[1]:
        raise Wrong(f"the house is to be offered first, and with one other. On the screen: {words()}")
    if asked_house():
        raise Wrong(f"nobody has wanted the house yet, and it was asked for {asked_house()}")
    picture("house-on-offer")
    go(on(TRY_HOUSE), LET_IN, fault=Wrong, within=25)
    if set(asked_house()) != {"hello"}:
        raise Wrong(f"the friend has not let myGlass in, and was asked for {asked_house()}")
    go(on(LET_IN), "Friend")
    back()
    # The board of the room: the button of its lights, and a tile for each other thing, whose button says what it does.
    there = lambda: heading_of(VERANDA).startswith(f"{VERANDA}, Luce spenta") and (push_of(BLIND) or [None])[0] == "Apri"
    if not wait("veranda", IN_HOUSE, LAMP, WARM, f"Accendi le luci di {VERANDA}", within=30) or not on_screen(there, 10):
        raise Wrong(f"back from the friend, which has let myGlass in, its house is not there. It was asked for {asked_house()}. On the screen: {words()}")
    if asked_house().count("refresh") != 1 or told_to_do():
        raise Wrong(f"a house that had never looked is to be told to once, and nothing else: {asked_house()}")
    picture("house-on-found")
    if looks() != {"House": True} or FRIENDLY not in adb("shell", "cat", GRANTED):
        raise Wrong(f"what is saved is {looks()}, and what is allowed is {adb('shell', 'cat', GRANTED)[:200]}")
    look_for("bacheca", IN_HOUSE, SLOW_LAMP, f"{LOFT} · Spenta")
    look_for("luci giardino")
    if any(map(find, OUTSIDE)) or find(IN_HOUSE):
        raise Wrong(f"there is no lamp outside, and something of the house is found for one. On the screen: {words()}")
    look_for("temperatura", IN_HOUSE, WARM)
    before, since = warmth(), time.monotonic()
    if before is None:
        raise Wrong(f"{WARM} does not say how warm it is. On the screen: {words()}")
    if not on_screen(lambda: (warmth() or 0) > before, 75):
        raise Wrong(f"for {time.monotonic() - since:.0f} s somebody has looked at {before} °C, and it was not asked for again: {asked_house()}")
    picture("house-on-warmer")
    return f"it said {before} °C, and {warmth()} °C {time.monotonic() - since:.0f} s later"


def house_act():
    """A touch on the button of a lamp turns it on, and the row says so; two quick ones do no more than one, and a finger that
    goes on from there to scroll, or slides along the button, does nothing. What may open the house has no button, whatever its
    app offers. A plug wants a second touch, and forgets the first; Go on the keyboard never does anything to a thing, and
    opens only the one that its app shows. Of a lamp that never answers it is said that it was told, and not that it is on.
    What reads the screen aloud pushes a button as a finger does."""
    process, said = running(), []
    look_for("luce veranda", IN_HOUSE, LAMP, f"{VERANDA} · Spenta")
    at, before = centre(need_push(LAMP, "Accendi")), told_to_do()
    with no_hold():
        stroke(at, -90)
    if told_to_do() != before:
        raise Wrong("a finger that came down on the button of a lamp and went on to scroll has turned it on")
    look_for("luce veranda", IN_HOUSE, LAMP, f"{VERANDA} · Spenta")
    x, y = centre(need_push(LAMP, "Accendi"))
    touch("swipe", x - dp(14), y, x + dp(14), y, 300)
    time.sleep(3)
    if told_to_do() != before:
        raise Wrong("a finger that slid along the button of a lamp has turned it on")
    gap = two_touches(centre(need_push(LAMP, "Accendi")))
    if not until(lambda: told_to_do() > before, 10):
        raise Wrong(f"the button of a lamp was touched, and the friend was not told. On the screen: {words()}")
    if not wait(f"{VERANDA} · Accesa", within=20) or told_to_do() != before + 1:
        # Too late after the first it is another touch, for what the button says by then.
        soon(gap)
        raise Wrong(f"two quick touches on the button of a lamp are to turn it on, and the friend was told {told_to_do() - before} things. On the screen: {words()}")
    need_push(LAMP, "Spegni")
    picture("house-act-on")
    said.append(f"two touches {gap} ms apart were one")

    # The board of the garden, where they are: each says how it is.
    look_for("giardino", IN_HOUSE, *OUTSIDE, "Chiuso", "Chiusa a chiave")
    pushed = {thing: push_of(thing) for thing in OUTSIDE if push_of(thing)}
    if pushed:
        raise Wrong(f"what may open the house has a button: {pushed}")
    picture("house-act-outside")
    for thing in OUTSIDE:
        touch("tap", 1080 - dp(70), centre(find(thing))[1])
    time.sleep(3)
    if told_to_do() != before + 1 or front() != APP or not wait("giardino", *OUTSIDE):
        raise Wrong(f"a touch where the others have their button did something. In front: {front()}. The friend was asked for {asked_house()[-4:]}")

    # A plug is not "on" as a lamp is: whether it is a plug or a switch, it is with power or without, in words with no gender.
    look_for("acquario", IN_HOUSE, PLUG, f"{LOFT} · Con corrente")
    at = centre(need_push(PLUG, "Spegni"))
    touch("tap", *at)
    as_it_comes("house-act-asks", 1.2)
    time.sleep(3.5)
    need_push(PLUG, "Spegni")
    if told_to_do() != before + 1:
        raise Wrong("one touch has turned a plug off")
    for _ in range(3):
        adb("shell", f"input tap {at[0]} {at[1]}; sleep 0.9; input tap {at[0]} {at[1]}")
        if until(lambda: told_to_do() > before + 1, 6):
            break
    if not on_screen(lambda: find(f"{LOFT} · Senza corrente")) or told_to_do() != before + 2:
        raise Wrong(f"a plug was touched twice, and is to be off. The friend was told {told_to_do() - before - 1} times. On the screen: {words()}")
    picture("house-act-plug")

    look_for("acquario", IN_HOUSE, PLUG, read=False)
    field = find("acquario")
    keyboard_gone("Go on the keyboard, with a plug at the top", lambda: touch("keyevent", "KEYCODE_ENTER"), "acquario", PLUG, field=field)
    if front() != APP or told_to_do() != before + 2:
        raise Wrong(f"Go on the keyboard, with a plug at the top, did something. In front: {front()}. The friend was asked for {asked_house()[-4:]}")
    look_for("luce veranda", IN_HOUSE, LAMP, read=False)
    go(lambda: touch("keyevent", "KEYCODE_ENTER"), "In the house: light.veranda", fault=Wrong)
    if told_to_do() != before + 2:
        raise Wrong("Go on the keyboard, with a lamp at the top, has turned it off")

    look_for("bacheca", IN_HOUSE, SLOW_LAMP, f"{LOFT} · Spenta")
    touch("swipe", *centre(need_push(SLOW_LAMP, "Accendi")) * 2, 60)
    as_it_comes("house-act-doing", 1.8)
    if not wait(NOT_SEEN, within=25):
        raise Wrong(f"a lamp was told to go on and has not said that it did, and its row does not say that. On the screen: {words()}")
    picture("house-act-sent")

    look_for("luce veranda", IN_HOUSE, LAMP, f"{VERANDA} · Accesa")
    need_push(LAMP, "Spegni")
    said.append(f"who reads the screen was heard {read_and_pushed(f'Spegni, {LAMP}')} s after it was there")
    if not wait(f"{VERANDA} · Spenta", within=20) or told_to_do() != before + 4:
        raise Wrong(f"who has the screen read aloud has asked for the button of a lamp, and it is not off. The friend was told {told_to_do() - before - 3} times. On the screen: {words()}")
    if running() != process:
        raise Wrong(f"the process of myGlass was {process}, and is {running()}")
    return "; ".join(said)


def house_over():
    """The menu of another row is over all of them, and a touch right where a lamp has its button sends it away. A second one
    that comes at once is still for that menu, and does nothing to the lamp that it falls on; a later one does."""
    look_for("luce", IN_HOUSE, LAMP, "Da scaricare")
    word, box = push_of(LAMP) or (None, None)
    if word not in ("Accendi", "Spegni"):
        raise Wrong(f"the button of {LAMP} says {word}. On the screen: {words()}")
    at, told, title = centre(box), told_to_do(), find("Da scaricare")
    # What is under that title is an app that is not here, and held it says where it can be opened.
    go(lambda: touch("swipe", *(title[0] + dp(90), title[3] + dp(38)) * 2, 900), "Apri nel browser")
    menu = find("Apri nel browser")
    if menu[1] - dp(24) < at[1] < menu[3] + dp(24):
        raise Unseen(f"the menu lies on the button, at {menu} and {at}")
    # The menu has to be off the screen by then.
    gap = two_touches(at, apart=0.2)
    if not on_screen(lambda: not find("Apri nel browser")):
        raise Unseen(f"the menu is still there. On the screen: {words()}")
    time.sleep(3)
    if told_to_do() != told:
        if gap > 450:
            raise Unseen(f"the second touch came {gap} ms after the first was over: too late to be one of two")
        raise Wrong(f"a touch has sent a menu away, and the next one, {gap} ms after it, has told the friend to do something")
    touch("tap", *at)
    if not until(lambda: told_to_do() > told, 10):
        raise Wrong(f"the button of a lamp was touched long after the menu over it was gone, and the friend was not told. On the screen: {words()}")
    return f"the second of two touches came {gap} ms after the first had sent a menu away"


def as_it_comes(name, after):
    """A picture so many seconds after a touch, however much still moves: of what is there only for a while."""
    time.sleep(after)
    (OUT / f"{name}.png").write_bytes(adb("exec-out", "screencap", "-p", binary=True))


def read_and_pushed(name):
    """What is read aloud by this name is pushed by an app that reads the screen, with no finger. It is there only for this
    moment: while uiautomator looks at the screen Android sends every other one away, and lets it back after."""
    adb("shell", f"settings put secure enabled_accessibility_services {FRIENDLY}/{FRIENDLY}.Reader; settings put secure accessibility_enabled 1")
    said = lambda: re.findall(r"The reader has asked for it: (\w+)", adb("shell", "logcat", "-d", "-s", "Friend"))
    try:
        before, begun = len(said()), time.monotonic()
        for _ in range(15):
            time.sleep(1)
            adb("shell", f"am broadcast -a {FRIENDLY}.PUSH --es name {shlex.quote(name)}")
            if until(lambda: len(said()) > before, 2):
                if said()[-1] == "true":
                    return round(time.monotonic() - begun)
                before = len(said())
        raise Unseen(f"the reader found nothing that is called {name}, or was never there: {said()}")
    finally:
        adb("shell", "settings delete secure enabled_accessibility_services; settings put secure accessibility_enabled 0")


def house_rooms():
    """A room that is typed is a board: its name and what it says of itself, the bar of its lights, the bar of its music, and a
    tile for each other thing, whose button says what a touch does; what is on it has no row of its own. A player typed by its
    name is a row that says what it plays. Who lives in the house is never one of its things: they are among the contacts, with
    where they are."""
    # The name of a thing that has a button is not written for who reads the screen: its button says it.
    look_for("cucina", IN_HOUSE, BRIGHTNESS, VOLUME, LIGHTS_OFF, THERMOMETER)
    said = heading_of(KITCHEN)
    if not said.startswith(f"{KITCHEN}, 1 luce accesa"):
        raise Wrong(f"the board of {KITCHEN} says {said!r}. On the screen: {words()}")
    picture("house-rooms-kitchen")
    pushed = {thing: (push_of(thing) or [None])[0] for thing in (ISLAND, SHELF, SPEAKER, THERMOMETER)}
    if pushed != {ISLAND: "Spegni", SHELF: "Accendi", SPEAKER: "Pausa", THERMOMETER: None}:
        raise Wrong(f"on the board the buttons say {pushed}. On the screen: {words()}")
    if find(f"{KITCHEN} · Accesa") or find(f"{KITCHEN} · Spenta"):
        raise Wrong(f"what is on the board has a row too. On the screen: {words()}")
    look_for("altoparlante", IN_HOUSE, SPEAKER, f"{KITCHEN} · In riproduzione · {TUNE}")
    picture("house-rooms-player")
    for name, where in zip(LIVING, (re.escape(AT_GYM), AT_HOME)):
        look_for(name.lower())
        if not on_screen(lambda: said_as(where), 15) or find(IN_HOUSE):
            raise Wrong(f"{name} is to be among the contacts, with where they are, and not among the things. On the screen: {words()}")
    picture("house-rooms-people")
    look_for("persona")
    if on_screen(lambda: find(IN_HOUSE) or any(GYM in n or n.startswith("Persona") for names, _ in screen() for n in names), 8):
        raise Wrong(f"somebody of the house is found as a thing, for persona. On the screen: {words()}")
    return f"{KITCHEN} is a board, {said!r}; {SPEAKER} is a row that says what it plays; {', '.join(LIVING)} are among the contacts"


def said_as(pattern):
    """The first text on the screen that is all of this pattern, or None."""
    return next((name for names, _ in screen() for name in names if re.fullmatch(pattern, name)), None)


def heading_of(room):
    """What the board of this room says of itself, as who reads the screen hears its title: its name, and how it is."""
    return said_as(rf"{re.escape(room)}, .+") or ""


def way_to(name):
    """The arrow beside somebody, that opens the way there: what it says, and where it is. None if there is none."""
    return next(((said, box) for names, box in screen() for said in names if said.startswith(f"Indicazioni per raggiungere {name}") and len(box) == 4), None)


def told_lights():
    """How many times the friend was told to do something with all the lights of a room."""
    return asked_house().count("lights")


def a_mobile(name):
    """Somebody in the address book, whose number is a mobile one, as Android says the kind of a number."""
    adb("shell", f"content insert --uri {PEOPLE}/raw_contacts --bind account_type:n: --bind account_name:n:")
    ids = re.findall(r"_id=(\d+)", adb("shell", f"content query --uri {PEOPLE}/raw_contacts --projection _id"))
    if not ids:
        raise Unseen("the address book of the emulator took nobody")
    for kind, value, more in (("name", name, ""), ("phone_v2", NUMBER, " --bind data2:i:2")):
        adb("shell", f"content insert --uri {PEOPLE}/data --bind raw_contact_id:i:{ids[-1]} --bind mimetype:s:vnd.android.cursor.item/{kind} --bind data1:s:{shlex.quote(value)}{more}")


def house_board():
    """The board of a room does what its bars and tiles say. A lamp that does not dim is turned on by its tile, with one touch;
    the button of the bar of the lights turns all of them off, with one command for the room. A finger that goes up from that bar
    scrolls the list and tells nothing; one that goes along it sets how bright they are, from where they were, and that is told
    once, when it is lifted. One that Android takes away tells nothing, and the bar is as it was; and so does one that goes along
    it where the list has taken it out of the pane, and nobody sees it. The player pauses by the button of its bar, which stays
    with it while the other player of the room plays; and a lamp that is held has a bar of its own under its row, which tells
    nothing. What the search holds is weighed with the board on the screen, and with that bar open."""
    look_for("cucina", IN_HOUSE, BRIGHTNESS, VOLUME, LIGHTS_OFF, THERMOMETER)
    _, card, _ = weigh("house-board")
    picture("house-board-on")
    lights, acts = told_lights(), told_to_do()
    touch("tap", *centre(need_push(SHELF, "Accendi")))
    if not until(lambda: told_to_do() > acts, 10) or told_last() != "on":
        raise Wrong(f"the tile of {SHELF} was touched, and the friend was asked for {asked_house()[-3:]}. On the screen: {words()}")
    need_push(SHELF, "Spegni")
    if not on_screen(lambda: heading_of(KITCHEN).startswith(f"{KITCHEN}, 2 luci accese"), 15):
        raise Wrong(f"both lamps are on, and the board says {heading_of(KITCHEN)!r}")
    # It has just changed: a moment, or the button would take no finger.
    time.sleep(1.5)
    tap(LIGHTS_OFF)
    if not until(lambda: told_lights() > lights, 10) or told_last() != "off":
        raise Wrong(f"the button of the lights was touched, and the friend was asked for {asked_house()[-3:]}. On the screen: {words()}")
    if not on_screen(lambda: find(LIGHTS_ON) and heading_of(KITCHEN).startswith(f"{KITCHEN}, Luci spente"), 20) or told_to_do() != acts + 1:
        raise Wrong(f"all the lights are to be off with one command, and the board says {heading_of(KITCHEN)!r}; the friend was asked for {asked_house()[-4:]}")
    picture("house-board-off")
    time.sleep(1.5)
    with no_hold():
        stroke(centre(find(BRIGHTNESS)), -90)
    time.sleep(3)
    if told_lights() != lights + 1:
        raise Wrong(f"a finger that went up from the bar of the lights has told them something: {asked_house()[-3:]}")
    look_for("cucina", IN_HOUSE, BRIGHTNESS, LIGHTS_ON)
    time.sleep(1.5)
    bar = find(BRIGHTNESS)
    third, y = (bar[2] - bar[0]) // 3, centre(bar)[1]
    with no_hold():
        drag((bar[0] + third, y), (bar[0] + 2 * third, y))
    if not until(lambda: told_lights() > lights + 1, 10):
        raise Wrong(f"a finger went along the bar of the lights, and they were not told. On the screen: {words()}")
    time.sleep(2)
    if told_lights() != lights + 2 or told_last() != "level":
        raise Wrong(f"a finger along the bar is to tell the lights how bright once, when it is lifted, and the friend was asked for {asked_house()[-4:]}")
    if not on_screen(lambda: heading_of(KITCHEN).startswith(f"{KITCHEN}, 2 luci accese"), 20):
        raise Wrong(f"the lights were set from off, and the board says {heading_of(KITCHEN)!r}")
    picture("house-board-slid")
    bar = find(BRIGHTNESS)
    begin, end, y, rest = bar[0] + third, bar[0] + 2 * third, centre(bar)[1], in_sight(bar)
    away = lambda: apart(in_sight(bar), rest)
    with no_hold():
        for what, x in (("DOWN", begin), ("MOVE", begin + dp(12)), ("MOVE", end), ("MOVE", end)):
            touch("motionevent", what, x, y)
            time.sleep(0.2)
        went = until(lambda: away() > 15, 20)
        touch("motionevent", "CANCEL", end, y)
    if not went:
        raise Unseen("a finger went along the bar of the lights, and the bar did not go with it: there was nothing for Android to take away")
    back = until(lambda: away() < 3, 15)
    time.sleep(2)
    if told_lights() != lights + 2 or told_to_do() != acts + 1:
        raise Wrong(f"Android took a finger away from the bar of the lights, and they were told all the same: {asked_house()[-3:]}, {told_last()}")
    if not back:
        raise Wrong(f"Android took a finger away from the bar of the lights, and the bar is not as it was: {away():.0f} apart. On the screen: {words()}")
    touch("tap", *centre(need_push(SPEAKER, "Pausa")))
    if not until(lambda: told_to_do() > acts + 1, 10) or told_last() != "pause":
        raise Wrong(f"the button of the music was touched, and the friend was asked for {asked_house()[-3:]}. On the screen: {words()}")
    paused = need_push(SPEAKER, "Riproduci")
    # The other player still plays, with a tile of its own: the bar stays with the one that the hand paused there, for it to play again.
    bar = find(VOLUME)
    if not bar or not bar[1] <= centre(paused)[1] <= bar[3] or (push_of(RADIO) or [None])[0] != "Pausa":
        raise Wrong(f"{SPEAKER} was paused from the bar of the music while {RADIO} plays, and the bar is not with it any more: the bar is at {bar}, {SPEAKER} at {paused}, {RADIO} says {push_of(RADIO)}")
    x, y = centre(need_push(ISLAND, "Spegni"))
    touch("swipe", x, y, x, y, 1500)
    if not on_screen(lambda: len(views(content_desc=BRIGHTNESS)) == 2, 15):
        raise Wrong(f"{ISLAND} was held, and has no bar of its own. On the screen: {words()}")
    picture("house-board-held")
    _, held, _ = weigh("house-board-held")
    if told_to_do() != acts + 2 or told_lights() != lights + 2:
        raise Wrong(f"holding a lamp has told it something: {asked_house()[-3:]}")
    # Between the field and the pane, which is 10 dp under it, nothing is seen of what the list has taken up there.
    (x, y), gap = centre(find(BRIGHTNESS)), centre(find(CLEAR))[1] + dp(27.5)
    with no_hold():
        drag((x, y), (x, gap))
        bar = find(BRIGHTNESS)
        if not bar or not bar[1] < gap < bar[3]:
            raise Unseen(f"the bar of the lights is not under the gap between the field and the pane, at {gap}, but at {bar}")
        drag((bar[0] + third, gap), (bar[0] + 2 * third, gap))
    time.sleep(3)
    if told_to_do() != acts + 2 or told_lights() != lights + 2:
        raise Wrong(f"a finger went along the bar of the lights where that is out of the pane, and they were told: {asked_house()[-3:]}, {told_last()}")
    return f"{card:.1f} MB on the graphics card with the board, {held:.1f} MB with the bar of a lamp open (memory.txt)"


def house_people():
    """Somebody who lives in the house is found by their name. While its list is not here yet they come under all the rest,
    with its things; once it is, they are the first of the contacts, over the contact that has their name, whose row says the
    kind of its number. Their row says where they are and since when, with an arrow that opens the way there on the map of the
    phone; Go opens their contact, and never the map. Of somebody whose place is not known there is no arrow, and where the house
    does not say where its people are the row says so, and has none."""
    adb("shell", f"pm grant {APP} android.permission.READ_CONTACTS")
    a_mobile(CONTACT)
    # A house that takes its time over its list; and a myGlass that looks among the contacts too, and has not got that list yet.
    house_is("house-slow")
    looks_in(groups={**looks(), "People": True})
    look_for("gin", CONTACT, IN_HOUSE, within=45)
    contact, house = (centre(find(text))[1] for text in (CONTACT, IN_HOUSE))
    # Under all the rest, the rows of the web too, their row may be at the bottom edge of the screen, its name and arrow in
    # sight and what is under them not.
    bring(AT_GYM)
    below = find(IN_HOUSE)
    if not contact < house or below and centre(below)[1] > centre(find(AT_GYM))[1]:
        raise Wrong(f"before the list of the house is here, somebody of it is to come under the contacts, with its things. On the screen: {words()}")
    picture("house-people-late")
    look_for("ginevra", AT_GYM, CONTACT)
    if find(IN_HOUSE) or centre(find(AT_GYM))[1] > centre(find(CONTACT))[1]:
        raise Wrong(f"with the list of the house here, somebody of it is to be over the contacts, and not with its things. On the screen: {words()}")
    if not said_as(rf"{MOBILE} · {re.escape(NUMBER)}"):
        raise Wrong(f"{CONTACT} does not say which kind of number {NUMBER} is. On the screen: {words()}")
    arrow = way_to(LIVING[0])
    if not arrow or arrow[0] != f"Indicazioni per raggiungere {LIVING[0]}, con Friend":
        maps = adb("shell", "cmd", "package", "query-activities", "--brief", "-a", "android.intent.action.VIEW", "-d", "geo:0,0?q=0,0")
        raise Wrong(f"the arrow beside {LIVING[0]} is {arrow}, and the maps of this emulator are {' '.join(maps.split())}. On the screen: {words()}")
    picture("house-people-found")
    _, card, _ = weigh("house-people")
    touch("tap", *centre(arrow[1]))
    if not wait(PLACE, within=15) or front() != FRIENDLY:
        raise Wrong(f"the arrow did not open the map on where {LIVING[0]} is. In front: {front()}. On the screen: {words()}")
    picture("house-people-map")
    look_for("ginevra", AT_GYM, CONTACT, read=False)
    touch("keyevent", "KEYCODE_ENTER")
    if not until(lambda: front() == CONTACTS[1], 15):
        raise Wrong(f"Go is to open the contact of {LIVING[0]}, and in front there is {front()}")
    picture("house-people-go")
    look_for("ottavio")
    if not on_screen(lambda: said_as(AT_HOME), 15) or way_to(LIVING[1]):
        raise Wrong(f"{LIVING[1]} is to be at home, with no arrow. On the screen: {words()}")
    house_is("house-untold")
    try:
        # It is seen when what is on the screen is brought up to date: half a minute after it was last.
        look_for("ginevra", UNTOLD, within=60)
        if way_to(LIVING[0]) or find(AT_GYM):
            raise Wrong(f"the house does not say where its people are, and the row of {LIVING[0]} has more. On the screen: {words()}")
        picture("house-people-untold")
    finally:
        house_is("house-open")
    return f"{LIVING[0]} over {CONTACT}, with the arrow to the friend as the map, {card:.1f} MB on the graphics card; {LIVING[1]} without one; and {UNTOLD!r}"


def somewhere(text):
    """On this page, even under what the screen has room for: it is looked for down to its end."""
    try:
        bring(text)
    except Unseen:
        return False
    return True


def house_before():
    """A house as the sources had them before rooms and people, as the Plancia that is published: the columns of then, and
    nobody who lives there. The search is as it was: a room that is typed is a row for each thing in it, with its button, and
    no board; nobody of the house is found; and the lights of a room are never asked for at once."""
    things, lights = asked_house().count("things"), asked_house().count("lights")
    house_is("house-before")
    try:
        # myGlass reads the list again when the house says that it has changed: at the latest when it asks how what it shows is,
        # half a minute after it was last.
        look_for("cucina", IN_HOUSE)
        if not until(lambda: asked_house().count("things") > things, 60):
            raise Unseen(f"for a minute myGlass has not read again the list of a house that has changed: {asked_house()[-6:]}")
        rows = (ISLAND, f"{KITCHEN} · Accesa", SHELF, f"{KITCHEN} · Spenta", SPEAKER, f"{KITCHEN} · In riproduzione")
        look_for("cucina", IN_HOUSE, *rows)
        if heading_of(KITCHEN) or any(map(find, (LIGHTS_OFF, LIGHTS_ON, BRIGHTNESS, VOLUME))):
            raise Wrong(f"a house of before rooms has no board, and there is one of {KITCHEN}. On the screen: {words()}")
        pushed = {thing: (push_of(thing) or [None])[0] for thing in (ISLAND, SHELF, SPEAKER)}
        if pushed != {ISLAND: "Spegni", SHELF: "Accendi", SPEAKER: "Pausa"}:
            raise Wrong(f"in a house of before rooms the buttons of the rows say {pushed}. On the screen: {words()}")
        picture("house-before-rows")
        look_for("ginevra", CONTACT)
        if find(AT_GYM) or way_to(LIVING[0]) or somewhere(IN_HOUSE):
            raise Wrong(f"nobody lives in a house of before people, and {LIVING[0]} is found in it. On the screen: {words()}")
        if asked_house().count("lights") != lights:
            raise Wrong(f"a house of before rooms was asked for all the lights of a room at once: {asked_house()[-6:]}")
    finally:
        house_is("house-open")
    return f"{KITCHEN} is a row for each of {ISLAND}, {SHELF} and {SPEAKER}, with its button, and {LIVING[0]} is only a contact"


def house_hand():
    """Somebody at home uses the switch of a lamp while a finger is on its button here, and the button says something else
    before the finger leaves. What is done is what was written there when the finger came down, and never the opposite."""
    house_is("house-lived")
    look_for("luce veranda", IN_HOUSE, LAMP)
    verbs, looked = {"Accendi": "on", "Spegni": "off"}, lambda: asked_house().count("refresh")
    for _ in range(2):
        before, word, at = looked(), *(push_of(LAMP) or (None, None))
        if word not in verbs:
            raise Wrong(f"the button of {LAMP} says {word}. On the screen: {words()}")
        at = centre(at)
        touch("motionevent", "DOWN", *at)
        if looked() == before:
            break
        # It may be another by the time that the finger is there.
        touch("motionevent", "CANCEL", *at)
    else:
        raise Unseen(f"each time that a finger came down on the button of {LAMP} the house was looked at: {asked_house()[-6:]}")
    try:
        other, told = next(one for one in verbs if one != word), told_to_do()
        # The friend has begun again with its lamps as they are at first: the first time that they are looked at this one may
        # have come to be as it was here, and then it is the other way round half a minute later.
        if not on_screen(lambda: (push_of(LAMP) or [None])[0] == other, 100):
            if looked() < before + 2:
                raise Unseen(f"for more than a minute nobody has asked how the house is: {asked_house()[-4:]}")
            raise Wrong(f"the lamps were the other way round each time that somebody asked, and the button of {LAMP} is still {push_of(LAMP)}. On the screen: {words()}")
        time.sleep(1)
    finally:
        touch("motionevent", "UP", *at)
    if not until(lambda: told_to_do() > told, 10) or told_last() != verbs[word]:
        raise Wrong(f"a finger came down on {word} and left when there was {other}, and the friend was told {told_last() if told_to_do() > told else 'nothing'}")
    time.sleep(3)
    if told_to_do() != told + 1:
        raise Wrong(f"one finger on the button of a lamp has told the friend {told_to_do() - told} things")
    return f"it came down on {word}, and left when there was {other}: {told_last()}"


def house_fails():
    """The friend never answers, dies while it does something, or throws something each time: the row says that it doesn't
    answer, and nothing else comes of it. It has more things than are read: that is said, and those that are read are found.
    It has a name of a million letters, and an id: the one is cut, the other left out. myGlass is there all the time."""
    process = running()
    for like in ("house-silent", "house-dies", "house-throws"):
        house_is(like)
        look_for("luce veranda", IN_HOUSE, LAMP)
        said, before = push_of(LAMP), told_to_do()
        if not said:
            raise Wrong(f"the list was read a moment ago, and {LAMP} has no button. On the screen: {words()}")
        touch("swipe", *centre(said[1]) * 2, 60)
        if not wait(NO_ANSWER, within=30):
            raise Wrong(f"as {like} the friend was told to do something, and its row does not say {NO_ANSWER}. It was asked for {asked_house()[-4:]}. On the screen: {words()}")
        picture(f"house-fails-{like[6:]}")
        if told_to_do() != before + 1:
            raise Wrong(f"as {like} the friend was to be told once, and was {told_to_do() - before} times")
    house_page()
    bring(IN_HOUSE)
    if not find(NO_ANSWER) or turned_on(IN_HOUSE) != [IN_HOUSE]:
        raise Wrong(f"the friend does not answer, and the page does not say so of a house that is on. On the screen: {words()}")
    picture("house-fails-page")
    if running() != process:
        raise Wrong(f"the process of myGlass was {process}, and is {running()}: the friend took it along")
    house_is("house-many")
    restart()
    process = running()
    look_for("luce 2000", IN_HOUSE, "Ne guardo 2.000 su 3.000", "Accendi, Luce 2000")
    picture("house-fails-many")
    look_for("luce 2001")
    if find("Accendi, Luce 2001"):
        raise Wrong("more of its things are read than two thousand")
    house_is("house-long")
    if running() != process:
        raise Wrong(f"with three thousand things the process of myGlass was {process}, and is {running()}")
    restart()
    process = running()
    look_for("luce", IN_HOUSE, "Luce breve")
    picture("house-fails-long")
    longest = max((name for names, _ in screen() for name in names if name.startswith("Luce a")), key=len, default="")
    if len(longest) != 100 or find("Luce senza fine"):
        raise Wrong(f"a name of a million letters is cut to a hundred, and it has {len(longest)}; what has an id as long is left out. On the screen: {words()}")
    house_is("house-open")
    if running() != process:
        raise Wrong(f"with texts of a million letters the process of myGlass was {process}, and is {running()}")


def house_refuses():
    """The friend knows another myGlass, and lets nobody else in: the page says so of the house that is on, whose switch is on,
    and turns it off. Then nothing is allowed any more, and the friend is asked for nothing, not even by a search. At the end it
    is as it was before: the friend lets myGlass in, and the house is on."""
    refused = "Friend non accetta questa myGlass"
    house_is("house-refuses")
    # Started again, myGlass has no list of the house, and asks for one at the first search.
    restart()
    process, before = running(), len(asked_house())
    look_for("veranda")
    if not until(lambda: "hello" in asked_house()[before:], 20):
        raise Unseen(f"at the first search the friend was to be asked hello, and it was asked for {asked_house()[before:]}")
    house_page()
    bring(IN_HOUSE)
    if not on_screen(lambda: find(refused), 20) or turned_on(IN_HOUSE) != [IN_HOUSE]:
        raise Wrong(f"the friend lets nobody in, and the page does not say so with the switch on of a house that is on. On the screen: {words()}")
    picture("house-refuses-page")
    # From here on: what came before may have left the log by the end.
    mark = "The check turns the house off"
    adb("shell", "log", "-t", "Friend", shlex.quote(mark))
    turned(IN_HOUSE, "House", False)
    if not until(lambda: FRIENDLY not in adb("shell", "cat", GRANTED), 10):
        raise Wrong(f"the house was turned off, and what is allowed is {adb('shell', 'cat', GRANTED)[:200]}")
    if not on_screen(lambda: not find(refused) and not turned_on(IN_HOUSE), 10):
        raise Wrong(f"the house was turned off, and the page still says that it is on. On the screen: {words()}")
    picture("house-refuses-off")
    look_for("luce")
    time.sleep(3)
    log = adb("shell", "logcat", "-d", "-s", "Friend")
    if mark not in log:
        raise Unseen("what the friend has written since the house was turned off is not in the log any more")
    asked = re.findall(rf"is asked by {re.escape(APP)}: (\w+)", log.rpartition(mark)[2])
    if asked:
        raise Wrong(f"the house is off, and the friend was asked for {asked}")
    if running() != process:
        raise Wrong(f"the process of myGlass was {process}, and is {running()}")
    house_is("house-open")
    signed = re.search(r"[0-9a-f]{64}", key_of(FRIENDLY) or "")
    if not signed:
        raise Unseen(f"Android does not say which key the friend was signed with: {key_of(FRIENDLY)}")
    allow_house(FRIENDLY, signed[0])


def house_quiet():
    """Nothing of the house is anywhere: none of its names and rooms, of what plays there, of who lives there and where they
    are, nor what was typed for them, is in what myGlass has written in the log, or in any of its files."""
    house = (VERANDA, LOFT, LAMP, WARM, BLIND, SLOW_LAMP, PLUG, *OUTSIDE, "giardino", "perimetro", "zenzero")
    secret = {word for name in (*house, KITCHEN, ISLAND, SHELF, SPEAKER, THERMOMETER, TUNE, RADIO, RADIO_TUNE, *LIVING, GYM, *WHERE) for word in name.split()[-1:]}
    said, files = nothing_told(secret), kept_by(APP)
    if f"data/user/0/{APP}/files/search.json" not in files:
        raise Unseen(f"of the files of myGlass only these were read: {sorted(files)[:20]}")
    # As the most of the files write them, and as Android's own way of keeping things does.
    ways = [word.lower().encode(way) for word in secret for way in ("utf-8", "utf-16-le")]
    kept = [name for name, inside in files.items() if any(word in inside.lower() for word in ways)]
    if kept:
        raise Wrong(f"there is something of the house in {kept}")
    return f"{said}; nor any of its {len(files)} files"


def kept_by(app):
    """All the files that an app has on the phone, by their paths. They are looked through here: the grep of the emulator
    falls over some of them, and what has fallen has found nothing."""
    files = {}
    for place in (f"data/user/0/{app}", f"data/user_de/0/{app}"):
        packed = adb("exec-out", f"tar -c -C / {place} 2> /dev/null", binary=True)
        try:
            with tarfile.open(fileobj=io.BytesIO(packed)) as every:
                files.update((one.name, every.extractfile(one).read()) for one in every if one.isfile())
        except tarfile.TarError as e:
            raise Unseen(f"the files in {place} can't be read, of which there are {len(packed)} bytes: {e}")
    return files


def a_house():
    """The friend is there with a house, which was turned on by the short way: how a person does it is for other steps."""
    put_app(FRIEND, "the friend")
    house_is("house-open")
    signed = re.search(r"[0-9a-f]{64}", key_of(FRIENDLY) or "")
    if not signed:
        raise Unseen(f"Android does not say which key the friend was signed with: {key_of(FRIENDLY)}")
    allow_house(FRIENDLY, signed[0])


def key_of(app):
    """The SHA-256 of the certificate that this app was signed with, as Android has it."""
    path = adb("shell", "pm", "path", app).strip().partition(":")[2]
    with tempfile.TemporaryDirectory() as folder:
        file = Path(folder) / "one.apk"
        adb("pull", path, str(file))
        return certificate_of(file)


def certificate_of(file):
    """The SHA-256 of the certificate in the signature of this APK, which is between its files and their list."""
    raw = file.read_bytes()
    end = raw.rfind(b"PK\5\6")
    start = struct.unpack("<I", raw[end + 16:end + 20])[0]
    if raw[start - 16:start] != b"APK Sig Block 42":
        return None
    size = struct.unpack("<Q", raw[start - 24:start - 16])[0]
    at, block = start - size, raw
    # Pieces of a length and a number each; the one of version 2 of the signature has first the digests, then the certificates.
    sized = lambda data, begin: data[begin + 4:begin + 4 + struct.unpack("<I", data[begin:begin + 4])[0]]
    while at < start - 24:
        long, number = struct.unpack("<QI", block[at:at + 12])
        if number == 0x7109871A:
            signed = sized(sized(sized(block, at + 12), 0), 0)
            digests = 4 + struct.unpack("<I", signed[:4])[0]
            return hashlib.sha256(sized(sized(signed, digests), 0)).hexdigest()
        at += 8 + long
    return None


def allow_house(app, by):
    """It is written by hand that the house is on, and which app was allowed to have it, and myGlass is started again."""
    old, files = running(), {LOOKS: {"groups": {**looks(), "House": True}}, GRANTED: {"house": {"app": app, "by": by}}}
    lines = [f"kill -STOP {old}"]
    for file, what in files.items():
        folder = os.path.dirname(file)
        lines.append(f"echo {shlex.quote(json.dumps(what))} > {file}; chown $(stat -c %U:%G {folder}) {file}; chcon $(stat -c %C {folder}) {file}")
    restart(lambda: adb("shell", "; ".join([*lines, f"kill -9 {old}"])))


def house_copy():
    """A copy made while the house is on has that it was on, and nothing of the house, nor which app was allowed. Where that was
    not allowed it is put back: the house is off, the page says that it was on, and the friend is asked for nothing until
    somebody turns it on there."""
    look()
    unfold(COPY, "Esporta")
    go(lambda: find("Save") or tap("Esporta"), "Save", within=25)
    copies = lambda: adb("shell", "ls /sdcard/Download/myGlass-*.zip").split()
    for _ in range(2):
        if find("Save"):
            tap("Save")
        if until(lambda: front() == APP, 20):
            break
    if not wait("Il file è salvato.", within=20) or len(copies()) != 1:
        raise Unseen(f"the copy was not made: {copies()}. On the screen: {words()}")
    file = copies()[0]
    copy = subprocess.run(["adb", "exec-out", "cat", file], capture_output=True, timeout=60).stdout
    with zipfile.ZipFile(io.BytesIO(copy)) as inside:
        has = {name: inside.read(name) for name in inside.namelist()}
    if json.loads(has.get("search.json", b"{}")).get("groups", {}).get("House") is not True:
        raise Wrong(f"the house is on, and the copy does not have that: {has.get('search.json')}")
    told = [name for name, content in has.items() if re.search(rf"{FRIENDLY}|{VERANDA}".encode(), content)]
    if told:
        raise Wrong(f"the copy says which app has the house, or something that is in it: {told}")
    look_for("veranda", IN_HOUSE, LAMP)
    house_page()
    turned(IN_HOUSE, "House", False)
    if FRIENDLY in adb("shell", "cat", GRANTED):
        raise Wrong(f"the house was turned off, and its app is still allowed: {adb('shell', 'cat', GRANTED)[:200]}")
    # A row that is there for sure, before what is not to be: the first screen with the letters may come before the rows.
    page_shut("veranda", TRY_PEOPLE)
    if find(LAMP):
        raise Wrong(f"the house was turned off, and {LAMP} is still there")
    before = asked_house()
    look()
    unfold(COPY, "Importa")
    name = file.rpartition("/")[2]
    pick_file("Importa", name)
    go(lambda: find(name) and tap(name), "Annulla", "Sostituisci", within=25)
    for _ in range(2):
        on("Sostituisci")()
        if until(lambda: looks().get("House") is True, 15):
            break
    else:
        raise Unseen(f"the copy was not put back: {looks()}. On the screen: {words()}")
    look_for("veranda", TRY_HOUSE)
    if find(LAMP):
        raise Wrong("only a copy has the house on, and its things are found")
    house_page()
    bring(IN_HOUSE)
    if not wait("Era accesa nella copia: riaccendila qui") or turned_on(IN_HOUSE):
        raise Wrong(f"only a copy has the house on, and the page does not say so, or has it on: {turned_on(IN_HOUSE)}. On the screen: {words()}")
    picture("house-copy-page")
    if asked_house() != before:
        raise Wrong(f"only a copy has the house on, and the friend was asked for {asked_house()[len(before):]}")
    for _ in range(2):
        tap(IN_HOUSE)
        if until(lambda: FRIENDLY in adb("shell", "cat", GRANTED), 8):
            break
    else:
        raise Wrong(f"the house was turned on with a finger, and what is allowed is {adb('shell', 'cat', GRANTED)[:200]}")
    # The friend had let myGlass in long before: there is nothing to ask there.
    page_shut("veranda", IN_HOUSE, LAMP)


def house_strangers():
    """The app with the house is taken off the phone: what was allowed goes with it, and the house is off. There are two others
    that say they have one, signed by somebody else, and one of them is called as an app that myGlass knows. Neither is
    offered nor asked for anything, not even when a file says that it was allowed. Nor does the friend answer to anybody else."""
    refusal = adb("shell", f"content call --uri content://{FRIENDLY}.house --method hello 2>&1; content query --uri content://{FRIENDLY}.house/things 2>&1")
    if refusal.count("SecurityException") != 2 or "Row" in refusal or "Result" in refusal:
        raise Wrong(f"somebody who is not myGlass was answered: {refusal[:400]}")
    adb("uninstall", FRIENDLY)
    look_for("veranda", TRY_PEOPLE)
    if not until(lambda: FRIENDLY not in adb("shell", "cat", GRANTED) and looks().get("House") is not True, 20):
        raise Wrong(f"the app with the house is gone, and what is saved is {looks()}, what is allowed {adb('shell', 'cat', GRANTED)[:200]}")
    open_to_all = {}
    for file, app in ((STRANGER, STRANGE), (IMPOSTOR, KNOWN)):
        put_app(file, app)
        house_is("house-open", app)
        open_to_all[app] = adb("shell", f"content call --uri content://{app}.house --method hello 2>&1")
    if not all("state=ready" in said for said in open_to_all.values()):
        raise Unseen(f"these two are to answer whoever asks them, and they said: {open_to_all}")
    for by_hand in (False, True):
        if by_hand:
            allow_house(STRANGE, key_of(STRANGE))
        look_for("veranda", TRY_PEOPLE)
        left = [text for text in (TRY_HOUSE, IN_HOUSE, LAMP) if find(text)]
        if left:
            raise Wrong(f"{'Allowed by hand, one' if by_hand else 'One'} of two apps that nobody knows has a house here: {left}. On the screen: {words()}")
        if by_hand:
            picture("house-strangers-allowed")
        house_page()
        bring(IN_MUSIC)
        if find(IN_HOUSE):
            raise Wrong(f"the only apps with a house are of somebody else, and the page has {IN_HOUSE}")
    asked = {app: asked_house(app) for app in open_to_all}
    for app in open_to_all:
        adb("uninstall", app)
    if any(asked.values()):
        raise Wrong(f"two apps of somebody else were asked for their house: {asked}")


def house_real():
    """The Plancia that people have, as its Release has it: it is known by its own signature. As long as it has no door the page
    says to update it, and nothing else does. Once it has one it does not let in the myGlass of an emulator, nor anybody
    else: nothing of it is found, and the page says so."""
    why = PLANCIA.with_suffix(".txt")
    if not PLANCIA.exists():
        raise Unseen(f"there is no Plancia to try: {why.read_text().strip() if why.exists() else 'the build says nothing of it'}")
    put_app(PLANCIA, "Plancia")
    try:
        door = f"{KNOWN}.myglass"
        has = door in adb("shell", "dumpsys", "package", KNOWN)
        refusal = adb("shell", f"content call --uri content://{door} --method hello 2>&1")
        if has and "SecurityException" not in refusal:
            raise Wrong(f"its door is open to somebody who is not myGlass: {refusal[:300]}")
        look_for("veranda", *([TRY_HOUSE] if has else []), TRY_PEOPLE)
        if not has and find(TRY_HOUSE):
            raise Wrong("this Plancia has no door, and its house is offered")
        house_page()
        if has:
            bring(IN_HOUSE)
            tap(IN_HOUSE)
        else:
            bring("Casa: aggiorna Plancia")
        if not on_screen(lambda: find("Plancia non accetta questa myGlass" if has else "Casa: aggiorna Plancia"), 20):
            raise Wrong(f"the page does not say what is with this Plancia, which has {'a' if has else 'no'} door. On the screen: {words()}")
        picture("house-real-page")
        if has:
            # As in house_copy: a row that is there for sure, before what is not to be.
            page_shut("veranda", TRY_PEOPLE)
            if find(IN_HOUSE) or find(TRY_HOUSE):
                raise Wrong(f"Plancia does not accept this myGlass, and its house is there or is offered. On the screen: {words()}")
    finally:
        adb("uninstall", KNOWN)
    return f"{why.read_text().strip()}, {'with' if has else 'without'} a door"


# What house_themes looks at, as sources_themes does; and what it types there besides, where that says something more.
HOUSE_ON = (("light", "light", None, 1.0, ("veranda", "allarme", "cucina", "ginevra")), ("dark", "dark", None, 1.0, ("cucina", "ginevra")),
            (PAPER, PAPER, None, 1.0, ("cucina",)), ("light-on-a-dark-photo", "light", "night.png", 1.0, ("cucina", "ginevra")),
            ("letters-200", "light", "night.png", 2.0, ("veranda", "cucina", "ginevra")))
# What is there for what is typed, where that is not the group of the house: who lives there is among the contacts.
SEEN_FOR = {"ginevra": AT_GYM}


def house_themes():
    """Pictures, to be looked at: the lamps of a house as soon as they are typed, with the keyboard, on a light, a dark and a
    white ground, and with the light theme over a dark photo, there with letters twice as large too. The button of the first
    is in the upper half of the screen, over any keyboard. Then the other things of the house, and the button that wants a
    second touch."""
    # As in the checks of "focus": of the keyboard the emulator of Android 17 would show only a bar.
    adb("shell", "settings put secure show_ime_with_hard_keyboard 1")
    put_photos()
    first, larger, hidden = settings(), "settings put system font_scale {}", []
    try:
        for name, id, behind, letters, more in HOUSE_ON:
            if letters > 1:
                adb("shell", larger.format(letters))
                time.sleep(3)
            start_with({**first, "theme": id, "photo": behind})
            home()
            go(lambda: find("Cerca") and tap("Cerca"), FIELD)
            field = find(FIELD)
            type_in("luce")
            if not until(writing, 10):
                raise Unseen("something is typed, and there is no keyboard")
            # As long as the caret blinks the screen can't be read.
            as_it_comes(f"house-themes-{name}-luce", 4)
            begin_to_scroll(field)
            if not wait(LAMP, within=20) or not push_of(LAMP) or push_of(LAMP)[1][3] > 1200:
                hidden.append(f"{name}: {push_of(LAMP)}")
            for typed in ("soppalco", *more):
                look_for(typed, *((SEEN_FOR.get(typed, IN_HOUSE),) if letters == 1 else ()))
                picture(f"house-themes-{name}-{typed}")
                if typed == "soppalco" and push_of(PLUG):
                    touch("tap", *centre(push_of(PLUG)[1]))
                    as_it_comes(f"house-themes-{name}-asks", 1.2)
    finally:
        adb("shell", larger.format(1.0))
        time.sleep(3)
        start_with(first)
        home()
    if hidden:
        raise Wrong(f"typing luce, the button of {LAMP} is not in the upper half of the screen: {hidden}")


# The music apps that let somebody look for something in them (search/MusicApps.kt): in the emulator it is the friend, once it is
# opened to be like one (Player.kt). It writes in the log who connects to it, who asks it, what it is told to play and who asks
# for one of its covers: never the words. Its songs are the same for any words, with names that nothing else on the phone has;
# the third of them can't be played, and is never shown.
PLAYERS_CARD, PLAYER_NAME = "Dentro le app di musica", "Friend"
SONGS, NOT_A_SONG = ("Maestrale lento", "Libeccio piano", "Grecale fermo"), "Venti di prova"
# Their ids, as the friend writes them when it is told to play one.
PLAYED = "wind-1", "wind-2", "wind-3"
IN_PLAYER, REFUSES_SAID = f"In {PLAYER_NAME}", "Non si lascia cercare"
PLAYER_COPIED = "Era accesa nella copia: riaccendila qui"
PLAYER_DETAIL = f"Quando tocchi “Cerca in {PLAYER_NAME}”, {PLAYER_NAME} riceve le parole che hai scritto, e può mandarle in rete ai suoi servizi."
# What is typed: a word that may go to an app, and that nothing on the phone has; then those of the apps that fail, one each.
WIND = "maestrale"
BAD_WINDS = {"player-wrong": "scirocco", "player-silent": "tramontana", "player-refuses": "ponentino"}


def send_to(typed):
    """The row under the results that sends these words to the music apps that are on, by what it says; and the name of the
    friend in it, by what that says to who has the screen read."""
    return f"Cerca “{typed}” in:", f"Cerca “{typed}” in {PLAYER_NAME}: riceve le parole"


def player_is(like):
    """The friend is opened to be like a music app, as [like] says: from then on Android has its service, its covers and its
    own search. Its process begins again."""
    adb("shell", "am", "force-stop", FRIENDLY)
    adb("shell", "am", "start", "-W", "-n", f"{FRIENDLY}/.FriendActivity", "--es", "like", like)
    if not until(lambda: f"{FRIENDLY}.Records" in adb("shell", "dumpsys", "package", FRIENDLY).partition("enabledComponents:")[2], 30):
        raise Unseen(f"the friend was opened to be like {like}, and Android has no service of it")


def a_player():
    """The friend is on the phone as a music app, off for the search as any would be."""
    put_app(FRIEND, "the friend")
    player_is("player")


def a_player_on():
    """The friend is a music app, and was turned on for the search by the short way: how a person does it is for player-ask."""
    a_player()
    signed = re.search(r"[0-9a-f]{64}", key_of(FRIENDLY) or "")
    if not signed:
        raise Unseen(f"Android does not say which key the friend was signed with: {key_of(FRIENDLY)}")
    old, kept = running(), {**chosen(), "players": [FRIENDLY]}
    lines = [f"kill -STOP {old}"]
    for file, what in {LOOKS: kept, GRANTED: {"players": [{"app": FRIENDLY, "by": signed[0]}]}}.items():
        folder = os.path.dirname(file)
        lines.append(f"echo {shlex.quote(json.dumps(what))} > {file}; chown $(stat -c %U:%G {folder}) {file}; chcon $(stat -c %C {folder}) {file}")
    restart(lambda: adb("shell", "; ".join([*lines, f"kill -9 {old}"])))


def players_chosen():
    """The music apps that the search is to send the words to, as search.json has them: a copy has them too."""
    return chosen().get("players", [])


def players_granted():
    """Those that were allowed with a finger here, in the file that goes in no copy."""
    try:
        return [one.get("app") for one in json.loads(adb("shell", "cat", GRANTED)).get("players", [])]
    except ValueError:
        return []


def player_turned(wanted):
    """The switch of the friend on the page of the search, touched until it is chosen and allowed, or neither."""
    bring(PLAYER_NAME)
    for _ in range(2):
        tap(PLAYER_NAME)
        if until(lambda: (FRIENDLY in players_chosen(), FRIENDLY in players_granted()) == (wanted, wanted), 8):
            return
    raise Wrong(f"the music app was turned {'on' if wanted else 'off'}, and it is chosen in {players_chosen()} and allowed in {players_granted()}")


def friend_heard():
    """What the friend, as a music app, has written since the emulator is there of what myGlass did with it: each connection,
    with whether it was told to lend nothing of myGlass; each search; each song it was told to play; each cover asked for."""
    log, me = adb("shell", "logcat", "-d", "-s", "Friend"), re.escape(APP)
    return {
        "connected": re.findall(rf"The player of {re.escape(FRIENDLY)} is connected by {me}, without capabilities: (\w+)", log),
        "asked": re.findall(rf"The player is asked by {me}: (search)", log),
        "played": re.findall(rf"The player is told by {me}: play (\S+)", log),
        "covers": re.findall(rf"The cover (\S+) is asked for by {me}\s*$", log, re.M),
    }


def heard_since(before):
    """What the friend has written of myGlass since [before], which friend_heard said."""
    return {kind: lines[len(before[kind]):] for kind, lines in friend_heard().items()}


def song_row(title):
    """The row of a song that a music app found, that a touch plays: the one that has its title in it."""
    words = find(title)
    if not words:
        return None
    x, y = centre(words)
    return next((box for box in views(clickable="true") if box[0] <= x <= box[2] and box[1] <= y <= box[3] and box[2] - box[0] > 700), None)


def covered(title):
    """Whether the row of this song has a picture in its frame: 16 dp from its side, 40 a side, in its middle."""
    row = song_row(title)
    return bool(row) and pictured(frame_of(row, "page"))


def ask_friend(typed, *then, within=15):
    """A touch on the name of the friend in the row that sends these words, which must be there, until [then] is on the screen.
    As on the row that asks the web, the name counts a touch only once it has been still for a moment."""
    _, chip = send_to(typed)
    if not wait(chip, within=10):
        raise Wrong(f"the music app is on, and the row has not its name for {typed}. On the screen: {words()}")
    time.sleep(1)
    go(on(chip), *then, fault=Wrong, within=within)


def player_off():
    """A music app that lets itself be searched is on the page of the search, with its switch off and what it would receive. As
    long as it is off nothing of it is under the results, and myGlass doesn't even connect to it: not while the search opens,
    not while something is typed, not while the page is looked at."""
    before = friend_heard()
    look_for(WIND, on_web(WIND))
    time.sleep(3)
    row, _ = send_to(WIND)
    if find(row):
        raise Wrong(f"the music app is off, and the results have {row}")
    where_to_look()
    bring(PLAYERS_CARD)
    bring(PLAYER_DETAIL)
    if turned_on(PLAYER_NAME):
        raise Wrong("on the page the music app is on, and nobody turned it on")
    picture("player-off-page")
    if players_chosen() or players_granted():
        raise Wrong(f"nobody turned the music app on, and it is chosen in {players_chosen()} and allowed in {players_granted()}")
    more = heard_since(before)
    if any(more.values()):
        raise Wrong(f"the music app is off, and myGlass did this with it: {more}")


def player_ask():
    """Turned on with a finger on that page, the music app is under the results, in a row that only sends the words; until that
    is touched the app is asked nothing, nor connected to. A touch on its name asks it, once, and tells Android to lend it
    nothing of myGlass: what it found comes under all the rest, the songs with their titles and the cover that is the app's own,
    and nothing that was there moves. What can't be played is not there, and no other cover is read. A touch again asks again,
    and what it says is in the same place; a letter more takes it away, and asks nothing."""
    player_turned(True)
    before = friend_heard()
    row, chip = send_to(WIND)
    page_shut(WIND, row, chip)
    time.sleep(4)
    if any(heard_since(before).values()):
        raise Wrong(f"the music app is on, nobody touched it, and myGlass did this with it: {heard_since(before)}")
    there = {text: find(text) for text in (on_web(WIND), row) if find(text)}
    ask_friend(WIND, IN_PLAYER, *SONGS)
    on_screen(lambda: covered(SONGS[0]), 10)
    picture("player-ask-found")
    more = heard_since(before)
    # Android 17 may take the hint for itself before the app has it: there only one connection is asked for.
    sdk = int(adb("shell", "getprop", "ro.build.version.sdk").strip() or 0)
    if len(more["connected"]) != 1 or more["asked"] != ["search"] or sdk < 37 and more["connected"] != ["true"]:
        raise Wrong(f"one touch, and myGlass did this with the music app: {more}")
    if more["covers"] != ["1"]:
        raise Wrong(f"of the covers of the songs only the one of the app may be read, and once; myGlass asked for {more['covers']}")
    if find(NOT_A_SONG):
        raise Wrong(f"what can't be played is among the songs: {NOT_A_SONG}")
    moved = {text: (box, find(text)) for text, box in there.items() if not find(text) or max(abs(a - b) for a, b in zip(box, find(text))) > 2}
    if moved:
        raise Wrong(f"what the music app said came, and moved what was there: {moved}")
    pictures = [covered(title) for title in SONGS]
    if pictures != [True, False, False]:
        raise Wrong(f"of the three songs only the first has a cover of the app's own: pictures {pictures}")
    heading = find(IN_PLAYER)
    ask_friend(WIND, IN_PLAYER, *SONGS)
    # What it said the first time may be still there when the screen is read.
    until(lambda: len(heard_since(before)["asked"]) > 1, 10)
    wait(IN_PLAYER, *SONGS, within=10)
    again = heard_since(before)
    if again["asked"] != ["search", "search"] or not find(IN_PLAYER) or max(abs(a - b) for a, b in zip(heading, find(IN_PLAYER))) > 2:
        raise Wrong(f"touched again, the music app was asked {len(again['asked'])} times, and what it said is at {find(IN_PLAYER)} and was at {heading}")
    field = min(boxes_of(WIND), key=lambda box: box[1], default=None)
    if not field:
        raise Unseen(f"{WIND} is not in the field. On the screen: {words()}")
    touch("swipe", *centre(field) * 2, 60)
    time.sleep(3)
    touch("keyevent", "KEYCODE_MOVE_END")
    type_in("e")
    begin_to_scroll(field)
    if not on_screen(lambda: find(send_to(WIND + "e")[0]) and not find(IN_PLAYER) and not find(SONGS[0]), 15):
        raise Wrong(f"after a letter more, what the music app said for {WIND} is still there, or the row is not. On the screen: {words()}")
    time.sleep(3)
    if heard_since(before)["asked"] != ["search", "search"]:
        raise Wrong(f"a letter more asked the music app something: {heard_since(before)}")
    return (f"songs {', '.join(SONGS)}, the first with its cover; connections {len(again['connected'])}, searches {len(again['asked'])}; "
            f"told to lend nothing of myGlass: {', '.join(again['connected'])}")


def player_play():
    """A touch on a song has the app play it, once, through the session of the app: that the friend is told so by the APK of
    the release is what says that R8 has left their names to what goes between the two apps. myGlass stays in front. One
    that does not play within four seconds opens the app as the list of the apps does, while its row is there to be seen; and
    with the search closed before that nothing opens, while the app is still told to play."""
    look_for(WIND, send_to(WIND)[0])
    ask_friend(WIND, IN_PLAYER, SONGS[0])
    before = friend_heard()
    time.sleep(1)
    on(SONGS[0])()
    if not until(lambda: heard_since(before)["played"], 12):
        raise Wrong(f"a song was touched, and the music app was not told to play it: {heard_since(before)}")
    time.sleep(6)
    more = heard_since(before)
    if more["played"] != [PLAYED[0]] or len(more["connected"]) != 1 or front() != APP:
        raise Wrong(f"a song was touched, and the music app was told {more}; in front there is {front()}")
    player_is("player-stuck")
    look_for(WIND, send_to(WIND)[0])
    ask_friend(WIND, IN_PLAYER, SONGS[1])
    before = friend_heard()
    time.sleep(1)
    on(SONGS[1])()
    if not until(lambda: front() == FRIENDLY, 15):
        raise Wrong(f"a song that does not play in four seconds, with its row in sight, did not open its app: in front {front()}, and the app was told {heard_since(before)}")
    picture("player-play-opened")
    if heard_since(before)["played"] != [PLAYED[1]]:
        raise Wrong(f"the song touched was {PLAYED[1]}, and the music app was told {heard_since(before)}")
    look_for(WIND, send_to(WIND)[0])
    ask_friend(WIND, IN_PLAYER, SONGS[2])
    before = friend_heard()
    time.sleep(1)
    on(SONGS[2])()
    touch("keyevent", "KEYCODE_HOME")
    time.sleep(8)
    if front() != APP or heard_since(before)["played"] != [PLAYED[2]]:
        raise Wrong(f"a song was touched and the search closed: in front there is {front()}, and the music app was told {heard_since(before)}")
    player_is("player")
    home()
    return "played, from the release; one that did not play opened its app, and with the search closed nothing opened"


def player_bad():
    """The ways in which a music app fails, one after the other: it answers with a song of a class that nobody here knows, never
    answers, or lets nobody in; it dies while its cover is read, or that is far too large. myGlass is the same process all the
    time. Of the first three the section says that it does not let itself be searched, and so does the page; the row has then
    the name of the app only to open its own search with the words, which it does; turned off and on, it is asked again. Of the
    other two the songs are there, without the cover."""
    said = []
    for like, typed in BAD_WINDS.items():
        player_is(like)
        row, chip = send_to(typed)
        look_for(typed, row, chip)
        ask_friend(typed, REFUSES_SAID, within=20)
        opens_own = f"Apri {PLAYER_NAME} e cerca"
        if not wait(opens_own, within=10) or find(chip):
            raise Wrong(f"{like}: the app did not let itself be searched, and the row has not {opens_own}. On the screen: {words()}")
        picture(f"player-bad-{like}")
        if like == "player-wrong":
            time.sleep(1)
            go(on(opens_own), f"Searched: {typed}", fault=Wrong, within=20)
            if front() != FRIENDLY:
                raise Wrong(f"{opens_own} did not open the search of the app: in front {front()}")
            look_for(typed, row)
        where_to_look()
        bring(PLAYER_NAME)
        if not wait(REFUSES_SAID, within=10):
            raise Wrong(f"{like}: the page does not say that the app does not let itself be searched. On the screen: {words()}")
        picture(f"player-bad-{like}-page")
        player_turned(False)
        player_turned(True)
        if not on_screen(lambda: not find(REFUSES_SAID), 8):
            raise Wrong(f"{like}: turned off and on, the page still says {REFUSES_SAID}")
        page_shut(typed, row)
        said.append(like)
    for like in ("player-dies", "player-huge"):
        player_is(like)
        before = friend_heard()
        look_for(WIND, send_to(WIND)[0])
        ask_friend(WIND, IN_PLAYER, *SONGS)
        if not until(lambda: heard_since(before)["covers"], 10):
            raise Unseen(f"{like}: the cover was not asked for: {heard_since(before)}")
        time.sleep(4)
        picture(f"player-bad-{like}")
        if covered(SONGS[0]) or not find(SONGS[0]):
            raise Wrong(f"{like}: the songs are not there, or the first has a cover that can't be read")
        if like == "player-dies" and adb("shell", "pidof", FRIENDLY).strip():
            raise Unseen(f"the friend was to die while its cover was read, and it is there: {adb('shell', 'pidof', FRIENDLY)}")
        said.append(like)
    player_is("player")
    home()
    return f"myGlass was there all the time with {', '.join(said)}"


def player_copy():
    """A copy made while a music app is on has that it was chosen, and nothing of what was allowed. Where that was not allowed it
    is put back: the app is off, the page says that it was on, and it is asked nothing, not even connected to, until somebody
    turns it on there with a finger."""
    look()
    unfold(COPY, "Esporta")
    go(lambda: find("Save") or tap("Esporta"), "Save", within=25)
    copies = lambda: adb("shell", "ls /sdcard/Download/myGlass-*.zip").split()
    for _ in range(2):
        if find("Save"):
            tap("Save")
        if until(lambda: front() == APP, 20):
            break
    if not wait("Il file è salvato.", within=20) or len(copies()) != 1:
        raise Unseen(f"the copy was not made: {copies()}. On the screen: {words()}")
    file = copies()[0]
    copy = subprocess.run(["adb", "exec-out", "cat", file], capture_output=True, timeout=60).stdout
    with zipfile.ZipFile(io.BytesIO(copy)) as inside:
        has = {name: inside.read(name) for name in inside.namelist()}
    if json.loads(has.get("search.json", b"{}")).get("players") != [FRIENDLY]:
        raise Wrong(f"the music app is on, and the copy does not have that: {has.get('search.json')}")
    digest = re.search(r"[0-9a-f]{64}", key_of(FRIENDLY) or "")
    told = [name for name, content in has.items() if digest and digest[0].encode() in content or any(song.encode() in content for song in SONGS)]
    if told:
        raise Wrong(f"the copy has what was allowed, or a song that the app found: {told}")
    look_for(WIND, send_to(WIND)[0])
    where_to_look()
    player_turned(False)
    before = friend_heard()
    look()
    unfold(COPY, "Importa")
    name = file.rpartition("/")[2]
    pick_file("Importa", name)
    go(lambda: find(name) and tap(name), "Annulla", "Sostituisci", within=25)
    for _ in range(2):
        on("Sostituisci")()
        if until(lambda: FRIENDLY in players_chosen(), 15):
            break
    else:
        raise Unseen(f"the copy was not put back: {chosen()}. On the screen: {words()}")
    if FRIENDLY in players_granted():
        raise Wrong(f"a copy has allowed the music app: {adb('shell', 'cat', GRANTED)[:200]}")
    row, chip = send_to(WIND)
    look_for(WIND, on_web(WIND))
    time.sleep(3)
    if find(row):
        raise Wrong(f"only a copy has the music app on, and the results have {row}")
    where_to_look()
    bring(PLAYER_NAME)
    if not said_as(rf"{re.escape(PLAYER_COPIED)}\. .+") or turned_on(PLAYER_NAME):
        raise Wrong(f"only a copy has the music app on, and the page does not say so, or has it on: {turned_on(PLAYER_NAME)}. On the screen: {words()}")
    picture("player-copy-page")
    if any(heard_since(before).values()):
        raise Wrong(f"only a copy has the music app on, and myGlass did this with it: {heard_since(before)}")
    player_turned(True)
    page_shut(WIND, row, chip)


def players_quiet():
    """Nothing of what was typed for the music apps, nor of what they found, is in what myGlass wrote in the log, or in any of
    its files: nothing of it goes on the disk."""
    secret = {WIND, *BAD_WINDS.values(), *(title.split()[0].lower() for title in SONGS), "zefiro"}
    said, files = nothing_told(secret), kept_by(APP)
    if f"data/user/0/{APP}/files/search.json" not in files:
        raise Unseen(f"of the files of myGlass only these were read: {sorted(files)[:20]}")
    ways = [word.lower().encode(way) for word in secret for way in ("utf-8", "utf-16-le")]
    kept = [name for name, inside in files.items() if any(word in inside.lower() for word in ways)]
    if kept:
        raise Wrong(f"there is something of the music apps in {kept}")
    return f"{said}; nor any of its {len(files)} files"


# What players_themes looks at: as house_themes, on a light, a dark and a white ground, and there with letters twice as large.
PLAYERS_ON = (("light", "light", 1.0), ("dark", "dark", 1.0), (PAPER, PAPER, 1.0), ("letters-200", "light", 2.0))


def players_themes():
    """Pictures, to be looked at: what is typed, with the keyboard; the row that sends it to a music app, and what that found, with
    its cover; its card on the page of the search. On a light, a dark and a white ground, and there with letters twice as large."""
    # As in the checks of "focus": of the keyboard the emulator of Android 17 would show only a bar.
    adb("shell", "settings put secure show_ime_with_hard_keyboard 1")
    first, larger, missing = settings(), "settings put system font_scale {}", []
    row, chip = send_to(WIND)
    try:
        for name, id, letters in PLAYERS_ON:
            if letters > 1:
                adb("shell", larger.format(letters))
                time.sleep(3)
            start_with({**first, "theme": id})
            home()
            go(lambda: find("Cerca") and tap("Cerca"), FIELD)
            field = find(FIELD)
            type_in(WIND)
            if not until(writing, 10):
                raise Unseen("something is typed, and there is no keyboard")
            # As long as the caret blinks the screen can't be read.
            as_it_comes(f"players-themes-{name}-typed", 4)
            begin_to_scroll(field)
            if not wait(row, within=12):
                bring(row)
            if not wait(row, chip, within=12):
                missing.append(f"{name}: no row for the music app")
                continue
            # With letters twice as large the row is the last one there is room for, and its name may be under the edge.
            bring(chip)
            picture(f"players-themes-{name}-row")
            before = friend_heard()
            ask_friend(WIND)
            # What it found comes under the row: there, out of sight until the list is moved.
            if not until(lambda: heard_since(before)["asked"], 15):
                missing.append(f"{name}: a touch on the name of the music app did not ask it")
                continue
            time.sleep(2)
            bring(SONGS[0])
            if not wait(IN_PLAYER, SONGS[0], within=10):
                missing.append(f"{name}: what the music app found is not under the row")
                continue
            on_screen(lambda: covered(SONGS[0]), 8)
            picture(f"players-themes-{name}-found")
            where_to_look()
            bring(PLAYERS_CARD)
            bring(PLAYER_DETAIL)
            picture(f"players-themes-{name}-page")
    finally:
        adb("shell", larger.format(1.0))
        time.sleep(3)
        start_with(first)
        home()
    if missing:
        raise Wrong("; ".join(missing))


# What the apps ask to have on the Home, which Android calls pinned shortcuts. In the emulator the address book asks: the
# card of somebody has "Create shortcut" in its menu, in English as all that is Android's here. On the Home it is an icon
# with the name of that person. In settings.json it is written as an app is, with "shortcut:" and the id that its app
# gave it where an app has its class; its name and its picture are kept beside it, in pins.json and in the folder pins.

CONTACTS = "Contatti", "com.android.contacts"
PHONE_SETTINGS = "Impostazioni", "com.android.settings"
ASKS = "Create shortcut", "Add to Home screen"
ADD, NO = "Aggiungi", "Annulla"
PANEL = "Aggiungi alla Home", NO, ADD, f"Da {CONTACTS[0]}"
KEPT = f"/data/user/0/{APP}/files/pins"


def of_app(name, app):
    """What a shortcut on the Home is for who can't see it, and for uiautomator: its name, and the app it is from. Its
    tile is known by that, on a page, in a folder and in the dock; its name alone is only the words under its icon."""
    return f"{name}, {app}"


HIM = of_app(PERSON, CONTACTS[0])
# A name with more letters than there is room for under an icon, and fewer than the thirty at which the address book
# cuts the names it gives to its shortcuts.
LONG_NAME = "Mariangela Bartolomei Prova"


def pins(saved=None, of=""):
    """The keys of those on the Home, wherever an app can be there: on a page, in a folder, in the dock. With [of], only
    those of that app, by its package."""
    saved = saved or settings()
    first = saved.get("home", {})
    keys = [tile.get("app") for tile in first.get("tiles", [])] + first.get("dock", [])
    keys += [app for folder in folders(saved).values() for app in folder.get("apps", [])]
    return [key for key in keys if key and "/shortcut:" in key and (not of or key.startswith(f"{of}/"))]


def pin_id(key):
    """The id that its app gave it: after the mark, and before the profile."""
    return key.partition("/shortcut:")[2].rpartition("#")[0]


def counted(of=None):
    """What Android counts as pinned by myGlass, from what it says of the shortcuts: [(package, id)], or the ids alone
    [of] an app. All that it says is kept, for whom has to see why."""
    said = adb("shell", "dumpsys", "shortcut")
    (OUT / "pins-android.txt").write_text(said)
    found, ours, package = [], False, None
    for line in said.splitlines():
        launcher, held, one = (re.match(pattern, line) for pattern in (r"\s*Launcher: (\S+)", r"\s*Package: (\S+)\s+User: \d+\s*$", r"\s*Pinned: (.+?)\s*$"))
        if launcher:
            ours = launcher[1] == APP
        elif re.match(r"\s*Package: \S+\s+UID:", line):
            ours = False
        elif ours and held:
            package = held[1]
        elif ours and one:
            found.append((package, one[1]))
    return found if of is None else {id for package, id in found if package == of}


def shortcuts_of(package):
    """The shortcuts that Android has of an app, pinned or not, from the same words: {id: what it says each is}."""
    part = re.search(rf"^\s*Package: {re.escape(package)}\s+UID:.*?(?=^\s*Package: \S+\s+UID:|\Z)", adb("shell", "dumpsys", "shortcut"), re.S | re.M)
    return dict(re.findall(r"ShortcutInfo \{id=(.+?), flags=\S+ \[(.*?)\]", part[0])) if part else {}


def actions_of(package):
    return list(shortcuts_of(package))


def pin_kept():
    """What myGlass keeps of them beside settings.json: {key: its name and the rest}, and the pictures that there are."""
    try:
        records = json.loads(adb("shell", f"cat {KEPT}.json 2> /dev/null") or "{}")
    except ValueError:
        records = {}
    return records, adb("shell", f"ls {KEPT} 2> /dev/null").split()


def card(who=PERSON):
    """The card of that person in the address book, over whatever is there."""
    global seen
    found = re.search(rf"_id=(\d+), display_name={re.escape(who)}", adb("shell", f"content query --uri {PEOPLE}/contacts --projection _id:display_name"))
    if not found:
        raise Unseen("the address book of the emulator does not have the person that was put there")
    for _ in range(2):
        adb("shell", "am", "start", "-W", "-a", "android.intent.action.VIEW", "-t", "vnd.android.cursor.item/contact", "-d", f"{PEOPLE}/contacts/{found[1]}")
        seen = None
        if on_screen(lambda: find(who) and find("More options"), 25):
            return
    raise Unseen(f"the card of {who} did not open with its menu. In front: {front()}. On the screen: {words()}")


def asked_for(who=PERSON):
    """The card of that person, and in its menu what asks the Home for a place: the panel of myGlass comes up over the
    address book. An app offers this only when Android finds who answers for the Home: without it, that is what went
    wrong."""
    card(who)
    offer = None
    for _ in range(2):
        if find("More options"):
            tap("More options")
        if on_screen(lambda: any(map(find, ASKS)), 10):
            offer = next(text for text in ASKS if find(text))
            break
    if not offer:
        answers = adb("shell", "cmd", "package", "query-activities", "--brief", "-a", "android.content.pm.action.CONFIRM_PIN_SHORTCUT", "-p", APP)
        if "PinActivity" not in answers:
            raise Wrong(f"Android finds nothing in myGlass that answers an app which asks for a place on the Home: {' '.join(answers.split())[:200]}")
        raise Unseen(f"the menu of the card offers none of: {', '.join(ASKS)}. On the screen: {words()}")
    for _ in range(2):
        if find(offer):
            tap(offer)
        if wait(*PANEL, who, within=20):
            return offer
    raise Wrong(f"{offer} did not bring the panel of myGlass over the address book. In front: {front()}. On the screen: {words()}")


def asking():
    """Whether Android has the activity that asks the user about a shortcut or a widget, on the screen or on its way out."""
    return bool(re.search(rf"Hist +#\d+: ActivityRecord\{{\S+ u\d+ {re.escape(APP)}/\.PinActivity", adb("shell", "dumpsys", "activity", "activities")))


def add_asked():
    """Yes to what the address book asks: it is on the Home, and the address book is in front again. Its key."""
    asked_for()
    saves(lambda: find(ADD) and tap(ADD), lambda saved: pins(saved, CONTACTS[1]), "what the address book asked to have on the Home")
    if not until(lambda: front() == CONTACTS[1], 20):
        raise Wrong(f"once it was added, the address book that asked is not in front again, but {front()}. On the screen: {words()}")
    key = pins(of=CONTACTS[1])[0]
    if not until(lambda: pin_id(key) in counted(CONTACTS[1]), 20):
        raise Wrong(f"it is on the Home, and Android does not count it as pinned by myGlass, but: {counted()}")
    return key


def the_pin():
    """The key of the one that the checks before this left on the Home."""
    held = pins(of=CONTACTS[1])
    if not held:
        raise Unseen(f"nothing of the address book is on the Home: the check before this did not leave it there. The Home has {pins()}")
    return held[0]


def to_card(where, touch_it):
    """Touched, it opens the card of that person in the address book, which is closed first: what is seen there is what
    this touch opened."""
    adb("shell", "am", "force-stop", CONTACTS[1])
    for _ in range(3):
        touch_it()
        if until(lambda: front() == CONTACTS[1], 15):
            break
    if not on_screen(lambda: front() == CONTACTS[1] and find(PERSON) and find(NUMBER), 30):
        raise Wrong(f"{where}, a touch did not open the card of {PERSON}. In front: {front()}. On the screen: {words()}")


def held_menu(name, *rows, fault=Wrong):
    """The menu of what has that name, held as every tile is, with these [rows] in it."""
    for _ in range(3):
        if find(name):
            tap(name, ms=900)
        if wait(*rows, within=10):
            return
    raise fault(f"held, {name} did not open a menu with {' and '.join(rows)}. On the screen: {words()}")


def menu_rows():
    """The rows of the menu that is open, from the top, by what they say. What uiautomator has of a row is its words: they
    start where those of the row about the app start and are as tall, and end where its picture starts, which for an
    action is larger than for the others."""
    about = next((box for names, box in screen() if len(box) == 4 and any(name.startswith("Info") for name in names)), None)
    if not about:
        return []
    like = lambda box: len(box) == 4 and abs(box[0] - about[0]) < 5 and abs((box[3] - box[1]) - (about[3] - about[1])) < 5 and box[2] < about[2] + 5
    return sorted(((name, box) for names, box in screen() for name in names if like(box)), key=lambda row: row[1][1])


def a_shortcuts_menu(name, app):
    """What the menu of a shortcut must say, and must not: the app it comes from, and nothing about uninstalling it."""
    about = f"Info su {app}"
    wrong = [f"no {row}" for row in (about, "Modifica Home") if not find(row)] + [row for row in ("Informazioni app", "Disinstalla") if find(row)]
    if wrong:
        raise Wrong(f"the menu of {name}, which is a shortcut, has {', '.join(wrong)}. Its rows: {[row for row, _ in menu_rows()]}")
    return about


def pin_asked():
    """The address book asks for somebody on the Home. A panel of myGlass comes up over it, with the icon as it would be
    there, the name, and the app it is from. Annulla, Back and a touch outside the panel are a no: the address book is in
    front again, and nothing is left on the Home, in what Android counts, or in what myGlass keeps. So is the Home button,
    which leaves the Home in front and nothing of the question behind it."""
    a_person()
    home()
    first = settings().get("home")
    ways = ((NO, lambda: tap(NO)), ("Back", lambda: touch("keyevent", "KEYCODE_BACK")), ("a touch outside the panel", lambda: touch("swipe", 540, 320, 540, 320, 60)))
    for number, (how, leave) in enumerate(ways):
        offer = asked_for()
        if not number:
            picture("pin-asked-panel")
            if front() != APP:
                raise Wrong(f"the panel is on the screen, and Android says that in front there is {front()}")
        leave()
        if not on_screen(lambda: front() == CONTACTS[1] and not find(ADD), 20):
            raise Wrong(f"{how} did not take the panel away and leave the address book in front. In front: {front()}. On the screen: {words()}")
        left = pins(), counted(), *pin_kept()
        if settings().get("home") != first or any(left):
            raise Wrong(f"after {how} something is left: on the Home {left[0]}, counted by Android {left[1]}, kept by myGlass {left[2]} and the pictures {left[3]}")
    # The Home button, with the panel up. The question is not answered and does not wait: what was read for it is let
    # go, which only the check after this can tell, when it asks for the same one again and says yes.
    asked_for()
    touch("keyevent", "KEYCODE_HOME")
    if not on_screen(lambda: front() == APP and find("Cerca") and not find(ADD), 20):
        raise Wrong(f"the Home button did not take the panel away and leave the Home in front. In front: {front()}. On the screen: {words()}")
    if not until(lambda: not asking(), 15):
        raise Wrong("the Home button was pressed over the panel, and Android still has the activity that asked")
    left = pins(), counted(), *pin_kept()
    if settings().get("home") != first or any(left):
        raise Wrong(f"after the Home button something is left: on the Home {left[0]}, counted by Android {left[1]}, kept by myGlass {left[2]} and the pictures {left[3]}")
    return f"In the menu of the card it is “{offer}”"


def pin_added():
    """With Aggiungi it is on the Home, in the first place that is free from the page in view on: the first page is full,
    so on a new one. Android counts it, and myGlass keeps its name and its picture. The user stays in the address book;
    back on the Home, as on a phone, where the Home button sends it to its first page, it is that new page that is in
    view. A touch opens the card of that person."""
    home()
    before = settings()["home"]
    key = add_asked()
    now = settings()["home"]
    tile = next((tile for tile in now["tiles"] if tile.get("app") == key), None)
    if not tile or [one for one in now["tiles"] if one is not tile] != before["tiles"] or now.get("dock") != before.get("dock"):
        raise Wrong(f"with it the rest of the Home changed, or it is not in a tile of its own: {tile}")
    if not until(lambda: pin_kept()[0].get(key, {}).get("label") == PERSON and len(pin_kept()[1]) == 1, 20):
        raise Wrong(f"myGlass does not keep its name and its picture: {pin_kept()}")
    with moving(1):
        touch("keyevent", "KEYCODE_HOME")
        time.sleep(6)
    if not wait("Cerca", HIM, within=20):
        raise Wrong(f"it is on page {tile.get('page', 0) + 1} of the Home, and back from the app that asked it is not in view, or not as {HIM}. On the screen: {words()}")
    if tile.get("page") and find("Orologio grande"):
        raise Wrong(f"the Home stopped between its first page and that of {PERSON}")
    picture("pin-added-home")
    to_card("On the Home", on(HIM))
    home()
    return f"On page {tile.get('page', 0) + 1} of the Home"


def pin_places():
    """It is wherever an app can be. Written by hand beside the apps of the first page, where the gallery was, and with
    room in the dock: carried over an app it makes a folder with it, and opens from there; its menu, which says whose it
    is and nothing about uninstalling, takes it out; carried down, it is the last of the dock, and opens from there."""
    key = the_pin()
    saved = settings()
    first = saved["home"]
    gallery = next((tile for tile in first["tiles"] if (tile.get("app") or "").startswith(f"{GALLERY[1]}/")), None)
    if not gallery or len(first.get("dock", [])) != 4:
        raise Unseen(f"the first Home has no gallery, or its dock is not full: {first.get('dock')}")
    first["tiles"] = [tile for tile in first["tiles"] if tile is not gallery and tile.get("app") != key] + [gallery | {"id": "a-pin", "app": key}]
    first["dock"] = first["dock"][:3]
    start_with(saved)
    home()
    if not wait("Cerca", HIM, FILES[0], within=20):
        raise Wrong(f"started again with it beside the apps of the first page, it is not there. On the screen: {words()}")
    picture("pin-places-page")
    end = icon_in(find(FILES[0]))
    carry(icon_in(find(HIM)), (end[0] + dp(9), end[1] + dp(7)), at=lambda _: snap("pin-places-over"))
    made = list(folders().values())
    if len(made) != 1 or packages(made[0]) != [FILES[1], CONTACTS[1]] or key not in made[0]["apps"]:
        raise Wrong(f"it was let go over the middle of an app, and the folders are {made}")
    used()
    closed = lambda: next((name for names, _ in screen() for name in names if re.fullmatch(r"Cartella.*, 2 app", name)), None)
    if not on_screen(closed, 15):
        raise Wrong(f"the folder that it made with an app is not on the Home. On the screen: {words()}")

    def open_it():
        # By what it says now: what it is called may come a moment after it is made.
        if closed():
            tap(closed())

    go(open_it, HIM, FILES[0], fault=Wrong)
    picture("pin-places-folder")
    to_card("In the folder", on(HIM))
    home()
    go(open_it, HIM, FILES[0], fault=Wrong)
    held_menu(HIM, OUT_OF_FOLDER)
    a_shortcuts_menu(PERSON, CONTACTS[0])
    picture("pin-places-menu")
    alone = lambda saved: not folders(saved) and key in [tile.get("app") for tile in saved["home"]["tiles"]]
    saves(lambda: find(OUT_OF_FOLDER) and tap(OUT_OF_FOLDER), alone, "a Home with the shortcut out of the folder")
    used()
    if not wait("Cerca", HIM, FILES[0]):
        raise Wrong(f"out of the folder, it is not on the Home beside the app that was with it. On the screen: {words()}")
    dock = docked()
    if len(dock) != 3:
        raise Unseen(f"in the dock there are not three icons, but {len(dock)}")
    # After the last of them, and not so near the edge that the page would turn.
    carry(icon_in(find(HIM)), (min(dock[-1][2] + dp(8), 990), centre(dock[-1])[1]), at=lambda _: snap("pin-places-down"))
    if settings()["home"].get("dock") != first["dock"] + [key] or key in [tile.get("app") for tile in settings()["home"]["tiles"]]:
        raise Wrong(f"it was let go at the end of the dock, and the dock is {settings()['home'].get('dock')}")
    used()
    if len(docked()) != 4:
        raise Wrong(f"it is in the dock, and the dock shows {len(docked())} icons. On the screen: {words()}")
    picture("pin-places-dock")

    def last_in_dock():
        for box in docked()[-1:]:
            touch("swipe", *centre(box) * 2, 60)

    to_card("In the dock", last_in_dock)
    home()


def pin_stays():
    """It is there after a force-stop and after an update, which end the process: on the Home as it was saved, drawn as it
    was, still counted by Android, and it opens. Android is not asked before it is drawn: its picture is kept here."""
    key = the_pin()
    home()
    icons, saved = docked(), settings().get("home")
    if len(icons) != 4 or saved.get("dock", [])[-1:] != [key]:
        raise Unseen(f"it is not the last of four in the dock: {saved.get('dock')}")
    was = pixels(icons[-1])
    changed = lambda: max(quarters(was, pixels(icons[-1])))
    for how, end in (("a force-stop", lambda: adb("shell", "am", "force-stop", APP)), ("installing the APK over itself", install)):
        restart(end)
        home(fault=Wrong)
        if settings().get("home") != saved:
            raise Wrong(f"after {how} the Home is another one: its shortcuts are {pins()}")
        if not until(lambda: changed() < 0.04, 30):
            raise Wrong(f"after {how} its icon in the dock is not drawn as it was: {changed():.3f} of a quarter of it changed")
        if pin_id(key) not in counted(CONTACTS[1]):
            raise Wrong(f"after {how} Android does not count it any more, but: {counted()}")

    def last_in_dock():
        for box in docked()[-1:]:
            touch("swipe", *centre(box) * 2, 60)

    to_card("After the update, in the dock", last_in_dock)
    home()


def pin_found():
    """The search finds it by its name, among the apps: the address book is not looked into here, and offers to be."""
    the_pin()
    look_for("calog", PERSON, "Cerca anche nei contatti")
    picture("pin-found-results")
    to_card("In the results of the search", on(PERSON))
    home()


def pin_measure():
    """What an app asks to have on a Home of another measure, with its pages counted another way. Written by hand: six
    columns and eight rows, five things in a dock of six places, a second page with something in every cell, which is the
    one that the Home button opens, and after it a page that a hand added, with nothing on it. Nothing is kept of what the
    checks before this put on the Home, as on another phone. With Aggiungi it is in the first cell of the empty page,
    which is the first place free from the page in view on, and nothing else has moved. Back with the Home button, which
    goes to the second page, the Home is on the third. The drawing of the Home in the card of the grid has it, alone on
    its page. Carried down between two of the dock it is the sixth thing there, and opens from there; carried from the
    dock over the middle of an app of the full page it makes a folder with it, in the place of that app."""
    home()
    saved = settings()
    first = saved["home"]
    mine = [tile for tile in first["tiles"] if not tile.get("page") and "/shortcut:" not in (tile.get("app") or "") and not tile.get("folder")]
    apps = [tile["app"] for tile in mine if tile.get("app")]
    calendar = next((key for key in apps if key.startswith(f"{CALENDAR[1]}/")), None)
    others = [key for key in apps if key != calendar]
    line = [key for key in first.get("dock", []) if "/shortcut:" not in key and not key.startswith("folder:")]
    if not calendar or len(others) < 4 or len(line) < 3 or not find("Orologio grande"):
        raise Unseen(f"the Home is not the first one, with its calendar, four more apps and three in the dock: {apps}, {line}")
    # Two apps of the page go in the dock too, and the others fill the second page: the calendar is there once, in its last row.
    line, others = line[:3] + others[-2:], others[:-2]
    full = [{"id": f"wide-{col}-{row}", "app": calendar if (col, row) == (2, 7) else others[(col + row * 6) % len(others)], "page": 1, "col": col, "row": row} for row in range(8) for col in range(6)]
    wide = {"tiles": mine + full, "dock": line, "shape": {"cols": 6, "rows": 8, "dock": 6}, "kept": [2], "first": 1}
    old = running()
    restart(lambda: adb("shell", f"kill -STOP {old}; cat > {SETTINGS}; rm -rf {KEPT}.json {KEPT}; kill -9 {old}", input=json.dumps(saved | {"home": wide})))
    home()
    if not until(lambda: not counted(), 40) or not until(lambda: not pin_kept()[0], 20):
        raise Unseen(f"the Home has none of them any more, and Android counts {counted()}, and myGlass keeps {pin_kept()}")
    if not wait("Cerca", CALENDAR[0]) or find("Orologio grande") or len(docked()) != 5:
        raise Unseen(f"the Home did not open on its second page, the full one, over a dock of five. On the screen: {words()}")
    places = lambda tiles: sorted((tile["id"], tile.get("app"), *cell(tile), tile.get("w", 1), tile.get("h", 1)) for tile in tiles)
    rest = lambda now: (places(tile for tile in now["tiles"] if "/shortcut:" not in (tile.get("app") or "")), now.get("dock"), now.get("first", 0))
    before = settings()
    if shape_of(before) != wide["shape"] or rest(before["home"]) != (places(wide["tiles"]), line, 1) or out_of_place(before):
        raise Unseen(f"the Home that was written by hand is not the one that myGlass has: {shape_of(before)}, {'; '.join(out_of_place(before))}")

    key = add_asked()
    now = settings()
    tile = next((tile for tile in now["home"]["tiles"] if tile.get("app") == key), None)
    if cell(tile) != [2, 0, 0]:
        raise Wrong(f"the page in view was full, and the one after it empty: it is not in the first cell of that one, but at {cell(tile)}")
    if rest(now["home"]) != rest(before["home"]) or shape_of(now) != wide["shape"] or out_of_place(now):
        raise Wrong(f"with it the rest of the Home changed: {'; '.join(out_of_place(now)) or [one for one in rest(now['home'])[0] if one not in rest(before['home'])[0]]}; the dock is {now['home'].get('dock')}")
    with moving(1):
        touch("keyevent", "KEYCODE_HOME")
        time.sleep(6)
    if not wait("Cerca", HIM, within=20):
        raise Wrong(f"it is on the third page of the Home, and back from the app that asked it is not in view, or not as {HIM}. On the screen: {words()}")
    if find(CALENDAR[0]):
        raise Wrong(f"the Home stopped between the page that its button opens and that of {PERSON}")
    picture("pin-measure-home")
    # The same Home drawn in small, where its measure is chosen: the page that was in front, with what is on it.
    look()
    unfold(grid_now(), "Colonne +")
    picture("pin-measure-card")
    go(lambda: tap("Chiudi"), "Fine", fault=Wrong)
    go(on("Fine"), "Cerca", HIM)

    # Between the second and the third of the five that the dock has: far from the middle of both, or it would go in a
    # folder with one. Of the six places that the dock has with it, the nearest is the third.
    below = docked()
    if len(below) != 5:
        raise Unseen(f"under the search there are not the five of the dock, but {len(below)}")
    carry(icon_in(find(HIM)), ((centre(below[1])[0] + centre(below[2])[0]) // 2, centre(below[1])[1]), at=lambda _: snap("pin-measure-down"))
    now = settings()["home"]
    if now.get("dock") != line[:2] + [key] + line[2:] or key in [tile.get("app") for tile in now["tiles"]] or folders():
        raise Wrong(f"it was let go between the second and the third of a dock of six places with five things in it: the dock is {now.get('dock')}, the folders {folders()}")
    used()
    if len(docked()) != 6:
        raise Wrong(f"it is the sixth of the dock, and the dock shows {len(docked())} icons. On the screen: {words()}")
    picture("pin-measure-dock")
    to_card("In a dock of six", lambda: [touch("swipe", *centre(box) * 2, 60) for box in docked()[2:3]])
    # The Home button opens the full page. From the dock to the calendar, in the last row: not on its very middle.
    home()
    if not wait("Cerca", HIM, CALENDAR[0]):
        raise Unseen(f"the Home is not on its second page, with the calendar over the dock. On the screen: {words()}")
    end = icon_in(find(CALENDAR[0]))
    # In a place of the dock an icon is in the middle, and six places are higher than they are wide.
    carry(centre(find(HIM)), (end[0] + dp(6), end[1] + dp(5)), at=lambda _: snap("pin-measure-over"))
    now, made = settings(), folders()
    there = next((tile for tile in now["home"]["tiles"] if tile.get("folder")), None)
    if len(made) != 1 or not there or there["folder"].get("apps") != [calendar, key] or cell(there) != [1, 2, 7]:
        raise Wrong(f"it was let go over the middle of the calendar, in the last row of the full page, and the folders are {made}, at {cell(there)}")
    if now["home"].get("dock") != line or out_of_place(now):
        raise Wrong(f"it left the dock for a folder, and the dock is {now['home'].get('dock')}; {'; '.join(out_of_place(now))}")
    used()
    closed = lambda: next((name for names, _ in screen() for name in names if re.fullmatch(r"Cartella.*, 2 app", name)), None)
    if not on_screen(closed, 15):
        raise Wrong(f"the folder that it made with an app is not on the Home. On the screen: {words()}")
    go(lambda: closed() and tap(closed()), HIM, CALENDAR[0], fault=Wrong)
    picture("pin-measure-folder")
    home()
    return "6 by 8 with five in a dock of six, opening on a full second page: on the third page, in the drawing of the Home, third of six in the dock and opened from there, then in a folder on the full page"


def pin_memory():
    """What is made for an app that asks, and for the menu of an app, with myGlass as the wallpaper of the phone: Android
    then doesn't say to it that nothing of it is on the screen. The panel has a wallpaper of its own, as large as that of
    the Home, and it is to go with the panel, while the address book is still in front. The pictures of the actions in a
    menu are read anew each time that it opens: those of three menus go once another app is in front. The Home is written
    by hand: its first page alone, with nothing of what the checks before this left."""
    home()
    saved = settings()
    mine = [tile for tile in saved["home"]["tiles"] if not tile.get("page")]
    line = [key for key in saved["home"].get("dock", []) if "/shortcut:" not in key and not key.startswith("folder:")]
    start_with(saved | {"home": {"tiles": mine, "dock": line[:4]}})
    own_wallpaper("pin-memory")
    home()
    if not find(PHONE_SETTINGS[0]):
        raise Unseen(f"{PHONE_SETTINGS[0]}, whose menu this is about, is not on the first page. On the screen: {words()}")
    # The icons are drawn one after the other, those of the list of the apps too: all of them, before they are counted.
    time.sleep(8)
    before = keeps("pins-before")
    asked_for()
    up = keeps("pins-panel")["wallpaper"]
    tap(NO)
    if not until(lambda: front() == CONTACTS[1] and not asking(), 30):
        raise Unseen(f"{NO} did not take the panel away and leave the address book in front. In front: {front()}")
    gone = keeps("pins-panel-gone")["wallpaper"]
    home()
    for _ in range(3):
        held_menu(PHONE_SETTINGS[0], "Informazioni app", "Rimuovi dalla Home", fault=Unseen)
        # The names of the actions come a moment after the menu, and their pictures a moment after their names.
        time.sleep(4)
        touch("keyevent", "KEYCODE_BACK")
        if not on_screen(lambda: find("Cerca") and not find("Informazioni app")):
            raise Unseen(f"Back did not close the menu. On the screen: {words()}")
    menus = keeps("pins-menus")["icons"]
    away = off_screen("pins-away")["icons"]
    if up[0] <= before["wallpaper"][0]:
        raise Unseen(f"with the panel on the screen there are {up[0]} pictures of wallpapers, and {before['wallpaper'][0]} without: it has none of its own")
    if gone[0] > before["wallpaper"][0]:
        raise Wrong(f"the panel is gone, with the address book in front, and myGlass keeps {gone[0]} pictures of wallpapers, {gone[1]:.1f} MB:"
                    f" there were {before['wallpaper'][0]} of {before['wallpaper'][1]:.1f} before it, and {up[0]} of {up[1]:.1f} with it")
    if menus[0] <= before["icons"][0]:
        raise Unseen(f"the menu of {PHONE_SETTINGS[0]} was opened three times, and no icon more is kept: {menus[0]}. Has it no actions?")
    if away[1] > before["icons"][1] + SHADOWS:
        raise Wrong(f"with another app in front myGlass keeps {away[0]} icons, {away[1]:.1f} MB, and it had {before['icons'][0]} of"
                    f" {before['icons'][1]:.1f} before three menus ({menus[0]} of {menus[1]:.1f} after them): those of the actions were to go")
    return (f"{before['wallpaper'][0]} pictures of wallpapers, {before['wallpaper'][1]:.1f} MB, before the panel, {up[0]} of {up[1]:.1f} with it, and"
            f" {gone[0]} of {gone[1]:.1f} once it was gone; {before['icons'][0]} icons before three menus with actions, {menus[0]} after them, and"
            f" {away[0]} with another app in front")


def pin_action():
    """The actions of an app are in its menu, each with its icon. One that is held there and then moved is in the fingers
    as an icon of the Home is: let go where the gallery was, taken away by hand to make room, it is there with its name,
    Android counts it, and a touch opens what it is for."""
    home()
    saved = settings()
    gallery = next((tile for tile in saved["home"]["tiles"] if (tile.get("app") or "").startswith(f"{GALLERY[1]}/")), None)
    if not gallery or gallery.get("page") or not find(GALLERY[0]):
        raise Unseen(f"the first page of the Home has no gallery, to make room where it is. On the screen: {words()}")
    there = icon_in(find(GALLERY[0]))
    saved["home"]["tiles"].remove(gallery)
    start_with(saved)
    home()
    held_menu(PHONE_SETTINGS[0], "Informazioni app", "Rimuovi dalla Home", fault=Unseen)
    usual = {"Metti in una cartella", "Modifica Home", "Rimuovi dalla Home", "Informazioni app", "Disinstalla"}
    actions = lambda: [(name, box) for name, box in menu_rows() if name not in usual]
    # Their names come a moment after the menu, and their pictures a moment after their names.
    if not on_screen(actions, 20):
        if actions_of(PHONE_SETTINGS[1]):
            raise Wrong(f"Android has actions of {PHONE_SETTINGS[0]}, {actions_of(PHONE_SETTINGS[1])}, and its menu has none: {[name for name, _ in menu_rows()]}")
        raise Unseen(f"{PHONE_SETTINGS[0]} has no actions on this emulator")
    # Taken when the screen is still: by then they are drawn, and the rows are where they stay.
    picture("pin-action-menu")
    label, box = actions()[0]
    carry(centre(box), there, at=lambda _: snap("pin-action-carried"))
    tiles = lambda: [tile for tile in settings()["home"]["tiles"] if (tile.get("app") or "").startswith(f"{PHONE_SETTINGS[1]}/shortcut:")]
    if not until(tiles, 10):
        raise Wrong(f"{label} was held in the menu and let go on the Home, and it is not there. On the screen: {words()}")
    tile = tiles()[0]
    if cell(tile) != cell(gallery):
        raise Wrong(f"{label} was let go at {cell(gallery)}, and it is at {cell(tile)}")
    used()
    named = of_app(label, PHONE_SETTINGS[0])
    if not wait("Cerca", named) or find("Informazioni app"):
        raise Wrong(f"{label} is not on the Home as {named}, or the menu it came from is still there. On the screen: {words()}")
    picture("pin-action-home")
    if not until(lambda: pin_id(tile["app"]) in counted(PHONE_SETTINGS[1]), 20):
        raise Wrong(f"{label} is on the Home, and Android does not count it as pinned by myGlass, but: {counted()}")
    if not until(lambda: tile["app"] in pin_kept()[0], 20):
        raise Wrong(f"{label} is on the Home, and myGlass does not keep its name and its picture: {pin_kept()}")
    adb("shell", "am", "force-stop", PHONE_SETTINGS[1])
    opens("On the Home", "pin-action-open", on(named), PHONE_SETTINGS[1])
    return f"{label}, one of the actions of {PHONE_SETTINGS[0]}"


def pin_removed():
    """Android is told all that the Home holds of an app, each time. Written by hand as a copy brings them, in place of two
    apps: a second action of the same app, which Android pins when it is asked, and one that no app has, which leaves the
    Home by itself. Then the first is taken away from its menu, which says whose it is: Android counts the second alone,
    and myGlass keeps nothing of the first."""
    home()
    held = pins(of=PHONE_SETTINGS[1])
    others = [id for id in actions_of(PHONE_SETTINGS[1]) if held and id != pin_id(held[0])]
    if len(held) != 1 or not others:
        raise Unseen(f"the Home has not one action of {PHONE_SETTINGS[0]}, or Android has no other: {held}, {others}")
    first, second, nobody = held[0], *(f"{PHONE_SETTINGS[1]}/shortcut:{id}#0" for id in (others[0], "nobody-has-this"))
    saved = settings()
    known = PHONE_SETTINGS[1], CONTACTS[1], CALENDAR[1], FILES[1], CLOCK[1]
    spare = [tile for tile in saved["home"]["tiles"] if tile.get("app") and not tile.get("page") and tile["app"].split("/")[0] not in known and "/shortcut:" not in tile["app"]]
    if len(spare) < 2:
        raise Unseen(f"the first page has not two apps to write them in place of: {[tile.get('app') for tile in saved['home']['tiles']]}")
    spare[0]["app"], spare[1]["app"] = second, nobody
    start_with(saved)
    home()
    if not until(lambda: nobody not in pins(), 40):
        raise Wrong("a shortcut that no app has is still on the Home")
    both = {pin_id(first), pin_id(second)}
    if second not in pins() or not until(lambda: counted(PHONE_SETTINGS[1]) == both, 30):
        raise Wrong(f"one that Android has, written on the Home as a copy brings it, is not there or is not pinned: the Home has {pins()}, Android counts {counted()}")
    if not until(lambda: {first, second} <= set(pin_kept()[0]), 20):
        raise Wrong(f"myGlass does not keep the names of both: {pin_kept()}")
    names = [pin_kept()[0][key].get("label") for key in (first, second)]
    shown = [of_app(name, PHONE_SETTINGS[0]) for name in names]
    if not wait("Cerca", *shown, within=20):
        raise Wrong(f"{' and '.join(shown)} are not both on the Home. On the screen: {words()}")
    picture("pin-removed-two")
    held_menu(shown[0], "Rimuovi dalla Home")
    about = a_shortcuts_menu(names[0], PHONE_SETTINGS[0])
    picture("pin-removed-menu")
    adb("shell", "am", "force-stop", PHONE_SETTINGS[1])
    tap(about)
    if not until(lambda: front() == PHONE_SETTINGS[1], 25):
        raise Wrong(f"{about} did not open Android's page about that app. In front: {front()}")
    home()
    held_menu(shown[0], "Rimuovi dalla Home")
    saves(lambda: find("Rimuovi dalla Home") and tap("Rimuovi dalla Home"), lambda saved: first not in pins(saved), "a Home without the action that was taken away")
    if not until(lambda: counted(PHONE_SETTINGS[1]) == {pin_id(second)}, 30):
        raise Wrong(f"of two of an app one was taken away from the Home, and Android counts: {counted()}")
    if not until(lambda: set(pin_kept()[0]) == {second} and len(pin_kept()[1]) == 1, 20):
        raise Wrong(f"myGlass still keeps something of the one that was taken away: {pin_kept()}")
    if not wait("Cerca", shown[1]) or find(shown[0]):
        raise Wrong(f"the Home does not show {shown[1]} alone. On the screen: {words()}")
    return f"{names[0]} taken away, {names[1]} left"


def pin_off():
    """Its app turned it off, and turns it on again while myGlass runs: its icon, which was grey and pale, has its colours
    there and then, and not when myGlass starts again. No app of the emulator does either when it is asked from outside,
    and of an app that comes with the phone Android does not turn off an action either, when the activity that has it goes.
    So it is written by hand that it is off, in what myGlass keeps of it, with another Home as the default one: until
    myGlass is that again Android tells it nothing, and the icon stays as it is kept. The action is at the end of the dock,
    where an icon has no name under it, and in the end the Home is the one it was."""
    home()
    saved, held = settings(), pins(of=PHONE_SETTINGS[1])
    line = [key for key in saved["home"].get("dock", []) if not key.startswith((f"{PHONE_SETTINGS[1]}/", "folder:"))][:3]
    said = adb("shell", "cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME")
    another = [package for package in re.findall(r"^\s*([\w.]+)/\S+\s*$", said, re.M) if package not in (APP, PHONE_SETTINGS[1])]
    if not held or len(line) < 3 or not another:
        raise Unseen(f"there is no action of {PHONE_SETTINGS[0]} on the Home, or not three apps in the dock, or no other Home on the phone: {held}, {line}, {another}")
    key = held[0]
    default = lambda whose: adb("shell", f"cmd role add-role-holder android.app.role.HOME {whose} 0")
    others = [tile for tile in saved["home"]["tiles"] if tile.get("app") != key]
    try:
        start_with(saved | {"home": saved["home"] | {"tiles": others, "dock": [*line, key]}})
        home()
        icons = settled(docked)
        if len(icons) != 4 or not until(lambda: key in pin_kept()[0], 20):
            raise Unseen(f"written by hand it is not the last of four in the dock, or myGlass does not keep it: {len(icons)}, {list(pin_kept()[0])}")
        # The icons are drawn one after the other.
        time.sleep(5)
        was = pixels(icons[-1])
        changed = lambda: quarters(was, pixels(icons[-1]))
        in_words = lambda: " ".join(f"{part:.2f}" for part in changed())
        default(another[0])
        old, kept = running(), pin_kept()[0]
        kept[key]["off"] = "Off"
        restart(lambda: adb("shell", f"kill -STOP {old}; cat > {KEPT}.json; kill -9 {old}", input=json.dumps(kept)), launch)
        if not wait("Cerca", within=30):
            raise Unseen(f"with {another[0]} as the default Home the icon of myGlass does not open its own. On the screen: {words()}")
        if not until(lambda: min(changed()) > 0.1, 20):
            raise Wrong(f"it is kept as turned off, and its icon in the dock has the colours it had: its quarters changed by {in_words()}")
        picture("pin-off-pale")
        pale, mine = in_words(), running()
        default(APP)
        home()
        if not until(lambda: not pin_kept()[0].get(key, {"off": "nothing kept"}).get("off"), 20):
            raise Unseen(f"myGlass is the default Home again, and still keeps it as turned off: {pin_kept()[0].get(key)}")
        if not until(lambda: max(changed()) < 0.04, 20):
            raise Wrong(f"Android says that it is on, and its icon in the dock is still another one: its quarters changed by {in_words()}")
        if running() != mine:
            raise Unseen("myGlass started again meanwhile, and drew all of them anew")
        picture("pin-off-back")
        return f"kept as turned off, the quarters of its icon changed by {pale}; once Android said that it is on, by {in_words()}"
    finally:
        default(APP)
        start_with(saved)
        home()


def pin_app_gone():
    """What an app asked to have on the Home, taken away from its menu, is no longer Android's either. Asked for again,
    and with its app gone, which for Android is the same uninstalled or turned off, it leaves the Home by itself."""
    a_person()
    home()
    key = add_asked()
    home()
    held_menu(HIM, "Rimuovi dalla Home")
    a_shortcuts_menu(PERSON, CONTACTS[0])
    saves(lambda: find("Rimuovi dalla Home") and tap("Rimuovi dalla Home"), lambda saved: not pins(saved, CONTACTS[1]), "a Home without what the address book had put there")
    if not until(lambda: not counted(CONTACTS[1]), 30):
        raise Wrong(f"it was taken away from the Home, and Android still counts it: {counted()}")
    if not until(lambda: key not in pin_kept()[0], 20):
        raise Wrong(f"it was taken away from the Home, and myGlass still keeps it: {pin_kept()}")
    add_asked()
    home()
    try:
        adb("shell", "pm", "disable-user", "--user", "0", CONTACTS[1])
        if not until(lambda: not pins(of=CONTACTS[1]), 60):
            raise Wrong(f"its app is gone, and it is still on the Home. Android counts: {counted()}")
    finally:
        adb("shell", "pm", "enable", CONTACTS[1])
    if not until(lambda: not any(key.startswith(f"{CONTACTS[1]}/") for key in pin_kept()[0]), 20):
        raise Wrong(f"its app is gone, and myGlass still keeps it: {pin_kept()}")
    home()
    if find(HIM) or find(PERSON):
        raise Wrong(f"its app is gone, and {PERSON} is still seen on the Home")


def pin_grid():
    """Another measure for a Home with something of theirs on it, chosen in the card of the grid as a person does. Five
    columns have room for everything: nothing moves, what an app put there is where it was, and Android counts what it
    counted. The copy of the check after this takes that measure along with them, and gives both back."""
    home()
    first = settings()
    held = set(counted())
    if not pins(first) or list(shape_of(first).values()) != [4, 6, 4]:
        raise Unseen(f"the Home has none of them, or has another measure already: {pins(first)}, {shape_of(first)}")
    measure(cols=5)
    now = settings()["home"]
    if now.get("tiles") != first["home"].get("tiles") or now.get("dock") != first["home"].get("dock") or now.get("was"):
        raise Wrong(f"five columns have room for everything, and something moved: {now.get('was')}")
    home()
    if set(counted()) != held:
        raise Wrong(f"the Home has the same things in another measure, and Android counted {sorted(held)} and counts {counted()}")
    picture("pin-grid-home")
    return f"5 by 6, with {len(pins(first))} of them where it was"


def pin_copy():
    """Everything out to a file with two of them on the Home: somebody of the address book, whom nobody can put there
    again for the address book, and an action of an app, which Android gives to any Home that asks. Then a Home with
    neither and nothing kept of them, as on another phone, where Android has neither for it. Put back there, the copy
    says before how many it can't bring, apart from the apps; after, the action is in its place and Android counts it
    again, the other one left no hole, and the answer says how many did not come and where they are put back from."""
    a_person()
    home()
    actions = pins(of=PHONE_SETTINGS[1])
    if not actions:
        raise Unseen(f"no action of {PHONE_SETTINGS[0]} is on the Home: the checks before this did not leave one there. The Home has {pins()}")
    contact = add_asked()
    home()
    before = settings()
    look()
    unfold(COPY, "Esporta")
    # Android asks where to keep it, and under which name.
    go(lambda: find("Save") or tap("Esporta"), "Save", within=25)
    copies = lambda: adb("shell", "ls /sdcard/Download/myGlass-*.zip").split()
    for _ in range(2):
        if find("Save"):
            tap("Save")
        if until(lambda: front() == APP, 20):
            break
    if not wait("Il file è salvato.", within=20) or len(copies()) != 1:
        raise Wrong(f"the card does not say that the file is saved, or it is not there: {copies()}. On the screen: {words()}")
    name = copies()[0].rpartition("/")[2]

    # Another phone: a Home that never had them, and nothing kept of them beside it. Android forgets the one of the
    # address book, which was only pinned. With what myGlass keeps of them still there they would be spared, as after
    # settings that can't be read: that is pin-spared.
    bare = json.loads(json.dumps(before))
    bare["home"]["tiles"] = [tile for tile in bare["home"]["tiles"] if tile.get("app") not in (contact, *actions)]
    # Nor the measure that the check before this chose, if it did: the copy brings that back too, with what it has in it.
    bare["home"].pop("shape", None)
    if pins(bare):
        raise Unseen(f"they are not all in tiles of their own, to take them away by hand: {pins(before)}")
    old = running()
    restart(lambda: adb("shell", f"kill -STOP {old}; cat > {SETTINGS}; rm -rf {KEPT}.json {KEPT}; kill -9 {old}", input=json.dumps(bare)))
    home()
    if not until(lambda: not counted(), 40) or not until(lambda: not pin_kept()[0], 20):
        raise Wrong(f"the Home has none of them any more, and Android counts {counted()}, and myGlass keeps {pin_kept()}")
    look()
    unfold(COPY, "Importa")
    pick_file("Importa", name)
    go(lambda: find(name) and tap(name), "Aspetto", "Chiudi", within=25)
    # All of it above Android's bar: what goes on under it is not read.
    lines = lambda: [one for names, box in screen() if len(box) == 4 and box[3] < BAR for one in names]
    says = lambda start, *inside: any(one.startswith(start) and all(part in one for part in inside) for one in lines())
    if not wait("Annulla", "Sostituisci", within=20) or not on_screen(lambda: says("Siti, contatti e altre scorciatoie", "non ci sono: 1.", "si rimettono dalla loro app."), 20):
        raise Wrong(f"one of the copy can't be brought here, and the question does not say so. On the screen: {words()}")
    if says("App della copia che qui non ci sono"):
        raise Wrong(f"no app of the copy is missing here, and the question says that some are. On the screen: {words()}")
    picture("pin-copy-asks")
    wanted = json.loads(json.dumps(before))
    wanted["home"]["tiles"] = [tile for tile in wanted["home"]["tiles"] if tile.get("app") != contact]
    saves(lambda: find("Sostituisci") and tap("Sostituisci"), lambda saved: saved == wanted, "the Home of the copy, without the one that only its app can put back")
    # One answer, all that there is to say of it one thing after the other: how many did not come, and not that all did.
    answer = "Fatto. Siti, contatti e altre scorciatoie", "non sono arrivati con la copia: 1.", "Si rimettono dalla loro app."
    on_screen(lambda: says(*answer), 20)
    picture("pin-copy-says")
    if not says(*answer) or says("Fatto", "tutto come nella copia"):
        raise Wrong(f"it is back but for one, and the page does not say so, or says that all of it is, or that apps are missing: {[one for one in lines() if one.startswith('Fatto')]}")
    back = {pin_id(key) for key in actions}
    if not until(lambda: counted(PHONE_SETTINGS[1]) == back and not counted(CONTACTS[1]), 40):
        raise Wrong(f"the action that came with the copy is not pinned again, or something else is: Android counts {counted()}")
    if not until(lambda: set(pin_kept()[0]) == set(actions), 20):
        raise Wrong(f"myGlass does not keep the name and the picture of what came back, and of that alone: {pin_kept()}")
    home()
    label = pin_kept()[0][actions[0]].get("label")
    if not wait("Cerca", of_app(label, PHONE_SETTINGS[0]), within=20) or find(HIM) or find(PERSON):
        raise Wrong(f"the Home does not show {label} without {PERSON}. On the screen: {words()}")
    picture("pin-copy-home")
    measured = shape_of()
    return f"{name}: {label} came back, in a Home of {measured['cols']} by {measured['rows']} as the copy has it, and one of {CONTACTS[0]} is to be put back from there"


def pin_spared():
    """Settings that can't be read when myGlass starts, or not all of them, take the Home away or a part of it: its
    shortcuts are on it no more, and no hand took them away. Told what the Home holds then, Android would forget for
    good somebody of the address book, whom it has only for as long as he is pinned, and no copy could bring him back.
    With the two that the copy of the check before names on the Home again, and their tiles written so that they can't
    be read, myGlass starts without them: Android still counts both, myGlass keeps them aside with their names and their
    pictures, and the Home shows neither. Put back, that copy finds nothing that it can't bring: both are in their
    places, kept as the others are, and the one of the address book opens."""
    home()
    copies = adb("shell", "ls /sdcard/Download/myGlass-*.zip").split()
    if len(copies) != 1:
        raise Unseen(f"the check before did not leave one copy to put back: {copies}")
    name = copies[0].rpartition("/")[2]
    try:
        with zipfile.ZipFile(io.BytesIO(subprocess.run(["adb", "exec-out", "cat", copies[0]], capture_output=True, timeout=60).stdout)) as inside:
            copied = json.loads(inside.read("settings.json"))
    except (OSError, KeyError, ValueError, zipfile.BadZipFile, subprocess.TimeoutExpired) as wrong:
        raise Unseen(f"the copy of the check before can't be read from here: {wrong}")
    add_asked()
    home()
    before = settings()
    both = pins(before)
    # The address book gives the same person the same id: the one that is asked for again is the one of the copy.
    if len(both) != 2 or sorted(both) != sorted(pins(copied)):
        raise Unseen(f"the Home does not have the two that the copy names, but {both}, and the copy {pins(copied)}")
    action = next(key for key in both if key.startswith(f"{PHONE_SETTINGS[1]}/"))
    named = of_app(pin_kept()[0].get(action, {}).get("label"), PHONE_SETTINGS[0])
    broken = json.loads(json.dumps(before))
    mine = [tile for tile in broken["home"]["tiles"] if tile.get("app") in both]
    if len(mine) != 2 or not (find(HIM) and find(named)):
        raise Unseen(f"they are not in two tiles of their own, or they are not seen on the Home as {HIM} and {named}. On the screen: {words()}")
    # A column that is no number: such a tile can't be read, and the rest of the file can.
    for tile in mine:
        tile["col"] = "nowhere"
    pictures, android = sorted(pin_kept()[1]), {(key.partition("/")[0], pin_id(key)) for key in both}
    start_with(broken)
    home()
    spared = lambda: all(pin_kept()[0].get(key, {}).get("spared") is True for key in both)
    if not until(spared, 40):
        raise Wrong(f"their tiles could not be read, and they are not kept aside. Android counts {counted()}, myGlass keeps {pin_kept()}")
    # Once they are kept aside Android has been told all there was to tell: it is asked a little later too.
    time.sleep(5)
    if set(counted()) != android or not spared() or sorted(pin_kept()[1]) != pictures:
        raise Wrong(f"their tiles could not be read, and Android was told to forget one, or a picture is gone: Android counts {counted()}, myGlass keeps {pin_kept()}")
    if find(HIM) or find(PERSON) or find(named) or not find("Cerca"):
        raise Wrong(f"their tiles could not be read, and the Home still shows one, or is not there. On the screen: {words()}")
    picture("pin-spared-without")
    look()
    unfold(COPY, "Importa")
    pick_file("Importa", name)
    go(lambda: find(name) and tap(name), "Aspetto", "Chiudi", within=25)
    if not wait("Annulla", "Sostituisci", within=20):
        raise Wrong(f"the copy was chosen, and the card does not ask before it puts it back. On the screen: {words()}")
    if any(one.startswith("Siti, contatti e altre scorciatoie") for names, box in screen() if len(box) == 4 and box[3] < BAR for one in names):
        raise Wrong(f"Android still has both of those that the copy names, and the question says that some can't be brought. On the screen: {words()}")
    picture("pin-spared-asks")
    saves(lambda: find("Sostituisci") and tap("Sostituisci"), lambda saved: saved.get("home") == copied.get("home"), "the Home of the copy, with the two that were spared")
    kept_again = lambda: set(pin_kept()[0]) == set(both) and not any(record.get("spared") for record in pin_kept()[0].values())
    if not until(lambda: set(counted()) == android and kept_again(), 40):
        raise Wrong(f"the copy put them back on the Home, and they are not pinned and kept as the others are: Android counts {counted()}, myGlass keeps {pin_kept()}")
    home()
    if not wait("Cerca", HIM, named, within=20):
        raise Wrong(f"the copy put them back, and the Home does not show {HIM} and {named}. On the screen: {words()}")
    picture("pin-spared-back")
    to_card("Back with the copy", on(HIM))
    return f"{HIM} and {named}, with {name}"


def pin_locked():
    """A Home that is locked, and what the apps put on it. The lock is against a finger that moves something or takes it
    away by mistake; what is asked for and answered with a yes is no mistake. With Aggiungi in the panel somebody of the
    address book is on the locked Home, in a place that was free, and nothing else has moved: the Home is still locked,
    and is not being changed. Held, it has the menu of a locked Home: whose it is and the line that unlocks, and nothing
    that would change the Home. The actions of an app are still in its menu there. One that is held and moved is not in
    the fingers: nothing goes on the Home, and the menu stays; a touch starts it, as it does anywhere. The line that says
    so unlocks."""
    home()
    if pins(of=CONTACTS[1]):
        # Asked for again here: the one that the checks before this left goes first, from its menu, as a hand takes it away.
        held_menu(HIM, "Rimuovi dalla Home", fault=Unseen)
        saves(lambda: find("Rimuovi dalla Home") and tap("Rimuovi dalla Home"), lambda saved: not pins(saved, CONTACTS[1]), "a Home without what the address book had put there")
        if not until(lambda: not counted(CONTACTS[1]), 30):
            raise Unseen(f"it was taken away from the Home, and Android still counts it: {counted()}")
    first = settings()
    if first.get("locked") or not wait("Cerca", PHONE_SETTINGS[0]):
        raise Unseen(f"the Home is locked already, or {PHONE_SETTINGS[0]} is not on its first page. On the screen: {words()}")
    start_with(first | {"locked": True})
    home()
    before = settings()
    if before.get("locked") is not True:
        raise Unseen("the lock that was written by hand is not the one that myGlass has")
    key = add_asked()
    now = settings()
    tile = next((tile for tile in now["home"]["tiles"] if tile.get("app") == key), None)
    if not tile or [one for one in now["home"]["tiles"] if one is not tile] != before["home"]["tiles"] or now["home"].get("dock") != before["home"].get("dock"):
        raise Wrong(f"asked for on a locked Home and answered with a yes, it is not in a tile of its own, or the rest of the Home changed: {tile}")
    if now.get("locked") is not True:
        raise Wrong(f"what was added with a yes unlocked the Home: the lock is saved as {now.get('locked')}")
    with moving(1):
        touch("keyevent", "KEYCODE_HOME")
        time.sleep(6)
    if not wait("Cerca", HIM, within=20) or find("Fine"):
        raise Wrong(f"it is on page {tile.get('page', 0) + 1} of a locked Home, and back from the app that asked it is not in view, or the Home is being changed. On the screen: {words()}")
    picture("pin-locked-home")
    changing = lambda: [text for text in ("Modifica Home", "Rimuovi dalla Home", "Metti in una cartella") if find(text)]
    held_menu(HIM, LOCKED, f"Info su {CONTACTS[0]}")
    if changing():
        raise Wrong(f"the menu of a shortcut on a locked Home has {' and '.join(changing())}")
    go(lambda: touch("keyevent", "KEYCODE_BACK"), "Cerca", HIM)

    held_menu(PHONE_SETTINGS[0], "Informazioni app", LOCKED)
    usual = {"Informazioni app", "Disinstalla", LOCKED}
    actions = lambda: [(name, box) for name, box in menu_rows() if name not in usual]
    if not on_screen(actions, 20):
        if actions_of(PHONE_SETTINGS[1]):
            raise Wrong(f"Android has actions of {PHONE_SETTINGS[0]}, {actions_of(PHONE_SETTINGS[1])}, and on a locked Home its menu has none: {[name for name, _ in menu_rows()]}")
        raise Unseen(f"{PHONE_SETTINGS[0]} has no actions on this emulator")
    if changing():
        raise Wrong(f"the menu of an app on a locked Home has {' and '.join(changing())}")
    picture("pin-locked-menu")
    label, box = actions()[0]
    start = centre(box)
    carry(start, (start[0] + dp(70), start[1] - dp(170)), at=lambda _: snap("pin-locked-carried"))
    if settings() != now:
        raise Wrong(f"{label} was held in the menu of a locked Home and moved, and something changed: the Home has {pins()}, and its lock is {settings().get('locked')}")
    if not wait(LOCKED, label, within=10) or find("Fine"):
        raise Wrong(f"{label} was held in the menu of a locked Home and moved: the menu is not there any more, or the Home is being changed. On the screen: {words()}")
    adb("shell", "am", "force-stop", PHONE_SETTINGS[1])
    for _ in range(3):
        on(label)()
        if until(lambda: front() == PHONE_SETTINGS[1], 15):
            break
    else:
        raise Wrong(f"a touch on {label}, in the menu of a locked Home, did not open {PHONE_SETTINGS[0]}. In front: {front()}. On the screen: {words()}")
    home()
    if settings() != now:
        raise Wrong(f"{label} was started from the menu of a locked Home, and something changed: the Home has {pins()}")
    unlock()
    return f"{PERSON} added to a locked Home with a yes, on page {tile.get('page', 0) + 1}; {label} of {PHONE_SETTINGS[0]} not carried out of its menu, and started by a touch"


def pin_themes():
    """Pictures of what the apps put on the Home: somebody of the address book beside the apps, and the actions of an app
    written by hand, in the dock, in a folder with an app, and on the page if there is a third. The Home, the menu of the
    app with its actions, and the panel over the app that asks: under a light theme, a dark one, one with white panels
    and Monokai, and with icons of glass, square and round. Then the Home with icons that are pictures in the shapes
    that are not square, where the small icon of the app hangs over an edge that is not there; somebody with a long
    name, in the panel and under the icon; and the panel with the largest letters that Android has, and over the
    address book lying on its side."""
    a_person()
    home()
    contact = add_asked()
    saved = settings()
    first = saved["home"]
    actions = [f"{PHONE_SETTINGS[1]}/shortcut:{id}#0" for id in actions_of(PHONE_SETTINGS[1])][:3]
    apps = {tile["app"].split("/")[0]: tile for tile in first["tiles"] if tile.get("app") and "/shortcut:" not in tile["app"] and not tile.get("page")}
    known = PHONE_SETTINGS[1], CONTACTS[1], CALENDAR[1], FILES[1], CLOCK[1], GALLERY[1]
    spare = [tile for package, tile in apps.items() if package not in known]
    if GALLERY[1] not in apps or CLOCK[1] not in apps or not spare or len(first.get("dock", [])) < 3:
        raise Unseen(f"the first Home is not the one that these pictures are laid on: {sorted(apps)}, {first.get('dock')}")
    first["tiles"] = [tile for tile in first["tiles"] if tile.get("app") != contact]
    apps[GALLERY[1]]["app"] = contact
    for at, action in enumerate(actions):
        if at == 0:
            first["dock"][2] = action
        elif at == 1:
            clock = apps[CLOCK[1]]
            clock["folder"] = {"apps": [clock.pop("app"), action], "name": "Insieme"}
        else:
            spare[0]["app"] = action
    looks = (("light", {}), ("dark", {}), (PAPER, {}), ("monokai", {}), ("light", {"icons": "glass"}), ("dark", {"icons": "glass", "iconShape": "circle"}))
    for number, (id, more) in enumerate(looks):
        name = f"pin-themes-{id}" + ("-glass" if more else "")
        start_with(saved | {"theme": id} | more)
        home()
        if not until(lambda: all(key in pin_kept()[0] for key in actions), 40):
            raise Wrong(f"the actions written on the Home are not kept by myGlass: {list(pin_kept()[0])}, of {actions}")
        if not wait("Cerca", HIM, within=20):
            raise Wrong(f"under {id} {PERSON} is not on the Home. On the screen: {words()}")
        picture(name)
        # Not under the theme with white panels: its icons are of glass, as those of Monokai.
        if number != 2:
            held_menu(PHONE_SETTINGS[0], "Informazioni app", fault=Unseen)
            picture(f"{name}-menu")
            touch("keyevent", "KEYCODE_BACK")
        asked_for()
        picture(f"{name}-panel")
        go(lambda: find(NO) and tap(NO), PERSON, "More options")
    for shape in ("circle", "drop", "hexagon"):
        start_with(saved | {"theme": "light", "icons": "colour", "iconShape": shape})
        home()
        if not wait("Cerca", HIM, within=20):
            raise Wrong(f"with icons cut as a {shape} {PERSON} is not on the Home. On the screen: {words()}")
        picture(f"pin-themes-light-{shape}")
    # What follows is only to be looked at: where the address book can't be brought to ask, there is no picture.
    seen_too = []

    def also(what, look):
        try:
            look()
            seen_too.append(what)
        except Unseen as missed:
            seen_too.append(f"without {what} ({missed})")

    def long_name():
        # Under the theme and with the icons that a new phone has. The page is full: it is on the next one, where the
        # Home is when it is back.
        start_with(saved | {"theme": "light"})
        home()
        a_person(LONG_NAME)
        asked_for(LONG_NAME)
        picture("pin-themes-long-panel")
        saves(lambda: find(ADD) and tap(ADD), lambda now: len(pins(now, CONTACTS[1])) == 2, "the one with a long name that the address book asked to have on the Home")
        # As pin-added goes back to the Home, which shows where it is.
        with moving(1):
            touch("keyevent", "KEYCODE_HOME")
            time.sleep(6)
        if not wait("Cerca", of_app(LONG_NAME, CONTACTS[0]), within=25):
            raise Wrong(f"{LONG_NAME} was added, and back on the Home it is not in view with all of its name. myGlass keeps {pin_kept()[0]}. On the screen: {words()}")
        picture("pin-themes-long")

    def panel(name, change, back, lying=False):
        adb("shell", change)
        try:
            if lying:
                # The card of a person lets the window behind it show, and lies as that one does. The Home never lies
                # on its side; the list of the address book does.
                adb("shell", "am", "start", "-W", "-a", "android.intent.action.MAIN", "-c", "android.intent.category.LAUNCHER", "-p", CONTACTS[1])
                time.sleep(4)
            asked_for()
            picture(f"pin-themes-{name}-panel")
            if find(NO):
                tap(NO)
            taken = (OUT / f"pin-themes-{name}-panel.png").read_bytes()
            if lying and (len(taken) < 24 or int.from_bytes(taken[16:20], "big") < int.from_bytes(taken[20:24], "big")):
                raise Unseen("the address book did not lie on its side, and the picture is of the panel upright")
        finally:
            adb("shell", back)
            time.sleep(3)

    also("a long name", long_name)
    also("the panel with large letters", lambda: panel("large", "settings put system font_scale 2.0", "settings put system font_scale 1.0"))
    also("the panel over an app on its side", lambda: panel("side", "settings put system accelerometer_rotation 0; settings put system user_rotation 1", "settings put system user_rotation 0", lying=True))
    return f"With {len(actions)} actions of {PHONE_SETTINGS[0]}; and {', '.join(seen_too)}"


# What a real browser asks to have on the Home. The one of the emulator is a test of WebView and has no menu: this is of
# the family of the one that GrapheneOS has, for the processor of the emulator, and each time the newest. It comes from the
# network, so its group is only for who asks for it by name (BY_NAME). The two pages that it puts on the Home are ours, and
# this machine gives them to it: see sites.py.
BROWSER = "https://github.com/uazo/cromite/releases/latest/download/x64_ChromePublic.apk"
# How its menu calls the row that asks for a place on the Home: “Install and create shortcut” in Chromium 153, and “Add to
# Home screen” or “Install app” before. Then what is pushed in its windows, for a shortcut and to install a web app, the last
# one first: that one may have for its title what is pushed in the one before it.
FOR_THE_HOME = r"(?i)home screen$|^install|schermata home$"
AS_SITE, AS_APP = ("Add", "Create", "Create shortcut"), ("Add", "Install", "Create", "Create shortcut")
# What a browser that was never opened may ask before it lets anybody in, by the answer that gives it the least.
NOTHING_MORE = ("Use without an account", "No thanks", "Not now", "Maybe later", "Skip", "Don’t allow", "Continue to site", "Accept & continue", "Continue", "Got it", "OK",
                "Done")
# Behind an icon that has an outline of its own, as IconArt.kt has it.
PLATE = 0xF2, 0xF4, 0xF7


def parts():
    """All that uiautomator has of the screen, for who needs more than words and boxes: each thing as ui.dump() has it, with
    its box in numbers. find() and words() go by the same look. All of it is kept: what a browser has on its screens
    changes with its versions, and it says why a check did not get where it had to."""
    global seen
    for _ in range(4):
        found = [node | {"box": list(map(int, re.findall(r"\d+", node.get("bounds", ""))))} for node in ui.dump()]
        seen = [({node.get("text", ""), node.get("content-desc", "")} - {""}, node["box"]) for node in found]
        if found and not close_window():
            break
    found = [node for node in found if len(node["box"]) == 4]
    lines = "".join(" ".join([node.get("resource-id") or node.get("class", ""), str(node["box"]), *(key for key in ("clickable", "scrollable", "checked") if node.get(key) == "true"),
                              *(["disabled"] if node.get("enabled") == "false" else []), *(repr(node[key]) for key in ("text", "content-desc") if node.get(key))]) + "\n" for node in found)
    if lines != web.get("screen"):
        web["screen"] = lines
        with (OUT / "browser-screens.txt").open("a") as file:
            file.write(f"--- {time.strftime('%H:%M:%S')}\n{lines}")
    return found


def its_menu(found):
    """Among these things of the screen, the button that opens the menu of the browser: by its id, or by what it says to
    who can't see it."""
    return next((node["box"] for node in found if node.get("package") == web["package"] and (
        node.get("resource-id", "").endswith("/menu_button") or re.match("Customi[sz]e and control|More options", node.get("content-desc", "")))), None)


def to_push(ways, found):
    """Where the first of these words is among these things of the screen, on something of the browser that can be pushed:
    not where a window has it for its title. What can be pushed is around the words, and not as large as the screen."""
    mine = [node for node in found if node.get("package") == web["package"] and node.get("enabled") != "false"]
    holds = [node["box"] for node in mine if node.get("clickable") == "true" and node["box"][3] - node["box"][1] < 500]
    for way in ways:
        for node in mine:
            x, y = centre(node["box"])
            if way.lower() in (node.get("text", "").lower(), node.get("content-desc", "").lower()) and any(box[0] <= x <= box[2] and box[1] <= y <= box[3] for box in holds):
                return x, y
    return None


@contextmanager
def browsing(name):
    """Whatever comes of it, what the browser did meanwhile is kept: what it asked for of the pages, and what Android wrote
    of it."""
    since, at = time.monotonic(), clock()
    try:
        yield
    finally:
        asked = [f"{when - since:6.1f} s  {path} {' '.join(f'{key}={value}' for key, value in more.items())}".rstrip() for when, path, more in web["sites"].asked if when >= since]
        log = written(at, rf"{re.escape(web['package'])}| cr_|chromium *:|ShortcutService|PinActivity")
        (OUT / f"{name}-browser.txt").write_text("\n".join([*asked, "", log]))


def answers(first=()):
    """Whether the browser asks something of its own, or Android does about it: it is answered, with a picture of it. With one
    of NOTHING_MORE, if it is there. If not, and these are the things of a screen that the browser may have the [first] time,
    which has pages that are not known here: with the first of what there is to choose, and then with the last button."""
    to = next((find(text) for text in NOTHING_MORE if find(text)), None)
    if not to and not its_menu(first):
        mine = [node for node in first if node.get("package") == web["package"] and node.get("clickable") == "true" and node.get("enabled") != "false"]
        choices, buttons = ([node for node in mine if node.get("class", "").endswith(kind)] for kind in (".RadioButton", ".Button"))
        if choices and not any(node.get("checked") == "true" for node in choices):
            to = choices[0]["box"]
        elif buttons:
            to = buttons[-1]["box"]
    if to:
        web["questions"] = web.get("questions", 0) + 1
        snap(f"browser-question-{web['questions']}", 3)
        touch("swipe", *centre(to) * 2, 60)
        time.sleep(2)
    return bool(to)


def to_site(page):
    """The browser on one of our pages, which is opened there as a link in another app opens it, and says to the server that
    it is loaded. If it does not get there, it is closed and opened again."""
    for again in (False, True):
        if again:
            adb("shell", "am", "force-stop", web["package"])
        since = time.monotonic()
        adb("shell", "am", "start", "-a", "android.intent.action.VIEW", "-c", "android.intent.category.BROWSABLE",
            "-d", f"http://localhost:{sites.PORT}/{page}/", "-p", web["package"])
        while time.monotonic() - since < 100:
            found = parts()
            if not answers(found) and its_menu(found) and web["sites"].said(page, since):
                return
    asked = [path for when, path, _ in web["sites"].asked if when >= since]
    raise Unseen(f"the browser did not get to the page {page}, and asked this machine for {asked or 'nothing'}. In front: {front()}. On the screen: {words()}")


def to_its_row(name):
    """The menu of the browser, and in it the row that asks for a place on the Home, which may be farther down than what is
    in sight. A browser has that row only when Android finds who answers for the Home: without it, that is what went
    wrong. The first menu that the browser shows after it starts seldom goes with a finger, twice in eighteen, and the later
    ones do, eleven times in twelve: one whose list stays where it is gets closed and opened again."""
    for last in (False, False, True):
        rows = []
        button = its_menu(parts())
        if not button:
            answers()
            continue
        touch("swipe", *centre(button) * 2, 60)
        # The menu is a window of its own, and uiautomator then sees nothing else.
        until(lambda: not its_menu(parts()), 15)
        for _ in range(8):
            found = parts()
            row = next((node for node in found if node.get("package") == web["package"] and re.search(FOR_THE_HOME, node.get("text", ""))), None)
            now = [node["text"] for node in found if node.get("text")]
            lists = [node["box"] for node in found if node.get("scrollable") == "true"]
            # One that the end of the list cuts is brought up, to be seen whole. If it can't be, it is touched as it is.
            if row and (not lists or row["box"][3] < lists[0][3] or now == rows and last):
                snap(f"{name}-menu", 3)
                return touch("swipe", *centre(row["box"]) * 2, 60)
            if its_menu(found) or not lists or now == rows:
                break
            rows, (left, top, right, bottom) = now, lists[0]
            touch("swipe", (left + right) // 2, bottom - (bottom - top) // 6, (left + right) // 2, top + (bottom - top) // 6, 1200)
            time.sleep(1)
        snap(f"{name}-menu", 3)
        # Only over the menu: on the page this button leaves it.
        if not its_menu(parts()):
            touch("keyevent", "KEYCODE_BACK")
            until(lambda: its_menu(parts()), 15)
    if "PinActivity" not in adb("shell", "cmd", "package", "query-activities", "--brief", "-a", "android.content.pm.action.CONFIRM_PIN_SHORTCUT", "-p", APP):
        raise Wrong("Android finds nothing in myGlass that answers an app which asks for a place on the Home")
    raise Unseen(f"the menu of the browser has no row for the Home: {rows or 'it did not open'}. On the screen: {words()}")


def asks_home(page, name, ways, called=None):
    """What a person does to have a page on the Home: the row in the menu of the browser, then what its windows have to
    push, until the panel of myGlass is over it. There is a picture of each of them. In the field for the name, where there
    is one, another is written if it is to be [called] so. What the browser has in that field in the end, or None."""
    to_site(page)
    snap(f"{name}-page", 3)
    before, more, at = on_phone(), set(), clock()
    to_its_row(name)
    given, windows, written_anew, pushed, begun = None, 0, 0, (None, 0), time.monotonic()
    while not more and time.monotonic() - begun < 150:
        found = parts()
        if find(PANEL[0]) and find(ADD):
            return given
        field = next((node for node in found if node.get("class", "").endswith("EditText") and node.get("package") == web["package"] and "url" not in node.get("resource-id", "")), None)
        if field:
            given = field.get("text", "")
            if called and given != called:
                written_anew += 1
                if written_anew > 3:
                    raise Unseen(f"the browser has “{given}” for the name, where “{called}” was written")
                touch("swipe", *centre(field["box"]) * 2, 60)
                time.sleep(1)
                touch("keyevent", "KEYCODE_MOVE_END", *["KEYCODE_DEL"] * (len(given) + 1))
                type_in(called)
                continue
        way = to_push(ways, found)
        # Not twice at once on the same thing: when its window is slow to go, the second touch falls on what comes after it.
        # If that is the panel of myGlass, it is a touch outside of it, and closes it.
        if way and (way != pushed[0] or time.monotonic() - pushed[1] > 20):
            windows += 1
            snap(f"{name}-window-{windows}", 3)
            touch("swipe", *way * 2, 60)
            pushed = way, time.monotonic()
            time.sleep(2)
        elif not way and not answers():
            if field and writing():
                # The keyboard is over it.
                touch("keyevent", "KEYCODE_BACK")
            more = on_phone() - before
    if written(at, r"wm_create_activity.*PinActivity"):
        raise Wrong(f"the browser asked for a place on the Home, and the panel of myGlass is not over it. In front: {front()}. On the screen: {words()}")
    raise Unseen((f"the browser put the page on the phone as an app of its own, {', '.join(more)}, and asked the Home for nothing" if more else
                  f"after {windows} of its windows the browser asked the Home for nothing") + f". In front: {front()}. On the screen: {words()}")


def on_phone():
    """The packages that Android has."""
    return set(re.findall(r"package:(\S+)", adb("shell", "pm", "list", "packages")))


def given_for(key, name):
    """What Android has of something on the Home that its app asked for: the name, and the picture as the app gave it, with
    whether it is one to be cut to any shape. The picture is kept, to be looked at."""
    found = []

    def saved():
        # The picture is written a moment after the shortcut is pinned.
        part = re.search(rf"ShortcutInfo \{{id={re.escape(pin_id(key))}, flags=\S+ \[([^\]]*)\].*?shortLabel=(.*?), resId=.*?bitmapPath=(\S+?), iconUri=", adb("shell", "dumpsys", "shortcut"), re.S)
        found[:] = part.groups() if part else []
        return found and found[2] != "null"

    if not until(saved, 30):
        raise Unseen(f"Android does not say which picture it has for what is on the Home: {found}")
    marks, label, path = found
    data = subprocess.run(["adb", "exec-out", "cat", path], capture_output=True, timeout=60).stdout
    (OUT / f"{name}-given.png").write_bytes(data)
    try:
        return label, (sites.points(data), "Ic-a" in marks)
    except (ValueError, IndexError, struct.error, zlib.error) as wrong:
        raise Unseen(f"the picture that Android has can't be read from here: {wrong}")


def tile_colour(wide, high, points):
    """The colour of a picture that is already a tile, or a disc, of one colour, as ownColour in Ground.kt finds it; None for
    another. Along four lines an eighth of its side inside its edges most of it is there, and nearly all of that is the
    colour there is most of; and nothing is missing of the disc that touches those lines. It is looked at 192 points wide,
    as IconArt.kt looks at an icon."""
    side, inset = 192, 192 // 8

    def at(x, y):
        return points[y * high // side][x * wide // side * 4:x * wide // side * 4 + 4]

    frame = [at(x, y) for i in range(inset, side - inset) for x, y in ((i, inset), (i, side - 1 - inset), (inset, i), (side - 1 - inset, i))]
    seen = [point for point in frame if point[3] >= 0x80]
    if not seen:
        return None
    # Close colours count as one, by what they have in the upper half of each number, and what they are as one is the middle.
    alike = {}
    for point in seen:
        alike.setdefault((point[3], *(one & 0xF0 for one in point[:3])), []).append(point)
    most = max(alike.values(), key=len)
    colour = [(sum(point[i] for point in most) + len(most) // 2) // len(most) for i in range(3)]
    even = sum(max(abs(one - other) for one, other in zip(point, colour)) <= 24 for point in seen)
    middle = (side - 1) / 2
    disc = [at(x, y)[3] >= 0x80 for y in range(side) for x in range(side) if (x - middle) ** 2 + (y - middle) ** 2 <= (middle - inset) ** 2]
    whole = sum(disc) >= 0.995 * len(disc)
    return colour if len(seen) >= 0.6 * len(frame) and even >= 0.9 * len(seen) and whole else None


def as_given(where, rows, given):
    """The icon that these [pixels] are of is the picture that its app gave, drawn as IconArt.kt draws one in the first shape:
    a picture to be cut to any shape has a quarter of what is seen of it out of sight on each side; one that is already a
    tile of one colour is a fifth larger than the icon, and its colour goes on to the edge; one with an outline of its own
    is on a light plate, 0.72 as large. A tile of more colours and a disc are drawn in other ways, and our pages give
    neither. And at the bottom right, where that picture was, there is something else: the small icon of the app. Points
    near an edge pass for either side of it, and the box may be a little off."""
    (wide, high, points), cut = given
    own = None if cut else tile_colour(wide, high, points)
    side, (start, size, ground) = len(rows), (-0.25, 1.5, PLATE) if cut else (-0.1, 1.2, own) if own else (0.14, 0.72, PLATE)

    def wanted(u, v):
        x, y = (u - start) / size, (v - start) / size
        if not (0 <= x < 1 and 0 <= y < 1):
            return ground
        *colour, solid = points[int(y * high)][int(x * wide) * 4:int(x * wide) * 4 + 4]
        return [behind + (one - behind) * solid / 255 for one, behind in zip(colour, ground)]

    def share(spots, across, down):
        """How many of these points are of a colour that the picture has there."""
        same = 0
        for u, v in spots:
            at = (int(u * side) + across) * 4
            now = rows[int(v * side) + down][at:at + 3]
            same += any(all(abs(one - other) <= 40 for one, other in zip(now, wanted(u + right, v + low))) for right, low in ((0, 0), (0.012, 0), (-0.012, 0), (0, 0.012), (0, -0.012)))
        return same / len(spots)

    # Not the outline, which the light is on.
    grid = [(u / 40, v / 40) for u in range(41) for v in range(41) if (u - 20) ** 2 + (v - 20) ** 2 <= 18 ** 2]
    most = 0
    for across, down in sorted(((across, down) for across in range(-6, 7, 3) for down in range(-6, 7, 3)), key=lambda off: abs(off[0]) + abs(off[1])):
        same = share([(u, v) for u, v in grid if u < 0.6 or v < 0.6], across, down)
        if same >= 0.9:
            break
        most = max(most, same)
    else:
        raise Wrong(f"{where}, only {most:.0%} of the icon is the picture that the browser gave for it")
    under = share([(u, v) for u, v in grid if 0.66 <= u <= 0.8 and 0.66 <= v <= 0.8], across, down)
    if under > 0.6:
        raise Wrong(f"{where}, the icon has not the small one of the browser at its corner: {under:.0%} of the picture is seen there")


def square(middle, side):
    """The box of so many pixels a side around a point."""
    left, top = middle[0] - side // 2, middle[1] - side // 2
    return left, top, left + side, top + side


def its_icon(name):
    """The [pixels] of the icon in the tile with that name, on a page of the Home: as wide as 0.68 of its cell, see Fit.kt."""
    box = find(name)
    return pixels(square(icon_in(box), round(0.68 * (box[2] - box[0]))))


def put_there(page, name, ways, called=None):
    """A page of ours asked for from the browser, and a yes to the panel of myGlass. The panel says its name and whose it
    is, with the picture that the browser gave; then it is on the Home, in a tile of its own, and nothing else there has
    changed. Its key, its name, and that picture."""
    mine, first = pins(of=web["package"]), settings().get("home", {})
    given = asks_home(page, name, ways, called)
    names = [given] if given else [sites.SITE] if page == "site" else [sites.APP, sites.APP_WHOLE]
    whose = f"Da {web['label']}"
    label = next((one for one in names if wait(one, NO, ADD, whose, within=5)), None)
    if not label:
        raise Wrong(f"the panel does not say “{' or '.join(names)}”, or not “{whose}”. On the screen: {words()}")
    picture(f"{name}-panel")
    # As PinActivity.kt lays them out: the icon, 60 dp wide, then 14 dp, and what is written beside its middle.
    asked = pixels(square((find(label)[0] - dp(44), (find(label)[1] + find(whose)[3]) // 2), dp(60)))
    saves(lambda: find(ADD) and tap(ADD), lambda saved: len(pins(saved, web["package"])) == len(mine) + 1, "what the browser asked to have on the Home")
    if not until(lambda: front() == web["package"], 20):
        raise Wrong(f"once it was added, the browser that asked is not in front again, but {front()}. On the screen: {words()}")
    key, now = next(key for key in pins(of=web["package"]) if key not in mine), settings()["home"]
    if [tile for tile in now["tiles"] if tile.get("app") != key] != first.get("tiles") or now.get("dock") != first.get("dock"):
        raise Wrong("with it the rest of the Home changed, or it is not in a tile of its own")
    if not until(lambda: pin_id(key) in counted(web["package"]), 20):
        raise Wrong(f"it is on the Home, and Android does not count it as pinned by myGlass, but: {counted()}")
    short, drawing = given_for(key, name)
    if not until(lambda: pin_kept()[0].get(key, {}).get("label") == label == short, 20):
        raise Wrong(f"the browser calls it “{short}”, the panel “{label}”, and myGlass keeps {pin_kept()[0].get(key)}")
    as_given("In the panel", asked, drawing)
    return key, label, drawing


def back_with(name, *asked):
    """The Home, back with its button and with its movements, as on a phone: it is on the page where these are, each with its
    name, its picture and the mark of the browser."""
    with moving(1):
        touch("keyevent", "KEYCODE_HOME")
        time.sleep(6)
    mine = [of_app(label, web["label"]) for _, label, _ in asked]
    if not wait("Cerca", *mine, within=25):
        raise Wrong(f"back on the Home from the browser, {' and '.join(mine)} is not in view. On the screen: {words()}")
    picture(name)
    for one, (_, _, drawing) in zip(mine, asked):
        as_given(f"On the Home, for {one}", its_icon(one), drawing)


def opens_site(where, name, touch_it, page):
    """A touch that must open the browser on that page. The browser was left on another one, and is closed first: what is
    there after is what this touch opened. What the page then says of itself. All that a Home does is to ask Android for
    what the browser wants opened: if it did, and no page comes, that is not its fault."""
    adb("shell", "am", "force-stop", web["package"])
    since, at = time.monotonic(), clock()
    for _ in range(3):
        touch_it()
        if until(lambda: front() == web["package"], 20):
            break
    if not until(lambda: web["sites"].said(page, since), 90):
        began = written(at, rf"START u\d+ .*{re.escape(web['package'])}/")
        if not began or "android.intent.action.MAIN" in began:
            raise Wrong(f"{where}, a touch did not open the browser on the page {page}. Android was asked for: {began.strip() or 'nothing of the browser'}. In front: {front()}. On the screen: {words()}")
        raise Unseen(f"{where}, Android was asked to open what the browser wants, and the page {page} was not loaded. In front: {front()}. On the screen: {words()}")
    picture(name)
    return web["sites"].said(page, since)


def a_browser():
    """Gets a group ready that is about a real browser: it is downloaded, put on the phone, and opened for the first time, on
    a page of ours. Where that can't be, nothing of what follows can be tried, and nothing is said of myGlass."""
    with tempfile.TemporaryDirectory() as folder:
        apk = Path(folder) / "browser.apk"
        try:
            for what, command in (("downloaded", ["curl", "-fsSL", "--retry", "3", "-o", apk, BROWSER]), ("installed", ["adb", "install", apk])):
                done = subprocess.run(command, capture_output=True, text=True, timeout=300)
                if done.returncode:
                    raise NoStart(f"{BROWSER} could not be {what}: {(done.stdout + done.stderr).strip()[-300:]}")
                if what == "downloaded":
                    tool = max(Path(os.environ["ANDROID_HOME"], "build-tools").glob("[0-9]*/aapt2"))
                    said = subprocess.run([tool, "dump", "badging", apk], capture_output=True, text=True, timeout=60).stdout
                    who = re.search(r"package: name='([^']+)' versionCode='[^']*' versionName='([^']*)'", said)
                    label = re.search(r"application-label:'([^']+)'", said)
                    if not who or not label:
                        raise NoStart(f"what {BROWSER} gave is not an app, but {apk.stat().st_size} bytes of something else: {said[:300]}")
                    print(f"{label[1]} {who[2]}, {who[1]}: {apk.stat().st_size / 1e6:.0f} MB", flush=True)
        except subprocess.TimeoutExpired as late:
            raise NoStart(f"{BROWSER}: {late}")
    web.update(package=who[1], version=who[2], label=label[1], sites=sites.Sites())
    threading.Thread(target=web["sites"].serve_forever, daemon=True).start()
    adb("reverse", f"tcp:{sites.PORT}", f"tcp:{sites.PORT}")
    settle(90)
    with browsing("browser-first"):
        try:
            to_site("other")
        except Unseen as missed:
            raise NoStart(str(missed))
    picture("browser-first")


def browser_site():
    """A site that the browser adds to the Home, as any other: the row in its menu, its windows, and the panel of myGlass
    over it, with the title of the page, its icon and the name of the browser. With Aggiungi it is on the Home, drawn from
    that icon, with the small one of the browser. A touch opens the browser on that page."""
    with browsing("browser-site"):
        key, label, drawing = put_there("site", "browser-site", AS_SITE)
        to_site("other")
        back_with("browser-site-home", (key, label, drawing))
        said = opens_site("On the Home", "browser-site-open", on(of_app(label, web["label"])), "site")
        home()
    return f"{web['label']} {web['version']}: “{label}”, a picture of {drawing[0][0]} px {'to be cut to any shape' if drawing[1] else 'with its own outline'}, opened as {said['how']}"


def browser_app():
    """A web app, from the same menu. If the browser makes an app of it, that asks nothing of the Home, and is said. If it
    asks for a place it is there as the site is, by its short name, and a touch opens it with the screen for itself:
    without the bar of the browser."""
    with browsing("browser-app"):
        key, label, drawing = put_there("app", "browser-app", AS_APP)
        to_site("other")
        back_with("browser-app-home", (key, label, drawing))
        said = opens_site("On the Home", "browser-app-open", on(of_app(label, web["label"])), "app")
        bars = [node["resource-id"] for node in parts() if node.get("resource-id", "").endswith(("/url_bar", "/menu_button", "/title_bar"))]
        home()
    if said["how"] != "standalone" or bars:
        raise Unseen(f"“{label}” is on the Home and opens, and the browser gives it as {said['how']}, with {', '.join(bars) or 'no bar of its own'}")
    return (f"“{label}”, a picture of {drawing[0][0]} px {'to be cut to any shape' if drawing[1] else 'with its own outline'}, opened as {said['how']},"
            " without the bar of the browser")


def browser_words():
    """The real browser made the browser of the phone, and no search engine written: where it takes the words of other apps
    (WEB_SEARCH, which Chromium gives to its SearchActivity, that puts them in its own box), the row of the web says only with
    what, and a touch gives them to it, for its own search engine, without a window of Android that asks which of its
    activities: Cromite has two. Where it does not, the row asks for a search engine. The browser of the emulator is the
    browser of the phone again after."""
    role = "android.app.role.BROWSER"
    was = adb("shell", "cmd", "role", "get-role-holders", role).strip()
    takes = web["package"] in takes_words()
    try:
        adb("shell", "cmd", "role", "add-role-holder", role, web["package"], "0")
        if not until(lambda: browser() == web["package"], 10):
            raise Unseen(f"{web['label']} could not be made the browser of the phone: {adb('shell', 'cmd', 'role', 'get-role-holders', role).strip()}")
        with_it = f"Con {web['label']}"
        look_for(NOTHING, ON_WEB, with_it if takes else PICK_ENGINE)
        picture("browser-words-found")
        if not takes:
            raise Unseen(f"{web['label']} {web['version']} takes no words from other apps: the row asks for a search engine, as it should")
        with browsing("browser-words"):
            adb("shell", "am", "force-stop", web["package"])
            at = clock()
            for _ in range(3):
                if find(ON_WEB):
                    touch("swipe", *centre(find(ON_WEB)) * 2, 60)
                if until(lambda: front() == web["package"], 20):
                    break
            else:
                raise Wrong(f"a touch on the row did not open {web['label']}. In front: {front()}. On the screen: {words()}")
            began = written(at, rf"START u\d+ .*{re.escape(web['package'])}")
            if "act=android.intent.action.WEB_SEARCH" not in began:
                raise Wrong(f"{web['label']} opened, and not with the words to look for: Android was asked for {began.strip() or 'nothing of it'}")
            # The words in its box, or in what it says of them, if the screen of the browser can be read then.
            held = []

            def holds():
                held[:] = [n for names, _ in screen() for n in names if NOTHING in n.lower()]
                return bool(held)
            on_screen(holds, 20)
            picture("browser-words-open")
            top = re.search(r"^ *(?:topResumedActivity=|ResumedActivity: )ActivityRecord\{\S+ u\d+ [\w.]+/(\S+)", adb("shell", "dumpsys", "activity", "activities"), re.M)
        activity = re.search(r"cmp=\S+?/(\S+?)[ }]", began)
        shown = (f"with {NOTHING} in its box" if any(n.lower() == NOTHING for n in held)
                 else f"showing “{held[0][:120]}”" if held else "its screen not read")
        return (f"“{with_it}” on the row; WEB_SEARCH to {activity[1] if activity else web['package']}, "
                f"{top[1] if top else 'an activity not read'} in front, {shown}")
    finally:
        adb("shell", "am", "force-stop", web["package"])
        if was and was != web["package"]:
            adb("shell", "cmd", "role", "add-role-holder", role, was, "0")
        home()


def browser_again():
    """Both once more, one after the other and without going back to the Home between the two, each with another name written
    in the window of the browser. For the web app too it is that of a shortcut, as the one that installs it has no field for
    the name. The Home has them, and after a force-stop of myGlass it still does, drawn as they were, and Android counts them.
    The search finds each by its name, and a touch there opens it."""
    with browsing("browser-again"):
        asked = [put_there("site", "browser-again-site", AS_SITE, "Lista della spesa"), put_there("app", "browser-again-app", AS_SITE, "Piante da frutto")]
        to_site("other")
        back_with("browser-again-home", *asked)
        mine = [of_app(label, web["label"]) for _, label, _ in asked]
        was, saved = [its_icon(one) for one in mine], settings().get("home")
        restart()
        home(fault=Wrong)
        for _ in range(3):
            if wait("Cerca", *mine, within=6):
                break
            y = centre(find("Cerca") or (0, 2000, 1080, 2070))[1]
            touch("swipe", 960, y, 120, y, 1500)
        else:
            raise Wrong(f"after a force-stop {' and '.join(mine)} are not on a page of the Home. On the screen: {words()}")
        changed = lambda: max(max(quarters(before, its_icon(one))) for before, one in zip(was, mine))
        if not until(lambda: changed() < 0.04, 30):
            raise Wrong(f"after a force-stop their icons are not drawn as they were: {changed():.3f} of a quarter of one changed")
        picture("browser-again-restart")
        lost = [label for key, label, _ in asked if pin_id(key) not in counted(web["package"]) or key not in pin_kept()[0]]
        if lost or settings().get("home") != saved:
            raise Wrong(f"after a force-stop the Home is another one, or Android or myGlass has no more: {lost}")
        for key, label, _ in asked:
            typed = label.split()[-1][:5].lower()
            look_for(typed, label)
            picture(f"browser-again-found-{typed}")
        said = opens_site("In the results of the search", "browser-again-open", on(asked[-1][1]), "app")
        home()
    return " and ".join(f"“{label}”" for _, label, _ in asked) + f", the second opened as {said['how']}"


# The folders. On the first Home of the emulator the icons are Calendario, Contatti, File and Galleria in a row, and
# Impostazioni, Orologio, Search and TMoble in the next one.

FILES = "File", "com.android.documentsui"
GALLERY = "Galleria", "com.android.gallery3d"
OUT_OF_FOLDER = "Rimuovi dalla cartella"


def folders(saved=None):
    """The folders of the Home, on its pages and in its dock: {the id of the tile: what is saved of it}."""
    first = (saved or settings()).get("home", {})
    return {tile["id"]: tile["folder"] for tile in first.get("tiles", []) if tile.get("folder")} | first.get("dockFolders", {})


def packages(folder):
    """The apps in it by their package, in the order that they have there."""
    return [key.split("/")[0] for key in folder.get("apps", [])]


def tile_of(package):
    """The tile of a page with that app alone, as it is saved, or None."""
    return next((tile for tile in settings()["home"]["tiles"] if (tile.get("app") or "").startswith(f"{package}/")), None)


def cell(tile):
    return [tile.get(side, 0) for side in ("page", "col", "row")] if tile else None


def said(name, count):
    """What a screen reader says of a folder: it is known by that while it is closed."""
    return f"Cartella {name}, {count} app"


def dp(size):
    return round(size * int(re.findall(r"\d+", adb("shell", "wm", "density"))[-1]) / 160)


def icon_in(box):
    """The middle of the icon in the [box] of a tile. On a page, and in a folder, it is over its name; in the dock alone."""
    left, top, right, bottom = box
    alone = bottom - top < 1.1 * (right - left)
    return (left + right) // 2, (top + bottom) // 2 if alone else round(top + dp(7) + 0.34 * (right - left))


def carry(start, *stops, at=lambda number: None, held=1.2, end="UP"):
    """A finger that holds what is at the first point until it can be carried, takes it to each of the others, and stands
    still there while [at] is done with the number of the stop. It leaves from the last. It says three times where it has
    got to: of one that was somewhere else a moment ago Android tells the app where it will be, a little farther on.

    What goes with the finger at once, as the side of a widget does, doesn't have to be [held]. The [end] can also be
    CANCEL: Android takes the touch away."""
    def finger(what, where):
        touch("motionevent", what, *where)
        time.sleep(0.2)

    finger("DOWN", start)
    time.sleep(held)
    for number, stop in enumerate(stops, 1):
        for where in (tuple((a + b) // 2 for a, b in zip(start, stop)), stop, stop, stop):
            finger("MOVE", where)
        time.sleep(1)
        at(number)
        start = stop
    finger(end, start)
    time.sleep(1.5)


def burst(name, count):
    """So many pictures of the screen while something moves on it, one right after the other."""
    for number in range(1, count + 1):
        (OUT / f"{name}-{number}.png").write_bytes(adb("exec-out", "screencap", "-p", binary=True))


def snap(name, tries=8):
    """The screen while something keeps uiautomator from finding it at rest, such as a finger that is down on it."""
    last = None
    for _ in range(tries):
        now = adb("exec-out", "screencap", "-p", binary=True)
        if now == last:
            break
        last = now
        time.sleep(0.6)
    (OUT / f"{name}.png").write_bytes(last or b"")


# The button of that bar that takes back the last thing done to the Home, by what it says to who can't see it.
TAKE_BACK = "Annulla l’ultima modifica"


def undoes():
    """Whether that button has something to take back now, or None if it is not there."""
    return next((node.get("enabled") == "true" for node in ui.dump() if node.get("package") == APP and node.get("content-desc") == TAKE_BACK), None)


def used():
    """The Home as it is used: what was carried around on it leaves it as it is changed."""
    if find("Fine"):
        go(on("Fine"), "Cerca")
    elif not find("Cerca"):
        home()


def open_folder(name, count, *apps):
    used()
    # On a slow machine a touch as short as this one passes for a finger that holds, and what comes is the menu of the folder.
    with no_hold():
        go(on(said(name, count)), name, *apps, fault=Wrong)
    if find(said(name, count)) or find("Cerca"):
        raise Wrong(f"with the folder open the Home is still there for a screen reader. On the screen: {words()}")


def folder_born():
    """An app carried over another. Over its middle the slab of glass of a folder comes out from under it, and goes back
    in when the app is carried on. Let go there, the two are a folder, where the second was, called after what they are."""
    home()
    there = cell(tile_of(CALENDAR[1]))
    start, end = icon_in(find(CLOCK[0])), icon_in(find(CALENDAR[0]))
    # Not on the very middle: nobody does that.
    end = end[0] + dp(9), end[1] + dp(7)
    beside = end[0] + dp(48), end[1]
    carry(start, end, beside, end, at=lambda number: snap(f"folder-born-{number}"))
    made = folders()
    if len(made) != 1:
        raise Wrong(f"an app was let go over the middle of another, and there are {len(made)} folders. On the screen: {words()}")
    id, folder = next(iter(made.items()))
    if packages(folder) != [CALENDAR[1], CLOCK[1]]:
        raise Wrong(f"in the new folder there are {packages(folder)}")
    now = cell(next((tile for tile in settings()["home"]["tiles"] if tile["id"] == id), None))
    if now != there:
        raise Wrong(f"the new folder is at {now}, and the app that was under the other was at {there}")
    if not until(lambda: folders()[id].get("kind") == "tools"):
        raise Wrong(f"a calendar and a clock are both tools, and the folder is saved as {folders()[id]}")
    used()
    if not wait(said("Strumenti", 2)):
        raise Wrong(f"the new folder does not say what it is. On the screen: {words()}")
    left = [name for name in (CALENDAR[0], CLOCK[0]) if find(name)]
    if left:
        raise Wrong(f"{' and '.join(left)} went into the folder, and are still on the Home")


def folder_open():
    """Touched, it opens over the Home with its name and its apps. Back closes it, and so do the Home button and a touch
    outside. An app in it opens as it does from the Home, and back from there the folder is closed."""
    both = CALENDAR[0], CLOCK[0]
    open_folder("Strumenti", 2, *both)
    picture("folder-open-panel")
    ways = (
        ("Back", lambda: touch("keyevent", "KEYCODE_BACK")),
        ("the Home button", lambda: touch("keyevent", "KEYCODE_HOME")),
        ("a touch outside", lambda: touch("swipe", 540, 400, 540, 400, 60)),
    )
    for how, close in ways:
        close()
        if not wait("Cerca", said("Strumenti", 2)) or find(CLOCK[0]):
            raise Wrong(f"{how} did not close the folder. On the screen: {words()}")
        open_folder("Strumenti", 2, *both)
    opens("In the folder", "folder-open-app", on(CLOCK[0]), CLOCK[1])
    if not wait("Cerca", said("Strumenti", 2)) or find(CLOCK[0]):
        raise Wrong(f"back from the app, the Home is not there with the folder closed. On the screen: {words()}")


def folder_fill():
    """An app carried over a folder goes into it, after the others."""
    used()
    carry(icon_in(find(FILES[0])), icon_in(find(said("Strumenti", 2))), at=lambda _: snap("folder-fill-over"))
    inside = [packages(folder) for folder in folders().values()]
    if inside != [[CALENDAR[1], CLOCK[1], FILES[1]]]:
        raise Wrong(f"an app was let go over the folder, and in the folders there are {inside}")
    used()
    if not wait(said("Strumenti", 3)):
        raise Wrong(f"the folder does not say that it has three apps. On the screen: {words()}")


def folder_name():
    """The name of an open folder is touched and written. It is kept also when the screen goes off before it is confirmed;
    and it is there after the end of the process, with the apps."""
    called = lambda name, saved: any(folder.get("name") == name for folder in folders(saved).values())

    def write(before, name):
        for _ in range(3):
            tap(before)
            if until(writing, 8):
                break
        else:
            raise Unseen("the name of the folder was touched, and the keyboard did not come")
        type_in(name)
        snap("folder-name-written", tries=3)

    open_folder("Strumenti", 3, FILES[0])
    write("Strumenti", "Di sempre")
    took, begun = [], time.monotonic()

    def kept():
        if called("Di sempre", settings()):
            took.append(time.monotonic() - begun)
        return took

    screen_off(kept)
    home()
    if not took or not wait(said("Di sempre", 3)):
        raise Wrong(f"the screen went off while the name of the folder was written, and {'it is not on the Home' if took else 'what was written is lost'}. On the screen: {words()}")
    open_folder("Di sempre", 3, FILES[0])
    write("Di sempre", "Ogni giorno")
    saves(lambda: touch("keyevent", "KEYCODE_ENTER"), lambda saved: called("Ogni giorno", saved), "the name of the folder")
    until(lambda: not writing())
    picture("folder-name-open")
    restart()
    home()
    if not wait(said("Ogni giorno", 3)):
        raise Wrong(f"after a force-stop there is not the folder with the name that was written. On the screen: {words()}")
    open_folder("Ogni giorno", 3, CALENDAR[0], CLOCK[0], FILES[0])
    touch("keyevent", "KEYCODE_BACK")
    return f"one that was not confirmed was saved {took[0]:.1f} s after the screen was told to go off"


def folder_dock():
    """In the dock a folder is made as on a page, also with the dock full; and it opens there."""
    home()
    camera = docked()[-1]
    dock = [key.split("/")[0] for key in settings()["home"]["dock"]]
    if len(dock) != 4:
        raise Unseen(f"the dock is not full: {dock}")
    carry(icon_in(find(GALLERY[0])), icon_in(camera), at=lambda _: snap("folder-dock-over"))
    made = settings()["home"].get("dockFolders", {})
    if [packages(folder) for folder in made.values()] != [[dock[-1], GALLERY[1]]]:
        raise Wrong(f"an app was let go over the last of the dock, and the folders of the dock are {made}")
    if tile_of(GALLERY[1]):
        raise Wrong(f"{GALLERY[0]} is in the folder, and still on the Home")
    used()
    picture("folder-dock-closed")
    name = said("Foto", 2)
    if name not in {one for names, box in screen() for one in names if len(box) == 4 and box[1] >= find("Cerca")[3]}:
        raise Wrong(f"in the dock there is no {name}. On the screen: {words()}")
    open_folder("Foto", 2, GALLERY[0])
    picture("folder-dock-open")
    touch("keyevent", "KEYCODE_BACK")


def folder_out():
    """An app carried out of an open folder is in the fingers on the Home, and stays where it is let go. Another is taken
    out from its menu: the one that is left alone is an app again, where the folder was."""
    home()
    closed_one = find(said("Ogni giorno", 3))
    there = cell(next(tile for tile in settings()["home"]["tiles"] if tile.get("folder")))
    wide = closed_one[2] - closed_one[0]
    closed_look = colours()
    open_folder("Ogni giorno", 3, FILES[0])
    open_look, looks = colours(), []

    def carried(stop):
        if stop == 2:
            snap("folder-out-carried")
            looks.append(colours())

    # Two cells to the right of the folder, where it was before. The panel of the open folder comes down to the middle of
    # that row, and it is the finger that takes an app out of it, not the middle of the app: the finger goes below the
    # panel first, the folder closes, and the picture is of the app in the hand over the Home.
    x, y = icon_in(closed_one)
    carry(icon_in(find(FILES[0])), (x + 2 * wide, y + wide // 2), (x + 2 * wide, y), at=carried)
    # With the finger still down: it is told by the colours of the screen which of the two there was, the Home or the folder.
    if apart(looks[0], closed_look) > apart(looks[0], open_look):
        raise Wrong(f"{FILES[0]} was carried out of the open folder, and that stayed open under the finger: see folder-out-carried.png")
    if cell(tile_of(FILES[1])) != [there[0], there[1] + 2, there[2]]:
        raise Wrong(f"{FILES[0]} was carried out of the folder to two cells beside it, and is at {cell(tile_of(FILES[1]))}; the folder is at {there}")
    used()
    if not wait(said("Ogni giorno", 2), FILES[0]):
        raise Wrong(f"without the app that was carried out there is not the folder with two. On the screen: {words()}")
    open_folder("Ogni giorno", 2, CLOCK[0])
    for _ in range(3):
        tap(CLOCK[0], ms=900)
        if wait(OUT_OF_FOLDER, within=10):
            break
    else:
        raise Wrong(f"held, an app in the folder has no menu to take it out. On the screen: {words()}")
    picture("folder-out-menu")
    saves(lambda: tap(OUT_OF_FOLDER), lambda saved: not any(tile.get("folder") for tile in saved["home"]["tiles"]), "a Home without the folder")
    if cell(tile_of(CALENDAR[1])) != there or not tile_of(CLOCK[1]):
        raise Wrong(f"the app that was left alone is at {cell(tile_of(CALENDAR[1]))}, and the folder was at {there}; the other is at {cell(tile_of(CLOCK[1]))}")
    if not wait("Cerca", CALENDAR[0], CLOCK[0], FILES[0]):
        raise Wrong(f"on the Home there are not the three apps on their own. On the screen: {words()}")


def many_folders():
    """A Home with a folder of every size: twelve apps under a name, two that are called after what they are, five in the
    dock; and a large one, in the place of the last widget of the first Home. Written by hand: what makes them was looked
    at before."""
    saved = settings()
    first = saved["home"]
    apps = [tile["app"] for tile in first["tiles"] if tile.get("app")] + [app for folder in folders(saved).values() for app in folder["apps"]]
    apps += [key for key in first["dock"] if "/" in key]
    apps = list(dict.fromkeys(apps))
    if len(apps) < 11:
        raise Unseen(f"the Home has only {len(apps)} apps to make folders of: {apps}")
    of = lambda package: next(app for app in apps if app.startswith(f"{package}/"))
    widgets = [tile for tile in first["tiles"] if tile.get("widget") and (tile.get("col"), tile.get("row")) != (2, 2)]
    first["tiles"] = widgets + [
        {"id": "large", "folder": {"apps": apps, "name": "Grande"}, "col": 2, "row": 2, "w": 2, "h": 2},
        {"id": "many", "folder": {"apps": apps, "name": "Tutte quante"}, "row": 4},
        {"id": "two", "folder": {"apps": [of(CLOCK[1]), of(CALENDAR[1])], "kind": "tools"}, "col": 1, "row": 4},
        {"id": "four", "folder": {"apps": apps[4:8]}, "col": 2, "row": 4},
        *({"id": f"alone-{at}", "app": app, "col": at, "row": 5} for at, app in enumerate(apps[:4])),
    ]
    first["dock"] = [apps[8], "folder:docked", apps[9]]
    first["dockFolders"] = {"docked": {"apps": apps[2:7], "name": "Nel dock"}}
    start_with(saved)
    home()
    if not wait(said("Tutte quante", len(apps)), said("Strumenti", 2), "Cartella, 4 app", said("Nel dock", 5), said("Grande", len(apps))):
        raise Wrong(f"the folders that were written in settings.json are not on the Home. On the screen: {words()}")
    return len(apps)


def folder_menu():
    """Held, a folder has its own menu. Split up, its apps are on the Home, each in a cell of its own; and those that have
    no room on the page take the Home to theirs. Before it is taken away with all that is in it, it asks."""
    count = many_folders()
    name = said("Strumenti", 2)

    def held_open(name=name):
        for _ in range(3):
            tap(name, ms=900)
            if wait("Rinomina", "Separa", "Modifica Home", "Rimuovi dalla Home", within=10):
                return
        raise Wrong(f"held, the folder does not open its menu. On the screen: {words()}")

    held_open()
    picture("folder-menu-open")
    ask = "Rimuovere “Strumenti” dalla Home?"
    go(lambda: tap("Rimuovi dalla Home"), ask, "Annulla", "Rimuovi", fault=Wrong)
    picture("folder-menu-asks")
    go(lambda: tap("Annulla"), "Cerca", name, fault=Wrong)
    held_open()
    before = {tile["id"] for tile in settings()["home"]["tiles"]}
    saves(lambda: tap("Separa"), lambda saved: "two" not in folders(saved), "a Home with the folder split up")
    tiles = settings()["home"]["tiles"]
    now = {tile["id"]: tile for tile in tiles if tile["id"] == "two" or tile["id"] not in before}
    if sorted(tile["app"].split("/")[0] for tile in now.values() if tile.get("app")) != sorted((CLOCK[1], CALENDAR[1])):
        raise Wrong(f"split up, the folder left {list(now.values())}")
    cells = [(tile.get("page", 0), tile.get("col", 0) + i, tile.get("row", 0) + j) for tile in tiles for i in range(tile.get("w", 1)) for j in range(tile.get("h", 1))]
    if len(cells) != len(set(cells)):
        raise Wrong(f"two tiles are on the same cell: {tiles}")
    # Now the page is full: of the four apps of this one, three go to a page after it.
    if len(cells) != 24 or any(page for page, _, _ in cells):
        raise Unseen(f"with that folder split up the page is not full: {sorted(cells)}")
    held_open("Cartella, 4 app")
    saves(lambda: tap_moving("Separa"), lambda saved: "four" not in folders(saved), "a Home with the other folder split up")
    gone = [tile for tile in settings()["home"]["tiles"] if tile.get("page")]
    if not wait("Cerca") or not on_screen(lambda: not find(said("Grande", count))):
        raise Wrong(f"{len(gone)} apps of a folder had no room on its page, and the Home did not go to theirs. On the screen: {words()}")
    picture("folder-menu-split")
    if len(gone) != 3:
        raise Wrong(f"of the four apps of a folder on a full page these went to another one: {gone}")


def place_in(box, place):
    """The middle of the small icon in that [place], of nine, on a large folder: the [box] is that of its four cells."""
    left, top, right, bottom = box
    wide, high = right - left - 2 * dp(7), (bottom - top) / 2 + 0.34 * (right - left)
    return round(left + dp(7) + wide * (0.5 + 0.29 * (place % 3 - 1))), round(top + dp(7) + high * (0.5 + 0.29 * (place // 3 - 1)))


def folder_large():
    """A large folder has its apps in reach. A touch on one of them opens that app; one on the last place, where all those
    are that have no other, opens the folder. Its menu makes it as small as an icon, and large again."""
    count = many_folders()
    name = said("Grande", count)
    inside = packages(folders()["large"])
    if count < 10 or CLOCK[1] not in inside[:8]:
        raise Unseen(f"the clock has no place of its own in the large folder: {inside}")
    clock = place_in(find(name), inside.index(CLOCK[1]))
    opens("In the large folder", "folder-large-app", lambda: touch("swipe", *clock, *clock, 60), CLOCK[1])
    if not wait("Cerca", name):
        raise Wrong(f"back from the app, the Home is not there with the folder closed. On the screen: {words()}")
    last = place_in(find(name), 8)
    go(lambda: touch("swipe", *last, *last, 60), "Grande", CLOCK[0], CALENDAR[0], fault=Wrong)
    if find("Cerca"):
        raise Wrong(f"with the folder open the Home is still there for a screen reader. On the screen: {words()}")
    touch("keyevent", "KEYCODE_BACK")

    def size(saved):
        return next((tile.get("w", 1), tile.get("h", 1)) for tile in saved["home"]["tiles"] if tile["id"] == "large")

    for choice, wanted in (("Rimpicciolisci", (1, 1)), ("Ingrandisci", (2, 2))):
        wait("Cerca", name)
        for _ in range(3):
            tap(name, ms=900)
            if wait(choice, within=10):
                break
        else:
            raise Wrong(f"held, the folder has no {choice} in its menu. On the screen: {words()}")
        if choice == "Rimpicciolisci":
            picture("folder-large-menu")
        saves(lambda: tap(choice), lambda saved: size(saved) == wanted, f"a folder of {wanted} cells")
    if not wait("Cerca", name) or place_in(find(name), 8) != last:
        raise Wrong(f"large again, the folder is not where it was: {find(name)}")
    # Slower than on a phone: what is in the last place goes, and the first of those comes there.
    with moving(20):
        touch("swipe", *last, *last, 60)
        for number in range(1, 7):
            (OUT / f"folder-large-opens-{number}.png").write_bytes(adb("exec-out", "screencap", "-p", binary=True))
    touch("keyevent", "KEYCODE_BACK")


def folder_mirrored():
    """For a phone in a language that is written from the right Android mirrors what an app lays out, and a finger is where
    it is all the same. A tile has to be where it was put down, and to open there."""
    count = many_folders()
    language = lambda which: adb("shell", f"cmd locale set-app-locales {APP} --user 0 --locales {which}")
    # myGlass has no words of that language: they are the English ones. Its numbers are written as ours.
    small, others = "Folder Tools, 2 apps", (f"Folder Tutte quante, {count} apps", "Folder, 4 apps")
    try:
        language("he-IL")
        if not wait(small, *others, within=40):
            raise Unseen(f"in another language the Home did not come back with its folders. On the screen: {words()}")
        box = find(small)
        wide = box[2] - box[0]
        taken = {round((find(name)[0] - dp(18)) / wide) for name in (small, *others)}
        to = next(col for col in range(4) if col not in taken)
        x, y = round(dp(18) + (to + 0.5) * wide), icon_in(box)[1]
        carry(icon_in(box), (x, y), at=lambda stop: snap("folder-mirrored-carried"))
        if not wait(small):
            raise Wrong(f"the folder that was moved is no longer there. On the screen: {words()}")
        now = icon_in(find(small))
        snap("folder-mirrored-down")
        if abs(now[0] - x) > wide // 2:
            raise Wrong(f"in a language written from the right a folder was let go at {x}, and it is at {now[0]}: see folder-mirrored-down.png")
        with moving(10):
            touch("tap", *now)
            for shot in (1, 2):
                time.sleep(0.4)
                (OUT / f"folder-mirrored-{shot}.png").write_bytes(adb("exec-out", "screencap", "-p", binary=True))
        if not on_screen(lambda: not find(small) and not find("Search")):
            raise Wrong(f"in a language written from the right the folder was touched, and did not open. On the screen: {words()}")
    finally:
        language("it-IT")
        wait("Cerca", within=40)
    home()


def folder_themes():
    """Pictures of the folders closed, also a large one beside a widget; of one with many apps and of one with two open;
    and of one that would be made: under a light theme, a dark one, one with white panels and Monokai, and with round
    icons of glass."""
    count = many_folders()
    was = settings()
    try:
        for id, more in (("light", {}), ("dark", {}), (PAPER, {}), ("monokai", {}), ("dark", {"icons": "glass", "iconShape": "circle"})):
            name = f"folder-themes-{id}" + ("-glass" if more else "")
            start_with(settings() | {"theme": id} | more)
            home()
            picture(name)
            large = find(said("Tutte quante", count))
            open_folder("Tutte quante", count)
            picture(f"{name}-many")
            touch("keyevent", "KEYCODE_BACK")
            open_folder("Strumenti", 2)
            picture(f"{name}-two")
            touch("keyevent", "KEYCODE_BACK")
            used()
            # From the row under the folder: the first app of it over the second, and back to where it was. Nothing is made.
            wide, high = large[2] - large[0], large[3] - large[1]
            x, y = icon_in(large)
            here = x, y + high
            # What was last let go is the last of the tiles: their turn says nothing of where they are.
            places = lambda: sorted((tile["id"], cell(tile), tile.get("app"), (tile.get("folder") or {}).get("apps")) for tile in settings()["home"]["tiles"])
            before = places()
            carry(here, (x + wide - dp(10), y + high - dp(8)), here, at=lambda number: number == 1 and snap(f"{name}-born"))
            if places() != before:
                raise Wrong(f"under {id} an app was carried over another and back to where it was, and the Home is not as before: {places()}")
            used()
    finally:
        start_with(was)
        home()


def folder_moves():
    """A folder on its way. First as the page of the measures records it, opened and closed again: the Home under it, of
    which nothing changes, is not worked out again, and no shader is made. Then slower than on a phone, for the pictures:
    opened, sent back halfway, opened again before it has got there."""
    count = many_folders()
    at = icon_in(find(said("Tutte quante", count)))
    closed_look = colours()
    open_folder("Tutte quante", count)
    open_look, look_then = colours(), closed_look
    home()

    def record():
        nonlocal look_then
        look()
        bring("Misure")
        go(lambda: tap("Misure"), "Registra 10 secondi", "Memoria in uso")
        # Only from here on: on the way to that page the Home is being changed, and never rests while things move.
        with moving(3):
            tap("Registra 10 secondi")
            time.sleep(2.5)
            touch("swipe", *at, *at, 60)
            time.sleep(2.5)
            look_then = colours()
            (OUT / "folder-moves-measured.png").write_bytes(adb("exec-out", "screencap", "-p", binary=True))
            touch("keyevent", "KEYCODE_BACK")
            time.sleep(2.5)

    go(record, "Dieci secondi di Home", fault=Wrong, within=30)
    frames, homes, tiles, panes, shaders = measured()
    said_so = f"{frames} frames: the Home worked out again {homes} times and its tiles {tiles}, {panes} panes of glass drawn, {shaders} shaders made"
    home()

    with moving(20):
        touch("swipe", *at, *at, 60)
        burst("folder-moves-opens", 9)
        touch("swipe", 540, 400, 540, 400, 60)
        burst("folder-moves-closes", 4)
        touch("swipe", *at, *at, 60)
        burst("folder-moves-again", 4)
    if homes > 1 or tiles > 1 or shaders:
        raise Wrong(f"while a folder opened and closed, myGlass did what it should not. {said_so}")
    # There is no time then to ask uiautomator what is on the screen: its colours say whether it was the open folder.
    if frames < 4 or not panes or apart(look_then, open_look) > apart(look_then, closed_look):
        raise Unseen(f"the folder was not seen to open while it was measured. {said_so}")
    return said_so


# The size of a widget, which a finger changes by its corners and its sides.

class Theirs(list):
    """The box of a tile with the widget of another app: its corners are no more than a quarter of its shorter side round."""


def along(box, out):
    """The corners of a line around what a tile in this [box] shows, and the middles of its sides, by their names: so many dp
    [out] of that, which lies 7 dp inside the box and has corners 30 dp round, and as much rounder. The theme bends them."""
    theme = json.loads(Path(f"app/src/main/assets/themes/{theme_of(settings())}.json").read_text())
    drawn_in = min(dp(30), (min(box[2] - box[0], box[3] - box[1]) - 2 * dp(7)) / 4) if isinstance(box, Theirs) else dp(30)
    inside, bent = dp(7 - out), round((drawn_in + dp(out)) * (1 - 0.5 ** (1 / theme["glass"].get("corner", 2.6))))
    left, top, right, bottom = box[0] + inside, box[1] + inside, box[2] - inside, box[3] - inside
    across = {"left": (left, left + bent), "": ((left + right) // 2,) * 2, "right": (right, right - bent)}
    down = {"top": (top, top + bent), "": ((top + bottom) // 2,) * 2, "bottom": (bottom, bottom - bent)}
    # On a corner both sides are bent.
    return {f"{high} {side}".strip(): (across[side][bool(high)], down[high][bool(side)]) for high in down for side in across if high or side}


def dots(box):
    """Where the dots of the frame around a tile in this [box] can be: on its line, 4 dp out of the pane."""
    return along(box, 4)


def arc_places(box):
    """Where the arc of a widget can be, which is nearer: 2 dp out of the pane."""
    return along(box, 2)


def shares(places, colour):
    """How much of the middle of each of these [places] is of this colour, from 0 to 1."""
    colour = colour if isinstance(colour, bytes) else bytes.fromhex(colour[1:])
    raw = adb("exec-out", "screencap", binary=True)
    if len(raw) < 1000:
        raise Unseen("the emulator gives no picture")
    wide, high = struct.unpack("<II", raw[:8])
    start, reach, found = len(raw) - wide * high * 4, dp(3), {}
    for name, (x, y) in places.items():
        around = [start + (b * wide + a) * 4 for b in range(y - reach, y + reach + 1) for a in range(x - reach, x + reach + 1) if 0 <= a < wide and 0 <= b < high]
        found[name] = sum(all(abs(raw[at + i] - colour[i]) <= 10 for i in range(3)) for at in around) / max(1, len(around))
    return found


def themed(what):
    """This colour of the theme now, by its name there."""
    return json.loads(Path(f"app/src/main/assets/themes/{theme_of(settings())}.json").read_text())[what]


def accents(box):
    """The same for the dots of the frame, and the accent of the theme now. A dot is there with all of it."""
    return shares(dots(box), themed("accent"))


def inks(box, ink=None):
    """The same for the arcs, and what is written on the Home: the ink of the theme, or this one, if the photo behind the Home
    has turned it. The arc of a widget that has no frame, a stroke that passes there, is there with some seven tenths of it.
    Where the ink is dark it is a thinner stroke, with half of it, and a little of its rim is seen through it."""
    theme = json.loads(Path(f"app/src/main/assets/themes/{theme_of(settings())}.json").read_text())
    of, rim = (bytes.fromhex(colour[1:]) for colour in (ink or theme["ink"], theme.get("plane") or theme["glass"].get("tint", "#FFFFFF")))
    if not ink and not theme.get("dark"):
        of = bytes(round(0.85 * one + 0.15 * other) for one, other in zip(of, rim))
    return shares(arc_places(box), of)


def dotted(box):
    """The dots of the frame around a tile in this box that are there."""
    return {name for name, share in accents(box).items() if share > 0.9}


def ringed(box, names):
    """How far the colour of the rim is from that of the dot in it, as WCAG counts it, from 1 for the same: for each of these
    dots of a frame, on whichever of two sides it is less. A dot is seen on whatever is behind it because it has two colours
    that are far from each other: one of the two is far from any other. And how far each dot goes from its middle, in dp."""
    accent = bytes.fromhex(themed("accent")[1:])

    def light(colour):
        return sum(share * (one / 12.92 if one <= 0.04 else ((one + 0.055) / 1.055) ** 2.4) for share, one in zip((0.2126, 0.7152, 0.0722), (part / 255 for part in colour)))

    # A part of a dot is out of the box.
    left, top, right, bottom = box[0] - dp(8), box[1] - dp(8), box[2] + dp(8), box[3] + dp(8)
    rows, reach, rims, large = pixels((left, top, right, bottom)), dp(5.25), {}, {}
    at = lambda x, y: rows[y - top][(x - left) * 4:][:3]

    def within(x, y):
        """All that there is of the accent as far from here as the middle of the rim: in it there is nothing of the line."""
        return [(a, b) for b in range(y - reach, y + reach + 1) for a in range(x - reach, x + reach + 1)
                if (a - x) ** 2 + (b - y) ** 2 <= reach ** 2 and all(abs(one - other) <= 40 for one, other in zip(at(a, b), accent))]

    for name, (x, y) in dots(box).items():
        if name in names:
            # The rim is 1.5 dp, which are four pixels, and a dot can lie one or two beside where it is counted to be: its middle is
            # that of all that there is of its colour. Aslant from there, because the line of the frame isn't.
            x, y = (round(sum(ways) / len(ways)) for ways in zip(*within(x, y) or [(x, y)]))
            across = 1 if ("right" in name) == ("bottom" in name) else -1
            pairs = [sorted((light(accent), light(at(x + across * way, y + way)))) for way in (round(reach * 0.7071), -round(reach * 0.7071))]
            rims[name] = min((more + 0.05) / (less + 0.05) for less, more in pairs)
            large[name] = (len(within(x, y)) / 3.1416) ** 0.5 / dp(100) * 100
    return rims, large


def arced(box, ink=None):
    """Whether a tile in this box has an arc in its corner, below on the right, and no frame: that is of the accent."""
    return 0.35 < inks(box, ink)["bottom right"] < 0.9 and max(accents(box).values()) < 0.4


def arcs(box, ink=None):
    """What there is of an arc and of a frame, for who reads why a check failed."""
    return f"of the ink of the Home in its corners {({dot: round(share, 2) for dot, share in inks(box, ink).items() if ' ' in dot})}, and of the accent {({dot: round(share, 2) for dot, share in accents(box).items()})}"


def framed(name, box, touch_it, *wanted):
    """Puts the frame around a widget, which is known by its dots, and says where these are: [wanted] ones, or some. Twice
    if the touch is lost, but not on a widget that has it already: the next touch on that one opens its editor."""
    for _ in range(2):
        touch_it()
        if until(lambda: dotted(box) >= set(wanted or ("bottom left", "bottom right")), 20):
            return dotted(box)
        if on_screen(lambda: find("Salva"), 3):
            raise Wrong(f"the touch that should put the frame around {name} opened its editor")
    raise Wrong(f"there is no frame around {name}: in the accent there is {accents(box)}. On the screen: {words()}")


def off(box, wanted):
    """How far a box is from where it should be, by the side that is farthest."""
    return max(abs(one - other) for one, other in zip(box, wanted)) if box else 10000


def told_size(id):
    """How large Android was last told that a widget is drawn, in dp: wide, high. It writes it down with the widget, a
    moment later; what dumpsys says of the widgets has it not. The file is one of those that Android keeps in a form of
    its own, or else plain: what was read of it is beside the pictures."""
    file = "/data/system/users/0/appwidgets.xml"
    said = adb("shell", f"abx2xml {file} - 2>&1 || cat {file}")
    (OUT / "host-told.txt").write_text(said)
    for tag in re.findall(r"<g\s[^>]*>", said):
        of = dict(re.findall(r'([\w-]+)="([^"]*)"', tag))
        if int(of.get("id", "0"), 16) == id and "min_width" in of:
            return tuple(int(of[side], 16) for side in ("min_width", "min_height"))
    return None


def named_tile(name, saved=None):
    """The tile of the widget of myGlass with this name, as it is saved, or None."""
    return next((tile for tile in (saved or settings()).get("home", {}).get("tiles", []) if ((tile.get("widget") or {}).get("name") or {}).get("it") == name), None)


def laid(saved=None):
    """Where everything on the pages is saved, and how large: {its id: (page, column, row, cells across, cells down)}."""
    return {tile["id"]: (tile.get("page", 0), tile.get("col", 0), tile.get("row", 0), tile.get("w", 1), tile.get("h", 1))
            for tile in (saved or settings()).get("home", {}).get("tiles", [])}


def settled(look):
    """What [look] finds on a Home that has just started: the same in two readings of the screen, one after the other. In its
    first frame it doesn't know yet how high the bars of Android are, and all of it is somewhere else; and here a frame can
    last as long as a reading does."""
    global seen
    there = None
    for _ in range(5):
        last, there = there, look()
        if there == last:
            break
        seen = None
    return there


def placed(*names):
    """Where these are on a Home that has just started."""
    return settled(lambda: {name: find(name) for name in names})


def resize_left():
    """A touch on a widget as wide as the page, while the Home is changed, puts the frame around it, and a finger takes its
    left side a cell in. It begins where, with the navigation by gestures, a finger that goes inwards is Android's, and
    means Back: so it does as long as there is no frame, and the Home is no longer being changed. With the frame the
    widget gets narrower, its right side stays where it was, and the Home is still being changed. So it is after a
    force-stop."""
    if adb("shell", "settings get secure navigation_mode").strip() != "2":
        raise Unseen("this emulator is not navigated by gestures")
    home()
    first, clock = laid(), named_tile(BIG_CLOCK)
    if not clock or first[clock["id"]] != (0, 0, 0, 4, 2):
        raise Unseen(f"{BIG_CLOCK} is not across the top of the first page, but: {clock}")
    box = find(BIG_CLOCK)
    wide = (box[2] - box[0]) // 4
    left = dots(box)["left"]
    inwards = left[0] + wide, left[1]
    edit()
    carry(left, inwards, held=0)
    if not on_screen(lambda: find("Cerca") and not find("Fine")) or laid() != first:
        raise Unseen(f"without the frame a finger from the side of the screen inwards did not mean Back: this emulator can't tell. On the screen: {words()}")
    edit()
    there = framed(BIG_CLOCK, box, lambda: tap(BIG_CLOCK), "left")
    picture("resize-left-frame")
    carry(left, inwards, held=0, at=lambda _: snap("resize-left-held"))
    after = {**first, clock["id"]: (0, 1, 0, 3, 2)}
    if not until(lambda: laid() == after):
        raise Wrong(f"a finger took the left side of {BIG_CLOCK} a cell in, and the Home is saved as {laid()}: it should be {after}")
    if not find("Fine"):
        raise Wrong(f"the finger on the left side of {BIG_CLOCK} was Back too. On the screen: {words()}")
    picture("resize-left-done")
    used()
    restart()
    home(fault=Wrong)
    wanted, now = [box[0] + wide, *box[1:]], placed(BIG_CLOCK)[BIG_CLOCK]
    if laid() != after or off(now, wanted) > 4:
        raise Wrong(f"after a force-stop {BIG_CLOCK} is saved as {laid().get(clock['id'])}, and is drawn in {now} and not in {wanted}")
    return f"with dots on {len(there)} sides and corners of it, from {box} to {wanted}, also after a force-stop; without the frame the same finger was Back"


# The page that the next ones begin from: what is on it, and where. Under two widgets a row of icons, and a large folder.
RESIZED = {"resize-battery": (0, 0, 0, 2, 2), "resize-today": (0, 2, 0, 2, 2), **{f"resize-app-{col}": (0, col, 2, 1, 1) for col in range(4)}, "resize-folder": (0, 0, 3, 2, 2)}


def resize_home(saved):
    """The Home with that page, in what is saved."""
    battery, today, apps = named_tile(BATTERY, saved), named_tile(TODAY, saved), looks_apps(saved)
    if not battery or not today or len(apps) < 4:
        raise Unseen(f"the Home has not {BATTERY}, {TODAY} and four apps: {laid(saved)}")
    what = {f"resize-app-{col}": {"app": app} for col, app in enumerate(apps[:4])}
    what["resize-folder"] = {"folder": {"apps": apps[:4], "name": "Insieme"}}
    # As they are on a new phone, whatever was done to them before.
    what |= {id: {"widget": {**tile["widget"], "w": 2, "h": 2}} for id, tile in (("resize-battery", battery), ("resize-today", today))}
    return saved["home"] | {"tiles": [{"id": id, "page": page, "col": col, "row": row, "w": w, "h": h, **what[id]} for id, (page, col, row, w, h) in RESIZED.items()]}


def resize_arc():
    """Each widget of a Home that is being changed has an arc in its corner, and a folder, which has its two sizes in its
    menu, has none. A finger takes the arc and drags at once. Less than half a cell farther everything is where it was.
    Past that the widget has another column, and the one beside it has gone to the nearest place with room for it, before
    the eyes: nothing is saved until the finger leaves. So it is after a force-stop. The widget is one of three cells for
    its editor too, which opens with the second touch."""
    first = settings()
    start_with({**first, "home": resize_home(first)})
    home()
    box, other, folder = placed(BATTERY, TODAY, said("Insieme", 4)).values()
    if laid() != RESIZED or not box or not other or not folder:
        raise Unseen(f"the Home that was written is not there. It is saved as {laid()}, and on the screen there are: {words()}")
    wide, high = (box[2] - box[0]) // 2, (box[3] - box[1]) // 2
    edit()
    picture("resize-arcs")
    if not until(lambda: arced(box) and arced(other), 15):
        raise Wrong(f"while the Home is changed two widgets should have an arc in their corner. {BATTERY} has {arcs(box)}; {TODAY} {arcs(other)}")
    # In a corner: below in the middle there is its name.
    if max(accents(folder).values()) > 0.4 or max(share for dot, share in inks(folder).items() if " " in dot) > 0.35:
        raise Wrong(f"a folder has something to change its size by: {arcs(folder)}")
    x, y = dots(box)["bottom right"]
    meanwhile = []

    def held(number):
        snap(("resize-arc-less", "resize-arc-held")[number - 1])
        meanwhile.append(laid())

    carry((x, y), (x + wide * 4 // 10, y), (x + wide * 8 // 10, y), at=held, held=0)
    after = {**RESIZED, "resize-battery": (0, 0, 0, 3, 2), "resize-today": (0, 2, 3, 2, 2)}
    if not until(lambda: laid() == after):
        raise Wrong(f"the corner of {BATTERY} was taken past half a cell to the right, and the Home is saved as {laid()}: it should be {after}")
    if meanwhile != [RESIZED, RESIZED]:
        raise Wrong(f"with the finger still there the Home was saved already, as {meanwhile}")
    if named_tile(BATTERY)["widget"].get("w") != 3:
        raise Wrong(f"{BATTERY} has three cells across, and the widget itself says {named_tile(BATTERY)['widget'].get('w')}")
    wider, below = [box[0], box[1], box[2] + wide, box[3]], [other[0], other[1] + 3 * high, other[2], other[3] + 3 * high]
    if not until(lambda: dotted(wider) == set(dots(wider)), 15):
        raise Wrong(f"let go, the frame around {BATTERY} should have its eight dots on the new cells. In the accent there is {accents(wider)}")
    picture("resize-arc-done")
    used()
    restart()
    home(fault=Wrong)
    now, beside = placed(BATTERY, TODAY).values()
    if laid() != after or off(now, wider) > 6 or off(beside, below) > 6:
        raise Wrong(f"after a force-stop the Home is saved as {laid()}, and the two widgets are drawn in {now} and {beside}, and not in {wider} and {below}")
    edit()
    framed(BATTERY, wider, lambda: tap(BATTERY))
    go(on(BATTERY), "Salva", "Aggiungi", fault=Wrong)
    go(lambda: touch("keyevent", "KEYCODE_BACK"), "Fine", fault=Wrong)
    used()
    return f"{BATTERY} from {box} to {wider}, and {TODAY} from {other} to {below}, also after a force-stop"


def resize_leave():
    """What takes the frame away, and nothing else with it. Back, and a touch where there is nothing, or a little beside the
    button that takes another widget away, on the icon over it: the Home is still being changed. Another page: the frame is
    not there any more on the first. The Home button, of a frame that came from the menu of the widget, on a Home that was
    only used. And under a folder that is open no arc can be taken."""
    home()
    before, box, other = laid(), find(BATTERY), find(TODAY)
    if before.get("resize-battery") != (0, 0, 0, 3, 2) or not box or not other:
        raise Unseen(f"the Home is not the one that resize-arc leaves: {before}")
    # A row that has nothing in it, the last one.
    empty = box[1] + (box[3] - box[1]) // 2 * 11 // 2

    def turned():
        for start, end in ((960, 120), (120, 960)):
            touch("swipe", start, empty, end, empty, 1500)
            time.sleep(1)
            if not on_screen(lambda: bool(find(BATTERY)) == (start < end), 10):
                raise Unseen(f"the page of the Home did not turn. On the screen: {words()}")

    def beside():
        # The middle of the disc, 11 dp in from the corner. Of the button uiautomator only says what the icons over it leave
        # out: the middle of that is 6 dp lower, and 20 dp from there a finger is still on the button.
        x, y = other[0] + dp(11), other[1] + dp(11) - dp(20)
        touch("swipe", x, y, x, y, 60)

    ways = {
        "Back": lambda: touch("keyevent", "KEYCODE_BACK"),
        "a touch where there is nothing": lambda: touch("swipe", 540, empty, 540, empty, 60),
        f"a touch 20 dp beside the button of {TODAY}": beside,
        "another page": turned,
    }
    for name, leave_it in ways.items():
        edit()
        framed(BATTERY, box, lambda: tap(BATTERY))
        leave_it()
        if not until(lambda: arced(box), 15):
            raise Wrong(f"after {name} there should be the arc of {BATTERY} again, and no frame. It has {arcs(box)}")
        if not find("Fine") or laid() != before:
            raise Wrong(f"{name}, which takes the frame away, did something else too. The Home is saved as {laid()}, and on the screen there are: {words()}")
    # A folder opens on a Home that is being changed too, and what is under it is not there for a finger: the arc of the
    # widget is over the panel, where a touch only closes the folder.
    go(on(said("Insieme", 4)), "Insieme", fault=Wrong)
    x, y = dots(box)["bottom right"]
    carry((x, y), (x, y + (box[3] - box[1]) // 2), held=0)
    if laid() != before:
        raise Wrong(f"a finger on the folder that is open has changed the size of what is under it: the Home is saved as {laid()}")
    if not on_screen(lambda: find("Fine"), 5):
        go(lambda: touch("keyevent", "KEYCODE_BACK"), "Fine", fault=Wrong)
    used()
    go(lambda: tap(BATTERY, ms=900), "Ridimensiona", "Modifica widget", fault=Wrong)
    framed(BATTERY, box, lambda: tap("Ridimensiona"))
    if find("Fine"):
        raise Wrong(f"Ridimensiona in the menu of {BATTERY} began to change the Home. On the screen: {words()}")
    touch("keyevent", "KEYCODE_HOME")
    if not until(lambda: max(accents(box).values()) < 0.4 and not arced(box), 15) or not find("Cerca") or laid() != before:
        raise Wrong(f"after the Home button there is something of the frame, or something else than the Home. {BATTERY} has {arcs(box)}, and on the screen: {words()}")
    return f"{', '.join(ways)}, and the Home button"


def resize_cancel():
    """The finger has taken the corner of a widget a cell down, and the icons have made room for it, when Android takes
    the touch away; or when Back is pushed, or the Home button. All is where it was, and nothing is saved."""
    home()
    before, box = laid(), find(BATTERY)
    if before.get("resize-battery") != (0, 0, 0, 3, 2) or not box:
        raise Unseen(f"the Home is not the one that resize-arc leaves: {before}")
    x, y = dots(box)["bottom right"]
    lower = y + (box[3] - box[1]) // 2

    def pushed(key):
        def push(_):
            snap(f"resize-cancel-{key.lower()}")
            touch("keyevent", f"KEYCODE_{key}")
            time.sleep(1.5)
        return push

    ways = {"Android took the touch away": (lambda _: None, "CANCEL", True), "Back was pushed": (pushed("BACK"), "UP", True), "the Home button was pushed": (pushed("HOME"), "UP", False)}
    for name, (at, end, changing) in ways.items():
        edit()
        if not until(lambda: arced(box), 15):
            raise Wrong(f"{BATTERY} has no arc in its corner. It has {arcs(box)}")
        carry((x, y), (x, lower), at=at, held=0, end=end)
        if not on_screen(lambda: bool(find("Fine")) == changing and (changing or find("Cerca"))):
            raise Wrong(f"{name} with the corner of {BATTERY} under a finger, and the Home should {'still' if changing else 'no longer'} be changed. On the screen: {words()}")
        if not until(lambda: not dotted(box)) or laid() != before:
            raise Wrong(f"{name} with the corner of {BATTERY} under a finger: there are dots on {sorted(dotted(box))}, and the Home is saved as {laid()}. It was {before}")
        used()
        if off(find(BATTERY), box) > 2 or not find(said("Insieme", 4)):
            raise Wrong(f"{name} with the corner of {BATTERY} under a finger: it was drawn in {box}, and is in {find(BATTERY)}. On the screen: {words()}")
    return ", ".join(ways)


def resize_keys():
    """With a keyboard: the arrows are for the widget that has the frame. Its right side goes with two of them, and the one
    below with the others, a cell at a time; there is no less than one, and then nothing changes. What they change is what
    the actions of a screen reader do, which uiautomator doesn't tell of. At the end the Home is as it was."""
    home()
    before, box = laid(), find(BATTERY)
    if before.get("resize-battery") != (0, 0, 0, 3, 2) or not box:
        raise Unseen(f"the Home is not the one that resize-arc leaves: {before}")
    edit()
    framed(BATTERY, box, lambda: tap(BATTERY))
    for key, wide, high in (("LEFT", 2, 2), ("RIGHT", 3, 2), ("UP", 3, 1), ("UP", 3, 1), ("DOWN", 3, 2)):
        touch("keyevent", f"KEYCODE_DPAD_{key}")
        time.sleep(1.5)
        wanted = {**before, "resize-battery": (0, 0, 0, wide, high)}
        if not until(lambda: laid() == wanted, 10):
            raise Wrong(f"with the frame around {BATTERY} the arrow {key} should make it {wide} by {high} cells, and the Home is saved as {laid()}")
    if not until(lambda: dotted(box) == set(dots(box)), 15) or not find("Fine"):
        raise Wrong(f"after the arrows the frame around {BATTERY} should have its eight dots where they were. In the accent there is {accents(box)}")
    touch("keyevent", "KEYCODE_BACK")
    if not until(lambda: not dotted(box)):
        raise Wrong("Back did not close the frame after the arrows")
    used()


def resize_locked():
    """On a locked Home the menu of a widget has nothing about its size, and says why."""
    saved = settings()
    if not named_tile(BATTERY, saved):
        raise Unseen(f"{BATTERY} is not on the Home: {laid(saved)}")
    start_with({**saved, "locked": True})
    try:
        home()
        go(lambda: tap(BATTERY, ms=900), LOCKED, fault=Wrong)
        changing = [text for text in ("Ridimensiona", "Modifica widget", "Modifica Home", "Rimuovi dalla Home") if find(text)]
        picture("resize-locked-menu")
        if changing:
            raise Wrong(f"the menu of a widget of a locked Home has {' and '.join(changing)}")
    finally:
        start_with(saved)
        home()


def resize_moves():
    """The page of the measures records a finger that takes the corner of a widget and goes about with it, without getting
    past half a cell, and then a cell down. Twice, and the second time it goes about for longer: what is worked out for a
    Home that begins to be changed, and for the cell, is the same in both, and there must be nothing for each step of the
    finger, not even in the widget that goes with it. No shader is made for a frame."""
    home()
    saved, before = settings(), laid()
    box, y = find(BATTERY), centre(find("Cerca"))[1]
    if before.get("resize-battery") != (0, 0, 0, 3, 2) or not box:
        raise Unseen(f"the Home is not the one that resize-arc leaves: {before}")
    high = (box[3] - box[1]) // 2
    x, down = dots(box)["bottom right"]
    said_so = []

    def recorded(steps):
        about = [(x - (n % 3) * high // 12, down + (1 + n % 5) * high // 16) for n in range(steps)]
        finger = [("DOWN", (x, down)), *(("MOVE", at) for at in about), *[("MOVE", (x, down + high))] * 3, ("UP", (x, down + high))]
        line = "; ".join(f"input motionevent {what} {at[0]} {at[1]}; sleep 0.2" for what, at in finger)

        def record():
            home()
            look()
            bring("Misure")
            go(lambda: tap("Misure"), "Registra 10 secondi", "Memoria in uso")
            tap("Registra 10 secondi")
            time.sleep(1.5)
            touch("swipe", 150, y, 150, y, 900)
            time.sleep(1.2)
            adb("shell", line)

        go(record, "Dieci secondi di Home", fault=Wrong, within=30)
        numbers = measured()
        taller = laid().get("resize-battery") == (0, 0, 0, 3, 3)
        start_with(saved)
        home()
        frames, homes, tiles, panes, shaders = numbers
        said_so.append(f"{steps} steps: {frames} frames, the Home worked out {homes} times and its tiles {tiles}, {panes} panes, {shaders} shaders")
        if not taller:
            raise Unseen(f"while it was recorded the finger did not take the corner a cell down. {'; '.join(said_so)}")
        return numbers

    few, many = recorded(1), recorded(13)
    # The widget that goes with the finger is one of the tiles.
    if few[4] or many[4] or many[1] > few[1] + 2 or many[2] > few[2] + 2:
        raise Wrong(f"a finger that goes about with the corner of a widget makes the Home be worked out again, or tiles of it, or shaders be made. {'; '.join(said_so)}")
    if many[0] <= few[0]:
        raise Unseen(f"what the finger did for longer was not drawn. {'; '.join(said_so)}")
    return "; ".join(said_so)


# What the frame and the arcs are looked at on: a name for the pictures, a theme, and a photo behind it in place of its
# own wallpaper, made of the one of photo.py: a light one, and a dark one. The last is where the line of the frame is
# seen the least: the accent of a light theme over a dark photo.
GROUNDS = (("light", "light", None), ("dark", "dark", None), (PAPER, PAPER, None), ("on-a-light-photo", "light", "pale.png"), ("on-a-dark-photo", "dark", "night.png"),
           ("light-on-a-dark-photo", "light", "night.png"))
# The photo turns that Home, and all that lies on it is written as the names of the apps are, in this.
TURNED = {"light-on-a-dark-photo": "#F6F8FA"}
ONE = "Una cella"
# The least that the colours of a dot and of its rim have to be apart, as WCAG counts it. The accent of every theme is 4.6 or
# more from its panels; from the ink of the theme, which is what the panes of a Home can be of, never more than 3.7.
RINGED = 4


def shaded(photo, shade):
    """That PNG with another of its lights for each, as [shade] says: its rows are as photo.py writes them."""
    pieces, at = [], 8
    while at < len(photo):
        size, kind = struct.unpack(">I4s", photo[at:at + 8])
        pieces.append((kind, photo[at + 8:at + 8 + size]))
        at += size + 12
    wide = struct.unpack(">I", pieces[0][1][:4])[0] * 3 + 1
    rows = zlib.decompress(b"".join(data for kind, data in pieces if kind == b"IDAT"))
    table = bytes(shade(n) for n in range(256))
    rows = b"".join(rows[at:at + 1] + rows[at + 1:at + wide].translate(table) for at in range(0, len(rows), wide))
    chunk = lambda kind, data: struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))
    return photo[:8] + chunk(*pieces[0]) + chunk(b"IDAT", zlib.compress(rows)) + chunk(b"IEND", b"")


def put_photos():
    """The two photos of GROUNDS, where myGlass keeps those that are chosen for behind the Home."""
    photo = subprocess.run([sys.executable, ".github/photo.py"], capture_output=True, timeout=120).stdout
    folder = f"/data/user/0/{APP}/files/photos"
    for name, shade in (("pale.png", lambda n: 255 - (255 - n) * 2 // 5), ("night.png", lambda n: n * 3 // 10)):
        adb("shell", f"mkdir -p {folder}; chmod 755 {folder}; cat > {folder}/{name}; chmod 644 {folder}/{name}", input=shaded(photo, shade), binary=True)


def goes_along(box, ground):
    """A finger takes the lower corner of a widget with a pane, in this box and three columns wide, in and up by less than
    half a cell, and then past it, where the widget has a column less; and each time it stands still. The pane has to end
    4 dp in from the line of the frame: there is one colour inside of that, and another one outside of the line. Then
    Android takes the touch away."""
    left, top, right, bottom = box
    cell, up = (right - left) // 3, (bottom - top) // 8
    corner = dots(box)["bottom right"]
    ways = cell * 2 // 5, cell * 2 // 3

    def there(number):
        snap(f"resize-seen-{ground}-app-held-{number}")
        ends_at = right - dp(7) - ways[number - 1]
        # Beside the dot in the middle of that side, above it and below.
        for part in (0.3, 0.65):
            y = round(top + (bottom - up - top) * part)
            row = pixels((ends_at - dp(3), y, ends_at + dp(7) + 1, y + 1))[0]
            apart = sum(abs(one - other) for one, other in zip(row[:3], row[-4:-1]))
            if apart < 100:
                raise Wrong(f"{ground}: a finger has the corner of the widget {ways[number - 1]} points in from where it was, and the pane does not go with it: around {ends_at}, {y} there is {row[:3].hex()} inside and {row[-4:-1].hex()} outside")

    carry(corner, *((corner[0] - way, corner[1] - up) for way in ways), at=there, held=0, end="CANCEL")


def resize_seen():
    """Pictures of the arcs and of the frame, for whoever looks at them: around a widget as wide as the page, around one of
    a single cell and around one of another app; and with a finger that has a corner and stands still on its way. Under a
    light theme, a dark one and the one with white panels, over a light photo and over a dark one, there with a light theme
    too. What is counted is that there are an arc for each widget and the dots of each frame, and that the rim of a dot is
    of another colour than the dot: only so it is seen over any photo. And under the two light themes, where the widget of
    the other app has a pane, that the pane goes with the finger."""
    need_guest()
    home()
    first = settings()
    clock, battery, theirs, apps = named_tile(BIG_CLOCK, first), named_tile(BATTERY, first), guest_tile(first), looks_apps(first)
    if not clock or not battery or not theirs or len(apps) < 6:
        raise Unseen(f"the Home has not {BIG_CLOCK}, {BATTERY}, the widget of another app and six apps: {laid(first)}")
    # Around the one of a single cell there is room on every side.
    tiles = [
        {**clock, "page": 0, "col": 0, "row": 0},
        {"id": "seen-one", "widget": {**battery["widget"], "w": 1, "h": 1, "name": {"it": ONE, "en": ONE}}, "col": 1, "row": 3},
        {**theirs, "page": 0, "col": 0, "row": 4, "w": 3, "h": 2},
        *({"id": f"seen-app-{number}", "app": app, "col": col, "row": row} for number, (app, (col, row)) in enumerate(zip(apps, ((0, 2), (3, 2), (0, 3), (3, 3), (3, 4), (3, 5))))),
    ]
    put_photos()
    names = BIG_CLOCK, ONE, guest["label"]
    said_so, least = [], 21
    try:
        for ground, id, behind in GROUNDS:
            start_with({**first, "theme": id, "photo": behind, "home": {**first["home"], "tiles": tiles}})
            home()
            if not on_screen(lambda: all(map(find, names))):
                raise Unseen(f"the three widgets are not all on the page: {words()}")
            boxes = placed(*names)
            edit()
            picture(f"resize-seen-{ground}-arcs")
            ink = TURNED.get(ground)
            if not until(lambda: all(arced(box, ink) for box in boxes.values()), 15):
                raise Wrong(f"{ground}: not all of the three widgets have an arc in their corner. {'; '.join(f'{name} has {arcs(box, ink)}' for name, box in boxes.items())}")
            every = set(dots(boxes[BIG_CLOCK]))
            for name, short in ((ONE, "one"), (guest["label"], "app"), (BIG_CLOCK, "wide")):
                wanted = every if name != ONE else {dot for dot in every if " " in dot}
                there = framed(name, boxes[name], on(name), *wanted)
                if there != wanted:
                    raise Wrong(f"{ground}: around {name} there are dots on {sorted(there)}, and not on {sorted(wanted)}")
                picture(f"resize-seen-{ground}-{short}")
                rims, large = ringed(boxes[name], wanted)
                # The points on its edge are not all counted: one of 4.5 is 4.4. Larger ones lay on the buttons of what is beside it.
                if not all(4.1 < one < 4.6 for one in large.values()):
                    raise Wrong(f"{ground}: around {name} a dot should go 4.5 dp from its middle, and they go { {dot: round(one, 1) for dot, one in large.items()} }")
                if min(rims.values()) < RINGED:
                    raise Wrong(f"{ground}: around {name} the rim of the dots is too near to the colour of the dots, and a dot like that is lost on some photo: { {dot: round(far, 1) for dot, far in rims.items()} }, of {RINGED}. It should be of the colour of the panels of the theme, as it was drawn")
                least = min(least, *rims.values())
                if short == "app" and ground in ("light", PAPER):
                    goes_along(boxes[name], ground)
            left, top, right, bottom = boxes[BIG_CLOCK]
            x, y = dots(boxes[BIG_CLOCK])["bottom right"]
            # A cell and a third to the left, and less than half of one up: the widget has three columns, and the frame is
            # where the finger is.
            carry((x, y), (x - (right - left) // 3, y - (bottom - top) // 6), at=lambda _: snap(f"resize-seen-{ground}-held"), held=0, end="CANCEL")
            said_so.append(ground)
    finally:
        start_with(first)
        home()
    return f"{len(said_so)} grounds: {', '.join(said_so)}. The rim of a dot is at least {least:.1f} to 1 from the dot, of {RINGED}"


# The Home while it is changed: what takes a thing away from it, what is drawn for that, and how it looks.

def minus(name):
    """The middle of the button that takes away what has this name."""
    box = find(f"Togli {name}")
    if not box:
        raise Wrong(f"while the Home is changed nothing there says that it takes {name} away. On the screen: {words()}")
    return centre(box)


def edit_minus():
    """In the densest Home there is, while it is changed, each button that takes something away says what. A finger that stays
    where it is means that button from 18 dp beside it too, whatever is there: nothing at all, the icon next to it, the dock,
    the panel of a folder. From 30 dp it doesn't. One that goes on from the button carries what it is on, and so does one
    from the middle of an icon, as near as the buttons are to each other there."""
    home()
    first = settings()
    battery = named_tile(BATTERY, first)
    named = dict((CALENDAR, CLOCK, GALLERY, CONTACTS, FILES, PHONE_SETTINGS))
    apps = {name: next((key for key in looks_apps(first) if key.startswith(f"{package}/")), None) for name, package in named.items()}
    if not battery or not all(apps.values()):
        raise Unseen(f"the Home has not {BATTERY} and {', '.join(named)}: {laid(first)}")
    calendar, clock, gallery, contacts, files, options = named
    tiles = [
        {"id": "widget", "widget": {**battery["widget"], "w": 2, "h": 2}, "col": 1, "row": 1, "w": 2, "h": 2},
        *({"id": name, "app": apps[name], "col": col, "row": 4} for col, name in enumerate((calendar, clock, gallery))),
        {"id": "folder", "folder": {"apps": [apps[name] for name in (gallery, files, clock)], "name": "Insieme"}, "col": 4, "row": 4},
    ]

    def there():
        """What is on the page and where, an app by its name, what is in the dock, and in the folder."""
        saved = settings()
        called = {tile["id"]: next((name for name, key in apps.items() if key == tile.get("app")), tile["id"]) for tile in saved["home"]["tiles"]}
        return ({called[tile]: place for tile, place in laid(saved).items()}, saved["home"].get("dock"),
                [tile["folder"]["apps"] for tile in saved["home"]["tiles"] if tile.get("folder")])

    def beside(name, way):
        x, y = minus(name)
        touch("swipe", x - dp(way), y, x - dp(way), y, 60)

    def should(do, wanted, what, times=1):
        """Twice for a touch that did nothing at all: a slow emulator can lose one."""
        before = there()
        for _ in range(times):
            do()
            if until(lambda: there() == wanted):
                return
            if there() != before:
                break
        raise Wrong(f"{what}: on the Home there is {there()}, and there should be {wanted}")

    try:
        start_with({**first, "theme": "light", "home": {"tiles": tiles, "dock": [apps[contacts], apps[files], apps[options]], "shape": {"cols": 6, "rows": 8, "dock": 6}}})
        home()
        edit()
        picture("edit-minus-each")
        room = finger_room(*(f"Togli {name}" for name in (BATTERY, "Insieme", *named)))
        places, dock, (inside,) = there()
        # Where there is nothing beside it, first from too far. There a finger that holds means something else.
        with no_hold():
            beside(BATTERY, 30)
            time.sleep(3)
            if there() != (places, dock, [inside]):
                raise Wrong(f"a touch 30 dp beside the button of {BATTERY}, where there is nothing, did something: on the Home there is {there()}, and there was {(places, dock, [inside])}")
            places.pop("widget")
            should(lambda: beside(BATTERY, 18), (places, dock, [inside]), f"a touch 18 dp beside the button of {BATTERY}, where there is nothing", 2)
        # On the icon to the left of it.
        places.pop(clock)
        should(lambda: beside(clock, 18), (places, dock, [inside]), f"a touch 18 dp beside the button of {clock}, on the icon next to it", 2)
        dock.remove(apps[files])
        should(lambda: beside(files, 18), (places, dock, [inside]), f"a touch 18 dp beside the button of {files}, in the dock", 2)
        # Without a moment of waiting: on a Home that is being changed a finger that moves carries at once.
        box = find(gallery)
        wide, high = box[2] - box[0], box[3] - box[1]
        x, y = minus(gallery)
        places[gallery] = (0, 2, 6, 1, 1)
        should(lambda: carry((x, y), (x, y + 2 * high), held=0), (places, dock, [inside]), f"a finger that goes on from the button of {gallery}, two cells down")
        x, y = icon_in(find(calendar))
        places[calendar] = (0, 3, 6, 1, 1)
        should(lambda: carry((x, y), (x + 3 * wide, y + 2 * high), held=0), (places, dock, [inside]), f"a finger that goes on from the middle of {calendar}, to the cell beside {gallery}")
        picture("edit-minus-after")
        go(on(said("Insieme", 3)), f"Togli {files}", fault=Wrong)
        picture("edit-minus-folder")
        # Out of a folder it goes on the Home, to the nearest cell that is free.
        inside.remove(apps[files])
        places[files] = (0, 3, 4, 1, 1)
        should(lambda: beside(files, 18), (places, dock, [inside]), f"a touch 18 dp beside the button of {files}, in an open folder", 2)
    finally:
        start_with(first)
        home()
    return f"{room}. From 18 dp beside its button a touch takes away a widget, an icon, one of the dock and one of a folder, and from 30 dp nothing; from the button and from its middle an icon is carried"


def edit_panes():
    """How much glass is drawn for a Home that is being changed, where everything trembles, as on a phone: a page of four by
    six and one of six by eight, all full. There is a button on each thing, and one that were of glass would be drawn again at
    every frame, as many as there are. The Home isn't worked out for the trembling, and no shader is made."""
    home()
    first, said_so = settings(), []

    def record():
        home()
        look()
        bring("Misure")
        go(lambda: tap("Misure"), "Registra 10 secondi", "Memoria in uso")
        tap("Registra 10 secondi")
        time.sleep(1.5)
        # The movements are on only once the finger has gone: with them it is seen late, and passes for a short touch.
        touch("swipe", 150, y, 150, y, 1200)
        time.sleep(0.5)
        scale = "settings {} global animator_duration_scale {}"
        usual = adb("shell", scale.format("get", "")).strip()
        adb("shell", scale.format("put", 1))
        try:
            time.sleep(5)
            (OUT / f"edit-panes-{cols}x{rows}.png").write_bytes(adb("exec-out", "screencap", "-p", binary=True))
        finally:
            adb("shell", scale.format("put", usual) if re.fullmatch(r"[\d.]+", usual) else scale.format("delete", ""))

    try:
        for cols, rows, dock in ((4, 6, 4), (6, 8, 6)):
            start_with(first | {"theme": "light", "icons": "colour", "home": seen_home(first, cols, rows, dock)})
            home()
            y = centre(find("Cerca"))[1]
            go(record, "Dieci secondi di Home", fault=Wrong, within=30)
            frames, homes, tiles, panes, shaders = measured()
            said_so.append(f"{cols}x{rows}: {panes} panes in {frames} frames, {panes / max(frames, 1):.1f} a frame, the Home worked out {homes} times and its tiles {tiles}, {shaders} shaders")
            home()
            if frames < 8 or tiles < cols * (rows - 2):
                raise Unseen(f"the Home was not seen to be changed while it was measured. {'; '.join(said_so)}")
            # The bar and the dock, once: one button of glass would be another in every frame. And each tile is worked out as the
            # change begins, for the button that comes on it, and not for the trembling.
            if shaders or homes > 5 or tiles > 3 * (cols * rows + dock) or panes > frames // 2:
                raise Wrong(f"of a Home that is being changed more is drawn or worked out than there should be. {'; '.join(said_so)}")
    finally:
        start_with(first)
        home()
    return "; ".join(said_so)


# What the Home is looked at in while it is changed: a name for the picture, a theme, the photo behind it or none, how many
# times larger the letters of the phone are, and how many points of the emulator go to an inch, for a screen as narrow as
# 360 dp in place of its own 411, or as 320, which is as narrow as they come.
CHANGED = (("light", "light", None, 1, None), ("dark", "dark", None, 1, None), (PAPER, PAPER, None, 1, None), ("monokai", "monokai", None, 1, None),
           ("light-on-a-dark-photo", "light", "night.png", 1, None), ("light-narrow", "light", None, 1, 480),
           ("letters-200", "light", "night.png", 2, None), ("letters-200-narrow", "light", "night.png", 2, 480), ("letters-200-narrowest", "light", None, 2, 540))


def off_middle(box):
    """How far, in points, what is written on the full button in this [box] is from being in the middle of it. A word that has no
    room ends with three dots, which are narrower than what they stand for: it begins where it would, and ends before."""
    full, middle, wide = bytes.fromhex(themed("accent")[1:]), (box[1] + box[3]) // 2, box[2] - box[0]
    rows = pixels((box[0], middle - dp(8), box[2], middle + dp(8)))
    written = [x for x in range(dp(4), wide - dp(4)) if any(abs(row[x * 4 + i] - full[i]) > 60 for row in rows for i in range(3))]
    if not written:
        raise Unseen(f"nothing is written on the button at {box}")
    return abs(written[0] - (wide - 1 - written[-1]))


def edit_seen():
    """Pictures of the Home while it is changed, for whoever looks at them: as it is on a new phone, under four themes, over a
    dark photo with a light theme, with the menu of an app too, on a screen of 360 dp, and there, on one of 320 and on one as
    wide as this with letters twice as large, where the menu has to be whole too; and one full of icons, six by eight. What is
    counted is that the five things of the bar are there each time, with the word of the way out whole, and that something
    takes away each thing of the page."""
    home()
    first, faults = settings(), []
    put_photos()
    larger = "settings put system font_scale {}"

    def pictured(name, saved):
        """The picture first, and what is wrong at the end: all of them are for who looks at them."""
        start_with(saved)
        home()
        edit()
        picture(f"edit-seen-{name}")
        lost = [button for button in ("Widget", "Aspetto", "Pagine e griglia", TAKE_BACK, "Fine") if not find(button)]
        if lost:
            faults.append(f"{name}: in the bar there is no {', no '.join(lost)}")
        elif (off := off_middle(find("Fine"))) > dp(4):
            faults.append(f"{name}: the word of the way out is cut, it is {off} points off the middle of its button")
        away = [one for names, _ in screen() for one in names if one.startswith("Togli ")]
        there = len(saved["home"].get("dock", [])) + sum(not tile.get("page") for tile in saved["home"]["tiles"])
        if len(away) != there:
            faults.append(f"{name}: {len(away)} buttons take something away, of the {there} things on the page and in the dock: {', '.join(away)}")

    try:
        for name, id, behind, letters, narrow in CHANGED:
            if letters > 1 or narrow:
                adb("shell", larger.format(letters) + (f"; wm density {narrow}" if narrow else ""))
                time.sleep(3)
            pictured(name, {**first, "theme": id, "photo": behind})
            if name in ("light-on-a-dark-photo", "letters-200-narrow"):
                # A menu keeps the glass of the theme there, and casts its shadow on the photo.
                used()
                held_menu(CALENDAR[0], "Modifica Home")
                picture("edit-seen-menu-on-a-dark-photo" if letters == 1 else "edit-seen-menu-letters-200")
            if letters > 1 or narrow:
                adb("shell", larger.format(1.0) + "; wm density reset")
                time.sleep(3)
        pictured("full", {**first, "theme": "light", "photo": None, "home": seen_home(first, 6, 8, 6)})
    finally:
        adb("shell", larger.format(1.0) + "; wm density reset")
        time.sleep(3)
        start_with(first)
        home()
    if faults:
        raise Wrong("; ".join(faults))
    return f"{len(CHANGED) + 1} pictures: {', '.join(name for name, *_ in CHANGED)} and full"


def edit_undo():
    """What a hand takes away while the Home is changed comes back with the button of the bar, from the last thing to the
    first: a widget of another app, somebody of the address book in the dock, an app of the first page. Each is said when it
    goes, and when it is back. Meanwhile Android still keeps the widget, and still counts the shortcut, also after the screen
    has been off: neither could be made again from here. Undone, the Home that is saved is to the letter the one of before
    each, the widget is drawn, on its page, where the Home has gone by itself, and the shortcut opens. The button has nothing
    to take back before the first and after the last. A widget that is added meanwhile goes with it too, and one made over in
    its editor is again as it was. Taken away again, and the Home left so, Android keeps neither, nor does myGlass anything of
    them. And a shortcut that is away when myGlass is ended, with the Home still being changed, is let go once it starts
    again."""
    home()
    saved = settings()
    known = pin_kept()[0]
    contact = next((key for key in pins(saved, CONTACTS[1]) if known.get(key, {}).get("label") == PERSON), None)
    action = next((key for key in pins(saved, PHONE_SETTINGS[1]) if known.get(key, {}).get("label")), None)
    battery = named_tile(BATTERY, saved)
    apps = [key for key in looks_apps(saved) if "/" in key and "/shortcut:" not in key]
    files, calendar = (next((key for key in apps if key.startswith(f"{package}/")), None) for _, package in (FILES, CALENDAR))
    line = [key for key in apps if key not in (files, calendar)][:2]
    if not contact or not action or not battery or not files or not calendar or len(line) < 2:
        raise Unseen(f"the check before this did not leave on the Home {PERSON}, an action of {PHONE_SETTINGS[0]}, {BATTERY}, and {FILES[0]} and {CALENDAR[0]}: {pins(saved)}, {apps}")
    tiles = [{**battery, "page": 0, "col": 0, "row": 0}, {"id": "undo-calendar", "app": calendar, "col": 0, "row": 4}, {"id": "undo-files", "app": files, "col": 3, "row": 4}]
    # It is started again with this, and with the widget, by what puts that one on a page of its own.
    adb("shell", f"cat > {SETTINGS}", input=json.dumps({**saved, "theme": "light", "photo": None, "home": {"tiles": tiles, "dock": [*line, action, contact]}}))
    a_guest()
    label = guest["label"]
    before = settings()["home"]
    if not find(HIM) or len(before["dock"]) != 4:
        raise Unseen(f"the Home that was written is not there. The dock is {before.get('dock')}, and on the screen there are: {words()}")
    android = lambda: {"the widget": guest["id"] in kept(), "the shortcut": pin_id(contact) in counted(CONTACTS[1])}

    def away(name):
        """A touch on the button that takes this away. The Home as it was saved before."""
        minus(name)
        was = settings()["home"]
        saves(lambda: find(f"Togli {name}") and tap(f"Togli {name}"), lambda now: now["home"] != was, f"a Home without {name}")
        if not on_screen(lambda: find(f"Tolto: {name}")):
            raise Wrong(f"{name} was taken away, and nothing says so to who can't see it. On the screen: {words()}")
        return was

    # A screen reader says only words that are others than those of a moment before.
    says = iter(("Modifica annullata", "Annullata un’altra modifica") * 3)

    def undo(was, name, there=True):
        """A touch on the button that undoes: the Home [was] so before something was done with this. After it that is [there], or not."""
        saves(lambda: settings()["home"] != was and find(TAKE_BACK) and tap(TAKE_BACK), lambda now: now["home"] == was, f"the Home as it was before that was done with {name}")
        if not wait("Fine", within=20) or not on_screen(lambda: bool(find(name)) == there, 20):
            raise Wrong(f"undone, {name} should {'' if there else 'not '}be on the Home that is being changed. On the screen: {words()}")
        word = next(says)
        if not wait(word):
            raise Wrong(f"it was undone, and nothing says {word} to who can't see it. On the screen: {words()}")

    edit()
    if undoes() is not False:
        raise Wrong(f"nothing was changed yet, and the button that undoes {'is not in the bar' if undoes() is None else 'has something to take back'}")
    homes = [(away(label), label), (away(HIM), HIM)]
    # Over the rows of that page, where there is nothing now.
    touch("swipe", 120, 700, 960, 700, 1500)
    if not wait(FILES[0], BATTERY):
        raise Unseen(f"the page of the Home did not turn. On the screen: {words()}")
    homes.append((away(FILES[0]), FILES[0]))
    picture("edit-undo-taken")
    if undoes() is not True:
        raise Wrong("three things were taken away, and the button of the bar has nothing to take back")
    if not all(android().values()):
        raise Wrong(f"they can still be put back, and Android has let them go already: {android()}")
    if not until(lambda: pin_kept()[0].get(contact, {}).get("taken")):
        raise Wrong(f"it is not written down that the shortcut was taken away: if myGlass ended now, nobody would let it go. Of it there is {pin_kept()[0].get(contact)}")
    # The screen goes off by itself in the hand of who stops to think. What is let go of then, is so in a moment.
    stops = lambda: adb("shell", "logcat -d -b events -s wm_on_stop_called").count(f"{APP}.MainActivity")
    stopped = stops()
    touch("keyevent", "KEYCODE_SLEEP")
    hidden = until(lambda: stops() > stopped, 20)
    time.sleep(3)
    still = android()
    screen_off(lambda: True)
    if not hidden:
        raise Unseen("the screen was put off, and under it the Home was not seen to stop")
    if not all(still.values()):
        raise Wrong(f"the screen went off while the Home was being changed, and Android has let them go: {still}")
    if not wait("Fine", within=20) or undoes() is not True:
        raise Wrong(f"the screen was off for a moment, and the button of the bar has nothing to take back. On the screen: {words()}")
    for was, name in reversed(homes):
        undo(was, name)
    picture("edit-undo-back")
    drawn("Put back")
    if not all(android().values()) or not until(lambda: contact in pin_kept()[0] and not pin_kept()[0][contact].get("taken")):
        raise Wrong(f"all is back on the Home, and Android keeps {android()}, myGlass of the shortcut {pin_kept()[0].get(contact)}")
    if undoes() is not False:
        raise Wrong("all is as it was, and the button still has something to take back")
    # What a hand adds meanwhile, and what it makes over in the editor, is as much its own.
    was = settings()["home"]
    go(lambda: tap("Widget"), "Nuovo widget", BIG_CLOCK)
    saves(lambda: find("Nuovo widget") and tap(BIG_CLOCK), lambda now: now["home"] != was, f"a Home with {BIG_CLOCK}")
    if not wait(BIG_CLOCK, "Fine"):
        raise Wrong(f"{BIG_CLOCK} was added, and is not on the Home that is being changed. On the screen: {words()}")
    added = settings()["home"]
    framed(BIG_CLOCK, find(BIG_CLOCK), on(BIG_CLOCK))
    go(on(BIG_CLOCK), "Salva", "Anello", fault=Wrong)
    go(lambda: tap("Anello"), "Salva", "Batteria")
    saves(lambda: find("Salva") and tap("Salva"), lambda now: now["home"] != added, f"a Home with {BIG_CLOCK} made over")
    # The editor has a button of the same name: that has to be gone first.
    if not wait("Fine", BIG_CLOCK, within=20):
        raise Wrong(f"{BIG_CLOCK} was made over, and the Home that is being changed is not back. On the screen: {words()}")
    undo(added, BIG_CLOCK)
    undo(was, BIG_CLOCK, there=False)
    if undoes() is not False:
        raise Wrong("the widget that was added is gone, and the button still has something to take back")
    used()
    to_card("Put back in the dock", on(HIM))
    home()

    guest_page()
    edit()
    away(label)
    away(HIM)
    used()
    if not until(lambda: not any(android().values()), 30):
        raise Wrong(f"the Home was left without them, and Android still keeps them: {android()}")
    if not until(lambda: contact not in pin_kept()[0], 20):
        raise Wrong(f"the Home was left without the shortcut, and myGlass still keeps something of it: {pin_kept()[0].get(contact)}")
    named = of_app(known[action]["label"], PHONE_SETTINGS[0])
    edit()
    away(named)
    there = lambda: pin_id(action) in counted(PHONE_SETTINGS[1])
    if not there():
        raise Wrong(f"{named} can still be put back, and Android has let it go already")
    restart()
    home(fault=Wrong)
    if find(named) or not until(lambda: not there() and action not in pin_kept()[0], 30):
        raise Wrong(f"myGlass was ended after {named} was taken away, and started again: on the Home there are {pins()}, Android counts {counted()}, and myGlass keeps {list(pin_kept()[0])}")
    return (f"{label}, {HIM} and {FILES[0]} away and back, with the screen off in between; {BIG_CLOCK} added and made over, and gone again; "
            f"left without the first two, Android keeps neither; {named} let go after a force-stop")


# What the menus are looked at on: a name for the pictures, the photo behind the light theme, or none, and what else of the
# settings. The dark photo turns the Home; with icons of glass a copy of one is a pane more.
MENUS = (("light", None, {}), ("on-a-dark-photo", "night.png", {}), ("glass", "night.png", {"icons": "glass"}))
# How much larger the copy of what a menu is of is than that, over the slab: Motion.HELD, as large as what is carried.
LIFTED = 1.07


def unlike(was, was_box, now, now_box, middles, shift=(0, 0), by=LIFTED):
    """How much of [now], the [pixels] of [now_box], is not [was], those of [was_box] on a picture of before, grown [by] around
    one of these [middles]: the one where it is least. A point of now was [shift] further on, and nearer that middle by as
    much as it has grown; what has no point of before to come from is not counted, and one point in four is looked at. Two
    colours are the same when no part of them is more than 24 apart, as in [quarters]."""
    high, wide = len(was), len(was[0]) // 4
    least = 1.0
    for mx, my in middles:
        other = many = 0
        for y in range(0, len(now), 2):
            row = now[y]
            # Where it comes from on the picture of before, in its pixels, whose middles are half a pixel in.
            sy = my + (now_box[1] + y + 0.5 - my) / by + shift[1] - was_box[1] - 0.5
            if not 0 <= sy <= high - 1:
                continue
            y0 = min(int(sy), high - 2)
            fy = sy - y0
            above, below = was[y0], was[y0 + 1]
            for x in range(0, len(row) // 4, 2):
                sx = mx + (now_box[0] + x + 0.5 - mx) / by + shift[0] - was_box[0] - 0.5
                if not 0 <= sx <= wide - 1:
                    continue
                x0 = min(int(sx), wide - 2)
                fx = sx - x0
                many += 1
                for i in range(3):
                    a = above[x0 * 4 + i] * (1 - fx) + above[x0 * 4 + 4 + i] * fx
                    b = below[x0 * 4 + i] * (1 - fx) + below[x0 * 4 + 4 + i] * fx
                    if abs(a * (1 - fy) + b * fy - row[x * 4 + i]) > 24:
                        other += 1
                        break
        if many:
            least = min(least, other / many)
    return least


def steps(rows):
    """How sharp what these [pixels] show is: the largest step of light between two points side by side in a row, in the row
    where it is the middle one. The slab of a menu, a small picture stretched over the screen, has none."""
    return sorted(max(abs(light_of(row, x) - light_of(row, x + 1)) for x in range(len(row) // 4 - 1)) for row in rows)[len(rows) // 2]


def menu_seen():
    """Pictures of the menu of a thing of the Home, for whoever looks at them: of an app on the page, with its actions, of one
    in the dock, of one in an open folder, and of a widget; under the light theme, and with a dark photo behind it, also with
    icons of glass. What is counted is that the menu says whose it is: that icon is lifted over the slab, as it was and as much larger as what is
    carried, while the one beside it has gone under the slab, the wallpaper blurred, where nothing is sharp; what the widget
    shows stays as it was, over the slab that is behind it too; and no row of the menu lies over it."""
    home()
    first = settings()
    clock, battery = named_tile(BIG_CLOCK, first), named_tile(BATTERY, first)
    keys = looks_apps(first) + [key for folder in folders(first).values() for key in folder.get("apps", [])]
    keys = list(dict.fromkeys(key for key in keys if "/shortcut:" not in key))
    apps = {name: next((key for key in keys if key.startswith(f"{package}/")), None) for name, package in (PHONE_SETTINGS, GALLERY, FILES, CLOCK, CALENDAR, CONTACTS)}
    others = [key for key in keys if key not in apps.values()]
    if not clock or not battery or not all(apps.values()) or len(others) < 4:
        raise Unseen(f"the Home has not {BIG_CLOCK}, {BATTERY}, {', '.join(apps)} and four more apps: {keys}")
    tiles = [
        {**clock, "page": 0, "col": 0, "row": 0},
        {**battery, "page": 0, "col": 0, "row": 2},
        *({"id": f"menu-{col}-{row}", "app": app, "col": col, "row": row} for app, (col, row) in zip((apps[PHONE_SETTINGS[0]], apps[GALLERY[0]], *others[:4]), ((2, 2), (3, 2), (2, 3), (0, 4), (1, 4), (2, 4)))),
        {"id": "menu-folder", "folder": {"apps": [apps[FILES[0]], apps[CLOCK[0]], *others[:3]], "name": "Insieme"}, "col": 3, "row": 3},
    ]
    dock = [apps[CONTACTS[0]], apps[CALENDAR[0]], *others[2:4]]
    # What it is of, the icon beside it, and rows that are always there: a widget has no icon, and what it is of may be bare.
    menus = {"page": (PHONE_SETTINGS[0], GALLERY[0], "Informazioni app"), "dock": (CALENDAR[0], GALLERY[0], "Rimuovi dal dock"),
             "folder": (FILES[0], CLOCK[0], OUT_OF_FOLDER), "widget": (BATTERY, None, "Rimuovi dalla Home")}
    put_photos()
    # All the pictures first, and what is wrong at the end: they are for who looks at them.
    said_so, faults = [], []

    def middle(name):
        """The middle of an icon as it is on the screen now, a box around it, and what is there."""
        x, y = icon_in(boxes[name])
        box = (x - dp(14), y - dp(14), x + dp(14), y + dp(14))
        return (x, y), box, pixels(box)

    try:
        for ground, behind, more in MENUS:
            start_with({**first, "theme": "light", "photo": behind, **more, "home": {"tiles": tiles, "dock": dock}})
            home()
            placed(*(name for name, *_ in menus.values()))
            for what, (name, beside, row) in menus.items():
                if what == "folder":
                    go(on(said("Insieme", 5)), name, beside, fault=Wrong)
                boxes = {one: find(one) for one in (name, beside) if one}
                if not all(boxes.values()):
                    raise Unseen(f"{ground}: there is no {' or no '.join(one for one, box in boxes.items() if not box)} to look at. On the screen: {words()}")
                place = None if beside else widget_box(name)
                was = {one: middle(one) for one in boxes} if beside else pixels(place)
                held_menu(name, row)
                picture(f"menu-seen-{ground}-{what}")
                top, bottom = boxes[name][1] + dp(12), boxes[name][3] - dp(12)
                over = [text for text, box in menu_rows() if box[1] < bottom and box[3] > top]
                if over:
                    faults.append(f"{ground}, {what}: the menu of {name} lies over it: {', '.join(over)}")
                if beside:
                    (x, y), box, before = was[name]
                    # Where the picture of the icon has its middle, which is where it grows from, within a few points.
                    near = [(x + across, y + down) for across in range(-dp(3), dp(3) + 1, 2) for down in range(-dp(3), dp(3) + 1, 2)]
                    now = pixels(box)
                    lifted, still = unlike(before, box, now, box, near), unlike(before, box, now, box, [(x, y)], by=1)
                    gone = sum(quarters(was[beside][2], pixels(was[beside][1]))) / 4
                    sharp = steps(pixels(was[beside][1]))
                    said_so.append(f"{ground}, {what}: {lifted:.1%} of it is not as it was, {LIFTED} times as large, and {still:.1%} not as "
                                   f"large as it was; {beside} is {gone:.0%} changed, and {sharp:.3f} sharp")
                    # As it was, but for what the graphics card does with a larger picture of it, and larger: an icon with nothing
                    # sharp in the middle may look the same both ways. And nothing sharp of what is under the slab.
                    right = lifted <= 0.05 and lifted <= still and gone >= 0.5 and sharp < 0.03
                else:
                    # Where the names of the apps are dark it has a thread around it too: that it stays as it was is hardly seen there.
                    right, seen_ = says_whose(place, was, thread=not behind)
                    said_so.append(f"{ground}, {what}: {seen_}")
                if not right:
                    faults.append(f"the menu of {name} doesn't say whose it is. {said_so[-1]}")
                touch("keyevent", "KEYCODE_BACK")
                if not on_screen(lambda: not find(row)):
                    raise Wrong(f"{ground}: Back did not close the menu of {name}. On the screen: {words()}")
                if what == "folder":
                    home()
    finally:
        start_with(first)
        home()
    if faults:
        raise Wrong("; ".join(faults))
    return "; ".join(said_so)


def menu_listed():
    """The menu of an app in the list of all of them that has gone half up behind the field, under which that scrolls. The
    slab covers all of it, the field too, whose edge is not seen any more; and the copy of its icon is whole, what was behind
    the field too, as it was before the list moved and as much larger as what is carried. There are few apps here: the list
    is longer than the screen with three of them to a row, large, and all of the screen larger."""
    home()
    first = settings()
    name = CONTACTS[0]
    try:
        start_with(first | {"theme": "light", "icons": "colour", "iconSize": 1.3, "lettering": "large", "names": True, "home": seen_home(first, 3, 4, 3)})
        adb("shell", "wm density 540")
        app_list()
        field, box = settled(lambda: (find(FIELD), find(name)))
        if not field or not box:
            raise Unseen(f"the list of the apps has not its field and {name}. On the screen: {words()}")
        end = field[3]
        middle = (box[0] + box[2]) // 2
        # The icon, whole, which is at the top of its place, and over its name, which is 25 dp high with what there is before it.
        icon_box = (middle - dp(16), box[1], middle + dp(16), box[3] - dp(26))
        icon = pixels(icon_box)
        # The first 8 dp of a finger only say that it moves.
        with no_hold():
            drag((540, 1600), (540, 1600 - (box[1] - end + dp(22)) - dp(8)))
        now = settled(lambda: find(name))
        up = box[3] - now[3] if now else 0
        behind = end - box[1] + up
        if not dp(14) < behind < dp(34):
            raise Unseen(f"the list did not take {name} half up behind its field, but {behind} px. On the screen: {words()}")
        # The edge of the field, as far from the icon as it goes: the copy and its shadows are not there.
        side = field[0] + dp(28) if middle > (field[0] + field[2]) // 2 else field[2] - dp(32)
        edge = (side, end - dp(8), side + dp(4), end + dp(8))

        def across():
            """How sharp it is there from the top down: the [steps] of its columns."""
            rows = pixels(edge)
            return steps([b"".join(row[x * 4:x * 4 + 4] for row in rows) for x in range(len(rows[0]) // 4)])

        before = across()
        held_menu(name, "Informazioni app")
        picture("menu-list-held")
        after = across()
        # What of the icon was behind the field, and some of what was seen of it: of the copy, where the icon was, moved up.
        top = box[1] - up
        seen_box = (middle - dp(12), top + dp(6), middle + dp(12), now[3] - dp(30))
        # Its middle is in the middle of its place, as far down as half of how large the icon is, which is not known here.
        near = [(middle + x, top + y) for x in range(-dp(2), dp(2) + 1, 2) for y in range(dp(22), dp(50), 3)]
        copy = pixels(seen_box)
        whole, still = unlike(icon, icon_box, copy, seen_box, near, shift=(0, up)), unlike(icon, icon_box, copy, seen_box, near[:1], shift=(0, up), by=1)
        seen_ = (f"{name} is {behind} px up behind the field, whose edge is {before:.3f} sharp before and {after:.3f} with the menu; "
                 f"of the copy, {whole:.1%} is not the icon, {LIFTED} times as large, and {still:.1%} not as large as it was")
        if after > 0.02:
            raise Wrong(f"the slab does not cover the field of the list. {seen_}")
        if whole > 0.05 or whole > still:
            raise Wrong(f"the menu does not say whose it is: the copy of the icon is not whole, or not lifted. {seen_}")
        return seen_
    finally:
        adb("shell", "wm density reset")
        start_with(first)
        home()


# The private space of Android, from Android 15: a profile that its owner locks, whose apps a Home shows apart from the
# others and only while it is open (see .claude/note/elenco.md). Made here from the shell as Settings makes it, with
# the clock of the emulator in it, and started. The phone has no lock, so a space that was never set up opens without asking
# for one, as UserManagerService lets it (requestQuietModeEnabled): with a lock Android asks for it, and space_pin has one,
# for as long as it looks at that.
SPACE_NAME = "Spazio privato"
# Its buttons, by what they say to who has the screen read: their words are "Sblocca" and "Blocca". And the row of the search.
SPACE_OPEN, SPACE_CLOSE, SPACE_ROW = "Sblocca lo spazio privato", "Blocca lo spazio privato", "Apri lo spazio privato"
SPACE_SETTINGS = "Impostazioni dello spazio privato"
# The number that Android gives to the user of the space, once it is made.
space_user = ""
# The lock that the phone has in space_pin.
PIN = "1234"


def a_space():
    global space_user
    made = adb("shell", "pm create-user --profileOf 0 --user-type android.os.usertype.profile.PRIVATE Privato 2>&1")
    number = re.search(r"created user id (\d+)", made)
    if not number:
        raise NoStart(f"the emulator makes no private space: {' '.join(made.split())[:300]}")
    space_user = number[1]
    put = adb("shell", f"pm install-existing --user {space_user} {CLOCK[1]} 2>&1")
    if "installed for user" not in put:
        raise NoStart(f"the clock of the emulator is not put in the private space: {' '.join(put.split())[:300]}")
    started = adb("shell", f"am start-user -w {space_user} 2>&1")
    settle(60)
    quiet, state, _ = space_said()
    if quiet or state != "RUNNING_UNLOCKED":
        raise NoStart(f"the private space did not start: Android says {state}{' and quiet' if quiet else ''}. {' '.join(started.split())[:300]}")


def space_said():
    """What Android says of the private space: whether it is quiet, which is locked; how it is running; and its serial
    number, which is in the keys of its apps (AppEntry)."""
    said = adb("shell", "dumpsys", "user").partition(f"UserInfo{{{space_user}:")[2].split("UserInfo{")[0]
    if not said:
        raise Wrong(f"Android has no user {space_user} any more")
    flags, state, serial = (re.search(pattern, said) for pattern in (r"Flags: \d+ \(([^)]*)\)", r"State: (\S+)", r"serialNo=(\d+)"))
    return "QUIET_MODE" in (flags[1] if flags else ""), state[1] if state else "", serial[1] if serial else space_user


def to_the_end():
    """The list of the apps scrolled until it moves no more: the private space is the last thing in it."""
    still = 0
    for _ in range(10):
        before = screen()
        touch("swipe", 540, 1900, 540, 900, 800)
        time.sleep(1)
        still = still + 1 if screen() == before else 0
        if still == 2:
            return


def space_glass(within=30):
    """The list of the apps, at its end: the box of the name of the private space there, or None. Android tells myGlass of
    the space a moment after it changes."""
    app_list()
    end = time.monotonic() + within
    while True:
        to_the_end()
        title = find(SPACE_NAME)
        if title or time.monotonic() > end:
            return title
        time.sleep(2)


def in_glass(title):
    """The clocks under the name of the space: the one in its glass."""
    return [box for names, box in screen() if CLOCK[0] in names and len(box) == 4 and box[1] > title[3]]


def space_in_sight():
    """The space is open, and its clock is whole in its glass, and not cut by the edge of the screen: an icon and a name are
    higher than this together."""
    title = find(SPACE_NAME)
    return title and find(SPACE_CLOSE) and any(box[3] - box[1] > dp(80) for box in in_glass(title))


def lock_space():
    """Blocca, in the list: Android has the space quiet. Nothing, if it has it so already."""
    if space_said()[0]:
        return
    if not space_glass() or not find(SPACE_CLOSE):
        raise Unseen(f"the space is not open in the list of the apps. On the screen: {words()}")
    tap(SPACE_CLOSE)
    if not until(lambda: space_said()[0], 20):
        raise Wrong(f"after Blocca Android has not locked the space: {space_said()}. On the screen: {words()}")


def opened_in(package, user):
    """Android has an activity of that app in that user, and myGlass is not in front."""
    activities = adb("shell", "dumpsys", "activity", "activities")
    return bool(re.search(rf"ActivityRecord\{{\S+ u{user} {re.escape(package)}/", activities)) and front(activities) not in (APP, None)


def space_list():
    """The private space is the last thing in the list of the apps: a glass with its name, open as the shell left it, with
    the clock in it and Blocca, and said open to who has the screen read. Its clock opens from there, in the space."""
    title = space_glass()
    if not title:
        raise Wrong(f"at the end of the list of the apps there is no {SPACE_NAME}, with the space open. On the screen: {words()}")
    clocks, there = in_glass(title), sorted({name for names, box in screen() for name in names if len(box) == 4 and box[1] > title[3]})
    picture("space-glass-open")
    if not find(SPACE_CLOSE) or find(SPACE_OPEN) or not find(f"{SPACE_NAME}, sbloccato"):
        raise Wrong(f"the space is open, and its glass is not said so, or has not Blocca alone. On the screen: {words()}")
    if not clocks:
        raise Wrong(f"under {SPACE_NAME} there is not the clock of the space, but {there}")
    touch("swipe", *centre(clocks[0]) * 2, 60)
    if not until(lambda: opened_in(CLOCK[1], space_user), 20):
        raise Wrong(f"the clock of the space did not open in it: in front there is {front()}. On the screen: {words()}")
    picture("space-clock")
    home()
    # From Android 16 Android offers the page of the space in its settings, and the glass has a button for it.
    if int(adb("shell", "getprop", "ro.build.version.sdk").strip() or 0) < 36:
        return f"Under {SPACE_NAME}: {', '.join(there)}. The clock opened in user {space_user}"
    if not space_glass() or not find(SPACE_SETTINGS):
        raise Wrong(f"Android offers the page of the space, and the glass has no button for it. On the screen: {words()}")
    tap(SPACE_SETTINGS)
    if not until(lambda: front() == "com.android.settings", 20):
        raise Wrong(f"the button did not open the page of the space: in front there is {front()}. On the screen: {words()}")
    picture("space-settings-page")
    home()
    return f"Under {SPACE_NAME}: {', '.join(there)}. The clock opened in user {space_user}, and the button the page of the space in Settings"


def space_menu():
    """The menu of the clock of the private space, held on its glass at the end of the list of the apps: there is no Aggiungi
    alla Home in it, as nothing of the space goes on the Home; and the copy of the clock is lifted over the slab as it is on the
    glass, flat and with no badge, as much larger as what is carried."""
    title = space_glass()
    clocks = in_glass(title) if title else []
    if not clocks:
        raise Wrong(f"under {SPACE_NAME} there is not the clock of the space, with the space open. On the screen: {words()}")
    box = clocks[0]
    middle = (box[0] + box[2]) // 2
    # The icon is at the top of its place, over its name, which is 25 dp high with what there is before it. To the right of
    # its middle as far as where a badge would be, in the corner, and not as far as the curve of that.
    seen_box = (middle - dp(12), box[1] + dp(6), middle + dp(18), box[3] - dp(30))
    before = pixels(seen_box)
    # Held where it is, and not by its name: the other clock, out of the space, may be on the screen too.
    for _ in range(3):
        touch("swipe", *centre(box) * 2, 900)
        if wait("Informazioni app", within=10):
            break
    else:
        raise Wrong(f"held, the clock of the space did not open a menu with Informazioni app. On the screen: {words()}")
    picture("space-menu-held")
    # Its middle is in the middle of its place, as far down as half of how large the icon is, which is not known here.
    near = [(middle + x, box[1] + y) for x in range(-dp(2), dp(2) + 1, 2) for y in range(dp(22), dp(50), 3)]
    now = pixels(seen_box)
    lifted, still = unlike(before, seen_box, now, seen_box, near), unlike(before, seen_box, now, seen_box, near[:1], by=1)
    added = find("Aggiungi alla Home")
    seen_ = f"of the copy of the clock, {lifted:.1%} is not as it was on the glass, {LIFTED} times as large, and {still:.1%} not as large as it was"
    back()
    home()
    if added:
        raise Wrong(f"the menu of an app of the private space has Aggiungi alla Home. {seen_}")
    if lifted > 0.05 or lifted > still:
        raise Wrong(f"the menu does not say whose it is: the copy of the clock is not as it was on the glass, or not lifted. {seen_}")
    return seen_


def space_lock():
    """Blocca locks it: Android has the space quiet, its apps leave the glass, and Sblocca is there in place of Blocca."""
    lock_space()
    if not on_screen(lambda: find(SPACE_OPEN) and not find(SPACE_CLOSE), 20):
        raise Wrong(f"the space is locked, and in its glass there is not Sblocca alone. On the screen: {words()}")
    to_the_end()
    title = find(SPACE_NAME)
    picture("space-glass-locked")
    if not title or not find(f"{SPACE_NAME}, bloccato"):
        raise Wrong(f"the locked space is not at the end of the list, or not said locked. On the screen: {words()}")
    if in_glass(title):
        raise Wrong(f"the space is locked, and its clock is still in the list. On the screen: {words()}")
    return f"Android says {space_said()[1]}"


def space_unlock():
    """Sblocca asks Android to open it: here, with no lock, it opens at once, and its clock is in the glass again."""
    if not space_glass() or not find(SPACE_OPEN):
        raise Unseen(f"the space is not locked in the list of the apps. On the screen: {words()}")
    tap(SPACE_OPEN)
    if not on_screen(lambda: find(SPACE_CLOSE), 30):
        raise Wrong(f"after Sblocca the space did not open: Android says {space_said()}. On the screen: {words()}")
    to_the_end()
    title = find(SPACE_NAME)
    picture("space-glass-unlocked")
    if not title or not in_glass(title):
        raise Wrong(f"the space is open again, and its clock is not in the glass. On the screen: {words()}")
    quiet, state, _ = space_said()
    if quiet or state != "RUNNING_UNLOCKED":
        raise Wrong(f"the glass says open, and Android says {state}{' and quiet' if quiet else ''}")
    return f"Android says {state}"


def space_search():
    """The search finds the clock of the space while it is open, and not while it is locked. The name of the space, written
    whole, finds a row that opens it; and once it is open, the same words find its apps."""
    def clocks():
        """The clocks among the apps found, which are narrow: one for each place, as uiautomator says two things of each."""
        xs = sorted(centre(box)[0] for names, box in screen() if CLOCK[0] in names and len(box) == 4 and box[2] - box[0] < 540)
        return sum(not at or x - xs[at - 1] > 60 for at, x in enumerate(xs))

    look_for("orologio", CLOCK[0])
    open_found = clocks()
    picture("space-search-open")
    lock_space()
    look_for("orologio", CLOCK[0])
    closed_found = clocks()
    picture("space-search-closed")
    if open_found != closed_found + 1:
        raise Wrong(f"with the space open the search finds {open_found} clocks, and with it locked {closed_found}")
    look_for("spazio privato", SPACE_ROW)
    picture("space-search-row")
    tap(SPACE_ROW)
    if not until(lambda: not space_said()[0], 30):
        raise Wrong(f"the row of the search did not open the space: Android says {space_said()}. On the screen: {words()}")
    if not on_screen(lambda: find(CLOCK[0]) and not find(SPACE_ROW), 20):
        raise Wrong(f"the space is open, and the same words do not find its clock in place of the row. On the screen: {words()}")
    picture("space-search-opened")
    home()
    return f"Clocks found: {open_found} with the space open, {closed_found} with it locked"


def space_hidden():
    """Where Android is told to hide the space while it is locked (as Settings does, Spazio privato, Nascondi), the list of
    the apps has nothing of it then, and the search finds the row that opens it; open, it is in the list again."""
    sdk = int(adb("shell", "getprop", "ro.build.version.sdk").strip() or 0)
    if sdk < 36:
        raise Unseen(f"Android {sdk} has no way to tell it to a Home: LauncherUserInfo.getUserConfig is from Android 16")
    try:
        adb("shell", "settings put secure hide_privatespace_entry_point 1")
        lock_space()
        if not on_screen(lambda: not find(SPACE_NAME) and not find(SPACE_OPEN), 20) or space_glass(within=5):
            raise Wrong(f"hidden and locked, the space is still in the list of the apps. On the screen: {words()}")
        picture("space-hidden-list")
        look_for("spazio privato", SPACE_ROW)
        picture("space-hidden-row")
        tap(SPACE_ROW)
        if not until(lambda: not space_said()[0], 30):
            raise Wrong(f"the row of the search did not open the hidden space: Android says {space_said()}")
        if not space_glass() or not find(SPACE_CLOSE):
            raise Wrong(f"hidden but open, the space is not in the list of the apps. On the screen: {words()}")
        picture("space-hidden-open")
    finally:
        adb("shell", "settings delete secure hide_privatespace_entry_point")
        home()
    return f"Android {sdk}"


@contextmanager
def locked_by_pin():
    """The phone has a lock meanwhile, as that of whoever has a private space. It goes whatever happens: with a phone that stays
    locked none of the checks after could do anything. Until then its screen never goes off, and nobody else asks for it."""
    try:
        said = adb("shell", f"locksettings set-pin {PIN} 2>&1")
        if "Pin set" not in said:
            raise Unseen(f"Android takes no PIN: {' '.join(said.split())[:200]}")
        yield
    finally:
        for _ in range(4):
            said = adb("shell", f"locksettings clear --old {PIN} 2>&1; locksettings set-disabled true; input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard")
            # The second is what it says when there is none.
            if "cleared" in said or "no password" in said:
                break
            time.sleep(10)
        else:
            raise Unseen(f"the PIN does not go away, and the phone stays locked: {' '.join(said.split())[:200]}")


def lock_asked():
    """The page of Android that asks for the lock of the phone, in front now, or None."""
    said = adb("shell", "dumpsys", "activity", "activities")
    found = re.search(r"^ *(?:topResumedActivity=|ResumedActivity: )ActivityRecord\{\S+ u\d+ com\.android\.settings/([\w.]+)", said, re.M)
    return found[1].rpartition(".")[2] if found else None


def ask_for_space():
    """Sblocca touched, in the list, at whose end the space is, locked: the page of Android that asks for the lock then."""
    if space_said()[0]:
        space_glass()
    else:
        lock_space()
    if not on_screen(lambda: find(SPACE_OPEN) and not find(SPACE_CLOSE), 20):
        raise Unseen(f"the space is not locked at the end of the list. On the screen: {words()}")
    tap(SPACE_OPEN)
    if not until(lock_asked, 20):
        raise Unseen(f"with a PIN on the phone, after Sblocca Android asked for nothing: it says {space_said()}, and in front there is {front()}")
    return lock_asked()


def write_pin():
    """The PIN, written where Android asks for it, by a finger on its keyboard: whether the space has opened. Not by the keys of a
    keyboard that is plugged in, as those of `input text` are: at the first of them Android gives a caret to the first field of
    every window, also of the Home behind, and there the list from A to Z comes with it."""
    adb("shell", "settings put secure show_ime_with_hard_keyboard 1")
    for _ in range(3):
        if not until(writing, 20):
            raise Unseen(f"{lock_asked()} asks for the PIN, and no keyboard came")
        time.sleep(2)
        top = keyboard_top()
        if not top:
            raise Unseen(f"{lock_asked()} asks for the PIN with a keyboard, and Android does not say where it begins")
        # Its numbers are in rows of three, whether or not there is something else after them, in four rows; and at the end of the
        # last one there is what takes the PIN. No picture shows it: Android gives a black one of who asks for the lock.
        row = lambda number: top + dp(206) * (2 * number + 1) // 8
        keys = [(160 + 320 * ((int(digit) - 1) % 3), row((int(digit) - 1) // 3)) for digit in PIN] + [(1000, row(3))]
        adb("shell", "; sleep 0.5; ".join(f"input tap {x} {y}" for x, y in keys))
        if until(lambda: not lock_asked(), 15):
            return until(lambda: space_said()[:2] == (False, "RUNNING_UNLOCKED"), 60)
    return False


def space_pin():
    """On a phone with a lock, as that of whoever has a private space, Sblocca has Android ask for it. Once the PIN is written
    the list is there as it was, at its end, and the space is open in it with all of its clock in sight. Who goes Home instead
    has the Home, and no list that opens by itself. With the collections, for a list that is longer than the screen."""
    global seen
    first = settings()
    there = lambda: find("Cerca") and not find(FIELD)
    start_with({**first, "collections": True})
    try:
        with locked_by_pin():
            page = ask_for_space()
            touch("keyevent", "KEYCODE_HOME")
            if not on_screen(there, 20):
                raise Wrong(f"with {page} asking for the PIN, the Home button did not bring the Home. On the screen: {words()}")
            time.sleep(6)
            seen = None
            if not there():
                raise Wrong(f"with {page} asking for the PIN, the Home button brought the Home, and then the list opened by itself. On the screen: {words()}")
            page = ask_for_space()
            if not write_pin():
                raise Unseen(f"the PIN was written for {page}, and the space did not open: Android says {space_said()}, and in front there is {front()}")
            shown = on_screen(space_in_sight, 20)
            picture("space-pin-opened")
            if not shown:
                raise Wrong(f"after the PIN, asked by {page}, the list is not open at its end with the clock of the space whole in its glass. On the screen: {words()}")
    finally:
        start_with(first)
    return f"Asked by {page}, the Home button brought the Home, and the PIN the list, with the space open at its end"


def space_kept():
    """Nothing of the private space is kept once its clock was opened from the list and found by the search: no key of its
    apps in opened.json, settings.json or search.json, nor in what myGlass writes in the log, nor in the copy of everything,
    made at the end. The clock of the phone, opened from the Home, is counted as ever."""
    serial = space_said()[2]
    key = re.compile(rf"#{serial}(?![0-9A-Fa-f])")
    home()
    tap(CLOCK[0])
    if not until(lambda: opened_in(CLOCK[1], 0), 20):
        raise Unseen(f"the clock of the phone did not open from the Home: in front there is {front()}")
    home()
    if not until(lambda: f"{CLOCK[1]}/" in adb("shell", "cat", COUNTED), 15):
        raise Wrong(f"the clock of the phone opened from the Home is not counted in opened.json: {adb('shell', 'cat', COUNTED)[:300]}")
    found = [path.rpartition("/")[2] for path in (COUNTED, SETTINGS, LOOKS) if key.search(adb("shell", "cat", path))]
    found += [f"the log: {line[:200]}" for line in adb("logcat", "-d", "-s", "myGlass").splitlines() if key.search(line)]
    if found:
        raise Wrong(f"something of the private space is kept, with #{serial}: {'; '.join(found)}")
    # The copy is made of settings.json and search.json, looked at above, and is made once the space is gone: with one on the
    # phone Android's picker in the emulator opens on the recent files, and in the downloads it saves nothing, with the space
    # open or locked (seen with Android 15 and 17; with it open, Android 15 shows the two profiles apart there).
    adb("shell", f"pm remove-user {space_user}")
    if not until(lambda: f"UserInfo{{{space_user}:" not in adb("shell", "dumpsys", "user"), 30):
        raise Unseen(f"opened.json, settings.json, search.json and the log have nothing of it; the space did not go, for the copy")
    home()
    look()
    unfold(COPY, "Esporta")
    go(lambda: find("Save") or tap("Esporta"), "Save", within=25)
    if find("Show roots") and not find("Downloads"):
        go(lambda: tap("Show roots"), "Downloads")
        tap("Downloads")
        time.sleep(2)
    picture("space-kept-picker")
    for _ in range(2):
        if find("Save"):
            tap("Save")
        if until(lambda: front() == APP, 20):
            break
    copies = lambda: adb("shell", "ls -t /sdcard/Download/myGlass-*.zip").split()
    if not wait("Il file è salvato.", within=20) or not copies():
        raise Unseen(f"opened.json, settings.json, search.json and the log have nothing of it; the copy is not saved, by Android's picker: {copies()}. On the screen: {words()}")
    copy = subprocess.run(["adb", "exec-out", "cat", copies()[0]], capture_output=True, timeout=60).stdout
    with zipfile.ZipFile(io.BytesIO(copy)) as inside:
        found += [f"the copy, {name}" for name in inside.namelist() if key.search(inside.read(name).decode("utf-8", "replace"))]
    home()
    if found:
        raise Wrong(f"something of the private space is in the copy, with #{serial}: {'; '.join(found)}")
    return "Neither the files, nor the log, nor the copy made once the space was gone"


def space_collections():
    """With the list in collections the private space is after them, open with its clock, and when it is opened there the list
    goes on with it; and in the list from A to Z, which the field brings, it is at the end under its name, with its clock there
    too. Then the list is as it was."""
    first = settings()
    start_with({**first, "collections": True})
    try:
        app_list()
        if not on_screen(shelves, 20):
            raise Unseen(f"with the collections chosen, the list has none. On the screen: {words()}")
        title = space_glass()
        if not title or not in_glass(title):
            raise Wrong(f"after the collections there is not the private space open, with its clock. On the screen: {words()}")
        picture("space-collections-end")
        # This list is longer than the screen, as with the apps of a person: opened at its end the space grows under the edge.
        lock_space()
        if not on_screen(lambda: find(SPACE_OPEN) and not find(SPACE_CLOSE), 20):
            raise Unseen(f"the space is not locked at the end of the list. On the screen: {words()}")
        tap(SPACE_OPEN)
        if not on_screen(space_in_sight, 30):
            raise Wrong(f"opened at the end of the list the space is not in sight, with its clock whole: it is to be looked for. On the screen: {words()}")
        picture("space-collections-opened")
        to_letters()
        to_the_end()
        heading = find(SPACE_NAME)
        under = [box for names, box in screen() if CLOCK[0] in names and len(box) == 4 and heading and box[1] > heading[3]]
        picture("space-collections-letters")
        if not heading or not under:
            raise Wrong(f"at the end of the list from A to Z there is not the private space with its clock. On the screen: {words()}")
    finally:
        start_with(first)
    return f"After the collections, and at the end of the list from A to Z: {SPACE_NAME}, with {CLOCK[0]}"


# The list of the apps in collections, which Aspetto turns on (Settings.collections). Those of the calls and of the tools are
# there on every emulator, and so are their apps. Each says its name and how many apps it has, to who has the screen read.
# In Aspetto the list is drawn twice, all the apps in a grid and in collections, and one of the two is chosen with a touch.
# The first has the name of the card of the Home's grid too, which is under it: it is the one beside the other.
LISTED, GROUPED = "Griglia", "Raccolte"
TALK, TOOLS = "Chiamate e messaggi", "Strumenti"
TALKING = "Telefono", "Messaggi", "Contatti"
# Those that the emulator has besides, large on the glass of one collection or another.
OTHERS = "Fotocamera", "Galleria", "Calendario", "Impostazioni", "File", CLOCK[0]
SAID_SHELF = re.compile(r"(.+), (\d+) app")
# The one of the apps that somebody has put on the phone, and not of what came with it.
NEWEST = "Nuove"
# From the name of a collection to its glass, and from the edge of the list from A to Z to the middle of its letters, in dp.
TO_SHELF, TO_LETTERS = 8, 20


def shelves():
    """The collections on the screen, by the name under each: {name: (how many apps it says it has, the box of the name)}."""
    found = {}
    for names, box in screen():
        for name in names:
            said = SAID_SHELF.fullmatch(name)
            if said and said[1] in names and len(box) == 4:
                found[said[1]] = int(said[2]), box
    return found


def shelf_of(app):
    """The collections that have this app large on their glass: the names under the glass that its icon is in."""
    places, found = shelves(), []
    for names, box in screen():
        if app not in names or len(box) != 4:
            continue
        x, y = centre(box)
        for name, (_, under) in places.items():
            wide = under[2] - under[0]
            if under[0] <= x <= under[2] and under[1] - wide * 1.15 <= y < under[1]:
                found.append(name)
    return found


def open_shelf(name, apps=TALKING):
    """A collection, held in the middle of its glass, between its apps, where it opens; until these [apps] of it have their
    names."""
    places = shelves()
    if name not in places:
        raise Unseen(f"the list has no collection {name}. On the screen: {words()}")
    under = places[name][1]
    wide = under[2] - under[0]
    x, y = centre(under)[0], int(under[1] - dp(TO_SHELF) - wide / 2)
    field = find(FIELD)
    if field and y - wide / 2 < field[3]:
        raise Unseen(f"the glass of {name} is under the field, and can't be held all. On the screen: {words()}")
    for _ in range(2):
        touch("swipe", x, y, x, y, 4000)
        if on_screen(lambda: any(views(text=app) for app in apps), 10):
            return
    raise Wrong(f"held in the middle of its glass, {name} did not open. On the screen: {words()}")


def to_letters():
    """The field of the list touched, which brings the list from A to Z with the keyboard; and a finger that begins to
    scroll it, which sends the keyboard away with the caret: the screen is at rest only so."""
    field = find(FIELD)
    if not field:
        raise Unseen(f"the list has no field. On the screen: {words()}")
    touch("swipe", *centre(field) * 2, 60)
    if not until(writing, 10):
        raise Unseen("the field was touched, and the keyboard did not come")
    begin_to_scroll(field)
    if writing():
        raise Wrong("a finger scrolled the list from A to Z, and the keyboard stayed")


def letter_heads():
    """The letters on the screen, over the apps of each in the list from A to Z: {letter: its box}."""
    return {name: box for names, box in screen() if len(box) == 4 for name in names if re.fullmatch(r"[A-Z#]", name)}


def collections_off():
    """On a new phone «Raccolte» is not chosen, in a block of Aspetto of its own, and the list of the apps is as it was:
    all of them, with no collections."""
    look()
    bring(GROUPED)
    if not find("Elenco delle app"):
        raise Wrong(f"{GROUPED} is not in its block, Elenco delle app. On the screen: {words()}")
    said = read_aloud(GROUPED)
    if said != "off":
        raise Wrong(f"{GROUPED} says {said or 'nothing'} on a new phone, and not that it is not chosen")
    if "collections" in settings():
        raise Wrong(f"settings.json has the collections before anybody chose them: {settings()['collections']}")
    app_list()
    if shelves() or not find("Impostazioni"):
        raise Wrong(f"with the switch off the list is not the one of all the apps. On the screen: {words()}")
    picture("collections-unchosen")
    return f"{GROUPED} not chosen, and the list as it was"


def collections_on():
    """Turned on it is saved, and the list is in collections from the next time it opens: the most used first, with the four
    apps opened more; the phone, the messages and the contacts in Chiamate e messaggi, and Impostazioni among the tools; each
    collection with its name under it, said with how many apps it has."""
    opened_more(4)
    look()
    bring(GROUPED)
    saves(lambda: tap(GROUPED), lambda saved: saved.get("collections") is True, "the collections")
    app_list()
    if not on_screen(lambda: {MOST_OPENED, TALK} <= set(shelves()), 20):
        raise Wrong(f"the list is not in collections, or has not {MOST_OPENED} and {TALK}. On the screen: {words()}")
    picture("collections-chosen")
    places = shelves()
    top = min(places, key=lambda name: (places[name][1][1], places[name][1][0]))
    if top != MOST_OPENED or places[MOST_OPENED][0] != 4:
        raise Wrong(f"{MOST_OPENED} is not the first collection, with the four apps opened more: {places}")
    away = [app for app in TALKING if TALK not in shelf_of(app)]
    if away:
        raise Wrong(f"not in {TALK}: {', '.join(away)}. The collections on the screen: {places}")
    if NEWEST in places:
        raise Wrong(f"nobody has put an app on this phone but myGlass, and there is {NEWEST}. The collections on the screen: {places}")
    bring(TOOLS)
    tools = shelves().get(TOOLS)
    if not tools:
        raise Wrong(f"there is no {TOOLS}. On the screen: {words()}")
    if tools[0] <= 4 and TOOLS not in shelf_of("Impostazioni"):
        raise Wrong(f"Impostazioni is not in {TOOLS}, which has {tools[0]} apps. On the screen: {words()}")
    return f"Collections: {', '.join(f'{name} ({count})' for name, (count, _) in sorted(shelves().items(), key=lambda it: it[1][1][1]))}"


def collection_open():
    """Held in the middle of its glass, between its apps, a collection opens over the list, with its apps and their names, as
    a folder does; one of them opens from there. The way back closes it, and so does a touch outside, and the list is under
    it as it was."""
    app_list()
    field = find(FIELD)
    if not field:
        raise Unseen(f"the list has no field. On the screen: {words()}")
    open_shelf(TALK)
    on_screen(lambda: all(views(text=app) for app in TALKING), 10)
    missing = [app for app in TALKING if not views(text=app)]
    picture("collection-shown")
    if missing:
        raise Wrong(f"{TALK} is open, and has not {', '.join(missing)} with their names. On the screen: {words()}")
    touch("swipe", *centre(views(text=CONTACTS[0])[0]) * 2, 60)
    if not until(lambda: front() == CONTACTS[1], 20):
        raise Wrong(f"{CONTACTS[0]} did not open from {TALK}: in front there is {front()}")
    app_list()
    open_shelf(TALK)
    touch("keyevent", "KEYCODE_BACK")
    if not on_screen(lambda: not views(text=CONTACTS[0]) and TALK in shelves(), 15):
        raise Wrong(f"the way back did not close {TALK}, or closed the list too. On the screen: {words()}")
    open_shelf(TALK)
    # On the field, which the open collection darkens.
    touch("swipe", *centre(field) * 2, 60)
    if not on_screen(lambda: not views(text=CONTACTS[0]) and TALK in shelves(), 15):
        raise Wrong(f"a touch outside did not close {TALK}, or closed the list too. On the screen: {words()}")
    home()
    return f"{TALK} opened with {', '.join(TALKING)}, {CONTACTS[0]} opened from there, and it closed with the way back and with a touch outside"


def in_open(behind):
    """What a collection that is open has over the list, of which this is what was on the screen before: the names of each thing,
    and its box."""
    return [(names, box) for names, box in screen() if names and len(box) == 4 and (names, box) not in behind]


def lying_over(things, boxes):
    """Those of these [things], each a name and a box, that lie over one of the [boxes] as much as a finger needs: the name, and
    the part that both have."""
    both = [(name, (max(a[0], b[0]), max(a[1], b[1]), min(a[2], b[2]), min(a[3], b[3]))) for name, a in things for b in boxes]
    return [(name, box) for name, box in both if box[2] - box[0] > dp(24) and box[3] - box[1] > dp(24)]


def collection_over():
    """With a collection open who has the screen read finds only that, and not the field and the collections behind it. And a
    finger that goes down on it, or beside it, as far as would take the list away from under it, leaves both of them there."""
    wrong = []
    for where in "on its name", "beside it":
        app_list()
        field, behind = find(FIELD), screen()
        if not field:
            raise Unseen(f"the list has no field. On the screen: {words()}")
        open_shelf(TALK)
        left = sorted(shelves()) + [FIELD] * bool(find(FIELD))
        if left and not wrong:
            wrong.append(f"{TALK} is open, and behind it there are still {', '.join(left)} for who has the screen read")
        title = next((box for names, box in in_open(behind) if TALK in names), None)
        if not title:
            raise Unseen(f"{TALK} is open without its name. On the screen: {words()}")
        with no_hold():
            stroke(centre(title if where == "on its name" else field), TO_CLOSE)
        # Both: the Home has the name of the app too, and the list that of the collection.
        if not on_screen(lambda: views(text=CONTACTS[0]) and views(text=TALK), 10):
            wrong.append(f"a finger that went down {where} took {TALK} away, or all the list. On the screen: {words()}")
    home()
    if wrong:
        raise Wrong("; ".join(wrong))
    return f"Nothing behind {TALK}, and a finger that goes {TO_CLOSE} dp down on its name or beside it leaves it there"


def collection_closes():
    """As soon as a collection begins to close the touches are for the list under it, also where its own apps still are on
    their way back. That way is made twelve times as long: here a touch comes much later than that of a person."""
    app_list()
    if not on_screen(lambda: TALK in shelves(), 15):
        raise Unseen(f"the list has no {TALK}. On the screen: {words()}")
    behind, under = screen(), [(app, box) for app in OTHERS for box in boxes_of(app)]
    open_shelf(TALK)
    on_screen(lambda: all(views(text=app) for app in TALKING), 10)
    over = [box for names, box in in_open(behind) if any(app in names for app in TALKING)]
    both = lying_over(under, over)
    if not both:
        raise Unseen(f"no app of {TALK} open, {over}, lies over one of the list, {under}")
    app, box = both[0]
    with moving(12):
        touch("keyevent", "KEYCODE_BACK")
        time.sleep(2.5)
        touch("tap", *centre(box))
        went = until(lambda: front() not in (APP, None), 20)
    if not went:
        raise Wrong(f"{TALK} was closing, and {app} under it, touched at {centre(box)}, did not open: in front there is {front()}. On the screen: {words()}")
    name = front()
    home()
    return f"{app}, under an app of {TALK} that was closing, opened {name}"


def collection_new():
    """An app that somebody puts on the phone is in Nuove, which was not there without it, and myGlass is not, though it is as
    new: for who has just put that on the phone it would be alone on all of a glass."""
    put_app(FRIEND, "the friend")
    try:
        app_list()
        if not on_screen(lambda: NEWEST in shelves(), 20):
            raise Wrong(f"the friend was put on the phone, and there is no {NEWEST}. On the screen: {words()}")
        picture("collection-new-shown")
        count, inside = shelves()[NEWEST][0], [app for app in ("Friend", "myGlass") if NEWEST in shelf_of(app)]
        if count != 1 or inside != ["Friend"]:
            raise Wrong(f"in {NEWEST} there is not the friend alone, but {count}, with {' and '.join(inside) or 'neither it nor myGlass'}")
    finally:
        adb("uninstall", FRIENDLY)
        home()
    return f"{NEWEST} has the friend and not myGlass"


@contextmanager
def at_work(*packages):
    """There is a profile for the work meanwhile, as a company makes one, with these apps besides what Android gives it: the
    list has them a second time, and some collections more apps than fit on their glass. What it gives is the number of its user."""
    made = adb("shell", "pm create-user --profileOf 0 --managed Lavoro 2>&1")
    number = re.search(r"created user id (\d+)", made)
    if not number:
        raise Unseen(f"the emulator makes no profile for the work: {' '.join(made.split())[:300]}")
    try:
        for package in packages:
            adb("shell", f"pm install-existing --user {number[1]} {package} 2>&1")
        adb("shell", f"am start-user -w {number[1]} 2>&1")
        settle(60)
        yield number[1]
    finally:
        adb("shell", f"pm remove-user {number[1]}")
        until(lambda: f"UserInfo{{{number[1]}:" not in adb("shell", "dumpsys", "user"), 30)


def collection_twice():
    """Who touches twice, as on a computer, means one thing. Beside a collection that is open the first touch closes it, and the
    second does not open the app of the list that is there. On the small icons of one with more than four apps the first opens
    it, and the second, which finds an app of it there by then, or what is around it, does nothing."""
    def ours():
        """myGlass stays in front, for as long as the emulator may take to bring an app there."""
        return not until(lambda: front() != APP, 8)

    app_list()
    if not on_screen(lambda: TALK in shelves(), 15):
        raise Unseen(f"the list has no {TALK}. On the screen: {words()}")
    behind, large = screen(), [(app, box) for app in OTHERS + TALKING for box in boxes_of(app)]
    open_shelf(TALK)
    on_screen(lambda: all(views(text=app) for app in TALKING), 10)
    # Over all of it, or under it: it goes on a little beyond its name and those of its apps.
    inside = [box for names, box in in_open(behind) if any(name in names for name in (TALK, *TALKING))]
    top, bottom = min(box[1] for box in inside) - dp(48), max(box[3] for box in inside) + dp(48)
    beside = [(app, box) for app, box in large if box[3] < top or bottom < box[1] and box[3] < 2400 - dp(48)]
    if not beside:
        raise Unseen(f"{TALK} is open from {top} to {bottom}, and beside it there is no app of the list: {large}")
    app, box = beside[0]
    # Not at once: the emulator would not yet have drawn what the first one did.
    gap_out = two_touches(centre(box), apart=0.15)
    if not ours() or not on_screen(lambda: not views(text=CONTACTS[0]) and TALK in shelves(), 10):
        soon(gap_out)
        raise Wrong(f"two touches beside {TALK}, open, where the list has {app}, did not close it and nothing else: in front there is {front()}. On the screen: {words()}")
    known = "Impostazioni"
    is_open = lambda: views(text=known) and views(text=TOOLS)
    with at_work(CLOCK[1]):
        restart()
        app_list()
        if not on_screen(lambda: shelves().get(TOOLS, (0, ()))[0] > 4, 40):
            raise Unseen(f"with a profile for the work {TOOLS} has not more than four apps: {shelves()}")
        behind = screen()
        small = [box for names, box in behind if len(box) == 4 and any(name.startswith(f"Apri {TOOLS}: ") for name in names)]
        if not small:
            raise Unseen(f"{TOOLS} has no small icons in sight. On the screen: {words()}")
        picture("collection-twice-small")
        # Once, to know where its apps are then: in the middle of the small icons there may be only what is between two of them.
        touch("tap", *centre(small[0]))
        if not on_screen(is_open, 15):
            raise Wrong(f"a touch on the small icons of {TOOLS} did not open it. On the screen: {words()}")
        there = lying_over([(app, box) for names, box in in_open(behind) for app in OTHERS if app in names], small)
        picture("collection-twice-open")
        touch("keyevent", "KEYCODE_BACK")
        if not on_screen(lambda: not is_open() and TOOLS in shelves(), 15):
            raise Wrong(f"Back did not close {TOOLS}. On the screen: {words()}")
        name, box = there[0] if there else ("nothing", small[0])
        gap = two_touches(centre(box), apart=0.15)
        if not ours() or not on_screen(is_open, 10):
            soon(gap)
            raise Wrong(f"two touches on the small icons of {TOOLS}, where it has {name} once it is open, did not open it and nothing else: "
                        f"in front there is {front()}. On the screen: {words()}")
        home()
    return (f"The second touch came {gap_out} ms after the first beside {TALK}, on {app}, which closed it, and {gap} on the small icons of {TOOLS}, "
            f"which opened it with {name} there: no app opened")


def lifted_from(app, box, seen_box, middles, name):
    """The menu of [app], held where it is, in [box]; and how much of the copy of its icon, in [seen_box], is not as it was
    there, grown as what is held around one of these [middles], and not grown. Its picture is called [name]."""
    before = pixels(seen_box)
    for _ in range(3):
        touch("swipe", *centre(box) * 2, 900)
        if wait("Informazioni app", within=10):
            break
    else:
        raise Wrong(f"held, {app} did not open a menu with Informazioni app ({name}). On the screen: {words()}")
    picture(name)
    now = pixels(seen_box)
    return unlike(before, seen_box, now, seen_box, middles), unlike(before, seen_box, now, seen_box, middles[:1], by=1)


def collection_menu():
    """An app held on the glass of a collection has the menu of an app of the list, Aggiungi alla Home with it; and its copy
    is lifted from where it is, as large as it is there. One held in a collection that is open has its menu as in a folder
    that is open, and its copy is lifted in the same way. The icon of the emulator is all a picture: inside it the copy of
    one that is flat, as on the glass, is the same as one that is not, which has a shadow around it."""
    app = CONTACTS[0]
    try:
        app_list()
        if not on_screen(lambda: TALK in shelf_of(app), 15):
            raise Unseen(f"{app} is not on the glass of {TALK}. On the screen: {words()}")
        # The icon is all of its box, which is as large as the collection wants: its middle is the middle of that.
        box = next(box for names, box in screen() if app in names and len(box) == 4)
        inset = (box[2] - box[0]) // 6
        seen_box = (box[0] + inset, box[1] + inset, box[2] - inset, box[3] - inset)
        middle = centre(box)
        near = [(middle[0] + x, middle[1] + y) for x in range(-dp(2), dp(2) + 1, 2) for y in range(-dp(2), dp(2) + 1, 2)]
        lifted, still = lifted_from(app, box, seen_box, near, "collection-menu-held")
        added = find("Aggiungi alla Home")
        on = f"of the copy of {app} on {TALK}, {lifted:.1%} is not as it was on the glass, {LIFTED} times as large, and {still:.1%} not as large as it was"
        back()
        if not added:
            raise Wrong(f"the menu of {app} held on {TALK} has no Aggiungi alla Home. {on}")
        if lifted > 0.05 or lifted > still:
            raise Wrong(f"the menu does not say whose it is: the copy of {app} is not as it was on {TALK}, or not lifted. {on}")
        # In the collection, open: where it is, by its name, which only those in there have as words.
        on_screen(lambda: not find("Informazioni app"), 10)
        open_shelf(TALK)
        if not on_screen(lambda: views(text=app), 10):
            raise Wrong(f"{TALK} is open, and has not {app} with its name. On the screen: {words()}")
        # What has its words is the line of its name, under its icon: uiautomator has the app with all of its place, and
        # inside it, one for each, the words, the name for who reads the screen, and what it is. Or else all of its place.
        box = max(views(text=app), key=lambda box: box[3] - box[1])
        middle = (box[0] + box[2]) // 2
        if box[3] - box[1] > dp(50):
            seen_box = (middle - dp(12), box[1] + dp(6), middle + dp(18), box[1] + dp(36))
            near = [(middle + x, box[1] + y) for x in range(-dp(2), dp(2) + 1, 2) for y in range(dp(22), dp(50), 3)]
        else:
            end = box[1] - dp(6)
            seen_box = (middle - dp(12), end - dp(30), middle + dp(18), end - dp(6))
            near = [(middle + x, end - y) for x in range(-dp(2), dp(2) + 1, 2) for y in range(dp(20), dp(44), 3)]
        # Held on its icon, and not on its name.
        lifted, still = lifted_from(app, seen_box, seen_box, near, "collection-menu-in")
        added = find("Aggiungi alla Home")
        inside = f"of the copy of {app} in {TALK} open, {lifted:.1%} is not as it was there, and {still:.1%} not as large as it was"
        back()
        if not on_screen(lambda: not find("Informazioni app") and views(text=app), 10):
            raise Wrong(f"the way back did not close the menu of {app}, or closed {TALK} with it. On the screen: {words()}")
        back()
        if not added:
            raise Wrong(f"the menu of {app} held in {TALK} open has no Aggiungi alla Home. {inside}")
        if lifted > 0.05 or lifted > still:
            raise Wrong(f"the menu does not say whose it is: the copy of {app} is not as it was in {TALK} open, or not lifted. {inside}")
        return f"{on[0].upper()}{on[1:]}; {inside}"
    finally:
        home()


def collected():
    """Gets a group ready with the list in collections, as Aspetto turns them on, and the four apps opened more in the first."""
    opened_more(4)
    start_with(settings() | {"collections": True})


def a_to_z():
    """The field touched, with nothing written, brings all the apps from A to Z under their letters, and the keyboard. A
    finger that scrolls them sends the keyboard away, with the caret, and they stay; the way back brings the collections again,
    and once more closes the list."""
    app_list()
    to_letters()
    if not on_screen(lambda: len(letter_heads()) >= 3 and not shelves(), 15):
        raise Wrong(f"there is not the list from A to Z, with its letters, in place of the collections. On the screen: {words()}")
    heads = letter_heads()
    picture("a-to-z-shown")
    order = sorted(heads, key=lambda letter: heads[letter][1])
    if order != sorted(order, key=lambda letter: (letter == "#", letter)):
        raise Wrong(f"the letters are not in order: {order}")
    rows = {name: box for names, box in screen() if len(box) == 4 for name in names if name in ("Calendario", "Contatti")}
    after = [letter for letter in order if letter > "C"]
    if "C" in heads and rows and not all(heads["C"][1] < box[1] < (heads[after[0]][1] if after else 99999) for box in rows.values()):
        raise Wrong(f"Calendario and Contatti are not under C: C at {heads['C']}, then {after[:1]}, and they at {rows}")
    touch("keyevent", "KEYCODE_BACK")
    if not on_screen(lambda: TALK in shelves() and not letter_heads(), 15):
        raise Wrong(f"the way back did not bring the collections again. On the screen: {words()}")
    touch("keyevent", "KEYCODE_BACK")
    if not on_screen(lambda: find("Cerca") and not find(FIELD), 15):
        raise Wrong(f"from the collections the way back did not close the list. On the screen: {words()}")
    return f"Letters {''.join(order)} in order, with their apps under them"


def a_to_z_web():
    """With nothing written, the list from A to Z has not the row that asks the web for its first results: that comes with
    words in the field, as in the search, and goes with them, when the field is cleared."""
    app_list()
    field = find(FIELD)
    to_letters()
    if not on_screen(lambda: len(letter_heads()) >= 3, 15):
        raise Wrong(f"there is not the list from A to Z. On the screen: {words()}")
    if find(FROM_WEB):
        picture("a-to-z-web-blank")
        raise Wrong(f"with nothing written, the list from A to Z has the row that asks the web. On the screen: {words()}")
    touch("swipe", *centre(field) * 2, 60)
    if not until(writing, 10):
        raise Unseen("the field was touched again, and the keyboard did not come")
    type_in("ca")
    begin_to_scroll(field)
    if not on_screen(lambda: find(FROM_WEB) and not letter_heads(), 15):
        raise Wrong(f"with ca written in the field, there is not the row that asks the web, or the list from A to Z is still there. On the screen: {words()}")
    picture("a-to-z-web-written")
    clear = [box for box in boxes_of("Cancella") if box[1] <= centre(field)[1] <= box[3]]
    if not clear:
        raise Unseen(f"with ca written, the field has no Cancella. On the screen: {words()}")
    touch("swipe", *centre(clear[0]) * 2, 60)
    if not until(writing, 10):
        raise Unseen("the field was cleared, and the keyboard did not come again")
    begin_to_scroll(field)
    if not on_screen(lambda: len(letter_heads()) >= 3 and not find(FROM_WEB), 15):
        picture("a-to-z-web-cleared")
        raise Wrong(f"the field cleared, the list from A to Z is not there again without the row that asks the web. On the screen: {words()}")
    home()
    return "Not there with nothing written; there with ca written, as in the search; gone again with the field cleared"


def a_to_z_letters():
    """A finger on the letters at the edge of the list from A to Z goes to them: at the bottom of them the last letters are in
    view, and the first ones not; at the top the first ones again."""
    app_list()
    to_letters()
    on_screen(lambda: len(letter_heads()) >= 2, 15)
    first = letter_heads()
    lists = [box for box in views(scrollable="true") if box[0] < 540 < box[2]]
    if not lists or len(first) < 2:
        raise Unseen(f"the list from A to Z is not there to scroll. On the screen: {words()}")
    pane = max(lists, key=lambda box: box[3] - box[1])
    x = pane[2] - dp(TO_LETTERS)
    top = min(first, key=lambda letter: first[letter][1])
    touch("swipe", x, pane[3] - dp(50), x, pane[3] - dp(50), 60)
    if not on_screen(lambda: letter_heads() and top not in letter_heads(), 10):
        raise Wrong(f"the bottom of the letters did not bring the last ones: there are {sorted(letter_heads())}, with {top} still")
    last = sorted(letter_heads(), key=lambda letter: (letter == "#", letter))
    picture("a-to-z-last")
    touch("swipe", x, pane[1] + dp(50), x, pane[1] + dp(50), 60)
    if not on_screen(lambda: top in letter_heads(), 10):
        raise Wrong(f"the top of the letters did not bring {top} again: there are {sorted(letter_heads())}")
    home()
    return f"From {top} to {''.join(last)}, and back"


def collections_again():
    """Turned off again, with the grid chosen beside them, the list is the one of all the apps once more, with no collection."""
    look()
    bring(GROUPED)
    saves(lambda: tap(LISTED, near=GROUPED), lambda saved: not saved.get("collections"), "the collections turned off")
    app_list()
    if not on_screen(lambda: find("Impostazioni") and not shelves(), 15):
        raise Wrong(f"turned off, the list is not the one of all the apps. On the screen: {words()}")
    home()
    return "All the apps, as before"


# The Home with real apps, from F-Droid: real_apps.py says which, and what each is for. The apps of the emulator have no icon
# of the old kind and few actions, and nobody uses their widgets. These come from the network, so their groups are only for
# who asks for them by name (BY_NAME).

REAL = Path(os.environ.get("REAL_APPS", "apps"))
# What the pictures of the icons are taken under: the name it has there, the theme, and what else of the settings. The dark
# photo under a light theme turns the Home, which is where an icon is most easily lost.
REAL_LOOKS = (
    ("light", "light", {}),
    ("night", "light", {"photo": "night.png"}),
    ("dark", "dark", {}),
    ("paper", PAPER, {}),
    ("monokai", "monokai", {}),
    ("glass", "light", {"photo": "night.png", "icons": "glass"}),
    ("round", "light", {"photo": "night.png", "iconShape": "circle"}),
)
# Those of them where the icons have their own colours.
IN_COLOUR = "light", "night", "dark", "round"
# The first page is that of a new phone, with these in the place of its apps; and these are in its dock.
REAL_FIRST = ("ws.xsoh.etar", "it.feio.android.omninotes.foss", "com.omgodse.notally", "org.oxycblt.auxio",
              "de.danoeh.antennapod", "com.beemdevelopment.aegis", "org.fossify.notes", "net.sourceforge.opencamera")
REAL_DOCK = "io.homeassistant.companion.android.minimal", "de.schildbach.oeffi", "com.utyf.pmetro", "com.amaze.filemanager"
# Those that make actions for their menu themselves, once they are open.
MAKE_ACTIONS = "org.fossify.notes", "org.oxycblt.auxio", "com.beemdevelopment.aegis", "ws.xsoh.etar"
# Of the drawing of an icon, less than this of its middle is of another colour than the rest: nothing is seen in it.
HARDLY_DRAWN = 0.03
# Old icons that are a tile or a disc already, and the colour that they have along their edge, which goes from a light red to a
# dark one in the fourth: in place of a plate it goes on to the edge of the shape. A white one is a stamp instead, and there it is
# its pale plate: grey for wallabag, whose drawing has no colour.
FILL = {"de.schildbach.oeffi": (64, 163, 63), "com.thirtydegreesray.openhub": (0, 149, 135), "fr.gaulupeau.apps.InThePoche": (237, 237, 237), "com.utyf.pmetro": (204, 10, 10),
        "org.droidtr.termbin": (51, 51, 51), "com.dosse.speedtest": (35, 31, 32), "ch.gassenarbeit.bern.your.rights": (255, 253, 253)}
# So many of them can be missing, when F-Droid doesn't answer, before there is nothing to try.
FEW = 6


def real_apps_in():
    """Gets a group ready that tries the Home with real apps: they are installed all together, each with what it asks of
    Android, as if somebody had said yes to it. And the two photos are put where those chosen for behind the Home are."""
    apks = [REAL / f"{package}.apk" for package, *_ in real_apps.APPS]
    missing = [apk.stem for apk in apks if not apk.exists()]
    if len(missing) > FEW:
        raise NoStart(f"the workflow brought no APK of {', '.join(missing)}")
    apks = [apk for apk in apks if apk.exists()]
    how = "-g", "--bypass-low-target-sdk-block"
    done = subprocess.run(["adb", "install-multi-package", *how, *map(str, apks)], capture_output=True, text=True, timeout=300)
    if "Success" not in done.stdout:
        print(f"Not all together: {(done.stdout + done.stderr).strip()[-500:]}", flush=True)
        for apk in apks:
            one = subprocess.run(["adb", "install", *how, str(apk)], capture_output=True, text=True, timeout=120)
            if "Success" not in one.stdout:
                print(f"{apk.stem}: {(one.stdout + one.stderr).strip()[-300:]}", flush=True)
    there = adb("shell", "pm", "list", "packages").split()
    refused = [apk.stem for apk in apks if f"package:{apk.stem}" not in there]
    if refused:
        raise NoStart(f"Android did not install {', '.join(refused)}")
    if missing:
        print(f"::warning title=real apps::Without {', '.join(missing)}, which did not come", flush=True)
    settle(90)
    put_photos()


def real_icons():
    """What the real apps have in the list of the apps, by their package and as the Home saves it: some have none, some more."""
    said, found = adb("shell", "cmd package query-activities --components -a android.intent.action.MAIN -c android.intent.category.LAUNCHER"), {}
    for package, name in re.findall(r"^\s*([\w.]+)/([\w.$]+)\s*$", said, re.M):
        if any(package == one for one, *_ in real_apps.APPS):
            found.setdefault(package, []).append(f"{package}/{package if name[0] == '.' else ''}{name}#0")
    return found


def icons_page(apps, page, folders=()):
    """These apps on a page of the Home, one after the other, and after them these folders, by their name."""
    what = [{"app": app} for app in apps] + [{"folder": {"apps": inside, "name": name}} for name, inside in folders]
    return [{"id": f"real-{page}-{at}", "page": page, "col": at % 4, "row": at // 4, **one} for at, one in enumerate(what)]


def in_short(package):
    """What the pictures of an app are called: by the end of its name, or by all of it where another has the same end."""
    end = package.split(".")[-1]
    return end if sum(one.split(".")[-1] == end for one, *_ in real_apps.APPS) == 1 else package


def in_cells():
    """What fills a cell of the page in view, in the order of its rows: the names of the icons with their boxes. A widget is
    larger, and the dock is narrower or lower down."""
    pill = find("Cerca")
    boxes = [(sorted(names)[0], tuple(box)) for names, box in screen() if names and len(box) == 4 and (not pill or box[3] <= pill[1])]
    sizes = [(box[2] - box[0], box[3] - box[1]) for _, box in boxes]
    usual = max(set(sizes), key=sizes.count, default=None)
    return sorted((one for one, size in zip(boxes, sizes) if size == usual), key=lambda one: (one[1][1], one[1][0]))


def drawn_faces(cells):
    """How much of the middle of each of these icons is of another colour than most of it, and how much of what is well inside
    its drawing is where two colours meet, both from 0 to 1. Not its outline, which the light is on, and round it is the photo."""
    rows, found = pixels((0, 0, 1080, 2400)), {}
    point = lambda x, y: rows[y][x * 4:x * 4 + 3]
    apart = lambda one, other: max(abs(a - b) for a, b in zip(one, other))
    for name, box in cells:
        (x, y), reach = icon_in(box), round(0.68 * (box[2] - box[0]) * 0.36)
        points = [point(a, b) for b in range(y - reach, y + reach, 2) for a in range(x - reach, x + reach, 2)]
        near = [tuple(part >> 4 for part in one) for one in points]
        most = max(set(near), key=near.count)
        ground = points[near.index(most)]
        inside = [(a, b) for reach in [round(0.68 * (box[2] - box[0]) / 4)] for b in range(y - reach, y + reach) for a in range(x - reach, x + reach)]
        meet = sum(max(apart(point(a, b), point(a + 1, b)), apart(point(a, b), point(a, b + 1))) > 24 for a, b in inside)
        found[name] = sum(apart(one, ground) > 40 for one in points) / len(points), meet / len(inside)
    return found


def not_filled(cells, apps):
    """Which of these icons, of the apps that FILL has, don't have the colour that it says at the middle of a side of their shape."""
    rows, short = pixels((0, 0, 1080, 2400)), []
    for (name, box), app in zip(cells, apps):
        colour = FILL.get(app.split("/")[0])
        if not colour:
            continue
        (x, y), half, wrong = icon_in(box), 0.34 * (box[2] - box[0]), []
        for side, across, down in ("left", -1, 0), ("right", 1, 0), ("top", 0, -1), ("bottom", 0, 1):
            # A little in from the edge, which has a thread of light along it.
            points = [rows[round(y + down * half * far / 100) + across * along][(round(x + across * half * far / 100) + down * along) * 4:][:3] for far in range(86, 94) for along in range(-4, 5)]
            there = [sorted(parts)[len(points) // 2] for parts in zip(*points)]
            if max(abs(a - b) for a, b in zip(there, colour)) > 48:
                wrong.append(f"{'#%02X%02X%02X' % tuple(there)} at the {side}")
        if wrong:
            short.append(f"{name} ({', '.join(wrong)})")
    return short


def real_home(first):
    """A Home of three pages with the real apps, from the first one: as a new phone has it, a full one where the old icons come
    before the others, and with all the actions."""
    has = real_icons()
    icon = lambda package: has[package][0]
    tiles = [dict(tile) for tile in first["home"]["tiles"] if not tile.get("page")]
    for tile, package in zip((tile for tile in tiles if tile.get("app")), (package for package in REAL_FIRST if package in has)):
        tile["app"] = icon(package)
    old, others = ([icon(package) for package, *_ in some if package in has] for some in (real_apps.OLD, real_apps.NEW))
    rest = [app for app in others if app.split("/")[0] not in REAL_FIRST] + [app for app in others if app.split("/")[0] in REAL_FIRST]
    # Three rows of the panel of a folder: old ones and new ones, one beside the other.
    many = [app for pair in zip(old[:6], others[:6]) for app in pair]
    full = icons_page(old + rest[:22 - len(old)], 1, (("Tutte insieme", many), ("Vecchie", old[6:10])))
    return first["home"] | {"tiles": tiles + full, "dock": real_dock(has)}


def real_dock(has):
    return [has[package][0] for package in REAL_DOCK if package in has]


def real_looks():
    """Pictures of the Home of somebody with real apps, under every look: the first page, a full one, a folder closed and
    open, the list of the apps. Whether they are well drawn is for whoever looks at them. What is asked here is that in
    each icon something is seen: a tile of one colour alone says nothing of its app, and neither does a drawing that in
    its own colours has something inside, and on glass is a blank. And that in its own colours an old icon that is a tile
    fills the shape."""
    first = settings()
    laid_out, blank, short, where, inside = real_home(first), [], [], {}, {}
    try:
        for name, id, more in REAL_LOOKS:
            start_with({**first, **more, "theme": id, "home": laid_out})
            home()
            # The icons are drawn one after the other, those of the list too.
            time.sleep(6)
            picture(f"apps-{name}-home")
            y = centre(find("Cerca"))[1]
            with no_hold():
                go(lambda: touch("swipe", 960, y, 120, y, 1500), said("Tutte insieme", 12), fault=Unseen)
            picture(f"apps-{name}-icons")
            cells = in_cells()
            where[name] = {"cells": cells, "tiles": [tile.get("app") or tile["folder"]["name"] for tile in laid_out["tiles"] if tile.get("page") == 1]}
            faces = drawn_faces(cells)
            inside[name] = {icon: meet for icon, (_, meet) in faces.items()}
            blank += [f"{icon} ({share:.1%}) in {name}" for icon, (share, _) in faces.items() if share < HARDLY_DRAWN]
            blank += [f"{icon} in {name}, where nothing is left of what it has inside" for icon, meet in inside[name].items() if meet < 0.003 and inside["light"].get(icon, 0) > 0.01]
            if name in IN_COLOUR and len(cells) == len(where[name]["tiles"]):
                short += [f"{icon} in {name}" for icon in not_filled(cells, where[name]["tiles"])]
            open_folder("Tutte insieme", 12)
            picture(f"apps-{name}-folder")
            touch("keyevent", "KEYCODE_BACK")
            app_list()
            picture(f"apps-{name}-list")
            touch("swipe", 540, 1900, 540, 700, 1500)
            time.sleep(1)
            picture(f"apps-{name}-list-more")
            home()
        kept = keeps("apps")
    finally:
        (OUT / "apps-where.json").write_text(json.dumps(where, ensure_ascii=False))
        start_with(first)
        home()
    if blank:
        raise Wrong(f"nothing is seen in these icons, or hardly anything, of the middle of each: {', '.join(blank)}")
    if short:
        raise Wrong(f"these icons are tiles that don't fill their shape: {', '.join(short)}")
    return f"{len(REAL_LOOKS)} looks; myGlass keeps {kept['icons'][0]} pictures of icons, {kept['icons'][1]:.1f} MB"


def app_actions(name):
    """The rows of the menu of that app, held, which are its actions; [] if none came. The names come a moment after the
    menu, and their icons a moment after them."""
    held_menu(name, "Informazioni app", fault=Unseen)
    usual = {"Metti in una cartella", "Modifica Home", "Rimuovi dalla Home", "Informazioni app", "Disinstalla", "Sblocca la Home"}
    actions = lambda: [row for row, _ in menu_rows() if row not in usual]
    on_screen(actions, 12)
    return actions()


def real_menus():
    """Pictures of the menu of each real app that has actions, those that it says in its APK and those that it makes while it
    runs. What is asked is that its menu has as many as Android has of it, four at the most."""
    first = settings()
    has = real_icons()
    for package in (package for package in MAKE_ACTIONS if package in has):
        adb("shell", "am", "start", "-W", "-a", "android.intent.action.MAIN", "-c", "android.intent.category.LAUNCHER", "-n", has[package][0].split("#")[0])
        time.sleep(6)
        snap(f"apps-made-{in_short(package)}", 3)
        home()
        leave(package)
    many = {package: actions_of(package) for package in has}
    (OUT / "apps-actions.txt").write_text("".join(f"{package}: {', '.join(ids) or 'none'}\n" for package, ids in many.items()))
    with_some = [package for package in has if many[package]]
    laid_out = first["home"] | {"tiles": icons_page([has[package][0] for package in with_some], 0), "dock": real_dock(has)}
    said_so, wrong = [], []
    try:
        for look, id, more, some in (("night", "light", {"photo": "night.png"}, with_some), ("dark", "dark", {}, with_some)):
            start_with({**first, **more, "theme": id, "home": laid_out})
            home()
            time.sleep(4)
            names = dict(zip(with_some, (name for name, _ in in_cells())))
            for package in some:
                rows = app_actions(names[package])
                picture(f"apps-menu-{look}-{in_short(package)}")
                if look == "night":
                    said_so.append(f"{names[package]}: {', '.join(rows) or 'none'}")
                if len(rows) < min(4, len(many[package])):
                    wrong.append(f"{names[package]} has {rows} in {look}, and Android has {many[package]} of it")
                touch("keyevent", "KEYCODE_BACK")
                used()
    finally:
        start_with(first)
        home()
    if wrong:
        raise Wrong("; ".join(wrong))
    return "; ".join(said_so)


def real_actions():
    """Two actions of real apps carried from their menus to the Home, where each has the mark of its app; under the same looks
    as the icons."""
    first = settings()
    has = real_icons()
    camera, podcasts = "net.sourceforge.opencamera", "de.danoeh.antennapod"
    if camera not in has or podcasts not in has:
        raise Unseen(f"{camera} or {podcasts} did not come")
    laid_out = first["home"] | {"tiles": icons_page([has[camera][0], has[podcasts][0]], 0), "dock": real_dock(has)}
    try:
        start_with({**first, "theme": "light", "photo": "night.png", "home": laid_out})
        home()
        time.sleep(3)
        cells = in_cells()
        wide, high = cells[0][1][2] - cells[0][1][0], cells[0][1][3] - cells[0][1][1]
        for down, (name, box) in enumerate(cells, 2):
            for across in range(2):
                rows = app_actions(name)
                if len(rows) <= across:
                    raise Unseen(f"{name} has no action number {across + 1} in its menu: {rows}")
                at = next(box for row, box in menu_rows() if row == rows[across])
                before = len(pins())
                carry(centre(at), (cells[0][1][0] + wide // 2 + across * 2 * wide, cells[0][1][1] + down * high + high // 3), at=lambda _: snap(f"apps-action-carried-{down - 1}{across + 1}"))
                if not until(lambda: len(pins()) > before, 10):
                    raise Wrong(f"“{rows[across]}” was held in the menu of {name} and let go on the Home, and it is not there. On the screen: {words()}")
                used()
        with_pins = settings()["home"]
        for name, id, more in REAL_LOOKS:
            start_with({**first, **more, "theme": id, "home": with_pins})
            home()
            time.sleep(3)
            picture(f"apps-actions-{name}")
    finally:
        start_with(first)
        home()
    return f"{len(pins({'home': with_pins}))} of them"


def real_search():
    """The search finds the real apps by their name, by what they are for, and by their actions."""
    first = settings()
    asked_words = (("meteo", "Tiny Weather Forecast Germany"), ("note", "Notally"), ("musica", "Auxio"), ("podcast", "AntennaPod"), ("notaly", "Notally"), ("selfie", "Selfie"), ("batteria", "BatteryBot Pro"))
    missed = []
    try:
        start_with({**first, "theme": "light", "photo": "night.png"})
        for typed, wanted in asked_words:
            try:
                look_for(typed, wanted)
            except Wrong as wrong:
                missed.append(str(wrong))
            picture(f"apps-search-{typed}")
    finally:
        start_with(first)
        home()
    if missed:
        raise Wrong("; ".join(missed))


# The real apps that the profile for the work has too, in real_work: old icons and new ones, signs on a ground, a white tile and
# pictures. The first six are on the Home beside their copies, and the first four in a folder; the last two in the dock.
AT_WORK = ("com.beemdevelopment.aegis", "fr.gaulupeau.apps.InThePoche", "de.danoeh.antennapod", "com.amaze.filemanager",
           "org.oxycblt.auxio", "de.schildbach.oeffi", "net.sourceforge.opencamera", "org.billthefarmer.notes")
# The looks of REAL_LOOKS that it takes its pictures under: the light theme, the dark one, the light one over a dark photo, glass.
WORK_LOOKS = tuple(look for look in REAL_LOOKS if look[0] in ("light", "dark", "night", "glass"))
# Where a ring of the sign of the profile is looked at, around the case in its middle: sixteen ways from it.
AROUND = ((1, 0), (0.92, 0.38), (0.71, 0.71), (0.38, 0.92), (0, 1), (-0.38, 0.92), (-0.71, 0.71), (-0.92, 0.38),
          (-1, 0), (-0.92, -0.38), (-0.71, -0.71), (-0.38, -0.92), (0, -1), (0.38, -0.92), (0.71, -0.71), (0.92, -0.38))


def unsigned(cells):
    """Of these icons on a page of the Home, in their own colours and of the first shape, those without the white disc of the sign
    of the work profile where myGlass puts it: as far down as it is to the right, a little more than three quarters of the way,
    and as wide as 0.31 of the icon (BadgeSpot). The ring of it that is looked at is past the case that Android draws in it."""
    rows, without = pixels((0, 0, 1080, 2400)), []
    for name, box in cells:
        side = round(0.68 * (box[2] - box[0]))
        left, top, *_ = square(icon_in(box), side)
        x, y, reach = left + 0.77 * side, top + 0.77 * side, 0.155 * side * 0.86
        ring = [rows[round(y + reach * down)][round(x + reach * across) * 4:][:3] for across, down in AROUND]
        if sum(min(point) >= 225 for point in ring) < 0.8 * len(ring):
            without.append(name)
    return without


def real_work():
    """A profile for the work, as a company makes one, with some of the real apps: pictures of them beside the same apps of the
    phone, on a page of the Home, in a folder and in the dock, in the list, in the search and with the list in collections and
    from A to Z, under the light theme, the dark one, the light one over a dark photo and with icons of glass. In their own
    colours each has the sign of the profile, Android's, inside its shape at the bottom right; and a screen reader says what
    Android says of the apps of that profile, and only of those."""
    first, has = settings(), real_icons()
    packages = [package for package in AT_WORK if package in has]
    if len(packages) < 6:
        raise Unseen(f"of the real apps for the work only these are there: {', '.join(packages) or 'none'}")
    unsaid, wrong, without, said_as = [], [], [], {}
    with at_work(*packages) as user:
        block = adb("shell", "dumpsys", "user").partition(f"UserInfo{{{user}:")[2].split("UserInfo{")[0]
        serial = (re.search(r"serialNo=(\d+)", block) or [None, user])[1]
        mine = [has[package][0] for package in packages]
        work = [key.replace("#0", f"#{serial}") for key in mine]
        tiles = icons_page([app for pair in zip(mine[:6], work[:6]) for app in pair], 0, (("Lavoro", work[:4]),))
        dock = [mine[6], work[6], mine[7], work[7]] if len(packages) == 8 else work[:2]
        laid_out = first["home"] | {"tiles": tiles, "dock": dock}
        try:
            for name, id, more in WORK_LOOKS:
                start_with({**first, **more, "theme": id, "home": laid_out})
                home()
                # The icons are drawn one after the other, those of the work too.
                time.sleep(6)
                picture(f"apps-work-{name}-home")
                cells = in_cells()
                if len(cells) < 12:
                    raise Unseen(f"the page has {len(cells)} icons of the 12 put there, those of the work with #{serial}: {words()}")
                pairs = list(zip(cells[0:12:2], cells[1:12:2]))
                if name == "light":
                    said = {tuple(box): names for names, box in screen() if len(box) == 4}
                    for (label, own), (_, theirs) in pairs:
                        badged = [one for one in said.get(tuple(theirs), ()) if label in one and one != label]
                        if not badged:
                            unsaid.append(label)
                        else:
                            said_as[label] = badged[0]
                        if any(one != label for one in said.get(tuple(own), ())):
                            wrong.append(label)
                if name in IN_COLOUR:
                    without += [f"{label} in {name}" for label in unsigned([theirs for _, theirs in pairs])]
                if name != "night":
                    open_folder("Lavoro", 4)
                    picture(f"apps-work-{name}-folder")
                    touch("keyevent", "KEYCODE_BACK")
                app_list()
                picture(f"apps-work-{name}-list")
                if name in ("light", "glass"):
                    look_for(pairs[0][0][0], pairs[0][0][0])
                    picture(f"apps-work-{name}-search")
            start_with({**first, "theme": "light", "home": laid_out, "collections": True})
            app_list()
            picture("apps-work-collections")
            to_letters()
            picture("apps-work-a-to-z")
        finally:
            start_with(first)
            home()
    if unsaid:
        raise Wrong(f"a screen reader says of the copies of the work only their names: {', '.join(unsaid)}")
    if wrong:
        raise Wrong(f"a screen reader says more than their names of the apps of the phone: {', '.join(wrong)}")
    if without:
        raise Wrong(f"these apps of the work have no sign of the profile at the corner of their icons: {', '.join(without)}")
    return f"{len(packages)} apps of the work, with #{serial}; said as " + "; ".join(said_as.values())


# The widgets of the real apps, a page after the other: of which app, the end of the name of its provider, then the page, the
# column and the row, and how many cells across and down.
REAL_WIDGETS = (
    ("de.kaffeemitkoffein.tinyweatherforecastgermany", "ClassicWidget", 0, 0, 0, 4, 2),
    ("ws.xsoh.etar", "CalendarAppWidgetProvider", 0, 0, 2, 4, 2),
    ("org.oxycblt.auxio", "WidgetProvider", 0, 0, 4, 3, 2),
    ("net.sourceforge.opencamera", "TakePhoto", 0, 3, 4, 1, 1),
    ("fr.gaulupeau.apps.InThePoche", "IconUnreadWidget", 0, 3, 5, 1, 1),
    ("ch.blinkenlights.android.vanilla", "FourWhiteWidget", 1, 0, 0, 4, 1),
    ("org.andstatus.todoagenda", "AppWidgetProvider", 1, 0, 1, 4, 2),
    ("cat.mvmike.minimalcalendarwidget", "MonthWidget", 1, 0, 3, 4, 2),
    ("de.danoeh.antennapod", "PlayerWidget", 1, 0, 5, 4, 1),
    ("it.feio.android.omninotes.foss", "ListWidgetProvider", 2, 0, 0, 4, 2),
    ("com.omgodse.notally", "WidgetProvider", 2, 0, 2, 2, 2),
    ("org.fossify.notes", "MyWidgetProvider", 2, 2, 2, 2, 2),
    ("org.dmfs.tasks", "TaskListWidgetProvider", 2, 0, 4, 4, 2),
    ("org.isoron.uhabits", "HistoryWidgetProvider", 3, 0, 0, 4, 2),
    ("com.w2sv.wifiwidget", "WifiWidgetProvider", 3, 0, 2, 3, 2),
    ("com.darshancomputing.BatteryIndicatorPro", "BatteryInfoAppWidgetProvider", 3, 3, 2, 1, 1),
    ("de.schildbach.oeffi", "NearestFavoriteStationWidgetProvider", 3, 0, 4, 4, 2),
)
# All of them on one emulator took longer than a group is meant to: those of the first two pages and those of the last two have
# an emulator each, on their pages as ever, so that the pictures of a page are the same. And the three that apps-glass looks at
# have one, alone on their pages.
REAL_FRONT = frozenset(package for package, _, page, *_ in REAL_WIDGETS if page < 2)
REAL_BACK = frozenset(package for package, _, page, *_ in REAL_WIDGETS if page >= 2)
REAL_PANES = "org.andstatus.todoagenda", "ws.xsoh.etar", "com.darshancomputing.BatteryIndicatorPro"
# What is pushed in the settings that a widget opens before it is on the Home, and on the first pages of an app: the first of
# these that is there and was not pushed yet. Before them, for an app, what is to be chosen in them.
GOES_ON = ("Salva", "SALVA", "Save", "SAVE", "OK", "Ok", "Fatto", "FATTO", "Done", "DONE", "Conferma", "CONFERMA", "Confirm", "CONFIRM", "Aggiungi widget", "Add widget", "Applica", "Apply",
           "Crea widget", "Create widget", "Accetta", "ACCEPT", "Accept", "Crea", "Create", "Avanti", "AVANTI", "Next", "NEXT", "Salta", "SALTA", "Skip", "SKIP", "Ho capito", "Got it", "Continua", "Continue", "Consenti", "Allow", "Mentre usi l'app", "Chiudi", "Close")
CHOOSES = {"org.isoron.uhabits": ("Camminare",), "com.omgodse.notally": ("Libri da leggere",), "org.fossify.notes": ("General note",)}
# What there is to show in them: made up.
APPOINTMENTS = ("Riunione", 1), ("Palestra", 4), ("Cena da Marta", 9), ("Dentista", 26), ("Treno per Torino", 31), ("Colloquio a scuola", 50), ("Compleanno di Luca", 74), ("Bollo auto", 98)
JOTTED = ("Spesa", "Pane, latte, mele, caffè, detersivo"), ("Libri da leggere", "Il barone rampante. Lessico famigliare. Le città invisibili"), ("Idee per la casa", "Una mensola in cucina, la lampada del corridoio")


def its_things(package, name):
    """All that uiautomator has of the screen, kept in a file under this name: what an app asks changes with its versions, and
    it says why a check did not get where it had to."""
    found = [node | {"box": list(map(int, re.findall(r"\d+", node.get("bounds", ""))))} for node in ui.dump()]
    found = [node for node in found if len(node["box"]) == 4]
    lines = "".join(" ".join([node.get("resource-id") or node.get("class", ""), str(node["box"]), *(key for key in ("clickable", "scrollable", "checked") if node.get(key) == "true"),
                              *(["disabled"] if node.get("enabled") == "false" else []), *(repr(node[key]) for key in ("text", "content-desc") if node.get(key))]) + "\n"
                    for node in found if node.get("package") == package)
    with (OUT / "apps-screens.txt").open("a") as file:
        file.write(f"--- {name}, in front {front()}\n{lines}")
    return found


def android_asks():
    """Whether Android itself is asking if myGlass may show the widgets of other apps: then the answer is yes, always."""
    yes = views(resource_id="android:id/button1", package="com.android.settings")
    if not yes:
        return False
    for always in views(resource_id="android:id/alwaysUse", checked="false"):
        touch("swipe", *centre(always) * 2, 60)
    touch("swipe", *centre(yes[0]) * 2, 60)
    time.sleep(2)
    return True


def goes_through(package, name, done, within=60):
    """Goes on through what an app shows until something is [done]: its first pages, or the settings that its widget opens.
    There is a picture of each. What was pushed."""
    pushed, end, still = [], time.monotonic() + within, 0
    while time.monotonic() < end:
        if done():
            return pushed
        if android_asks():
            continue
        if front() in (APP, None):
            time.sleep(1)
            continue
        found = its_things(package, name)
        snap(f"{name}-{len(pushed) + still + 1}", 2)
        way = next(((text, node["box"]) for text in (*CHOOSES.get(package, ()), *GOES_ON) if text not in pushed or text in ("Avanti", "AVANTI", "Next", "NEXT")
                    for node in found if text in (node.get("text"), node.get("content-desc")) and node.get("enabled") != "false"), None)
        if not way:
            still += 1
            if still == 3:
                break
            time.sleep(2)
            continue
        pushed.append(way[0])
        touch("swipe", *centre(way[1]) * 2, 60)
        time.sleep(2)
    return pushed


def real_things(wanted=REAL_FRONT | REAL_BACK):
    """What there is to show: appointments in the calendar of the phone, notes in the two apps for them, tasks, a habit, some
    music. What can't be put there is said, and its widget shows that it has nothing. Of the apps [wanted] only, but for the
    appointments and the music, which take a moment."""
    now, day = int(adb("shell", "date +%s")), 86400
    calendars = "content://com.android.calendar/calendars"
    adb("shell", f"content insert --uri '{calendars}?caller_is_syncadapter=true&account_name=Prova&account_type=LOCAL' --bind account_name:s:Prova --bind account_type:s:LOCAL"
        " --bind name:s:Prova --bind calendar_displayName:s:Prova --bind calendar_color:i:-16739862 --bind calendar_access_level:i:700 --bind ownerAccount:s:Prova"
        " --bind visible:i:1 --bind sync_events:i:1")
    one = re.search(r"_id=(\d+)", adb("shell", f"content query --uri {calendars} --projection _id"))
    for title, hours in APPOINTMENTS if one else ():
        begins_at = (now // 3600 + hours) * 3600
        adb("shell", f"content insert --uri content://com.android.calendar/events --bind calendar_id:i:{one[1]} --bind title:s:{shlex.quote(title)}"
            f" --bind dtstart:l:{begins_at * 1000} --bind dtend:l:{(begins_at + 3600) * 1000} --bind eventTimezone:s:Europe/Rome")
    # These have first pages, or something to fetch or to look for, before their widgets have anything to show.
    has = {package: names for package, names in real_icons().items() if package in wanted}
    for package, long in (("de.kaffeemitkoffein.tinyweatherforecastgermany", 25), ("org.isoron.uhabits", 20), ("ch.blinkenlights.android.vanilla", 10), ("org.dmfs.tasks", 10)):
        if package not in has:
            continue
        adb("shell", "am", "start", "-W", "-n", has[package][0].split("#")[0])
        goes_through(package, f"apps-first-{package.split('.')[-1]}", lambda: False, long)
        home()
    for package in (package for package in ("com.omgodse.notally", "it.feio.android.omninotes.foss", "org.fossify.notes") if package in has):
        for number, (title, text) in enumerate(JOTTED if package != "org.fossify.notes" else JOTTED[:1]):
            adb("shell", f"am start -W -a android.intent.action.SEND -t text/plain -p {package} --es android.intent.extra.SUBJECT {shlex.quote(title)} --es android.intent.extra.TEXT {shlex.quote(text)}")
            if number:
                time.sleep(3)
            else:
                goes_through(package, f"apps-first-{package.split('.')[-1]}", lambda: False, 10)
            touch("keyevent", "KEYCODE_BACK")
            time.sleep(1)
            touch("keyevent", "KEYCODE_BACK")
            time.sleep(1)
        home()
        leave(package)
    # The app for the tasks makes its own list when it is asked for the first time.
    if "org.dmfs.tasks" in wanted:
        lists = adb("shell", "content query --uri content://org.dmfs.tasks/tasklists --projection _id:list_name")
        (OUT / "apps-tasks.txt").write_text(lists)
        one = re.search(r"_id=(\d+)", lists)
        for title in ("Chiamare l’idraulico", "Pagare la bolletta", "Prenotare le vacanze", "Portare l’auto dal meccanico", "Restituire i libri") if one else ():
            adb("shell", f"content insert --uri content://org.dmfs.tasks/tasks --bind list_id:i:{one[1]} --bind title:s:{shlex.quote(title)}")
    # A habit and the days it was done, in the file where its app has them: the app has made it by now. What the file is like
    # is in the results, for the day an update changes it.
    if "org.isoron.uhabits" in wanted:
        habits = "/data/data/org.isoron.uhabits/databases/uhabits.db"
        leave("org.isoron.uhabits")
        adb("shell", "am", "force-stop", "org.isoron.uhabits")
        midnight = now // day * day
        done = "; ".join(f"insert into Repetitions (habit, timestamp, value) values (1, {(midnight - ago * day) * 1000}, 2)" for ago in range(60) if ago % 7 not in (2, 5))
        said = adb("shell", f"sqlite3 {habits} " + shlex.quote("insert into Habits (id, archived, color, description, freq_den, freq_num, highlight, name, position, reminder_days, type, target_type, target_value, unit, question, uuid)"
            f" values (1, 0, 8, '', 1, 1, 0, 'Camminare', 0, 127, 0, 0, 0, '', '', '0123456789abcdef0123456789abcdef'); {done}; select count(*) from Repetitions; .schema") + " 2>&1")
        (OUT / "apps-habits.txt").write_text(said)
    # Three of the sounds that Android has, as if they were songs.
    adb("shell", "mkdir -p /sdcard/Music/Prova; for one in $(ls /system/product/media/audio/ringtones/*.ogg /product/media/audio/ringtones/*.ogg 2> /dev/null | head -n 3); do cp $one /sdcard/Music/Prova/; done;"
        " content call --uri content://media --method scan_volume --arg external_primary > /dev/null 2>&1")


def waits_there():
    """The tiles of the page in view that wait for their widget: their boxes, in the order of their rows."""
    things = [(names, tuple(box)) for names, box in screen() if len(box) == 4]
    found = set()
    for x, y in (centre(box) for names, box in things if PUT_BACK in names):
        around = [box for names, box in things if names and PUT_BACK not in names and box[0] <= x <= box[2] and box[1] <= y <= box[3]]
        if around:
            found.add(min(around, key=lambda box: (box[2] - box[0]) * (box[3] - box[1])))
    return sorted(found, key=lambda box: (box[1], box[0]))


def turn_to(page):
    """That page of the Home, from the first one, a swipe for each."""
    home()
    y = centre(find("Cerca"))[1]
    with no_hold():
        for _ in range(page):
            touch("swipe", 960, y, 120, y, 1500)
            time.sleep(2)


def real_put(wanted=REAL_FRONT | REAL_BACK):
    """The widgets of the real apps on the Home, as somebody has them there: the tiles are written by hand and wait, a touch
    on each puts its widget there, through its settings if it has some. guest["placed"] is that Home, with those that got
    there; what became of each, and of those that did not. Of the apps [wanted] only, each on its page."""
    first = settings()
    kept()
    tiles, none = [], []
    for package, name, page, col, row, w, h in (one for one in REAL_WIDGETS if one[0] in wanted):
        provider = next((one for one in provides(package) if one.endswith(name)), None)
        if provider:
            tiles.append({"id": f"real-{package}", "guest": {"id": 900000 + len(tiles), "provider": f"{provider}#0"}, "page": page, "col": col, "row": row, "w": w, "h": h})
        else:
            none.append(f"{package} offers {provides(package)}")
    # A page with none of them before others that have some is one that a hand added: else the Home closes it up (fitted), and
    # those after it are on another page than their own.
    pages = {tile["page"] for tile in tiles}
    empty = [page for page in range(max(pages, default=0)) if page not in pages]
    start_with({**first, "theme": "light", "home": first["home"] | {"tiles": tiles, "kept": empty}})
    home()
    has = lambda id: (guest_tile(id=id) or {}).get("guest", {}).get("id", 0)
    until(lambda: not any(has(tile["id"]) for tile in tiles), 20)
    told = []
    for page in sorted({tile["page"] for tile in tiles}):
        turn_to(page)
        here = sorted((tile for tile in tiles if tile["page"] == page), key=lambda tile: (tile["row"], tile["col"]))
        if not on_screen(lambda: len(waits_there()) == len(here), 15):
            raise Unseen(f"on page {page + 1} there should be {len(here)} tiles that wait for their widget, and there are {waits_there()}. On the screen: {words()}")
        for tile, box in zip(here, waits_there()):
            package, short = tile["id"][5:], in_short(tile["id"][5:])
            guest.setdefault("boxes", {})[tile["id"]] = box
            pushed = []
            for long in (20, 20, 40):
                # A touch may be lost, or come as a long one, which opens the menu of the tile: then the next one closes that.
                if not has(tile["id"]) and not pushed and front() == APP:
                    touch("swipe", *centre(box) * 2, 60)
                    pushed = goes_through(package, f"apps-ask-{short}", lambda: has(tile["id"]), long)
            if has(tile["id"]):
                told.append(f"{short}{' after ' + ', '.join(pushed) if pushed else ''}")
                continue
            none.append(f"{short} ({', '.join(pushed) or 'nothing pushed'})")
            snap(f"apps-ask-{short}-not-there", 2)
            for _ in range(3):
                if front() == APP:
                    break
                touch("keyevent", "KEYCODE_BACK")
                time.sleep(1)
            turn_to(page)
    guest["placed"] = settings()["home"] | {"tiles": [tile for tile in settings()["home"]["tiles"] if tile.get("guest", {}).get("id")]}
    guest["none"] = none
    return "; ".join(told)


def real_widgets(wanted):
    """Pictures of the widgets of the real apps [wanted] on the Home, on the wallpaper of Chiaro, on a dark photo and under
    Scuro: which of them have a pane behind them, and whether they are read. And under Chiaro with the pane that the menu
    puts behind each."""
    first = settings()
    told = real_put(wanted)
    placed = guest["placed"]
    paned = placed | {"tiles": [tile | {"guest": tile["guest"] | {"panel": "on"}} for tile in placed["tiles"]]}
    try:
        for name, id, more, laid_out in (("light", "light", {}, placed), ("night", "light", {"photo": "night.png"}, placed), ("dark", "dark", {}, placed), ("light-paned", "light", {}, paned)):
            start_with({**first, **more, "theme": id, "home": laid_out})
            for page in sorted({tile.get("page", 0) for tile in placed["tiles"]}):
                turn_to(page)
                # What a widget looks like is read after it is laid out, and then the pane comes or not.
                time.sleep(5)
                picture(f"apps-widgets-{name}-{page + 1}")
    finally:
        start_with({**first, "home": placed})
        home()
    if guest["none"]:
        raise Unseen(f"not on the Home: {'; '.join(guest['none'])}. The others: {told}")
    return told


def real_glass():
    """On the light wallpaper of Chiaro, what myGlass thinks of three of those widgets by itself. The agenda writes its date and
    its buttons in white on nothing, over rows that have a ground of their own: it has a dark pane, which stays, and those rows
    go to its very edge: the two are one card. The calendar is all ground: around it a pane is only a frame, and its menu has
    no word of it. The battery leaves much of its tile free: its menu puts a pane there, as round as so small a tile, and
    takes it away again."""
    agenda, calendar, battery = REAL_PANES
    tiles = {tile["id"][5:]: tile for tile in guest.get("placed", {}).get("tiles", [])}
    if not {agenda, calendar, battery} <= set(tiles):
        raise Unseen(f"not all of {agenda}, {calendar} and {battery} are on the Home, but {', '.join(tiles)}")
    first = settings()
    chosen = lambda package: guest_tile(id=f"real-{package}")["guest"].get("panel", "auto")

    def darker(package):
        """How much darker its tile is, between its edge and what the widget draws, than right beside it. Of the agenda that is
        beside its title, before the first letter and under the round corner: lower down its own rows go to the edge."""
        left, top, right, bottom = guest["boxes"][f"real-{package}"]
        rows = (top + dp(29), top + dp(37)) if package == agenda else (top + (bottom - top) // 3, bottom - (bottom - top) // 3)
        within, beside = lights((left + dp(9), rows[0], left + dp(13), rows[1]), (left, rows[0], left + dp(4), rows[1]))
        return beside - within

    def framed():
        """How far apart in light the first row of the agenda is right inside its pane, and further in where it writes nothing."""
        left, top, right, bottom = guest["boxes"][f"real-{agenda}"]
        edge, within = lights(*((left + from_, top + dp(44), left + to, top + dp(68)) for from_, to in ((dp(9), dp(13)), (dp(100), dp(150)))))
        return abs(within - edge)

    def menu(package, more=""):
        """What its menu says of the pane, which is left open."""
        held(lambda: turn_to(tiles[package].get("page", 0)), lambda: centre(guest["boxes"][f"real-{package}"]), Wrong)
        picture(f"apps-glass-menu-{in_short(package)}{more}")
        return [row for row in (GLASS, NO_GLASS) if find(row)]

    try:
        start_with({**first, "theme": "light", "home": guest["placed"]})
        turn_to(tiles[agenda]["page"])
        if not until(lambda: darker(agenda) > 0.3, 30):
            raise Wrong(f"the agenda writes in white on nothing, on a light wallpaper, and there is no dark pane behind it: its edge is {darker(agenda):.2f} darker than what is beside it")
        was = []
        for _ in range(5):
            was.append(darker(agenda))
            time.sleep(4)
        picture("apps-glass-agenda")
        if min(was) < 0.3:
            raise Wrong(f"the pane behind the agenda comes and goes: its edge was {', '.join(f'{one:.2f}' for one in was)} darker than what is beside it")
        if framed() > 0.15:
            raise Wrong(f"the rows of the agenda have a ground from side to side, and its pane shows around them: a panel in a panel, {framed():.2f} apart in light")
        said_so = {package: menu(package) for package in (agenda, calendar, battery)}
        if said_so != {agenda: [NO_GLASS], calendar: [], battery: [GLASS]}:
            raise Wrong(f"of a pane the menus say {said_so}: that of the agenda should take it away, that of the calendar, which has a ground of its own, say nothing, and that of the battery put one there")
        saves(lambda: tap(GLASS), lambda saved: chosen(battery) == "on", f"the battery after {GLASS}")
        if not until(lambda: darker(battery) > 0.3, 20):
            raise Wrong(f"after {GLASS} there is no pane behind the battery: its edge is {darker(battery):.2f} darker than what is beside it")
        picture("apps-glass-one-cell")
        if menu(battery, "-paned") != [NO_GLASS]:
            raise Wrong(f"there is a pane behind the battery, and its menu has no {NO_GLASS}: {words()}")
        # The Home would have none by itself: the choice is again to leave it to the Home, on this wallpaper and on the next.
        saves(lambda: tap(NO_GLASS), lambda saved: chosen(battery) == "auto", f"the battery after {NO_GLASS}")
        if not until(lambda: abs(darker(battery)) < 0.1, 20):
            raise Wrong(f"after {NO_GLASS} there is still a pane behind the battery: its edge is {darker(battery):.2f} darker than what is beside it")
    finally:
        start_with({**first, "home": guest["placed"]})
        home()
    return f"the pane of the agenda is {min(was):.2f} darker beside its title than what is around it, and stays so, and its rows go to the edge; the calendar has no pane to put behind it; the battery has, and one that was put there is gone when it is taken away"


def in_dp(raw):
    """A dimension as Android keeps it until it is drawn, and as dumpsys says it: a number, how its point is moved, a unit."""
    return (raw >> 8) * (1, 2 ** -7, 2 ** -15, 2 ** -23)[raw >> 4 & 3]


def smallest(tile):
    """How few cells across and down the app of a widget says that it can be made: where it says nothing, Android says the size
    that it begins with. None on a side that it doesn't let change."""
    said = re.search(rf"cmp:ComponentInfo\{{{re.escape(tile['guest']['provider'].split('#')[0])}\}}[^\n]*\n[^\n]*minResize=\((\d+)x(\d+)\)[^\n]*resizeMode=(\d+)", (OUT / "appwidget.txt").read_text())
    if not said:
        return None, None
    left, top, right, bottom = guest["boxes"][tile["id"]]
    cells = (right - left) / tile.get("w", 1) / dp(1), (bottom - top) / tile.get("h", 1) / dp(1)
    wide, high, sides = map(int, said.groups())
    # As CellGrid does: a tile leaves 7 dp around what is in it.
    return tuple(max(1, int(-(-(in_dp(one) + 14) // cell))) if sides & side else None for one, cell, side in ((wide, cells[0], 1), (high, cells[1], 2)))


def real_sizes():
    """Each of those widgets is made as small as a finger on the corner of its frame can, a cell a side, and then as large as
    it was: pictures of them after each. Over the dark photo, where the frame and what is written in the widgets are most
    easily lost. One that says it can be smaller, and can't be here, is a fault, and so is one that doesn't get its size back."""
    if not guest.get("placed"):
        raise Unseen("the widgets of the real apps are not on the Home")
    if all(smallest(tile) == (None, None) for tile in guest["placed"]["tiles"]):
        raise Unseen("in what Android writes of the widgets on the Home none says how small it can be: no size was tried")
    first = settings()
    kept()
    start_with({**first, "theme": "light", "photo": "night.png", "home": guest["placed"]})
    said_so, wrong = [], []
    try:
        for page in sorted({tile.get("page", 0) for tile in guest["placed"]["tiles"]}):
            # Not those of one size alone.
            here = [tile for tile in guest["placed"]["tiles"] if tile.get("page", 0) == page and smallest(tile) != (None, None)]
            for way in ("small", "large"):
                turn_to(page)
                edit()
                for tile in here:
                    now, short = guest_tile(id=tile["id"]), in_short(tile["id"][5:])
                    left, top, right, bottom = guest["boxes"][tile["id"]]
                    wide, high = (right - left) // tile.get("w", 1), (bottom - top) // tile.get("h", 1)
                    was = now.get("w", 1), now.get("h", 1)
                    if way == "large" and was == (tile.get("w", 1), tile.get("h", 1)):
                        continue
                    box = Theirs((left, top, left + wide * was[0], top + high * was[1]))
                    touch("swipe", *centre(box) * 2, 60)
                    until(lambda: dotted(box), 8)
                    there = dotted(box)
                    least = smallest(tile)
                    could = any(one is not None and one < cells for one, cells in zip(least, was))
                    if not there:
                        said_so.append(f"{short} stays {was[0]}×{was[1]}")
                        if could and way == "small":
                            wrong.append(f"{short} says that it can be {least[0] or was[0]}×{least[1] or was[1]}, and here, {was[0]}×{was[1]}, it has no frame to make it smaller")
                        if way == "large":
                            wrong.append(f"{short} was {tile.get('w', 1)}×{tile.get('h', 1)}, and made {was[0]}×{was[1]} it has no frame to make it larger")
                        continue
                    grip = next(one for one in ("bottom right", "right", "bottom", "bottom left", "top right", "left", "top", "top left") if one in there)
                    x, y = dots(box)[grip]
                    by = 1 if way == "large" else -1
                    aside = by * wide * (-1 if "left" in grip else 1 if "right" in grip else 0) * (way == "small" or was[0] < tile.get("w", 1))
                    down = by * high * (-1 if "top" in grip else 1 if "bottom" in grip else 0) * (way == "small" or was[1] < tile.get("h", 1))
                    carry((x, y), (x + aside, y + down), at=lambda _: snap(f"apps-size-{short}-{way}-held", 3), held=0)
                    after = guest_tile(id=tile["id"])
                    said_so.append(f"{short} {was[0]}×{was[1]} → {after.get('w', 1)}×{after.get('h', 1)}")
                    # A corner pulls both its sides: each goes in by a cell, if the widget lets it.
                    for can_be, cells, is_now, side in zip(least, was, (after.get("w", 1), after.get("h", 1)), ("wide", "high")):
                        if way == "small" and can_be is not None and can_be < cells and is_now == cells:
                            wrong.append(f"{short} says that it can be {can_be} cells {side}, and a finger leaves it at {cells}")
                    if way == "large" and (after.get("w", 1), after.get("h", 1)) != (tile.get("w", 1), tile.get("h", 1)):
                        wrong.append(f"{short} was {tile.get('w', 1)}×{tile.get('h', 1)}, and from {was[0]}×{was[1]} a finger gives it {after.get('w', 1)}×{after.get('h', 1)} and not its size back")
                go(on("Fine"), "Cerca")
                time.sleep(4)
                picture(f"apps-size-{way}-{page + 1}")
    finally:
        start_with({**first, "home": guest["placed"]})
        home()
    if wrong:
        raise Wrong(f"{'; '.join(wrong)}. All of them: {'; '.join(said_so)}")
    return "; ".join(said_so) + (f". Not tried, for they are not on the Home: {'; '.join(guest['none'])}" if guest["none"] else "")


def real_list():
    """The lists inside the widgets of the real apps that have more than they can show scroll under the finger, and the list of
    the apps stays closed."""
    if not guest.get("placed"):
        raise Unseen("the widgets of the real apps are not on the Home")
    first = settings()
    start_with({**first, "theme": "light", "photo": "night.png", "home": guest["placed"]})
    moved, wrong = [], []
    for page in sorted({tile.get("page", 0) for tile in guest["placed"]["tiles"]}):
        turn_to(page)
        for tile in [tile for tile in guest["placed"]["tiles"] if tile.get("page", 0) == page]:
            package, short = tile["id"][5:], in_short(tile["id"][5:])
            lists = views(package=package, scrollable="true")
            if not lists:
                continue
            left, top, right, bottom = lists[0]
            shown = lambda: sorted(node["text"] for node in ui.dump() if node.get("package") == package and node.get("text"))
            before = shown()
            touch("swipe", (left + right) // 2, bottom - 30, (left + right) // 2, top + 30, 1500)
            time.sleep(2)
            snap(f"apps-list-{short}", 3)
            if in_list() or not find("Cerca"):
                wrong.append(f"a swipe upwards on the list in the widget of {short} opened the list of the apps")
                home()
                turn_to(page)
            elif shown() == before:
                wrong.append(f"the list in the widget of {short} did not move under the finger")
            else:
                moved.append(f"{short}: {', '.join(before[:3])} → {', '.join(shown()[:3])}")
    start_with({**first, "home": guest["placed"]})
    home()
    if wrong:
        raise Wrong(f"{'; '.join(wrong)}. Those that moved: {'; '.join(moved) or 'none'}")
    if not moved:
        raise Unseen("no widget has a list with more than it can show")
    return "; ".join(moved)


def real_offers():
    """The page of the widgets, on those of the real apps: each app is opened, and there are pictures of all that they
    offer, with the previews, from the first to the last. An app that Android says offers widgets, and that isn't in the list to
    its end, is a fault; one that there was no time for was not seen."""
    first = settings()
    start_with({**first, "theme": "light", "photo": "night.png"})
    kept()
    offering = [package for package, *_ in real_apps.APPS if provides(package)]
    to_offers()

    def closed(down_to):
        """The apps in view, so far down the screen, that were not opened yet. The name of each begins beside its icon, and how
        many widgets it has is at the other end of the row: a preview has names and numbers too, and a tap there would add that
        widget."""
        things = [(name, tuple(box)) for names, box in screen() if len(box) == 4 for name in names]
        many = [centre(box)[1] for name, box in things if name.isdigit() and centre(box)[0] > 850]
        return [(name, box) for name, box in things if not name.isdigit() and name not in opened and 150 < box[0] < 260 and box[3] < down_to
                and any(abs(y - centre(box)[1]) < 30 for y in many)]

    opened, number, lines, last, ended = [], 0, [], False, False
    end = time.monotonic() + 360
    while time.monotonic() < end:
        # No swipe brings higher what is at the bottom when the list has ended: the last app is opened there.
        shut = closed(2330 if last else 2150)
        if shut:
            name, box = shut[0]
            opened.append(name)
            touch("swipe", *centre(box) * 2, 60)
            time.sleep(1)
            last = False
            continue
        if last:
            ended = True
            break
        number += 1
        picture(f"apps-offers-{number}")
        before = screen()
        lines += [f"{number} {name}" for names, box in before if len(box) == 4 for name in names if re.search(r", \d+ × \d+", name)]
        touch("swipe", 540, 1900, 540, 650, 1500)
        time.sleep(1)
        last = screen() == before
    (OUT / "apps-offers.txt").write_text(f"{len(offering)} of the real apps offer widgets: {', '.join(offering)}\nThe apps of the list: {', '.join(opened)}\n" + "\n".join(lines) + "\n")
    home()
    # Those that a Home may have, of the apps of the emulator too: as many as the rows of that list.
    said = re.findall(r"provider ProviderId\{[^\n]*cmp:ComponentInfo\{([^/}]+)/[^\n]*\n[^\n]*widgetCategory=(\d+)", (OUT / "appwidget.txt").read_text())
    apps = sorted({package for package, category in said if int(category) & 1})
    if len(opened) < len(apps):
        raise (Wrong if ended else Unseen)(f"Android says that {len(apps)} apps offer widgets, and in the list{'' if ended else ', of which the end was not reached in time,'} "
                                           f"{len(opened)} were opened. The apps: {', '.join(apps)}. Opened: {', '.join(opened)}")
    return f"{len(offering)} of the real apps offer widgets, and all the {len(opened)} apps of the list were opened; {number} pictures"


# Which of the real apps ask the Home for something, and what is pushed in them to get there: the first of these words, or
# of the next ones, that is on the screen.
ASK = (
    ("com.w2sv.wifiwidget", "widget", (r"continue( to .*)?", r"pin (the )?widget|aggiungi (il )?widget|add (the )?widget|fissa.*")),
    ("org.fossify.notes", "shortcut", (r"altre opzioni|more options", r"crea scorciatoia|create shortcut|aggiungi scorciatoia.*", r"ok|crea|create")),
)


def real_asks():
    """A real app asks the Home for its widget, and another for a shortcut to one of its notes: the panel of myGlass comes
    up over each, and with Aggiungi what was asked is there."""
    first = settings()
    start_with({**first, "theme": "light", "photo": "night.png"})
    has, said_so, none = real_icons(), [], []
    for package, what, words_there in ASK:
        if package not in has:
            none.append(f"{package} did not come")
            continue
        before = {tile["id"] for tile in settings()["home"]["tiles"]}
        adb("shell", "am", "start", "-W", "-n", has[package][0].split("#")[0])
        time.sleep(5)
        end, pushed = time.monotonic() + 90, []
        while time.monotonic() < end and not find(ADD):
            found = its_things(package, f"apps-asks-{what}")
            snap(f"apps-asks-{what}-{len(pushed) + 1}", 2)
            way = next(((name, node["box"]) for step in reversed(words_there) for node in found if node.get("enabled") != "false"
                        for name in (node.get("text"), node.get("content-desc")) if name and re.fullmatch(step, name.strip(), re.I)), None)
            if not way:
                # Its first pages, or what it asks.
                way = next(((text, node["box"]) for text in GOES_ON for node in found if text in (node.get("text"), node.get("content-desc")) and node.get("enabled") != "false"), None)
            if not way:
                break
            pushed.append(way[0])
            touch("swipe", *centre(way[1]) * 2, 60)
            on_screen(lambda: find(ADD), 4)
        if front() != APP or not find(ADD):
            none.append(f"{package} did not ask: pushed {pushed}, in front {front()}, on the screen {words()}")
            touch("keyevent", "KEYCODE_HOME")
            leave(package)
            home()
            continue
        picture(f"apps-asks-{what}-panel")
        # A touch in the first half second is not a yes.
        time.sleep(1)
        tap(ADD)
        came = lambda: [tile for tile in settings()["home"]["tiles"] if tile["id"] not in before]
        # For a widget Android asks too, the first time.
        if not until(lambda: came() or android_asks() and None, 40):
            raise Wrong(f"with {ADD} the {what} of {package} is not on the Home. On the screen: {words()}")
        # The first time that the Home is back it is on the page of what was added.
        touch("keyevent", "KEYCODE_HOME")
        on_screen(lambda: front() == APP and find("Cerca"), 15)
        picture(f"apps-asks-{what}-home")
        leave(package)
        said_so.append(f"{package}, after {', '.join(pushed)}: {came()[0]}")
    start_with(first)
    home()
    if none:
        raise Unseen("; ".join(none + said_so))
    return "; ".join(said_so)


# The dots of the notifications on the icons: what the friend writes is what they count (tools/friend, Writer).

DOTS, DOT_CHOICES = "Pallini delle notifiche", ("Nessuno", "Pallino", "Numero")
DOTS_OFF, DOTS_TOO = "Android ha spento i pallini.", "I pallini seguono anche le impostazioni di Android."
REFUSED = "Android non lo permette ancora: accendi per chiederlo di nuovo"
FRIEND_APP, OLMO_PIN = f"{FRIENDLY}/.FriendActivity#0", f"{FRIENDLY}/shortcut:olmo#0"
# One that says it is five, one with no words, one that stays, one in a channel without dots, and one of a hundred and twenty.
FIVE_IS, WORDLESS_IS, STAYS_IS, UNBADGED_IS, MANY_IS = 40, 41, 42, 43, 44
# Of the messages the friend writes the dots count four: that for the others is no notification of somebody.
FRIEND_COUNTS = 4
# What Ines wrote, which the friend has as soon as it is opened (tools/friend, Chats): it is taken away before the dots are counted.
INES_IS = 1


def friend_quiet():
    """The friend without notifications, Ines's too."""
    writes("none", set(), FRIEND_HAS | {INES_IS})


def with_dots(name, count):
    """What a screen reader says of an icon with a dot, and uiautomator: its name, and how many notifications its app has."""
    return f"{name}, {count} {'notifica' if count == 1 else 'notifiche'}" if count else name


def dots_home(saved, choice="number"):
    """The friend on the first page, in the dock, in a folder in the dock and in one on the page, last in a large folder where it
    is together with others in the last place, and its conversation with Olmo: written by hand, with the dots chosen."""
    first = saved["home"]
    apps = [tile["app"] for tile in first["tiles"] if tile.get("app")] + [app for folder in folders(saved).values() for app in folder["apps"]]
    apps += [key for key in first.get("dock", []) if "/" in key]
    apps = [app for app in apps if "/shortcut:" not in app]
    apps = [app for app in dict.fromkeys(apps) if not app.startswith(FRIENDLY)]
    if len(apps) < 9:
        raise Unseen(f"the Home has only {len(apps)} apps to lay the friend among: {apps}")
    widgets = [tile for tile in first["tiles"] if tile.get("widget") and (tile.get("col"), tile.get("row")) != (2, 2)]
    first["tiles"] = widgets + [
        {"id": "dots-large", "folder": {"apps": apps[:9] + [FRIEND_APP], "name": "Grande"}, "col": 2, "row": 2, "w": 2, "h": 2},
        {"id": "dots-small", "folder": {"apps": [apps[0], FRIEND_APP, apps[1]], "name": "Insieme"}, "row": 4},
        {"id": "dots-app", "app": FRIEND_APP, "col": 1, "row": 4},
        {"id": "dots-chat", "app": OLMO_PIN, "col": 2, "row": 4},
        {"id": "dots-other", "app": apps[2], "col": 3, "row": 4},
    ]
    first["dock"] = [FRIEND_APP, apps[3], "folder:dots-docked"]
    first["dockFolders"] = {"dots-docked": {"apps": [apps[4], FRIEND_APP], "name": "Nel dock"}}
    return saved | {"dots": choice}


def dots_said(count, chat=1):
    """What a screen reader says of each place where the friend is, as many notifications as it has: of the conversation those of
    Olmo alone."""
    return [with_dots("Friend", count), with_dots(said("Insieme", 3), count), with_dots(said("Grande", 10), count),
            with_dots(said("Nel dock", 2), count), with_dots(of_app(CHATTING[1].split()[0], "Friend"), chat if count else 0)]


def dots_seen(count, chat=1, within=25):
    """Whether all the places of the friend say that it has [count] notifications, the dock too."""
    wanted = dots_said(count, chat)
    twice = with_dots("Friend", count)
    return on_screen(lambda: all(map(find, wanted)) and len([box for names, box in screen() if twice in names]) >= 2, within)


def front_page():
    """The activity in front, as Android names it."""
    found = re.search(r"^ *(?:topResumedActivity=|ResumedActivity: )ActivityRecord\{\S+ u\d+ ([\w.]+/[\w.$]+)", adb("shell", "dumpsys", "activity", "activities"), re.M)
    return found[1] if found else None


def dots_choice():
    """In Aspetto, under the names of the apps: none at first. Chosen without access to the notifications it opens Android's page
    for it, as the search does, and says that Android does not allow it; let in, it says nothing. With Android's own dots off it
    says so, and Apri opens Android's page of the notifications. Whether myGlass can read that, and whether that page opens from
    an app, is what this says: the task left it to be seen."""
    # The friend is in front from when it told Android of its conversations.
    leave(FRIENDLY)
    home()
    look()
    bring(DOTS)
    if not all(map(find, DOT_CHOICES)) or settings().get("dots"):
        raise Wrong(f"under the names of the apps there are not the three choices of the dots, or one is chosen already: {settings().get('dots')}. On the screen: {words()}")
    picture("dots-choice-row")
    tap(DOT_CHOICES[2], near=DOTS)
    if not until(lambda: front() == "com.android.settings", 20):
        raise Wrong(f"the dots chosen without access to the notifications, Android's page for it did not open. In front: {front()}")
    picture("dots-asked")
    touch("keyevent", "KEYCODE_BACK")
    if not wait(REFUSED, DOTS, within=20) or settings().get("dots") != "number":
        raise Wrong(f"back from Android's page without allowing it, the choice does not say that Android does not allow it, or is not saved: {settings().get('dots')}. On the screen: {words()}")
    picture("dots-refused")
    adb("shell", "cmd", "notification", "allow_listener", LISTENS)

    def again():
        home()
        look()
        bring(DOTS)

    again()
    if find(REFUSED) or not until(listening, 30):
        raise Wrong(f"let in, the choice still says that Android does not allow it, or Android does not bring the notifications. On the screen: {words()}")
    adb("shell", "settings put secure notification_badging 0")
    try:
        again()
        read = wait(DOTS_OFF, within=10)
        page = None
        if read:
            picture("dots-android-off")
            tap("Apri", near=DOTS_OFF)
            if until(lambda: front() not in (APP, None), 15):
                page = front_page()
                picture("dots-android-page")
            touch("keyevent", "KEYCODE_BACK")
        elif not find(DOTS_TOO):
            raise Wrong(f"with Android's dots off the choice says neither that nor that the dots follow Android. On the screen: {words()}")
    finally:
        adb("shell", "settings put secure notification_badging 1")
    if read and not page:
        raise Wrong("Apri beside what Android has turned off opened nothing")
    return (f"notification_badging is read; Apri opens {page}" if read else "notification_badging can't be read: the choice says that the dots follow Android too")


def dots_counted():
    """The friend on the Home, in the dock, in folders and with its conversation: its notifications put a dot on each, which a
    screen reader says after the name, and the conversation has one only for that of Olmo. What has no words, what stays, what
    its channel wants without dots and what stands for others are not counted; one that says it is five is five, and a hundred
    and twenty are more than 99. They go as the notifications go. With only the dots on nothing that was written is in the memory
    of myGlass."""
    # Given here too: the choice may not have got that far.
    adb("shell", "cmd", "notification", "allow_listener", LISTENS)
    leave(FRIENDLY)
    friend_quiet()
    start_with(dots_home(settings()))
    home()
    if not until(listening, 30):
        raise Unseen("Android does not bring the notifications to myGlass")
    if not dots_seen(0, within=30):
        raise Wrong(f"before any notification the friend is not everywhere it was written, or it says that it has some. On the screen: {words()}")
    writes("messages", FRIEND_HAS)
    if not dots_seen(FRIEND_COUNTS):
        raise Wrong(f"with {FRIEND_COUNTS} notifications that count, the places of the friend do not say so: {dots_said(FRIEND_COUNTS)}. On the screen: {words()}")
    picture("dots-home")
    # Not the name of Olmo: his conversation is on the Home.
    left = in_memory({OLMO[1], ELIA[1], BANK[1], ELIA[0], BANK[0]})
    if left:
        raise Wrong(f"with only the dots on, what was written is in the memory of myGlass: {sorted(left)}")
    writes("dots", FRIEND_HAS | {FIVE_IS, WORDLESS_IS, STAYS_IS, UNBADGED_IS})
    if not dots_seen(FRIEND_COUNTS + 5):
        raise Wrong(f"one that says it is five is not five, or one without words, one that stays or one without dots is counted. On the screen: {words()}")
    writes("many", {MANY_IS})
    many = FRIEND_COUNTS + 5 + 120
    if not dots_seen(many):
        raise Wrong(f"with {many} notifications the places of the friend do not say so. On the screen: {words()}")
    picture("dots-many")
    writes("undots", FRIEND_HAS, {FIVE_IS, WORDLESS_IS, STAYS_IS, UNBADGED_IS, MANY_IS})
    writes("less", FRIEND_HAS - {ELIA_IS}, {ELIA_IS})
    if not dots_seen(FRIEND_COUNTS - 1):
        raise Wrong(f"as notifications go the dots do not count less. On the screen: {words()}")
    writes("none", set(), FRIEND_HAS)
    if not dots_seen(0):
        raise Wrong(f"with no notification of the friend there is still a dot. On the screen: {words()}")
    picture("dots-gone")
    writes("messages", FRIEND_HAS)
    if not dots_seen(FRIEND_COUNTS):
        raise Wrong(f"written again, the dots are not there again. On the screen: {words()}")
    return f"{FRIEND_COUNTS}, {FRIEND_COUNTS + 5}, {many}, {FRIEND_COUNTS - 1}, none and {FRIEND_COUNTS} again; Olmo one"


def dots_listed():
    """In the list of the apps the friend says it has them, in the rows from A to Z too, and among the collections, where it is one
    of those opened more."""
    app_list()
    bring("Friend")
    if not find(with_dots("Friend", FRIEND_COUNTS)):
        raise Wrong(f"in the list of the apps the friend does not say that it has notifications. On the screen: {words()}")
    picture("dots-list")
    opened_more(4)
    start_with(settings() | {"collections": True})
    app_list()
    if not on_screen(lambda: find(with_dots("Friend", FRIEND_COUNTS)), 20):
        raise Wrong(f"among the collections the friend does not say that it has notifications. On the screen: {words()}")
    picture("dots-collections")
    to_letters()
    bring("Friend")
    if not find(with_dots("Friend", FRIEND_COUNTS)):
        raise Wrong(f"from A to Z the friend does not say that it has notifications. On the screen: {words()}")
    picture("dots-a-to-z")
    touch("keyevent", "KEYCODE_BACK")
    touch("keyevent", "KEYCODE_BACK")
    start_with(settings() | {"collections": False})
    home()


def dots_drawn():
    """Notifications that come and go while the page of the measures records the Home: each draws an icon again, and nothing is
    worked out again, neither the Home nor its tiles."""
    home()
    if not dots_seen(FRIEND_COUNTS):
        raise Unseen(f"the friend does not have its dots to begin with. On the screen: {words()}")

    def record():
        look()
        bring("Misure")
        go(lambda: tap("Misure"), "Registra 10 secondi", "Memoria in uso")
        tap("Registra 10 secondi")
        time.sleep(2)
        adb("shell", "am", "broadcast", "-f", "32", "-n", f"{FRIENDLY}/.Writer", "--es", "writes", "dots")
        time.sleep(3)
        adb("shell", "am", "broadcast", "-f", "32", "-n", f"{FRIENDLY}/.Writer", "--es", "writes", "undots")

    go(record, "Dieci secondi di Home", fault=Wrong, within=30)
    frames, homes, tiles, panes, shaders = measured()
    said = f"{frames} frames: the Home worked out again {homes} times and its tiles {tiles}, {panes} panes of glass drawn, {shaders} shaders made"
    if homes > 1 or tiles > 1 or shaders:
        raise Wrong(f"while notifications came and went, myGlass did what it should not. {said}")
    home()
    if not dots_seen(FRIEND_COUNTS):
        raise Wrong(f"after they went the dots do not say what is left. On the screen: {words()}")
    return said


def dots_spoiled():
    """A notification that nobody else can read takes nothing down: the process is the same, and the dots are there. It is behind
    a crowd of its group, as in notes-spoiled: Android's own shade would fall for it, and cover everything. If it does, that is
    what this says."""
    # Of the crowd the first stands for the others.
    crowd = FRIEND_COUNTS + len(CROWD_IS) - 1
    writes("crowd", FRIEND_HAS | CROWD_IS)
    if not dots_seen(crowd):
        raise Unseen(f"with the crowd the friend does not say {crowd}. On the screen: {words()}")
    before, begun = running(), clock()
    try:
        writes("poison", FRIEND_HAS | CROWD_IS | {POISON_IS})
        time.sleep(3)
        home()
        if running() != before:
            raise Wrong(f"with it there the process of myGlass went from {before} to {running() or 'none'}")
        if not on_screen(lambda: any(find(with_dots("Friend", count)) for count in (crowd, crowd + 1)), 20):
            raise Unseen(f"with it there the friend does not say {crowd}. On the screen: {words()}")
    except Unseen as error:
        shade = crashed("com.android.systemui", begun)
        raise Unseen(f"Android's own shade fell for it: {shade}. {error}") if shade else error
    finally:
        adb("shell", "am", "broadcast", "-f", "32", "-n", f"{FRIENDLY}/.Writer", "--es", "writes", "cure")
    if not until(lambda: not (CROWD_IS | {POISON_IS}) & noticed(FRIENDLY), 25) or not dots_seen(FRIEND_COUNTS):
        raise Wrong(f"the crowd gone, the friend does not say {FRIEND_COUNTS} again. On the screen: {words()}")
    return f"{crowd} with the crowd, the same with it there"


def dots_taken_back():
    """Android takes the notifications back from myGlass: the dots go, and the choice says that Android does not allow it; given
    again, they are there again, with nobody who touches anything."""
    home()
    if not dots_seen(FRIEND_COUNTS):
        raise Unseen(f"the friend does not have its dots to begin with. On the screen: {words()}")
    adb("shell", "cmd", "notification", "disallow_listener", LISTENS)
    try:
        if not dots_seen(0):
            raise Wrong(f"myGlass is not let in any more, and the friend still says it has notifications. On the screen: {words()}")
        picture("dots-taken-back-home")
        look()
        bring(DOTS)
        if not wait(REFUSED, within=20):
            raise Wrong(f"myGlass is not let in any more, and the choice of the dots does not say so. On the screen: {words()}")
    finally:
        adb("shell", "cmd", "notification", "allow_listener", LISTENS)
    if not until(listening, 30):
        raise Wrong("let in again, Android does not bring the notifications to myGlass")
    home()
    if not dots_seen(FRIEND_COUNTS):
        raise Wrong(f"let in again, the dots are not there again. On the screen: {words()}")


def dots_off():
    """Turned off, no icon has a dot and Android does not bring the notifications any more, which nobody else wants; turned on
    again as a dot alone, it brings them, and a screen reader still says how many."""
    look()
    bring(DOTS)
    saves(lambda: tap(DOT_CHOICES[0], near=DOTS), lambda saved: not saved.get("dots"), "no dots")
    if not until(lambda: not listening(), 30):
        raise Wrong("with the dots off and the notifications not searched, Android still brings them to myGlass")
    home()
    if not dots_seen(0):
        raise Wrong(f"with the dots off the friend still says it has notifications. On the screen: {words()}")
    picture("dots-off-home")
    look()
    bring(DOTS)
    saves(lambda: tap(DOT_CHOICES[1], near=DOTS), lambda saved: saved.get("dots") == "dot", "a dot")
    if not until(listening, 30):
        raise Wrong("with the dots on again Android does not bring the notifications")
    home()
    if not dots_seen(FRIEND_COUNTS):
        raise Wrong(f"as a dot alone, a screen reader is not told how many. On the screen: {words()}")
    picture("dots-dot")


def dots_themes():
    """Pictures, to be looked at: the dots on the Home, in the dock, on a small and a large folder and on a conversation, light,
    dark, on white panels and Monokai, with icons of colour and of glass, in every shape; one with more than 99; and the bite
    of a dot large, where the wallpaper is seen through it."""
    adb("shell", "cmd", "notification", "allow_listener", LISTENS)
    leave(FRIENDLY)
    friend_quiet()
    writes("messages", FRIEND_HAS)
    saved = dots_home(settings())
    looks = (("light", {}), ("dark", {}), (PAPER, {}), ("monokai", {}), ("light", {"icons": "glass"}), ("dark", {"icons": "glass", "dots": "dot"}),
             ("light", {"iconShape": "circle"}), ("light", {"iconShape": "square"}), ("dark", {"iconShape": "drop"}), ("light", {"iconShape": "hexagon"}),
             ("dark", {"icons": "glass", "iconShape": "square"}))
    for id, more in looks:
        name = "dots-themes-" + "-".join([id, *(str(value) for value in more.values())])
        start_with(saved | {"theme": id} | more)
        home()
        if not dots_seen(FRIEND_COUNTS, within=30):
            raise Wrong(f"under {id} {more} the friend does not have its dots. On the screen: {words()}")
        picture(name)
        if more or id != "light":
            continue
        # Held, the icon lifted over its menu has its dot; and the Home being changed keeps them all.
        held_menu(with_dots("Friend", FRIEND_COUNTS), "Informazioni app")
        picture("dots-themes-menu")
        touch("keyevent", "KEYCODE_BACK")
        edit()
        picture("dots-themes-edit")
        if not dots_seen(FRIEND_COUNTS, within=20):
            raise Wrong(f"with the Home being changed the places of the friend do not say how many it has. On the screen: {words()}")
        tap("Fine")
    writes("many", {MANY_IS})
    start_with(saved | {"theme": "light"})
    home()
    if not dots_seen(FRIEND_COUNTS + 120, within=30):
        raise Wrong(f"with more than 99 the friend does not say how many. On the screen: {words()}")
    picture("dots-themes-many")
    writes("undots", FRIEND_HAS, {MANY_IS})
    return f"{len(looks) + 1} Homes"


def noticed_by(package, user):
    """The numbers of the notifications that are there of an app in that user, as it calls them: from their keys."""
    said = adb("shell", "dumpsys", "notification", "--noredact")
    return {int(id) for id in re.findall(rf"key={user}\|{re.escape(package)}\|(\d+)\|", said)}


def dots_space():
    """The friend in the private space too, written to there: in the glass of the space it says how many, and nothing else says
    any. Locked, nothing says a notification, at the end of the list or on the Home; open again, nothing of them stayed in
    myGlass where Android has taken them away."""
    adb("shell", "cmd", "notification", "allow_listener", LISTENS)
    leave(FRIENDLY)
    friend_quiet()
    start_with(settings() | {"dots": "number"})
    home()
    if not until(listening, 30):
        raise Unseen("Android does not bring the notifications to myGlass")
    put = adb("shell", f"pm install-existing --user {space_user} {FRIENDLY} 2>&1")
    adb("shell", f"pm grant --user {space_user} {FRIENDLY} android.permission.POST_NOTIFICATIONS 2>&1")
    adb("shell", "am", "broadcast", "--user", space_user, "-f", "32", "-n", f"{FRIENDLY}/.Writer", "--es", "writes", "messages")
    if not until(lambda: FRIEND_HAS <= noticed_by(FRIENDLY, space_user), 30):
        raise Unseen(f"the friend in the private space was told to write, and Android has of it {sorted(noticed_by(FRIENDLY, space_user))}. {' '.join(put.split())[:200]}")
    spoken = lambda: sorted({n for names, _ in screen() for n in names if "notific" in n.lower()})
    there = with_dots("Friend", FRIEND_COUNTS)
    title = space_glass()
    in_space = lambda said: title and any(box[1] > title[3] for names, box in screen() if said in names)
    if not on_screen(lambda: in_space(there), 20):
        raise Wrong(f"with the space open the friend in its glass does not say {there}. On the screen: {words()}")
    if spoken() != [there]:
        raise Wrong(f"with the space open more than the friend in its glass says notifications: {spoken()}")
    picture("dots-space-open")
    lock_space()
    gone = until(lambda: not noticed_by(FRIENDLY, space_user), 30)
    to_the_end()
    if spoken():
        raise Wrong(f"the space is locked, and the list still says {spoken()}")
    picture("dots-space-locked")
    home()
    if spoken():
        raise Wrong(f"the space is locked, and the Home says {spoken()}")
    title = space_glass()
    if not title or not find(SPACE_OPEN):
        raise Unseen(f"the space is not locked in the list of the apps. On the screen: {words()}")
    tap(SPACE_OPEN)
    if not on_screen(lambda: find(SPACE_CLOSE), 30):
        raise Wrong(f"after Sblocca the space did not open: Android says {space_said()}. On the screen: {words()}")
    to_the_end()
    title = find(SPACE_NAME)
    now = with_dots("Friend", 0 if gone else FRIEND_COUNTS)
    if not on_screen(lambda: in_space(now) and (gone and not spoken() or not gone), 20):
        raise Wrong(f"open again, with Android having {sorted(noticed_by(FRIENDLY, space_user))} of the friend there, its glass does not say {now}, but {spoken()}. On the screen: {words()}")
    return ("locked, Android took the notifications of the space away, and open again nothing of them stayed" if gone else
            f"locked, Android kept the notifications of the space ({sorted(noticed_by(FRIENDLY, space_user))}), and open again the friend says them; locked, nothing said them")


def group(name, *ready):
    """Where a group begins in STEPS: its name, and what gets a newly installed myGlass ready for its checks."""
    return name, ready


# What gets a group ready, with the words for it when it goes wrong.
OPENED = "myGlass is started for the first time, Scuro chosen in the welcome, and the welcome closed", opened
A_GUEST = "a widget of another app is put on the Home", a_guest
REAL_APPS = "the real apps are installed", real_apps_in
REAL_THINGS = "the real apps of the first two pages are given something to show", lambda: real_things(REAL_FRONT)
REAL_THINGS_MORE = "the real apps of the last two pages are given something to show", lambda: real_things(REAL_BACK)
REAL_PUT = "the widgets of the real apps of the first two pages are put on the Home", lambda: real_put(REAL_FRONT)
REAL_PUT_MORE = "the widgets of the real apps of the last two pages are put on the Home", lambda: real_put(REAL_BACK)
REAL_THINGS_PANED = "the agenda and the calendar are given appointments", lambda: real_things(REAL_PANES)
REAL_PUT_PANED = "the widgets of the agenda, the calendar and the battery are put on the Home", lambda: real_put(REAL_PANES)
A_FRIEND = "the friend is installed, and tells Android about its conversations", a_friend
A_PERSON = "somebody is put in the address book, with a number", a_person
A_HOUSE = "the friend is installed with a house, which is on", a_house
TO_PLAY = "the friend is installed, to play something", lambda: put_app(FRIEND, "the friend")
A_PLAYER = "the friend is installed, and opened to be a music app", a_player
A_PLAYER_ON = "the friend is installed as a music app, which is on for the search", a_player_on
A_MAP = "the friend is installed, as the only map of the phone", lambda: put_app(FRIEND, "the friend")
AN_AGENDA = "the calendar has some events, and the search is allowed to look there, and does", an_agenda
MY_EVENTS = "the calendar has a breakfast going on, a lunch tomorrow and a birthday after it", agenda_ready
AGENDA_ON = "myGlass may read the calendar, and the widget of the events is at the top of the first page", agenda_on
A_CALENDAR = "the friend is installed, to be the calendar of the phone while that of the emulators is turned off", lambda: put_app(FRIEND, "the friend")
A_BROWSER = "a real browser is downloaded, put on the phone, and opened on a page that this machine gives it", a_browser
A_SPACE = "a private space is made from the shell, with the clock of the emulator in it, and started", a_space
COLLECTED = "the list of the apps is in collections, with the four apps opened more in the first", collected
# In place of the install of this version: the two phones that it comes to as an update.
FROM_PUBLISHED = "the version that is published is installed, used, and made the Home and the wallpaper of the phone", published_used
OVER_A_PHOTO = "the version that is published is installed, made the Home of the phone, and used with a dark photo behind its light theme", published_over_a_photo

# These want something from the network, and a whole run leaves them out: they run when they are named. The real apps come
# from F-Droid; browser takes a browser, 350 MB that others publish, and what it finds is as much of that browser as of myGlass.
# And memory-collections, which weighs again what memory-long weighs, with the list in collections: to lay them side by side.
BY_NAME = "apps", "apps-menus", "apps-widgets", "apps-widgets-more", "apps-glass", "apps-sizes", "apps-sizes-more", "apps-offers", "browser", "memory-collections"

# The checks, in the order of checks.txt, cut into groups. A group is the checks from its line to the line of the next
# group, on an emulator of its own: a check can count on what the checks before it in its group left, and on nothing
# of the other groups. What a group needs of them is made again, by the short way, by what gets it ready.
STEPS = [
    group("start"),
    ("first-run", "a clean install opens the welcome with three themes, the light one in the middle on a light phone, then the Home with its widgets", first_run),
    ("first-run-home", "until it is closed the welcome is in every Home that Android opens, and after that in none", first_run_home),
    ("first-run-ask", "with another Home the welcome asks Android, and after two no's opens its page of the Home apps; Non ora and Back leave it for later", asked_home),
    # Here because there is room for it: it has nothing to do with the first start.
    ("search-themes", "pictures of the results and of that page, light, dark and on white panels", search_themes),
    # For the same reason; and the full page that they leave is for no other check.
    ("added-widget", "with the page in view full, a widget from the page of the widgets goes on the next one, and so does the Home", added_widget),
    ("added-icon", "so does an app put on the Home from the list of them", added_icon),
    ("chosen-later", "what is chosen in Android's selector of files arrives also when Android has ended myGlass meanwhile: a copy, a theme, and a copy on the page of the first time", chosen_later),
    group("home", OPENED),
    ("own-entry", "myGlass is among the apps, and its icon there opens Aspetto in the Home that is open", own_entry),
    ("own-entry-home", "its icon has the menu of every app, and put on the Home it opens Aspetto from there too", own_entry_home),
    ("theme-light", "Chiaro, saved and on the Home", theme("Chiaro", "light")),
    ("theme-dark", "Scuro, saved and on the Home", theme("Scuro", "dark")),
    # The last one is not the theme of a new install, so that losing the settings shows after a restart.
    ("theme-monokai", "Monokai, saved and on the Home", theme("Monokai", "monokai")),
    ("widget-ready", "a ready-made widget from the gallery to the Home", ready_widget),
    ("widget-made", "a widget made in the editor, saved on the Home", made_widget),
    ("restart", "theme and widgets are there after a force-stop", comes_back(lambda: adb("shell", "am", "force-stop", APP))),
    ("update", "theme and widgets are there after installing the APK over itself", comes_back(install)),
    ("widget-edge", "a thin part at the edge of a widget, stretched there in the editor", thin_part),
    ("theme-import", "a theme opened from a file, and put on", import_theme),
    ("theme-delete", "the imported theme deleted while it is on", delete_theme),
    ("licenses", "the licenses at the end of Aspetto open and can be read", licenses),
    ("measures", "the page of the measures records the Home while the list of the apps moves, and the Home is not worked out again for it", measures),
    ("menu-moves", "and while the menu of an app comes and goes: the Home is worked out again only for that, its tiles not at all", menu_moves),
    # After the ones above: they leave a Home of their own.
    ("widget-bare", "a widget of the first Home lies right on the wallpaper where it is read, and has the pane of the theme where it or the one beside it isn't", widget_bare),
    ("widget-glass", "the glass of a widget of myGlass is taken away and put back from its menu", widget_glass),
    ("widget-ground", "in its editor the big clock has glass only if needed as a choice, and is drawn with none there", widget_ground),
    group("memory", OPENED),
    ("memory-tour", "what myGlass holds on the graphics card as the Home starts, and back from the list of the apps and from Aspetto", memory_tour),
    # As it comes, in the pictures that the check before it has taken.
    ("page-whole", "Aspetto is whole as it comes over the Home and as it goes: it is not cut off on its way", page_whole),
    ("memory-menu", "and with the menu of an app open, on the Home and in the list of the apps", memory_menu),
    ("memory-folder", "and with folders on the Home, one of them open", memory_folder),
    ("memory-guest", "and with a widget of another app on the Home", memory_guest),
    ("memory-wallpaper", "and when it is the wallpaper of the phone too", memory_wallpaper),
    ("memory-welcome", "what the welcome holds, its three Homes in small, goes with it", memory_welcome),
    # Five minutes, which no other group has room for.
    group("memory-long", OPENED),
    ("memory-use", "what five minutes of use leave on the graphics card", memory_use),
    ("memory-away", "what it holds while another app is in front, and with the Home back", memory_away),
    ("memory-photo", "a photo in a widget is kept as large as it is drawn, and is seen there", memory_photo),
    ("memory-theme", "the wallpaper of a theme that was left is not kept", memory_theme),
    ("memory-second", "nor that of the Home of the icon, which Android ends when the Home button opens another", memory_second),
    ("memory-follow", "with a theme for the day and another for the night, the icons of both stay while another app is in front", memory_follow),
    group("guests", OPENED),
    ("host-add", "a widget of another app from the page of the widgets to the Home, through Android's question", host_add),
    ("host-glass", "drawn in white, on a white wallpaper it has a dark pane behind it, that its menu takes away and puts back", host_glass),
    ("host-restart", "it is there, with what it shows, after installing the APK over itself", host_restart),
    ("host-resize", "a finger takes a side of it a cell in, with the frame that its menu puts around it, and the widget is told how large it is", host_resize),
    ("host-hold", "held, it has the menu of every tile; taken away, its id goes back to Android", host_hold),
    ("host-gone", "a widget that Android no longer has waits in its tile, and a touch puts it back; one of no app goes away", host_gone),
    ("host-touch", "a swipe that begins on the widget turns the page or opens the list of the apps; a tap is the widget's", host_touch),
    ("host-twice", "two quick touches that close the search with the widget under them open nothing", host_twice),
    ("host-scroll", "a list inside a widget scrolls under the finger, and the list of the apps stays closed; to the side, the page turns", host_scroll),
    # After the ones above: it leaves other apps open, which they have no use for.
    ("apps-open", "another app opens from the dock, from the Home and from the list of the apps", apps_open),
    group("look", OPENED, A_GUEST),
    ("look-shape", "a shape chosen for the icons is that of the icons of the Home, also after a force-stop", look_shape),
    ("look-wallpaper", "a photo is behind every theme, moved and darkened as it was laid in Aspetto", look_wallpaper),
    ("look-search", "the page that says where to search opens from Aspetto; what Android is told no for stays off, and says so", look_search),
    # Before the copy, which then has a Home of another measure in it, and gives that back.
    ("look-grid", "five columns chosen in the card of the grid, for the copy that follows to take along", lambda: measure(cols=5)),
    ("look-copy", "everything out to one file, and back in from it as it was; a damaged file changes nothing, and nothing is asked of Android by itself", look_copy),
    ("look-moved", "the copy of another user of the phone finds the apps that are here, and says which are not", look_moved),
    group("shape", OPENED, A_GUEST),
    ("shape-grid", "another grid chosen in Aspetto loses nothing and has nothing off it; the widget of another app is still Android's; the grid of before is the Home of before", shape_grid),
    ("shape-dock", "a dock of six, and of three: what has no place goes on the Home, and comes back in its order", shape_dock),
    ("shape-lock", "locked, the Home is not changed by a finger, also after a force-stop: nothing is carried away, the menus say why, and unlock", shape_lock),
    # In groups of their own: together with the others they would take longer than a group is meant to.
    group("shape-pages", OPENED, A_GUEST),
    ("shape-pages", "the pages all together: one added, moved, carried, taken away with what it has, and the one that the Home button opens", shape_pages),
    # Before the next one, which leaves another measure behind. Here because there is room for it, and there is none with memory.
    ("shape-memory", "what the graphics card has with a full Home of 6 by 8, in the card of the grid and with the pages all together; the wallpapers drawn there go, and the icons of the sizes that were tried", shape_memory),
    ("shape-restart", "grid, size of the icons, chosen twice, and of the names are there after a force-stop, saved and on the screen", shape_restart),
    group("shape-seen", OPENED),
    ("shape-seen", "pictures of a full Home of 3 by 4, 3 by 8, 5 by 7 and 6 by 8, light, dark and on white panels, with icons large and small, and of its drawing in Aspetto", shape_seen),
    ("shape-looks", "pictures of the Home being changed, of its pages and of its lock, light, on white panels and with letters twice as large", shape_looks),
    # Here because there is room for it.
    ("menu-list", "the menu of an app that the list has taken half up behind its field: the slab covers the field, and the copy of its icon is whole", menu_listed),
    # In a group of its own: with the pictures above it took longer than a group is meant to.
    group("shape-panes", OPENED),
    ("shape-wide", "a finger makes a widget of myGlass as wide as a page of six columns, and no wider than one of three", shape_wide),
    ("shape-panes", "with glass icons on a full page of 4 by 6 and of 6 by 8, the list opens and a page turns over a Home that is not worked out again", shape_panes),
    # Here because there is more room for it than with the pictures of the Home being changed.
    ("edit-panes", "nothing of glass is on each thing of a Home that is being changed, to be drawn again at every frame", edit_panes),
    group("search", OPENED),
    ("search-typo", "an app is found with a wrong letter, and opens with Go on the keyboard", search_typo),
    ("search-page", "a page of Android's settings is found by what it is about, and opens", search_page),
    ("search-sum", "a sum has its result, and a touch copies it", search_sum),
    ("search-web", "what nothing on the phone is called is looked for on the web: with a browser that takes no words, and no search engine written, the row opens the field where one is written", search_web),
    ("search-downloads", "an app of F-Droid that is not here is found, and opens on its page", search_downloads),
    ("search-download-icon", "an app to download has in its row the icon that it has on F-Droid, and not its letter; the icons are in the APK as they are", search_download_icon),
    ("search-download-letter", "one that has no icon on F-Droid has the first letter of its name, in the shape of the icons", search_download_letter),
    ("search-download-icon-dense", "the icon on a screen with finer points, as a phone at its full resolution", search_download_icon_dense),
    # Before the contacts and the files are allowed: the rows that offer them make the page longer than the room for it.
    ("search-top", "what comes in later over the others is in sight under the field, with the keyboard there", search_top),
    # Apart, as all of it would take longer than a group is meant to: what Android is asked for, and what comes of it.
    group("search-allowed", OPENED),
    ("search-people", "somebody of the address book is found once Android was asked, from the results; a touch opens the card, another the phone", search_people),
    ("search-files", "a file is found once Android's page allowed it, where the search was left; it opens, and shows its folder", search_files),
    ("search-options", "the page that opens from the field turns a source off and on, and the results follow", search_options),
    ("search-taken-back", "Android takes back the files and the contacts while some are found: myGlass is there again, finds the rest, and offers to look there too", search_taken_back),
    ("search-most", "the search opens with the apps opened more, also when they are only two, and nothing else; the list pulled up has none over it", search_most),
    # The one thing for which myGlass uses the network. The first check has to be ok in every run; the others want Wikipedia to
    # answer the emulator, and are not seen where it doesn't.
    group("web", OPENED),
    ("web-quiet", "before a touch on the row of the results of the web, myGlass has sent and received nothing on the network", web_quiet),
    ("web-results", "a touch on that row: Wikipedia answers with a card, pages and suggestions, with their pictures", web_results),
    ("web-letter", "a letter more takes them away, and the row asks again without sending anything", web_letter),
    ("web-offline", "with airplane mode on, the block says that the phone can't reach the internet", web_offline),
    ("web-engine", "a search engine written by hand is saved, the row opens the browser on it with the words, and emptied it is no more", web_engine),
    group("focus", OPENED),
    ("focus-open", "the search opened with a touch, or two, or one as soon as the Home is back, or pulled down, has its field, the keyboard and the apps opened more; what is found has the apps over the rest", focus_open),
    ("focus-close", "Back, the Home button, a touch outside and a finger that pulls it down close it, and the Home is as it was; with something written the keyboard goes first", focus_close),
    ("focus-stays", "a touch that has missed something, a finger that thinks better of it, Go, the notifications pulled down and the menu of an app don't close it; two touches outside open nothing", focus_stays),
    ("focus-keyboards", "the keyboard that goes because another one was chosen doesn't close it", focus_keyboards),
    ("focus-list", "in the list pulled up the same words find the same, Back leaves the list, and so does Android's question", focus_list),
    ("focus-forgets", "the apps opened more are under the field as long as there are any: one taken off the phone goes at once, and all of them when they are forgotten on the page that says where to look", focus_forgets),
    ("focus-still", "the search open and still, with its caret that blinks: the Home is not worked out again, and no shader is made", focus_still),
    ("focus-scrolls", "what is found scrolls under a finger on a pane that stays as it is: that is not drawn again, nor the Home worked out", focus_scrolls),
    # Four minutes, which the group before has no room for.
    group("focus-seen", OPENED),
    ("focus-moves", "the button of the search becomes its field and the field its button, also under a finger: the Home is not worked out again, no shader is made, and only the glass that moves is drawn (pictures of the way there and back)", focus_moves),
    ("focus-early", "a finger that comes before the search is gone has the list if it goes up and the search with its keyboard if it goes down, twice in a row", focus_early),
    ("focus-closed", "with the search closed nothing of it is drawn: the phone turns in the hand, and at each frame the glass drawn is that of the Home", focus_closed),
    ("focus-unmoved", "with Android's movements taken away there is the button or the field, and nothing between the two", focus_unmoved),
    group("sources", OPENED, A_FRIEND),
    ("music-files", "a song is found by who made it, and opens in the player; what only sounds is among the files; with a song at the top Go on the keyboard opens nothing", music_files),
    ("chats", "the conversations that an app tells Android about are found under their own name, each of them once; a touch opens one, and so does Go. Who has written in an app like Telegram is there too, and nobody when that has a passcode", chats),
    ("sources-off", "a source turned off on the page that says where to look has its rows gone at once, and turned on again they are back", sources_off),
    ("chats-home", "a conversation of which its app gives only the address of a picture is on the Home, and in the menu of that app, without asking for it", chats_home),
    # The last one: it is about all that was typed before it.
    ("quiet-log", "nothing of what was typed, or found, is in what myGlass wrote in the log", quiet_log),
    # Apart, as with those before it there is no room for so many pictures.
    group("sources-seen", OPENED, A_FRIEND),
    ("sources-themes", "pictures of all that together, light, dark, on white panels and over a dark photo, there with letters twice as large too", sources_themes),
    # And the messages apart, as with the pictures before them it would take longer than a group is meant to: who has one of
    # them is in the address book, as sources-themes had put him there.
    group("messages-seen", OPENED, A_FRIEND, A_PERSON),
    ("messages-themes", "pictures of the text messages and of the notifications, in the same places", messages_themes),
    # With the text messages that are there from the one before: in their own group there is no room for it.
    ("limited", "where Android keeps myGlass from the messages the search says what can be done, and from there they can be allowed", messages_limited),
    group("house", OPENED),
    ("house-on", "the things of a house are offered once there is an app that has them, are there when that has let myGlass in, and are kept up to date while they are looked at", house_on),
    ("house-act", "a touch on the button of a lamp turns it on, a plug wants two, and what may open the house has none; two quick touches, a finger that scrolls and Go on the keyboard do nothing more", house_act),
    ("house-over", "of two quick touches the first sends a menu away, and the second does nothing to the lamp that was under it", house_over),
    ("house-hand", "a button that says something else while a finger is on it does what it said when the finger came down", house_hand),
    # The last one: it is about all that was typed and found before it.
    ("house-quiet", "nothing of the house is in what myGlass wrote in the log, nor in its files", house_quiet),
    # Apart, as all of it would take longer than a group is meant to.
    group("house-trust", OPENED, A_HOUSE),
    ("house-copy", "a copy made with the house on is put back: the house is off until somebody turns it on here", house_copy),
    # It begins with the things that were found a moment ago, and leaves the friend as it was.
    ("house-fails", "an app that never answers, dies, throws something or has far too much is said not to answer, or cut, and myGlass is there all the time", house_fails),
    ("house-trust-quiet", "nor is anything of the house there after an app that failed and a copy", house_quiet),
    # Apart, as all of it would take longer than a group is meant to.
    group("house-strangers", OPENED, A_HOUSE),
    ("house-refuses", "of an app that lets nobody in the page says so, and its switch turns the house off: nothing is allowed, and the app is not asked any more", house_refuses),
    # These two take the friend off the phone.
    ("house-strangers", "two apps of somebody else that say they have a house, one with the name of a known one, are never offered nor asked; and the friend answers to nobody but myGlass", house_strangers),
    ("house-real", "the Plancia that is published is known by its signature, and the page says what is with it", house_real),
    ("house-strangers-quiet", "nor after an app that lets nobody in and two that nobody trusts", house_quiet),
    group("house-seen", OPENED, A_HOUSE),
    ("house-themes", "pictures of the things of a house, light, dark, on white panels and over a dark photo, there with letters twice as large too", house_themes),
    # The board of a room and the people of a house, each on its own: they type much, and wait for the house.
    group("house-board", OPENED, A_HOUSE),
    # Here, where there is room: with it the group of the house took longer than a group is meant to.
    ("house-rooms", "a room is found by its name as a board, of its lights, its music and its other things, a player says what it plays, and who lives in the house is among the contacts, never a thing", house_rooms),
    ("house-board", "the board of a room: a tile turns a lamp on, the button of the lights turns all off with one command, a finger along their bar sets how bright once, up from it scrolls, one that Android takes away or that comes where the bar is out of sight does nothing, the music pauses and its bar stays with that player while the other plays, a lamp held has its own bar; and what that holds", house_board),
    ("house-board-quiet", "nor is anything of the house there after its board", house_quiet),
    group("house-people", OPENED, A_HOUSE),
    ("house-people", "somebody of the house is with its things while its list is not here, and then over the contacts, with where they are and an arrow that opens the map there; their contact says the kind of its number, Go opens it, and where the house does not tell, the row says so", house_people),
    ("house-before", "with a house as the sources were before rooms and people, as the Plancia that is published, the search is as it was: a row for each thing of a room, and nobody of the house", house_before),
    ("house-people-quiet", "nor is anything of the house there after its people, nor where one of them is", house_quiet),
    # The music apps that let somebody look for something in them: here the friend is one, and the only one.
    group("players", OPENED, A_PLAYER),
    ("player-off", "a music app that lets itself be searched is on the page of the search, off; while it is off nothing of it is under the results, and myGlass does not even connect to it", player_off),
    ("player-ask", "turned on there with a finger, its name is in the one row that sends the words, and it is asked nothing until that is touched; a touch asks it once, and its songs come under all the rest with its own cover, moving nothing; again, and in the same place; a letter more, and they go", player_ask),
    ("player-play", "a touch on a song has the app play it, from the APK of the release, and myGlass stays in front; one that does not play in four seconds opens the app while its row is in sight, and with the search closed nothing opens", player_play),
    ("player-copy", "a copy made with a music app on is put back: the app is off, the page says that it was on, and it is asked nothing until somebody turns it on there", player_copy),
    # The last one: it is about all that was typed and found before it.
    ("players-quiet", "nothing that was typed for the music apps, nor what they found, is in what myGlass wrote in the log, nor in its files", players_quiet),
    # Apart, as with the others it would take longer than a group is meant to.
    group("players-bad", OPENED, A_PLAYER_ON),
    ("player-bad", "a music app that answers with what nobody knows, never answers or lets nobody in is said not to let itself be searched, there and on the page, and its own search opens with the words; one that dies while its cover is read, or has one far too large, has its songs without it; myGlass is there all the time", player_bad),
    ("players-bad-quiet", "nor is anything of that in the log, nor in the files", players_quiet),
    group("players-seen", OPENED, A_PLAYER_ON),
    ("players-themes", "pictures of the row that sends the words to a music app, of what it found and of its card on the page, light, dark, on white panels and with letters twice as large", players_themes),
    group("phone", OPENED, A_GUEST),
    # The last one that changes something: from here on myGlass is the wallpaper, and Android takes the colours of the
    # phone from it. The widget that this group begins with is on the Home all the while.
    ("system-colours", "the wallpaper set from the card gives Android the theme's colours, the accent chosen and a photo's, and the card says what Android does with them", system_colours),
    # myGlass is still the wallpaper, and its process is killed once: the theme that is on after this is another.
    ("system-colours-restart", "killed and started again with another theme saved, the wallpaper gives Android that theme's colours, which begin with the same one when the phone reads them again", system_colours_restart),
    # It changes the colours of the phone once more, under the widget, and puts them back.
    ("host-relaunch", "the colours of the phone change, and the Home stays the one it was: on the same page, with the same widget of another app, drawn again", host_relaunch),
    # What people write, where the search looks only for who allows it.
    group("messages", OPENED, A_FRIEND),
    ("sms", "a text message is found by a word of it, once Android's question is answered; a touch opens its conversation, and Go on the keyboard does not", texts_found),
    ("notes", "a message that is in a notification is found, once myGlass is let in on Android's page, and opens where its app has it; what stands for others is no row", notices_found),
    ("messages-once", "a text message that has a notification too has one row, and is among the notifications when the text messages are off", message_once),
    ("notes-off", "with the notifications turned off Android does not bring them to myGlass, and they are not found; turned on again they are, with no question", notices_off),
    ("messages-gone", "a minute after the search was left for another app, nothing of what people wrote is in the memory of myGlass", messages_gone),
    ("messages-taken-back", "Android takes both back while they are on the screen: their rows go, those of the notifications come back by themselves when it lets myGlass in again, and then it finds the rest, and says what is not allowed any more", messages_taken_back),
    # After all that looks at the screen: if Android's own shade fell for it too, there would be nothing to see any more.
    ("notes-spoiled", "a notification that nobody else can read takes nothing down, and the others are found, also when myGlass starts with it there", notices_spoiled),
    # The last one: it is about all that was written and typed before it.
    ("messages-quiet", "nothing of what people wrote is in what myGlass wrote in the log, nor in its files", messages_quiet),
    # What plays: the widget that shows it, with the friend that plays.
    group("playing", OPENED, TO_PLAY),
    ("playing-asked", "the widget of what plays asks at once whether it may know that; with Non ora it says what is missing, and after a no on Android's page the question says what can be done", playing_asked),
    ("playing-allowed", "allowed there it has the song, who plays it and the cover, and Android brings myGlass no notification for that", playing_allowed),
    ("playing-keys", "its keys ask the app that plays, and it changes when the app does; beside them the app opens, and is not counted", playing_keys),
    ("playing-last", "with the app closed it says which one it was, and only a finger on its key has that go on", playing_last),
    ("playing-spoiled", "a song with no title, one of ten thousand letters, an enormous cover, an address in the place of one and what can't be read take nothing down", playing_spoiled),
    ("playing-still", "a song that says all the time where it is has nothing drawn again, and away from the Home nothing is followed", playing_still),
    ("playing-measures", "while it plays, and the list of the apps moves, the Home is not worked out again and no shader is made", measures),
    ("playing-keeps", "one cover is kept, no larger than it is shown", playing_keeps),
    # The last one: it is about all that has played before it.
    ("playing-quiet", "nothing of what has played is in what myGlass wrote in the log, nor in its files", playing_quiet),
    # The dots of the notifications on the icons, with the friend that writes what they count; and their pictures apart.
    group("dots", OPENED, A_FRIEND),
    ("dots-choice", "the choice of the dots under the names of the apps asks Android as the search does, says when it does not allow it, and when Android has its own dots off", dots_choice),
    ("dots-counted", "the friend has its dot on the Home, in the dock, on its folders and on its conversation, which counts only its own; a screen reader is told how many; what has no words, stays or is in a channel without dots is not counted; more than 99 are 99+; with only the dots on nothing written is in the memory", dots_counted),
    ("dots-listed", "in the list of the apps, among the collections and from A to Z the friend says how many it has", dots_listed),
    ("dots-drawn", "notifications that come and go while the Home is measured draw an icon again, and work out again neither the Home nor its tiles", dots_drawn),
    ("dots-spoiled", "a notification that nobody else can read takes nothing down, and the dots are there", dots_spoiled),
    ("dots-taken-back", "Android takes the notifications back: the dots go, and the choice says that Android does not allow it; given again, they come back by themselves", dots_taken_back),
    ("dots-off", "turned off, no icon has a dot and Android does not bring the notifications any more; as a dot alone, a screen reader is still told how many", dots_off),
    group("dots-seen", OPENED, A_FRIEND),
    ("dots-themes", "pictures of the dots on the Home, in the dock, on folders and on a conversation, light, dark, on white panels and Monokai, of colour and of glass, in every shape, and with more than 99; held over its menu, and with the Home being changed, which keeps them", dots_themes),
    group("dots-space", OPENED, A_SPACE, A_FRIEND),
    ("dots-space", "the friend in the private space says in its glass how many it has there, and nothing else says any; locked, nothing says one, in the list or on the Home, and open again nothing stayed of what Android took away", dots_space),
    # The events of the calendar, which the search reads only for who allows it: a new phone does not.
    group("events", OPENED, A_MAP),
    ("events-unasked", "on a new phone the events are off: nothing of the calendar is found, Android asks nothing, and myGlass does not read it, not even when it starts; for the words of a day they are offered first", events_unasked),
    ("events-asked", "turned on from the page, Android asks: after a no the page says so, nothing is read, and nothing is asked again until the row of the results is touched; after a yes the events of tomorrow are under its name", events_asked),
    ("events-card", "the first event found is a card, with its day, its hours and its place, and the one that is over a row under Mostra altri", events_card),
    ("events-map", "the arrow beside the place of the card opens the map of the phone there", events_map),
    ("events-open", "a touch opens one that repeats in the calendar of the phone, on the day that its card says; Go opens the first that was found", events_open),
    ("events-change", "an event that changes in the calendar while it is found changes on the screen, with nothing typed", events_change),
    ("events-off", "turned off with the calendar still allowed, nothing is found, and the calendar is not read when myGlass starts, nor while somebody types, nor when it changes", events_off),
    # The last one: it is about all that was typed and found before it.
    ("events-quiet", "nothing of the events is in what myGlass wrote in the log, nor in its files", events_quiet),
    group("events-more", OPENED, AN_AGENDA),
    ("events-many", "with more than 2,000 times of events the apps are found for their letters, and the log says how long the calendar took", events_many),
    ("events-long", "an event of 10,000 letters is a card like the others, and one with no title says so; myGlass is the same all the time", events_long),
    ("events-taken-back", "Android takes the calendar back while events are found: myGlass is there again, finds the rest, offers to look there, and says that it is not allowed; allowed again, it finds them", events_taken_back),
    ("events-more-quiet", "nor is anything of the events there after thousands of them, a long one, and the calendar taken back", events_quiet),
    group("events-seen", OPENED, A_MAP, AN_AGENDA),
    ("events-themes", "pictures of the card and the rows of the events, light, dark, on white panels, in Monokai and over a dark photo, there with letters twice as large too", events_themes),
    # The widget of the events: asked for when it is put on the Home, as a new phone does; then with the calendar allowed.
    group("agenda", OPENED, MY_EVENTS, A_CALENDAR),
    ("agenda-asked", "the widget of the events asks at once whether it may read the calendar; with Non ora it says what is missing, nothing is read, and a touch asks again", agenda_asked),
    ("agenda-no", "Continua brings Android's question; after a no the widget says what is missing, and nothing asks again by itself, not even when myGlass starts again", agenda_no),
    ("agenda-yes", "after a yes it has the event that is going on, until when, and tomorrow's under its name; the search looks among the events too", agenda_yes),
    ("agenda-taps", "a touch on an event opens it in the calendar, beside the events the calendar opens, and neither is counted", agenda_taps),
    ("agenda-measures", "while it shows the events, and the list of the apps moves, the Home is not worked out again and no shader is made", measures),
    # The last one: it is about all that was shown before it.
    ("agenda-quiet", "nothing of the events is in what myGlass wrote in the log, nor in its files", agenda_quiet),
    group("agenda-more", OPENED, MY_EVENTS, AGENDA_ON),
    ("agenda-changes", "an event that begins, ends and changes is on the widget at that moment, with nothing touched, and in a minute with nothing changing the calendar is not read", agenda_changes),
    ("agenda-still", "while nothing changes nothing is drawn again, and with another app in front myGlass doesn't listen to the calendar", agenda_still),
    ("agenda-spoiled", "an event with no title, one of 10,000 letters and two hundred times in the week take nothing down", agenda_spoiled),
    ("agenda-taken-back", "Android takes the calendar back: myGlass starts again with the Home as it was, the widget says what is missing, and nothing asks", agenda_taken_back),
    ("agenda-more-quiet", "nor is anything of the events there after one that began and ended, a long one, a thousand and the calendar taken back", agenda_quiet),
    # What the apps ask to have on the Home, in three groups: in one they would take longer than a group is meant to.
    group("pins", OPENED),
    ("pin-asked", "an app asks for a place on the Home, and a panel comes up over it; Annulla, Back, a touch outside and the Home button leave nothing", pin_asked),
    ("pin-added", "with Aggiungi it is on the Home, which shows where when it is back, and Android counts it; a touch opens it", pin_added),
    ("pin-places", "it makes a folder with an app and goes in the dock, as an app does, and opens from there", pin_places),
    ("pin-stays", "it is there, drawn as it was, after a force-stop and after installing the APK over itself", pin_stays),
    ("pin-found", "the search finds it by its name, and opens it", pin_found),
    # The two that follow are what the measure of the Home and its lock do to them. This one keeps nothing of the checks above.
    ("pin-measure", "asked for on a Home of six columns that opens on a full second page, it is on the page after it, and in the drawing of the Home; sixth in a dock of six, and in a folder there", pin_measure),
    # The last one: from here on myGlass is the wallpaper of the phone.
    ("pin-memory", "the wallpaper of the panel goes with it, and the pictures of the actions of a menu once another app is in front", pin_memory),
    group("pins-actions", OPENED),
    ("pin-action", "an action of an app, held in its menu, is carried to the Home, and opens from there", pin_action),
    ("pin-removed", "Android is told all that the Home holds: one that came with a copy is pinned, one of no app leaves, one taken away is not counted", pin_removed),
    ("pin-off", "the icon of one that is off is pale, and has its colours as soon as it is on again, with myGlass running", pin_off),
    ("pin-app-gone", "taken away from its menu it is not Android's any more; and that of an app that goes leaves the Home by itself", pin_app_gone),
    # Before the copy, which then has a Home of another measure in it, and gives that back with them.
    ("pin-grid", "five columns chosen in the card of the grid move nothing of theirs, and Android counts the same; for the copy that follows to take along", pin_grid),
    ("pin-copy", "everything in a file, put back where Android has none of them: an action of an app is back and pinned, one that only its app can make leaves no hole, and the page says how many did not come", pin_copy),
    ("pin-spared", "those whose tiles can't be read when myGlass starts are not forgotten: Android still counts them, myGlass keeps them aside, and a copy puts back also the one that only its app can make", pin_spared),
    ("pin-locked", "on a locked Home what an app asks for is added with a yes, and nothing else changes; an action held in its menu is not carried, and a touch starts it", pin_locked),
    group("pins-seen", OPENED),
    ("pin-themes", "pictures of the Home with them, of the menu and of the panel, light, dark, on white panels, Monokai and of glass; of the other shapes, of a long name, and of the panel with large letters and on its side", pin_themes),
    # Here because there is room for it, with what the one above leaves on the Home: somebody of the address book and an action.
    ("edit-undo", "taken away while the Home is changed, a widget of another app, a shortcut and an app come back with a touch, and Android has them still, also after the screen was off; so does the Home without a widget that was added; left without them, Android has them no more", edit_undo),
    group("folders", OPENED),
    ("folder-born", "an app let go over the middle of another makes a folder with it, in its place and with a name", folder_born),
    ("folder-open", "a touch opens it, Back, the Home button and a touch outside close it, and an app in it opens", folder_open),
    ("folder-fill", "an app let go over it goes into it, after the others", folder_fill),
    ("folder-name", "its name is written where it is read, kept also when the screen goes off meanwhile, and is there after a force-stop", folder_name),
    ("folder-dock", "a folder is made in the dock too, and opens there", folder_dock),
    ("folder-out", "an app is carried out of it to the Home, and taken out from its menu; left with one app, it is that app", folder_out),
    ("folder-menu", "its menu splits it up, going where its apps go, and asks before it takes it away with all that is in it", folder_menu),
    ("folder-large", "a large one opens its apps with a touch, and itself from its last place; its menu makes it small, and large again", folder_large),
    ("folder-mirrored", "in a language that is written from the right a folder is where it was put down, and opens there", folder_mirrored),
    # All in one group they would take longer than a group is meant to.
    group("folders-seen", OPENED),
    ("folder-moves", "it opens and closes over a Home that is not worked out again for it; and pictures of it on its way", folder_moves),
    ("folder-themes", "pictures of folders closed, open and about to be made, light, dark, on white panels and of glass", folder_themes),
    # Here because there is room for it.
    ("menu-seen", "pictures of the menu of an app, on the page, in the dock and in a folder, and of a widget, also over a dark photo and with icons of glass: what it is of is lifted over the slab, or stays as it was in a hole of it", menu_seen),
    group("resize", OPENED),
    # Before the others, which have a Home of their own: this begins from that of a new phone, and leaves it as it was.
    ("edit-minus", "a touch a little beside the button of a tile takes it away, one that goes on from there carries it, and in the densest Home each thing can still be taken", edit_minus),
    ("resize-left", "a finger takes the left side of a widget a cell in, from where without the frame it would be Back; so it stays after a force-stop", resize_left),
    ("resize-arc", "a finger takes a widget by the arc in its corner to another column, and what is beside it makes room on the same page; so it stays after a force-stop", resize_arc),
    ("resize-leave", "Back, a touch beside it, also near the button of another widget, another page and the Home button take the frame away, and do nothing else", resize_leave),
    ("resize-cancel", "Android takes the touch away while a finger holds a corner, or Back or the Home button is pushed: all is as it was", resize_cancel),
    ("resize-keys", "the arrows of a keyboard give the widget in the frame a cell more or less, and never less than one", resize_keys),
    ("resize-locked", "on a locked Home the menu of a widget has nothing about its size", resize_locked),
    ("resize-moves", "a finger goes about with a corner over a Home that is worked out again only for another cell", resize_moves),
    # With the ones above it would take longer than a group is meant to.
    group("resize-seen", OPENED, A_GUEST),
    ("resize-seen", "pictures of the arcs and of the frame around a wide widget, a small one and one of another app, light, dark, on white panels, over a light photo and a dark one", resize_seen),
    ("edit-seen", "pictures of the Home being changed, under four themes, over a dark photo, with letters twice as large on a wide screen and on a narrow one, and full of icons", edit_seen),
    # What happens to who has myGlass already. The version it begins from changes by itself at every Release.
    group("space", OPENED, A_SPACE),
    ("space-list", "the private space is a glass at the end of the list of the apps, open with its clock and Blocca, and the clock opens in the space; from Android 16 its button opens its page in Settings", space_list),
    ("space-menu", "held on its glass, its clock has a menu with no Aggiungi alla Home, and is lifted over the slab as it is there, flat and with no badge", space_menu),
    ("space-lock", "Blocca locks it: Android has it quiet, its clock leaves the list, and Sblocca is in its place", space_lock),
    ("space-unlock", "Sblocca opens it, on a phone with no lock at once, and its clock is back", space_unlock),
    ("space-collections", "with the list in collections it is after them, open with its clock, which comes in sight by itself when it is opened, and at the end of the list from A to Z", space_collections),
    ("space-search", "the search finds its clock only while it is open, and its whole name a row that opens it", space_search),
    ("space-hidden", "from Android 16, hidden by Android while locked it is not in the list, and the search opens it", space_hidden),
    ("space-kept", "nothing of it in opened.json, settings.json, search.json, the copy of everything or the log", space_kept),
    # With the ones above it would take longer than a group is meant to; and if ever its PIN stayed, no other check would find it.
    group("space-pin", OPENED, A_SPACE),
    ("space-pin", "on a phone with a lock, after Sblocca and the PIN the list is open where it was, at its end, with the space open in sight; who goes Home instead has the Home", space_pin),
    group("collections", OPENED),
    ("collections-off", "on a new phone Raccolte is not chosen, in Elenco delle app, and the list is as it was", collections_off),
    ("collections-on", "turned on it is saved, and the list is in collections: the most used first, the calls and the tools with their apps, each named", collections_on),
    ("collection-new", "an app that somebody puts on the phone is in Nuove, which is not there with myGlass alone, and myGlass is not in it", collection_new),
    ("collection-open", "held between its apps a collection opens over the list, its apps open from there, and the way back and a touch outside close it", collection_open),
    ("collection-menu", "an app held on a collection, and one in a collection that is open, have the menu of the list, and are lifted from where they are, as large as they are", collection_menu),
    ("collection-over", "with one open who has the screen read finds only that, and a finger that goes down on it or beside it takes nothing away", collection_over),
    ("collection-closes", "one that closes leaves the touches to the list under it at once", collection_closes),
    ("a-to-z", "the field brings the apps from A to Z under their letters; scrolled, the keyboard goes and they stay; the way back brings the collections", a_to_z),
    ("a-to-z-letters", "a finger on the letters at the edge goes to the last ones and back to the first", a_to_z_letters),
    ("a-to-z-web", "the list from A to Z has not the row that asks the web: it comes with words in the field, and goes with them", a_to_z_web),
    ("collection-twice", "two quick touches on the small icons of a collection open it, and two beside it close it: the second opens no app", collection_twice),
    ("collections-again", "turned off again with Griglia, the list is the one of all the apps", collections_again),
    group("published", FROM_PUBLISHED),
    ("published-home", "this version put over the published one opens on the same Home, with nothing of the first time", published_home),
    ("published-settings", "all that the published version had saved is there with the same values once this one has written it again", published_settings),
    ("published-wallpaper", "the wallpaper is still myGlass's, and the palette of the phone is built from the same colour", published_wallpaper),
    ("published-new", "the page of the widgets opens there, on those of the other apps", published_new),
    # The same on a phone with a dark photo and all the rest as it was the first day: there what is seen changes the most.
    group("published-photo", OVER_A_PHOTO),
    ("photo-home", "with a dark photo behind the light theme it opens on the same Home, over the same photo, and nothing on it is a light sheet", lambda: published_home(no_light_sheet)),
    ("photo-settings", "there too all that the published version had saved is there with the same values", published_settings),
    ("photo-used", "the list of the apps, the search, the menus, a folder, the Home while it is changed and Aspetto open there one after the other, and the gesture of Back leaves each", photo_used),
    # From here on, only when they are named: see BY_NAME.
    group("apps", OPENED, REAL_APPS),
    ("apps-looks", "pictures of the Home with real apps, their folder and the list of them, under seven looks: in each icon something is seen", real_looks),
    ("apps-search", "the search finds the real apps by name, by what they are for and by their actions", real_search),
    ("apps-measures", "while the list with all of them moves, the Home under it is not worked out again and no shader is made", measures),
    group("apps-menus", OPENED, REAL_APPS),
    ("apps-menus", "the menus of the real apps have their actions; pictures of each", real_menus),
    ("apps-actions", "their actions are carried to the Home; pictures of them there, under the same looks", real_actions),
    group("apps-widgets", OPENED, REAL_APPS, REAL_THINGS),
    ("apps-widgets", "the widgets of the real apps of the first two pages are put on the Home, through their settings; pictures of them on three grounds", lambda: real_widgets(REAL_FRONT)),
    ("apps-lists", "a list inside one of them scrolls, and the list of the apps stays closed", real_list),
    group("apps-widgets-more", OPENED, REAL_APPS, REAL_THINGS_MORE),
    ("apps-widgets-more", "the widgets of the real apps of the last two pages are put on the Home, through their settings; pictures of them on three grounds", lambda: real_widgets(REAL_BACK)),
    ("apps-lists-more", "a list inside one of them scrolls, and the list of the apps stays closed", real_list),
    group("apps-glass", OPENED, REAL_APPS, REAL_THINGS_PANED, REAL_PUT_PANED),
    ("apps-glass", "the agenda, with its header in white on nothing, has a pane by itself on a light wallpaper; and the menus speak of one only where it is of use", real_glass),
    group("apps-sizes", OPENED, REAL_APPS, REAL_THINGS, REAL_PUT),
    ("apps-sizes", "a finger makes each of the widgets of the real apps of the first two pages smaller, as far as it says it can be, and larger; pictures after", real_sizes),
    group("apps-sizes-more", OPENED, REAL_APPS, REAL_THINGS_MORE, REAL_PUT_MORE),
    ("apps-sizes-more", "a finger makes each of the widgets of the real apps of the last two pages smaller, as far as it says it can be, and larger; pictures after", real_sizes),
    group("apps-offers", OPENED, REAL_APPS),
    ("apps-offers", "pictures of the page of the widgets with all that they offer", real_offers),
    ("apps-asks", "one of them asks for its widget on the Home, another for a shortcut", real_asks),
    group("apps-work", OPENED, REAL_APPS),
    ("apps-work", "pictures of the real apps of a profile for the work beside the same apps, on the Home, in a folder, in the dock, in the list and in the search, under four looks: in their own colours each has the sign of the profile at its corner, and a screen reader says it", real_work),
    group("browser", OPENED, A_BROWSER),
    ("browser-site", "a site that a real browser adds to the Home is there with its title, its icon and the mark of the browser, and a touch opens the browser on it", browser_site),
    ("browser-app", "a web app is there with its short name, and a touch opens it with the screen for itself", browser_app),
    ("browser-again", "both once more, with other names: they are there after a force-stop, drawn as they were, and the search finds them", browser_again),
    ("browser-words", "made the browser of the phone, a real browser takes the words of the row of the web for its own search engine", browser_words),
    # The same weights as memory-long, with the list in collections: memory.txt has its lines after those of the others.
    group("memory-collections", OPENED, COLLECTED),
    ("collections-use", "with the list in collections, five minutes of use leave on the graphics card no more than without", memory_use),
    ("collections-away", "and with another app in front myGlass holds no more than without", memory_away),
]
# So does the one of the profile for the work, which has the real apps too.
BY_NAME += ("apps-work",)


def prepare(apk=None):
    """The emulator ready to be touched, with myGlass newly installed: this version, or that of another [apk]."""
    adb("root")
    time.sleep(3)
    adb("wait-for-device")
    settle(180)
    cutout()
    for line in (
        # Enough for all that happens here: what it says about the first start is needed at the end.
        "logcat -G 16M",
        "settings put global window_animation_scale 0",
        "locksettings set-disabled true",
        "cmd overlay enable-exclusive --category com.android.internal.systemui.navbar.gestural",
    ):
        adb("shell", line)
    first_time(apk)
    for line in ("input keyevent KEYCODE_WAKEUP", "wm dismiss-keyguard"):
        adb("shell", line)
    settle(60)
    if "DEBUGGABLE" in adb("shell", "dumpsys", "package", APP):
        raise Wrong("it is debuggable: this is not the release")
    return version()


def health(file="crash.txt"):
    """None, or how myGlass ended since the last time, with all of it in [file]: then it is started again, for a fair
    start of the next step."""
    said = adb("shell", f"echo pid $(pidof {APP}); logcat -d -b crash; logcat -d -b events -s am_anr")
    first, _, log = said.partition("\n")
    if not first.startswith("pid"):
        raise Gone
    now, lines, why = first[3:].strip(), log.splitlines(), None
    for at, line in enumerate(lines):
        if f"Process: {APP}," in line or f">>> {APP} <<<" in line:
            why = "crash: " + " | ".join(re.sub(r"^.*?(AndroidRuntime|DEBUG) *: +", "", one).strip() for one in lines[at + 1:at + 4])
            break
    hung = re.search(rf"am_anr *: \[\d+,{pid},{re.escape(APP)},(.*)", log) if pid else None
    if not why and hung:
        why = f"it stopped responding: {hung[1][:200]}"
        (OUT / "anr.txt").write_text(adb("shell", "head -c 200000 $(ls -t /data/anr/anr_* | head -n 1)"))
    if not why and pid and now != pid:
        why = f"the process went from {pid} to {now or 'none'}, with nothing in the crash log: see log.txt"
    if why:
        with (OUT / file).open("a") as out:
            out.write(log)
        adb("shell", "logcat", "-b", "crash", "-c")
        try:
            restart()
        except Wrong as wrong:
            why += f"; then {wrong}"
    return why


def keep_log(name, more=""):
    """What Android wrote about myGlass since it started, and the lines with [more]. Chosen on the phone: all of it
    would take minutes to come here."""
    # The last line is ours: when the grep of the emulator crashes, what comes ends long before that line, or is
    # nothing at all, and it is asked again. It crashes where a line has a byte that is not ASCII and the pattern a
    # set of letters, like [EF], to try on it: the C library of Android 15 reads the byte as a negative number, and
    # looks it up far beyond the table of the set (regexec, in mstep: crash-others.txt had it, with the byte in its
    # registers). It does so for every set of the pattern, wherever it is: hence none, also in [more].
    # HWUI is the tag of what draws for an app, and with Android 15 of what Skia says through it when it can't do
    # something: a picture that it can't read was seen so, among the lines of myGlass and with none of the other words
    # in it, and a shader that the graphics card refuses should be too. Not its I: the frames that came late, some two
    # hundred in a group of checks.
    end = f"{name} ends here, {time.monotonic():.0f}"
    wanted = rf"{re.escape(APP)}| E AndroidRuntime| F AndroidRuntime| myGlass *:| D HWUI *:| W HWUI *:| E HWUI *:|RuntimeShader| am_anr *:|{end}{more}"
    adb("shell", f"log -t preview '{end}'")
    log = ""
    for _ in range(4):
        now = adb("shell", f"logcat -d -b main,system,events,crash | grep -E '{wanted}' | grep -v AppsFilter")
        if end in now:
            log = now
            break
        log = max(log, now, key=len)
    else:
        # Four times without the end: then all of it comes here, however long it takes, and is chosen here.
        try:
            whole = subprocess.run(["adb", "exec-out", "logcat -d -b main,system,events,crash"], capture_output=True, timeout=300)
            chosen = (line for line in whole.stdout.decode("utf-8", "replace").splitlines(True) if re.search(wanted, line) and "AppsFilter" not in line)
            log = max(log, "".join(chosen), key=len)
        except subprocess.TimeoutExpired:
            print(f"{name}: the log did not come whole: it is the longest of four that end too soon", flush=True)
    (OUT / name).write_text(log)


def keep_logs():
    (OUT / "crash.txt").touch()
    keep_log("log.txt")
    # What crashed and is not myGlass, an app or a tool of the emulator: it may be why a step was not seen.
    (OUT / "crash-others.txt").write_text(adb("shell", "logcat", "-d", "-b", "crash"))
    (OUT / "settings.json").write_text(adb("shell", "cat", SETTINGS))


def grouped():
    """The groups, in the order of STEPS: {name: (what gets it ready, its checks)}. The install is the first check of
    the first group; for the others it is the first thing that gets them ready, but where the published version is."""
    found = {}
    for step in STEPS:
        if len(step) == 2:
            found[step[0]] = list(step[1]), []
        else:
            found[next(reversed(found))][1].append(step)
    for at, (ready, checks) in enumerate(found.values()):
        if not at:
            checks.insert(0, ("install", "the release is as .github/apk_guard.txt says, and installs", prepare))
        elif FROM_PUBLISHED not in ready and OVER_A_PHOTO not in ready:
            ready.insert(0, ("the release installs", prepare))
    return found


def twice():
    """The names that this script gives to two things. Two branches that add the same one join without a conflict, and the
    thing further down is there for both: the check that means the other one breaks, in a group that nobody may have run.
    And a picture that has the name of a check: the one taken at the end of every check goes over it."""
    given, script = [], ast.parse(Path(__file__).read_text())
    for part in script.body:
        if isinstance(part, (ast.FunctionDef, ast.ClassDef)):
            given.append(part.name)
        elif isinstance(part, ast.Assign):
            given += [name.id for target in part.targets for name in ast.walk(target) if isinstance(name, ast.Name)]
    checks = {name for _, steps in grouped().values() for name, _, _ in steps}
    taken = {call.args[0].value for call in ast.walk(script) if isinstance(call, ast.Call) and getattr(call.func, "id", None) in ("picture", "snap")
             and call.args and isinstance(call.args[0], ast.Constant)}
    return sorted({name for name in given if given.count(name) > 1} | checks & taken)


def asked(names):
    """For the workflow, which gives an emulator to each: the groups with these names, or all of them but those that run only
    when they are named."""
    if twice():
        print(f"::error title=preview-release.py::The script gives one name to two things, or to a picture and a check: {', '.join(twice())}", file=sys.stderr)
        sys.exit(1)
    known = list(grouped())
    lost_names = [name for name in BY_NAME if name not in known]
    if lost_names:
        print(f"::error title=preview-release.py::BY_NAME has groups that are not in STEPS: {', '.join(lost_names)}", file=sys.stderr)
        sys.exit(1)
    unknown = [name for name in names if name not in known]
    if unknown:
        # Not where the names are written: the workflow keeps that.
        print(f"::error title=only::No group of checks is called {' or '.join(unknown)}. The groups: {' '.join(known)}", file=sys.stderr)
        sys.exit(1)
    print(json.dumps([name for name in known if name in names or not names and name not in BY_NAME]))


# What every group leaves under the same name: in the results these stay in the folder of their group.
APART = "checks.txt", "crash.txt", "timings.txt", "log.txt", "crash-others.txt", "settings.json", "appwidget.txt", "anr.txt"
# What more than one group adds lines to: in the results it is one file, with the lines of each group after those of the
# groups before it.
JOINED = ("memory.txt",)


def together(out, names):
    """Makes one of the results of these groups, each as its emulator left them, in a folder of its name under [out].
    The verdicts, in the order of STEPS, with a line for each check that a group did not get to; what crashed, which is
    nothing if nothing did, and every group got to its end to say so; the times; and beside them the pictures and what
    else has the name of its check. True if every check has a verdict of its group, and none is FAIL."""
    out, lines, crashes, times, whole = Path(out), [], "", [], True
    for name, (ready, checks) in grouped().items():
        if name not in names:
            continue
        folder = out / name
        said = (folder / "checks.txt").read_text().splitlines() if (folder / "checks.txt").exists() else []
        has = {line[10:].partition(":")[0] for line in said}
        why = "The group did not get to it" if said else f"The emulator of the group {name} left no verdict"
        missing = [f"{'not seen':<10}{check}: {what}. {why}" for check, what, _ in checks if check not in has]
        lines += said + missing
        whole = whole and not missing
        crash = (folder / "crash.txt").read_text() if (folder / "crash.txt").exists() else "No crash log: the group did not get to its end\n"
        crashes += f"--- {name} ---\n{crash}" if crash.strip() else ""
        if (folder / "timings.txt").exists():
            times.append((folder / "timings.txt").read_text())
        for file in sorted(folder.iterdir()) if folder.is_dir() else []:
            if not file.is_file() or file.name in APART:
                continue
            if not (out / file.name).exists():
                file.rename(out / file.name)
            elif file.name in JOINED:
                with (out / file.name).open("a") as joined:
                    joined.write(file.read_text())
                file.unlink()
    if not lines:
        return False
    (out / "checks.txt").write_text("".join(line + "\n" for line in lines))
    (out / "timings.txt").write_text("\n".join(times))
    (out / "crash.txt").write_text(crashes)
    verdicts = [line[:10].strip() for line in lines]
    print("".join(line + "\n" for line in lines) + "\n" + "\n".join(times))
    print(f"{verdicts.count('ok')} ok, {verdicts.count('FAIL')} FAIL, {verdicts.count('not seen')} not seen", flush=True)
    return whole and "FAIL" not in verdicts


def main():
    # Before any check, and also when the workflow asks for the groups: it has not built anything yet.
    apk_guard.prove()
    if sys.argv[1:2] == ["groups"]:
        return asked(" ".join(sys.argv[2:]).split())
    if sys.argv[1:2] == ["together"] and len(sys.argv) > 2:
        sys.exit(0 if together(sys.argv[2], " ".join(sys.argv[3:]).split()) else 1)
    groups = grouped()
    group = sys.argv[1] if len(sys.argv) == 2 else ""
    if group not in groups:
        sys.exit(f"Which group of checks? One of: {' '.join(groups)}")
    ready, checks = groups[group]
    OUT.mkdir(exist_ok=True)
    begun = time.monotonic()
    verdicts = []

    def tell(verdict, name, what, why=""):
        verdicts.append(verdict)
        line = f"{verdict:<10}{name}: {what}" + (f". {why}" if why else "")
        print(f"[{time.monotonic() - begun:4.0f} s] {line}", flush=True)
        with (OUT / "checks.txt").open("a") as file:
            file.write(line + "\n")
        if verdict != "ok":
            # Read without downloading the log.
            print(f"::{'error' if verdict == 'FAIL' else 'warning'} title={name}::{line}".replace("%", "%25"), flush=True)

    def took(seconds, what):
        with (OUT / "timings.txt").open("a") as file:
            file.write(f"{seconds:7.0f} s  {what}\n" if seconds is not None else f"{what}\n")

    took(None, group)
    # When the job began, if the workflow says so: what the emulator took to be there is not this script's time.
    if os.environ.get("BEGUN", "").isdigit():
        took(time.time() - int(os.environ["BEGUN"]), "before this script: the emulator made and started")
    # What gets the group ready is not a check: it is told only when it goes wrong, under the name of the group, so that
    # checks.txt has one line for each check whichever groups ran.
    steps = [(group, f"before its checks, {what}", run, False) for what, run in ready] + [(*check, True) for check in checks]
    over = ""
    for name, what, run, check in steps:
        if not over and time.monotonic() - begun > LIMIT:
            over = f"There was no time left: {LIMIT / 60} minutes for a group"
        if over:
            if check:
                tell("not seen", name, what, over)
            continue
        verdict, why, since = "ok", "", time.monotonic()
        try:
            try:
                why = run() or ""
            except NoStart as error:
                verdict, why, over = "not seen", str(error), str(error)
            except Unseen as error:
                verdict, why = "not seen", str(error)
            except Wrong as error:
                verdict, why = "FAIL", str(error)
            except (Gone, subprocess.TimeoutExpired):
                raise
            except Exception as error:
                traceback.print_exc()
                verdict, why = "FAIL", f"This script broke: {type(error).__name__}: {error}"
            if check and run is not prepare:
                picture(name)
            elif not check and verdict != "ok":
                picture(f"{group}-not-ready")
            if name == "first-run":
                # Every activity that starts, ends or is made again, and what Android makes them again for.
                keep_log("log-first-run.txt", r"| I wm_| I am_proc| I am_anr| I am_kill|config_changed|OverlayManager|ThemeOverlay")
            ended = health()
            if ended:
                verdict, why = "FAIL", ended
        except (Gone, subprocess.TimeoutExpired):
            verdict, why = "FAIL", "The emulator does not answer any more"
            over = why
        if run is prepare and verdict != "ok":
            over = over or "There is no app to try"
        if check or verdict != "ok":
            tell(verdict, name, what, why)
        took(time.monotonic() - since, name if check else what)
    since = time.monotonic()
    try:
        keep_logs()
    except subprocess.TimeoutExpired:
        pass
    took(time.monotonic() - since, "the logs, at the end")
    whole = time.monotonic() - begun
    took(whole, f"all of {group}: {LIMIT - whole:.0f} s before the {LIMIT} s after which no other check starts"
         + (f", and more than the {ROOM} s that a group is meant to take" if whole > ROOM else ""))
    if whole > ROOM:
        print(f"::warning title={group}::The group took {whole / 60:.0f} minutes, and it is meant to take {ROOM // 60} at most: "
              "its next check is for a group more (see .claude/note/prove.md)", flush=True)
    print(f"{verdicts.count('ok')} ok, {verdicts.count('FAIL')} FAIL, {verdicts.count('not seen')} not seen", flush=True)
    sys.exit(1 if "FAIL" in verdicts else 0)


if __name__ == "__main__":
    main()
