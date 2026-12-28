#!/usr/bin/env bash
# tts.sh <out>: the Italian phrases, said by two free voices (Piper, a natural one, and espeak-ng, a robotic one), as WAV of
# 16 kHz, mono, with a little silence before and more after (the end of a phrase is a silence for whoever listens).
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
out=$1
mkdir -p "$out" "$RUNNER_TEMP/voices"
python3 -m venv "$RUNNER_TEMP/piper"
"$RUNNER_TEMP/piper/bin/pip" install -q piper-tts
voice=$RUNNER_TEMP/voices/it_IT-paola-medium.onnx
base=https://huggingface.co/rhasspy/piper-voices/resolve/main/it/it_IT/paola/medium
curl -sSfL -o "$voice" "$base/it_IT-paola-medium.onnx"
curl -sSfL -o "$voice.json" "$base/it_IT-paola-medium.onnx.json"
curl -sSfL -o "$out/paola-MODEL_CARD.txt" "$base/MODEL_CARD" || true
"$RUNNER_TEMP/piper/bin/pip" show piper-tts | grep -E '^(Name|Version|License)' > "$out/piper-version.txt" || true
espeak-ng --version > "$out/espeak-version.txt"
while IFS='|' read -r name phrase <&3; do
    [ -n "$name" ] || continue
    raw=$RUNNER_TEMP/voices/$name
    if ! echo "$phrase" | "$RUNNER_TEMP/piper/bin/piper" --model "$voice" --output_file "$raw.piper.wav" 2> "$raw.piper.log"; then
        "$RUNNER_TEMP/piper/bin/piper" -m "$voice" -f "$raw.piper.wav" -- "$phrase" 2>> "$raw.piper.log" < /dev/null
    fi
    espeak-ng -v it -s 150 -w "$raw.espeak.wav" "$phrase" < /dev/null
    for who in piper espeak; do
        ffmpeg -nostdin -loglevel error -y -i "$raw.$who.wav" -af "adelay=300:all=1,apad=pad_dur=1.5" -ar 16000 -ac 1 -sample_fmt s16 \
            "$out/$name-$who.wav"
    done
    echo "$name: $phrase ($(soxi -D "$out/$name-piper.wav" 2> /dev/null || ffprobe -v error -show_entries format=duration -of csv=p=0 "$out/$name-piper.wav") s)"
done 3< "$here/phrases.txt"
