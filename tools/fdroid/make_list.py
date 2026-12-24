#!/usr/bin/env python3
"""Makes the list of the apps of F-Droid that the search offers to download: python3 make_list.py [file] [index]

The search has no way to the network, so the list is inside the APK: app/src/main/assets/fdroid.tsv. The workflow
"F-Droid list" runs this and leaves the file on the branch ci/fdroid-list. With [index], an index-v2.json already
here, nothing is downloaded.

Each line is made of fields with a tab between them, those that are empty at its end left out:
  F-Droid   the day of the index
  a line for each category: its name, and its name in Italian if it has another one
  an empty line
  a line for each app: package, name, name in Italian, what it is, what it is in Italian, categories (which lines
  above, from 0, with a comma), the first Android it runs on, if that is after the first of myGlass
What is in Italian is there only when it is not the same. First come the apps that more people know, as far as the
index can tell: see known(). The same index always gives the same file.
"""
import datetime
import hashlib
import http.client
import json
import pathlib
import re
import sys
import time
import unicodedata
import urllib.request

REPO = "https://f-droid.org/repo"
# Mirrors that F-Droid's own app has: the index is too much for f-droid.org on some days. Whoever sends it, it has to be
# the one that entry.json declares, and that comes from f-droid.org.
MIRRORS = ["https://ftp.fau.de/fdroid/repo", "https://plug-mirror.rcac.purdue.edu/fdroid/repo", "https://mirror.fcix.net/fdroid/repo"]
OUT = pathlib.Path(__file__).parent / "../../app/src/main/assets/fdroid.tsv"
# The seconds that one of them has.
PATIENCE = 120
# The first Android of myGlass (minSdk in app/build.gradle.kts), and the oldest one an app can be made for and still be
# installed by the Android of today (MIN_INSTALLABLE_TARGET_SDK in its PackageManagerService).
FIRST, TARGET = 33, 24
# Phones of today run nothing else.
PHONES = {"arm64-v8a"}
# What an app that is looked after has in the index, any of the names of each.
LINKS = ("webSite",), ("changelog",), ("donate", "liberapay", "openCollective")
# An app beside another, for who wants to try what comes next.
TRIAL = re.compile(r"\.(alpha|beta|debug|dev|nightly)")
PACKAGE = re.compile(r"[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z0-9_]+)+")


def download(repo, name, most):
    """All of a file, that must be no more than [most] bytes and arrive in time."""
    until = time.monotonic() + PATIENCE
    ask = urllib.request.Request(f"{repo}/{name}", headers={"User-Agent": "fdroid-list"})
    data = bytearray()
    with urllib.request.urlopen(ask, timeout=20) as answer:
        while part := answer.read(1 << 16):
            data += part
            if len(data) > most or time.monotonic() > until:
                raise OSError(f"{len(data)} bytes in {PATIENCE + time.monotonic() - until:.0f} seconds, given up")
    return bytes(data)


def index():
    """The index that entry.json declares, from the first that has that very one."""
    declared = json.loads(download(REPO, "entry.json", 1 << 20))["index"]
    name = declared["name"].lstrip("/")
    if not re.fullmatch(r"[A-Za-z0-9._-]+", name):
        sys.exit(f"entry.json names a strange index: {name!r}")
    print(f"entry.json: {name} is {declared['size']} bytes, sha256 {declared['sha256']}", flush=True)
    for repo in [REPO, *MIRRORS]:
        try:
            data = download(repo, name, declared["size"])
        except (OSError, http.client.HTTPException) as error:
            print(f"{repo}: {error}", flush=True)
            continue
        if hashlib.sha256(data).hexdigest() == declared["sha256"]:
            print(f"{repo}: {name} is the one that entry.json says", flush=True)
            return json.loads(data)
        print(f"{repo}: another {name}, {len(data)} bytes", flush=True)
    sys.exit("Nobody has the index")


def clean(text, most):
    """One line, of characters that are seen: nothing that could end a field, or turn round the text after it."""
    seen = (" " if c.isspace() else c for c in str(text) if c.isspace() or unicodedata.category(c)[0] != "C")
    text = " ".join("".join(seen).split())
    return text if len(text) <= most else text[:most - 1].rstrip() + "…"


def said(texts, most):
    """A text in English, and in Italian if it is another one."""
    texts = {language: clean(text, most) for language, text in (texts or {}).items()}
    english = next((texts[l] for l in ("en-US", "en", "en-GB") if texts.get(l)), None) or next((t for t in texts.values() if t), "")
    italian = next((texts[l] for l in ("it", "it-IT") if texts.get(l)), "")
    return english, "" if italian == english else italian


def runs(version):
    """Whether a phone with Android 13 or later can have this version."""
    manifest = version.get("manifest") or {}
    sdk, native = manifest.get("usesSdk") or {}, manifest.get("nativecode")
    last = manifest.get("maxSdkVersion") or FIRST
    return last >= FIRST and sdk.get("targetSdkVersion", 1) >= TARGET and (not native or bool(PHONES & set(native)))


def known(package, app, now):
    """How well known an app may be. The index does not say how many people download it; but the apps of many people
    have been there for years, and have a page where volunteers translate them, a site, a changelog and a way to give
    them money. In how many languages they are says less: a machine makes those too. One that is only for trying what
    comes next goes after the app itself, and one that has not changed for three years counts for a quarter."""
    about, year = app["metadata"], 365 * 24 * 3600 * 1000
    languages = set().union(*(about.get(text) or {} for text in ("name", "summary", "description")))
    points = min((now - about.get("added", now)) / year, 5) + min(len(languages), 40) / 10
    points += 5 * bool(about.get("translation")) + 2 * sum(any(about.get(link) for link in links) for links in LINKS)
    points -= bool(TRIAL.fullmatch(package, package.rfind(".")))
    return points / 4 if now - about.get("lastUpdated", 0) > 3 * year else points


def main():
    out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else OUT
    data = json.loads(pathlib.Path(sys.argv[2]).read_bytes()) if len(sys.argv) > 2 else index()
    day = datetime.datetime.fromtimestamp(data["repo"]["timestamp"] / 1000, datetime.timezone.utc).date()

    names = {id: said((of or {}).get("name") or {"en-US": id}, 40) for id, of in data["repo"].get("categories", {}).items()}
    order = {id: at for at, id in enumerate(sorted(names))}
    apps, left = [], dict.fromkeys(("no name", "not for these phones", "not safe for work"), 0)
    for package, app in sorted(data["packages"].items(), key=lambda one: (-known(*one, data["repo"]["timestamp"]), one[0])):
        about = app.get("metadata") or {}
        name, name_it = said(about.get("name"), 50)
        good = [version for version in (app.get("versions") or {}).values() if runs(version)]
        if not name or not PACKAGE.fullmatch(package):
            left["no name"] += 1
        elif not good:
            left["not for these phones"] += 1
        elif all("NSFW" in (version.get("antiFeatures") or {}) for version in good):
            # F-Droid's own app does not show these either, unless it is told to.
            left["not safe for work"] += 1
        else:
            line, line_it = said(about.get("summary"), 90)
            kinds = ",".join(str(at) for at in sorted(order[id] for id in about.get("categories") or [] if id in order))
            first = min((version["manifest"]["usesSdk"].get("minSdkVersion", 1) for version in good))
            apps.append((package, name, name_it, line, line_it, kinds, str(first) if first > FIRST else ""))

    lines = [("F-Droid", day.isoformat()), *(names[id] for id in sorted(names)), ("",), *apps]
    text = "".join("\t".join(fields).rstrip("\t") + "\n" for fields in lines)
    out.write_text(text, encoding="utf-8", newline="\n")
    size = len(text.encode())
    print(f"{out}: {len(apps)} apps, {len(names)} categories, {size} bytes, index of {day}. Left out: "
          + ", ".join(f"{count} {why}" for why, count in left.items()))
    print("The first: " + ", ".join(app[1] for app in apps[:60]))
    if len(apps) < 2000:
        sys.exit("Too few apps: is the index still made the same way?")


if __name__ == "__main__":
    main()
