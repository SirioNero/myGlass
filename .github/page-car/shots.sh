#!/usr/bin/env bash
# In the emulator, from myCar's folder: myCar's own .github/car-preview.sh up to its first shot (its installs, its app
# grid, its shoot()), as it is; then Plancia full screen from the grid, as its plancia-app shot opens it, without the
# menu and with more time for the page: in English, then the same house in Italian with myCar in Italian.
set -u
first=$(grep -n -m1 "^# How myCar's last process ended" .github/car-preview.sh | cut -d: -f1)
if [ -z "$first" ]; then
    echo "car-preview.sh has changed: its first shot is not where this script looks"
    exit 1
fi
head -n $((first - 1)) .github/car-preview.sh > "$RUNNER_TEMP/car-preview-start.sh"
# shellcheck source=/dev/null
source "$RUNNER_TEMP/car-preview-start.sh"

HA="--es haUrl http://10.0.2.2:8123 --es haToken $HA_TOKEN"
OPEN="$WAIT;$WAIT;$GRID_BUTTON;$(at plancia);$WAIT;$WAIT;$WAIT;$WAIT;$WAIT;$WAIT;$WAIT;$WAIT;$WAIT;$WAIT"
BEFORE="adb shell cmd locale set-app-locales $PKG --locales en-US" EXTRA="$HA" shoot page-car-en 1920 720 240 "$OPEN"
python3 "$GITHUB_WORKSPACE/.github/page-car/house.py" speak it
BEFORE="adb shell cmd locale set-app-locales $PKG --locales it-IT" EXTRA="$HA" shoot page-car-it 1920 720 240 "$OPEN"
adb shell cmd locale set-app-locales "$PKG" --locales en-US
echo "--- Plancia inside myCar ---"
grep -h "plancia:\|web:" previews/page-car-*/log.txt 2>/dev/null || echo "nothing about Plancia in the logs"
ls -l previews/*/
