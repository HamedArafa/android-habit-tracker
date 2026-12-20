#!/usr/bin/env bash
# Runs a Gradle check and prints a short summary, so a session doesn't have to read Gradle's whole output.
#
#   bash scripts/check.sh [--tests FILTER ...]   unit tests: all of them, or those matching a Gradle test filter
#   bash scripts/check.sh lint                   Android lint: errors in full, warnings as a count
#   bash scripts/check.sh apk                    builds the debug APK
#
# Gradle's full output goes to build/check.log. Exit code: 0 passed, 1 failed.
set -u
cd "$(dirname "$0")/.." || exit 1

mode=tests
case "${1:-}" in
  lint | apk) mode=$1; shift ;;
  tests) shift ;;
  -h | --help) sed -n '2,8p' "$0"; exit 0 ;;
esac

log=build/check.log
mkdir -p build
root=$(pwd -W 2>/dev/null || pwd) # Git Bash on Windows gives C:/Users/...
start=$SECONDS

gradle() { ./gradlew -q --console=plain "$@" >"$log" 2>&1; }

# Turns absolute paths in compiler and lint messages into paths from the project root.
relative() {
  local r
  r=$(printf '%s' "$root" | sed 's/[][\.*^$|]/\\&/g')
  sed -E "s|file:///?||g; s|\\\\|/|g; s|$r/||g"
}

# The build failed before any test or lint result existed: show the compiler errors, or else Gradle's reason.
build_errors() {
  if grep -qE '^e: ' "$log"; then
    grep -E '^e: ' "$log" | relative | head -n 20
  else
    awk '/^\* What went wrong:/ { p = 1; next } /^\* Try:/ { p = 0 } p && NF' "$log" | relative | head -n 15
  fi
  echo "BUILD FAILED ($((SECONDS - start))s). Full output: $log"
}

# Shared awk helpers: an attribute's value on the current line, and XML entities decoded.
helpers='
function attr(s, k) {
  if (match(s, "(^|[ \t<])" k "=\"[^\"]*\"")) {
    s = substr(s, RSTART, RLENGTH); sub(/^[^=]*="/, "", s); return substr(s, 1, length(s) - 1)
  }
  return ""
}
function unxml(s) {
  gsub(/&#10;|&#xA;|&#13;|&#xD;/, " / ", s); gsub(/&lt;/, "<", s); gsub(/&gt;/, ">", s)
  gsub(/&quot;/, "\"", s); gsub(/&apos;|&#39;/, "\047", s); gsub(/&amp;/, "\\&", s); return s
}'

case $mode in
tests)
  results=app/build/test-results/testDebugUnitTest
  rm -rf "$results" # so every summary comes from this run
  gradle :app:testDebugUnitTest "$@"
  status=$?
  if [ $status -eq 0 ]; then
    awk -v secs=$((SECONDS - start)) "$helpers"'
      /<testsuite / { tests += attr($0, "tests"); skipped += attr($0, "skipped"); classes++ }
      END {
        printf "PASS: %d tests in %d classes", tests, classes
        if (skipped) printf ", %d skipped", skipped
        printf " (%ds)\n", secs
      }' "$results"/*.xml
  elif grep -qE '<(failure|error) ' "$results"/*.xml 2>/dev/null; then
    awk "$helpers"'
      /<testsuite / { tests += attr($0, "tests"); failed += attr($0, "failures") + attr($0, "errors") }
      /<testcase / { name = unxml(attr($0, "name")); cls = attr($0, "classname"); sub(/.*\./, "", cls) }
      /<(failure|error) / {
        msg = unxml(attr($0, "message")); if (length(msg) > 400) msg = substr(msg, 1, 400) "..."
        printf "FAIL %s > %s\n  %s\n", cls, name, msg
        where = 1
      }
      where && /at com\.example\.habittracker\./ { line = $0; sub(/^[ \t]+/, "", line); print "  " line; where = 0 }
      /<\/(failure|error)>/ { where = 0 }
      END { printf "%d of %d tests failed.\n", failed, tests }' "$results"/*.xml
    echo "Full output: $log"
  else
    build_errors
  fi
  ;;
lint)
  report=app/build/reports/lint-results-debug.xml
  rm -f "$report"
  gradle :app:lintDebug
  status=$?
  if [ -f "$report" ]; then
    awk "$helpers"'
      /<issue/ { inside = 1; id = severity = message = file = line = ""; locations = 0 }
      /<location/ { locations++ }
      inside && !locations {
        if ((v = attr($0, "id")) != "") id = v
        if ((v = attr($0, "severity")) != "") severity = v
        if ((v = attr($0, "message")) != "") message = unxml(v)
      }
      inside && locations == 1 {
        if ((v = attr($0, "file")) != "") file = v
        if ((v = attr($0, "line")) != "") line = v
      }
      /<\/issue>/ {
        if (severity == "Error" || severity == "Fatal") {
          errors++
          printf "%s %s: %s\n  %s%s\n", toupper(severity), id, message, file, (line != "" ? ":" line : "")
        } else { warnings++; count[id]++ }
        inside = 0
      }
      END {
        printf "Lint: %d errors, %d warnings", errors, warnings
        if (warnings) {
          printf " ("; sep = ""
          for (k in count) { printf "%s%s %d", sep, k, count[k]; sep = ", " }
          printf ")"
        }
        print "."
      }' "$report" | relative
    [ $status -eq 0 ] || echo "Full output: $log"
  else
    build_errors
  fi
  ;;
apk)
  gradle :app:assembleDebug
  status=$?
  if [ $status -eq 0 ]; then
    echo "PASS: app/build/outputs/apk/debug/app-debug.apk ($((SECONDS - start))s)"
  else
    build_errors
  fi
  ;;
esac

[ $status -eq 0 ] || exit 1
