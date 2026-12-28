#!/usr/bin/env python3
"""Makes the list of the apps of F-Droid that the search offers to download, and the icons of the first of them:
python3 make_list.py [folder] [index]

The search has no way to the network, so they are inside the APK: app/src/main/assets/fdroid.tsv and fdroid-icons.pack.
Whose each icon is, and under which license, is in licenses/F-Droid-icons.tsv. The workflow "F-Droid list" runs this and
leaves the three files on the branch ci/fdroid-list. With [folder] all three are written there, and without it where they
are in the repository. With [index], an index-v2.json already here, the index is not downloaded; the icons are.

Each line of the list is made of fields with a tab between them, those that are empty at its end left out:
  F-Droid   the day of the index
  a line for each category: its name, and its name in Italian if it has another one
  an empty line
  a line for each app: package, name, name in Italian, what it is, what it is in Italian, categories (which lines
  above, from 0, with a comma), the first Android it runs on, if that is after the first of myGlass
What is in Italian is there only when it is not the same. First come the apps that more people know, as far as the
index can tell: see known(). The same index always gives the same file.

The icons are those of the first ICONS apps of the list, for those that have one: WebP pictures SIDE pixels wide, with
their transparency, one after the other. Before them there is an index in text, made in the same way as the list:
  F-Droid icons   the day of the index, how many pixels wide they are
  a line for each icon, in the order of the pictures: package, how many bytes its picture takes, the license of its app
  an empty line
An icon is of its app, under the license of its app: one whose app has assets that are not free (NonFreeAssets) is left
out, and the app keeps its letter. F-Droid-icons.tsv has a line for each icon and for each of those: package, license of
the app, where its source is, and where the icon was taken, or that it was left out. Making the pictures takes Pillow, as
requirements.txt has it. How many MB they are comes at the end, also for fewer of them, so that ICONS can be chosen.
"""
import concurrent.futures
import datetime
import hashlib
import http.client
import io
import json
import os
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
ASSETS = pathlib.Path(__file__).parent / "../../app/src/main/assets"
LICENSES = pathlib.Path(__file__).parent / "../../licenses"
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
# The apps that carry their icon, from the first of the list: nearly every search ends among them, and the others keep
# their letter. Their icons were 6.8 MB on 26 December 2026; the APK of 0.6.0 was 5.1 MB, and more than 8 MB of them is
# asked of the owner of myGlass first. With ICONS in the environment they are as many as it says, only to measure.
ICONS = 3500
# 40 dp, as large as a row of the search draws an icon, on a phone of 2.8 pixels a dp; and how fine the WebP is.
SIDE, QUALITY = 112, 80
# A picture that is larger, in pixels on a side or in bytes, is no icon: it is not opened.
LARGEST, HEAVIEST = 4096, 8 << 20
# How many icons come at the same time, each from the first that has it.
TOGETHER = 8
# What the licenses say of an app whose icon is left out because F-Droid says that its assets are not free.
UNFREE = "left out (NonFreeAssets)"
# A file of the repository, as the index names it: no other place, and no way out of it.
FILE = re.compile(r"[A-Za-z0-9_=+-][A-Za-z0-9._=+-]*(/[A-Za-z0-9_=+-][A-Za-z0-9._=+-]*)*")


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


def fetch(entry):
    """A file that the index declares, from the first that has that very one; None if nobody does."""
    name = str(entry["name"]).lstrip("/")
    if not FILE.fullmatch(name) or entry["size"] > HEAVIEST:
        return None
    for repo in [REPO, *MIRRORS]:
        try:
            data = download(repo, name, entry["size"])
        except (OSError, http.client.HTTPException):
            continue
        if hashlib.sha256(data).hexdigest() == entry["sha256"]:
            return data
    return None


def picture(data):
    """An icon as the search draws it: as large as it fits in a square of SIDE pixels, in the middle, as a WebP with its
    transparency. None if it is not a picture: what comes from the network may be anything."""
    from PIL import Image
    try:
        with Image.open(io.BytesIO(data)) as image:
            if not 0 < image.width * image.height <= LARGEST * LARGEST:
                return None
            image = image.convert("RGBA")
        k = SIDE / max(image.size)
        small = image.resize((max(1, round(image.width * k)), max(1, round(image.height * k))), Image.Resampling.LANCZOS)
        square = Image.new("RGBA", (SIDE, SIDE))
        square.paste(small, ((SIDE - small.width) // 2, (SIDE - small.height) // 2))
        out = io.BytesIO()
        square.save(out, "WEBP", quality=QUALITY, method=6)
        return out.getvalue()
    except Exception:
        return None


def icon_of(about):
    """The file of the icon of an app, as the index declares it: in English, or in the first language that has one."""
    icons = about.get("icon") or {}
    for language in ("en-US", "en", *sorted(icons)):
        entry = icons.get(language)
        if isinstance(entry, dict) and isinstance(entry.get("name"), str) and isinstance(entry.get("sha256"), str) \
                and isinstance(entry.get("size"), int):
            return entry
    return None


def made(entry):
    """The picture of an icon, or why there is none."""
    data = fetch(entry)
    if data is None:
        return "not downloaded", None
    small = picture(data)
    return ("not a picture", None) if small is None else ("", small)


def owner(package, about, icon):
    """What the licenses say of the icon of an app: its package, the license of the app, where its source is, and where
    the icon was taken, or why it was left out."""
    return package, clean(about.get("license") or "", 60) or "unknown", clean(about.get("sourceCode") or "", 300), icon


def icons(day, firsts):
    """The icons of the [firsts] apps: the file with them, the lines that say whose each one is, and what is left out. As
    many as there are wanted, the MB that it would be with fewer of them. Those whose assets are not free are in the
    licenses too, as left out."""
    left = {why: [] for why in ("no icon", "assets that are not free", "not downloaded", "not a picture")}
    asked, owned = [], {}
    for package, about, free in firsts:
        entry = icon_of(about)
        if not free:
            left["assets that are not free"].append(package)
            owned[package] = owner(package, about, UNFREE)
        elif entry is None:
            left["no icon"].append(package)
        else:
            asked.append((package, about, entry))
    with concurrent.futures.ThreadPoolExecutor(TOGETHER) as pool:
        pictures = list(pool.map(lambda one: made(one[2]), asked))
    lines, data, sizes = [], [], {}
    for (package, about, entry), (why, small) in zip(asked, pictures):
        if why:
            left[why].append(package)
            continue
        owned[package] = owner(package, about, REPO + "/" + entry["name"].lstrip("/"))
        lines.append((package, str(len(small)), owned[package][1]))
        data.append(small)
        sizes[package] = len("\t".join(lines[-1]).encode()) + 1 + len(small)
    head = f"F-Droid icons\t{day}\t{SIDE}\n" + "".join("\t".join(line) + "\n" for line in lines) + "\n"
    pack = head.encode() + b"".join(data)
    # What the file would weigh with only the first so many apps, and how many icons it would have: an app more at each step.
    weights, weight, count = [], len(f"F-Droid icons\t{day}\t{SIDE}\n\n".encode()), 0
    for package, _, _ in firsts:
        weight += sizes.get(package, 0)
        count += package in sizes
        weights.append((weight, count))
    return pack, [owned[package] for package, _, _ in firsts if package in owned], left, weights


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
    folder = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else None
    out, packed, whose = (folder or ASSETS) / "fdroid.tsv", (folder or ASSETS) / "fdroid-icons.pack", (folder or LICENSES) / "F-Droid-icons.tsv"
    data = json.loads(pathlib.Path(sys.argv[2]).read_bytes()) if len(sys.argv) > 2 else index()
    if os.environ.get("ICONS"):
        # Only on this branch: what real_apps.py needs of an app, as the signed index says it.
        for package in ("org.fossify.calendar", "ws.xsoh.etar", "org.sufficientlysecure.localcalendar", "com.simplemobiletools.calendar.pro"):
            app = data["packages"].get(package) or {}
            for version in sorted((app.get("versions") or {}).values(), key=lambda one: -one["manifest"]["versionCode"])[:4]:
                m = version["manifest"]
                print("ROW", package, m["versionCode"], m["versionName"], version["file"]["sha256"], version["file"]["name"], version["file"]["size"], m.get("usesSdk"), m.get("nativecode"),
                      [one["name"] for one in m.get("usesPermission") or [] if "CALENDAR" in one["name"]], flush=True)
        for name in (out, packed, whose):
            name.write_bytes(b"")
        return
    day = datetime.datetime.fromtimestamp(data["repo"]["timestamp"] / 1000, datetime.timezone.utc).date()

    names = {id: said((of or {}).get("name") or {"en-US": id}, 40) for id, of in data["repo"].get("categories", {}).items()}
    order = {id: at for at, id in enumerate(sorted(names))}
    apps, firsts, left = [], [], dict.fromkeys(("no name", "not for these phones", "not safe for work"), 0)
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
            firsts.append((package, about, not any("NonFreeAssets" in (version.get("antiFeatures") or {}) for version in good)))

    lines = [("F-Droid", day.isoformat()), *(names[id] for id in sorted(names)), ("",), *apps]
    text = "".join("\t".join(fields).rstrip("\t") + "\n" for fields in lines)
    out.write_text(text, encoding="utf-8", newline="\n")
    size = len(text.encode())
    print(f"{out}: {len(apps)} apps, {len(names)} categories, {size} bytes, index of {day}. Left out: "
          + ", ".join(f"{count} {why}" for why, count in left.items()))
    print("The first: " + ", ".join(app[1] for app in apps[:60]))
    if len(apps) < 2000:
        sys.exit("Too few apps: is the index still made the same way?")

    wanted = int(os.environ.get("ICONS") or ICONS)
    pack, owners, left, weights = icons(day, firsts[:wanted])
    packed.write_bytes(pack)
    whose.write_text("".join("\t".join(line) + "\n" for line in [("package", "license", "source", "icon"), *owners]), encoding="utf-8", newline="\n")
    print(f"{whose}: whose each icon is")
    print(f"{packed}: {sum(row[3] != UNFREE for row in owners)} icons of the first {len(weights)} apps. Left out: " + ", ".join(f"{len(some)} {why}" for why, some in left.items()))
    for why, some in left.items():
        if some:
            print(f"  {why}: " + ", ".join(some[:20]) + (", …" if len(some) > 20 else ""))
    if os.environ.get("ICONS"):
        # Only when measuring: what the index has of the first apps without an icon.
        for package in left["no icon"][:5]:
            app = data["packages"][package]
            print(f"  {package}: " + json.dumps({key: value for key, value in app["metadata"].items() if key not in ("description", "name", "summary", "screenshots")})[:600])
            print(f"    a version: " + json.dumps(next(iter(app["versions"].values())))[:600])
    for apps in sorted({*range(250, len(weights), 250), len(weights)} - {0}):
        weight, count = weights[apps - 1]
        print(f"  with the first {apps} apps there would be {count} icons, {weight / 1e6:.2f} MB")
    if len(left["not downloaded"]) > len(weights) // 20:
        sys.exit("Too many icons did not come: try again later")
    print(f"The icons are {len(pack) / 1e6:.2f} MB ({len(pack)} bytes), {SIDE} pixels wide")


if __name__ == "__main__":
    main()
