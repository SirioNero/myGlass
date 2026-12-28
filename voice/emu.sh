#!/usr/bin/env bash
# emu.sh <in> <out>: in the emulator of the run, who can listen for an app that has no microphone, what Whisper writes of the
# Italian phrases and how long it takes, which clocks take a timer or an alarm and from whom, and what the assistant role
# needs. The runner plays the phrases into the emulator's microphone (PulseAudio, a sink of nothing whose monitor is the
# source). What it saw goes to <out>/run.txt, with the log of each try and the pictures.
set -uo pipefail
IN=$1
OUT=$2
mkdir -p "$OUT/shots"
W=org.woheller69.whisper
FILES=/sdcard/Android/data/$W/files

note() { echo "$*" | tee -a "$OUT/run.txt"; }
shot() { adb exec-out screencap -p > "$OUT/shots/$1.png" 2> /dev/null || true; }
seen() { adb logcat -d -v time 2> /dev/null | grep -E -q "$1"; }
# Waits until the log has a line like that, for so many seconds at most.
wait_for() {
    local i=0
    while [ $i -lt $(($2 * 4)) ]; do
        seen "$1" && return 0
        sleep 0.25
        i=$((i + 1))
    done
    note "   (waited $2 s for /$1/: it did not come)"
    return 1
}
begin() {
    adb logcat -c
    STEP=$1
    note "-- $1: $2"
}
end() {
    adb logcat -d -v time > "$OUT/log-$STEP.txt"
    grep -E ' VoiceTry' "$OUT/log-$STEP.txt" | sed -E 's/^[0-9-]+ //; s/ I\/VoiceTry\( *[0-9]+\)//; s/^/   /' | tee -a "$OUT/run.txt"
    grep -E 'WhisperRecognition|Recording starts|VAD Speech|Start Transcription|Total bytes|AppOps|SensorPrivacy|Permission Denial|RecognitionService|SpeechRecognitionManager|silenc' \
        "$OUT/log-$STEP.txt" | grep -v ' VoiceTry' | head -12 | sed -E 's/^[0-9-]+ //; s/^/   . /' >> "$OUT/run.txt"
}
# The app's activity, started anew, with the extras of the try.
app() {
    local pkg=$1
    shift
    adb shell am start -S -W -n "$pkg/voicetry.Main" --es run "$STEP" "$@" > /dev/null
}
play() { paplay --device=vmic "$IN/wav/$1.wav" && echo "   (the runner played $1)" >> "$OUT/run.txt"; }
home() {
    adb shell input keyevent KEYCODE_HOME
    sleep 1
}
setting() { adb shell settings get secure "$1" | tr -d '\r'; }

note "== Android $(adb shell getprop ro.build.version.release | tr -d '\r') (API $(adb shell getprop ro.build.version.sdk | tr -d '\r')), $(adb shell getprop ro.build.fingerprint | tr -d '\r')"
note "   emulator microphone: $(adb emu avd hostmicon 2>&1 | tr -d '\r' | tr '\n' ' ')"
for a in ears client bare; do
    note "   install voicetry-$a: $(adb install -r -g "$IN/apks/voicetry-$a.apk" 2>&1 | tail -1 | tr -d '\r')"
done

# The runner's own check: what paplay puts in the sink comes out of its monitor.
timeout 5 parec --device=vmic.monitor --raw --format=s16le --channels=1 --rate=16000 > "$RUNNER_TEMP/monitor.raw" &
sleep 0.5
play p3-piper
wait
note "   the monitor of the sink, on the runner: $(python3 -c 'import sys, array, math; a = array.array("h", open(sys.argv[1], "rb").read()); print(len(a), "samples, rms", round(math.sqrt(sum(x * x for x in a) / max(1, len(a))), 1))' "$RUNNER_TEMP/monitor.raw")"

# --- A. The sound, and the ears of another app ---------------------------------------------------------------------------

mine() {
    begin "$1" "$2"
    app voicetry.ears --es do listen
    if wait_for 'ears itself listening' 20; then
        pactl list short source-outputs | sed 's/^/   (PulseAudio is recorded by: /; s/$/)/' >> "$OUT/run.txt"
        play p3-piper &
        sleep 1.5
        shot "$1"
        wait
    fi
    wait_for 'ears itself heard' 20
    end
    home
}
theirs() {
    local step=$1 text=$2
    shift 2
    begin "$step" "$text"
    app voicetry.bare --es do bind "$@"
    if wait_for 'ears service listening' 25; then
        play p3-piper &
        sleep 1.5
        shot "$step"
        wait
    fi
    wait_for 'ears answered|ears gone' 25
    end
    home
}

mine a0-mine "voicetry.ears (microphone) on the screen listens by itself while the runner plays a phrase"
theirs a1-bound "voicetry.bare (no microphone) on the screen binds voicetry.ears with BIND_INCLUDE_CAPABILITIES" --ez caps true
theirs a2-bound-nocaps "the same, without BIND_INCLUDE_CAPABILITIES" --ez caps false
theirs a3-bound-behind "with BIND_INCLUDE_CAPABILITIES, but voicetry.bare goes behind (Home) before asking" --ez caps true --ez back true
note "   microphone off in quick settings: $(adb shell cmd sensor_privacy enable 0 microphone 2>&1 | tr -d '\r')"
theirs a4-toggle-bound "microphone off: voicetry.bare on the screen binds voicetry.ears with BIND_INCLUDE_CAPABILITIES" --ez caps true
mine a5-toggle-mine "microphone off: voicetry.ears on the screen listens by itself"
shot a5-toggle-after
adb shell input keyevent KEYCODE_BACK
adb shell cmd sensor_privacy disable 0 microphone > /dev/null 2>&1
home

# --- B. Recognition services ---------------------------------------------------------------------------------------------

begin b0-who "who takes what, seen from voicetry.bare"
app voicetry.bare --es do who
wait_for 'on-device=' 15
end
note "   voice_recognition_service=$(setting voice_recognition_service) assistant=$(setting assistant) voice_interaction_service=$(setting voice_interaction_service)"
note "   ASSISTANT role holders: $(adb shell cmd role get-role-holders android.app.role.ASSISTANT 2>&1 | tr -d '\r')"
note "   SET_ALARM: $(adb shell pm list permissions -f 2> /dev/null | tr -d '\r' | grep -A4 'permission:com.android.alarm.permission.SET_ALARM' | tr '\n' ' ')"

ask() {
    local step=$1 text=$2 pkg=$3 phrase=$4
    shift 4
    begin "$step" "$text"
    app "$pkg" --es do sr "$@"
    if wait_for '\] (ready at|error )' 90 && ! seen '\] error '; then
        play "$phrase" &
        sleep 1.5
        shot "$step"
        wait
    fi
    wait_for '\] (final at|error )' "${LIMIT:-30}"
    end
    home
}
ask b1-named "voicetry.client (microphone) asks TryRecognizer by its name, not chosen in Settings" voicetry.client p1-piper \
    --es component voicetry.ears/voicetry.TryRecognizer
ask b2-named-bare "voicetry.bare (no microphone) asks TryRecognizer by its name" voicetry.bare p1-piper \
    --es component voicetry.ears/voicetry.TryRecognizer
adb shell settings put secure voice_recognition_service voicetry.ears/voicetry.TryRecognizer
ask b3-default "voicetry.client asks the service chosen in Settings, now TryRecognizer" voicetry.client p1-piper
ask b4-default-bare "voicetry.bare asks the service chosen in Settings, TryRecognizer" voicetry.bare p1-piper
ask b5-default-bare-own "voicetry.bare gives its own sound (EXTRA_AUDIO_SOURCE) to TryRecognizer" voicetry.bare p1-piper --ez audio true

# --- C. Whisper ----------------------------------------------------------------------------------------------------------

note "   install Whisper: $(adb install -r -g "$IN/whisper/app-debug.apk" 2>&1 | tail -1 | tr -d '\r')"
adb shell am force-stop $W
for f in whisper-small.TOP_WORLD.tflite whisper-base.TOP_WORLD.tflite filters_vocab_multilingual.bin; do
    if ! adb push "$IN/models/$f" "$FILES/$f" > /dev/null 2>&1; then
        adb push "$IN/models/$f" "/data/local/tmp/$f" > /dev/null && adb shell chmod 644 "/data/local/tmp/$f"
        adb shell "run-as $W sh -c 'mkdir -p $FILES && cp /data/local/tmp/$f $FILES/$f'" ||
            note "   could not put $f where Whisper reads it"
        adb shell rm -f "/data/local/tmp/$f"
    fi
done
note "   Whisper's files: $(adb shell "run-as $W ls -l $FILES" 2>&1 | tr -d '\r' | awk '{print $5, $NF}' | tr '\n' ' ')"
# Its settings, as the user would choose them: the model for the service and for the window, and the window that listens
# by itself when it opens.
prefs() {
    adb shell am force-stop $W
    printf '%s' "<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map><string name=\"recognitionServiceModelName\">whisper-$1.TOP_WORLD.tflite</string><string name=\"modelName\">whisper-$1.TOP_WORLD.tflite</string><boolean name=\"imeModeAuto\" value=\"true\" /></map>" > "$RUNNER_TEMP/prefs.xml"
    adb push "$RUNNER_TEMP/prefs.xml" /data/local/tmp/prefs.xml > /dev/null
    adb shell chmod 644 /data/local/tmp/prefs.xml
    adb shell "run-as $W sh -c 'mkdir -p shared_prefs && cp /data/local/tmp/prefs.xml shared_prefs/${W}_preferences.xml'"
}
adb shell settings put secure voice_recognition_service $W/com.whispertflite.WhisperRecognitionService
note "   voice_recognition_service=$(setting voice_recognition_service)"
LIMIT=180
prefs small
ask c0-bare "voicetry.bare asks Whisper (chosen in Settings)" voicetry.bare p2-piper
ask c0-own "voicetry.client gives its own sound to Whisper (EXTRA_AUDIO_SOURCE)" voicetry.client p2-piper --ez audio true
for model in small base; do
    prefs $model
    for p in p1 p2 p3 p4 p5; do
        ask "c-$model-$p" "voicetry.client asks Whisper $model (chosen in Settings), Piper's voice" voicetry.client "$p-piper"
    done
    ask "c-$model-p3-espeak" "voicetry.client asks Whisper $model, espeak's voice" voicetry.client p3-espeak
done

prefs small
begin c-window "voicetry.bare (no microphone) opens Whisper's window (RECOGNIZE_SPEECH) with Whisper small"
app voicetry.bare --es do act --es component $W/com.whispertflite.WhisperRecognizeActivity
if wait_for 'Recording starts now' 90; then
    sleep 0.5
    play p2-piper &
    sleep 1.5
    shot c-window
    wait
fi
wait_for 'window answered' 180
shot c-window-after
end
home

# The keyboard of Whisper, chosen as the user does with the microphone key of the keyboard: it listens by itself (its
# automatic mode) and writes in the field of an app that has no microphone, then gives the keyboard back.
IME=$W/com.whispertflite.WhisperInputMethodService
before=$(setting default_input_method)
note "   keyboard before: $before; enable Whisper's: $(adb shell ime enable $IME 2>&1 | tr -d '\r')"
begin c-keyboard "voicetry.bare (no microphone) has a field; Whisper's keyboard (small, automatic) writes in it"
adb shell ime set $IME > /dev/null
app voicetry.bare --es do field
if wait_for 'Recording starts now' 90; then
    sleep 0.5
    play p2-piper &
    sleep 1.5
    shot c-keyboard
    wait
fi
wait_for 'field at .* ms: .+' 180
sleep 2
shot c-keyboard-after
end
note "   keyboard after: $(setting default_input_method)"
adb shell ime set "$before" > /dev/null 2>&1
home

# --- D. Clocks -----------------------------------------------------------------------------------------------------------

for apk in "$IN"/clocks/*.apk; do
    note "   install $(basename "$apk"): $(adb install -r -g "$apk" 2>&1 | tail -1 | tr -d '\r')"
done
CLOCKS="com.android.deskclock org.fossify.clock com.bnyro.clock"
for pkg in $CLOCKS; do adb shell pm grant $pkg android.permission.POST_NOTIFICATIONS > /dev/null 2>&1; done
begin d0-who "who takes the timer, now"
app voicetry.bare --es do who
wait_for 'on-device=' 15
end
notices() {
    adb shell dumpsys notification --noredact 2> /dev/null | tr -d '\r' |
        awk -v pkg="pkg=$1 " '/NotificationRecord\(/ { on = index($0, pkg) > 0; n = 0 } on && /android\.(title|text|chronometerCountDown)=/ && n < 4 { print; n++ }' |
        sed -E 's/^ +/   ! /' | head -8 | tee -a "$OUT/run.txt"
    adb shell dumpsys alarm 2> /dev/null | tr -d '\r' | grep -E "^ +(RTC|ELAPSED).*$1" | head -3 | sed -E 's/^ +/   @ /' | tee -a "$OUT/run.txt"
}
clock() {
    local step=$1 from=$2 pkg=$3 action=$4 skip=$5
    begin "$step" "$from asks $pkg for $action, skip UI $skip"
    app "$from" --es do clock --es pkg "$pkg" --es action "android.intent.action.$action" --ez skip "$skip"
    wait_for '\] clock ' 15
    sleep 4
    shot "$step"
    end
    notices "$pkg"
    home
}
for pkg in $CLOCKS; do
    short=${pkg##*.}
    clock "d-$short-timer-bare" voicetry.bare "$pkg" SET_TIMER true
    clock "d-$short-timer-client" voicetry.client "$pkg" SET_TIMER true
    clock "d-$short-alarm-client" voicetry.client "$pkg" SET_ALARM true
    clock "d-$short-timer-ui" voicetry.client "$pkg" SET_TIMER false
    adb shell am force-stop "$pkg"
done

# --- E. The assistant role -----------------------------------------------------------------------------------------------

begin e-role "voicetry.bare (an activity for ACTION_ASSIST, nothing else) as the digital assistant"
note "   add: $(adb shell cmd role add-role-holder android.app.role.ASSISTANT voicetry.bare 2>&1 | tr -d '\r')"
note "   holders: $(adb shell cmd role get-role-holders android.app.role.ASSISTANT 2>&1 | tr -d '\r') assistant=$(setting assistant)"
app voicetry.bare --es do role
wait_for 'ACTION_ASSIST activities' 15
end
home
begin e-assist-key "the assistant key (KEYCODE_ASSIST), voicetry.bare holding the role"
adb shell input keyevent KEYCODE_ASSIST
wait_for 'assist opened' 10 && shot e-assist-key
end
home
begin e-assist-home "a long press on Home, voicetry.bare holding the role"
adb shell input keyevent --longpress KEYCODE_HOME
wait_for 'assist opened' 10 && shot e-assist-home
end
home
note "   permissions of voicetry.bare as assistant: $(adb shell dumpsys package voicetry.bare | tr -d '\r' | grep -E 'granted=true' | sed -E 's/^ +//; s/: granted=true//' | tr '\n' ' ')"
note "   remove: $(adb shell cmd role remove-role-holder android.app.role.ASSISTANT voicetry.bare 2>&1 | tr -d '\r')"
note "== done"
