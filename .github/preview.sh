#!/bin/bash
# The pictures of the Preview workflow, in groups. preview.sh <group> takes those of one, with an emulator on where nothing
# was done before: no group counts on what another leaves, and no two have a picture with the same name. Once myGlass is
# installed only an emulator that is gone stops a group (emulator_there), and what could be taken is published then too.
# The workflow asks it two things more: preview.sh groups "<names>", which groups to give an emulator to, and
# preview.sh together <folder> "<names>", to make one of what they left.
app=io.github.sirionero.myglass.dev
main=$app/io.github.sirionero.myglass.MainActivity
out=previews
# Each is the function with its name. A group is meant to take 17 minutes at most (see the end): one more costs an
# emulator, not time.
groups="themes library look whole turned veiled phone web playing agenda days family"
# The groups with these names, or all of them, as the workflow wants them. A name that none has stops the run there.
asked() {
  local name chosen=""
  # One by one, whatever is between them, a space, a tab or a new line; and a * is a name like any other, not the files here.
  set -f; set -- $1
  for name in "$@"; do
    [[ " $groups " = *" $name "* ]] && continue
    echo "::error title=only::No group of pictures is called $name. The groups: $groups. Those of the checks want variant: release." >&2
    exit 1
  done
  for name in $groups; do [[ $# = 0 || " $* " = *" $name "* ]] && chosen+=", \"$name\""; done
  echo "[${chosen:2}]"
}
# One of the results of these groups, each as its emulator left them in a folder of its name under $1: the pictures side by
# side, and of the texts one of each name, with the lines of every group under its name. crash.txt is there also when no
# group has anything to say in it. It fails if a group didn't get to its end, or has a picture with the name of another's:
# that one stays in its folder.
together() {
  local name file said whole=yes
  : > "$1/crash.txt"
  for name in $2; do
    if [ ! -f "$1/$name/timings.txt" ]; then
      said="The group $name did not get to its end. Its pictures: $(find "$1/$name" -name '*.png' -size +0 2> /dev/null | wc -l)"
      echo "::error title=$name::$said"
      echo "$said" | tee -a "$1/crash.txt" >> "$1/timings.txt"
      whole=no
    fi
    for file in "$1/$name"/*; do
      if [ ! -s "$file" ]; then
        rm -f "$file"
      elif [[ $file = */timings.txt ]]; then
        cat "$file" >> "$1/timings.txt"; rm "$file"
      elif [[ $file = *.txt ]]; then
        { echo "--- $name ---"; cat "$file"; } >> "$1/${file##*/}"; rm "$file"
      elif [ -e "$1/${file##*/}" ]; then
        echo "::error title=$name::Another group has a picture called ${file##*/} too"
        whole=no
      else
        mv "$file" "$1"
      fi
    done
    rmdir "$1/$name" 2> /dev/null
  done
  cat "$1/timings.txt"
  [ $whole = yes ]
}
case "$1" in
  groups) asked "$2"; exit ;;
  together) together "$2" "$3"; exit ;;
esac
group=$1
[[ -n "$group" && " $groups " = *" $group "* ]] || { echo "Which group of pictures? One of: $groups"; exit 1; }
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
# With the emulator gone the group ends here, red. The pictures after would all be empty, and adb logcat, which the end of
# this asks for what Android wrote, waits for a device until the workflow stops it.
emulator_there() { timeout 60 adb wait-for-device shell true || { echo "::error title=$group::The emulator is gone"; exit 1; }; }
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
  [ -s "$file" ] || emulator_there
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
adb install -r -g "${APK:-app/build/outputs/apk/debug/app-debug.apk}" || { echo "::error title=$group::myGlass did not install"; exit 1; }
ui settle 60
adb shell cmd locale set-app-locales $app --user 0 --locales it-IT
# Here the search keeps nothing («Tieni la ricerca» on No): one closed with something written would come back in the next picture
# of an empty one, with what the web said for it (search/Keeping.kt). Those pictures are in the groups keep and keep-seen of the
# release.
adb shell "run-as $app sh -c 'mkdir -p files; cat > files/search.json'" <<< '{"keep":0}'
adb shell cmd role add-role-holder android.app.role.HOME $app 0
adb shell input keyevent KEYCODE_WAKEUP; adb shell wm dismiss-keyguard
# The Home that the emulator comes with hangs now and then while Android starts: the key that unlocks the screen reaches
# it before it has a window. What Android says about it stays over everything until it is answered.
ui has "Quickstep isn't responding" && ui tap "Close app"
adb logcat -c

# Every group goes through the welcome of the first time, and one has its picture: myGlass is the Home already.
show --es theme light; shot first-run 6
[ $group = themes ] || rm $out/first-run.png
adb shell input keyevent KEYCODE_HOME; sleep 2

# What was chosen is written by hand, laid over what is saved: the app is held still meanwhile, or it would write its own
# over it, and starts again.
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
# The photo that .github/photo.py makes, there too.
one_photo() {
  python3 .github/photo.py > photo.png
  adb shell "run-as $app sh -c 'mkdir -p files/photos; cat > files/photos/one.png'" < photo.png
}
# The search pulled down, with nothing else on the screen: in the hand of the finger, where its button begins to be its
# field, half way and nearly there; then as it opens, and with what some letters find. Where two others are given, there are
# these first, for something that has only two rows.
found() {
  carry $1-half 540,900 540,987 540,1184 540,1400; shot $1 2.5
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
# Aspetto below its themes, and the Home as it is made there, in a light theme, in a dark one and in one with a colour of
# its own.
look() {
  local theme before
  one_photo
  adb shell "run-as $app sh -c 'cd files/photos; cp one.png two.png'"
  # Not from the standard input, which adb would read.
  while read -r -u 3 theme what; do
    chosen "$what"
    show --es theme $theme; shot laid-home-$theme 4
    show --es theme $theme --es screen look; sleep 2
    swipe 540 1900 540 500 1500; shot look-more-$theme 2
    reach Regola; shot laid-$theme 4
    ui tap Fine; sleep 2
    swipe 540 1900 540 500 1500; shot look-end-$theme 2
    adb shell input keyevent KEYCODE_HOME; sleep 1
  done 3<<'CHOSEN'
paper {"photos": {"paper": "one.png"}, "lays": {"one.png": {"x": 0.7, "zoom": 1.2, "blur": 0.35, "dark": 0.55}}, "iconShape": "circle"}
dark {"photos": {}, "lays": {"dark": {"x": 0.3, "y": 0.35, "zoom": 1.8}}, "iconShape": "drop"}
amber {"photos": {"amber": "two.png"}, "lays": {"two.png": {"x": 0.28, "blur": 0.7}}, "iconShape": "hexagon"}
CHOSEN
  # The light theme over the same photo, as it is and then made dark: there the pane that a widget needs is a veil with the
  # white writing of that Home on it, and not a white sheet, which would be the brightest thing there. And a dark theme
  # over the dark one: its own glass, written on in white too, and not a white veil.
  chosen '{"photos": {"light": "one.png", "dark": "one.png"}, "lays": {}, "iconShape": "squircle"}'
  show --es theme light; shot laid-home-light 4
  chosen '{"lays": {"one.png": {"dark": 0.3}}}'
  show --es theme light; shot laid-home-light-dark 4
  # And the page where that photo is laid: the icons on it are those of the Home that it has turned, on the plate they have there.
  show --es theme light --es screen look; sleep 2
  reach Regola; shot laid-light-dark 4
  ui tap Fine; sleep 2; adb shell input keyevent KEYCODE_HOME; sleep 1
  show --es theme dark; shot laid-home-dark-dark 4
  # The accent of the Home taken from its photo, with the torch, whose file gives it the glass of the theme, in the words of the phone
  # as the page of the widgets puts it, and the day on a pane put there from its menu: under Scuro over the photo darkened as much as
  # for Carta, where the glass of the theme is read and is the glass of the Home, with no veil; and under Chiaro over the photo as it
  # is, where all lies on the veil of a turned Home, as in the drawing of the 0.8.0 (7-colore-della-foto.png), beside laid-home-light.
  before=$(adb shell cat $settings)
  chosen "$(python3 -c '
import json, sys
home = json.loads(sys.argv[1])["home"]
torch = json.load(open("app/src/main/assets/widgets/9-torch.json"))
words = torch.pop("texts", {}).get("it", {})
for part in torch["parts"]:
    if "text" in part:
        part["text"] = words.get(part["text"], part["text"])
last = max((tile for tile in home["tiles"] if tile.get("app") and not tile.get("page")), key=lambda tile: (tile.get("row", 0), tile.get("col", 0)))
home["tiles"] = [tile for tile in home["tiles"] if tile is not last] + [{"id": "torch", "widget": torch, "col": last.get("col", 0), "row": last.get("row", 0), "w": 1, "h": 1}]
for tile in home["tiles"]:
    if (tile.get("widget") or {}).get("name", {}).get("en") == "Today":
        tile["panel"] = "on"
print(json.dumps({"home": home, "tunings": {"dark": {"accent": "photo"}, "light": {"accent": "photo"}}}))' "$before")"
  chosen '{"lays": {"one.png": {"dark": 0.55}}}'
  show --es theme dark; shot laid-home-dark-photo 4
  chosen '{"lays": {}}'
  show --es theme light; shot laid-home-light-photo 4
  chosen "$(python3 -c 'import json, sys; saved = json.loads(sys.argv[1]); print(json.dumps({key: saved.get(key, {}) for key in ("home", "tunings", "lays")}))' "$before")"
  # Over that photo with the phone followed: Android goes dark, and light again, and only the theme is another. Taken at
  # once, while the Home may not have looked at its widgets yet, for what is under them to be seen: a veil, and no sheet.
  chosen '{"follow": true, "day": "light", "night": "dark"}'
  show; shot follow-day 4
  for now in evening:yes morning:no; do
    adb shell cmd uimode night ${now#*:} > /dev/null
    for try in 1 2 3; do adb exec-out screencap -p > "$out/follow-${now%:*}-$try.png"; done
  done
  cards
}
# Homes over a photo, as the lines on 3 say them: a name for the pictures, a theme, and what is chosen for it. With a folder,
# a large one and one in the dock, and a widget whose file wants glass whatever the wallpaper: as it is, with a folder open,
# the list of the apps, what is found there, the search alone, and the Home being changed. Of one that its photo has turned
# around the page of the widgets too, and the editor of one, where a widget is seen as it is on that Home, on the plane of the
# theme and over that wallpaper, and the time in it chosen: of another those pages are what they are over any wallpaper.
homes() {
  local first name theme with
  first=$(adb shell cat $settings)
  while read -r -u 3 name theme with; do
    chosen "$(python3 -c '
import json, sys
home = json.loads(sys.argv[1])["home"]
widgets = [tile for tile in home["tiles"] if tile.get("widget")]
apps = [tile["app"] for tile in home["tiles"] if tile.get("app")]
widgets[1]["widget"]["base"] = {"ground": "glass"}
home["tiles"] = widgets + [
    {"id": "small", "folder": {"apps": apps[:5], "name": "Insieme"}, "row": 4},
    {"id": "large", "folder": {"apps": apps, "name": "Grande"}, "col": 2, "row": 4, "w": 2, "h": 2},
] + [{"id": f"app-{at}", "app": app, "col": col, "row": row} for at, (app, col, row) in enumerate(zip(apps[5:], (1, 0, 1), (4, 5, 5)))]
home["dockFolders"] = {"docked": {"apps": [home["dock"][1], *apps[:3]]}}
home["dock"][1] = "folder:docked"
print(json.dumps(json.loads(sys.argv[2]) | {"home": home}))' "$first" "$with")"
    show --es theme $theme; shot $name 4
    ui tap Insieme; shot $name-folder 3
    adb shell input keyevent KEYCODE_HOME; sleep 2
    pull $name-list 540 1500 540 500 1500
    ui tap "Cerca app e altro"; sleep 1.5; adb shell input text "ca"; shot $name-found 2
    adb shell input keyevent KEYCODE_HOME; sleep 2
    # The search alone, which is the only one that darkens the wallpaper, behind its glass and behind the names of the apps.
    pull $name-focus 540 900 540 1700 1500
    adb shell input text "ca"; shot $name-focus-found 2
    if [[ $name = turned-light* ]]; then
      # With the menu of the first app that it has found over it.
      swipe 170 546 170 546 4000; shot $name-focus-menu 1.5
      adb shell input keyevent KEYCODE_BACK; sleep 1
    fi
    adb shell input keyevent KEYCODE_HOME; sleep 2
    show --es theme $theme --es screen edit; shot $name-edit 3
    adb shell input keyevent KEYCODE_HOME; sleep 1
    [[ $name = turned-* ]] || continue
    show --es theme $theme --es screen gallery; shot $name-gallery 4
    adb shell input keyevent KEYCODE_HOME; sleep 1
    show --es theme $theme --es screen editor; shot $name-editor 4
    adb shell input tap 420 785; shot $name-editor-part 1.5
    adb shell input keyevent KEYCODE_HOME; sleep 1
  done
  chosen "$(python3 -c 'import json, sys; print(json.dumps({"home": json.loads(sys.argv[1])["home"], "photos": {}, "lays": {}}))' "$first")"
}
# A Home that the photo behind it has turned, a light theme over a dark one or a dark theme over a light one: what lies on it
# is written as the names of the apps are, and what covers it as the theme is.
turned() {
  local theme before
  one_photo
  adb shell "run-as $app sh -c 'cat > files/photos/light.webp'" < app/src/main/assets/wallpapers/light.webp
  # In the last all is dark but for a lamp right behind the way into search, which has to be read over it as well.
  python3 .github/photo.py lamp > lamp.png
  adb shell "run-as $app sh -c 'cat > files/photos/lamp.png'" < lamp.png
  homes 3<<'TURNED'
turned-light light {"photos": {"light": "one.png"}, "lays": {}}
turned-light-dark light {"photos": {"light": "one.png"}, "lays": {"one.png": {"dark": 0.3}}}
turned-paper paper {"photos": {"paper": "one.png"}, "lays": {}}
turned-paper-dark paper {"photos": {"paper": "one.png"}, "lays": {"one.png": {"dark": 0.3}}}
turned-dark dark {"photos": {"dark": "light.webp"}, "lays": {}}
turned-lamp light {"photos": {"light": "lamp.png"}, "lays": {}}
TURNED
  # And the two widgets that have something in the accent with nothing in their files that says so: the middle of a dial, with its
  # second hand, and today in a month. It is the accent that all the rest of that Home has.
  before=$(adb shell cat $settings)
  chosen "$(python3 -c '
import json, sys
home = json.loads(sys.argv[1])["home"]
dial, month = (json.load(open(f"app/src/main/assets/widgets/{name}.json")) for name in ("4-dial", "5-month"))
dial["parts"][0]["seconds"] = True
two = [{"id": "dial", "widget": dial, "w": 2, "h": 2}, {"id": "month", "widget": month, "col": 2, "w": 2, "h": 2}]
print(json.dumps({"home": home | {"tiles": two + [tile for tile in home["tiles"] if tile.get("app")]}, "photos": {"light": "one.png"}}))' "$before")"
  show --es theme light; shot turned-accent 4
  # The same Home with the accent taken from its photo, as the drawing of the 0.8.0 has it (7-colore-della-foto.png): that is all its
  # accent then, and of nothing that covers it. Being changed, where «Fine» is of that accent too; in Regola, over the photo, where
  # its «Fine» is; and over the photo darkened, where the colour is the same: it is looked for before the darkening.
  chosen '{"tunings": {"light": {"accent": "photo"}}}'
  show --es theme light; shot turned-photo 4
  show --es theme light --es screen edit; shot turned-photo-edit 3
  adb shell input keyevent KEYCODE_HOME; sleep 1
  show --es theme light --es screen look; sleep 2
  reach Regola; shot turned-photo-adjust 4
  ui tap Fine; sleep 2; adb shell input keyevent KEYCODE_HOME; sleep 1
  chosen '{"lays": {"one.png": {"dark": 0.3}}}'
  show --es theme light; shot turned-photo-dark 4
  chosen "$(python3 -c 'import json, sys; saved = json.loads(sys.argv[1]); print(json.dumps({"home": saved["home"], "photos": {}, "lays": saved.get("lays", {}), "tunings": saved.get("tunings", {})}))' "$before")"
  # The same two over the wallpaper of the theme, with the widgets of the other apps and the choice of an app for a widget.
  for theme in dark paper; do
    show --es theme $theme --es screen gallery; shot gallery-$theme 4
    ui tap "Dalle tue app"; shot gallery-apps-$theme 3
    adb shell input keyevent KEYCODE_HOME; sleep 1
    show --es theme $theme --es screen editor; shot editor-$theme 4
    adb shell input tap 420 785; shot editor-part-$theme 1.5
    adb shell input keyevent KEYCODE_BACK; sleep 1
    ui tap App; shot editor-apps-$theme 3
    adb shell input keyevent KEYCODE_HOME; sleep 1
  done
}
# A theme over a photo of its own side on which its glass isn't read, where all lies on a veil: a dark one over the dark photo
# and one over that photo as it is, and a light one over a light photo with dark woods in it.
veiled() {
  one_photo
  python3 .github/photo.py day > day.png
  adb shell "run-as $app sh -c 'cat > files/photos/day.png'" < day.png
  homes 3<<'VEILED'
veil-dark dark {"photos": {"dark": "one.png"}, "lays": {"one.png": {"dark": 0.3}}}
veil-monokai monokai {"photos": {"monokai": "one.png"}, "lays": {}}
veil-light light {"photos": {"light": "day.png"}, "lays": {"day.png": {"y": 0.62, "zoom": 1.25}}}
VEILED
  # That light photo again, where it has no woods: there is less light around the names there, and no veil.
  chosen '{"photos": {"light": "day.png"}, "lays": {"day.png": {"y": 0.2, "zoom": 2}}}'
  show --es theme light; shot names-on-light 4
  chosen '{"photos": {}, "lays": {}}'
}
# The rest of the group look.
cards() {
  local theme try
  # The cards that are closed until they are touched, where white knobs are on white panels. With its sliders moved the
  # card of the glass says so, and is told by that from the icons of glass, which have its name.
  chosen '{"photos": {}, "lays": {}, "iconShape": "square", "tunings": {"paper": {"frost": 0.7}}}'
  show --es theme paper --es screen look; sleep 2
  unfold "A modo tuo" Trasparenza; shot look-glass 3
  unfold "Tutto in un file" Esporta; shot look-copy 3
  unfold "Scambia temi" Condividi; shot look-exchange 3
  # The last of them, Binks: Bitcoin, Lightning, and no wallet to open it, which this emulator hasn't got. Of what is
  # copied then Android shows a preview for some seconds: gone before the next picture. Then Lightning on a dark page.
  unfold "Offri un liquore a Binks" Bitcoin; shot look-binks 3
  ui tap Lightning; shot look-binks-lightning 3
  ui tap "Apri nel portafoglio"; shot look-binks-no-wallet 2; sleep 6
  adb shell input keyevent KEYCODE_HOME; sleep 1
  show --es theme dark --es screen look; sleep 2
  for try in $(seq 10); do ui has "Offri un liquore a Binks" > /dev/null && break; swipe 540 2000 540 700 1500; sleep 1; done
  unfold "Offri un liquore a Binks" Bitcoin; ui tap Lightning; shot look-binks-lightning-dark 3
  adb shell input keyevent KEYCODE_HOME; sleep 1
  show --es theme light; shot shape-light 3
  # The icons in a widget have the same shape: for two pictures the first widget of the Home has the apps of the dock in it.
  local before
  before=$(adb shell cat $settings)
  chosen "$(python3 -c '
import json, sys
home = json.loads(sys.argv[1])["home"]
widget = next(tile["widget"] for tile in home["tiles"] if tile.get("widget"))
widget["parts"] = [{"kind": "app", "app": app, "x": 0.1 + at % 2 * 0.45, "y": 0.1 + at // 2 * 0.45, "w": 0.35, "h": 0.35} for at, app in enumerate(home["dock"])]
print(json.dumps({"home": home, "iconShape": "drop"}))' "$before")"
  show --es theme light; shot shape-widget-light 3
  show --es theme paper; shot shape-widget-paper 3
  # On a Home that a photo has turned they go with it, as the icons beside the widget do.
  chosen '{"photos": {"paper": "one.png"}}'
  show --es theme paper; shot shape-widget-paper-dark 4
  # And so have the apps that the search finds, and those opened more, which are there before anything is written.
  opened "$before"
  chosen "$(python3 -c 'import json, sys; print(json.dumps(json.loads(sys.argv[1]) | {"iconShape": "drop", "photos": {}}))' "$before")"
  show --es theme light; sleep 2
  pull shape-most 540 900 540 1700 1500
  adb shell input text "ca"; shot shape-found 2
  adb shell input keyevent KEYCODE_HOME; sleep 1.5
  chosen "$before"
  # A light theme over a dark picture and a dark one over a bright picture: each over the wallpaper of the other, as a
  # photo. With its slider moved by nothing that is seen the glass covers as the theme says, which is the picture
  # before; by itself, as much as it takes to read. The frost makes the card say that it was changed (see above).
  local other
  while read -r -u 3 theme other; do
    as_photo $other
    chosen '{"photos": {"'$theme'": "'$other.webp'"}, "iconShape": "squircle", "tunings": {"'$theme'": {"clear": 0.501}}}'
    show --es theme $theme; shot read-$theme-before 4
    chosen '{"tunings": {"'$theme'": {"frost": 0.51}}}'
    show --es theme $theme; shot read-$theme-after 4
    show --es theme $theme --es screen look; shot read-$theme-cards 3
    unfold "A modo tuo" Trasparenza; shot read-$theme-look 3
    adb shell input keyevent KEYCODE_HOME; sleep 1
  done 3<<< $'light dark\ndark light'
  # With letters and display as large as Android makes them: the bar of the Home that is being changed, whole on a screen
  # that is 320 dp wide now, and the top of Look.
  adb shell "settings put system font_scale 2.0; wm density 540"; sleep 3
  show --es theme dark --es screen edit; shot edit-large 4
  adb shell input keyevent KEYCODE_HOME; sleep 2
  show --es theme dark --es screen look; shot look-large 4
  # There the card that lays the wallpaper is taller than its place: what is chosen scrolls, and the button that takes it
  # back is always in sight under it, whole, as is the one that ends over it.
  # The page is much longer, too: the card of the wallpaper is some screens down.
  for try in $(seq 8); do ui has Regola > /dev/null && break; swipe 540 2000 540 700 1500; sleep 1; done
  # Its two buttons have no room beside the miniature here: they are under it.
  shot look-large-wallpaper 2
  reach Regola; shot laid-large 4
  # Where the card has no room it scrolls under a finger beside the name of a slider, and the button stays where it is; as large as
  # this it has room here, and nothing moves.
  swipe 900 1590 900 700 1500; swipe 900 1590 900 700 1500; shot laid-large-end 2
  adb shell input keyevent KEYCODE_HOME; sleep 1
  adb shell "wm density reset; settings put system font_scale 1.0"; sleep 3
  chosen '{"photos": {}, "tunings": {}}'
}
# The themes after the first three, by their files.
others=$(ls app/src/main/assets/themes | sed -n 's/\.json$//p' | grep -vxE 'light|dark|monokai')

# The page in front further down, 1500 pixels or $1, by a finger that stops before it is lifted: the page does not go on by
# itself, and two pictures one after the other have more than a third of the screen in common.
step_down() {
  local far=${1:-1500}
  adb shell "input motionevent DOWN 540 2050; input motionevent MOVE 540 $((2050 - far / 4)); input motionevent MOVE 540 $((2050 - far / 2));
    input motionevent MOVE 540 $((2050 - far * 3 / 4)); input motionevent MOVE 540 $((2050 - far))"
  sleep 0.5
  adb shell input motionevent UP 540 $((2050 - far))
  sleep 1
}
# Touches a text if it is on the screen away from its edges, where a finger can touch it: true if it did.
touch_if_there() {
  local at
  at=$(ui has "$1" | sed -n 's/^has .* at \([0-9]*\),\([0-9]*\)$/\1 \2/p')
  [ -n "$at" ] || return 1
  set -- $at
  [ $2 -gt 300 ] && [ $2 -lt 2100 ] || return 1
  adb shell input swipe $1 $2 $1 $2 60
}
# The page in front from where it is to its end, a picture at a time, $1-1, $1-2...: until a finger moves it no more. On the
# way it opens the cards that say the texts after the name, in their order, each as soon as it is on the screen: after the
# picture with it closed, and with one more where the page is then, because a card that opens brings what it has into
# sight, and the page jumps.
to_the_end() {
  local name=$1 part=0 last=""; shift
  while [ $part -lt 30 ]; do
    part=$((part + 1))
    shot $name-$part 1.5
    if [ "$(md5sum < $out/$name-$part.png)" = "$last" ]; then rm $out/$name-$part.png; break; fi
    last=$(md5sum < $out/$name-$part.png)
    if [ $# -gt 0 ] && touch_if_there "$1" > /dev/null; then shift; sleep 1.5; continue; fi
    step_down
  done
  [ $# -eq 0 ] || echo "$name: $* not found on the page"
}
# Scrolls the page down to a text, as far as it takes, and touches it.
reach_far() {
  local try
  for try in $(seq 14); do ui tap "$1" > /dev/null && return; swipe 540 1900 540 1000 1500; sleep 1; done
  echo "$1 was not found on the page"
}
# The box of the last thing on the screen with that name, "left top right bottom": of a slider, which has its title over it.
box_of() {
  python3 -c 'import sys; sys.path.insert(0, ".github"); import ui
boxes = [box for names, box in ui.nodes() if sys.argv[1] in names and len(box) == 4]
print(*boxes[-1]) if boxes else None' "$1"
}
# What the debug build writes in the log of the glass when myGlass leaves the screen: it leaves it for Android's settings, and
# comes back with Back, which brings no intent, and so leaves the page as it was.
glass_said() {
  adb shell am start -W -a android.settings.SETTINGS > /dev/null; sleep 3
  adb logcat -d -s myGlass:D | grep -o 'Glass: .*' | tail -n 1
  adb shell input keyevent KEYCODE_BACK; sleep 2
}
# Aspetto whole, from its top to its end, in every theme: over each choice how it is now, and under it a line at most. With
# the cards of the grid and of the glass open: a slider of the glass moved by nothing that is seen makes the card of the
# glass say "A modo tuo", words that nothing else on the page has, and the card of the grid says the grid. Then with the
# phone followed, by day: the night chosen, which the whole page puts on; the Home button, after which the Home is in the
# theme of the day, and Aspetto again, which has forgotten the night; the night chosen again and the page closed by its
# Chiudi, and once more by Back: the day comes back before the page fades, and the first two pictures after it are of the
# fading at most, at a frame a second. The piece of the Home of the glass under a finger
# that slides along Trasparenza, whole-glass-1…3: in the log how many shaders there were, before and after, and they are
# as many. Last the page with letters and display as large as Android makes them, in a dark theme.
whole() {
  local theme all left top right bottom x y before after
  all=$(ls app/src/main/assets/themes | sed -n 's/\.json$//p')
  chosen "$(python3 -c 'import json, sys; print(json.dumps({"tunings": {theme: {"clear": 0.501} for theme in sys.argv[1:]}}))' $all)"
  for theme in $all; do
    show --es theme $theme --es screen look; sleep 3
    to_the_end whole-$theme "4 × 6" "A modo tuo"
    adb shell input keyevent KEYCODE_HOME; sleep 1
  done
  chosen '{"follow": true, "day": "light", "night": "monokai"}'
  show --es screen look; sleep 3
  shot whole-follow-day 2
  ui tap "Di notte"; shot whole-follow-night 3
  step_down; shot whole-follow-night-2 2
  adb shell input keyevent KEYCODE_HOME; shot whole-follow-home 3
  show --es screen look; shot whole-follow-again 3
  ui tap "Di notte"; sleep 3; ui tap Chiudi
  for try in 1 2; do adb exec-out screencap -p > "$out/whole-follow-closing-$try.png"; done
  shot whole-follow-closed 2
  show --es screen look; sleep 3
  ui tap "Di notte"; sleep 3; adb shell input keyevent KEYCODE_BACK
  for try in 1 2; do adb exec-out screencap -p > "$out/whole-follow-back-$try.png"; done
  shot whole-follow-back 2
  adb shell input keyevent KEYCODE_HOME; sleep 1
  show --es theme light --es screen look; sleep 3
  for try in 1 2 3; do reach_far "A modo tuo"; sleep 2; ui has Trasparenza > /dev/null && break; done
  read left top right bottom <<< "$(box_of Trasparenza)"
  [ "${bottom:-0}" -gt 1800 ] && step_down $((bottom - 1400))
  before=$(glass_said)
  read left top right bottom <<< "$(box_of Trasparenza)"
  if [ -n "$bottom" ]; then
    x=$(((left + right) / 2)) y=$(((top + bottom) / 2))
    carry whole-glass $x,$y $((x + 120)),$y $((x + 240)),$y $((x + 360)),$y
    after=$(glass_said)
    echo "::notice title=$group::Before a finger on Trasparenza: ${before:-nothing said}. After it: ${after:-nothing said}"
  else
    echo "::warning title=$group::Trasparenza was not found on the page"
  fi
  adb shell input keyevent KEYCODE_HOME; sleep 1
  adb shell "settings put system font_scale 2.0; wm density 540"; sleep 3
  show --es theme dark --es screen look; sleep 4
  to_the_end whole-large "4 × 6" "A modo tuo"
  adb shell input keyevent KEYCODE_HOME; sleep 1
  adb shell "wm density reset; settings put system font_scale 1.0"; sleep 3
}

# The Home of the first three. Of each of the others the list of apps, the search and Look too, and no more, so that one added
# tomorrow is in the pictures without making them much longer.
# The welcome as on a new phone, with another Home: on a light phone with each of its three themes in the middle, and on a
# dark one; with letters and display as large as Android makes them, at the top and scrolled down; on a screen of 360 by
# 640. Each time opened anew, past the Home of its theme, or the one before would stay on its page. Then with myGlass the
# Home already, with letters and display as large as Android makes them, where Comincia is wider than a card, and as they
# come; and on its way out, slowed down: the card in the middle grows into the Home.
welcomes() {
  local other theme part
  other=$(adb shell cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME |
    grep -oE '^ *[A-Za-z0-9_.]+/' | tr -d ' /' | grep -vxE "$app|com.android.settings" | head -n 1)
  adb shell cmd role add-role-holder android.app.role.HOME $other 0; sleep 2
  # Laguna, chosen two seconds before, has its card after more than five: its icons of glass are made together with
  # those of its Home, which has just changed.
  for theme in light dark lagoon; do
    show --es theme $theme; sleep 2
    show --es screen welcome; shot welcome-$theme 12
  done
  weigh "the welcome"
  adb shell cmd uimode night yes; sleep 3
  show --es theme dark; sleep 2
  show --es screen welcome; shot welcome-night 4
  adb shell cmd uimode night no; sleep 3
  adb shell "settings put system font_scale 2.0; wm density 540"; sleep 3
  show --es theme light; sleep 2
  show --es screen welcome; shot welcome-large 4
  swipe 540 900 540 300 1500; shot welcome-large-end 2
  adb shell "wm density reset; settings put system font_scale 1.0"; sleep 3
  adb shell "wm size 1080x1920; wm density 480"; sleep 3
  show --es theme light; sleep 2
  show --es screen welcome; shot welcome-small 4
  adb shell "wm size reset; wm density reset"; sleep 3
  adb shell cmd role add-role-holder android.app.role.HOME $app 0; sleep 2
  adb shell "settings put system font_scale 2.0; wm density 540"; sleep 3
  show --es theme light; sleep 2
  show --es screen welcome; shot welcome-home-large 4
  adb shell "wm density reset; settings put system font_scale 1.0"; sleep 3
  show --es theme light; sleep 2
  show --es screen welcome; shot welcome-home 4
  adb shell settings put global animator_duration_scale 20
  ui tap Comincia
  for part in 1 2 3 4; do adb exec-out screencap -p > $out/welcome-going-$part.png; sleep 0.5; done
  sleep 4; adb shell settings put global animator_duration_scale 1
  shot welcome-gone 2
  weigh "past the welcome"
  adb shell input keyevent KEYCODE_HOME; sleep 1
}
themes() {
  local theme row part
  welcomes
  for theme in light dark monokai; do
    show --es theme $theme
    shot home-$theme 4
  done
  weigh "the Home, after three themes"

  for theme in $others; do
    show --es theme $theme; shot home-$theme 4
    pull library-$theme 540 1500 540 500 1500
    adb shell input keyevent KEYCODE_HOME; sleep 2
    # That of the white one is among those of focuses.
    [ $theme = paper ] || found focus-$theme
    show --es theme $theme --es screen look; shot look-$theme 3
    adb shell input keyevent KEYCODE_HOME; sleep 1
  done
  # Their cards in Look are to the right of the first three: the row, a screen at a time, with the first of them
  # chosen, until it goes no farther: a picture that is the one before it again goes, and is the last; then the last one
  # is chosen with a finger, by its name, as a person would.
  row=($others)
  if [ ${#row[@]} -gt 0 ]; then
    show --es theme ${row[0]} --es screen look; sleep 3
    for part in $(seq 2 $(( (${#row[@]} + 1) / 2 + 1 ))); do
      swipe 1000 650 80 650 1500; shot look-row-$part 2
      if cmp -s $out/look-row-$part.png $out/look-row-$((part - 1)).png; then rm $out/look-row-$part.png; break; fi
    done
    ui tap "$(python3 -c 'import json, sys; print(json.load(open(sys.argv[1]))["name"]["it"])' app/src/main/assets/themes/${row[-1]}.json)"
    shot look-row-chosen 3
    adb shell input keyevent KEYCODE_HOME; sleep 1
  fi
  weigh "after the Home, the list of the apps, the search and Aspetto of every other theme"
}

# The private space of Android at the end of the list of the apps: made from the shell as Settings makes it, with the clock
# of the emulator in it, then open, locked and open again, under Scuro and Chiaro, and its clock found by the search beside
# that of the phone. Then it goes, for the pictures after.
private_space() {
  local user theme
  user=$(adb shell pm create-user --profileOf 0 --user-type android.os.usertype.profile.PRIVATE Privato | sed -n 's/.*created user id \([0-9]*\).*/\1/p')
  if [ -z "$user" ]; then echo "private_space: the emulator makes no private space"; return; fi
  adb shell pm install-existing --user $user com.android.deskclock > /dev/null
  adb shell am start-user -w $user > /dev/null
  ui settle 60
  for theme in dark light; do
    show --es theme $theme; sleep 3
    swipe 540 1500 540 500 1500; sleep 2
    swipe 540 1900 540 600 800; sleep 1; swipe 540 1900 540 600 800; shot space-open-$theme 2.5
    ui tap "Blocca lo spazio privato" "Lock the private space"; shot space-locked-$theme 3
    ui tap "Sblocca lo spazio privato" "Unlock the private space"; sleep 5; shot space-unlocked-$theme 2.5
    adb shell input keyevent KEYCODE_HOME; sleep 1.5
  done
  swipe 540 900 540 1700 1500; sleep 2.5; adb shell input text "oro"; shot space-found 2
  adb shell input keyevent KEYCODE_HOME; sleep 1.5
  adb shell pm remove-user $user > /dev/null; sleep 3
}

# Holds a finger on the glass over a name, $2 of its width across it and $3 of that up from it: a collection, where no app is.
hold_over() {
  python3 - "$@" <<'EOF'
import sys
sys.path.insert(0, ".github")
from ui import adb, nodes
text, across, up = sys.argv[1], float(sys.argv[2]), float(sys.argv[3])
for names, box in nodes():
    if len(box) == 4 and text in names:
        wide = box[2] - box[0]
        x, y = int(box[0] + across * wide), int(box[1] - up * wide)
        adb("shell", "input", "swipe", str(x), str(y), str(x), str(y), "4000")
        print(f"hold over {text} at {x},{y}")
        sys.exit(0)
print("not found:", text)
sys.exit(1)
EOF
}
# Holds the last thing on the screen with that name: of two, the one that is drawn over the other.
hold_last() {
  python3 - "$@" <<'EOF'
import sys
sys.path.insert(0, ".github")
from ui import adb, nodes
text = sys.argv[1]
found = [box for names, box in nodes() if len(box) == 4 and text in names]
if not found:
    print("not found:", text)
    sys.exit(1)
x, y = (found[-1][0] + found[-1][2]) // 2, (found[-1][1] + found[-1][3]) // 2
adb("shell", "input", "swipe", str(x), str(y), str(x), str(y), "4000")
print(f"hold the last {text} of {len(found)} at {x},{y}")
EOF
}
# Holds the largest thing on the screen whose words begin with these: of the widgets that show the same, the one of most cells.
hold_largest() {
  python3 - "$@" <<'EOF'
import sys
sys.path.insert(0, ".github")
from ui import adb, nodes
text = sys.argv[1]
found = [box for names, box in nodes() if len(box) == 4 and any(name.startswith(text) for name in names)]
if not found:
    print("not found:", text)
    sys.exit(1)
box = max(found, key=lambda box: (box[2] - box[0]) * (box[3] - box[1]))
x, y = (box[0] + box[2]) // 2, (box[1] + box[3]) // 2
adb("shell", "input", "swipe", str(x), str(y), str(x), str(y), "4000")
print(f"hold the largest {text} of {len(found)} at {x},{y}")
EOF
}
# An app held on a collection, with its menu, and one held in the collection of the calls once it is open: each lifted from
# where it is, as large as it is and flat as on the glass. The one that is open is closed with the way back, after its menu.
held_in_collections() {
  ui hold Orologio Clock; shot collections-menu-$1 2
  adb shell input keyevent KEYCODE_BACK; sleep 2
  hold_over "Chiamate e messaggi" 0.73 0.3; sleep 2.5
  hold_last Contatti; shot collection-menu-$1 2
  adb shell input keyevent KEYCODE_BACK; sleep 2
  adb shell input keyevent KEYCODE_BACK; sleep 2
}
# The list in collections, as it is chosen in Aspetto, under Scuro and Chiaro: the collections at the top and at the end, one
# open and closed with the way back, then the list from A to Z that the field brings with the keyboard, scrolled, with a
# finger on its letters, back to the collections with the way back, and what some letters find. Those of the dock count as
# opened, for the most used. No collection of the emulator has more than four apps, nor the small ones in its last place: the
# one of the calls is held where its fourth app would be. Apps held on them, and under Laguna too, whose icons are of glass.
collections() {
  local before theme
  before=$(adb shell cat $settings)
  opened "$before"
  chosen '{"collections": true}'
  for theme in dark light; do
    show --es theme $theme; sleep 3
    pull collections-$theme 540 1500 540 500 1500
    held_in_collections $theme
    # Its end, where it is longer than the screen: where all of it is in one, the picture is the first one again, and goes.
    swipe 540 1900 540 600 800; shot collections-$theme-end 2.5
    cmp -s $out/collections-$theme-end.png $out/collections-$theme.png && rm $out/collections-$theme-end.png
    hold_over "Chiamate e messaggi" 0.73 0.3; shot collection-open-$theme 2.5
    adb shell input keyevent KEYCODE_BACK; shot collection-closed-$theme 2.5
    ui tap "Cerca app e altro" "Search apps and more"; shot a-to-z-$theme 2.5
    # Over the keyboard, which goes; and then on the letters, low on the edge of the pane, which go to the last one.
    swipe 540 1300 540 700 800; shot a-to-z-$theme-scrolled 2.5
    adb shell input tap 996 2100; shot a-to-z-$theme-letter 2
    adb shell input keyevent KEYCODE_BACK; shot a-to-z-$theme-back 2.5
    ui tap "Cerca app e altro" "Search apps and more"; sleep 1.5; adb shell input text "se"; shot a-to-z-$theme-typed 2
    adb shell input keyevent KEYCODE_DEL KEYCODE_DEL; shot a-to-z-$theme-cleared 2
    adb shell input keyevent KEYCODE_HOME; sleep 2
  done
  show --es theme lagoon; sleep 3
  pull collections-lagoon 540 1500 540 500 1500
  held_in_collections lagoon
  adb shell input keyevent KEYCODE_HOME; sleep 2
  weigh "after the collections, one open, and the list from A to Z"
  adb shell "run-as $app rm no_backup/opened.json"
  chosen "$before"
}

# The list of the apps, the pages and the search, also half way under a finger; the measures; the search alone.
library() {
  local try
  show --es theme dark; sleep 3
  pull library 540 1500 540 500 1500
  adb shell input keyevent KEYCODE_HOME; shot home-back 2
  pull library-long 540 1900 540 300 2500
  adb shell input keyevent KEYCODE_HOME; sleep 3
  # Quick, and once: a stroke that the phone tells late, all in one event, opens the list like any other.
  swipe 540 1500 540 900 400; shot library-short 2.5
  ui tap "Cerca app e altro" "Search apps and more"; sleep 1.5; adb shell input text "se"; shot library-typed 1.5
  adb shell input keyevent KEYCODE_HOME; shot home-back 2
  sleep 1.5
  # What a finger has in its hand, half way: the list goes with it for 840 pixels, after the 21 that make a touch a
  # scroll. Left past the middle it goes on alone, pulled away by its apps and left near the Home it goes. The second stop
  # is where the Home has gone and the list has not come yet. The button of the search becomes its field in 525 pixels, here
  # after an eighth of them, a quarter, the half and three quarters; and the field goes with the finger all the way back,
  # 1822 of them, with what was found under it at first, and near the end what is written in it gives way to its button.
  carry library-pull 540,1500 540,1350 540,1269 540,1180 540,850; shot library-pulled 2.5
  carry library-away 540,900 540,1130 540,1630; shot library-gone 2.5
  # While the Home is edited it has one page more. From beside its buttons, where there is nothing to carry away, and not
  # from the edge of the screen, where Android's way back is. And before the search is pulled down, not after it: this
  # finger is where the keyboard of the search was, and here Android takes the window of the keyboard away from two to
  # four seconds after it stops drawing it. A finger that comes down there meanwhile is the keyboard's: myGlass never
  # hears of it, the page stays where it is, and only Android's log says why ("Touched window was removed: ...
  # InputMethod").
  show --es theme dark --es screen edit
  carry page-turn 985,2026 700,2026 400,2026; shot page-turned 2.5
  adb shell input keyevent KEYCODE_HOME; sleep 3
  carry search-pull 540,900 540,987 540,1052 540,1184 540,1315; shot search-pulled 2.5
  adb shell input text "oro"; sleep 2
  carry search-away 540,231 540,383 540,646 540,1302 540,1827; shot search-gone 2.5
  adb shell input keyevent KEYCODE_HOME; sleep 1.5
  weigh "after the list of the apps, a page turned while the Home is edited, and the search, opened and closed"
  # Ten seconds of the Home measured: the word that says so, the list opened and closed meanwhile, and the numbers once
  # the page is back by itself. At a frame a second they say nothing of how fluid it is, but the work is that of a phone.
  # The emulator has no graphics card, and Android counts no memory of pictures there: the page is told a number, as large
  # as one that a phone has shown, so that the line of what myGlass does not keep is in the picture too. The theme comes
  # first: the page counts as it opens, and the wallpaper of the theme before would be counted with this one.
  show --es theme monokai; sleep 3
  show --es screen measures --ei graphics 582; shot measures 3
  ui tap "Registra 10 secondi" "Record 10 seconds"; shot measuring 2
  swipe 540 1500 540 700 800; sleep 1; adb shell input keyevent KEYCODE_HOME
  for try in $(seq 10); do ui has "Registra 10 secondi" "Record 10 seconds" > /dev/null && break; sleep 1; done
  shot measured 2
  weigh "on the page of the measures"
  adb shell input keyevent KEYCODE_HOME; sleep 1.5
  private_space
  focuses
  collections
}

# Dragging on the Home: the first icon to another place, after holding it. The finger is one event at a time: down,
# and still for longer than a long press takes even at a frame a second; then on its way in steps, there for a
# moment, and up. An icon that was dropped leaves the Home being edited, with its buttons. If it is not so the finger
# tries once more, and if not even then there is no picture of a Home on which nothing moved: dragged.txt says what
# was on the screen instead. It has a line also for a first try that failed.
drag() {
  local steps=8 step events="input motionevent DOWN $1 $2; sleep 4"
  for step in $(seq $steps); do
    events="$events; input motionevent MOVE $(($1 + ($3 - $1) * step / steps)) $(($2 + ($4 - $2) * step / steps))"
  done
  adb shell "$events; input motionevent MOVE $3 $4; sleep 0.5; input motionevent UP $3 $4"
}
# The whole phone: the wallpaper given to Android, then its colours outside myGlass.
wall() {
  adb shell am start -W -a android.service.wallpaper.CHANGE_LIVE_WALLPAPER --ecn android.service.wallpaper.extra.LIVE_WALLPAPER_COMPONENT $app/io.github.sirionero.myglass.system.GlassWallpaper
  shot wallpaper-ask 5
  ui tap "Set wallpaper" "Apply" "Imposta sfondo"; sleep 2; shot wallpaper-where 1
  ui tap "Home and lock screens" "Home screen and lock screen" "Home & lock screens" "Set"; sleep 1
  ui tap "Set" "Apply"; sleep 3
}
# What is left: the search and the menu of an app, Look in the first three themes, the page of the widgets and the editor, an
# icon carried elsewhere, and what every theme gives to the phone.
phone() {
  local theme try said
  show --es theme monokai; sleep 3
  pull search-open 540 900 540 1700 1500; adb shell input text "ca"; shot search 2
  adb shell input keyevent KEYCODE_HOME; sleep 1.5
  ui hold Impostazioni Settings; shot menu 1.5
  adb shell input keyevent KEYCODE_BACK; sleep 1
  show --es theme monokai --es screen edit; shot edit 2
  adb shell input keyevent KEYCODE_HOME; sleep 1

  for theme in light dark monokai; do
    show --es theme $theme --es screen look; shot look-$theme 3
    adb shell input keyevent KEYCODE_HOME; sleep 0.6
  done

  show --es theme light --es screen gallery; shot gallery 3
  # The page stops at the same point in every run, with no name cut by its edges: it is one of the pictures of the README.
  carry gallery-more 540,1900 540,1200 540,579; shot gallery-more 2
  # And at its end, where the last of them are, Countdown, Phone and Torch, and whatever comes after them: a page that can go
  # no farther stops at the same point too.
  for try in 1 2 3; do swipe 540 1900 540 400 250; sleep 1; done
  shot gallery-end 3
  adb shell input keyevent KEYCODE_HOME; sleep 1

  # The editor: a part touched, dragged, a new one added, saved on the Home.
  show --es theme monokai --es screen editor; shot editor 3
  adb shell input tap 420 560; shot editor-part 1.5
  swipe 420 560 560 640 600; shot editor-dragged 1.2
  adb shell input keyevent KEYCODE_BACK; sleep 1
  ui tap Anello Ring; shot editor-ring 1.5
  ui tap Salva Save; shot editor-saved 2.5

  for try in 1 2; do
    show --es theme light
    adb shell input keyevent KEYCODE_HOME; sleep 1
    drag 160 1480 900 1980; sleep 2
    if said=$(ui has Fine Done); then
      shot dragged 1
      break
    fi
    echo "dragged, try $try: the Home is not being edited after the icon was held, moved and dropped. On the screen: $said" | tee -a $out/dragged.txt
  done
  adb shell input keyevent KEYCODE_HOME; sleep 1

  wall
  adb shell locksettings set-disabled false
  adb shell dumpsys wallpaper | head -60 > $out/wallpaper.txt
  for theme in light dark monokai; do
    adb shell cmd uimode night $([ $theme = light ] && echo no || echo yes) > /dev/null
    show --es theme $theme; shot home-again-$theme 5
    # Android takes the new colours when the screen goes off.
    adb shell input keyevent KEYCODE_SLEEP; sleep 6; adb shell input keyevent KEYCODE_WAKEUP; shot system-lock-$theme 6
    adb shell wm dismiss-keyguard; sleep 3
    adb shell cmd statusbar expand-settings; shot system-quick-$theme 3
    adb shell cmd statusbar collapse; sleep 1
    adb shell am start -W -a android.settings.SETTINGS > /dev/null; shot system-settings-$theme 4
    adb shell am force-stop com.android.settings
    adb shell input keyevent KEYCODE_HOME; sleep 1
  done
  # What each of the other themes gives the phone: its wallpaper on the lock screen, its colours in the quick settings
  # and in Settings. Android paints only the hue of the first colour, and pale: two themes can look alike here that
  # don't on the Home.
  for theme in $others; do
    adb shell cmd uimode night $(grep -q '"dark": *true' app/src/main/assets/themes/$theme.json && echo yes || echo no) > /dev/null
    show --es theme $theme; sleep 5
    adb shell input keyevent KEYCODE_SLEEP; sleep 6; adb shell input keyevent KEYCODE_WAKEUP; shot system-lock-$theme 6
    adb shell wm dismiss-keyguard; sleep 3
    adb shell cmd statusbar expand-settings; shot system-quick-$theme 3
    adb shell cmd statusbar collapse; sleep 1
    adb shell am start -W -a android.settings.SETTINGS > /dev/null; shot system-settings-$theme 4
    adb shell am force-stop com.android.settings
    adb shell input keyevent KEYCODE_HOME; sleep 1
  done
}

# The results of the web, with the network of the emulator: what Wikipedia says decides what is in the pictures, and where
# it doesn't answer that is in them too. The row that asks, with the keyboard and without, and on its
# way if the emulator draws it then; what came, light and dark, and further down; with airplane mode; with letters and
# display as large as Android makes them. Before each touch the clock goes to the time of the runner: stopped on 23 December
# 2026, a certificate made after that would not be valid yet. It goes back with the first picture after, when the pictures
# have come.
web_asked() {
  local name=$1 wanted=$2 try
  ui tap Cerca > /dev/null; sleep 2.5
  adb shell input text "monte%sbianco"; shot $name-ask 2
  # With something written Back sends the keyboard away, and what was found stays to be read.
  adb shell input keyevent KEYCODE_BACK; shot $name-ask-read 2
  adb shell "date -u $(date -u +%m%d%H%M%Y.%S)" > /dev/null
  # Right after the keyboard has gone, with letters and display large, uiautomator saw nothing at all for some fifteen
  # seconds (26 December 2026, while Android was ending the movement of the keyboard): the touch waits for it.
  for try in $(seq 5); do ui tap "Mostra risultati dal web: manda il testo a Wikipedia" && break; sleep 3; done
  sleep 0.6; adb exec-out screencap -p > $out/$name-asking.png
  for try in $(seq 20); do ui has "$wanted" > /dev/null && break; sleep 1; done
  sleep 4; shot $name 1
}
# The search engine written by hand. The browser of the emulator takes no words from other apps: the row of the web asks for
# one, and opens the page of the search on its field, with the keyboard. The row, the field empty, being written, written,
# and the row after. Then its file goes, and myGlass is stopped: Android starts it again at once, as the Home, and it reads
# nothing.
web_engine() {
  local theme=$1 try
  ui tap Cerca > /dev/null; sleep 2.5
  adb shell input text qwz
  adb shell input keyevent KEYCODE_BACK; shot web-engine-$theme-row 2
  for try in $(seq 5); do ui tap $'Cerca “qwz” sul\u00a0web' && break; sleep 3; done
  shot web-engine-$theme 3
  # In pieces: the letters of one have the time of the first, and Android throws away those that come ten seconds later.
  # "%s" in one of them would be a space.
  adb shell "for piece in https:// search. example. org/ search '?q=%'; do input text \"\$piece\"; done; input text s"
  shot web-engine-$theme-writing 2
  # Done: the keyboard goes, and the page says what the row opens.
  adb shell input keyevent KEYCODE_ENTER; shot web-engine-$theme-written 2
  adb shell input keyevent KEYCODE_BACK; shot web-engine-$theme-row-written 3
  adb shell input keyevent KEYCODE_HOME; sleep 1.5
  adb shell "run-as $app rm -f files/search.json"
  adb shell am force-stop $app
}
web() {
  local theme
  for theme in light dark; do
    show --es theme $theme; sleep 3
    web_asked web-$theme "Dal web"
    swipe 540 1700 540 1000 1500; shot web-$theme-more 2
    adb shell input keyevent KEYCODE_HOME; sleep 1.5
  done
  adb shell cmd connectivity airplane-mode enable; sleep 4
  show --es theme light; sleep 3
  web_asked web-offline "Il web non risponde"
  adb shell input keyevent KEYCODE_HOME; sleep 1.5
  adb shell cmd connectivity airplane-mode disable; sleep 6
  adb shell "settings put system font_scale 2.0; wm density 540"; sleep 3
  show --es theme dark; sleep 4
  web_asked web-large "Dal web"
  swipe 540 1700 540 1000 1500; shot web-large-more 2
  # The titles that Wikipedia suggests, under its pages: two slow swipes further down.
  swipe 540 2050 540 1050 2000; swipe 540 2050 540 1050 2000; shot web-large-suggestions 2
  adb shell input keyevent KEYCODE_HOME; sleep 1.5
  adb shell "wm density reset; settings put system font_scale 1.0"; sleep 3
  for theme in dark light; do
    show --es theme $theme; sleep 4
    web_engine $theme
  done
}
# The widget of what plays. Nobody plays anything in the debug: a song that nobody has written is there as if the clock did
# (MainActivity.preview). For $1, and with what else is said of it.
plays() { show --es app com.android.deskclock --es plays "$@"; }
# As chosen, for a picture that comes at once: myGlass starts again with that, and on a slow machine the picture was of a Home that
# was still on its way.
anew() { chosen "$1"; sleep 4; }
# The first page with these widgets of what plays, each as column,row,width,height, and the apps that were there under them.
# With the name of a file of those of myGlass before it, a tile has that widget; with "inside", one of a clock over what plays.
# With panel=on each has its pane, as the menu of a widget gives it, also where what is behind it asks for none; and with ground=glass
# it is one of its own, that its file says.
players() {
  python3 -c '
import json, os, sys
home, tiles, taken = json.loads(sys.argv[1])["home"], [], set()
def widget(name): return json.load(open(f"app/src/main/assets/widgets/{name}.json"))
for at, tile in enumerate(sys.argv[2:]):
    name, _, place = tile.rpartition(":")
    col, row, w, h = map(int, place.split(","))
    one = widget("10-playing" if name in ("", "inside") else name)
    if name == "inside":
        time = {"kind": "text", "text": "{time}", "size": 0.36, "weight": 300, "x": 0.04, "y": 0.04, "w": 0.92, "h": 0.4}
        one = {"name": {"en": "Two things", "it": "Due cose"}, "w": w, "h": h, "parts": [time, one["parts"][0] | {"y": 0.55, "h": 0.45}]}
    if os.environ.get("ground"): one["base"] = one.get("base", {}) | {"ground": os.environ["ground"]}
    tiles.append({"id": f"player-{at}", "widget": one, "col": col, "row": row, "w": w, "h": h, "panel": os.environ.get("panel", "auto")})
    taken |= {(col + right, row + down) for right in range(w) for down in range(h)}
free = [(col, row) for row in range(6) for col in range(4) if (col, row) not in taken]
apps = [tile["app"] for tile in home["tiles"] if tile.get("app")]
tiles += [{"id": f"app-{at}", "app": app, "col": col, "row": row} for at, (app, (col, row)) in enumerate(zip(apps, free))]
print(json.dumps({"home": home | {"tiles": tiles}}))' "$@"
}
playing() {
  # The last two words of it stay on one line, with a space that doesn't break.
  local first theme state name with try refused=$'In riproduzione. Android non lo permette ancora: tocca per\u00a0chiederlo.'
  first=$(adb shell cat $settings)
  one_photo
  python3 .github/photo.py day > day.png
  adb shell "run-as $app sh -c 'cat > files/photos/day.png'" < day.png
  # The Home that it was drawn on: with each on its pane as it was drawn, then as myGlass does by itself, over that photo, in each
  # theme, and over a photo that is not like its theme.
  chosen "$(panel=on players "$first" 0,0,4,2 0,2,2,2 3-date:2,2,2,2 0,4,4,1)"
  anew '{"photos": {"light": "one.png"}, "lays": {"one.png": {"dark": 0.3}}}'
  plays song --es theme light; shot playing-panes 4
  anew "$(ground=glass players "$first" 0,0,4,2 0,2,2,2 3-date:2,2,2,2 0,4,4,1)"
  plays song --es theme light; shot playing-glass 4
  chosen "$(players "$first" 0,0,4,2 0,2,2,2 3-date:2,2,2,2 0,4,4,1)"
  while read -r -u 3 name theme with; do
    anew "$with"
    plays song --es theme $theme; shot playing-$name 4
  done 3<<'PHOTOS'
drawn light {"photos": {"light": "one.png"}, "lays": {"one.png": {"dark": 0.3}}}
light-dark light {"photos": {"light": "one.png"}, "lays": {}}
light-day light {"photos": {"light": "day.png"}, "lays": {}}
dark-day dark {"photos": {"dark": "day.png"}, "lays": {}}
paper-dark paper {"photos": {"paper": "one.png"}, "lays": {}}
PHOTOS
  anew '{"photos": {}, "lays": {}}'
  for theme in light dark monokai $others; do plays song --es theme $theme; shot playing-theme-$theme 4; done
  # Held, with its menu: under the light theme over the dark photo, and under the dark one over its own wallpaper.
  while read -r -u 3 name theme with; do
    anew "$with"
    plays song --es theme $theme; sleep 2
    hold_largest "In riproduzione"; shot playing-menu-$name 2
    adb shell input keyevent KEYCODE_BACK; sleep 1
  done 3<<'MENUS'
light-dark light {"photos": {"light": "one.png"}, "lays": {}}
dark dark {"photos": {}, "lays": {}}
MENUS
  # What it says, in the measures that it has more often, over the photo that it was drawn on.
  chosen "$(players "$first" 0,0,4,1 0,1,4,2 0,3,2,2 2,3,2,1 2,4,1,1 0,5,3,1)"
  anew '{"photos": {"light": "one.png"}, "lays": {"one.png": {"dark": 0.3}}}'
  for state in song waits bare radio nothing silent refused; do plays $state --es theme light; shot playing-says-$state 3; done
  # A touch on it when it is not allowed: the question, and the same after Android's page was left with nothing done.
  ui tap "$refused"; shot playing-question 2
  ui tap Continua; sleep 6; adb shell input keyevent KEYCODE_BACK; sleep 2
  ui has Apri > /dev/null || { adb shell input keyevent KEYCODE_BACK; sleep 2; }
  shot playing-question-again 2
  adb shell input keyevent KEYCODE_HOME; sleep 2
  # Words that are longer than their place, and some that are read from the right.
  plays song --es theme light --es title "'Concerto numero quattordici per pianoforte e orchestra, secondo movimento: adagio molto e cantabile'" --es artist "'Orchestra filarmonica del teatro grande, diretta da nessuno'"; shot playing-long 3
  plays song --es theme light --es title "'ضوء مضاء حتى وقت متأخر'" --es artist "'رباعي المخمل'"; shot playing-arabic 3
  # One song and then another, forty times slower than it is.
  adb shell settings put global animator_duration_scale 40
  plays song --es theme light; sleep 12
  plays bare --es title "Sotto" --es artist "Nessuno"
  for try in 1 2 3 4; do adb exec-out screencap -p > $out/playing-turns-$try.png; done
  adb shell settings put global animator_duration_scale 1
  # The other measures, with its own glass, and beside a clock in one widget; over the wallpaper of a theme and over the photo.
  anew "$(players "$first" 0,0,3,2 3,0,1,2 0,2,3,3 3,2,1,3 0,5,4,1)"
  plays song --es theme light; shot playing-more 4
  anew '{"photos": {}, "lays": {}}'
  for state in song bare; do plays $state --es theme dark; shot playing-more-$state 4; done
  anew "$(players "$first" 0,0,4,3 inside:0,3,4,2 0,5,2,1 2,5,2,1)"
  for state in song nothing; do plays $state --es theme dark; shot playing-wide-$state 4; done
  # Letters and display as large as Android makes them.
  chosen "$(players "$first" 0,0,4,2 0,2,2,2 3-date:2,2,2,2 0,4,4,1)"
  adb shell "settings put system font_scale 2.0; wm density 540"; sleep 3
  for state in song refused; do plays $state --es theme dark; shot playing-large-$state 4; done
  ui tap "$refused"; shot playing-large-question 2
  # After a no of Android what can be done about it is there too: it scrolls, and the two answers stay whole under it.
  ui tap Continua; sleep 6; adb shell input keyevent KEYCODE_BACK; sleep 2
  ui has "Far vedere cosa suona?" > /dev/null || { adb shell input keyevent KEYCODE_BACK; sleep 2; }
  shot playing-large-question-again 2
  swipe 400 1650 400 400 1500; shot playing-large-question-end 2
  adb shell input keyevent KEYCODE_HOME; sleep 1
  adb shell "wm density reset; settings put system font_scale 1.0"; sleep 3
  # Its place in the page of the widgets, and in the editor.
  for theme in light dark paper; do
    show --es theme $theme --es screen gallery; sleep 3
    # It is the last one: once its name is there, the end of the page is a little further down.
    for try in $(seq 8); do ui has "In riproduzione" > /dev/null && break; swipe 540 1900 540 900 1500; sleep 1; done
    swipe 540 1900 540 900 1500; sleep 1
    shot playing-gallery-$theme 2
    adb shell input keyevent KEYCODE_HOME; sleep 1
  done
  show --es theme dark --es screen editor; sleep 3
  reach "In riproduzione"; shot playing-editor 2
  adb shell input keyevent KEYCODE_HOME; sleep 1
  weigh "after the pictures of what plays"
}
# The widget of the events. In the debug it reads the calendar of the emulator as myGlass reads that of a phone, with the yes that
# the install gives: these are put there, in a calendar that is only on the phone (LOCAL), each with the colour that an app of the
# calendar may give it. The clock is at 9:41 of Wednesday 23 December 2026, in Rome. $1 is a day of piece 4 of design-0.8.md:
# "birthday", that of the large widget of its first picture, or "coffee", that of the small one beside it and of the states; or
# "long", with words longer than their place, some read from the right, a night and some days in a row.
events_are() {
  python3 - "$1" <<'EVENTS'
import re, shlex, subprocess, sys
from datetime import datetime, timedelta
from zoneinfo import ZoneInfo

def shell(command):
    return subprocess.run(["adb", "shell", command], capture_output=True, text=True, stdin=subprocess.DEVNULL).stdout

calendars, events = "content://com.android.calendar/calendars", "content://com.android.calendar/events"
local = "caller_is_syncadapter=true&account_name=Prova&account_type=LOCAL"
ours = lambda: re.search(r"_id=(\d+), calendar_displayName=Prova\b", shell(f"content query --uri {calendars} --projection _id:calendar_displayName"))
if not ours():
    shell(f"content insert --uri '{calendars}?{local}' --bind account_name:s:Prova --bind account_type:s:LOCAL --bind name:s:Prova"
          " --bind calendar_displayName:s:Prova --bind calendar_color:i:-16739862 --bind calendar_access_level:i:700"
          " --bind ownerAccount:s:Prova --bind visible:i:1 --bind sync_events:i:1")
calendar = ours()
if not calendar:
    sys.exit("events_are: the emulator made no calendar")
shell(f"content delete --uri '{events}?{local}' --where calendar_id={calendar[1]}")
# Title, begin and end: a day and an hour in Rome, or whole days of UTC, as Android writes those, the last one not in them.
PINK, ORANGE, BLUE, GREEN = 0xF49AC1, 0xFF9A76, 0x7CB7FF, 0x8FD07A
DAYS = {
    "birthday": [("Compleanno di Nonna", "23", "24", PINK), ("Dentista", "23 12:30", "23 13:00", BLUE),
                 ("Cena della vigilia", "24 20:00", "24 23:00", GREEN), ("Natale", "25", "26", PINK)],
    "coffee": [("Caffè con Elena", "23 9:00", "23 10:15", ORANGE), ("Dentista", "23 12:30", "23 13:00", BLUE),
               ("Palestra", "23 18:30", "23 19:30", GREEN), ("Cena della vigilia", "24 20:00", "24 23:00", GREEN), ("Natale", "25", "26", PINK)],
    "long": [("Concerto di Natale dell'orchestra e del coro della scuola media, con la lotteria e il rinfresco nella palestra", "23 17:00", "23 19:00", ORANGE),
             ("اجتماع العائلة في بيت الجدة", "23 20:00", "23 21:30", BLUE), ("Veglione", "23 22:00", "24 2:00", GREEN),
             ("Ferie in montagna", "26", "29", PINK)],
    # A full day: fifteen today, more than any of them has room for.
    "full": [("Caffè con Elena", "23 9:00", "23 10:15", ORANGE)] + [(title, f"23 {10 + at // 2}:{at % 2 * 30:02d}", f"23 {10 + at // 2}:{at % 2 * 30 + 20:02d}", BLUE if at % 3 else GREEN) for at, title in enumerate((
        "Riunione di reparto", "Chiamata con Bianchi", "Revisione del bilancio", "Pranzo con Luca", "Dentista", "Ritiro della bici",
        "Colloquio", "Spesa", "Palestra", "Corso di inglese", "Ripetizioni di Marta", "Farmacia", "Aperitivo", "Concerto"))]
             + [("Cena della vigilia", "24 20:00", "24 23:00", GREEN)],
}
for title, begin, end, colour in DAYS[sys.argv[1]]:
    def ms(when):
        day, _, hour = when.partition(" ")
        if not hour:
            return int(datetime(2026, 12, int(day), tzinfo=ZoneInfo("UTC")).timestamp() * 1000)
        return int(datetime(2026, 12, int(day), *map(int, hour.split(":")), tzinfo=ZoneInfo("Europe/Rome")).timestamp() * 1000)
    binds = [f"calendar_id:i:{calendar[1]}", f"title:s:{shlex.quote(title)}", f"dtstart:l:{ms(begin)}", f"dtend:l:{ms(end)}",
             f"eventColor:i:{(0xFF000000 | colour) - (1 << 32)}"]
    binds += ["eventTimezone:s:Europe/Rome"] if " " in begin else ["eventTimezone:s:UTC", "allDay:i:1"]
    said = shell(f"content insert --uri {events} " + " ".join(f"--bind {one}" for one in binds) + " 2>&1").strip()
    if said:
        print(f"events_are: {title.split()[0]}: {said[:200]}")
have = shell(f"content query --uri {events} --projection title --where calendar_id={calendar[1]}")
print(f"events_are {sys.argv[1]}: {have.count('title=')} events in the calendar")
EVENTS
  sleep 1
}
# The first page with these widgets of the events, each as column,row,width,height, and the apps that were there under them. With
# the name of another file of those of myGlass before it, a tile has that widget.
agendas() {
  python3 -c '
import json, sys
home, tiles, taken = json.loads(sys.argv[1])["home"], [], set()
for at, tile in enumerate(sys.argv[2:]):
    name, _, place = tile.rpartition(":")
    col, row, w, h = map(int, place.split(","))
    one = json.load(open("app/src/main/assets/widgets/" + (name or "11-agenda") + ".json"))
    tiles.append({"id": f"agenda-{at}", "widget": one, "col": col, "row": row, "w": w, "h": h})
    taken |= {(col + right, row + down) for right in range(w) for down in range(h)}
free = [(col, row) for row in range(6) for col in range(4) if (col, row) not in taken]
apps = [tile["app"] for tile in home["tiles"] if tile.get("app")]
tiles += [{"id": f"app-{at}", "app": app, "col": col, "row": row} for at, (app, (col, row)) in enumerate(zip(apps, free))]
print(json.dumps({"home": home | {"tiles": tiles}}))' "$@"
}
# The explanation of a phone with no calendar to read, from a touch on the widget that says so (invented), and its picture by
# this name; then the same in English, and Italian again.
no_calendar_why() {
  ui tap "$none"; shot $1 2
  adb shell input keyevent KEYCODE_BACK; sleep 1
  adb shell cmd locale set-app-locales $app --user 0 --locales en-US; sleep 3
  show --es agenda none; sleep 2
  ui tap "$none_en"; shot $1-en 2
  adb shell input keyevent KEYCODE_BACK; sleep 1
  adb shell cmd locale set-app-locales $app --user 0 --locales it-IT; sleep 3
}
agenda() {
  local first theme state name with try sizes drawn part=0 refused=$'Agenda. Android non lo permette ancora: tocca per\u00a0chiederlo.'
  local none=$'Mercoledì 23. Nessun calendario. Tocca per sapere\u00a0perché' none_en=$'Wednesday 23. No calendar. Tap to see\u00a0why'
  first=$(adb shell cat $settings)
  one_photo
  python3 .github/photo.py day > day.png
  adb shell "run-as $app sh -c 'cat > files/photos/day.png'" < day.png
  # As it was drawn, over that photo darkened: the large one of the first picture, then the small one beside it, then the large
  # one of the states; and the states, which are of all of them at once (MainActivity.preview: those are invented).
  drawn='{"photos": {"light": "one.png"}, "lays": {"one.png": {"dark": 0.3}}}'
  chosen "$(agendas "$first" 0,0,4,2 2-battery:0,2,2,2 2,2,2,2)"; chosen "$drawn"
  events_are birthday; show --es theme light; shot agenda-drawn 4
  events_are coffee; shot agenda-drawn-coffee 3
  chosen "$(agendas "$first" 0,0,4,3 0,3,2,2 2-battery:2,3,2,2)"
  show --es theme light; shot agenda-drawn-tall 4
  for state in nothing refused none; do show --es theme light --es agenda $state; shot agenda-says-$state 3; done
  # With no calendar to read it says so where nothing planned would be, and a touch anywhere on it says why: in Italian and
  # in English, in the words that the explanation has where the phone has one calendar app.
  no_calendar_why agenda-none-why
  # And what it says where Android doesn't let it, in every size, in a line too, where it is beside its sign as what plays is.
  chosen "$(agendas "$first" 0,0,4,1 0,1,2,1 2,1,1,1 3,1,1,2 0,2,3,2 3,3,1,1 0,4,2,2 2,4,1,1)"
  show --es theme light --es agenda refused; shot agenda-says-refused-sizes 3
  # In each theme over its own wallpaper, and over photos that are not like their theme.
  chosen "$(agendas "$first" 0,0,4,2 0,2,2,2 2,2,2,1 2,3,1,1 3,3,1,1 0,4,4,1)"; chosen '{"photos": {}, "lays": {}}'
  for theme in light dark monokai $others; do show --es theme $theme; shot agenda-theme-$theme 4; done
  for theme in light dark; do show --es theme $theme --es agenda none; shot agenda-none-$theme 4; done
  # Held, with its menu: under the light theme over the dark photo, and under the dark one over its own wallpaper. What it says
  # to who doesn't see it begins with today.
  while read -r -u 3 name theme with; do
    anew "$with"
    show --es theme $theme; sleep 3
    hold_largest "Mercoledì 23"; shot agenda-menu-$name 2
    adb shell input keyevent KEYCODE_BACK; sleep 1
  done 3<<'MENUS'
light-dark light {"photos": {"light": "one.png"}, "lays": {}}
dark dark {"photos": {}, "lays": {}}
MENUS
  while read -r -u 3 name theme with; do
    chosen "$with"
    show --es theme $theme; shot agenda-$name 4
  done 3<<'PHOTOS'
light-dark light {"photos": {"light": "one.png"}, "lays": {}}
light-day light {"photos": {"light": "day.png"}, "lays": {}}
dark-day dark {"photos": {"dark": "day.png"}, "lays": {}}
paper-dark paper {"photos": {"paper": "one.png"}, "lays": {}}
PHOTOS
  # Every size: over the photo that it was drawn on, and in the dark theme over its own wallpaper.
  for sizes in "0,0,4,1 0,1,2,1 2,1,1,1 3,1,1,2 0,2,3,2 3,3,1,1 0,4,2,2 2,4,1,1" "0,0,4,4 0,4,3,1 3,4,1,1 0,5,2,1" "0,0,2,3 2,0,2,4 0,3,1,1 1,3,1,1 0,4,4,2"; do
    part=$((part + 1))
    chosen "$(agendas "$first" $sizes)"; chosen "$drawn"
    show --es theme light; shot agenda-sizes-$part 4
    chosen '{"photos": {}, "lays": {}}'
    show --es theme dark; shot agenda-sizes-$part-dark 4
  done
  # Words that are longer than their place, some read from the right, a night and some days in a row.
  events_are long
  chosen "$(agendas "$first" 0,0,4,2 0,2,2,2 2,2,2,2 0,4,4,2)"; chosen "$drawn"
  show --es theme light; shot agenda-long 4
  # A full day: under the last that has room, how many of today's have none.
  events_are full; show --es theme light; shot agenda-full 4
  events_are coffee
  # Letters and display as large as Android makes them.
  chosen "$(agendas "$first" 0,0,4,2 0,2,2,2 2,2,2,2 0,4,4,1 0,5,2,1 2,5,1,1)"
  adb shell "settings put system font_scale 2.0; wm density 540"; sleep 3
  show --es theme dark; shot agenda-large 4
  events_are full; show --es theme dark; shot agenda-large-full 4; events_are coffee
  for state in nothing refused none; do show --es theme dark --es agenda $state; shot agenda-large-$state 4; done
  no_calendar_why agenda-large-none-why
  adb shell "wm density reset; settings put system font_scale 1.0"; sleep 3
  # Where it may not read the calendar a touch asks, first in our words, then Android does; after a no the Home is as it was. The
  # yes comes back from the shell, which Android tells to nobody: the time put back for the next picture has it read again.
  chosen "$(agendas "$first" 0,0,4,2 2-battery:0,2,2,2 2,2,2,2)"; chosen "$drawn"
  adb shell pm revoke $app android.permission.READ_CALENDAR; sleep 2
  show --es theme light; sleep 3
  ui tap "$refused"; shot agenda-question 2
  ui tap Continua; sleep 3; shot agenda-question-android 2
  adb shell input keyevent KEYCODE_BACK; sleep 2
  shot agenda-question-no 2
  adb shell pm grant $app android.permission.READ_CALENDAR
  show --es theme light; shot agenda-question-yes 4
  # Its place in the page of the widgets, and in the editor: events that nobody has.
  for theme in light dark paper; do
    show --es theme $theme --es screen gallery; sleep 3
    # It is the last one: once its name is there, the end of the page is a little further down.
    for try in $(seq 8); do ui has "Agenda" > /dev/null && break; swipe 540 1900 540 900 1500; sleep 1; done
    swipe 540 1900 540 900 1500; sleep 1
    shot agenda-gallery-$theme 2
    adb shell input keyevent KEYCODE_HOME; sleep 1
  done
  show --es theme dark --es screen editor; sleep 3
  reach "Agenda"; shot agenda-editor 2
  adb shell input keyevent KEYCODE_HOME; sleep 1
  weigh "after the pictures of the events"
}
# The first page with these widgets, each as the name of a file of those of myGlass and column,row,width,height; on a Home of
# cols by rows, and with panel=on or off each with its pane or with none, as the menu of a widget gives it.
dates() {
  python3 -c '
import json, os, sys
home, tiles = json.loads(sys.argv[1])["home"], []
for at, tile in enumerate(sys.argv[2:]):
    name, _, place = tile.rpartition(":")
    col, row, w, h = map(int, place.split(","))
    one = json.load(open(f"app/src/main/assets/widgets/{name}.json"))
    tiles.append({"id": f"date-{at}", "widget": one, "col": col, "row": row, "w": w, "h": h, "panel": os.environ.get("panel", "auto")})
shape = home.get("shape", {}) | {"cols": int(os.environ.get("cols", 4)), "rows": int(os.environ.get("rows", 6))}
print(json.dumps({"home": home | {"tiles": tiles, "shape": shape}}))' "$@"
}
# Today and its month, that lay themselves out (widget/DayLayout.kt): in a line, in one cell, one wide and two high, two by one,
# two by two, three by two and four by two, on the Home of 4 by 6, of 5 by 7 and of 6 by 8, without a pane and with one, beside
# what plays and the events, which are laid out on the same lines. In Italian and in English, and with letters and display as
# large as Android makes them. What plays and the events are invented, as on the page of the widgets.
days() {
  local first lang kind panel name grid sizes
  first=$(adb shell cat $settings)
  for lang in it-IT en-US large; do
    adb shell cmd locale set-app-locales $app --user 0 --locales ${lang/large/it-IT}
    [ $lang = large ] && { adb shell "settings put system font_scale 2.0; wm density 540"; sleep 3; }
    for kind in 3-date 5-month; do
      for panel in off on; do
        while read -r -u 3 name grid sizes; do
          [[ $lang = large && $grid != 4x6 ]] && continue
          chosen "$(cols=${grid%x*} rows=${grid#*x} panel=$panel dates "$first" ${sizes//K/$kind})"
          show --es theme light --es app com.android.deskclock --es plays song --es agenda sample; shot days-$name-${kind#*-}-$panel-${lang%-*} 4
        done 3<<'SIZES'
46 4x6 K:0,0,4,2 K:0,2,2,2 10-playing:2,2,2,2 K:0,4,3,2 K:3,4,1,2
46-more 4x6 K:0,0,4,1 K:0,1,2,1 K:2,1,1,1 10-playing:3,1,1,1 K:0,2,2,2 11-agenda:2,2,2,2 11-agenda:0,4,4,1 10-playing:0,5,4,1
57 5x7 K:0,0,4,2 K:4,0,1,2 K:0,2,2,2 10-playing:2,2,2,2 K:4,2,1,1 10-playing:4,3,1,1 K:0,4,3,2 K:3,4,2,1 11-agenda:3,5,2,1 K:0,6,4,1 11-agenda:4,6,1,1
68 6x8 K:0,0,4,2 K:4,0,1,2 K:5,0,1,1 10-playing:5,1,1,1 K:0,2,2,2 10-playing:2,2,2,2 11-agenda:4,2,2,2 K:0,4,3,2 11-agenda:3,4,3,2 K:0,6,4,1 K:4,6,2,1 11-agenda:0,7,4,1 10-playing:4,7,2,1
SIZES
      done
    done
  done
  adb shell "wm density reset; settings put system font_scale 1.0"; sleep 3
  weigh "after the pictures of today and its month"
}

# The card that finds the apps of the family (search/FamilyCard.kt), about apps that MainActivity.preview invents: in the debug
# myCar is never trusted, and the emulators have neither Plancia nor Xonos. myCar alone over the photo with the light theme,
# stopped at five moments of its way (the frames of the drawing, design-0.9 point 5); in the dark and the white theme; the three
# of them; its yes said; letters at 200%, alone and the three; Android's animations off; and the row at the top of the page of
# the search, which opens it again. Back takes it away each time.
family() {
  local ms theme
  one_photo
  chosen '{"photos": {"light": "one.png"}, "lays": {}}'
  card_away() { adb shell input keyevent KEYCODE_BACK; sleep 2; }
  for ms in 0 100 200 330 600; do show --es theme light --es found car --el found_at $ms; shot family-at-$ms 3; card_away; done
  for theme in dark paper; do show --es theme $theme --es found car --el found_at 600; shot family-$theme 3; card_away; done
  # Two of them, as on a phone with myCar and Plancia, also on Carta: their icons over each other, and the title of the two.
  for theme in light paper; do show --es theme $theme --es found car,house --el found_at 600; shot family-two-$theme 3; card_away; done
  show --es theme light --es found car,house,music --el found_at 600; shot family-three 3; card_away
  show --es theme light --es found car --el found_at 600 --es found_done 1; shot family-done 3; card_away
  adb shell "settings put system font_scale 2.0"; sleep 3
  show --es theme light --es found car --el found_at 600; shot family-200 4; card_away
  show --es theme light --es found car,house,music --el found_at 600; shot family-three-200 4
  # The three of them make it as long as it gets: what it says scrolls, and its yes and its no stay in sight under it, as it comes.
  for said in "Aggiungi alla ricerca" "Non ora"; do
    ui has "$said" >> $out/family.txt || echo "::warning title=family-three-200::$said is not in sight on the card of the three apps, with letters at 200%"
  done
  card_away
  adb shell "settings put system font_scale 1.0"; sleep 3
  # With Android's animations off it is there at once, as it ends: the time is not stopped here.
  adb shell settings put global animator_duration_scale 0
  show --es theme light --es found car,house,music; shot family-still 3; card_away
  adb shell settings put global animator_duration_scale 1
  # The page of the search, with the row of the three of them at its top; and the card that a touch on it opens over the page.
  # The card comes some time after the Home is drawn: a Back before it takes away nothing, and the card stays over Cerca.
  show --es theme light --es found car,house,music --el found_at 600; sleep 3; card_away
  ui tap Cerca; sleep 3
  ui tap "Impostazioni della ricerca"; shot family-page 3
  # «e» goes with the name after it, as the card says it: the space between them is U+00A0, here in its bytes.
  ui tap "Ho trovato myCar, Plancia e"$'\xc2\xa0'"Xonos. Possono rispondere nella ricerca"; shot family-page-card 3
  card_away; card_away; adb shell input keyevent KEYCODE_HOME; sleep 2
  weigh "after the pictures of the card of the family"
}

$group
emulator_there

# Empty if myGlass never crashed. An app of the emulator that did is in crash-others.txt.
adb logcat -d -b crash > $out/crash-others.txt
: > $out/crash.txt
grep -qE "Process: $app,|>>> $app <<<" $out/crash-others.txt && mv $out/crash-others.txt $out/crash.txt
# Then the group is red, when it has taken all that it could. What crashed is said as the checks of the release say it:
# the three lines after the first one that names myGlass, without the time and the tag.
if [ -s $out/crash.txt ]; then
  crashed=$(grep -m 1 -A 3 -E "Process: $app,|>>> $app <<<" $out/crash.txt | tail -n +2 |
    sed -E 's/^[^ ]+ [^ ]+ +[0-9]+ +[0-9]+ [A-Z] [^:]*: //; s/^[[:space:]]+//' | awk 'NR > 1 { printf " | " } { printf "%s", $0 }')
  echo "::error title=$group::myGlass crashed: ${crashed//%/%25}. All of it is in crash.txt"
fi
# Who the log keeps, by the tag of what they write, as the checks of the release choose it (WHOLE and NAMING in
# preview-release.py), for the same reasons: it goes on a public branch. All that myGlass writes, and the runtime of its
# process, under the last 15 letters of its name; a crash; what draws for an app (HWUI: not its I, the frames that came
# late). And of these, the lines that name myGlass: what becomes of its process, its activities and windows, the wallpaper
# that it is and its widgets. Nobody else: uiautomator writes every node that it skips with its words, AppsFilter 260
# lines each time myGlass starts, and of AndroidRuntime each command of adb five that are not a crash. Nor what Android 15
# says under those 15 letters of the APK of every other app that myGlass has done with, the same words for each: near half
# of the 300 (27 December 2026). What else ApkAssets says stays.
whole=" myGlass *:| ${app: -15} *:| E AndroidRuntime *:| F AndroidRuntime *:| D HWUI *:| W HWUI *:| E HWUI *:|RuntimeShader"
naming=" ActivityManager *:| ActivityThread *:| F DEBUG *:| ActivityTaskManager *:| WindowManager *:| WindowManagerShell *:| InputDispatcher *:| WallpaperManagerService *:| WallpaperService *:| AppWidgetServiceImpl *:| AppWidgetManager *:"
adb logcat -d | grep -E "$whole|$naming" | grep -E "$whole|$app" | grep -v 'Deleting an ApkAssets object' | tail -300 > $out/log.txt
adb shell dumpsys gfxinfo $app | head -40 > $out/gfx.txt
adb shell pidof $app > $out/alive.txt || echo "myGlass is not running" > $out/alive.txt
# The last thing that a group leaves: how long it took, and how many pictures there are.
{
  printf '%7d s  %s, %d pictures' $SECONDS $group "$(ls $out/*.png | wc -l)"
  [ -n "$BEGUN" ] && printf ', after %d s for the emulator to be made and started' $(($(date +%s) - BEGUN - SECONDS))
  echo
} | tee $out/timings.txt
if [ $SECONDS -gt 1020 ]; then
  echo "::warning title=$group::It took $((SECONDS / 60)) minutes, and a group is meant to take 17 at most: its next pictures are for another"
fi
# One that stopped answering for a while leaves some pictures empty.
empty=$(find $out -name '*.png' -size 0 | wc -l)
[ $empty = 0 ] || echo "::error title=$group::The emulator stopped answering for a while: $empty of its pictures are empty"
[ $empty = 0 ] && [ ! -s $out/crash.txt ]
