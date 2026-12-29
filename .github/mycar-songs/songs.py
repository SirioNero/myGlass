#!/usr/bin/env python3
"""The songs of myCar in the search of myGlass, in the emulator, as the user would find them: the release of myGlass and the
release of myCar, signed by the same key; the card «Ho trovato myCar» and its yes; Spotify's row, a touch, the songs with their
titles, who sings them and their covers, and after how long, cold and warm; «Mostra altri»; «Tutti i risultati in Spotify»; a
song that opens; YouTube among the videos; no network; myCar closed, and killed while it searches; the switch of the page off
and on again; the search kept and found again; and nothing of the words in the log, or in the files of the two apps. First
with myCar in Italian, as on the user's phone, from before it is ever opened, then in the phone's language, English, as in
the runs before: the same Italian and English words in both, and Spotify's page as a web engine of the phone gets it in each
language, by the shape of its links only (the browser of the test, browser.Look).

    songs.py <checkout of myGlass> <folder with myGlass.apk, mycar.apk, browser.apk> <folder for the results>

It touches myGlass with the helpers of myGlass's own Preview, of the same commit (.github/preview-release.py there): the same
words, the same ways. The services' real pages are asked as a person would, a few times: never twice for a table. What was seen
is in songs.txt, a line for each step (ok, FAIL, not seen), with its times; the pictures are beside it, by the step's number.
"""
import importlib.util
import io
import json
import os
import re
import subprocess
import sys
import tarfile
import time
import traceback
from pathlib import Path

GLASS, APKS, OUT = (Path(arg).resolve() for arg in sys.argv[1:4])
OUT.mkdir(parents=True, exist_ok=True)
os.environ["APK"] = str(APKS / "myGlass.apk")
os.chdir(GLASS)
sys.path.insert(0, str(GLASS / ".github"))
spec = importlib.util.spec_from_file_location("preview_release", GLASS / ".github" / "preview-release.py")
pr = importlib.util.module_from_spec(spec)
sys.modules["preview_release"] = pr
spec.loader.exec_module(pr)
pr.OUT = OUT
import ui  # noqa: E402  (from myGlass's .github, as the line above put it on the path)
from ui import adb  # noqa: E402

Wrong, Unseen = pr.Wrong, pr.Unseen
APP, CAR, BROWSER = pr.APP, "io.github.sirionero.mycar", "org.example.browser"
CAR_PREFS = f"/data/user/0/{CAR}/shared_prefs/mycar_settings.xml"
# What the user turned on in myCar > Music: Spotify, which answers, and Deezer, which only has a page of results. Cinema has its
# sites of every new myCar: YouTube, which answers, RaiPlay and Twitch, which don't.
CAR_SETTINGS = """<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <string name="web_music_on">spotify,deezer</string>
    <string name="web_music_added">deezer</string>
</map>
"""
SERVICES = "Spotify", "Deezer", "YouTube", "RaiPlay", "Twitch"
# What is typed: the words of the coordinator, then others for a search with myCar awake.
WORDS, AGAIN = "bohemian rhapsody", "dancing queen"
# The tries of myCar in each language, with the same words in both: Italian ones and English ones.
IT_WORDS, EN_WORDS = "vasco rossi", "queen bohemian rhapsody"
# The words as a file or a line of a log could write them, whatever is between the two.
PHRASES = r"bohemian.{0,6}rhapsody|dancing.{0,6}queen|vasco.{0,6}rossi"
# What the rows say (values-it of myGlass, and the decisions of the coordinator for the words that are new).
SONGS_HERE, VIDEOS_HERE, OPENS = "Le canzoni arrivano qui, con myCar", "I video arrivano qui, con myCar", "Si apre sui risultati"
MORE, OFFLINE = "Mostra altri", "Il telefono è senza rete"
SWITCH, SWITCH_SAYS, ANSWERS_CAR = "myCar", "Brani e film dai tuoi servizi", "Risponde qui, con myCar"
PAGE_CARD = "Dentro le app di musica e video"
WATCH = "Da guardare"


def row(words, service):
    """The row of a service for these words, as the release checks of the same commit write it: from the 0.9.0 with a space
    that does not break after «in»."""
    return pr.car_row(service, words) if hasattr(pr, "car_row") else f"Cerca “{words}” in {service}"


def all_in(service):
    return pr.car_all(service) if hasattr(pr, "car_all") else f"Tutti i risultati in {service}"


def asking(service):
    return f"Chiedo a {service}…"


def late(service):
    return f"{service} non ha risposto in tempo"


said_lines = []
times = {}
# What the services answered, line by line: quiet looks for it where it must not be.
all_lines = []


def note(line):
    print(f"      {line}", flush=True)
    said_lines.append(f"      {line}")


# The screen, read once for all that a step wants of it.

def look():
    """What uiautomator says is on the screen: each thing with its words, its box and whether a finger can push it."""
    pr.seen = None
    found = []
    for node in ui.dump():
        box = list(map(int, re.findall(r"\d+", node.get("bounds", ""))))
        if len(box) != 4:
            continue
        names = list(dict.fromkeys(name for name in (node.get("text", ""), node.get("content-desc", "")) if name))
        found.append({"names": names, "text": node.get("text", ""), "box": box, "push": node.get("clickable") == "true"})
    return found


def is_more(name):
    """«Mostra altri», as it is said with how many are left too («Mostra altri, 7») or without."""
    return name == MORE or name.startswith(MORE + ",") or name.startswith(MORE + " ")


def has(nodes, text):
    return next((node["box"] for node in nodes if any(text.lower() == name.lower() for name in node["names"])), None)


def texts_of(nodes):
    return sorted({name for node in nodes for name in node["names"]})


def under(nodes, words, service):
    """What is under the row of [service] for [words], to the next thing that is not one of its answers: the lines of the
    answers from the top, how many rows a finger can push there, whether «Mostra altri» and «Tutti i risultati in …» are there."""
    top = has(nodes, row(words, service))
    if not top:
        return None
    ends = [node["box"][1] for node in nodes if node["box"][1] > top[3] + 10 and any(
        name.startswith("Cerca “") or name in ("Da ascoltare", "Da guardare", "Da scaricare", "Sul web") for name in node["names"])]
    end = min(ends, default=10 ** 6)
    inside = [node for node in nodes if top[3] - 4 <= node["box"][1] and node["box"][3] <= end + 4]
    ordered = sorted(inside, key=lambda node: (node["box"][1], node["box"][0]))
    lines = list(dict.fromkeys(name for node in ordered for name in node["names"]))
    ours = (MORE, all_in(service), SONGS_HERE, VIDEOS_HERE, asking(service), late(service), OFFLINE, "Niente con queste parole")

    def own(name):
        # The row's own words, and the number that «Mostra altri» has at its end.
        return name in ours or is_more(name) or name.isdigit()

    def within(box, node):
        x, y = pr.centre(node["box"])
        return box[0] <= x <= box[2] and box[1] <= y <= box[3]

    # A row of an answer is one that a finger pushes, as wide as the list, with words in it that are none of the row's own.
    rows = []
    for node in inside:
        if not node["push"] or node["box"][2] - node["box"][0] < 700:
            continue
        said = node["names"] + [name for other in inside if other is not node and within(node["box"], other) for name in other["names"]]
        if said and not any(own(name) for name in said):
            rows.append(node)
    rows = [one for one in rows if not any(other is not one and other["box"] != one["box"] and other["box"][1] <= one["box"][1]
                                           and one["box"][3] <= other["box"][3] for other in rows)]
    more = next((node["box"] for node in inside if any(is_more(name) for name in node["names"])), None)
    every = next((node["box"] for node in inside if all_in(service) in node["names"]), None)
    said = [line for line in lines if not own(line)]
    return {"lines": said, "rows": len(rows), "more": more, "all": every, "boxes": [node["box"] for node in rows]}


def answers(nodes, words, service):
    """The answers under the row, as their lines say them; none while there are none."""
    found = under(nodes, words, service)
    if not found or not found["rows"]:
        return []
    return found["lines"]


# The apps.

def car_running():
    return adb("shell", "pidof", CAR).strip()


def car_said():
    """What myCar's door wrote in the log since it is on the phone: never the words."""
    return re.findall(r"door: .*", adb("shell", "logcat", "-d", "-v", "raw", "-s", "myCar:I"))


def stamped():
    """The marks of this script and what myCar wrote, with the time of the emulator's clock: [(seconds, tag, line)]."""
    out = adb("shell", "logcat", "-d", "-v", "epoch", "-s", "songs:I", "myCar:I")
    return [(float(at), tag, line) for at, tag, line in re.findall(r"^\s*(\d+\.\d+)\s+\d+\s+\d+\s+[A-Z]\s+(\S+?)\s*:\s?(.*)$", out, re.M)]


def door_after(token):
    """How long after the mark [token] myCar's door said its answer (or its error): None if it said nothing."""
    lines = stamped()
    at = next((when for when, tag, line in lines if tag == "songs" and line.strip() == token), None)
    if at is None:
        return None
    return next((when - at for when, tag, line in lines if tag == "myCar" and when >= at and re.search(r"door: \S+: .*(answers in|after) \d+ ms", line)), None)


def door_state():
    found = re.search(r'name="myglass_door">(\w+)<', adb("shell", f"cat {CAR_PREFS} 2>/dev/null"))
    return found[1] if found else "none"


def opened_in_browser(before):
    """What the browser of the test was given since [before] lines of its log, by its shape: never the words."""
    lines = re.findall(r"opened .*", adb("shell", "logcat", "-d", "-v", "raw", "-s", "Browser:I"))
    return lines[before:]


def browser_lines():
    return len(re.findall(r"opened .*", adb("shell", "logcat", "-d", "-v", "raw", "-s", "Browser:I")))


def page_looked():
    """What the browser of the test said of Spotify's page (browser.Look): its shape, never the words."""
    return re.findall(r"spotify .*", adb("shell", "logcat", "-d", "-v", "raw", "-s", "Look:I"))


def locales_of(app, *tags):
    """[app] in these languages, as Android's own setting of an app's language keeps them (none: the phone's), and what
    Android says it has: «[it-IT]», «[]»."""
    if tags:
        adb("shell", f"cmd locale set-app-locales {app} --user 0 --locales {','.join(tags)}")
    said = adb("shell", f"cmd locale get-app-locales {app} --user 0")
    found = re.search(r"\[[^\]]*\]", said)
    return found[0] if found else said.strip()[-120:] or "nothing"


def phone_language():
    """myCar back in the phone's language: Android's setting of its language taken away."""
    adb("shell", f"cmd locale set-app-locales {CAR} --user 0")
    return locales_of(CAR)


def online():
    return pr.until(lambda: re.search(r"Active default network: \d", adb("shell", "dumpsys", "connectivity")), 40)


def to_search(words):
    """The search from its button on the Home, these words typed in its field (or touched among the recent searches, where they
    are), and the keyboard put away. A busy emulator shows the last letters late, or loses them, or has nothing to say of its
    screen for a while: the words are waited for 20 s, and all of it is done once more from the Home."""
    for again in (False, True):
        pr.home()
        pr.search_door()
        field = pr.find(pr.FIELD)
        if pr.find(pr.RECENT) and pr.find(words):
            pr.tap(words)
            note(f"«{words}» touched among the recent searches")
            time.sleep(2)
        else:
            pr.type_in(words)
        if pr.wait(words, within=20):
            break
        if again:
            raise Unseen(f"{words} is not in the field, twice. On the screen: {pr.words()}")
        note(f"{words} not in the field after 20 s, once more from the Home. On the screen: {pr.words()}")
    pr.begin_to_scroll(field)


def bring_up(text):
    """Scrolls up, slowly as pr.bring scrolls down, until the text is on the screen under the field."""
    still = 0
    for _ in range(12):
        before = pr.screen()
        box = pr.find(text)
        if box and pr.centre(box)[1] > 500:
            return
        pr.touch("swipe", 540, 900, 540, 1900, 1500)
        time.sleep(1)
        still = still + 1 if pr.screen() == before else 0
        if still == 2:
            break
    if not pr.find(text):
        raise Unseen(f"{text} is not over what is on the screen. On the screen: {pr.words()}")


def bring_row(words, service, *also, within=15):
    wanted = row(words, service)
    if not pr.wait(wanted, *also, within=within):
        pr.bring(wanted)
    if not pr.wait(wanted, *also, within=5):
        nodes = look()
        rows = [name for name in texts_of(nodes) if name.startswith("Cerca “")]
        raise Wrong(f"there is no row «{wanted}»{' with ' + ', '.join(also) if also else ''}: the rows are {rows or 'none'}. On the screen: {pr.words()}")


def ask(words, service, picture, within=25):
    """A touch on the row of [service] for [words] (still for a moment first, as a person's finger, and as Arrivals wants), and
    what comes under it, when: {'asking': s, 'answers': s, 'lines': [...], 'said': what the row says instead, 'door': ms}."""
    target = row(words, service)
    time.sleep(1)
    box = pr.find(target)
    if not box:
        raise Unseen(f"«{target}» is not on the screen. On the screen: {pr.words()}")
    door_before = len(car_said())
    token = f"tap-{service}-{int(time.time())}"
    adb("shell", "log", "-t", "songs", token)
    begun = time.monotonic()
    pr.touch("swipe", *pr.centre(box) * 2, 60)
    seen = {"asking": None, "answers": None, "lines": [], "said": None}
    looked = 0.0
    while time.monotonic() - begun < within:
        started = time.monotonic() - begun
        nodes = look()
        now = time.monotonic() - begun
        if seen["asking"] is None and has(nodes, asking(service)):
            seen["asking"] = now
        for other in (late(service), OFFLINE, "Niente con queste parole", f"{service} chiede l’accesso: si fa in myCar, in Musica", "myCar è in auto, e adesso non cerca"):
            if has(nodes, other):
                seen["said"] = other
        found = answers(nodes, words, service)
        if found:
            seen["answers"], seen["lines"], seen["not_yet"] = now, found, looked
            all_lines.extend(found)
            break
        looked = started
        if seen["said"]:
            break
    seen["door"] = door_lines(door_before, service)
    seen["after"] = door_after(token)
    seen["token"], seen["door_before"] = token, door_before
    if seen["answers"] is not None:
        # The covers come a moment after the lines.
        first = next((line for line in seen["lines"] if pr.find(line)), None)
        if first:
            pr.on_screen(lambda: pr.covered(first), 8)
    pr.picture(picture)
    return seen


def door_lines(before, service):
    """What myCar's door said of a search of [service] since [before] lines of its log."""
    return [line for line in car_said()[before:] if line.startswith(f"door: {service.lower()}") or "door: cinema" in line or "page" in line]


def door_ended(seen, service):
    """The door's own end of the search of a touch that brought nothing: what it said goes with that touch, and not with
    whatever is asked next."""
    if seen["answers"] is None and seen["after"] is None:
        pr.until(lambda: door_after(seen["token"]) is not None, 15)
        seen["after"] = door_after(seen["token"])
        seen["door"] = door_lines(seen["door_before"], service)


def page_said_no(seen):
    """Where the service's page asked whether a person is there (from the addresses of GitHub it may), and myGlass said that it
    did not answer in time, as it should: that is the service, not the apps, and it is said so."""
    if seen["answers"] is None and seen["said"] and any("asked whether a person is there" in line for line in seen["door"]):
        raise Unseen(f"the service's page asked whether a person is there, and the row said «{seen['said']}», as it should: {timeline(seen)}")


def timeline(seen):
    parts = []
    if seen["asking"] is not None:
        parts.append(f"«Chiedo a …» seen at {seen['asking']:.1f} s")
    if seen["answers"] is not None:
        parts.append(f"the songs came between {seen['not_yet']:.1f} and {seen['answers']:.1f} s after the touch (one look at the screen takes 1-3 s)")
    if seen["said"]:
        parts.append(f"the row says «{seen['said']}»")
    if seen.get("after") is not None:
        parts.append(f"myCar's door answered {seen['after']:.1f} s after the touch (the emulator's clock)")
    if seen["door"]:
        parts.append("myCar: " + "; ".join(seen["door"]))
    return ", ".join(parts) or "nothing came"


# The steps.

def install():
    said = pr.prepare()
    pr.opened()
    return said


def light_photo():
    """The user's Home: the light theme over a dark photo, still."""
    pr.put_photos()
    pr.start_with({**pr.settings(), "theme": "light", "photo": "night.png"})
    pr.home()
    time.sleep(2)
    pr.picture("01-home")
    if pr.theme_of(pr.settings()) != "light":
        raise Wrong(f"the theme is {pr.theme_of(pr.settings())}")
    return "Chiaro over the dark photo"


def mycar_in():
    """myCar installed as from its Release, with Spotify and Deezer on in its Music, as the user has them; never opened. And
    the browser of the test, made the browser of the phone."""
    done = subprocess.run(["adb", "install", "-r", str(APKS / "mycar.apk")], capture_output=True, text=True, timeout=180)
    if "Success" not in done.stdout:
        raise Wrong(f"Android refused myCar: {(done.stdout + done.stderr).strip()[-300:]}")
    # In Italian from the start, as on the user's phone: myGlass may have woken it already, as it was installed, and it is
    # closed, so that it starts again in Italian. Its settings are written while it is closed.
    language = locales_of(CAR, "it-IT")
    adb("shell", f"am force-stop {CAR}")
    folder = f"/data/user/0/{CAR}/shared_prefs"
    made = f"[ -d {folder} ] || {{ mkdir {folder}; chown $(stat -c %U:%G {folder}/..) {folder}; chcon $(stat -c %C {folder}/..) {folder}; }}"
    adb("shell", f"{made}; cat > {CAR_PREFS}; chown $(stat -c %U:%G {folder}) {CAR_PREFS}; chmod 660 {CAR_PREFS}; chcon $(stat -c %C {folder}) {CAR_PREFS}",
        input=CAR_SETTINGS)
    if "web_music_on" not in adb("shell", f"cat {CAR_PREFS}"):
        raise Unseen("myCar's settings could not be written")
    done = subprocess.run(["adb", "install", "-r", str(APKS / "browser.apk")], capture_output=True, text=True, timeout=120)
    if "Success" not in done.stdout:
        raise Unseen(f"Android refused the browser of the test: {(done.stdout + done.stderr).strip()[-300:]}")
    adb("shell", f"cmd role add-role-holder android.app.role.BROWSER {BROWSER} 0")
    opens = pr.browser()
    if opens != BROWSER:
        raise Unseen(f"an address opens in {opens}, and not in the browser of the test")
    version = re.findall(r"versionName=\S+", adb("shell", "dumpsys", "package", CAR))[:1]
    return f"myCar {version[0] if version else '?'}, in the languages {language} for Android, {'running' if car_running() else 'not running'}; addresses open in the browser of the test"


def card():
    """In a new life of myGlass's process, on the still Home, the card comes by itself: myCar, and the services it has on."""
    begun = time.monotonic()
    pr.asked_anew()
    restarted = time.monotonic() - begun
    if not pr.on_screen(lambda: pr.find(pr.FOUND_CAR), pr.FOUND_WITHIN):
        raise Wrong(f"no card «{pr.FOUND_CAR}» in {pr.FOUND_WITHIN} s. myCar is {'running' if car_running() else 'not running'}. On the screen: {pr.words()}")
    came = time.monotonic() - begun
    times["card"] = came
    pr.picture("02-card")
    nodes = look()
    missing = [name for name in SERVICES if not has(nodes, name)]
    told = [name for name in texts_of(nodes) if "myCar" in name]
    note(f"the card says: {told}")
    if missing:
        raise Wrong(f"the card came after {came:.1f} s, without {missing}: it has {texts_of(nodes)}")
    return f"after {came:.1f} s ({restarted:.1f} of them to start myGlass again), with {', '.join(SERVICES)}; myCar is {'running' if car_running() else 'not running'}"


def yes():
    begun = time.monotonic()
    pr.tap(pr.ADD_FOUND)
    if not pr.until(lambda: door_state() == "ready", 15):
        raise Wrong(f"after the yes myCar's door is {door_state()}")
    ready = time.monotonic() - begun
    if not pr.on_screen(lambda: not pr.find(pr.FOUND_CAR), 15):
        raise Wrong(f"after the yes the card stayed. On the screen: {pr.words()}")
    pr.picture("03-yes")
    return f"myCar's door is ready after {ready:.1f} s, and the card is gone"


def mycar_is(wanted):
    """What Android says myCar's language is, when it is [wanted]: else a try of a language would say nothing true."""
    said = locales_of(CAR)
    if said != wanted:
        raise Unseen(f"myCar should be in {wanted} for Android, and it is in {said}")
    return said


def in_language(name, words, expect, cold, wanted):
    """A touch on Spotify's row for [words], with myCar in the language that Android has for it, [wanted], and closed first
    if [cold]: how many songs come under the row, after how long, and what myCar's door said, as the user would see it."""
    language = mycar_is(wanted)
    to_search(words)
    bring_row(words, "Spotify", SONGS_HERE)
    if cold:
        adb("shell", f"am force-stop {CAR}")
        time.sleep(2)
        if car_running():
            raise Unseen("myCar could not be closed")
    awake = bool(car_running())
    seen = ask(words, "Spotify", name)
    times[name] = seen["answers"]
    door_ended(seen, "Spotify")
    found = under(look(), words, "Spotify") if seen["answers"] is not None else None
    told = f"myCar {language}, {'closed' if cold else 'awake' if awake else 'asleep'}: {timeline(seen)}"
    if found:
        told += f"; {found['rows']} songs in sight{', then «Mostra altri»' if found['more'] else ''}"
    note(told)
    note(f"the answers: {seen['lines'][:8]}")
    page_said_no(seen)
    if seen["answers"] is None:
        raise Wrong(f"no songs under Spotify's row in 25 s: {told}. On the screen: {pr.words()}")
    if not any(expect.lower() in line.lower() for line in seen["lines"]):
        raise Wrong(f"the songs are not those of the words: {seen['lines'][:8]}; {told}")
    return told


def videos_in(name, words, wanted):
    """YouTube's row for [words], among the videos, with myCar in [wanted]: how many videos come, after how long, and what its
    door said. Under «Da guardare» there is one row before «Mostra altri»: where YouTube is not it, a touch there shows it."""
    language = mycar_is(wanted)
    to_search(words)
    pr.bring(WATCH)
    time.sleep(1)
    if not pr.find(row(words, "YouTube")):
        more = watch_more()
        if more:
            pr.touch("swipe", *pr.centre(more) * 2, 60)
            time.sleep(2)
    pr.bring(row(words, "YouTube"))
    bring_row(words, "YouTube", VIDEOS_HERE)
    seen = ask(words, "YouTube", name)
    times[name] = seen["answers"]
    door_ended(seen, "YouTube")
    found = under(look(), words, "YouTube") if seen["answers"] is not None else None
    told = f"myCar {language}: {timeline(seen)}" + (f"; {found['rows']} videos in sight" if found else "")
    note(told)
    note(f"the answers: {seen['lines'][:8]}")
    page_said_no(seen)
    if seen["answers"] is None:
        raise Wrong(f"no videos under YouTube's row in 25 s: {told}. On the screen: {pr.words()}")
    return told


LOOK = f"{BROWSER}/browser.Look"


def links(name, tag):
    """Spotify's page as a web engine of this phone gets it in [tag], out of sight as myCar's door has it: the browser of the
    test in that language (Android's setting of an app's language, as for myCar), the search page without words, the
    Italian words told to its router, then the English ones once the rows of those before are gone, and the address with the
    Italian ones (browser.Look). Only the shape of what it showed: where it was, its language, how many rows of songs, how
    the links in them begin, and which signs of a question whether a person is there myCar's reader would find. The words go
    to it as hex: no command has them."""
    adb("shell", f"am force-stop {BROWSER}")
    language = locales_of(BROWSER, tag)
    before = len(page_looked())
    adb("shell", f"am start -n {LOOK} --es lang {tag} --es hex {IT_WORDS.encode().hex()},{EN_WORDS.encode().hex()}")
    pr.until(lambda: any(line.endswith(": done") for line in page_looked()[before:]), 110)
    said = page_looked()[before:]
    pr.picture(name)
    adb("shell", f"am force-stop {BROWSER}")
    for line in said:
        note(line)
    if not said:
        raise Unseen(f"the browser of the test said nothing of Spotify's page in 110 s. In front: {pr.front()}")
    if not any(line.endswith(": done") for line in said):
        raise Unseen(f"the browser of the test did not end its look at Spotify's page in 110 s: {said[-1]}")
    shapes = [re.sub(r"^spotify \S+: ", "", line) for line in said if '"rows"' in line and "without words" not in line]
    return f"the browser of the test, {language} for Android: " + "; ".join(shapes)


def english():
    """myCar back in the phone's language, English, as in the runs before: Android's setting of its language taken away, and
    myCar closed, so that it starts again in it."""
    said = phone_language()
    adb("shell", f"am force-stop {CAR}")
    if said != "[]":
        raise Unseen(f"myCar's language could not be taken back: Android says {said}")
    phone = adb("shell", "getprop", "persist.sys.locale").strip() or adb("shell", "getprop", "ro.product.locale").strip()
    return f"Android has {said} for myCar, which speaks the phone's language, {phone or '?'}; closed"


def the_row():
    """The words typed, and Spotify's row with what it says: songs from myCar. Its mark is the icon that the door gives, or its
    first letter. Nobody touched a row, and myCar searched nothing: not as the search opened, nor for a letter."""
    before = len(car_said())
    to_search(WORDS)
    bring_row(WORDS, "Spotify", SONGS_HERE)
    time.sleep(3)
    pr.picture("04-row")
    nodes = look()
    rows = [node["text"] for node in nodes if node["text"].startswith("Cerca “")]
    listed = [node["text"] for node in nodes if node["text"] in (SONGS_HERE, VIDEOS_HERE, OPENS)]
    note(f"the rows: {rows}; under them: {listed}")
    box = pr.find(row(WORDS, "Spotify"))
    initial = [node for node in nodes if node["text"] == "S" and box and node["box"][2] <= box[0] + 40 and node["box"][1] < box[3] + 80 and node["box"][3] > box[1] - 80]
    mark = "its first letter, S" if initial else "no letter: the icon from the door"
    searched = [line for line in car_said()[before:] if re.search(r"answers in|after \d+ ms|a page for myGlass", line)]
    twice = sorted({name for name in rows if rows.count(name) > 1})
    if twice:
        raise Wrong(f"two rows for one service: {twice}")
    if searched:
        raise Wrong(f"nobody touched a row, and myCar searched: {searched}")
    return f"«{row(WORDS, 'Spotify')}» with «{SONGS_HERE}», its mark {mark}; nothing asked while typing; rows {rows}"


def cold():
    """myCar closed first, as after a swipe from the recent apps: the touch wakes it, and its web engine, cold."""
    adb("shell", f"am force-stop {CAR}")
    time.sleep(2)
    if car_running():
        raise Unseen("myCar could not be closed")
    bring_row(WORDS, "Spotify", SONGS_HERE)
    seen = ask(WORDS, "Spotify", "05-songs-cold")
    times["cold"] = seen["answers"]
    note(f"cold: {timeline(seen)}")
    note(f"cold, the answers: {seen['lines'][:12]}")
    page_said_no(seen)
    if seen["answers"] is None:
        raise Wrong(f"no songs under Spotify's row in 25 s: {timeline(seen)}. On the screen: {pr.words()}")
    found = under(look(), WORDS, "Spotify")
    if not any("Bohemian Rhapsody" in line for line in seen["lines"]) or not any("Queen" in line for line in seen["lines"]):
        raise Wrong(f"the songs are not those of the words: {seen['lines'][:8]}")
    covers = [line for line in seen["lines"][:6] if pr.find(line) and pr.covered(line)]
    problems = []
    if found and found["rows"] != 3:
        problems.append(f"{found['rows']} songs before «Mostra altri», not 3")
    if found and not found["more"]:
        problems.append("no «Mostra altri» under them")
    if not covers:
        problems.append("no cover in the frame of any song")
    if problems:
        raise Wrong(f"{timeline(seen)}; " + "; ".join(problems))
    return f"{timeline(seen)}; {found['rows'] if found else '?'} songs, then «Mostra altri»; covers on {len(covers)} lines"


def more():
    nodes = look()
    found = under(nodes, WORDS, "Spotify")
    if not found or not found["more"]:
        raise Unseen(f"no «Mostra altri» under Spotify's songs. On the screen: {pr.words()}")
    before = found["rows"]
    pr.touch("swipe", *pr.centre(found["more"]) * 2, 60)
    time.sleep(3)
    pr.picture("06-more")
    after = under(look(), WORDS, "Spotify")
    pr.bring(all_in("Spotify"))
    pr.picture("07-all-row")
    last = under(look(), WORDS, "Spotify") or {}
    note(f"after «Mostra altri»: {after['lines'] if after else '?'}")
    if not after or after["rows"] <= before:
        raise Wrong(f"«Mostra altri» showed no more songs: {before} before, {after['rows'] if after else '?'} after")
    if not pr.find(all_in("Spotify")):
        raise Wrong(f"there is no «{all_in('Spotify')}» at the end. On the screen: {pr.words()}")
    return f"{before} songs, then {after['rows']} in sight; «{all_in('Spotify')}» at the end{' (with the songs above it)' if last.get('rows') else ''}"


def song():
    """A touch on a song: with no app of Spotify on the phone, it opens in the browser, on the song."""
    found = under(look(), WORDS, "Spotify")
    if not found or not found["boxes"]:
        bring_up(row(WORDS, "Spotify"))
        found = under(look(), WORDS, "Spotify")
    if not found or not found["boxes"]:
        raise Unseen(f"no song in sight. On the screen: {pr.words()}")
    before = browser_lines()
    box = found["boxes"][0]
    pr.touch("swipe", *pr.centre(box) * 2, 60)
    if not pr.until(lambda: opened_in_browser(before), 15):
        raise Wrong(f"a touch on a song opened nothing in the browser. In front: {pr.front()}")
    time.sleep(2)
    pr.picture("08-song-opened")
    opened = opened_in_browser(before)
    pr.back()
    time.sleep(2)
    if not re.match(r"opened https://open\.spotify\.com/track/\(22 letters and digits\) from ", opened[0]):
        raise Wrong(f"the song opened {opened}")
    return opened[0]


def warm():
    """Other words, with myCar awake: what a second search takes."""
    to_search(AGAIN)
    bring_row(AGAIN, "Spotify", SONGS_HERE)
    awake = bool(car_running())
    seen = ask(AGAIN, "Spotify", "09-songs-warm")
    times["warm"] = seen["answers"]
    note(f"warm ({'myCar awake' if awake else 'myCar was not running'}): {timeline(seen)}")
    note(f"warm, the answers: {seen['lines'][:12]}")
    page_said_no(seen)
    if seen["answers"] is None:
        raise Wrong(f"no songs: {timeline(seen)}. On the screen: {pr.words()}")
    if not any("ABBA" in line for line in seen["lines"]):
        raise Wrong(f"the songs are not those of the words: {seen['lines'][:8]}")
    return f"{'myCar awake' if awake else 'myCar asleep'}: {timeline(seen)}"


def all_results():
    """«Tutti i risultati in Spotify», at the end of the songs: the page of Spotify's results, in the browser."""
    pr.bring(all_in("Spotify"))
    before = browser_lines()
    pr.tap(all_in("Spotify"))
    if not pr.until(lambda: opened_in_browser(before), 15):
        raise Wrong(f"«{all_in('Spotify')}» opened nothing in the browser. In front: {pr.front()}")
    time.sleep(2)
    pr.picture("10-all-opened")
    opened = opened_in_browser(before)
    pr.back()
    time.sleep(2)
    if not re.match(r"opened https://open\.spotify\.com/search/\(\d+ characters\)/tracks from ", opened[0]):
        raise Wrong(f"it opened {opened}")
    return opened[0]


def watch_more():
    """The «Mostra altri» of the group «Da guardare», which has one row of its own: where it is, or None."""
    nodes = look()
    title = next((node for node in nodes if node["text"] == WATCH), None)
    if not title:
        return None
    rows = [node for node in nodes if node["text"].startswith("Cerca “") and node["box"][1] > title["box"][3]]
    after = rows[0]["box"][3] if rows else title["box"][3]
    more = [node for node in nodes if any(is_more(name) for name in node["names"]) and node["box"][1] > after]
    nearest = min(more, key=lambda node: node["box"][1], default=None)
    return nearest["box"] if nearest else None


def videos():
    """YouTube, among the videos: its row, a touch, the videos, and one that opens. Under «Da guardare» there is one row before
    «Mostra altri»: where YouTube is not it, a touch on «Mostra altri» shows it, and that is said."""
    to_search(WORDS)
    pr.bring(WATCH)
    time.sleep(1)
    shown = [node["text"] for node in look() if node["text"].startswith("Cerca “") and re.search(r" in\s", node["text"])]
    pr.picture("11-watch")
    if not pr.find(row(WORDS, "YouTube")):
        more = watch_more()
        note(f"under «{WATCH}» at first: {shown}; YouTube {'behind «' + MORE + '»' if more else 'is not there'}")
        if more:
            pr.touch("swipe", *pr.centre(more) * 2, 60)
            time.sleep(2)
    else:
        note(f"under «{WATCH}» at first: {shown}, YouTube among them")
    pr.bring(row(WORDS, "YouTube"))
    bring_row(WORDS, "YouTube", VIDEOS_HERE)
    pr.picture("11-videos-row")
    seen = ask(WORDS, "YouTube", "12-videos")
    times["videos"] = seen["answers"]
    note(f"YouTube: {timeline(seen)}")
    note(f"YouTube, the answers: {seen['lines'][:12]}")
    page_said_no(seen)
    if seen["answers"] is None:
        raise Wrong(f"no videos under YouTube's row: {timeline(seen)}. On the screen: {pr.words()}")
    found = under(look(), WORDS, "YouTube")
    before = browser_lines()
    pr.touch("swipe", *pr.centre(found["boxes"][0]) * 2, 60)
    if not pr.until(lambda: opened_in_browser(before), 15):
        raise Wrong(f"a touch on a video opened nothing in the browser. In front: {pr.front()}")
    time.sleep(2)
    pr.picture("13-video-opened")
    opened = opened_in_browser(before)
    pr.back()
    time.sleep(2)
    if not re.match(r"opened https://www\.youtube\.com/watch\?v=\(11\) from ", opened[0]):
        raise Wrong(f"the video opened {opened}; {timeline(seen)}")
    return f"{timeline(seen)}; {opened[0]}"


def offline():
    """No network: the row says so, and offers the page."""
    adb("shell", "cmd connectivity airplane-mode enable")
    time.sleep(4)
    try:
        to_search(WORDS)
        bring_row(WORDS, "Spotify", SONGS_HERE)
        seen = ask(WORDS, "Spotify", "14-offline", within=20)
        time.sleep(2)
        pr.picture("14-offline")
        nodes = look()
        note(f"no network: {timeline(seen)}")
        if not has(nodes, OFFLINE):
            raise Wrong(f"no network, and the row does not say «{OFFLINE}»: {timeline(seen)}. On the screen: {pr.words()}")
        if not has(nodes, all_in("Spotify")):
            raise Wrong(f"no network, and there is no «{all_in('Spotify')}» under the row. On the screen: {pr.words()}")
        return f"{timeline(seen)}, with «{all_in('Spotify')}»"
    finally:
        adb("shell", "cmd connectivity airplane-mode disable")
        online()
        pr.back()


def killed():
    """myCar killed while it searches, as Android kills an app it needs the memory of: myGlass stays, and says something true."""
    to_search(WORDS)
    bring_row(WORDS, "Spotify", SONGS_HERE)
    time.sleep(1)
    process = pr.running()
    box = pr.find(row(WORDS, "Spotify"))
    pr.touch("swipe", *pr.centre(box) * 2, 60)
    if not pr.until(lambda: car_running(), 8):
        raise Unseen("myCar did not start for the search")
    time.sleep(1.5)
    adb("shell", f"kill -9 {car_running()}")
    begun = time.monotonic()
    lines, said_at = [], None
    while time.monotonic() - begun < 20:
        nodes = look()
        found = under(nodes, WORDS, "Spotify") or {}
        lines = found.get("lines", [])
        if any(has(nodes, text) for text in (late("Spotify"), OFFLINE)) or found.get("rows"):
            said_at = time.monotonic() - begun
            break
    pr.picture("15-killed")
    after = [name for name in texts_of(look()) if name in (late("Spotify"), asking("Spotify"), OFFLINE, all_in("Spotify"))]
    note(f"myCar killed 1.5 s into the search: under the row {lines[:6]}; {after}" + (f", seen {said_at:.1f} s after the kill" if said_at is not None else ""))
    if pr.running() != process:
        raise Wrong(f"myGlass's process was {process}, and is {pr.running() or 'none'}")
    if asking("Spotify") in after:
        raise Wrong(f"20 s after myCar was killed the row still says «{asking('Spotify')}»")
    # That a new touch wakes it again is seen by the switch, further on: one page less asked of Spotify.
    return f"the row said {after or 'nothing'} within 20 s, and myGlass is the same process"


def page_switch(want):
    """The switch of myCar on the page of the search, touched until myCar's door is as [want] (ready, or not)."""
    if not pr.find(SWITCH_SAYS):
        pr.where_to_look()
        pr.bring(PAGE_CARD)
        pr.bring(SWITCH_SAYS)
    state = pr.read_aloud(SWITCH_SAYS)
    for target in (SWITCH, SWITCH_SAYS):
        if (door_state() == "ready") == want:
            break
        if pr.find(target):
            pr.tap(target)
            pr.until(lambda: (door_state() == "ready") == want, 8)
    return state


def switch():
    """The switch «myCar» of the page, off and on again, as it says and as myCar keeps it."""
    pr.home()
    pr.search_door()
    pr.where_to_look()
    pr.bring(PAGE_CARD)
    pr.bring(SWITCH_SAYS)
    pr.picture("17-page")
    nodes = look()
    shown = [name for name in texts_of(nodes) if name in (SWITCH, SWITCH_SAYS, ANSWERS_CAR)]
    state = pr.read_aloud(SWITCH_SAYS)
    note(f"the page: {shown}, the switch says {state}, myCar's door is {door_state()}")
    # What the card said before the yes, as the page has to show it where the switch is too.
    rules = [name for name in texts_of(nodes) if name.startswith("Gli accessi restano in myCar")]
    note(f"the page {'says «' + rules[0] + '»' if rules else 'does not say what the card said («Gli accessi restano in myCar…»)'}")
    if SWITCH_SAYS not in shown:
        raise Wrong(f"the page has no «{SWITCH_SAYS}». On the screen: {pr.words()}")
    if state != "on" or door_state() != "ready":
        raise Wrong(f"with myCar added the switch says {state}, and the door is {door_state()}")
    page_switch(False)
    if door_state() == "ready":
        raise Wrong(f"the switch was touched, and myCar's door is still {door_state()}")
    off = pr.read_aloud(SWITCH_SAYS)
    pr.picture("18-page-off")
    pr.back_to_search()
    to_search(WORDS)
    time.sleep(2)
    nodes = look()
    rows = [name for name in texts_of(nodes) if name.startswith("Cerca “")]
    pr.picture("19-search-off")
    door_off = door_state()
    note(f"switched off ({off}, door {door_off}): the rows {rows}")
    if any(name in (row(WORDS, "Spotify"), row(WORDS, "YouTube")) for name in rows):
        raise Wrong(f"myCar is off, and its rows are there: {rows}")
    page_switch(True)
    on = pr.read_aloud(SWITCH_SAYS)
    if door_state() != "ready":
        raise Wrong(f"the switch was touched again, and myCar's door is {door_state()}")
    pr.back_to_search()
    to_search(WORDS)
    bring_row(WORDS, "Spotify", SONGS_HERE)
    seen = ask(WORDS, "Spotify", "20-search-on")
    note(f"switched on again ({on}): {timeline(seen)}")
    page_said_no(seen)
    if seen["answers"] is None:
        raise Wrong(f"switched on again, the touch brought nothing: {timeline(seen)}")
    return f"off: the switch says {off}, the door is {door_off}, no rows of myCar; on again: {on}, {timeline(seen)}"


def kept():
    """Closed without opening anything, and found again from its button: the songs that were there, with nobody asked again."""
    before = len(car_said())
    found = answers(look(), WORDS, "Spotify")
    if not found:
        raise Unseen(f"no songs to keep. On the screen: {pr.words()}")
    pr.back()
    pr.home()
    pr.go(pr.on("Cerca"), WORDS, within=15)
    time.sleep(3)
    pr.begin_to_scroll(pr.find(WORDS))
    pr.bring(row(WORDS, "Spotify"))
    again = answers(look(), WORDS, "Spotify")
    pr.picture("21-kept")
    asked = len(car_said()) - before
    note(f"found again: {again[:6]}; myCar asked {asked} more times")
    if not again:
        raise Wrong(f"the search found again has no songs under Spotify's row. On the screen: {pr.words()}")
    if asked:
        raise Wrong(f"the search found again asked myCar {asked} times more")
    return f"{len(again)} lines of songs, with nobody asked"


def sixteen(phrase):
    """[phrase] as UTF-16-LE writes it, small letters, with up to six characters of any kind between its words."""
    return rb".{0,12}".join(re.escape(word.encode("utf-16-le")) for word in phrase.split())


def quiet():
    """Nothing of the words, or of what was found, in the log, nor in the files of myGlass (but the words among the recent
    searches) and of myCar."""
    problems, says = [], []
    # Android writes words of its own in the log of every app that starts (GraphicsEnvironment: «Neither updatable production
    # driver nor prerelease driver is supported»): one of them in what was found («Production», of a channel of YouTube) would
    # be taken for myGlass's.
    titled = {word.lower() for line in all_lines for word in re.findall(r"[A-Za-zÀ-ÿ]{5,}", line)} - {
        "bohemian", "rhapsody", "dancing", "vasco", "rossi", "spotify", "youtube", "deezer", "raiplay", "twitch",
        "neither", "updatable", "production", "driver", "prerelease", "supported"}
    secret = {"bohemian", "rhapsody", "dancing", "queen", "vasco", "rossi", *sorted(titled)[:30]}
    note(f"what is looked for: {len(secret)} words, those typed and those of {len(all_lines)} lines that were found")
    try:
        says.append(pr.nothing_told(secret))
    except Wrong as wrong:
        problems.append(str(wrong))
    whole = subprocess.run(["adb", "exec-out", "logcat -d -v threadtime -v uid -b main,system,events,crash"], capture_output=True, timeout=300).stdout.decode("utf-8", "replace")
    told = [line for line in whole.splitlines() if re.search(PHRASES, line, re.I) and "AccessibilityNodeInfoDumper" not in line]
    # Android 17 keeps in the TaskInfo of a browser the address it was opened on (capturedLink), and its window manager writes it
    # in its verbose lines of the transitions: the address of a page of results has the words, as with «Cerca sul web». Said, and
    # apart: neither myGlass nor myCar writes it.
    android = [line for line in told if re.search(r"capturedLink=https://\S*(" + PHRASES + ")", line, re.I)]
    if android:
        (OUT / "log-android.txt").write_text("\n".join(line[:200] + " … " + line[line.find("capturedLink="):][:160] for line in android))
        note(f"{len(android)} verbose lines of Android's window manager have the address of a page that was opened (capturedLink), words and all: log-android.txt")
    told = [line for line in told if line not in android]
    apps = {int(uid): name for name, uid in re.findall(r"package:(\S+) uid:(\d+)", adb("shell", "cmd package list packages -U"))}

    def who(line):
        parts = line.split()
        uid, tag = (parts[2], re.sub(r":$", "", parts[6])) if len(parts) > 6 else ("?", "?")
        number = re.match(r"u(\d+)_a(\d+)$", uid)
        if uid.isdigit() and int(uid) < 10000:
            owner = f"uid {uid}, of Android itself"
        else:
            owner = apps.get(int(number.group(1)) * 100000 + 10000 + int(number.group(2)), uid) if number else apps.get(int(uid), uid) if uid.isdigit() else uid
        return f"{tag} ({owner})"
    # The browser of the test loads Spotify's page with the words itself (browser.Look): what its own web engine says of
    # it is the test's, neither myGlass's nor myCar's. Only counted, and who wrote it.
    own = [line for line in told if who(line).endswith(f"({BROWSER})")]
    if own:
        note(f"{len(own)} lines of the browser of the test have the words, of its own look at Spotify's page: {', '.join(sorted({who(line) for line in own}))}")
    told = [line for line in told if line not in own]
    if told:
        # The start of each line, and where the words are in it, which may be far along: what wrote them and what says them.
        def around(line):
            found = re.search(PHRASES, line, re.I)
            return line[:200] + (" … " + line[max(200, found.start() - 400):found.end() + 200] if found.start() > 150 else line[200:found.end() + 200])
        (OUT / "log-told.txt").write_text("\n".join(around(line) for line in told))
        # Who wrote them, by the tag and the app of the uid: what the words were is in log-told.txt only.
        writers = sorted({who(line) for line in told})
        note(f"the words in the log, written by: {', '.join(writers)}")
        problems.append(f"{len(told)} lines of the whole log have the words, written by {', '.join(writers)}: log-told.txt")
    says.append(f"{len(whole.splitlines())} lines of the whole log, {len(told)} with the words (uiautomator's own left out)")
    files = pr.kept_by(APP)
    # What myGlass keeps of myCar has words of its own that a title may have too ("video"): it is looked at by itself, field by
    # field, and the rest for every word.
    car_json = f"data/user/0/{APP}/no_backup/car.json"
    kept_of_car = files.get(car_json)
    try:
        says.append(pr.kept_nowhere(secret, {name: inside for name, inside in files.items() if name != car_json}, "the songs"))
    except Wrong as wrong:
        problems.append(str(wrong))
    if kept_of_car is not None:
        kept = json.loads(kept_of_car or b"{}")
        keys = {key for one in kept.get("services", []) for key in one}
        note(f"no_backup/car.json: {sorted(set(kept))}, each service with {sorted(keys)}")
        if not keys <= {"id", "name", "video", "answers", "app"} or set(kept) - {"ready", "services"}:
            problems.append(f"myGlass keeps more of myCar than its services: {kept}")
        names = {one.get("name") for one in kept.get("services", [])}
        if not names <= set(SERVICES) or re.search(PHRASES, kept_of_car.decode("utf-8", "replace"), re.I):
            problems.append(f"what myGlass keeps of myCar has more than the names of its services: {sorted(map(str, names))}")
    jpegs = [name for name, inside in files.items() if inside[:3] == b"\xff\xd8\xff"]
    if jpegs:
        problems.append(f"myGlass keeps JPEG pictures, which covers are: {jpegs[:5]}")
    car_list = {name: inside for name, inside in files.items() if b"spotify" in inside.lower() and "/no_backup/" in name}
    for name, inside in car_list.items():
        note(f"{name}: {inside[:600].decode('utf-8', 'replace')}")
    car_files = pr.kept_by(CAR)
    shared = f"sdcard/Android/data/{CAR}"
    packed = adb("exec-out", f"tar -c -C / {shared} 2> /dev/null", binary=True)
    try:
        with tarfile.open(fileobj=io.BytesIO(packed)) as every:
            car_files.update((one.name, every.extractfile(one).read()) for one in every if one.isfile())
    except tarfile.TarError:
        note(f"nothing of myCar in /{shared}")
    leaks = sorted(name for name, inside in car_files.items() if re.search(PHRASES.encode(), inside, re.I)
                   or any(re.search(sixteen(phrase), inside.lower(), re.S) for phrase in (WORDS, AGAIN, IT_WORDS, EN_WORDS)))
    if leaks:
        problems.append(f"the words are in myCar's files: {leaks[:8]}")
    says.append(f"{len(car_files)} files of myCar, {len(leaks)} with the words (as UTF-8 or UTF-16-LE)")
    for said in says:
        note(said)
    if problems:
        raise Wrong("; ".join(problems))
    return "; ".join(says)


STEPS = [
    ("install", "the release of myGlass, opened the first time", install, True),
    ("home", "the light theme over a dark photo, the Home still", light_photo, True),
    ("mycar", "myCar's release installed, in Italian before anything opens it, with Spotify and Deezer on in its Music; the browser of the test", mycar_in, True),
    ("card", "the card «Ho trovato myCar» by itself, on the still Home of a new life of myGlass", card, True),
    ("yes", "«Aggiungi alla ricerca»: myCar's door is ready", yes, True),
    ("it-cold", f"myCar in Italian, closed: a touch on Spotify's row for «{IT_WORDS}», what comes under it and when, and what the door says",
     lambda: in_language("it-cold", IT_WORDS, "Vasco Rossi", True, "[it-IT]"), False),
    ("it-warm", f"myCar in Italian, awake: the same for «{EN_WORDS}»", lambda: in_language("it-warm", EN_WORDS, "Bohemian Rhapsody", False, "[it-IT]"), False),
    ("it-videos", f"myCar in Italian: YouTube's row for «{IT_WORDS}», among the videos", lambda: videos_in("it-videos", IT_WORDS, "[it-IT]"), False),
    ("it-links", "Spotify's page as a web engine of the phone in Italian gets it, by the shape of its links: the browser of the test",
     lambda: links("it-links", "it-IT"), False),
    ("english", "myCar back in the phone's language, English, as in the runs before, and closed", english, False),
    ("en-links", "Spotify's page as a web engine of the phone in English gets it, by the shape of its links", lambda: links("en-links", "en-US"), False),
    ("en-cold", f"myCar in English, closed: a touch on Spotify's row for «{IT_WORDS}»", lambda: in_language("en-cold", IT_WORDS, "Vasco Rossi", True, "[]"), False),
    ("en-warm", f"myCar in English, awake: the same for «{EN_WORDS}»", lambda: in_language("en-warm", EN_WORDS, "Bohemian Rhapsody", False, "[]"), False),
    ("row", f"«{WORDS}»: Spotify's row says that songs come here, with myCar", the_row, True),
    ("cold", "myCar closed, a touch on Spotify's row: songs, with who sings them and covers, and when", cold, False),
    ("more", "«Mostra altri» shows more songs, and «Tutti i risultati in Spotify» is at the end", more, False),
    ("song", "a touch on a song opens open.spotify.com/track/… in the browser", song, False),
    ("warm", f"«{AGAIN}» with myCar awake: when the songs come", warm, False),
    ("all", "«Tutti i risultati in Spotify» opens Spotify's page of results", all_results, False),
    ("videos", "YouTube among the videos: its row, the videos, one that opens", videos, False),
    ("offline", "no network: the row says so, with «Tutti i risultati in Spotify»", offline, False),
    ("killed", "myCar killed while it searches: myGlass stays, and the row says something true", killed, False),
    ("switch", "the switch «myCar» of the page, off and on again", switch, False),
    ("kept", "the search closed and found again keeps its songs, and asks nobody", kept, False),
    ("quiet", "nothing of the words or of the songs in the log, nor in the files of the two apps", quiet, False),
]


def main():
    begun = time.monotonic()
    verdicts, over = [], ""
    report = OUT / "songs.txt"
    report.write_text(f"The songs of myCar in the search of myGlass, Android {adb('shell', 'getprop', 'ro.build.version.release').strip()}\n")
    for name, what, run, needed in STEPS:
        global said_lines
        said_lines = []
        if over:
            verdict, why, took = "not seen", over, 0.0
        else:
            since = time.monotonic()
            verdict, why = "ok", ""
            try:
                why = run() or ""
            except Unseen as error:
                verdict, why = "not seen", str(error)
            except Wrong as error:
                verdict, why = "FAIL", str(error)
            except (pr.Gone, subprocess.TimeoutExpired):
                verdict, why, over = "FAIL", "the emulator does not answer any more", "the emulator does not answer any more"
            except Exception as error:
                traceback.print_exc()
                verdict, why = "FAIL", f"this script broke: {type(error).__name__}: {error}"
            took = time.monotonic() - since
            if verdict != "ok":
                pr.picture(f"{name}-not-as-it-should")
            try:
                ended = pr.health()
            except pr.Gone:
                ended, over = "the emulator does not answer any more", "the emulator does not answer any more"
            if ended:
                verdict, why = "FAIL", f"{why}; {ended}" if why else ended
            if needed and verdict != "ok":
                over = f"{name} is not as it should be, and what comes after needs it"
        line = f"{verdict:<10}{name}: {what}. {why} [{took:.0f} s]"
        print(f"[{time.monotonic() - begun:5.0f} s] {line}", flush=True)
        verdicts.append(verdict)
        with report.open("a") as out:
            out.write(line + "\n" + "".join(said + "\n" for said in said_lines))
    with report.open("a") as out:
        out.write("\nmyCar's door, in the log (never the words):\n" + "".join(f"  {line}\n" for line in car_said()[-90:]))
        out.write("The browser of the test, in the log:\n" + "".join(f"  {line}\n" for line in opened_in_browser(0)))
        out.write("Its look at Spotify's page, in the log (never the words):\n" + "".join(f"  {line}\n" for line in page_looked()))
        out.write("Times: " + ", ".join(f"{what} {took:.1f} s" if took is not None else f"{what} none" for what, took in times.items()) + "\n")
        out.write(f"\n{verdicts.count('ok')} ok, {verdicts.count('FAIL')} FAIL, {verdicts.count('not seen')} not seen, in {time.monotonic() - begun:.0f} s\n")
    try:
        pr.keep_logs()
    except Exception:
        traceback.print_exc()
    print(report.read_text(), flush=True)
    sys.exit(1 if "FAIL" in verdicts or "not seen" in verdicts else 0)


if __name__ == "__main__":
    main()
