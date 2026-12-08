#!/usr/bin/env bash
# Helper for the FiiO_M11S emulator and its saved snapshots.
#
#   tools/emulator.sh start [snapshot]   start from a snapshot (default: m11s-baseline); changes are NOT kept
#   tools/emulator.sh fresh              start without loading a snapshot (cold boot of the current disk)
#   tools/emulator.sh save <name>        save the running emulator as a new snapshot
#   tools/emulator.sh list               list saved snapshots
#   tools/emulator.sh install            build the app and install it on the running emulator
#   tools/emulator.sh logs               follow the app's log (crashes, playback errors)
#   tools/emulator.sh stop               shut the emulator down
set -euo pipefail
SDK="$HOME/Android/Sdk"
ADB="$SDK/platform-tools/adb"
EMU="$SDK/emulator/emulator"
AVD=FiiO_M11S
PKG=io.github.ghoshm21.lauschter
cd "$(dirname "$0")/.."

wait_boot() {
  "$ADB" -e wait-for-device
  until [ "$("$ADB" -e shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ]; do sleep 2; done
  echo "Emulator ready."
}

case "${1:-}" in
  start)
    snap="${2:-m11s-baseline}"
    # -no-snapshot-save: closing the window throws away what you did, so the snapshot stays clean.
    nohup "$EMU" -avd "$AVD" -snapshot "$snap" -no-snapshot-save -gpu auto >/dev/null 2>&1 &
    wait_boot ;;
  fresh)
    nohup "$EMU" -avd "$AVD" -no-snapshot-load -no-snapshot-save -gpu auto >/dev/null 2>&1 &
    wait_boot ;;
  save)
    "$ADB" -e emu avd snapshot save "${2:?snapshot name}" ;;
  list)
    "$ADB" -e emu avd snapshot list 2>/dev/null || ls "$HOME/.android/avd/$AVD.avd/snapshots/" ;;
  install)
    export JAVA_HOME="$HOME/Android/jdk/current" ANDROID_HOME="$SDK"
    ./gradlew assembleDebug
    "$ADB" -e install -r app/build/outputs/apk/debug/app-debug.apk ;;
  logs)
    pid=$("$ADB" -e shell pidof "$PKG" | tr -d '\r')
    if [ -n "$pid" ]; then "$ADB" -e logcat --pid="$pid"; else "$ADB" -e logcat '*:E'; fi ;;
  stop)
    "$ADB" -e emu kill ;;
  *)
    sed -n '2,11p' "$0"; exit 1 ;;
esac
