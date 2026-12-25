#!/usr/bin/env python3
"""Only for this branch, and gone from its end: apps_index.py <folder>. Looks through F-Droid for apps to try myGlass with, and
says of each what its icon is, which actions and widgets it has, and which file it is: apps.json, apps.txt, and the pictures of
the old icons."""
import concurrent.futures
import hashlib
import json
import os
import pathlib
import re
import subprocess
import sys
import urllib.request
import zipfile

sys.path.insert(0, str(pathlib.Path(__file__).parent / "../tools/fdroid"))
import make_list

OUT = pathlib.Path(sys.argv[1])
AAPT = max(pathlib.Path(os.environ["ANDROID_HOME"], "build-tools").glob("[0-9]*/aapt2"), key=lambda path: [int(n) for n in re.findall(r"\d+", path.parent.name)])
REPOS = ["https://ftp.fau.de/fdroid/repo", "https://mirror.fcix.net/fdroid/repo", "https://f-droid.org/repo"]
A = "http://schemas.android.com/apk/res/android:"

NAMED = """
org.breezyweather cz.martykan.forecastie org.woheller69.weather org.woheller69.omweather com.ominous.quickweather org.thosp.yourlocalweather
de.kaffeemitkoffein.tinyweatherforecastgermany co.prestosole.clima com.davidtakac.bura net.gitsaibot.af com.kolakek.pimiwidget org.secuso.privacyfriendlyweather
org.billthefarmer.notes org.billthefarmer.diary com.philkes.notallyx com.omgodse.notally io.github.quillpad org.fossify.notes it.niedermann.owncloud.notes net.gsantner.markor
com.maltaisn.notes.sync com.nononsenseapps.notepad org.secuso.privacyfriendlynotes com.simplemobiletools.notes.pro org.kore.kolabnotes.android com.orgzly com.orgzlyrevived
org.fossify.calendar ws.xsoh.etar org.andstatus.todoagenda cat.mvmike.minimalcalendarwidget com.simplemobiletools.calendar.pro ca.rmen.android.frenchcalendar com.dosse.clock31
org.tasks org.dmfs.tasks at.techbee.jtx com.simplemobiletools.contacts.pro nl.mpcjanssen.simpletask org.openintents.shopping org.secuso.privacyfriendlytodolist com.secuso.privacyFriendlyCodeScanner
org.oxycblt.auxio com.poupa.vinylmusicplayer org.gateshipone.odyssey io.github.muntashirakon.Music org.fossify.musicplayer player.phonograph.plus com.mardous.booming
ch.blinkenlights.android.vanilla com.kabouzeid.gramophone org.gateshipone.malp com.simplemobiletools.musicplayer com.github.andreyasadchy.xtra
org.isoron.uhabits com.shub39.grit io.github.friesi23.mhabit com.samco.trackandgraph com.razeeman.util.simpletimetracker com.willbsp.habits com.zavedahmad.yaHabit
io.homeassistant.companion.android.minimal de.danoeh.antennapod org.schabi.newpipe com.forrestguice.suntimeswidget com.minar.birday me.hackerchick.catima
me.zhanghai.android.files com.beemdevelopment.aegis de.markusfisch.android.binaryeye com.jmstudios.redmoon org.connectbot com.ghostsq.commander com.nononsenseapps.feeder
de.schildbach.oeffi com.darshancomputing.BatteryIndicatorPro com.github.premnirmal.tickerwidget com.w2sv.wifiwidget net.justdave.nwsweatheralertswidget
org.fossify.gallery org.fossify.clock org.fossify.contacts org.fossify.phone org.fossify.messages org.fossify.filemanager org.fossify.voicerecorder org.fossify.paint org.fossify.launcher
com.simplemobiletools.gallery.pro com.simplemobiletools.clock com.simplemobiletools.dialer com.simplemobiletools.draw.pro com.simplemobiletools.flashlight com.simplemobiletools.applauncher
com.keylesspalace.tusky fr.gouv.etalab.mastodon com.fsck.k9 at.bitfire.davdroid com.aurora.store org.fdroid.fdroid org.fdroid.basic app.fedilab.nitterizeme
de.dennisguse.opentracks net.osmand.plus app.organicmaps com.nutomic.syncthingandroid com.github.catfriend1.syncthingandroid org.kde.kdeconnect_tp
com.kunzisoft.keepass.libre com.artifex.mupdf.viewer.app com.artifex.mupdf.mini.app org.sufficientlysecure.viewer com.amaze.filemanager
com.vrem.wifianalyzer com.emanuelef.remote_capture com.termux org.mozilla.fennec_fdroid us.spotco.fennec_dos org.jitsi.meet com.ichi2.anki
org.totschnig.myexpenses com.money.manager.ex protect.card_locker protect.budgetwatch org.gnucash.android com.github.jameshnsears.quoteunquote com.byterdevs.rsswidget
uk.co.yahoo.p1rpp.secondsclock systems.sieber.fsclock com.kazufukurou.nanji org.jarsi.devicewatch com.easwareapps.transparentwidget ch.tiim.markdown_widget
net.fabiszewski.ulogger org.moire.opensudoku com.serwylo.lexica org.secuso.privacyfriendlysudoku com.jwetherell.heart_rate_monitor
ru.meefik.linuxdeploy com.simplemobiletools.camera net.sourceforge.opencamera org.woheller69.gpscockpit com.uberspot.a2048 org.petero.droidfish name.boyle.chris.sgtpuzzles
de.rampro.activitydiary com.brouken.player org.videolan.vlc is.xyz.mpv eu.siacs.conversations org.thoughtcrime.securesms com.nextcloud.client it.feio.android.omninotes.foss
ryey.easer com.termux.widget com.flx_apps.digitaldetox org.eehouse.android.xw4 com.gelakinetic.mtgfam org.kiwix.kiwixmobile org.ligi.passandroid ryey.flock
""".split()


def runs(version, most):
    """Whether the emulators can have it: a processor of 64 bits of the family of a computer, Android 15 and 17."""
    manifest = version.get("manifest") or {}
    sdk, native = manifest.get("usesSdk") or {}, manifest.get("nativecode")
    return (sdk.get("targetSdkVersion", 1) >= 24 and sdk.get("minSdkVersion", 1) <= 35 and (manifest.get("maxSdkVersion") or 99) >= 37
            and (not native or "x86_64" in native) and version["file"]["size"] <= most)


def aapt(*args):
    return subprocess.run([AAPT, *map(str, args)], capture_output=True, timeout=120, encoding="utf-8", errors="replace").stdout


def tree(text):
    """What aapt2 prints of a file in XML: {tag, its attributes, what is in it}."""
    top = {"tag": "", "has": {}, "in": []}
    path = [(-1, top)]
    for line in text.splitlines():
        body = line.lstrip()
        deep = len(line) - len(body)
        if body.startswith("E: "):
            while path[-1][0] >= deep:
                path.pop()
            node = {"tag": body[3:].split(" (")[0], "has": {}, "in": []}
            path[-1][1]["in"].append(node)
            path.append((deep, node))
        elif body.startswith("A: "):
            name, _, value = body[3:].partition("=")
            name = re.sub(r"\(0x[0-9a-f]+\)$", "", name).replace(A, "")
            raw = re.match(r'"(.*?)"(?: \(Raw: .*\))?$', value)
            while path[-1][0] >= deep:
                path.pop()
            path[-1][1]["has"][name] = raw[1] if raw else value
    return top


def every(node, tag):
    for one in node["in"]:
        if one["tag"] == tag:
            yield one
        yield from every(one, tag)


class App:
    def __init__(self, apk):
        self.apk = apk
        self.manifest = tree(aapt("dump", "xmltree", "--file", "AndroidManifest.xml", apk))
        self.ids, self.names = {}, {}
        entries = None
        for line in aapt("dump", "resources", apk).splitlines():
            head = re.match(r"\s+resource (0x[0-9a-f]+) (\S+)", line)
            if head:
                entries = self.ids[head[1]] = self.names[head[2]] = []
                continue
            one = re.match(r"\s+\(([^)]*)\) (.*)", line)
            if one and entries is not None:
                entries.append((one[1], one[2]))

    def files(self, ref, depth=0):
        """The files that a resource is, for each kind of screen: [(which, file)], or what it is if it isn't a file."""
        ref = (ref or "").lstrip("@")
        entries = self.ids.get(ref) or self.names.get(ref) or []
        found = []
        for which, value in entries:
            file = re.match(r"\(file\) (\S+)", value)
            if file:
                found.append((which, file[1]))
            elif value.startswith("@") and depth < 5:
                found += [(which, file) for _, file in self.files(value.split()[0], depth + 1)] or [(which, value)]
            else:
                found.append((which, value))
        return found

    def xml(self, file):
        top = tree(aapt("dump", "xmltree", "--file", file, self.apk))
        return top["in"][0] if top["in"] else top

    def kind(self, ref):
        """What an icon is: adaptive, with a drawing in one colour or not, or the root of its XML, or a picture."""
        files = self.files(ref)
        kinds = []
        for which, file in files:
            if file.endswith(".xml"):
                root = self.xml(file)
                kinds.append((which, root["tag"], sorted({one["tag"] for one in root["in"]})))
            else:
                kinds.append((which, file.rpartition(".")[2][:12], []))
        for which, tag, inside in kinds:
            if tag == "adaptive-icon":
                return "adaptive+mono" if "monochrome" in inside else "adaptive"
        return ",".join(sorted({tag for _, tag, _ in kinds})) or "none"


def look(package, entry, version):
    file = version["file"]
    name, sha, size = file["name"].lstrip("/"), file["sha256"], file["size"]
    apk = OUT / "apk" / f"{package}.apk"
    for repo in REPOS:
        try:
            ask = urllib.request.Request(f"{repo}/{name}", headers={"User-Agent": "fdroid-list"})
            with urllib.request.urlopen(ask, timeout=60) as answer:
                data = answer.read(size + 1)
            if hashlib.sha256(data).hexdigest() == sha:
                apk.write_bytes(data)
                break
        except OSError as error:
            why = error
    else:
        return {"package": package, "wrong": f"not downloaded: {why}"}
    app = App(apk)
    application = next(every(app.manifest, "application"), None)
    said = {"package": package, "name": make_list.said(entry["metadata"].get("name"), 50)[0], "what": make_list.said(entry["metadata"].get("summary"), 90)[0],
            "version": version["manifest"]["versionName"], "code": version["manifest"]["versionCode"], "size": size, "sha256": sha, "file": name,
            "min": version["manifest"]["usesSdk"].get("minSdkVersion"), "target": version["manifest"]["usesSdk"].get("targetSdkVersion"),
            "native": version["manifest"].get("nativecode") or []}
    label = aapt("dump", "badging", apk)
    said["label"] = (re.search(r"application-label-it:'([^']*)'", label) or re.search(r"application-label:'([^']*)'", label) or [None, ""])[1]
    icon, launchers, shortcuts = application["has"].get("icon"), [], None
    for activity in [*every(application, "activity"), *every(application, "activity-alias")]:
        for filter in every(activity, "intent-filter"):
            if any(one["has"].get("name") == "android.intent.category.LAUNCHER" for one in every(filter, "category")) and activity["has"].get("enabled") != "false":
                launchers.append((activity["has"].get("name"), activity["has"].get("icon")))
                break
        for meta in every(activity, "meta-data"):
            if meta["has"].get("name") == "android.app.shortcuts":
                shortcuts = meta["has"].get("resource")
    said["launchers"] = len(launchers)
    own = launchers[0][1] if launchers and launchers[0][1] else icon
    said["icon"] = app.kind(own)
    said["iconFiles"] = app.files(own)[:12]
    if "adaptive" not in said["icon"]:
        pictures = [file for _, file in app.files(own) if file.rpartition(".")[2] in ("png", "webp")]
        with zipfile.ZipFile(apk) as zip:
            sizes = {one: zip.getinfo(one).file_size for one in pictures if one in zip.namelist()}
            if sizes:
                best = max(sizes, key=sizes.get)
                (OUT / "icons" / f"{package}.{best.rpartition('.')[2]}").write_bytes(zip.read(best))
    if shortcuts:
        listed = []
        for _, file in app.files(shortcuts)[:1]:
            if file.endswith(".xml"):
                for one in every({"in": [app.xml(file)]}, "shortcut"):
                    labels = app.files(one["has"].get("shortcutShortLabel"))
                    listed.append({"icon": app.kind(one["has"].get("icon")) if one["has"].get("icon") else "none", "label": str(next((text for which, text in labels if which == ""), labels[:1]))[:60],
                                   "off": one["has"].get("enabled") == "false"})
        said["actions"] = listed
    widgets = []
    for receiver in every(application, "receiver"):
        for meta in every(receiver, "meta-data"):
            if meta["has"].get("name") != "android.appwidget.provider":
                continue
            for which, file in app.files(meta["has"].get("resource")):
                if not file.endswith(".xml"):
                    continue
                has = app.xml(file)["has"]
                widgets.append({"name": receiver["has"].get("name"), "on": which, "off": receiver["has"].get("enabled", ""),
                                **{key: has[key] for key in ("minWidth", "minHeight", "targetCellWidth", "targetCellHeight", "resizeMode", "widgetFeatures", "widgetCategory") if key in has},
                                "configure": has.get("configure", ""), "preview": "layout" if "previewLayout" in has else "image" if "previewImage" in has else "none"})
    said["widgets"] = widgets
    words = (b"requestPinShortcut", b"requestPinAppWidget", b"setDynamicShortcuts", b"addDynamicShortcuts", b"pushDynamicShortcut", b"createShortcutResultIntent", b"CREATE_SHORTCUT")
    with zipfile.ZipFile(apk) as zip:
        code = [zip.read(one) for one in zip.namelist() if one.endswith(".dex")]
    said["code"] = said["code"]
    said["calls"] = [word.decode() for word in words if any(word in one for one in code)]
    if any(one["has"].get("name") == "android.intent.action.CREATE_SHORTCUT" for one in every(application, "action")):
        said["calls"].append("offers CREATE_SHORTCUT")
    apk.unlink()
    return said


def line(one):
    if one.get("wrong"):
        return f"{one['package']}  -- {one['wrong']}"
    parts = [f"{one['package']}  “{one['label'] or one['name']}”  {one['version']} ({one['code']})  {one['size'] / 1e6:.1f} MB  min {one['min']} target {one['target']}  {','.join(one['native'])}  ICON {one['icon']}"]
    parts.append(f"    {one['what']}")
    if one.get("actions"):
        parts.append("    ACTIONS " + "; ".join(f"{a['label']} [{a['icon']}{' off' if a['off'] else ''}]" for a in one["actions"]))
    if one.get("calls"):
        parts.append("    CALLS " + " ".join(one["calls"]))
    for widget in one.get("widgets", []):
        parts.append("    WIDGET " + " ".join(f"{key}={value}" for key, value in widget.items() if value))
    return "\n".join(parts)


def main():
    for folder in ("apk", "icons"):
        (OUT / folder).mkdir(parents=True, exist_ok=True)
    data = make_list.index()
    now = data["repo"]["timestamp"]
    chosen, lost = {}, []

    def newest(app, most):
        return max((one for one in (app.get("versions") or {}).values() if one["manifest"].get("versionCode") and runs(one, most)), key=lambda one: one["manifest"]["versionCode"], default=None)

    for package in dict.fromkeys(NAMED):
        app = data["packages"].get(package)
        version = app and newest(app, 90_000_000)
        if version:
            chosen[package] = version
        else:
            newest_of_all = max((app.get("versions") or {}).values(), key=lambda one: one["manifest"]["versionCode"]) if app else None
            lost.append(f"{package}: {'not there' if not app else 'no version for the emulators: ' + json.dumps({key: newest_of_all['manifest'].get(key) for key in ('versionName', 'usesSdk', 'nativecode')}) + str(newest_of_all['file']['size'])}")
    small = [(make_list.known(package, app, now), package, version) for package, app in data["packages"].items()
             if package not in chosen and make_list.said(app["metadata"].get("name"), 50)[0] and (version := newest(app, 3_500_000))]
    small.sort(key=lambda one: (-one[0], one[1]))
    # The ones whose icon is likely an old one: made for an Android before the icons in two layers, or little after.
    old = [one for one in small if one[2]["manifest"]["usesSdk"].get("targetSdkVersion", 1) <= 30]
    print(f"{len(chosen)} by name, {len(small)} small ones, {len(old)} of them for an old Android", flush=True)
    for _, package, version in old[:520]:
        chosen[package] = version
    found = []
    with concurrent.futures.ThreadPoolExecutor(6) as pool:
        tasks = {pool.submit(look, package, data["packages"][package], version): package for package, version in chosen.items()}
        for at, task in enumerate(concurrent.futures.as_completed(tasks)):
            try:
                found.append(task.result())
            except Exception as error:
                found.append({"package": tasks[task], "wrong": f"{type(error).__name__}: {error}"})
            if at % 50 == 0:
                print(at, flush=True)
    order = {package: at for at, package in enumerate(chosen)}
    found.sort(key=lambda one: order[one["package"]])
    (OUT / "apk").rmdir()
    (OUT / "apps.json").write_text(json.dumps(found, indent=1, ensure_ascii=False))
    (OUT / "apps.txt").write_text("\n".join(map(line, found)) + "\n\nLOST\n" + "\n".join(lost) + "\n")
    print(f"{len(found)} looked at, {sum(bool(one.get('wrong')) for one in found)} went wrong")


if __name__ == "__main__":
    main()
