#!/bin/bash
# What the web engine copied of pages' consoles into the emulator's log while door.sh ran (its log.txt): how many
# lines, how many of a request "blocked by CORS policy" (the door's own stopping of a request, as the engine words
# it), how many with the test's words, and what came after the door's page went for a car's screen.
#   console.sh [log]
log=${1:-$RUNNER_TEMP/log.txt}
SECRET='bohemian.{0,6}rhapsody|dancing.{0,6}queen|yesterday.{0,6}beatles'
echo; echo "=== The pages' consoles in the emulator's log"
[ -f "$log" ] || { echo "      no log of door.sh to look through"; exit 0; }
lines=$(grep 'chromium: \[INFO:CONSOLE' "$log")
count() { if [ -z "$lines" ]; then echo 0; else echo "$lines" | grep -c "$@"; fi; }
echo "      $(count .) lines of a page's console in the log; $(count 'blocked by CORS policy') say a request was blocked by CORS policy; $(count -i -E "$SECRET") have the words"
gone=$(grep -n "door: the search's page is gone (myCar is on a car's screen)" "$log" | head -1 | cut -d: -f1)
if [ -n "$gone" ]; then
    echo "      the door's page went for the car's screen at line $gone of $(wc -l < "$log"); the console lines after it, by what they say:"
    tail -n +"$gone" "$log" | grep 'chromium: \[INFO:CONSOLE' | sed -E 's/^.*\[INFO:CONSOLE[^]]*\] "//; s#https?://([^/" ]+)[^" ]*#\1#g' | cut -c1-100 | sort | uniq -c | sort -rn | head -8 | sed 's/^/        /'
fi
# Every such line, where it is among what the door wrote: the addresses cut down to their hosts.
grep -n -E "chromium: \[INFO:CONSOLE|door: (a page for|the search's page is gone)" "$log" | sed -E 's/^([0-9]+):.*(door: .*)$/\1: \2/; s/^([0-9]+):.*\[INFO:CONSOLE[^]]*\] "/\1: console: /; s#https?://([^/" ]+)[^" ]*#\1#g' | cut -c1-170 | tail -24 | sed 's/^/        /'
[ -n "$lines" ] && echo "$lines" | grep -i -E "$SECRET" | head -3 | cut -c1-1100 | sed 's/^/      WITH THE WORDS: /'
exit 0
