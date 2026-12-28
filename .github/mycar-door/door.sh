#!/bin/bash
# The door of myCar for the search of myGlass, in the emulator: myCar (its branch, with the certificate of this run's
# key in place of myGlass's, in that copy only), the app that plays myGlass, and a stranger. Nothing here is of a person.
#   door.sh <folder with mycar.apk, glass.apk, stranger.apk, impostor.apk>
set -uo pipefail
apks=$1
CAR=io.github.sirionero.mycar.dev
GLASS=io.github.sirionero.myglass
STRANGER=org.example.stranger
DOOR=content://$CAR.myglass
W1='bohemian rhapsody'; W2='dancing queen'; W3='yesterday beatles'
# The words as they were asked, however an address or a file would write the space between them: a word alone
# ("yesterday", "dancing") is in the pages' own scripts.
SECRET='bohemian.{0,6}rhapsody|dancing.{0,6}queen|yesterday.{0,6}beatles'
fails=0
ok() { echo "OK    $*"; }
fail() { echo "FAIL  $*"; fails=$((fails + 1)); }
note() { echo "      $*"; }
title() { echo; echo "=== $*"; }

seen=0
# ask <package> <steps> [extras]: what the app said, on the output and in $said. In two halves for what has to
# happen while it asks.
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
memory() { # <what>: how much myCar and its web engine hold
    local car web
    car=$(adb shell dumpsys meminfo $CAR 2>/dev/null | awk '/TOTAL PSS:/ {print $3; exit} /^ *TOTAL / {print $2; exit}')
    web=0
    for pid in $(adb shell ps -A -o PID,NAME | awk '/sandboxed_process/ {print $1}'); do
        one=$(adb shell dumpsys meminfo "$pid" 2>/dev/null | awk '/TOTAL PSS:/ {print $3; exit} /^ *TOTAL / {print $2; exit}')
        web=$((web + ${one:-0}))
    done
    echo "      memory, $1: myCar $(( ${car:-0} / 1024 )) MB, the page's own process $(( web / 1024 )) MB"
}
# Not a ping: the runners' network doesn't always carry one, and the searches below say whether Spotify answers.
online() { for i in $(seq 30); do adb shell dumpsys connectivity 2> /dev/null | grep -q 'Active default network: [0-9]' && return 0; sleep 1; done; return 1; }

title "The emulator"
adb shell getprop ro.build.version.release | sed 's/^/      Android /'
adb shell dumpsys webviewupdate | grep -i -m 2 'current webview package\|Current WebView' | sed 's/^ */      /'
adb shell settings put global animator_duration_scale 0 > /dev/null
online && ok "the emulator has a network" || fail "the emulator has no network"

title "Installed"
for a in mycar glass stranger; do adb install -r "$apks/$a.apk" > /dev/null && note "$a.apk installed" || fail "$a.apk not installed"; done
# The services on, as the driver would have turned them on in Music: myCar itself is never opened.
adb shell "run-as $CAR sh -c 'mkdir -p shared_prefs && cat > shared_prefs/mycar_settings.xml'" <<'XML'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <string name="web_music_on">spotify,youtube-music,amazon-music,deezer,soundcloud</string>
    <string name="web_music_added">youtube-music,amazon-music,deezer,soundcloud</string>
</map>
XML
adb logcat -G 16M; adb logcat -c
[ -z "$(adb shell pidof $CAR)" ] && ok "myCar isn't running" || fail "myCar is running before anybody asked"

title "Who are you (myCar asleep, the door closed)"
ask $GLASS "hello ask/spotify/1"
echo "$said" | grep -q 'hello -> .*state ask' && ok "the door says ask until somebody says yes" || fail "no hello, or not ask"
echo "$said" | grep -q '  spotify · Spotify · music · .*answers 1' && ok "Spotify is among the services, and answers" || fail "Spotify isn't in the hello"
echo "$said" | grep -q 'ask/spotify/1 -> .*error off' && ok "a search before the yes: off" || fail "a search before the yes isn't refused"
note "woken only for this, myCar runs: $(adb shell ps -A -o NAME | grep -c "$CAR") process"
services=$(adb shell dumpsys activity services $CAR | grep -c 'ServiceRecord')
[ "$services" = 0 ] && ok "no service of myCar started (no drive, no voice)" || { fail "myCar started $services services"; adb shell dumpsys activity services $CAR | grep ServiceRecord; }
notes=$(adb shell dumpsys notification --noredact | grep -c "pkg=$CAR")
[ "$notes" = 0 ] && ok "no notification of myCar" || fail "myCar posted $notes notifications"
memory "after hello"

title "The yes, and the same words three times"
ask $GLASS "allow hello"
echo "$said" | grep -q 'allow -> state ready' && ok "the yes: ready" || fail "allow didn't make it ready"
for turn in 1 2 3; do
    ask $GLASS "ask/spotify/1/covers"
    n=$(echo "$said" | grep -c '^    [0-9]*\. ')
    echo "$said" | grep -q -i '1\. Bohemian Rhapsody.* · Queen · ' && [ "$n" -ge 5 ] && ok "turn $turn: $n answers, the first is the song, by who sings it" || fail "turn $turn: $n answers"
    echo "$said" | grep -q 'cover [0-9]*x[0-9]* image/jpeg' && ok "turn $turn: covers through the door, as JPEG" || fail "turn $turn: no cover"
    echo "$said" | grep -o 'cover [0-9]*x[0-9]*' | awk -Fx '{split($1, a, " "); if (a[2] > 192 || $2 > 192) big = 1} END {exit big}' || fail "a cover larger than 192"
    echo "$said" | grep -q 'https://open.spotify.com/track/' && ok "turn $turn: each opens on the song" || fail "turn $turn: no address of a song"
    [ $turn = 1 ] && memory "after the first search"
done
memory "after three searches"

title "A second search over the first, and one stopped"
ask $GLASS "over/spotify/2/3"
echo "$said" | grep -q 'the first: .*error stopped' && ok "the first ends, stopped" || fail "the first wasn't stopped"
echo "$said" | grep -A 3 'the second:' | grep -q -i 'yesterday' && ok "the second has its own answers" || fail "the second has no answers of its own"
ask $GLASS "stop/spotify/2"
echo "$said" | grep -q 'error stopped' && ok "stop ends a search" || fail "stop didn't end it"

title "The other services"
ask $GLASS "ask/youtube-music/1/covers ask/soundcloud/1/covers ask/amazon-music/1/covers ask/cinema:youtube.com/1/covers ask/deezer/1 ask/napster/1"
echo "$said" | grep -q 'ask/deezer/1 -> .*results 0, page on www.deezer.com' && ok "a service the door can't read: its page" || fail "Deezer: no page"
echo "$said" | grep -q 'ask/napster/1 -> .*error unknown' && ok "a service that isn't: unknown" || fail "an unknown service isn't refused"
ask $GLASS "icon/spotify"
sleep 8
ask $GLASS "icon/cinema:youtube.com"
sleep 6
ask $GLASS "icon/spotify icon/cinema:youtube.com table"

title "Without a network"
adb shell cmd connectivity airplane-mode enable; sleep 4
ask $GLASS "ask/spotify/1"
echo "$said" | grep -q 'error offline' && ok "no network: offline, in $(echo "$said" | grep -o '[0-9]* ms' | head -1)" || fail "no network isn't said"
adb shell cmd connectivity airplane-mode disable
online || fail "the network didn't come back"
ask $GLASS "ask/spotify/2"
echo "$said" | grep -q -i 'dancing queen' && ok "with the network again, answers again" || fail "no answers after the network came back"

title "Somebody who isn't myGlass"
ask $STRANGER "hello allow ask/spotify/1 icon/spotify table" --ez anyway true
lines=$(echo "$said" | grep -v '^DONE$' | grep -c .)
refused=$(echo "$said" | grep -c ' -> java.lang.SecurityException')
[ "$lines" = 5 ] && [ "$refused" = 5 ] && ok "a stranger signed with the same key: SecurityException five times, and nothing else" || fail "a stranger got something: $refused refusals in $lines lines"
shell=$(adb shell content call --uri $DOOR --method hello 2>&1; adb shell content read --uri $DOOR/icon/spotify 2>&1 | head -c 600)
echo "$shell" | grep -q SecurityException && ! echo "$shell" | grep -q -i 'state\|PNG' && ok "the shell: SecurityException" || { fail "the shell got something"; echo "$shell" | head -5; }
adb uninstall $GLASS > /dev/null; adb install "$apks/impostor.apk" > /dev/null
ask $GLASS "hello allow ask/spotify/1 icon/spotify table" --ez anyway true
lines=$(echo "$said" | grep -v '^DONE$' | grep -c .)
refused=$(echo "$said" | grep -c ' -> java.lang.SecurityException')
[ "$lines" = 5 ] && [ "$refused" = 5 ] && ok "the name of myGlass with another key: SecurityException five times, and nothing else" || fail "an impostor got something: $refused refusals in $lines lines"
adb uninstall $GLASS > /dev/null; adb install "$apks/glass.apk" > /dev/null

title "The no, in myGlass"
ask $GLASS "forget ask/spotify/1 hello allow"
echo "$said" | grep -q 'ask/spotify/1 -> .*error off' && ok "taken back: off" || fail "taken back, and still answering"

title "Left alone"
ask $GLASS "ask/spotify/1"
gone=$(adb logcat -d | grep -c "door: the search's page is gone (unused")
memory "right after a search"
note "waiting 20 seconds for the page to go"
sleep 20
[ "$(adb logcat -d | grep -c "door: the search's page is gone (unused")" -gt "$gone" ] && ok "the page went by itself, with nobody asking" || fail "the page is still there"
memory "20 seconds later"
ask $GLASS "ask/spotify/1"
echo "$said" | grep -q -i 'Bohemian Rhapsody' && ok "and it comes back when asked" || fail "no answers after the page had gone"

title "A car comes while the door searches"
# One search after the other, so that one is under way, or its page is kept, whenever the car's screen comes.
asking $GLASS "many/spotify/40"
sleep 1
adb shell "am start -n $CAR/io.github.sirionero.mycar.CarPreviewActivity --ei w 800 --ei h 480 --ei dpi 160 --ez skipIntro true --es webMusic spotify" > /dev/null
asked 200
first=$(echo "$said" | grep -n 'error driving' | head -1 | cut -d: -f1)
[ -n "$first" ] && ok "the car came at search $first: driving ($(echo "$said" | grep -m1 'error driving' | grep -o -- '-> [0-9]* ms'))" || fail "a car came while the door searched, and no search said driving"
[ -n "$first" ] && [ "$first" -gt 1 ] && note "before the car, $((first - 1)) searches answered" || note "no search had answered before the car came"
[ -n "$first" ] && echo "$said" | grep -v '^DONE$' | tail -n +"$first" | grep -q -v 'error driving' && fail "after the car came a search still answered something else"
for i in $(seq 30); do adb logcat -d > "$RUNNER_TEMP/car.txt"; grep -q 'music: opening Spotify' "$RUNNER_TEMP/car.txt" && break; sleep 1; done
gone=$(grep -n "door: the search's page is gone (myCar is on a car's screen)" "$RUNNER_TEMP/car.txt" | head -1 | cut -d: -f1)
opening=$(grep -n 'music: opening Spotify' "$RUNNER_TEMP/car.txt" | head -1 | cut -d: -f1)
[ -n "$opening" ] && ok "the car's own page of Spotify was made" || fail "the car's page of Spotify was never made: this proves nothing"
[ -n "$gone" ] && [ -n "$opening" ] && [ "$gone" -lt "$opening" ] && ok "the door's page was gone before the car's own was made (lines $gone and $opening of the log)" || fail "the door's page was not gone before the car's (gone at line ${gone:-none}, the car's at ${opening:-none})"
after=$(tail -n +"${opening:-1}" "$RUNNER_TEMP/car.txt" | grep -c "door: a page for myGlass's searches")
[ "$after" = 0 ] && ok "no page of the door was made beside the car's" || fail "the door made $after pages with the car's screen up"
memory "with the car's page, the door's gone"

title "On a car's screen"
sleep 6
ask $GLASS "ask/spotify/1"
echo "$said" | grep -q 'error driving' && ok "with myCar on a car's screen the door doesn't search: driving" || fail "with myCar on a car's screen the door didn't say driving (said above)"
adb shell am force-stop $CAR

title "What myCar wrote"
adb logcat -d > "$RUNNER_TEMP/log.txt"
grep -E ' door: ' "$RUNNER_TEMP/log.txt" | sed -E 's/^.* (door: )/      \1/' | head -60
leaks=$(grep -v -E ' [VDIWE] Glass *:' "$RUNNER_TEMP/log.txt" | grep -i -E "$SECRET")
[ -z "$leaks" ] && ok "the whole log of the emulator ($(wc -l < "$RUNNER_TEMP/log.txt") lines) has none of the words" || { fail "the words are in the log"; echo "$leaks" | cut -c1-300 | head -20; }
# The files are looked through here: the grep of the emulator falls over bytes above 127 with Android 15, and what has
# fallen has found nothing. Two files put there first, one in each coding, say that this looks.
printf 'zebra crossing \351\n' | adb exec-in "run-as $CAR sh -c 'mkdir -p files; cat > files/door-canary-8'"
printf 'zebra crossing' | iconv -f UTF-8 -t UTF-16LE | adb exec-in "run-as $CAR sh -c 'cat > files/door-canary-16'"
adb exec-out "run-as $CAR sh -c 'tar -cf - . 2> /dev/null'" > "$RUNNER_TEMP/kept.tar"
kept=$(python3 -I "$(dirname "$0")/kept.py" "$RUNNER_TEMP/kept.tar" --must 'zebra crossing' "$W1" "$W2" "$W3"); status=$?
echo "$kept" | grep -v '^FOUND' | sed 's/^/      /'
case $status in
    0) ok "no file of myCar has the words, as UTF-8 or as UTF-16-LE (read on this machine)";;
    1) fail "the words are in myCar's files"; echo "$kept" | grep '^FOUND' | cut -c1-400 | head -30 | sed 's/^/      /';;
    *) fail "myCar's files were not looked through";;
esac
witness=$(adb shell "run-as $CAR sh -c 'grep -r -l -i -E \"$SECRET\" . 2>&1'" | tr -d '\r' | head -5)
note "the emulator's own grep, a witness only: ${witness:-nothing}"
adb shell "run-as $CAR sh -c 'du -sk cache app_webview 2>/dev/null'" | sed 's/^/      /'
grep -E 'FATAL EXCEPTION|ANR in' "$RUNNER_TEMP/log.txt" | head -5 | grep . && fail "something crashed" || ok "nothing crashed"

echo
[ $fails = 0 ] && echo "The door: all as it should be." || echo "The door: $fails things are not as they should be."
exit $fails
