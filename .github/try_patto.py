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


def asks(way, words, within=50):
    """The probe started for [way] and [words]: what it heard, once it says it is done."""
    run = str(next(runs))
    tm.mark(f"probe {run}: {way}")
    adb("shell", "am", "start", "-W", "-n", f"{APP}/.probe.Probe", "--es", "run", run, "--es", "words", words, "--es", "way", way)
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
