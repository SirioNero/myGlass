#!/usr/bin/env python3
"""real_apps.py <folder>: puts there the apps that the groups `apps…` of preview-release.py try the Home with, and those that
only a group that names them puts on the phone (NAMED), those that are not there yet. They are real ones, of F-Droid, and there is none of them in this repository: each is known by its version
and its SHA-256, which come from the signed index of F-Droid, and whoever sends it, it is kept only if it is that one. They
are for the emulator of the run and for nothing else, and the job that asks for them has no secrets.

Another one, or another version: its row here, with what the index says of it (tools/fdroid/make_list.py reads that)."""
import hashlib
import http.client
import os
import re
import sys
import time
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

# The package, the versionCode, the SHA-256 of the APK, and what the app is here for. Its APK runs on x86_64, and is made for
# an Android that the one of today still installs. First those with an old icon, which is one picture with an outline of its
# own: that it is one, its APK says (aapt2 dump badging).
OLD = [
    ("de.schildbach.oeffi", 140012, "ea864067f2638248d1b47a0ec23fb366060c10bec1556c4683a27129fd712e87", "a disc of two colours"),
    ("com.thirtydegreesray.openhub", 34, "418cd911a54dfdba904a1c65baf01b1b790e75ad8a9a16661e41172dd547cded", "a disc of one colour; two actions"),
    ("fr.gaulupeau.apps.InThePoche", 29, "e9e7f3e9beab6e37b77f293735f303ed3610b5eaa16083541e3768c025f66cfa", "a white tile, and a black figure"),
    ("com.utyf.pmetro", 114, "b99342f99887577ab7731a74f49b104b6aa9c0ab19edf0ad31e96186bf24a259", "a tile that goes from one red to another"),
    ("org.andstatus.todoagenda", 722, "8e55b613e035b7de62f5d1fbb3d9bd54da0ae96b1e02cdf3debd5786d0512b8a", "a tile with its drawing up to the edge; a widget with a list"),
    ("com.darshancomputing.BatteryIndicatorPro", 26025, "36823107fb05268d42d7100b97465bc39e2c442e10a6802dc037fd8d83e9c3f7", "an outline of its own, and many details; two old widgets"),
    ("com.gabm.screenrotationcontrol", 13, "a2f19e990b6aaff18d93598690cb5c3676df0e8dd8691ba65dbffc5576cee08d", "white lines, and nothing behind them"),
    ("org.droidtr.termbin", 1, "347c21bdcfe1095aa982b0e232c3f6c7daafb6a5b4b629c03ab6db5a23b73483", "a dark disc"),
    ("com.dosse.speedtest", 9, "c3056ecf5dd4a0b543a6b46f4465e0336f6d74a584118580258e053d4097114a", "a dark tile, and a dial"),
    ("com.zola.bmi", 402, "2dbd8ebe2db568014c36445a069298dcbee9b46fda019f008d2ecf2c1da68408", "a tile with a part of its drawing cut out of it"),
    ("com.google.android.diskusage", 5001, "e72150e183dd7682737a828e9b80d5c1ceb9abf2891e07c97cd3693f9d06f9c2", "an outline of its own, of a green neither light nor dark"),
    ("org.billthefarmer.notes", 142, "b2846e1055b655b7d877dde8a0584c15fb45a200cb29e17bc0c22e7d188cdc53", "a light page with lines; an action"),
    ("com.amaze.filemanager", 127, "f1a3e09ac929d5818c24a4096b955422e99a91f066c65a9f22026234471bfb6a", "a folder; four actions, each on a colour of its own"),
    ("ch.gassenarbeit.bern.your.rights", 203, "f395f335978533a86a1c0b387a13ccc9b4bba3e5d26fe4719906d05fb8b17e20", "a white tile, and black almost to its edges"),
]
# Those with an adaptive icon, some with a drawing in one colour and some without.
NEW = [
    ("de.kaffeemitkoffein.tinyweatherforecastgermany", 63, "bdb0f6165096c99dc8cafafe38021b22d985ebd8270d0c08f7b5d43cc7dfb066", "weather: three actions, four widgets"),
    ("com.omgodse.notally", 57, "545050cd6da0d5ab2b6a3c7c73e8ca26b4de8225db948fa6eb630512ffb0eb56", "notes: two actions, a widget that asks which note"),
    ("it.feio.android.omninotes.foss", 336, "394cb0dc5ea11d5913ffab9ed39a99fb76ed1c785610d044128bc7d7b14c5cda", "notes: two actions, a widget with a list that asks which"),
    ("org.fossify.notes", 13, "5a56e0e39cc488e1f3b947d3801006d3b7450ec73c67f03195c64c5fd3b6bced", "notes: two actions that it makes itself, a widget that asks how it is to be; asks the Home for a shortcut"),
    ("ws.xsoh.etar", 59, "afb086407eca4d9a093763b6563fae2e40323605c87c15b31b9cdf473a052a3f", "calendar: an action, an agenda with a list"),
    ("cat.mvmike.minimalcalendarwidget", 98, "06df3286615769dc3611147203c65b5422ef53f851cb0a4121d1e21d6557a6d1", "calendar: a month, on a dark ground that lets the wallpaper through; no icon among the apps"),
    ("org.dmfs.tasks", 82200, "7f3a1528142c8a8a0ab1ecf6b83f0620eb31cd8daa94b299149c21982e3c2f14", "tasks: a widget with a list that asks which"),
    ("org.oxycblt.auxio", 75, "c2053d36c28dbe74de40eadcd8978ec874c465ed3352bba655d4b2b364780b45", "music: an action that it makes itself, a widget of today"),
    ("ch.blinkenlights.android.vanilla", 13200, "0150f08387032ed3d5a5952dbe13646bff2878f01c2c9267e6dc32ecb8747003", "music: two actions, six old widgets"),
    ("de.danoeh.antennapod", 3130095, "61ebc5e7fba80c671e227363dd43b62ee0a1b572a5dcb66593877a9131765b95", "podcasts: four actions, a widget that asks how it is to be"),
    ("org.isoron.uhabits", 20302, "8a702f85afe83385d5fb61cbcf40536411376f64bbb1712910d4ed00182b8303", "habits: six widgets that ask which"),
    ("net.sourceforge.opencamera", 97, "4a9c6d8c98d536e8858bb15c15aa405124e4190a23fe641e6e53cbeb35a930d9", "camera: five actions, a widget of one cell"),
    ("com.w2sv.wifiwidget", 78, "a89da75eb51dd244b7b6433afe9fdc455d6342a0cd840bd7193661b1bd34f85d", "asks the Home for a widget"),
    ("com.beemdevelopment.aegis", 82, "0eecec45de0da3ff1358004b51e2960d9178551643a6ed44f6496ea9ec999c19", "passwords: an action that it makes itself; its icon has a file of its own for Android 13 and later"),
    ("io.homeassistant.companion.android.minimal", 25506, "61d96f4bcfb1f890aa10dd66dbeba55ffcdea8d98be56989360dbbffd0e81f49", "the house: six widgets that ask what to show"),
]
APPS = OLD + NEW
# Those that only the groups that name them put on the phone, and not with all the others: the calendar of the user, for the page of
# a new event (apps-calendars).
NAMED = [
    ("org.fossify.calendar", 25, "2825816d0a972bd85eb289e556221293fadecfd3179a4a2531bde6f89c6f0238", "calendar: keeps its events to itself until it is told to sync"),
    # Only to try (apps-baikal…): what brings the events of a CalDAV server into the calendar of Android.
    ("at.bitfire.davdroid", 405240100, "613c687e3e69a07509aac20daabc3a30bb6cf5bdc40cdddb77ae310f10ae7b8c", "sync: the calendars of a CalDAV server, in the calendar of Android"),
    # And the apps of notes and tasks that DAVx5 syncs with the same server (apps-baikal-notes).
    ("at.techbee.jtx", 217040013, "97c5b70c3873a02e5fd56f3ca19d49b5b8524302ba2860eeccff620ddb09d2d9", "journals, notes and tasks, synced by DAVx5"),
    ("org.tasks", 151504, "58d911ef0020e336fd9b8d5ca09f0f3fd3e4ef0e25b5cf754a4187e6f255a6db", "tasks, synced by DAVx5"),
]
BROUGHT = APPS + NAMED
# F-Droid, the mirrors that make_list.py knows too, and where it keeps the versions that are no longer the newest.
FROM = ("https://f-droid.org/repo", "https://plug-mirror.rcac.purdue.edu/fdroid/repo", "https://mirror.fcix.net/fdroid/repo",
        "https://ftp.fau.de/fdroid/repo", "https://f-droid.org/archive")
# F-Droid answers 502, or nothing, to one in five of those who ask for this much: they are asked again, after so many seconds.
PAUSES = 0, 10, 30, 60
# None of them is as large as this.
MOST = 80 << 20


def right(apk, sha256):
    return apk.exists() and hashlib.sha256(apk.read_bytes()).hexdigest() == sha256


def get(folder, package, code, sha256):
    """The APK in that folder, under the name of its package; what went wrong, or None."""
    apk, wrong = folder / f"{package}.apk", []
    if right(apk, sha256):
        return None
    for pause in PAUSES:
        time.sleep(pause)
        for repo in FROM:
            try:
                ask = urllib.request.Request(f"{repo}/{package}_{code}.apk", headers={"User-Agent": "Mozilla/5.0"})
                with urllib.request.urlopen(ask, timeout=40) as answer:
                    came = answer.read(MOST + 1)
            except (OSError, http.client.HTTPException) as error:
                wrong.append(f"{repo}: {error}")
                continue
            if hashlib.sha256(came).hexdigest() == sha256:
                apk.write_bytes(came)
                return None
            wrong.append(f"{repo}: {len(came)} bytes, with another SHA-256")
    return f"{package} {code} did not come. {'; '.join(wrong[-len(FROM):])}"


def main():
    folder = Path(sys.argv[1])
    folder.mkdir(parents=True, exist_ok=True)
    for apk in folder.iterdir():
        # Of a list that was here before this one.
        if apk.suffix == ".apk" and apk.stem not in {package for package, *_ in BROUGHT}:
            apk.unlink()
    begun = time.monotonic()
    had = sum(right(folder / f"{package}.apk", sha256) for package, _, sha256, _ in BROUGHT)
    with ThreadPoolExecutor(4) as few:
        wrong = [why for why in few.map(lambda app: get(folder, *app[:3]), BROUGHT) if why]
    size = sum(apk.stat().st_size for apk in folder.glob("*.apk")) / 1e6
    print(f"{len(BROUGHT) - len(wrong)} of {len(BROUGHT)} apps, {size:.0f} MB: {had} were here, the others took {time.monotonic() - begun:.0f} s")
    for why in wrong:
        # Not red: the groups that want them say it of their checks.
        print("::warning title=real apps::" + re.sub(r"[%\r\n]+", " ", why))
    if "GITHUB_OUTPUT" in os.environ:
        # Only a cache with all of them is kept: one of a name is never written again.
        with open(os.environ["GITHUB_OUTPUT"], "a") as file:
            file.write(f"fetched={'yes' if had < len(BROUGHT) and not wrong else 'no'}\n")


if __name__ == "__main__":
    main()
