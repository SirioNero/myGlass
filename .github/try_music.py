#!/usr/bin/env python3
"""try_music.py <kind>: the search of myGlass in Xonos, as the user does it, on the emulator of this job. Only to try (ci/try-music…).

The myGlass that is published (its own APK, with its own signature), and a Xonos ($XONOS: the published one, or one built
from a branch), on a phone that never had them. Xonos is told where its Music Assistant is from its own screen, as a person
does the first time; in myGlass it is turned on in the page of the search, with a finger. Then, in each of the states that the
user meets, the same thing: some words written in the search, a touch on "Xonos" in the row "Cerca … in:", and what comes
there, after how long; and a touch on a song, and whether it plays, after how long.

  kind docker   Music Assistant on this machine (.github/music_server.py), seen at 10.0.2.2:8095; it can be paused, as one
                that the network no longer reaches.

The states, one after the other: Xonos never opened since the phone started (its process not there), Xonos just opened, Xonos
left alone ($IDLE_MINUTES, ten if not said; cached and frozen by Android where it freezes, or else frozen from here), the
server not reachable, the server back, and the server stopped and started again at the touch (as Xonos does with its server
on the phone). A second touch and a third come when the first brings no songs. For each, a picture (music-<state>-<n>.png), a
line in previews/music.txt with what was seen and when (uiautomator reads the screen in one to three seconds: the times are
at most that much late; the Xonos with the fix writes its own time in the log, "myGlass: N brani in M ms"), and the lines of
Xonos and of Android about it, in previews/music-log.txt. What is looked for, and what plays, is made up (music_server.py):
nothing of a person.

It begins from what preview-release.py does for a group, whose functions it uses: an emulator with root, myGlass as the Home,
in Italian."""
import importlib.util
import json
import os
import re
import subprocess
import sys
import time
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
_spec = importlib.util.spec_from_file_location("release", HERE / "preview-release.py")
pr = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(pr)
adb = pr.adb

XONOS = "it.xonos.ma"
XONOS_APK = os.environ.get("XONOS", "xonos.apk")
MYGLASS_APK = os.environ.get("MYGLASS", "myGlass.apk")
SERVER = os.environ.get("SERVER_URL", "http://10.0.2.2:8095")
USER, PASSWORD = "prova", "prova-xonos"
OUT = pr.OUT
TRIES = OUT / "music.txt"

# What myGlass says, for Xonos, in the row under the results and in the section of what it found (values-it of the 0.8.0).
pr.PLAYER_NAME, pr.FRIENDLY = "Xonos", XONOS
IN_XONOS, LATE, REFUSES = "In Xonos", "Xonos non ha risposto in tempo", "Non si lascia cercare"
ASKING = "Chiedo a Xonos…"


def nothing_for(word):
    return f"Niente in Xonos per “{word}”"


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
            # From the right edge, where no field is: a finger that begins on a field of Xonos does not move the page.
            pr.touch("swipe", 1060, 1800, 1060, 1000, 800)
        time.sleep(1)
    raise pr.Unseen(f"{tag} is not on the screen of Xonos. On the screen: {pr.words()}")


def settled(tag, within=20):
    """Waits until what has this tag stays where it is: the Music Assistant that Xonos finds on the network (that of this
    machine) comes on the screen a few seconds after it opens, above the address, and moves it down under a finger that was
    going to touch it."""
    end, before = time.monotonic() + within, None
    while time.monotonic() < end:
        box = ids().get(tag)
        if box and box == before:
            return
        before = box
        time.sleep(3)


def written(tag):
    """What uiautomator reads in the field with this tag: "" if nothing, or if it is not on the screen."""
    for node in pr.ui.dump():
        if node.get("resource-id", "") == tag:
            return node.get("text", "")
    return ""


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
    settled("field_home")
    pr.picture("xonos-first")
    for attempt in range(3):
        if attempt:
            # What is there goes first: to the end of the field, and back over it.
            box = by_id("field_home")
            pr.touch("swipe", *pr.centre(box) * 2, 60)
            time.sleep(1.5)
            adb("shell", "input keyevent 123 " + " ".join(["67"] * 40))
            keyboard_away()
        write_in("field_home", SERVER)
        said = written("field_home")
        if SERVER.split("//")[-1] in said:
            break
        say(f"  the address did not go into Xonos (it reads “{said}”)" + (": written again" if attempt < 2 else ""))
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


def search_open(word):
    """The search, from its button on the Home, with these words; and the row that sends them to the music apps."""
    row, chip = pr.send_to(word)
    pr.look_for(word, pr.on_web(word), within=25)
    if not pr.wait(chip, within=15):
        raise pr.Unseen(f"the row with Xonos is not there for {word}. On the screen: {pr.words()}")


def shown():
    """What is under "In Xonos", as uiautomator reads it: the texts from that heading down, in their order."""
    seen = pr.screen()
    heading = next((box for names, box in seen if IN_XONOS in names), None)
    if not heading:
        return []
    below = sorted((box[1], box[0], name) for names, box in seen for name in names if len(box) == 4 and box[1] > heading[1])
    return [name for _, _, name in below]


def ask(state, word, n, within=25, at_touch=None):
    """A touch on Xonos in the row: what comes, and when. Read on the screen again and again, which takes some seconds each."""
    _, chip = pr.send_to(word)
    if not pr.wait(chip, within=10):
        raise pr.Unseen(f"the row has not Xonos for {word}. On the screen: {pr.words()}")
    # Its name counts a touch only once it has been still for a moment.
    time.sleep(1.5)
    before = xonos_state()
    mark(f"{state} {n}: touch on Xonos for a word")
    at = time.monotonic()
    pr.on(chip)()
    if at_touch:
        at_touch()
    outcome, when, asking = None, None, None
    titles = WORDS[word]
    while time.monotonic() - at < within:
        pr.seen = None
        names = {name for names, _ in pr.screen() for name in names}
        now = time.monotonic() - at
        if ASKING in names and asking is None:
            asking = now
        if any(title in names for title in titles):
            outcome = "songs"
        elif LATE in names:
            outcome = "late"
        elif nothing_for(word) in names:
            outcome = "nothing"
        elif REFUSES in names:
            outcome = "refused"
        if outcome:
            when = now
            break
    if not outcome and IN_XONOS in names:
        # What it said may be under the bottom of the pane: the list moved a little, as a finger does.
        pr.touch("swipe", 540, 1700, 540, 1100, 1500)
        time.sleep(1)
        names = {name for names, _ in pr.screen() for name in names}
        outcome = next((what for what, there in (("songs", any(title in names for title in titles)), ("late", LATE in names),
                                                  ("nothing", nothing_for(word) in names), ("refused", REFUSES in names)) if there), None)
        when = time.monotonic() - at if outcome else None
    rows = shown()
    pr.picture(f"music-{state}-{n}")
    say(f"{state}, touch {n} for “{word}”: {outcome or 'nothing came'}"
        + (f", seen {when:.1f} s after the touch" if when is not None else f" in {within} s")
        + (f" (“{ASKING}” seen at {asking:.1f} s)" if asking is not None else "")
        + f"; Xonos before: {before}; under “{IN_XONOS}”: {rows[:14]}")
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
    """Xonos turned on in the page of the search, with a finger, as the user did: then the row has its name."""
    search_open_plain(word)
    pr.where_to_look()
    pr.bring(pr.PLAYERS_CARD)
    pr.player_turned(True)
    row, chip = pr.send_to(word)
    pr.page_shut(word, row, chip)
    say(f"Xonos turned on in the page Ricerca: chosen {pr.players_chosen()}, allowed {pr.players_granted()}")


def search_open_plain(word):
    pr.look_for(word, pr.on_web(word), within=25)


def state(name, word, prepare=None, again=True, then_play=True, at_touch=None, pauses=(2, 10)):
    """One state: made as [prepare] says, then the search with [word], a touch on Xonos ([at_touch] then), a second touch and a
    third, [pauses] seconds after the one before, while there are no songs; and a song touched."""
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
    """Xonos opened, then another app, then the Home: so Xonos is not the app of before, which Android keeps. Ten minutes; and
    if Android has not frozen it by itself, as it does with an app that nobody uses, it is frozen as Android would."""
    def wait():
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


def started_again():
    subprocess.Popen(["python3", str(HERE / "music_server.py"), "start-again"], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)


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
        turned_on("isola")
        search_closed()
        state("never-opened", "corallo", never_opened)
        state("just-opened", "lanterna", just_opened)
        state("left-ten-minutes", "faro", left_alone(int(os.environ.get("IDLE_MINUTES", "10"))))
        state("unreachable", "maree", unreachable, then_play=False)
        server("unpause")
        time.sleep(5)
        state("back", "sabbia", lambda: say("the server answers again"))
        state("server-starting", "vento", stopped, at_touch=started_again, pauses=(20, 10))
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
