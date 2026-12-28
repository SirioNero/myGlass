#!/usr/bin/env python3
"""try_music.py <kind>: the search of myGlass in Xonos, as the user does it, on the emulator of this job. Only to try (ci/try-music…).

A myGlass ($MYGLASS: the APK that goes out, with its own signature, or the 0.9.0 built in the run) and a Xonos ($XONOS: the
published one, or one built from a branch), on a phone that never had them. Xonos is told where its Music Assistant is from its
own screen, as a person does the first time; in myGlass it is turned on with a finger: in the page of the search, or with the
card «Ho trovato Xonos» on the Home, where the 0.9.0 has it. Then, in each of the states that the user meets, the same thing:
some words written in the search, a touch on Xonos where the search sends them, and what comes there, after how long; and a
touch on a song, and whether it plays, after how long.

  kind docker   Music Assistant on this machine (.github/music_server.py), seen at 10.0.2.2:8095; it can be paused, as one
                that the network no longer reaches.

What myGlass shows comes in two ways, and $PREVIEW says which: it is the preview-release.py of the myGlass that is tried, beside
its ui.py, which knows that version's screens (else the one of this branch). Up to the 0.8.1 the words go to the music apps from
one row, «Cerca “…” in:», with a name for each, and what an app found comes under «In Xonos». From the 0.9.0 each app has a row of
its own, «Cerca “…” in Xonos», which says under it how it goes («Chiedo a Xonos…», «Cerco anche negli altri servizi…», «Xonos non
ha risposto in tempo»), with the songs under it: those of the library first, and the rest under them when the other services
answer (the agreement with Xonos: AGAIN, MORE, ALL). There the search is also kept when it is closed, and comes back as it was; the
words that reached something are among the recent searches; and the card offers Xonos once.

The states, one after the other: Xonos never opened since the phone started (its process not there), Xonos just opened, Xonos
left alone with nothing played ($IDLE_MINUTES, ten if not said; cached and frozen by Android where it freezes, or else frozen from here), the
server not reachable, the server back, and the server stopped and started again at the touch (as Xonos does with its server
on the phone). A second touch and a third come when the first brings no songs. For each, a picture (music-<state>-<n>.png), a
line in previews/music.txt with what was seen and when (uiautomator reads the screen in one to three seconds: the times are
at most that much late), with what Xonos wrote of it ("myGlass: N brani in M ms (…)", its own time, where it is one that
knows myGlass), and the lines of Xonos and of Android about it, in previews/music-log.txt. What is looked for, and what plays,
is made up (music_server.py): nothing of a person.

It begins from what preview-release.py does for a group, whose functions it uses: an emulator with root, myGlass as the Home,
in Italian."""
import importlib.util
import json
import os
import re
import subprocess
import sys
import threading
import time
import urllib.request
from pathlib import Path

HERE = Path(__file__).resolve().parent
PREVIEW = Path(os.environ.get("PREVIEW") or HERE / "preview-release.py").resolve()
sys.path.insert(0, str(PREVIEW.parent))
_spec = importlib.util.spec_from_file_location("release", PREVIEW)
pr = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(pr)
adb = pr.adb

XONOS = "it.xonos.ma"
XONOS_APK = os.environ.get("XONOS", "xonos.apk")
MYGLASS_APK = os.environ.get("MYGLASS", "myGlass.apk")
SERVER = os.environ.get("SERVER_URL", "http://10.0.2.2:8095")
# others6: a service more that answers after 6 s with two songs of its own for each word (music_server.py); slow6 the same with none.
OTHERS = os.environ.get("SERVER", "fast").startswith("others")
USER, PASSWORD = "prova", "prova-xonos"
OUT = pr.OUT
TRIES = OUT / "music.txt"

pr.PLAYER_NAME, pr.FRIENDLY = "Xonos", XONOS
# Since the 0.9.0: a row for each music app, which says under it how it goes, with the songs under it.
NINE = hasattr(pr, "ANSWERS_HERE")
# What myGlass says, for Xonos, in values-it: of the 0.8.0 and 0.8.1 the heading of what it found; of the 0.9.0 the line under its row.
IN_XONOS, LATE, REFUSES = "In Xonos", "Xonos non ha risposto in tempo", "Non si lascia cercare"
ASKING = "Chiedo a Xonos…"
ANSWERS_HERE, MORE_SAID, FOUND_NONE = "Le canzoni arrivano qui", "Cerco anche negli altri servizi…", "Niente con queste parole"
PLAY_NOW, SHOW_MORE = "Ascolta subito in Xonos", "Mostra altri"
# The card that finds the apps of the family, on the Home of the 0.9.0, and what comes under the results after the music.
FOUND, ADD_FOUND, RECENT = "Ho trovato Xonos", "Aggiungi alla ricerca", "Ultime ricerche"
AFTER_LISTEN = ("Da scaricare", "Sul web", "Mostra risultati dal web")


def nothing_for(word):
    return FOUND_NONE if NINE else f"Niente in Xonos per “{word}”"


# The words, a new one for each state: Music Assistant keeps what it found, and so does Xonos, and a word asked before would
# say nothing of a first time. With the titles that each one finds (music_server.py).
WORDS = {
    "corallo": ("Corallo lento", "Corallo rosso"),
    "lanterna": ("Lanterna blu",),
    "faro": ("Faro di sale",),
    "maree": ("Maree di carta",),
    "sabbia": ("Sabbia d'ottone",),
    "vento": ("Vento di zinco",),
}


def others(word):
    """The songs of the slow service with songs of its own for these words, which the library has not (music_server.py)."""
    return (f"{word.capitalize()} lontano", f"{word.capitalize()} d'altrove") if OTHERS else ()


begun = time.monotonic()


def say(line):
    print(f"[{time.monotonic() - begun:5.0f} s] {line}", flush=True)
    with TRIES.open("a") as file:
        file.write(line + "\n")


def mark(text):
    """A line in the log of the emulator, so that what Xonos and Android write is read against what was done here."""
    adb("shell", f"log -t trymusic {json.dumps(text)}")


def ids():
    """The test tags of Xonos, which are resource ids for uiautomator: {id: box}."""
    found = {}
    for node in pr.ui.dump():
        rid = node.get("resource-id", "")
        box = list(map(int, re.findall(r"\d+", node.get("bounds", ""))))
        if rid and len(box) == 4:
            found.setdefault(rid, box)
    return found


def by_id(tag, within=20, scroll=True):
    """The box of what has this tag, scrolling down to it if it is not there."""
    end = time.monotonic() + within
    while time.monotonic() < end:
        box = ids().get(tag)
        if box and box[3] < 2250:
            return box
        if scroll:
            pr.touch("swipe", 540, 1800, 540, 1000, 800)
        time.sleep(1)
    raise pr.Unseen(f"{tag} is not on the screen of Xonos. On the screen: {pr.words()}")


def keyboard_away():
    if pr.writing():
        pr.touch("keyevent", "KEYCODE_BACK")
        time.sleep(1.5)


def write_in(tag, text):
    box = by_id(tag)
    pr.touch("swipe", *pr.centre(box) * 2, 60)
    time.sleep(1.5)
    pr.type_in(text)
    time.sleep(1)
    keyboard_away()


def xonos_installed():
    done = subprocess.run(["adb", "install", "-r", "-g", XONOS_APK], capture_output=True, text=True, timeout=180)
    if "Success" not in done.stdout:
        raise pr.Wrong(f"Android refused Xonos: {(done.stdout + done.stderr).strip()[-300:]}")
    adb("shell", f"cmd locale set-app-locales {XONOS} --user 0 --locales it-IT")
    said = re.findall(r"versionName=\S+", adb("shell", "dumpsys", "package", XONOS))
    signer = pr.key_of(XONOS) or "?"
    say(f"Xonos {said[0] if said else '?'} installed from {Path(XONOS_APK).name}, signed with {signer[:16]}…")


def xonos_connected():
    """Xonos opened for the first time, and told where its Music Assistant is, with the user and the password, as a person does.
    Then the Home."""
    mark("Xonos opened for the first time")
    adb("shell", "am", "start", "-W", "-n", f"{XONOS}/.phone.MainActivity")
    time.sleep(5)
    pr.picture("xonos-first")
    write_in("field_home", SERVER)
    write_in("field_username", USER)
    write_in("field_password", PASSWORD)
    pr.picture("xonos-written")
    since = time.monotonic()
    box = by_id("save")
    pr.touch("swipe", *pr.centre(box) * 2, 60)
    done = by_id("onboarding_done", within=90)
    say(f"Xonos: connected to the server from its screen in {time.monotonic() - since:.0f} s")
    pr.picture("xonos-connected")
    pr.touch("swipe", *pr.centre(done) * 2, 60)
    time.sleep(4)
    pr.picture("xonos-home")


def front():
    return pr.front() or "?"


def xonos_pid():
    return adb("shell", "pidof", XONOS).strip()


def xonos_state():
    """Whether the process of Xonos is there, and frozen: Android says it in the cgroup of the process, and in its record."""
    pid = xonos_pid()
    if not pid:
        return "no process"
    group = adb("shell", f"cat /proc/{pid}/cgroup 2>/dev/null").strip().rpartition("::")[2]
    frozen = adb("shell", f"cat /sys/fs/cgroup{group}/cgroup.freeze 2>/dev/null").strip() if group.startswith("/") else ""
    # Read here: the grep of Android 15 falls over a set of letters in its pattern where a line has a byte that is not ASCII.
    said = adb("shell", "dumpsys", "activity", "processes", XONOS)
    proc = re.search(r"curProcState=(\d+)", said)
    record = re.search(r"isFrozen=(\w+)", said)
    oom = adb("shell", f"cat /proc/{pid}/oom_score_adj 2>/dev/null").strip()
    return (f"process {pid}, cgroup.freeze {frozen or '?'}, isFrozen {record[1] if record else '?'}, procState {proc[1] if proc else '?'}, "
            f"oom_score_adj {oom or '?'}")


def is_frozen():
    state = xonos_state()
    return "cgroup.freeze 1" in state or "isFrozen true" in state


LOGGED = re.compile(r"^\s*(\d+\.\d+)\s+\d+\s+\d+\s+\w\s+(\S+)\s*:\s?(.*)$")


def said_since(marked):
    """What Xonos wrote of myGlass after the mark [marked] of this script, each with its seconds after it, by the clock of
    the emulator: [(seconds, line)]. So the time of Xonos is told apart from the time that myGlass takes to show it, and from
    that of uiautomator, which reads the screen in one to three seconds."""
    lines = [LOGGED.match(line) for line in adb("shell", "logcat -d -v epoch -s trymusic:V Xonos:V").splitlines()]
    lines = [(float(one[1]), one[2], one[3].strip()) for one in lines if one]
    at = next((when for when, tag, text in reversed(lines) if tag == "trymusic" and text == marked), None)
    if at is None:
        return []
    return [(when - at, text) for when, tag, text in lines if tag == "Xonos" and "myGlass" in text and when >= at]


def told(said):
    return [f"+{seconds:.1f} s {text}" for seconds, text in said] or ["nothing of myGlass"]


def search_open(word):
    """The search, from its button on the Home, with these words; and the row that sends them to the music apps. The 0.9.0
    keeps a search closed without reaching anything, and opens it again as it was: look_for of its script takes those words
    away first, with the X, as somebody does who looks for something else."""
    row, chip = pr.send_to(word)
    pr.look_for(word, pr.on_web(word), within=25)
    if not pr.wait(chip, within=15):
        raise pr.Unseen(f"the row with Xonos is not there for {word}. On the screen: {pr.words()}")


def texts(seen):
    """Each text on the screen with its box, from the top: [(box, text)]."""
    return sorted(((box, name) for names, box in seen for name in names if len(box) == 4), key=lambda one: (one[0][1], one[0][0]))


def shown(word, seen=None):
    """What Xonos has under it, as uiautomator reads it, in its order: up to the 0.8.1 the texts from the heading «In Xonos» down;
    from the 0.9.0 those under its row, down to what comes after the music."""
    seen = seen if seen is not None else pr.screen()
    over = pr.send_to(word)[0] if NINE else IN_XONOS
    heading = next((box for box, name in texts(seen) if name == over), None)
    if not heading:
        return []
    rows = []
    for box, name in texts(seen):
        if box[1] <= heading[1] or name == over:
            continue
        if NINE and (name in AFTER_LISTEN or name.endswith("sul web")):
            break
        rows.append(name)
    return rows


def box_of(seen, title):
    return next((box for box, name in texts(seen) if name == title), None)


def outcome_in(names, word):
    if any(title in names for title in (*WORDS[word], *others(word))):
        return "songs"
    if LATE in names:
        return "late"
    if nothing_for(word) in names:
        return "nothing"
    if REFUSES in names:
        return "refused"
    return None


def ask(state, word, n, within=None, at_touch=None):
    """A touch on Xonos where the search sends the words: what comes, and when. Read on the screen again and again, which takes
    some seconds each. With the 0.9.0 it goes on after the first songs, while it says that it looks in the other services: when
    the rest comes, where, and whether those of before have moved."""
    within = within or (60 if NINE else 25)
    _, chip = pr.send_to(word)
    if not pr.wait(chip, within=10):
        raise pr.Unseen(f"the search has not Xonos for {word}. On the screen: {pr.words()}")
    # Its name counts a touch only once it has been still for a moment.
    time.sleep(1.5)
    before = xonos_state()
    marked = f"{state} {n}: touch on Xonos for a word"
    mark(marked)
    at = time.monotonic()
    pr.on(chip)()
    if at_touch:
        at_touch()
    seen_at, first, then, looks = {}, None, None, []
    outcome, names, last = None, set(), []
    library, more = WORDS[word], others(word)
    while time.monotonic() - at < within:
        pr.seen = None
        looked = time.monotonic()
        last = pr.screen()
        looks.append(time.monotonic() - looked)
        names = {name for names, _ in last for name in names}
        now = time.monotonic() - at
        for key, there in (("asking", ASKING in names), ("songs", any(title in names for title in library)),
                           ("more", MORE_SAID in names), ("rest", any(title in names for title in more)),
                           # The line under the row says again that the songs come here: all that was asked for has come.
                           ("all", "more" in seen_at and MORE_SAID not in names), ("late", LATE in names),
                           ("nothing", nothing_for(word) in names), ("refused", REFUSES in names)):
            if there and key not in seen_at:
                seen_at[key] = now
        if "songs" in seen_at and first is None:
            first = {title: box_of(last, title) for title in library if box_of(last, title)}
        if "songs" in seen_at:
            then = {title: box_of(last, title) for title in (*library, *more) if box_of(last, title)}
        outcome = outcome_in(names, word)
        if outcome and (not NINE or outcome != "songs" or MORE_SAID not in names):
            # With the 0.9.0, songs while it looks in the other services are not the end of it.
            break
    if not outcome and (IN_XONOS in names or NINE):
        # What it said may be under the bottom of the pane: the list moved a little, as a finger does.
        pr.touch("swipe", 540, 1700, 540, 1100, 1500)
        time.sleep(1)
        pr.seen = None
        last = pr.screen()
        names = {name for names, _ in last for name in names}
        outcome = outcome_in(names, word)
        if outcome:
            seen_at.setdefault(outcome, time.monotonic() - at)
    if NINE and "more" in seen_at and "rest" not in seen_at and outcome == "songs":
        # The line that said it looked in the other services has gone: what they brought may come a frame after it.
        time.sleep(1.5)
        pr.seen = None
        last = pr.screen()
        names = {name for names, _ in last for name in names}
        if any(title in names for title in more):
            seen_at["rest"] = time.monotonic() - at
            then = {title: box_of(last, title) for title in (*library, *more) if box_of(last, title)}
    hidden = None
    if NINE and "more" in seen_at and "rest" not in seen_at and SHOW_MORE in shown(word, last):
        # Three songs, and the rest after «Mostra altri», which shows all of them: those that came are there.
        pr.picture(f"music-{state}-{n}-three")
        row = box_of(last, pr.send_to(word)[0])
        more_box = next((box for box, name in texts(last) if name == SHOW_MORE and row and box[1] > row[1]), None)
        if more_box:
            pr.touch("swipe", *pr.centre(more_box) * 2, 60)
            time.sleep(1.5)
            pr.seen = None
            last = pr.screen()
            hidden = [title for title in more if box_of(last, title)]
    rows = shown(word, last)
    pr.picture(f"music-{state}-{n}")
    when = min((seen_at[key] for key in ("songs", "rest", "late", "nothing", "refused") if key in seen_at), default=None)
    line = (f"{state}, touch {n} for “{word}”: {outcome or 'nothing came'}"
            + (f", seen {when:.1f} s after the touch" if when is not None else f" in {within} s"))
    line += "; seen at: " + (", ".join(f"{key} {value:.1f} s" for key, value in seen_at.items()) or "nothing")
    if looks:
        line += f" (a look at the screen took {sum(looks) / len(looks):.1f} s, {len(looks)} looks)"
    if NINE:
        if "more" in seen_at:
            came = [title for title in more if title in (then or {})]
            if came:
                moved = {title: (first[title][1], then[title][1]) for title in first if title in then and first[title][1] != then[title][1]}
                low = min(then[title][1] for title in came)
                high = max((then[title][3] for title in library if title in then), default=0)
                line += ("; the first songs did not move" if not moved else f"; the first songs MOVED (top before, after): {moved}")
                line += "; the rest under them" if low >= high else "; the rest NOT under them"
            elif hidden:
                line += f"; the rest came behind «{SHOW_MORE}»: after a touch there, {hidden}"
            else:
                line += "; the rest did not come"
        line += f"; ▶ at the end of the row: {'there' if pr.find(PLAY_NOW) else 'none'}"
    line += f"; Xonos before: {before}; under the row: {rows[:14]}; Xonos wrote, from the touch: {told(said_since(marked))[-6:]}"
    say(line)
    return outcome, rows


def playing():
    """What Android says of the session of Xonos: its state, as a number of PlaybackState (3 is playing)."""
    said = adb("shell", "dumpsys", "media_session")
    part = said[said.find(f"package={XONOS}"):] if f"package={XONOS}" in said else ""
    state = re.search(r"state=PlaybackState \{state=(\w+)", part)
    return state[1] if state else None


def play(state, title, within=20):
    """A touch on the row of a song: whether Xonos plays it, and after how long; and what is in front then."""
    row = pr.song_row(title)
    if not row:
        say(f"{state}: the song {title} is not there to be touched")
        return None
    mark(f"{state}: touch on a song")
    at = time.monotonic()
    pr.touch("swipe", *pr.centre(row) * 2, 60)
    played, opened, first = None, None, None
    while time.monotonic() - at < within:
        now = playing()
        if first is None and now:
            first = (now, time.monotonic() - at)
        if now in ("3", "PLAYING"):
            played = time.monotonic() - at
            break
        if opened is None and front() == XONOS:
            opened = time.monotonic() - at
        time.sleep(0.5)
    pr.picture(f"music-{state}-play")
    say(f"{state}: touch on “{title}”: " + (f"plays {played:.1f} s after the touch" if played is not None else f"does not play in {within} s")
        + (f"; Xonos opened at {opened:.1f} s" if opened is not None else "") + f"; first state {first}; in front {front()}")
    return played


def stop():
    """What plays stops, as with the button of the notification: Xonos no longer has a reason to be awake."""
    adb("shell", "cmd media_session dispatch stop")
    time.sleep(3)


def search_closed():
    pr.touch("keyevent", "KEYCODE_HOME")
    time.sleep(2)


def turned_on(word):
    """Xonos turned on in the page of the search, with a finger, as the user did: then the search has it for these words."""
    search_open_plain(word)
    pr.where_to_look()
    pr.bring(pr.PLAYERS_CARD)
    pr.player_turned(True)
    row, chip = pr.send_to(word)
    pr.page_shut(word, row, chip)
    say(f"Xonos turned on in the page Ricerca: chosen {pr.players_chosen()}, allowed {pr.players_granted()}")


def search_open_plain(word):
    pr.look_for(word, pr.on_web(word), within=25)


def found_card():
    """The 0.9.0: in a life of its process that is not the one of the welcome, with Xonos there (signed as one of the family, and
    opened from the list of the apps), the card «Ho trovato Xonos» comes by itself on the still Home, once. «Aggiungi alla ricerca»
    turns it on, as its switch in the page would: the shortest way. True if it did; if the card does not come, the page."""
    old = pr.running()
    # The Home button brings it back, and then nothing more: the card waits for a Home that nobody touches.
    pr.restart(lambda: adb("shell", f"kill -9 {old}"))
    since = time.monotonic()
    if not pr.on_screen(lambda: pr.find(FOUND) and pr.find(ADD_FOUND), 40):
        pr.picture("music-found-none")
        say(f"the card «{FOUND}» did not come on the still Home in 40 s (Xonos signed with {(pr.key_of(XONOS) or '?')[:16]}…): "
            f"Xonos is turned on in the page. On the screen: {pr.words()}")
        return False
    came = time.monotonic() - since
    pr.picture("music-found-card")
    shown_there = sorted({name for names, _ in pr.screen() for name in names})
    pr.tap(ADD_FOUND)
    gone = pr.on_screen(lambda: not pr.find(FOUND), 15)
    on = pr.until(lambda: XONOS in pr.players_chosen() and XONOS in pr.players_granted(), 15)
    pr.picture("music-found-added")
    say(f"the card «{FOUND}» came {came:.0f} s after the Home was still, with {shown_there[:12]}; «{ADD_FOUND}»: "
        f"{'gone' if gone else 'STILL THERE'}, Xonos chosen {pr.players_chosen()}, allowed {pr.players_granted()}")
    if not on:
        raise pr.Wrong(f"after «{ADD_FOUND}» Xonos is not on for the search: chosen {pr.players_chosen()}, allowed {pr.players_granted()}")
    return True


def reopened(state, word):
    """The 0.9.0: the search closed with the Home button without reaching anything, and opened again from its button: it comes
    back as it was, with the words and the songs under the row of Xonos, which is not asked again."""
    marked = f"{state}: closed and opened again"
    mark(marked)
    search_closed()
    pr.go(pr.on("Cerca"), pr.send_to(word)[0], fault=pr.Wrong, within=20)
    pr.picture(f"music-{state}-reopened-keyboard")
    with_keyboard = [title for title in (*WORDS[word], *others(word)) if pr.find(title)]
    say(f"{state}: opened again, with the keyboard {'up' if pr.writing() else 'down'}: songs to be seen {with_keyboard or 'none'}")
    # The keyboard may cover the songs: as somebody who looks, the finger moves the list a little, and it goes. Not the Back
    # button, which closed the search where the keyboard was not quite there.
    field = pr.find(word)
    if field and pr.writing():
        pr.begin_to_scroll(field)
    pr.seen = None
    seen = pr.screen()
    rows = shown(word, seen)
    names = {name for names, _ in seen for name in names}
    pr.picture(f"music-{state}-reopened")
    again = [text for _, text in said_since(marked)]
    found = [title for title in (*WORDS[word], *others(word)) if title in names]
    say(f"{state}: the search closed and opened again: {'the words are there' if pr.find(word) else 'the words are NOT there'}; "
        f"songs under the row: {found or 'NONE'}; under the row: {rows[:10]}; Xonos asked again: {again or 'no'}")
    return bool(found)


def recents(word):
    """The 0.9.0: the words that reached a song of Xonos are among the recent searches, on the empty field, with the icon of Xonos;
    a touch on them looks for them again, and Xonos is there for them."""
    pr.home()
    pr.search_door()
    if not pr.on_screen(lambda: pr.find(RECENT) and pr.find(word), 15):
        pr.picture("music-recent-none")
        say(f"recent searches: «{word}» is not among them. On the screen: {pr.words()}")
        return None
    heading, words_box = pr.find(RECENT), pr.find(word)
    # As it comes, with the keyboard: what the user sees.
    pr.picture("music-recent")
    say(f"recent searches: «{word}» is there, {'under' if words_box[1] > heading[1] else 'NOT under'} «{RECENT}» (the icon is in music-recent.png)")
    row = pr.send_to(word)[0]
    pr.go(lambda: pr.touch("swipe", *pr.centre(words_box) * 2, 60), row, fault=pr.Wrong, within=20)
    pr.picture("music-recent-again")
    outcome, _ = ask("recent", word, 1)
    search_closed()
    return outcome


def state(name, word, prepare=None, again=True, then_play=True, at_touch=None, pauses=(2, 10), closing=False):
    """One state: made as [prepare] says, then the search with [word], a touch on Xonos ([at_touch] then), a second touch and a
    third, [pauses] seconds after the one before, while there are no songs; and a song touched. [closing], with the 0.9.0: before
    that, the search closed and opened again."""
    say(f"--- {name}")
    if prepare:
        prepare()
    search_open(word)
    outcome, _ = ask(name, word, 1, at_touch=at_touch)
    if again and outcome != "songs":
        time.sleep(pauses[0])
        outcome, _ = ask(name, word, 2)
    if again and outcome != "songs":
        # As a person who waits a little, and touches once more.
        time.sleep(pauses[1])
        outcome, _ = ask(name, word, 3)
    if NINE and closing and outcome == "songs":
        reopened(name, word)
    if then_play and outcome == "songs":
        play(name, WORDS[word][0])
        stop()
    search_closed()
    return outcome


def never_opened():
    adb("shell", "am", "force-stop", XONOS)
    time.sleep(2)
    say(f"Xonos stopped: {xonos_state()}")


def just_opened():
    adb("shell", "am", "start", "-W", "-n", f"{XONOS}/.phone.MainActivity")
    time.sleep(8)
    pr.picture("music-opened-xonos")
    pr.touch("keyevent", "KEYCODE_HOME")
    time.sleep(2)
    say(f"Xonos opened and left a moment ago: {xonos_state()}")


def left_alone(minutes=10):
    """Xonos opened, then another app, then the Home: so Xonos is not the app of before, which Android keeps. A Xonos that has
    played nothing since it started: what played before keeps a service of it in the foreground, and Android freezes no app
    that has one. Ten minutes; and if Android has not frozen it by itself, as it does with an app that nobody uses, it is
    frozen as Android would, which Android undoes at once where the app has a service in the foreground still."""
    def wait():
        adb("shell", "am", "force-stop", XONOS)
        time.sleep(2)
        adb("shell", "am", "start", "-W", "-n", f"{XONOS}/.phone.MainActivity")
        time.sleep(8)
        adb("shell", "am", "start", "-W", "-a", "android.settings.SETTINGS")
        time.sleep(4)
        pr.touch("keyevent", "KEYCODE_HOME")
        for minute in range(minutes):
            time.sleep(60)
            say(f"  {minute + 1} min after Xonos was left: {xonos_state()}")
        if not is_frozen():
            said = adb("shell", "am", "freeze", XONOS).strip()
            time.sleep(2)
            say(f"  not frozen by Android: frozen from here ({said or 'am freeze said nothing'}): {xonos_state()}")
    return wait


def server(how):
    subprocess.run(["python3", str(HERE / "music_server.py"), how], check=False)
    time.sleep(1)


def stopped():
    """The server stopped, and Xonos told by its connection: as the server on the phone, that Xonos stops when nobody needs
    it, and starts again at the first question; the server here starts at the touch (in_background), and takes its time."""
    server("stop")
    time.sleep(10)
    say(f"the server is stopped: {xonos_state()}")


# With the service with songs (others…): how long after Xonos has connected to the server that starts again at the touch Music
# Assistant has loaded it, as Spotify on a phone where the server has just started (Xonos waits for the services up to 10 s
# with the 0.9.0, 5 before). 0: as Music Assistant does it.
LOADED_AFTER = float(os.environ.get("LOADED_AFTER", "0"))


def others_say(what):
    with urllib.request.urlopen(f"http://127.0.0.1:8771/try/{what}", timeout=5) as answer:
        answer.read()


def last_connected():
    """The last line where Xonos says that it has connected to Music Assistant, with its time; None while there is none."""
    lines = [line for line in adb("shell", "logcat -d -v threadtime -s Xonos:I").splitlines() if "Collegato a Music Assistant" in line]
    return lines[-1] if lines else None


def loaded_after_connected(before):
    """Lets Music Assistant load the service with songs [LOADED_AFTER] s after Xonos has connected again (a line newer than
    [before]); after a minute with no connection, at once (and the service lets itself go after HOLD_MAX anyway)."""
    begun = time.monotonic()
    seen = None
    try:
        while time.monotonic() - begun < 60:
            now = last_connected()
            if now and now != before:
                seen = time.monotonic() - begun
                break
            time.sleep(0.2)
        if seen is not None:
            time.sleep(LOADED_AFTER)
    finally:
        others_say("release")
    say(f"  the service with songs let load: {f'{LOADED_AFTER:.1f} s after Xonos connected, {seen:.1f} s after the touch' if seen is not None else 'Xonos did not connect in a minute'}")


def started_again():
    held = OTHERS and LOADED_AFTER > 0
    if held:
        before = last_connected()
        others_say("hold")
    subprocess.Popen(["python3", str(HERE / "music_server.py"), "start-again"], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    if held:
        threading.Thread(target=loaded_after_connected, args=(before,), daemon=True).start()


def unreachable():
    server("pause")
    say("the server is paused: it is there, and does not answer")


def keep_log():
    """What Xonos, myGlass and Android wrote about the two, and the marks of this script."""
    tags = "trymusic|Xonos|XonosServer|myGlass|MediaBrowser|MediaSession|MediaSessionService|ActivityManager|CachedAppOptimizer|am_freeze|am_unfreeze|am_proc_start|am_proc_died|am_kill"
    log = adb("shell", f"logcat -d -v threadtime -b main,system,events,crash | grep -E '{tags}' | grep -E 'trymusic|xonos|Xonos|myglass|myGlass|MediaBrowser|freez'")
    (OUT / "music-log.txt").write_text(log)


def main():
    kind = sys.argv[1] if len(sys.argv) > 1 else "docker"
    OUT.mkdir(exist_ok=True)
    return_code = 1
    say(f"kind {kind}, server {os.environ.get('SERVER', 'fast')}; Android {adb('shell', 'getprop', 'ro.build.version.release').strip()} (API {adb('shell', 'getprop', 'ro.build.version.sdk').strip()})")
    say(f"the screens of myGlass read as {'the 0.9.0 has them, a row for each music app' if NINE else 'the 0.8.1 has them, one row for the music apps'} ({PREVIEW.parent.parent.name}/.github/{PREVIEW.name})")
    try:
        say("myGlass: " + pr.prepare(MYGLASS_APK) + f", signed with {(pr.key_of(pr.APP) or '?')[:16]}…")
        for line in ("settings put global animator_duration_scale 0", "settings put global transition_animation_scale 0"):
            adb("shell", line)
        freezer = adb("shell", "dumpsys activity settings | grep -i -E 'freez|use_freezer'").strip()
        say("freezer: " + (" | ".join(freezer.split("\n")[:4]) or "Android says nothing of it"))
        pr.opened()
        xonos_installed()
        xonos_connected()
        pr.touch("keyevent", "KEYCODE_HOME")
        time.sleep(2)
        if not (NINE and found_card()):
            turned_on("isola")
            search_closed()
        def unreachable_then_back():
            state("unreachable", "maree", unreachable, then_play=False)
            server("unpause")
            time.sleep(5)

        steps = {
            "never-opened": lambda: state("never-opened", "corallo", never_opened),
            "recent": lambda: NINE and recents("corallo"),
            "just-opened": lambda: state("just-opened", "lanterna", just_opened, closing=True),
            "left-alone": lambda: state("left-alone", "faro", left_alone(int(os.environ.get("IDLE_MINUTES", "10")))),
            "unreachable": unreachable_then_back,
            "back": lambda: state("back", "sabbia", lambda: say("the server answers again")),
            "server-starting": lambda: state("server-starting", "vento", stopped, at_touch=started_again, pauses=(20, 10)),
        }
        # STATES (names with spaces between): only those, in that order; all of them, in this order, without it. Each has a
        # word of its own, which a state after it does not ask again.
        only = os.environ.get("STATES", "").split()
        unknown = [name for name in only if name not in steps]
        if unknown:
            raise pr.Wrong(f"STATES has {unknown}: the states are {list(steps)}")
        for name in only or steps:
            steps[name]()
    except (pr.Wrong, pr.Unseen) as error:
        say(f"stopped: {type(error).__name__}: {error}")
        pr.picture("music-stopped")
    else:
        return_code = 0
    finally:
        try:
            keep_log()
        except subprocess.TimeoutExpired:
            pass
    sys.exit(return_code)


if __name__ == "__main__":
    main()
