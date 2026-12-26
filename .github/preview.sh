#!/bin/bash
# The pictures of the Preview workflow. Runs with the emulator on; nothing here stops the run, so that
# whatever could be taken is published.
app=io.github.sirionero.myglass.dev
main=$app/io.github.sirionero.myglass.MainActivity
out=previews
mkdir -p $out
# Now and then uiautomator fails at once, and there is nothing at all on the screen for it: then it is asked again.
ui() {
  local said status try
  for try in 1 2 3; do
    said=$(python3 .github/ui.py "$@"); status=$?
    echo "$said"
    [[ "$said" == *"among []" ]] || return $status
    sleep 1
  done
  return $status
}
# Two runs of the same code are to give the same pictures, as far as the emulator lets them. The clock is put back
# before every picture, for the widgets with the time and for the lock screen; the status bar is the one of System
# UI's demo mode: a clock that stands still, the battery that the widgets show, the Wi-Fi, no notifications. All of it
# is said again every time, because a status bar that Android makes again goes back to what the emulator has.
demo="am broadcast -a com.android.systemui.demo -e command"
still() {
  adb shell "date 122309412026.00; $demo clock -e hhmm 0941; $demo battery -e level 78 -e plugged true;
    $demo network -e wifi show -e level 4 -e fully true; $demo network -e mobile hide; $demo notifications -e visible false" > /dev/null
}
# Without a graphics card the emulator draws a frame a second: a picture is taken when two in a row are the same.
shot() {
  local file="$out/$1.png" last="" now try
  still & sleep "${2:-1.5}"; wait $!
  for try in $(seq 14); do
    adb exec-out screencap -p > "$file"
    now=$(md5sum < "$file")
    [ "$now" = "$last" ] && break
    last=$now
    sleep 1
  done
  echo "shot $1 after $try"
}
show() { adb shell am start -W -n $main "$@" > /dev/null; }
# What myGlass holds at this point, in memory.txt: what Android says of the process, and what the library that draws for
# it says that it keeps on the graphics card.
weigh() {
  {
    echo "=== $1"
    adb shell dumpsys meminfo $app | grep -E "Native Heap|Dalvik Heap|Gfx dev|Other dev|EGL mtrack|GL mtrack|Graphics:|TOTAL PSS|Views:|Activities:"
    adb shell dumpsys gfxinfo $app | sed -n '/^Pipeline=/,/^Total GPU memory usage/p; /^Total GPU memory usage/{n;p}'
  } >> $out/memory.txt
}
swipe() { adb shell input swipe "$@"; }
# The list of the apps over the Home, and its picture: its name, then the swipe that opens it. The emulator has lost a
# swipe now and then: said in the log, and tried once more. The search of the Home says that the list is not over it:
# two pictures of the same Home are not the same to the last bit, for the status bar.
pull() {
  swipe "${@:2}"; shot "$1" 2.5
  if ui has Cerca > /dev/null; then
    echo "$1: the list of apps did not open, swiping again"
    swipe "${@:2}"; shot "$1" 2.5
  fi
}
# A finger that comes down at the first of the points after the name, and stands still at each of the others, with a
# picture of what it has in its hand there: name-1, name-2... Then it leaves, from where it is. It waits before the first
# step: of a finger that was somewhere else less than 20 ms ago Android tells the app where it will be by the next frame,
# up to half a step farther on, and here nothing comes after to say that it stopped.
carry() {
  local name=$1 at=${2/,/ } part=0 point; shift 2
  adb shell input motionevent DOWN $at; sleep 0.2
  for point in "$@"; do
    at=${point/,/ } part=$((part + 1))
    adb shell input motionevent MOVE $at; shot $name-$part 1
  done
  adb shell input motionevent UP $at
}

adb root; sleep 3; adb wait-for-device
ui cutout
adb shell settings put global window_animation_scale 0
adb shell settings put system time_12_24 24
adb shell settings put secure immersive_mode_confirmations confirmed
adb shell settings put global auto_time 0
adb shell cmd alarm set-timezone Europe/Rome
adb shell "date 122309412026.00"
adb shell settings put global sysui_demo_allowed 1
adb shell "$demo enter" > /dev/null
adb shell locksettings set-disabled true
adb shell cmd overlay enable-exclusive --category com.android.internal.systemui.navbar.gestural
adb shell dumpsys battery set level 78
# At a frame a second a swipe can reach the Home late and all at once, and pass for a finger that holds: it took the
# date to another place, and no picture after that one was of the same Home. Here a long press takes two seconds; what
# has to be held, below, is held for longer than that.
adb shell settings put secure long_press_timeout 2000
# An emulator that has just started is busy, and so it is with a new app: until it is calm Android's own apps can hang.
ui settle 120
# Where Gradle leaves the APK; the workflow builds it on another machine, and says where it has come.
adb install -r -g "${APK:-app/build/outputs/apk/debug/app-debug.apk}"
ui settle 60
adb shell cmd locale set-app-locales $app --user 0 --locales it-IT
adb shell cmd role add-role-holder android.app.role.HOME $app 0
adb shell input keyevent KEYCODE_WAKEUP; adb shell wm dismiss-keyguard
# The Home that the emulator comes with hangs now and then while Android starts: the key that unlocks the screen reaches
# it before it has a window. What Android says about it stays over everything until it is answered.
ui has "Quickstep isn't responding" && ui tap "Close app"
adb logcat -c

show --es theme light; shot first-run 6
adb shell input keyevent KEYCODE_HOME; sleep 2

# Aspetto below its themes, and the Home as it is made there, in a light theme, in a dark one and in one with a colour of
# its own. What was chosen is written by hand, laid over what is saved: the app is held still meanwhile, or it would
# write its own over it, and starts again. ONLY=look stops here.
settings=/data/user/0/$app/files/settings.json
chosen() {
  local saved
  saved=$(adb shell cat $settings)
  saved=$(python3 -c 'import json, sys; print(json.dumps(json.loads(sys.argv[1]) | json.loads(sys.argv[2])))' "$saved" "$1")
  [ -n "$saved" ] && adb shell "pid=\$(pidof $app); kill -STOP \$pid; cat > $settings; kill -9 \$pid" <<< "$saved"
  sleep 2
}
# Scrolls the page down to a text, away from the edge, and touches it.
reach() {
  local try
  for try in 1 2 3 4 5; do ui tap "$1" && return; swipe 540 1700 540 1000 1500; sleep 1; done
}
# Opens a card that is closed until it is touched, and has something in it: a touch on a page that still moves only stops it.
unfold() {
  local try
  for try in 1 2 3; do reach "$1"; sleep 2; ui has "$2" && return; done
}
# The apps of the dock of the Home saved in $1 are those opened more, as if they had been. It is read when myGlass starts.
opened() {
  adb shell "run-as $app sh -c 'mkdir -p no_backup; cat > no_backup/opened.json'" <<< "$(python3 -c '
import json, sys
print(json.dumps({app: {"score": 9.0 - at, "at": int(sys.argv[2]) * 1000} for at, app in enumerate(json.loads(sys.argv[1])["home"]["dock"])}))' "$1" "$(adb shell date +%s)")"
}
# The wallpaper of another theme, as a photo among those that myGlass keeps.
as_photo() { adb shell "run-as $app sh -c 'mkdir -p files/photos; cat > files/photos/$1.webp'" < app/src/main/assets/wallpapers/$1.webp; }
# The search pulled down, with nothing else on the screen: as it opens, and with what some letters find. Where two others
# are given, there are these first, for something that has only two rows.
found() {
  pull $1 540 900 540 1700 1500
  if [ -n "$2" ]; then adb shell input text "$2"; shot $1-few 2; adb shell input keyevent KEYCODE_DEL KEYCODE_DEL; fi
  adb shell input text "oro"; shot $1-found 2
  adb shell input keyevent KEYCODE_HOME; sleep 1.5
}
# In a light theme, in a dark one, in the white one, whose icons are of glass, and in Monokai, where what says less is the
# hardest to read. In the light one over a dark photo, and in the dark one over a light one: the names of the apps lie
# there, and the writing of the bar of Android. Then the menu of an app over it, and letters and display as large as
# Android makes them, where the pane of what is found has little room.
focuses() {
  local theme other before
  before=$(adb shell cat $settings)
  opened "$before"
  chosen '{}'
  for theme in light dark paper monokai; do
    show --es theme $theme; sleep 3
    found focus-$theme vp
  done
  while read -r -u 3 theme other; do
    as_photo $other
    chosen '{"photos": {"'$theme'": "'$other.webp'"}}'
    show --es theme $theme; sleep 4
    found focus-$theme-photo vp
  done 3<<< $'light dark\ndark light'
  chosen '{"photos": {}}'
  show --es theme dark; sleep 3
  swipe 540 900 540 1700 1500; sleep 2.5
  ui hold Telefono Phone; shot focus-menu 1.5
  adb shell input keyevent KEYCODE_BACK; sleep 1; adb shell input keyevent KEYCODE_HOME; sleep 1.5
  adb shell "settings put system font_scale 2.0; wm density 540"; sleep 3
  show --es theme dark; sleep 4
  found focus-large
  adb shell "wm density reset; settings put system font_scale 1.0"; sleep 3
  adb shell "run-as $app rm no_backup/opened.json"
  chosen "$before"
}

# Only for looking at the way of the search: under a finger that stands still, so many dp after the 8 that make it a stroke.
up() { local name=$1 far points=(); shift; for far in "$@"; do points+=("540,$(python3 -c "print(900 + 21 + round($far * 2.625))")"); done; carry $name-up 540,900 "${points[@]}"; }
down() { local name=$1 far points=(); shift; for far in "$@"; do points+=("540,$(python3 -c "print(231 + 21 + round($far * 2.625))")"); done; carry $name-down 540,231 "${points[@]}"; }
way() {
  local name=$1 ups=$2 downs=$3
  shot $name-home 3
  up $name $ups; shot $name-open 2.5
  [ -n "$downs" ] && down $name $downs
  sleep 1; adb shell input keyevent KEYCODE_HOME; shot $name-back 2.5
}
before=$(adb shell cat $settings)
opened "$before"
python3 .github/photo.py > photo.png
adb shell "run-as $app sh -c 'mkdir -p files/photos; cat > files/photos/one.png'" < photo.png
chosen '{"photos": {"light": "one.png"}, "lays": {}}'
show --es theme light; sleep 4
way photo "1 6 12 18 25 37 50 75 100 125 150 175 199" "1 50 104 200 350 520 560 600 640 670 690"
chosen '{"photos": {}}'
for theme in light dark paper; do
  show --es theme $theme; sleep 3
  way $theme "1 12 25 50 100 150 175 199" "1 50 350 520 600 670 690"
done
# With something written, which gives way to the button.
show --es theme light; sleep 3
swipe 540 900 540 1700 1500; sleep 2.5; adb shell input text "oro"; shot typed-open 2
down typed "50 350 520 600 640 670"; shot typed-back 2.5
adb shell input keyevent KEYCODE_HOME; sleep 2
chosen "$(python3 -c '
import json, sys
saved = json.loads(sys.argv[1])
home = saved["home"]
app = next(tile for tile in home["tiles"] if tile.get("app"))
home["tiles"] += [dict(app, id="two", page=1, col=0, row=0), dict(app, id="three", page=2, col=0, row=0)]
print(json.dumps({"home": home}))' "$before")"
show --es theme light; sleep 3
way pages "1 6 12 18 25 37 50 199"
chosen "$before"
adb shell cmd locale set-app-locales $app --user 0 --locales iw-IL; sleep 3
show --es theme light; sleep 3
way mirrored "1 12 25 37 50 100 199"
adb shell cmd locale set-app-locales $app --user 0 --locales it-IT; sleep 3
adb shell "settings put system font_scale 2.0"; sleep 3
show --es theme light; sleep 4
way large "1 12 25 50 100 199"
adb shell "settings put system font_scale 1.0"; sleep 2
adb logcat -d -b crash > $out/crash.txt
adb logcat -d | grep -E "myGlass|myglass| E AndroidRuntime| F AndroidRuntime|RuntimeShader" | grep -vE "AppsFilter|ApkAssets:" | tail -300 > $out/log.txt
exit 0
