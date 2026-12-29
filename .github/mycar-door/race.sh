#!/bin/bash
# A car's screen coming in the middle of a search, again and again, a little later each time: whether the web engine
# then copies into the emulator's log what the door's page had on its console - the requests the door stopped, as
# "blocked by CORS policy", with the words in their addresses. On the door as it went out (v0.8.5-alpha) it only
# counts; on any other it fails for every round that leaves the words in the log. Nothing here is of a person.
#   race.sh <rounds> <myCar's branch or tag>
set -uo pipefail
rounds=${1:-8}; ref=${2:-}
CAR=io.github.sirionero.mycar.dev
GLASS=io.github.sirionero.myglass
SECRET='bohemian.{0,6}rhapsody|dancing.{0,6}queen|yesterday.{0,6}beatles'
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
}

echo; echo "=== A car comes in the middle of a search, $rounds times (myCar $ref)"
adb shell am force-stop $CAR
adb logcat -c; seen=0
asking $GLASS "allow"; asked
worded=0; blocked=0; mid=0
for round in $(seq "$rounds"); do
    adb shell am force-stop $CAR
    adb logcat -c; seen=0
    asking $GLASS "many/spotify/40"
    wait=$(awk -v r="$round" 'BEGIN {printf "%.1f", 1.3 + 0.7 * r}')
    sleep "$wait"
    adb shell "am start -n $CAR/io.github.sirionero.mycar.CarPreviewActivity --ei w 800 --ei h 480 --ei dpi 160 --ez skipIntro true --es webMusic spotify" > /dev/null
    asked 100
    sleep 3
    adb logcat -d > "$RUNNER_TEMP/race.txt"
    drove=$(grep -o -m1 'door: spotify: driving after [0-9]* ms[^"]*' "$RUNNER_TEMP/race.txt" | cut -c15-)
    console=$(grep -c 'chromium: \[INFO:CONSOLE' "$RUNNER_TEMP/race.txt")
    cors=$(grep 'chromium: \[INFO:CONSOLE' "$RUNNER_TEMP/race.txt" | grep -c 'blocked by CORS policy')
    words=$(grep -v -E ' [VDIWE] Glass *:' "$RUNNER_TEMP/race.txt" | grep -c -i -E "$SECRET")
    answered=$(echo "$said" | grep -c 'results 10')
    echo "      round $round, the car after $wait s ($answered searches had answered): ${drove:-no search was under way}; lines of a page's console in the log $console, of a request blocked by CORS policy $cors; lines with the words $words"
    [ -n "$drove" ] && mid=$((mid + 1))
    [ "$cors" -gt 0 ] && blocked=$((blocked + 1))
    if [ "$words" -gt 0 ]; then
        worded=$((worded + 1))
        grep -v -E ' [VDIWE] Glass *:' "$RUNNER_TEMP/race.txt" | grep -i -E "$SECRET" | head -1 | sed -E 's/^.*(chromium: )/\1/' | awk '{print "        e.g. " substr($0, 1, 150) " ... " substr($0, length($0) - 110)}'
    fi
done
adb shell am force-stop $CAR
echo "      in $rounds rounds a search was under way when the car came in $mid; the log had a request blocked by CORS policy in $blocked, and the words in $worded"
if [ "$ref" = v0.8.5-alpha ]; then
    echo "      (the door as it went out: counted, not judged)"
    exit 0
fi
[ "$worded" = 0 ] && echo "OK    a car coming in the middle of a search, $rounds times: the log never had the words" || echo "FAIL  a car coming in the middle of a search: the words were in the log in $worded rounds of $rounds"
exit "$worded"
