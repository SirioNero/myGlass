#!/usr/bin/env python3
"""ui.py tap|hold "text" ["other text"...]: touches the first thing on the emulator's screen with that text."""
import re
import subprocess
import sys


def adb(*args):
    return subprocess.run(["adb", *args], capture_output=True, text=True, timeout=60).stdout


def nodes():
    adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
    for node in re.findall(r"<node [^>]*>", adb("shell", "cat", "/sdcard/ui.xml")):
        get = lambda k: (re.search(rf' {k}="([^"]*)"', node) or [None, ""])[1]
        yield {get("text"), get("content-desc")} - {""}, list(map(int, re.findall(r"\d+", get("bounds"))))


how, wanted = sys.argv[1], sys.argv[2:]
seen = list(nodes())
for text in wanted:
    for names, box in seen:
        if len(box) == 4 and any(text.lower() == n.lower() for n in names):
            x, y = (box[0] + box[2]) // 2, (box[1] + box[3]) // 2
            adb("shell", "input", "swipe", *map(str, (x, y, x, y)), "900" if how == "hold" else "60")
            print(f"{how} {text} at {x},{y}")
            sys.exit(0)
print("not found:", wanted, "among", sorted(n for names, _ in seen for n in names)[:80])
sys.exit(1)
