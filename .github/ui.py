#!/usr/bin/env python3
"""ui.py tap|hold "text" ["other text"...]: touches the first thing on the emulator's screen with that text.
ui.py has "text" ["other text"...]: only says whether one of them is there.

preview-release.py uses its functions."""
import html
import re
import subprocess
import sys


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


def main():
    how, wanted = sys.argv[1], sys.argv[2:]
    seen = list(nodes())
    for text in wanted:
        for names, box in seen:
            if len(box) == 4 and any(text.lower() == n.lower() for n in names):
                x, y = (box[0] + box[2]) // 2, (box[1] + box[3]) // 2
                if how != "has":
                    adb("shell", "input", "swipe", *map(str, (x, y, x, y)), "900" if how == "hold" else "60")
                print(f"{how} {text} at {x},{y}")
                sys.exit(0)
    print("not found:", wanted, "among", sorted(n for names, _ in seen for n in names)[:80])
    sys.exit(1)


if __name__ == "__main__":
    main()
