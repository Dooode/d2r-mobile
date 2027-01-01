#!/bin/bash
# Keeps a connected handheld cool while anything is tested on it. Leave it running for the whole test; bench.sh starts it by itself.
#   scripts/cool.sh [minutes]    default 60; ends by itself once the game is closed and the device is cool
#   scripts/cool.sh stop         end it now
# Fan at full speed from 60 C on, until the end; then the fan mode set before comes back. When it stays hot (80 C for two seconds, 77 C for three) the game goes to the background, where it pauses; if that doesn't
# help within 15 s it is closed. A line with STOP means the test doesn't count. With two devices connected, set ANDROID_SERIAL.
# A build of game files on the device counts like the game, but is closed at once when it stays hot. What the guard says is also in $DM_ROOT/runs/bench/cool-<serial or "device">.log.
set -eu
cd "$(dirname "$0")/.."; source scripts/env.sh
PF=$DM_ROOT/runs/bench/cool-${ANDROID_SERIAL:-device}.pid GL=$DM_ROOT/runs/bench/cool-${ANDROID_SERIAL:-device}.log; mkdir -p "${PF%/*}"
running() { [ -f "$PF" ] && ps -p "$(cat "$PF")" -o command= 2>/dev/null | grep -q 'cool\.sh'; }
if [ "${1:-}" = stop ]; then running || { echo "not running"; exit 0; }; p=$(cat "$PF"); kill "$p"; for i in $(seq 60); do ps -p "$p" > /dev/null || break; sleep 0.25; done; exit 0; fi
[ "${1:-}" != check ] || { running; exit; }   # for bench.sh
! running || { echo "already running"; exit 0; }
[ "$(adb get-state 2>/dev/null)" = device ] || { echo "no single authorized device"; exit 1; }
echo $$ > "$PF"; : > "$GL"; exec > >(trap "" INT TERM HUP; exec tee "$GL") 2>&1   # bench.sh reads the file, whoever started the guard
adb shell ": cool-guard; P=${APP:-com.xiaoboluo.d2r.dev} MAX=$((${1:-60} * 60)) FAN_AT=${FAN_AT:-60}; $(cat scripts/cool_device.sh)" < /dev/null & A=$!
# The device side notices within 5 s that nobody listens any more, and puts the fan back
trap 'kill $A 2>/dev/null; for i in $(seq 40); do adb shell "ps -A -o ARGS" < /dev/null | grep -q "^sh -c : cool-guard" || break; sleep 0.25; done; rm -f "$PF"; exit 0' INT TERM HUP
E=0; wait $A || E=$?; rm -f "$PF"; exit $E
