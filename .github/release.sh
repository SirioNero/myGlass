#!/usr/bin/env bash
# The steps of a release. The Release workflow (.github/workflows/release.yml) runs them on four machines:
#   precheck  version  the version, the tag, the Release before this one, and what is new
#             key      the signing key in the secrets: it signs an empty APK
#   build     built    the SHA-256 of the APK that Gradle left unsigned
#   sign      version  again, for check
#             sign     signs that APK, and no other
#             check    the APK that is about to go out
#   publish   publish  puts it on the Release of the tag, and then what is new, if nothing is written on the page
# Whatever is wrong stops the run before anything is published, with a line that says what to do. Only what is new, a
# text in docs/releases/vX.Y.Z.md, never stops a tag: whatever is wrong with it is a warning.
set -euo pipefail

readonly PACKAGE=io.github.sirionero.myglass
readonly APK=myGlass.apk
readonly WORK=${RUNNER_TEMP:?}/release
readonly KEY=${RUNNER_TEMP:?}/signing

# On stderr, because some of the callers have their output captured.
fail() {
  local text=$*
  echo "::error title=Release stopped::${text//'%'/%25}" >&2
  exit 1
}

warn() {
  local text=$*
  echo "::warning title=Release notes::${text//'%'/%25}" >&2
}

# A tag publishes; a run by hand does everything else.
publishing() { [ "${GITHUB_EVENT_NAME:-}/${GITHUB_REF_TYPE:-}" = push/tag ]; }

# Runs a program of the newest Android build tools, previews left out.
tool() {
  local dir
  dir=$(find "${ANDROID_HOME:?}/build-tools" -mindepth 1 -maxdepth 1 -name '[0-9]*' ! -name '*-*' | sort -V | tail -n 1)
  "$dir/$1" "${@:2}"
}

# NAME and CODE of the version in app/build.gradle.kts, with the rule of versionCodeOf in that file.
read_version() {
  NAME=$(sed -nE 's/^ *versionName = "([^"]*)"$/\1/p' app/build.gradle.kts)
  [[ $NAME =~ ^(0|[1-9][0-9]{0,4})\.(0|[1-9][0-9]?)\.(0|[1-9][0-9]?)$ ]] ||
    fail "app/build.gradle.kts must have one line versionName = \"X.Y.Z\", with Y and Z from 0 to 99."
  CODE=$((BASH_REMATCH[1] * 10000 + BASH_REMATCH[2] * 100 + BASH_REMATCH[3]))
}

# What an APK says of itself, and who signed it. Returns 1 if it can't be read or its signature isn't valid.
read_apk() {
  local badging certificates
  badging=$(tool aapt2 dump badging "$1") || return 1
  certificates=$(tool apksigner verify --print-certs --min-sdk-version 33 "$1") || return 1
  certificates=$(grep -v 'Source Stamp' <<<"$certificates") || return 1

  APK_PACKAGE=$(sed -nE "s/^package: name='([^']*)'.*/\1/p" <<<"$badging")
  APK_CODE=$(sed -nE "s/^package: .* versionCode='([0-9]+)'.*/\1/p" <<<"$badging")
  APK_NAME=$(sed -nE "s/^package: .* versionName='([^']*)'.*/\1/p" <<<"$badging")
  APK_DEBUGGABLE=$(grep -c '^application-debuggable' <<<"$badging") || true
  APK_OWNER=$(sed -nE 's/.*certificate DN: (.*)/\1/p' <<<"$certificates" | sort -u)
  APK_CERTIFICATE=$(sed -nE 's/.*certificate SHA-256 digest: ([0-9a-f]{64})$/\1/p' <<<"$certificates" | sort -u)
  # One signer only: two certificates would be two lines here. Each version of apksigner calls the signer by
  # another name ("Signer #1", "V3.0 Signer:"), so only what comes after it counts.
  [[ -n $APK_PACKAGE && $APK_CERTIFICATE =~ ^[0-9a-f]{64}$ ]]
}

sha256() { sha256sum <"$1" | cut -d' ' -f1; }

# An APK goes from one job to the next as an artifact, and its SHA-256 as an output of the job. If the two don't
# match, something changed the artifact on the way.
hand_over() { echo "sha256=$(sha256 "$1")" | tee -a "$GITHUB_OUTPUT"; }

take_over() {
  local found
  [ -f "$1" ] || fail "There is no $(basename "$1") from the job before: run all the jobs again."
  [[ ${SHA256:-} =~ ^[0-9a-f]{64}$ ]] ||
    fail "The job before did not say which $(basename "$1") it made: run all the jobs again."
  found=$(sha256 "$1")
  [ "$found" = "$SHA256" ] ||
    fail "$(basename "$1") is not the one that the job before made: its SHA-256 is $found instead of $SHA256." \
      "Find out what changed it before you run all the jobs again."
}

releases() {
  gh api --paginate --slurp "repos/$GITHUB_REPOSITORY/releases?per_page=100" | jq 'add // []' ||
    fail "GitHub did not give the list of the Releases. Run this again."
}

# How many APKs, of any name, the Releases on stdin have: Obtainium must find one only.
count_apks() { jq '[.[].assets[].name | ascii_downcase | select(endswith(".apk"))] | length'; }

# Downloads the newest published Release with a myGlass.apk, and keeps its tag, versionCode and certificate in
# $WORK/previous. "none" there means that no Release has one: a missing file stops the checks that need it.
find_previous() {
  local list=$1 tag=$2 found id
  found=$(jq -r --arg tag "$tag" --arg apk "$APK" '
    [.[] | select((.draft | not) and .tag_name != $tag)
         | {tag: .tag_name, at: .published_at, id: (.assets[] | select(.name == $apk) | .id)}]
    | max_by(.at) // empty | "\(.id) \(.tag)"' <<<"$list")
  if [ -z "$found" ]; then
    echo none >"$WORK/previous"
    return
  fi
  id=${found%% *}
  tag=${found#* }
  gh api -H "Accept: application/octet-stream" "repos/$GITHUB_REPOSITORY/releases/assets/$id" >"$WORK/previous.apk" ||
    fail "Could not download $APK of $tag, so there is no way to tell if this one can update it. Run this again."
  if ! read_apk "$WORK/previous.apk" || [ -z "$APK_CODE" ]; then
    fail "$APK of $tag can't be read, so there is no way to tell if this one can update it." \
      "Look at that Release."
  fi
  echo "$tag $APK_CODE $APK_CERTIFICATE" >"$WORK/previous"
}

# Android only updates an app with a higher versionCode...
check_code() {
  local tag code certificate
  read -r tag code certificate <"$WORK/previous"
  [ "$tag" = none ] || [ "$1" -gt "$code" ] ||
    fail "versionCode $1 is not higher than the $code of $tag: raise versionName in app/build.gradle.kts."
}

# ...and signed with the same key.
check_certificate() {
  local tag code certificate
  [[ ! ${APK_OWNER,,} =~ cn=android\ debug ]] ||
    fail "This is Android's debug key. Put the release key of myGlass in the KEYSTORE_ secrets."
  [ -s "$WORK/previous" ] || fail "Nobody looked for the Release before this one: run release.sh version first."
  read -r tag code certificate <"$WORK/previous"
  [ "$tag" = none ] || [ "$APK_CERTIFICATE" = "$certificate" ] ||
    fail "The certificate is $APK_CERTIFICATE but $tag has $certificate: phones would refuse the update." \
      "Put the key that signed $tag in the KEYSTORE_ secrets."
}

# What is new in the version of the tag $1, for the page of its Release: NOTES is the file, and NOTES_LENGTH how many
# characters it has. A file that isn't there has none, and so has one with nothing but spaces.
read_notes() {
  NOTES=docs/releases/$1.md
  NOTES_LENGTH=0
  [ -f "$NOTES" ] || return 0
  # Not with -Rs, which reads in pieces and breaks the letters that fall between two of them.
  NOTES_LENGTH=$(jq -n --rawfile text "$NOTES" '$text | if test("\\S") then length else 0 end') || NOTES_LENGTH=0
}

# By hand there is still time to write it. With a tag the page is already public, and without its APK it would be worse.
check_notes() {
  local wrong todo
  if [ "$NOTES_LENGTH" = 0 ]; then
    wrong="Nothing is written in $NOTES"
    todo="put there what is new in $NAME, in Italian and in English"
  elif [ "$NOTES_LENGTH" -gt 125000 ]; then
    wrong="$NOTES has $NOTES_LENGTH characters, and GitHub takes 125000 at most"
    todo="make it shorter"
  else
    return 0
  fi
  publishing || fail "$wrong: $todo, then run this again."
  warn "$wrong. If there is no text on https://github.com/$GITHUB_REPOSITORY/releases/tag/v$NAME, write it there."
}

version() {
  local list tag=
  read_version
  if publishing; then
    tag=$GITHUB_REF_NAME
    [ "$tag" = "v$NAME" ] ||
      fail "The tag is $tag but versionName is $NAME. Delete the tag and its Release, then use the tag v$NAME," \
        "or change versionName in app/build.gradle.kts first."
  fi
  mkdir -p "$WORK"
  list=$(releases)
  [ "$(jq --arg tag "$tag" '[.[] | select(.tag_name == $tag)]' <<<"$list" | count_apks)" = 0 ] ||
    fail "The Release $tag already has an APK, and one that is out is never replaced: raise versionName and use a" \
      "new tag."
  # By hand there is no tag, and the Release of this same version counts as the one before.
  find_previous "$list" "$tag"
  check_code "$CODE"
  read_notes "v$NAME"
  check_notes
  echo "Version $NAME, versionCode $CODE. Release before this one: $(cat "$WORK/previous")." \
    "What is new: $NOTES_LENGTH characters in $NOTES"
}

# Signs $1 as $2 with the key in the secrets. The passwords only travel in the environment, and the key is a
# file that nobody else can read, for as long as this takes.
sign_apk() {
  local name missing=() log
  for name in KEYSTORE_BASE64 KEYSTORE_STORE_PASSWORD KEYSTORE_KEY_ALIAS KEYSTORE_KEY_PASSWORD; do
    [ -n "${!name:-}" ] || missing+=("$name")
  done
  [ ${#missing[@]} -eq 0 ] ||
    fail "Missing secrets: ${missing[*]}. Add them in Settings > Secrets and variables > Actions."

  trap 'rm -rf "$KEY"' EXIT
  rm -rf "$KEY"
  mkdir -m 700 "$KEY"
  (umask 077 && printf %s "$KEYSTORE_BASE64" | tr -d '[:space:]' | base64 -d >"$KEY/keystore" 2>/dev/null) ||
    fail "KEYSTORE_BASE64 is not base64. Make it again with: base64 -w0 <the keystore file>"

  if ! log=$(tool apksigner sign --ks "$KEY/keystore" --ks-key-alias "$KEYSTORE_KEY_ALIAS" \
    --ks-pass env:KEYSTORE_STORE_PASSWORD --key-pass env:KEYSTORE_KEY_PASSWORD --min-sdk-version 33 \
    --v1-signing-enabled false --v2-signing-enabled true --v3-signing-enabled true --v4-signing-enabled false \
    --out "$2" "$1" 2>&1); then
    case $log in
      *"password was incorrect"*) fail "KEYSTORE_STORE_PASSWORD does not open the keystore." ;;
      *"does not contain a key"*) fail "The keystore has no key with the name in KEYSTORE_KEY_ALIAS." ;;
      *"Wrong password?"* | *UnrecoverableKeyException*)
        fail "KEYSTORE_KEY_PASSWORD does not open the key. In a PKCS12 keystore it is the same as" \
          "KEYSTORE_STORE_PASSWORD." ;;
      *"nvalid keystore format"* | *DerInputStream* | *EOFException*)
        fail "KEYSTORE_BASE64 is not a keystore. Make it again with: base64 -w0 <the keystore file>" ;;
      *) fail "apksigner could not sign: $(grep -oE '[A-Za-z.]+(Exception|Error)' <<<"$log" | sort -u | paste -sd ' ')" ;;
    esac
  fi
  rm -rf "$KEY"
}

key() {
  local probe=$WORK/probe
  mkdir -p "$probe"
  echo "<manifest package=\"$PACKAGE\"/>" >"$probe/AndroidManifest.xml"
  tool aapt2 link --manifest "$probe/AndroidManifest.xml" -o "$probe/empty.apk"
  sign_apk "$probe/empty.apk" "$probe/signed.apk"
  read_apk "$probe/signed.apk" || fail "The key in the secrets does not make a signature that Android accepts."
  check_certificate
  echo "The key signs. SHA-256 of its certificate: $APK_CERTIFICATE"
}

built() {
  [ -f "$1" ] || fail "Gradle left no unsigned APK at $1."
  hand_over "$1"
}

sign() {
  take_over "$1"
  tool zipalign -f -P 16 4 "$1" "$WORK/aligned.apk"
  sign_apk "$WORK/aligned.apk" "$WORK/$APK"
}

check() {
  local file=$WORK/$APK tag code certificate said
  read_version
  read_apk "$file" || fail "$APK can't be read, or its signature is not valid."
  [ "$APK_PACKAGE" = "$PACKAGE" ] ||
    fail "The package is $APK_PACKAGE instead of $PACKAGE: this is not the release variant."
  [ "$APK_DEBUGGABLE" = 0 ] || fail "$APK is debuggable: this is not the release variant."
  # What it asks of Android, and what the other apps can reach in it: no more and no less than .github/apk_guard.txt.
  said=$(python3 .github/apk_guard.py "$file") || fail "${said:-.github/apk_guard.py did not get to its end: the error is above.}"
  [ -n "$said" ] || fail ".github/apk_guard.py ended without a word on $APK: look at what is broken in it."
  echo "$said"
  [ "$APK_NAME" = "$NAME" ] || fail "$APK has versionName $APK_NAME, but app/build.gradle.kts says $NAME."
  [ "$APK_CODE" = "$CODE" ] ||
    fail "$APK has versionCode $APK_CODE instead of $CODE: look at versionCodeOf in app/build.gradle.kts."
  tool zipalign -c -P 16 4 "$file" >/dev/null || fail "$APK is not aligned: look at how it was signed."
  check_certificate
  check_code "$APK_CODE"

  read -r tag code certificate <"$WORK/previous"
  {
    echo "## myGlass $NAME"
    echo "- Package \`$APK_PACKAGE\`, versionCode $APK_CODE"
    echo "- SHA-256 of the certificate: \`$APK_CERTIFICATE\`"
    echo "- SHA-256 of $APK: \`$(sha256 "$file")\`"
    if [ "$tag" = none ]; then
      echo "- **First Release.** Every later one must have this certificate: keep a copy of the key somewhere safe."
    else
      echo "- Updates $tag (versionCode $code), which has the same certificate"
    fi
    publishing || echo "- Run by hand: nothing was published"
  } | tee -a "$GITHUB_STEP_SUMMARY"
  hand_over "$file"
}

# A draft of this run that did not get to the end goes away, so that the run can be started again.
drop_draft() {
  if [ "$(gh api "$DRAFT" --jq .draft)" = true ]; then gh api -X DELETE "$DRAFT"; fi
}

publish() {
  local file=$WORK/$APK tag=$GITHUB_REF_NAME api=repos/$GITHUB_REPOSITORY list create release id url asset
  publishing || fail "Only a tag publishes."
  take_over "$file"
  read_notes "$tag"
  # Newest first; one that is already public comes before a draft.
  list=$(releases)
  list=$(jq --arg tag "$tag" '[.[] | select(.tag_name == $tag)] | sort_by(.draft)' <<<"$list")
  [ "$(count_apks <<<"$list")" = 0 ] ||
    fail "The Release $tag already has an APK, and one that is out is never replaced. If it is a draft, delete it" \
      "and run this again; if not, raise versionName and use a new tag."

  release=$(jq '.[0] // empty' <<<"$list")
  if [ -z "$release" ]; then
    # Without its tag, GitHub would make one on the default branch.
    gh api "$api/git/ref/tags/$tag" >/dev/null || fail "The tag $tag is gone: push it again."
    create=("$api/releases" -f tag_name="$tag" -f name="myGlass ${tag#v}" -F draft=true -F prerelease=false)
    if [ "$NOTES_LENGTH" = 0 ]; then
      release=$(gh api "${create[@]}" -F generate_release_notes=true)
    else
      # Should GitHub not take the text, the APK goes out all the same: the page begins without one, and the end of
      # this tries again.
      release=$(gh api "${create[@]}" -F body=@"$NOTES") || release=$(gh api "${create[@]}")
    fi || fail "GitHub did not create the Release $tag."
    DRAFT=$api/releases/$(jq .id <<<"$release")
    trap drop_draft EXIT
  fi

  id=$(jq .id <<<"$release")
  url=$(jq -r '.upload_url | sub("\\{.*"; "")' <<<"$release")
  asset=$(gh api -X POST "$url?name=$APK" -H "Content-Type: application/vnd.android.package-archive" --input "$file") ||
    fail "GitHub did not take $APK. If the Release $tag has a piece of it, delete it, then run this again."
  jq -e --argjson size "$(stat -c %s "$file")" '.state == "uploaded" and .size == $size' <<<"$asset" >/dev/null ||
    fail "GitHub has only a part of $APK: delete it from the Release $tag, then run this again."

  # Obtainium leaves drafts and pre-releases out.
  release=$(gh api -X PATCH "$api/releases/$id" -F draft=false -F prerelease=false -f make_latest=true) ||
    fail "GitHub did not publish the Release $tag. If its page has the APK, publish it there; if not, run this" \
      "again."
  trap - EXIT
  echo "Published: $(jq -r .html_url <<<"$release")" | tee -a "$GITHUB_STEP_SUMMARY"

  # The APK is out, and from here on nothing stops the run. What is on the page now is in the last answer: a text that
  # somebody wrote there, even while this was running, is theirs and stays as it is.
  if [ "$NOTES_LENGTH" != 0 ] && jq -e '.body // "" | test("\\S") | not' <<<"$release" >/dev/null; then
    # The tag goes along, as in `gh release edit`.
    if timeout 60 gh api -X PATCH "$api/releases/$id" -f tag_name="$tag" -F body=@"$NOTES" >/dev/null; then
      echo "Nothing was written on its page: now it has the text of $NOTES."
    else
      warn "Nothing is written on $(jq -r .html_url <<<"$release"), and GitHub did not take the text of $NOTES:" \
        "open that page, Edit, and paste it there."
    fi
  fi
}

case ${1:-} in
  version | key | check | publish) "$1" ;;
  built | sign) "$1" "${2:?the unsigned APK}" ;;
  *) fail "Usage: release.sh version|key|built <apk>|sign <apk>|check|publish" ;;
esac
