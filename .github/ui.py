#!/usr/bin/env python3
"""ui.py tap|hold "text" ["other text"...]: touches the first thing on the emulator's screen with that text.
ui.py has "text" ["other text"...]: only says whether one of them is there.
ui.py settle seconds: waits for Android to be calm, no longer than that.
ui.py cutout: gives the emulator the cutout of its phone, and its status bar.

preview-release.py uses its functions."""
import html
import re
import subprocess
import sys
import time


def adb(*args, binary=False, **more):
    if not binary:
        more.update(encoding="utf-8", errors="replace")
    return subprocess.run(["adb", *args], capture_output=True, timeout=60, **more).stdout


def dump():
    """All that uiautomator says of what is on the screen: for each thing, a dictionary of what it says of it."""
    # The last dump goes first: when the screen never rests there is no new one, and the old one must not be read.
    xml = adb("shell", "rm -f /sdcard/ui.xml; uiautomator dump /sdcard/ui.xml > /dev/null 2>&1; cat /sdcard/ui.xml")
    for node in re.findall(r"<node [^>]*>", xml):
        yield {key: html.unescape(value) for key, value in re.findall(r' ([\w-]+)="([^"]*)"', node)}


def nodes():
    for node in dump():
        yield {node.get("text", ""), node.get("content-desc", "")} - {""}, list(map(int, re.findall(r"\d+", node.get("bounds", ""))))


def settle(most):
    """Waits for Android to finish what it has to do after it starts, or after an app is installed: meanwhile its own
    apps hang, and their windows cover ours."""
    def times():
        return [int(n) for n in adb("shell", "head -n 1 /proc/stat").split()[1:9]]

    begun, calm, busy, last = time.monotonic(), 0, 1.0, times()
    while calm < 3 and time.monotonic() - begun < most:
        time.sleep(3)
        now = times()
        spent = [b - a for a, b in zip(last, now)]
        # The fourth and the fifth are the time with nothing to do, and that waiting for the disk.
        busy = 1 - (spent[3] + spent[4]) / sum(spent) if len(spent) == 8 and sum(spent) > 0 else 1.0
        calm, last = calm + 1 if busy < 0.2 else 0, now
    print(f"{'Calm' if calm == 3 else 'Still busy'} after {time.monotonic() - begun:.0f} s: {busy:.0%} of the processor", flush=True)


# How high the status bar of this phone is at least, in pixels, with the cutout in it: without one it has some 60.
BAR = 100


def bar():
    """How high the status bar is, in pixels, or 0 if Android doesn't say."""
    said = re.search(r"statusBars m?[Ff]rame=\[0,0\]\[\d+,(\d+)\]", adb("shell", "dumpsys window | grep statusBars"))
    return int(said[1]) if said else 0


def cutout():
    """The cutout of this phone, and with it how high its status bar is: under a low one every Home has other cells. The
    emulator tells Android by itself as soon as it has started, and it is lost if `adb root` closes adb just then. Said
    here, the bar may look for the cutout before there is one, and stay low with its clock cut. It looks again when it is
    told of its own half again, and with Android 17 only when something of Android itself changes: here the gestures at
    the bottom, which every run wants. If that is of no use it has neither, and is low but whole."""
    phone, system = (f"com.android.{part}.emulation.pixel_7" for part in ("internal", "systemui"))
    again = (system, "com.android.internal.systemui.navbar.gestural")
    adb("shell", f"cmd overlay enable-exclusive --category {phone}")
    for times in range(1, 5):
        time.sleep(1)
        for one in again:
            adb("shell", f"cmd overlay enable-exclusive --category {one}")
        time.sleep(1)
        high, end = bar(), time.monotonic() + 3
        while 0 < high < BAR and time.monotonic() < end:
            time.sleep(0.5)
            high = bar()
        if high >= BAR or not high:
            break
        for one in again:
            adb("shell", f"cmd overlay disable {one}")
    print(f"The status bar is {high or '?'} px high, asked {times} times", flush=True)
    if high < BAR:
        print(f"::warning title=Status bar::It is {high or '?'} px high, and a phone with a cutout has {BAR} or more: every Home here "
              "has other cells, and its pictures are not to be laid beside those of another run", flush=True)


def main():
    how, wanted = sys.argv[1], sys.argv[2:]
    if how == "settle":
        return settle(float(wanted[0]))
    if how == "cutout":
        return cutout()
    seen = list(nodes())
    for text in wanted:
        for names, box in seen:
            if len(box) == 4 and any(text.lower() == n.lower() for n in names):
                x, y = (box[0] + box[2]) // 2, (box[1] + box[3]) // 2
                if how != "has":
                    adb("shell", "input", "swipe", *map(str, (x, y, x, y)), "4000" if how == "hold" else "60")
                print(f"{how} {text} at {x},{y}")
                sys.exit(0)
    print("not found:", wanted, "among", sorted(n for names, _ in seen for n in names)[:80])
    sys.exit(1)


if __name__ == "__main__":
    main()
