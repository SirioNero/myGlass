#!/bin/bash
# The door of myCar with myCar in other languages than English, in the emulator, after door.sh: the app that plays
# myGlass asks the four services the door reads, with myCar in English first and then in each other language. In any
# language but English Spotify's page writes its links after the language ("/intl-it/track/..."), and the door of myCar
# 0.8.5-alpha read no song at all there. At the end the same myCar with the page's reader as it went out in 0.8.5-alpha
# (mycar-before.apk, if it is in the folder) is asked the same way: what that one gives in Italian is what says that
# this way of asking shows the defect at all. Nothing here is of a person.
#   languages.sh [folder with mycar-before.apk]
set -uo pipefail
apks=${1:-}
CAR=io.github.sirionero.mycar.dev
GLASS=io.github.sirionero.myglass
OTHERS="youtube-music soundcloud cinema:youtube.com"
fails=0
ok() { echo "OK    $*"; }
fail() { echo "FAIL  $*"; fails=$((fails + 1)); }
note() { echo "      $*"; }
title() { echo; echo "=== $*"; }

seen=0
asking() {
    local package=$1 steps=$2; shift 2
    adb shell "am start -n $package/glass.Ask --es steps '$steps' $*" > /dev/null
}
asked() {
    local n=0
    while [ $n -lt ${1:-150} ]; do
        said=$(adb logcat -d -v raw -s Glass:I | grep -v '^-----' | tail -n +$((seen + 1)))
        if echo "$said" | grep -q '^DONE$'; then break; fi
        sleep 0.4; n=$((n + 1))
    done
    seen=$((seen + $(echo "$said" | wc -l)))
    echo "$said" | grep -v '^DONE$' | sed 's/^/    /'
}
ask() { asking "$@"; asked; }
# rows <service>: the rows of that service's answer in $said
rows() { echo "$said" | awk -v head="ask/$1/1 -> " 'index($0, head) == 1 {on = 1; next} /^[^ ]/ {on = 0} on && /^    [0-9]+\. /'; }

title "myCar in other languages"
adb shell am force-stop $CAR
# The services on again, as at the start of door.sh: the car's screen that door.sh opened left only Spotify on.
adb shell "run-as $CAR sh -c 'cat > shared_prefs/mycar_settings.xml'" <<'XML'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <string name="web_music_on">spotify,youtube-music,amazon-music,deezer,soundcloud</string>
    <string name="web_music_added">youtube-music,amazon-music,deezer,soundcloud</string>
</map>
XML
adb logcat -c
ask $GLASS "allow hello" > /dev/null
echo "$said" | grep -q 'allow -> state ready' && ok "the door is open to myGlass" || fail "the door isn't open: nothing below says anything"

declare -A english
for language in en-US it-IT it de-DE it-XP; do
    title "myCar in $language"
    adb shell am force-stop $CAR
    adb shell cmd locale set-app-locales $CAR --locales "$language" > /dev/null
    note "Android's languages for myCar: $(adb shell cmd locale get-app-locales $CAR | tr -d '\r' | sed 's/^.*: *//')"
    adb logcat -c; seen=0
    for turn in 1 2 3; do
        ask $GLASS "ask/spotify/$turn"
        n=$(echo "$said" | grep -c '^    [0-9]*\. ')
        sung=$(echo "$said" | grep '^    [0-9]*\. ' | awk -F ' · ' '$2 != ""' | wc -l)
        plain=$(echo "$said" | grep -c -E ' · https://open\.spotify\.com/track/[A-Za-z0-9]+[[:space:]]*$')
        took=$(echo "$said" | grep -o -m1 -- '-> [0-9]* ms' | cut -c4-)
        if [ "$n" -ge 5 ] && [ "$sung" = "$n" ] && [ "$plain" = "$n" ]; then
            ok "Spotify in $language, words $turn: $n songs in $took, each with who sings it, at its address without a language"
        else
            fail "Spotify in $language, words $turn: $n songs in ${took:-no time} ($sung with who sings them, $plain at an address without a language)"
        fi
    done
    ask $GLASS "ask/youtube-music/1 ask/soundcloud/1 ask/cinema:youtube.com/1" > /dev/null
    for service in $OTHERS; do
        n=$(rows "$service" | wc -l)
        head=$(echo "$said" | grep -m1 -F "ask/$service/1 -> " | sed 's/^.* -> //')
        first=$(rows "$service" | head -1 | cut -c1-110)
        if [ "$language" = en-US ]; then
            english[$service]=$n
            note "$service in English: $n answers ($head)${first:+; $first}"
        elif [ "${english[$service]:-0}" -ge 5 ] && [ "$n" -lt 5 ]; then
            fail "$service in $language: $n answers, in English ${english[$service]} ($head)"
        elif [ "$n" -ge 5 ]; then
            ok "$service in $language: $n answers, in English ${english[$service]:-0}${first:+; $first}"
        else
            note "$service in $language: $n answers, as in English (${english[$service]:-0}): $head"
        fi
    done
    echo "      what myCar wrote:"
    adb logcat -d | grep -E ' door: ' | sed -E 's/^.* (door: )/        \1/' | head -24
    people=$(adb logcat -d | grep -c 'door: spotify: .*asked whether a person is there')
    [ "$people" = 0 ] && ok "in $language no search of Spotify ended for a page asking whether a person is there" || fail "in $language $people searches of Spotify ended for a page asking whether a person is there"
done

if [ -n "$apks" ] && [ -f "$apks/mycar-before.apk" ]; then
    title "The same myCar with the reader of 0.8.5-alpha"
    adb shell am force-stop $CAR
    adb install -r "$apks/mycar-before.apk" > /dev/null && note "mycar-before.apk installed over it" || fail "mycar-before.apk not installed"
    for language in en-US it-IT; do
        adb shell am force-stop $CAR
        adb shell cmd locale set-app-locales $CAR --locales "$language" > /dev/null
        adb logcat -c; seen=0
        songs=0
        for turn in 1 2 3; do
            ask $GLASS "ask/spotify/$turn" > /dev/null
            n=$(echo "$said" | grep -c '^    [0-9]*\. ')
            [ "$n" -ge 5 ] && songs=$((songs + 1))
            note "as it was, Spotify in $language, words $turn: $n songs ($(echo "$said" | grep -m1 -F 'ask/spotify/' | sed 's/^.* -> //'))"
        done
        adb logcat -d | grep -E ' door: spotify' | sed -E 's/^.* (door: )/        \1/' | head -6
        if [ "$language" = it-IT ]; then
            [ "$songs" = 0 ] && ok "as it was, in Italian no search of three gave songs: this way of asking shows the defect, and what this branch changes" \
                || fail "as it was, in Italian $songs searches of three gave songs: asked this way the defect doesn't show, and the checks above say less than they seem"
        fi
    done
else
    note "no mycar-before.apk: the reader of 0.8.5-alpha wasn't tried beside this one"
fi
adb shell cmd locale set-app-locales $CAR --locales "" > /dev/null
adb shell am force-stop $CAR
adb logcat -d | grep -E 'FATAL EXCEPTION|ANR in' | head -5 | grep . && fail "something crashed" || ok "nothing crashed"

echo
[ $fails = 0 ] && echo "The door in other languages: all as it should be." || echo "The door in other languages: $fails things are not as they should be."
exit $fails
