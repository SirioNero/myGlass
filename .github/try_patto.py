#!/usr/bin/env python3
"""try_patto.py: the agreement between myGlass 0.9.0 and Xonos, seen from Xonos. Only to try (ci/try-music…).

The probe (.github/probe) is a small app with the name of myGlass, a key of its own, and MediaBrowserCompat as myGlass has
it. The Xonos here ($XONOS) was built from its branch with the certificate of that key in place of myGlass's (try-music.yml),
so that it takes the probe for myGlass: nothing else of it is changed. Xonos is told where its Music Assistant is from its own
screen, as in try_music.py; then the probe asks it, again and again, with new words each time (Music Assistant keeps what it
found), in the ways of Probe.java:

  patto    AGAIN, then ALL on the same connection if the songs carry MORE: what myGlass 0.9.0 does
  insieme  AGAIN and ALL at once on the same connection: Media3 serves them together, and each must have its own answer
  niente   no sign: myGlass 0.8.1 (versionCode 801, waits 15 s) and, with the probe put back as 800, the 0.8.0 (waits 3)
  via      ALL, and the connection let go after a second: the search goes on, and the same words later have it all at once

With CASES=quiet only a few, for the Xonos that says nothing when nobody could look (Xonos closed between one and the other):
the agreement with the slow server; the same words again, from a Xonos that was closed; the server stopped, then started
again; the server paused. When the library and all the services fail, Xonos announces nothing while myGlass waits (15 s), and
closes the question later with an empty list (16 s after it was asked, or when the search gives up): the probe waits longer
than myGlass, to see that close.

What the probe heard, and after how long (its own clock: no screen is read), goes to previews/music.txt, with a line that says
whether it is what was agreed; what Xonos wrote ("myGlass: N brani in M ms (…)") to music-log.txt. The words are those of the
made-up songs (music_server.py), each new to Music Assistant, and none of those that music_server.py itself looks for: nothing
of a person. With slow6 the slow service has no songs of its own, and ALL brings the same songs, later; with others6 it has two
for each word, and ALL brings them too."""
import os
import re
import subprocess
import sys
import time
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import try_music as tm  # noqa: E402

pr, adb, say = tm.pr, tm.adb, tm.say
APP = "io.github.sirionero.myglass"
PROBE = os.environ.get("PROBE", "probe-801.apk")
PROBE_OLD = os.environ.get("PROBE_OLD", "probe-800.apk")
# slow6: a service that takes 6 s and has nothing; others6: one that takes 6 s and has two songs of its own for each word.
OTHERS = os.environ.get("SERVER", "fast").startswith("others")
CASES = os.environ.get("CASES", "all")
# How long myGlass 0.8.1 and after wait for the answer, from when they ask (ANSWERS in PlayerLink.kt).
MYGLASS_WAITS = 15_000
SLOW = os.environ.get("SERVER", "fast").startswith("slow") or OTHERS
runs = iter(range(1, 1000))
wrong = []


def ready():
    """The emulator with root, awake, without animations: as pr.prepare makes it, without myGlass, whose name the probe has."""
    adb("root")
    time.sleep(3)
    adb("wait-for-device")
    pr.settle(180)
    for line in ("logcat -G 16M", "settings put global window_animation_scale 0", "settings put global animator_duration_scale 0",
                 "settings put global transition_animation_scale 0", "locksettings set-disabled true", "input keyevent KEYCODE_WAKEUP",
                 "wm dismiss-keyguard"):
        adb("shell", line)


def probe_installed(apk, fresh=False):
    """The probe on the phone; [fresh]: the one there taken away first, as the 800 is older than the 801."""
    if fresh:
        adb("uninstall", APP)
    done = subprocess.run(["adb", "install", "-r", apk], capture_output=True, text=True, timeout=180)
    if "Success" not in done.stdout:
        raise pr.Wrong(f"Android refused the probe: {(done.stdout + done.stderr).strip()[-300:]}")
    code = re.findall(r"versionCode=(\d+)", adb("shell", "dumpsys", "package", APP))
    say(f"probe installed from {Path(apk).name}: versionCode {code[0] if code else '?'}, signed with {(pr.key_of(APP) or '?')[:16]}…")


def heard(run):
    """What the probe wrote for [run], line by line, without the time and the tag."""
    lines = []
    for line in adb("shell", "logcat", "-d", "-s", "probe:I").splitlines():
        found = re.search(rf"\sprobe\s*:\s{run}\s(.*)$", line)
        if found:
            lines.append(found[1])
    return lines


def asks(way, words, within=50, probe_waits=None):
    """The probe started for [way] and [words]: what it heard, once it says it is done. [probe_waits]: how long the probe waits
    for its answers (ms), if not its own 40 s."""
    run = str(next(runs))
    tm.mark(f"probe {run}: {way}")
    more = ["--el", "within", str(probe_waits)] if probe_waits else []
    adb("shell", "am", "start", "-W", "-n", f"{APP}/.probe.Probe", "--es", "run", run, "--es", "words", words, "--es", "way", way, *more)
    end, lines = time.monotonic() + within, []
    while time.monotonic() < end:
        lines = heard(run)
        if lines and lines[-1] == "done":
            break
        time.sleep(1)
    say(f"probe {run}, {way} for “{words}”: " + " || ".join(lines))
    answers = {}
    for line in lines:
        got = re.match(r"(AGAIN|ALL|NONE): (\d+) songs in (\d+) ms, MORE on (\d+) of", line)
        if got:
            answers[got[1]] = (int(got[2]), int(got[3]), int(got[4]))
    return answers


def xonos_said():
    """What Xonos wrote about myGlass since the last mark of this script: its lines "myGlass: …", without the time."""
    lines = adb("shell", "logcat", "-d", "-v", "brief", "-s", "trymusic:I", "Xonos:I").splitlines()
    marks = [i for i, line in enumerate(lines) if "trymusic" in line]
    after = lines[marks[-1] + 1:] if marks else lines
    return [line.split(":", 1)[-1].strip() for line in after if "myGlass:" in line or "Ricerca non riuscita" in line]


def quiet(name, got, label="AGAIN"):
    """Nobody could look: no answer while myGlass waits, then the empty list that closes the question; never an error, and
    no second question. What Xonos wrote says the same."""
    said = xonos_said()
    say("  Xonos: " + " || ".join(said))
    answer = got.get(label)
    agreed(f"{name}: nothing while myGlass waits, then the question closed with an empty list",
           answer is not None and answer[0] == 0 and answer[1] > MYGLASS_WAITS and len(got) == 1, got)
    agreed(f"{name}: Xonos says that nobody could look, and that it closed the question later",
           any("non si risponde" in line for line in said) and any("chiusa senza brani" in line for line in said), said)


def quiet_cases():
    """CASES=quiet: the few cases of this run (see the top)."""
    say("--- patto, Xonos never opened, the slow server")
    tm.never_opened()
    got = asks("patto", "lento")
    agreed("AGAIN: the library in about 2 s, every song with MORE", all_more(got.get("AGAIN")) and 1500 <= got["AGAIN"][1] <= 4000, got.get("AGAIN"))
    agreed("then ALL on the same connection: when all the services answered, no MORE", no_more(got.get("ALL")) and got["ALL"][1] >= 2500, got.get("ALL"))
    say("  Xonos: " + " || ".join(xonos_said()))

    say("--- the same words again, 10 s later, Xonos closed meanwhile")
    time.sleep(10)
    tm.never_opened()
    got = asks("patto", "lento")
    agreed("all of it at once, no MORE, no second question", no_more(got.get("AGAIN")) and got["AGAIN"][1] < 1500 and "ALL" not in got, got)
    said = xonos_said()
    say("  Xonos: " + " || ".join(said) + " (a new search, if it says «tutti i servizi»: what was ready went with the service)")

    say("--- the server stopped, Xonos closed: patto")
    tm.server("stop")
    time.sleep(5)
    tm.never_opened()
    quiet("stopped, AGAIN", asks("patto", "maree", within=80, probe_waits=70_000))

    say("--- the server stopped: niente, versionCode 801 (as myGlass 0.8.1)")
    tm.never_opened()
    quiet("stopped, no sign", asks("niente", "faro", within=80, probe_waits=70_000), label="NONE")

    say("--- the server started again: the same words as when it was stopped")
    begun = time.monotonic()
    tm.server("start-again")
    say(f"  Music Assistant answers again after {time.monotonic() - begun:.0f} s")
    time.sleep(5)
    tm.never_opened()
    got = asks("patto", "maree")
    agreed("the songs, not the empty list of before: the library in about 2 s with MORE, then ALL",
           all_more(got.get("AGAIN")) and no_more(got.get("ALL")), got)
    say("  Xonos: " + " || ".join(xonos_said()))

    say("--- the server paused (there, and not answering), Xonos closed: patto")
    tm.server("pause")
    time.sleep(3)
    tm.never_opened()
    quiet("paused, AGAIN", asks("patto", "vento", within=100, probe_waits=90_000))
    tm.server("unpause")


def agreed(name, ok, detail):
    say(f"  {'as agreed' if ok else 'NOT AS AGREED'}: {name} ({detail})")
    if not ok:
        wrong.append(name)


def songs(answer):
    return answer is not None and answer[0] > 0


def all_more(answer):
    return songs(answer) and answer[2] == answer[0]


def no_more(answer):
    return songs(answer) and answer[2] == 0


def keep_log():
    tags = "trymusic|probe|Xonos|XonosServer|MediaBrowser|MediaSession|MediaSessionService|ActivityManager|CachedAppOptimizer|am_freeze|am_unfreeze|am_proc_start|am_proc_died|am_kill"
    log = adb("shell", f"logcat -d -v threadtime -b main,system,events,crash | grep -E '{tags}' | grep -E 'trymusic|probe|xonos|Xonos|myglass|myGlass|MediaBrowser|freez'")
    (tm.OUT / "music-log.txt").write_text(log)


def main():
    tm.OUT.mkdir(exist_ok=True)
    return_code = 1
    say(f"probe, server {os.environ.get('SERVER', 'fast')}; Android {adb('shell', 'getprop', 'ro.build.version.release').strip()} (API {adb('shell', 'getprop', 'ro.build.version.sdk').strip()})")
    try:
        ready()
        tm.xonos_installed()
        probe_installed(PROBE)
        tm.xonos_connected()
        pr.touch("keyevent", "KEYCODE_HOME")
        time.sleep(2)
        if CASES == "quiet":
            quiet_cases()
            say(f"=== {'all as agreed' if not wrong else 'not as agreed: ' + '; '.join(wrong)}")
            sys.exit(0 if not wrong else 1)

        say("--- patto, Xonos never opened")
        tm.never_opened()
        got = asks("patto", "lento")
        if SLOW:
            agreed("AGAIN: the library in about 2 s, every song with MORE", all_more(got.get("AGAIN")) and 1500 <= got["AGAIN"][1] <= 4000, got.get("AGAIN"))
            agreed("then ALL on the same connection: when all the services answered, no MORE", no_more(got.get("ALL")) and got["ALL"][1] >= 2500, got.get("ALL"))
            if OTHERS:
                agreed("ALL brings the others: more songs than AGAIN", songs(got.get("ALL")) and songs(got.get("AGAIN")) and got["ALL"][0] > got["AGAIN"][0], got)
        else:
            agreed("AGAIN: all at once, no MORE, and no ALL", no_more(got.get("AGAIN")) and got["AGAIN"][1] < 2000 and "ALL" not in got, got)

        say("--- insieme: AGAIN and ALL at once, on the same connection")
        got = asks("insieme", "rosso")
        if SLOW:
            agreed("AGAIN: the library in about 2 s, with MORE", all_more(got.get("AGAIN")) and 1500 <= got["AGAIN"][1] <= 4000, got.get("AGAIN"))
            agreed("ALL: not the answer of AGAIN, but all the services, later, no MORE", no_more(got.get("ALL")) and got["ALL"][1] >= 4000, got.get("ALL"))
            if OTHERS:
                agreed("ALL brings the others: more songs than AGAIN", songs(got.get("ALL")) and songs(got.get("AGAIN")) and got["ALL"][0] > got["AGAIN"][0], got)
        else:
            agreed("both at once, no MORE", no_more(got.get("AGAIN")) and no_more(got.get("ALL")), got)

        say("--- niente: no sign, versionCode 801 (as myGlass 0.8.1)")
        got = asks("niente", "sale")
        if SLOW:
            agreed("all the services, waited for up to 9 s, no MORE", no_more(got.get("NONE")) and 4000 <= got["NONE"][1] <= 11000, got.get("NONE"))
        else:
            agreed("all at once, no MORE", no_more(got.get("NONE")) and got["NONE"][1] < 2000, got.get("NONE"))

        say("--- via: ALL, and gone after a second")
        asks("via", "blu")
        time.sleep(10)
        got = asks("patto", "blu")
        agreed("the same words later: all of it at once, no MORE, no second question", no_more(got.get("AGAIN")) and got["AGAIN"][1] < 1500 and "ALL" not in got, got)

        say("--- patto, Xonos frozen")
        tm.left_alone(0)()
        got = asks("patto", "banda")
        # Woken up it connects again first: the library may not be there within 2 s, and then all of it comes, later.
        agreed("AGAIN with MORE and then ALL with all, or AGAIN with all and no MORE",
               (all_more(got.get("AGAIN")) and no_more(got.get("ALL"))) or (no_more(got.get("AGAIN")) and "ALL" not in got), got)

        say("--- niente: no sign, versionCode 800 (as myGlass 0.8.0)")
        probe_installed(PROBE_OLD, fresh=True)
        got = asks("niente", "coro")
        if SLOW:
            agreed("the library in about 2 s, as before, no MORE", no_more(got.get("NONE")) and 1500 <= got["NONE"][1] <= 4000, got.get("NONE"))
        else:
            agreed("all at once, no MORE", no_more(got.get("NONE")) and got["NONE"][1] < 2000, got.get("NONE"))
        say(f"=== {'all as agreed' if not wrong else 'not as agreed: ' + '; '.join(wrong)}")
        return_code = 0 if not wrong else 1
    except (pr.Wrong, pr.Unseen) as error:
        say(f"stopped: {type(error).__name__}: {error}")
        pr.picture("probe-stopped")
    finally:
        try:
            keep_log()
        except subprocess.TimeoutExpired:
            pass
    sys.exit(return_code)


if __name__ == "__main__":
    main()
