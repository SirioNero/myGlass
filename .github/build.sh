#!/usr/bin/env bash
# Compiles and tests the app. The action in .github/actions/apk runs it with its variant:
#   debug    the app of every day, and the tests
#   release  the one that goes out, without a signature, and the tests
#   both     all of that: what Build does on main
# What Gradle writes is in build.log, with a line for each attempt; that of the last one is also in
# $RUNNER_TEMP/attempt.log.
#
# There is more than one attempt when a library doesn't come: Maven Central now and then answers 429, too many requests,
# and Gradle asks three times in a row and gives up. This begins again after 20 seconds, and after 60 more, asking first
# the copy of Maven Central that Google keeps. An error of the code or of a test is never tried again.
set -euo pipefail

readonly VARIANT=${1:-}
readonly WAITS=(20 60)
readonly ATTEMPT=${RUNNER_TEMP:?}/attempt.log
copy=()

gradle() { ./gradlew "$@" --stacktrace "${copy[@]}"; }

compile() {
  case $VARIANT in
    debug) gradle :app:assembleDebug :app:testDebugUnitTest ;;
    release) gradle :app:assembleRelease :app:testDebugUnitTest ;;
    # The cache that main leaves has only what this run used. So the release is compiled anew each time, for its tools
    # to be there; and what comes out of it stays out of the cache: an APK that goes out is compiled where it is made.
    both) gradle :app:assembleDebug :app:testDebugUnitTest && gradle :app:assembleRelease --no-build-cache ;;
  esac
}

# From here on Gradle asks the copy first, and Maven Central only for what the copy doesn't have yet. It is not in the
# build files because F-Droid takes an app only if they have no repositories but the ones it knows.
use_copy() {
  cat >"$RUNNER_TEMP/copy.gradle" <<'EOF'
settingsEvaluated { settings ->
    [settings.pluginManagement, settings.dependencyResolutionManagement].each { management ->
        def known = management.repositories
        def central = known.findIndexOf { it.url.host == "repo.maven.apache.org" }
        if (central >= 0) {
            def copy = known.maven { url = "https://maven-central.storage-download.googleapis.com/maven2/" }
            known.remove(copy)
            known.add(central, copy)
        }
    }
}
EOF
  copy=(--init-script "$RUNNER_TEMP/copy.gradle")
}

# Says what did not come in the last attempt, and why. Returns 1 if anything else went wrong.
missed() {
  if ! grep -q "^\* What went wrong:" "$ATTEMPT"; then
    missed_gradle
  elif grep -q "^Plugin .* was not found in any of the following sources" "$ATTEMPT"; then
    missed_plugin
  else
    missed_library
  fi
}

# Gradle itself, which the wrapper downloads if it isn't there.
missed_gradle() {
  sed -nE '/^Exception in thread "main" .*(java\.net\.|\.ssl\.|Server returned HTTP|Downloading from|Downloaded distribution)/ {
    s/^[^"]*"main" /Gradle itself: /p
    q
  }' "$ATTEMPT" | grep .
}

# The words are the same for a plugin that doesn't exist and for one that did not come. If they all come now, they
# exist; if not, the debug log has what the servers answered.
missed_plugin() {
  local log=$RUNNER_TEMP/plugins.log
  if ./gradlew help --debug "${copy[@]}" >"$log" 2>&1; then
    echo "a plugin of Gradle, which came when it was asked for again"
  else
    awk '
      /^Caused by: .*Could not GET / && !file { file = why = $0; next }
      # Under the first one there are its causes, each with the lines of its trace: the last of them says why.
      file && /^Caused by: / { why = $0; next }
      file && !/^\t/ { exit }
      END {
        if (!file) exit 1
        gsub(/^[^\047]*\047|\047.*/, "", file)
        sub(/^Caused by: [^ ]*: (Could not GET \047[^\047]*\047\. *)?/, "", why)
        print file ": " why
      }' "$log"
  fi
}

# Each thing that went wrong has to be a file that did not come. One that Gradle "could not find" is another matter:
# the servers answered, and none has it.
missed_library() {
  awk '
    /^\* What went wrong:/ { things++; reading = 1; next }
    /^\* / { reading = 0 }
    !reading { next }
    /Could not find / { found_none = 1 }
    /Could not get resource / {
      files[things]++
      if (!file) { file = $0; depth = index($0, ">"); next }
    }
    # Under the first file there is why, each line deeper than the one before: the last of them says it.
    file && !whole { if (index($0, ">") > depth) why = $0; else whole = 1 }
    END {
      for (thing = 1; thing <= things; thing++) if (!files[thing]) exit 1
      if (found_none) exit 1
      gsub(/^[^\047]*\047|\047.*/, "", file)
      sub(/^ *> (Could not [A-Z]+ \047[^\047]*\047\. *)?/, "", why)
      print file ": " why
    }' "$ATTEMPT"
}

# A line of the log, in build.log too.
say() { echo "=== $*" | tee -a build.log; }

# An annotation, which can be read without downloading the log.
annotate() { echo "::$1 title=The network::${2//'%'/%25}"; }

case $VARIANT in
  debug | release | both) ;;
  *) echo "Usage: build.sh debug|release|both" >&2 && exit 1 ;;
esac
chmod +x gradlew
# The runner sets XDG_CONFIG_HOME, and there the Android plugin would make its debug key, out of the cache.
export ANDROID_USER_HOME="$HOME/.android"
: >build.log

last=$((${#WAITS[@]} + 1))
for ((n = 1; n <= last; n++)); do
  if [ "$n" = "$last" ]; then use_copy; fi
  say "Attempt $n of $last${copy[*]:+, with the copy of Maven Central that Google keeps}"
  if compile 2>&1 | tee "$ATTEMPT" | tee -a build.log; then exit 0; fi
  if ! what=$(missed); then
    say "Attempt $n failed, and not because of the network: there is no other"
    exit 1
  fi
  what="Attempt $n of $last did not get $what"
  if [ "$n" = "$last" ]; then
    say "$what"
    annotate error "$what. This is not an error of the code: run it again later."
    exit 1
  fi
  wait=${WAITS[n - 1]}
  say "$what. The next in $wait seconds"
  annotate warning "$what. The next in $wait seconds."
  sleep "$wait"
done
