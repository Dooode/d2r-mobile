#!/bin/bash
# One measurement on a connected handheld (see the perf-bench skill). Results go to $DM_ROOT/runs/bench/<device>-<name>.
#   scripts/bench.sh start [target]          fix the 3D scale, set the A/B switch, restart D2R Dev; then walk to the spot
#   scripts/bench.sh record <name> [sec]     stand still: record that many seconds (default 90) and print the report
#   scripts/bench.sh clean                   remove the settings this script made
# target: an engine switch turned on and off every 10 s (noload, occ, ...); without one the run is a plain measurement.
# Target pin: main thread tied to its core against left to Android. PIN=<hex mask> picks other cores (f8 = 3 to 7).
# Target aside: leaves that core while something else holds it, against tied to it all the time.
# scripts/cool.sh runs from start to clean: fan on from 60 C, no test above 80 C. A measurement it had to stop is reported as such.
# SCALE=1.00 for a device that sits at its frame cap. With two devices connected, set ANDROID_SERIAL.
set -eu
cd "$(dirname "$0")/.."; source scripts/env.sh
P=com.xiaoboluo.d2r.dev; D=files/dm
in_app() { adb shell "run-as $P sh -c '$1'" < /dev/null; }
put() { printf '%b' "$2" | adb shell "run-as $P sh -c 'cat > $D/$1'"; }
size() { in_app "wc -c < $D/boot.log" | tr -dc 0-9; }
temp() { adb shell dumpsys battery < /dev/null | awk '/temperature/{printf "%.1f", $2/10}'; }
charging() { adb shell dumpsys battery < /dev/null | grep -q 'powered: true' && echo yes || echo no; }
# A command left running on the device from an earlier measurement takes a core and spoils everything after it (perf/2026-12-30-pr349-thor.md): any shell command with over 20 s of CPU time
leftover() { local l; l=$(adb shell ps -A -o USER,PID,TIME,ARGS < /dev/null | awk '$1 == "shell" && $4 !~ /adbd/ && !/cool-guard/ && $3 > "00:00:20"'); [ -z "$l" ] || { echo "still running on the device, stop it first (adb shell kill <second column>):"; echo "$l"; exit 1; }; }
GL=$DM_ROOT/runs/bench/cool.log
guard() { mkdir -p "${GL%/*}"; local i; if scripts/cool.sh check; then return; fi; rm -f "$GL"; nohup scripts/cool.sh 90 > "$GL" 2>&1 & for i in $(seq 20); do ! grep -q '^guarding' "$GL" 2>/dev/null || return 0; sleep 0.5; done; echo "the temperature guard doesn't start:"; cat "$GL"; exit 1; }
clean() { in_app "rm -f $D/gfx-ab-toggle $D/gfx-ab-target $D/gfx-pin-cpu $D/android-debug.env"; }

[ "$(adb get-state 2>/dev/null)" = device ] || { echo "no single authorized device (adb devices):"; adb devices; exit 1; }
case ${1:-} in
start)
  T=${2:-}; leftover
  [ -z "$T" ] || [ "$T" = pin ] || [ "$T" = aside ] || grep -q "ab_off(\"$T\")" dm/gfx/vulkan/engine/xbg_game.cpp || { echo "unknown target $T"; exit 2; }
  adb shell am force-stop $P; clean
  put android-debug.env "DM_3D_SCALE=${SCALE:-0.75}\nDM_3D_SCALE_DYN=0\nDM_3D_SCALE_FLOOR=0.60\n"
  [ -z "$T" ] || { put gfx-ab-toggle '10\n'; put gfx-ab-target "$T\n"; }
  [ -z "${PIN:-}" ] || put gfx-pin-cpu "$PIN\n"
  adb shell am start -n $P/com.xiaoboluo.d2r.DmActivity > /dev/null; guard
  echo "started, scale ${SCALE:-0.75}, target ${T:-none}. Walk to the spot, stand still, then: scripts/bench.sh record <name>" ;;
record)
  leftover; N=${2:?name}; S=${3:-90}; M=$(adb shell getprop ro.product.model < /dev/null | tr -d '\r' | tr -c 'A-Za-z0-9\n' '_')
  O=$DM_ROOT/runs/bench/$M-$N; [ ! -e "$O" ] || { echo "$O exists, choose another name"; exit 2; }
  mkdir -p "$O"; guard; GA=$(wc -l < "$GL"); A=$(size); T0=$(temp); sleep "$S"; tail -n "+$((GA + 1))" "$GL" > "$O/temperature.log"
  adb exec-out screencap -p > "$O/screen.png" < /dev/null
  adb exec-out run-as $P cat $D/boot.log > "$O/boot.log" < /dev/null; tail -c "+$((A + 1))" "$O/boot.log" > "$O/window.log"
  { echo "model $M, SoC $(adb shell getprop ro.soc.model < /dev/null | tr -d '\r'), battery $T0 to $(temp) C, charging $(charging), $S s, commit $(git rev-parse --short HEAD)"
    awk '$3 == "C," { t = $2 + 0; s += t; n++; if (t > m) m = t; f = $5 } END { if (n) printf "hottest sensor %d C on average, %d at most, fan %s\n", s / n, m, f ? "on" : "off"; else print "NO TEMPERATURES: the guard was not running" }' "$O/temperature.log"
    ! grep '^STOP' "$O/temperature.log" || echo "THIS MEASUREMENT DOESN'T COUNT: too hot"
    echo "refresh rates: $(adb shell dumpsys display < /dev/null | grep -oE 'fps=[0-9.]+' | sort -u | tr '\n' ' ')"
    in_app "cat $D/android-debug.env; cat $D/gfx-ab-target 2>/dev/null || true" | tr '\n' ' '; echo
    grep 'NVN caps device=' "$O/boot.log" | tail -1 || true
    if in_app "test -f $D/gfx-ab-target"; then python3 scripts/perf_report.py --skip 0 --ab "$O/window.log"; else python3 scripts/perf_report.py --skip 0 "$O/window.log"; fi
    python3 scripts/late_frames.py "$O/window.log"
    grep -E 'NVN PERF (noload_passes|warm)' "$O/window.log" | tail -2 || true; } | tee "$O/report.txt" ;;
clean) scripts/cool.sh stop; clean; echo "bench settings removed; restart D2R Dev" ;;
*) sed -n 2,10p "$0"; exit 2 ;;
esac
