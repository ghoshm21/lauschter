# Small helpers for driving the app on an emulator from the shell (source this file).
#   source tools/ui-test-lib.sh; wait_boot; tap 'text="Choose folder"'; shot home
ADB="$HOME/Android/Sdk/platform-tools/adb"
PKG=io.github.ghoshm21.lauschter
SHOTS="${SHOTS:-/tmp/lauschter-shots}"
mkdir -p "$SHOTS"

wait_boot() {
  "$ADB" -e wait-for-device
  until [ "$("$ADB" -e shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ]; do sleep 2; done
  "$ADB" -e shell settings put global window_animation_scale 0 >/dev/null
  "$ADB" -e shell settings put global transition_animation_scale 0 >/dev/null
  "$ADB" -e shell settings put global animator_duration_scale 0 >/dev/null
}

dump() { "$ADB" -e shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; "$ADB" -e shell cat /sdcard/ui.xml; }

# tap '<fragment of the node, e.g. text="Allow" or content-desc="Search all stories">'
tap() {
  local b
  b=$(dump | tr '>' '\n' | grep -F "$1" | head -1 | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | grep -oE '[0-9]+' | tr '\n' ' ')
  [ -z "$b" ] && { echo "not found: $1" >&2; return 1; }
  set -- $b; "$ADB" -e shell input tap $(( ($1+$3)/2 )) $(( ($2+$4)/2 )); sleep "${TAP_WAIT:-1.5}"
}

has() { dump | grep -qF "$1"; }
texts() { dump | grep -oE 'text="[^"]+"' | sed 's/text="//; s/"$//' | head -"${1:-12}" | paste -sd'|'; }
shot() { "$ADB" -e exec-out screencap -p > "$SHOTS/$1.png"; echo "shot: $SHOTS/$1.png"; }
crashes() { "$ADB" -e logcat -d | grep -E "FATAL EXCEPTION|ANR in $PKG" -A4 | head -20; }
scroll_down() { "$ADB" -e shell input swipe 500 1500 500 500 300; sleep 1; }
