#!/bin/bash
# The pictures of the Preview workflow. Runs with the emulator on; nothing here stops the run, so that
# whatever could be taken is published.
app=io.github.sirionero.myglass.dev
main=$app/io.github.sirionero.myglass.MainActivity
out=previews
mkdir -p $out
ui() { python3 .github/ui.py "$@"; }
shot() { sleep "${2:-1.5}"; adb exec-out screencap -p > "$out/$1.png"; echo "shot $1 $(stat -c %s "$out/$1.png")"; }
show() { adb shell am start -W -n $main "$@" > /dev/null; }
swipe() { adb shell input swipe "$@"; }

adb root; sleep 3; adb wait-for-device
adb shell settings put global window_animation_scale 0
adb shell settings put system time_12_24 24
adb shell settings put secure immersive_mode_confirmations confirmed
adb shell setprop persist.sys.timezone Europe/Rome
adb shell dumpsys battery set level 78
adb install -r -g app/build/outputs/apk/debug/app-debug.apk
adb shell cmd locale set-app-locales $app --user 0 --locales it-IT
adb shell cmd role add-role-holder android.app.role.HOME $app 0
adb shell input keyevent KEYCODE_WAKEUP; adb shell wm dismiss-keyguard
# The status bar of the pictures, always the same.
adb shell settings put global sysui_demo_allowed 1
demo() { adb shell am broadcast -a com.android.systemui.demo -e command "$@" > /dev/null; }
demo enter; demo clock -e hhmm 0941; demo battery -e level 78 -e plugged false; demo notifications -e visible false
demo network -e wifi show -e level 4 -e fully true; demo network -e mobile hide
adb logcat -c

for theme in light dark monokai; do
  show --es theme $theme
  shot home-$theme 4
done

show --es theme dark
swipe 540 1500 540 500 250; shot library 2.5
adb shell input text "se"; shot library-typed 1.5
adb shell input keyevent KEYCODE_HOME; sleep 1
swipe 540 900 540 1700 250; sleep 2; adb shell input text "ca"; shot search 2
adb shell input keyevent KEYCODE_HOME; sleep 1.5
ui hold Impostazioni Settings Calendar Calendario; shot menu 1.5
adb shell input keyevent KEYCODE_HOME; sleep 1
show --es theme monokai --es screen edit; shot edit 2
adb shell input keyevent KEYCODE_HOME; sleep 1

for theme in light dark monokai; do
  show --es theme $theme --es screen look; shot look-$theme 3
  adb shell input keyevent KEYCODE_HOME; sleep 0.6
done
show --es theme dark --es screen look; sleep 2
swipe 540 1900 540 500 400; shot look-more 2
swipe 540 1900 540 500 400; shot look-end 2
adb shell input keyevent KEYCODE_HOME; sleep 1

show --es theme light --es screen gallery; shot gallery 3
swipe 540 1900 540 600 400; shot gallery-more 2
adb shell input keyevent KEYCODE_HOME; sleep 1

# The editor: a part touched, dragged, a new one added, saved on the Home.
show --es theme monokai --es screen editor; shot editor 3
adb shell input tap 420 560; shot editor-part 1.5
swipe 420 560 560 640 600; shot editor-dragged 1.2
adb shell input keyevent KEYCODE_BACK; sleep 1
ui tap Anello Ring; shot editor-ring 1.5
ui tap Salva Save; shot editor-saved 2.5

# Dragging on the Home: the first icon to a free place, after holding it.
show --es theme light
adb shell input keyevent KEYCODE_HOME; sleep 1
adb shell input draganddrop 160 1240 900 1240 1200; shot dragged 2
adb shell input keyevent KEYCODE_HOME; sleep 1

# The whole phone: the wallpaper given to Android, then its colours outside myGlass.
wall() {
  adb shell am start -W -a android.service.wallpaper.CHANGE_LIVE_WALLPAPER --ecn android.service.wallpaper.extra.LIVE_WALLPAPER_COMPONENT $app/io.github.sirionero.myglass.system.GlassWallpaper
  shot wallpaper-ask 5
  ui tap "Set wallpaper" "Apply" "Imposta sfondo"; sleep 2; shot wallpaper-where 1
  ui tap "Home and lock screens" "Home screen and lock screen" "Home & lock screens" "Set"; sleep 1
  ui tap "Set" "Apply"; sleep 3
}
wall
adb shell dumpsys wallpaper | head -60 > $out/wallpaper.txt
for theme in light dark monokai; do
  adb shell cmd uimode night $([ $theme = light ] && echo no || echo yes) > /dev/null
  show --es theme $theme; sleep 4
  adb shell settings get secure theme_customization_overlay_packages >> $out/wallpaper.txt
  adb shell cmd statusbar expand-settings; shot system-quick-$theme 3
  adb shell cmd statusbar collapse; sleep 1
  adb shell am start -W -a android.settings.SETTINGS > /dev/null; shot system-settings-$theme 3
  adb shell input keyevent KEYCODE_HOME; sleep 1
  adb shell input keyevent KEYCODE_SLEEP; sleep 1.5; adb shell input keyevent KEYCODE_WAKEUP; shot system-lock-$theme 2.5
  adb shell wm dismiss-keyguard; sleep 1.5
done

adb logcat -d -b crash > $out/crash.txt
adb logcat -d | grep -E "myGlass|myglass|AndroidRuntime|RuntimeShader" | tail -300 > $out/log.txt
adb shell dumpsys gfxinfo $app | head -40 > $out/gfx.txt
adb shell pidof $app > $out/alive.txt
exit 0
