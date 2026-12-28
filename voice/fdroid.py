#!/usr/bin/env python3
"""fdroid.py <out>: what the index of F-Droid says today of the apps that could listen, or keep time, for myGlass; and the
APKs of two clocks for the emulator, each kept only if it has the SHA-256 that the index gives it."""
import hashlib
import json
import sys
import time
import urllib.request
from pathlib import Path

REPOS = ("https://f-droid.org/repo", "https://mirror.fcix.net/fdroid/repo", "https://ftp.fau.de/fdroid/repo",
         "https://plug-mirror.rcac.purdue.edu/fdroid/repo")
LOOK = [
    "org.woheller69.whisper", "org.woheller69.whisperplus", "ee.ioc.phon.android.speak", "com.elishaazaria.sayboard",
    "org.futo.voiceinput", "org.y20k.voxscribe", "org.scrib.transcriber", "org.stypox.dicio", "net.devemperor.dictate",
    "dev.patrickgold.florisboard", "helium314.keyboard", "org.futo.inputmethod.latin",
    "org.fossify.clock", "com.bnyro.clock", "com.best.deskclock",
    "io.github.sirionero.mycar", "it.plancia.ha",
]
CLOCKS = ["org.fossify.clock", "com.bnyro.clock"]


def fetch(path, most=200 << 20):
    wrong = []
    for pause in (0, 10, 30):
        time.sleep(pause)
        for repo in REPOS:
            try:
                ask = urllib.request.Request(repo + path, headers={"User-Agent": "Mozilla/5.0"})
                with urllib.request.urlopen(ask, timeout=60) as answer:
                    return answer.read(most)
            except OSError as error:
                wrong.append(f"{repo}: {error}")
    raise SystemExit(f"{path} did not come: {wrong[-4:]}")


def text(value):
    if isinstance(value, dict):
        return value.get("en-US") or next(iter(value.values()), "")
    return value or ""


def main():
    out = Path(sys.argv[1])
    out.mkdir(parents=True, exist_ok=True)
    entry = json.loads(fetch("/entry.json"))
    declared = entry["index"]
    index_bytes = fetch(declared["name"])
    if hashlib.sha256(index_bytes).hexdigest() != declared["sha256"]:
        raise SystemExit("index-v2.json has another SHA-256 than entry.json says")
    index = json.loads(index_bytes)
    packages = index["packages"]
    lines = [f"F-Droid index of {time.strftime('%Y-%m-%d', time.gmtime(entry['timestamp'] / 1000))}, sha256 {declared['sha256']}"]
    for name in LOOK:
        app = packages.get(name)
        if not app:
            lines.append(f"{name}: not in F-Droid")
            continue
        meta = app["metadata"]
        versions = sorted(app["versions"].values(), key=lambda v: v["manifest"]["versionCode"], reverse=True)
        newest = versions[0]
        manifest = newest["manifest"]
        permissions = sorted(p["name"].replace("android.permission.", "") for p in manifest.get("usesPermission", []))
        added = time.strftime("%Y-%m-%d", time.gmtime(newest["added"] / 1000))
        lines.append(
            f"{name}: {text(meta.get('name'))} {manifest['versionName']} ({manifest['versionCode']}, added {added}), "
            f"license {meta.get('license')}, source {meta.get('sourceCode')}, minSdk {manifest['usesSdk']['minSdkVersion']}, "
            f"target {manifest['usesSdk'].get('targetSdkVersion')}, native {manifest.get('nativecode', [])}, "
            f"{newest['file']['size'] / 1e6:.1f} MB, sha256 {newest['file']['sha256']}, permissions {permissions}; "
            f"summary: {text(meta.get('summary'))}")
        if name in CLOCKS:
            runs = [v for v in versions if not v["manifest"].get("nativecode") or "x86_64" in v["manifest"]["nativecode"]]
            if runs:
                chosen = runs[0]
                data = fetch(chosen["file"]["name"])
                if hashlib.sha256(data).hexdigest() == chosen["file"]["sha256"]:
                    (out / f"{name}.apk").write_bytes(data)
                    lines.append(f"  -> {name}.apk {chosen['manifest']['versionCode']} kept, sha256 {chosen['file']['sha256']}")
                else:
                    lines.append(f"  -> {name}.apk came with another SHA-256: not kept")
    (out / "fdroid.txt").write_text("\n".join(lines) + "\n")
    print("\n".join(lines))


if __name__ == "__main__":
    main()
