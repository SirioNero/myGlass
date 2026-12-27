#!/bin/bash
# check-release.sh v0.3.0: downloads the APK of a published Release and says what is in it, and how long the text on its page is
# (0: nobody can read what is new). Wants androguard (pip install androguard).
set -e
tag=$1
dir=$(mktemp -d)
# Its folder goes also when it stops half way, as set -e makes it do at the first error.
trap 'rm -rf "$dir"' EXIT
gh api "repos/SirioNero/myGlass/releases/tags/$tag" > "$dir/release.json"
python3 -I - "$dir/release.json" <<'PY'
import json, sys
r = json.load(open(sys.argv[1]))
print("release:", r["tag_name"], "| draft", r["draft"], "| prerelease", r["prerelease"], "| published", r["published_at"], "| target", r["target_commitish"], "| text", len((r["body"] or "").strip()), "characters")
for a in r["assets"]:
    print("asset:", a["name"], a["size"], a.get("digest"), a["state"])
PY
id=$(python3 -I -c 'import json,sys; print(next(a["id"] for a in json.load(open(sys.argv[1]))["assets"] if a["name"]=="myGlass.apk"))' "$dir/release.json")
gh api -H "Accept: application/octet-stream" "repos/SirioNero/myGlass/releases/assets/$id" > "$dir/myGlass.apk"
sha256sum "$dir/myGlass.apk"
python3 -I "$(dirname "$0")/apk.py" "$dir/myGlass.apk"
