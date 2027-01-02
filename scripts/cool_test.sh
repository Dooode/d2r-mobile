#!/bin/bash
# scripts/cool_device.sh against invented sensors and a fan made of files, in a few seconds: does the fan come on in time, does the game stop when it stays hot, does the fan mode come back?
set -u
cd "$(dirname "$0")"; W=$(mktemp -d); trap 'rm -rf "$W"' EXIT; fails=0; mkdir "$W/bin"
for c in settings input am pidof dumpsys taskset top; do printf '#!/bin/sh\nexec "%s/tool" %s "$@"\n' "$W" "$c" > "$W/bin/$c"; done
# one more reading per look at the clock of the test (sleep), so every run is the same
cat > "$W/bin/sleep" <<'X'
#!/bin/sh
i=$(cat "$W/i"); i=$((i + 1)); echo $i > "$W/i"; set -- $(cat "$W/temps"); [ $i -lt $# ] && shift $i || shift $(($# - 1)); echo "${1}000" > "$W/s/thermal/thermal_zone1/temp"
X
cat > "$W/tool" <<'X'
#!/bin/sh
case "$1 $2" in "settings get") cat "$W/mode" ;; "settings put") echo $5 > "$W/mode"; echo "mode $5" >> "$W/did"; [ $5 = 6 ] || cat "$W/s/gpio5_pwm2/duty" > "$W/duty" 2> /dev/null; [ $5 = 6 ] || echo 16000 > "$W/s/gpio5_pwm2/duty" ;;
"input keyevent") echo "$3" >> "$W/did" ;; "am force-stop") echo closed >> "$W/did"; touch "$W/closed" ;; "pidof game") [ -z "${NOGAME:-}" ] && [ ! -f "$W/closed" ] ;; "pidof game:launch") [ -n "${START:-}" ] && [ ! -f "$W/closed" ] && echo 77 ;; "dumpsys "*) echo mWakefulness=${WAKE:-Awake} ;; esac
X
mkdir -p "$W/proc/77"; chmod +x "$W/bin/"* "$W/tool"; export W
run() { # name, temperatures, seconds
    rm -rf "$W/s" "$W/did" "$W/closed"; mkdir -p "$W/s/thermal/thermal_zone0" "$W/s/thermal/thermal_zone1" "$W/s/gpio5_pwm2"; N=$1; echo 0 > "$W/i"; echo "$2" > "$W/temps"; echo 4 > "$W/mode"; : > "$W/did"
    echo battery > "$W/s/thermal/thermal_zone0/type"; echo 99000 > "$W/s/thermal/thermal_zone0/temp"; echo cpu-1-7 > "$W/s/thermal/thermal_zone1/type"; echo "${2%% *}000" > "$W/s/thermal/thermal_zone1/temp"
    echo 50000 > "$W/s/gpio5_pwm2/period"; echo 0 > "$W/s/gpio5_pwm2/duty"; echo 0 > "$W/s/gpio5_pwm2/state"; [ -z "${NOPERIOD:-}" ] || rm "$W/s/gpio5_pwm2/period"; [ -z "${NOFAN:-}" ] || rm -r "$W/s/gpio5_pwm2"
    echo "${START:-}" > "$W/proc/77/oom_score_adj"; PATH=$W/bin:$PATH SYS=$W/s PROC=$W/proc P=game MAX=$3 sh ./cool_device.sh > "$W/out" 2>&1; DID=$(tr '\n' ' ' < "$W/did"); }
want() { if [ "$2" = "$3" ]; then echo "ok   $N: $1"; else echo "FAIL $N: $1: '$2', expected '$3'"; sed 's/^/     /' "$W/out"; fails=$((fails + 1)); fi; }
run "cool" "40 45 50 55 59 59 55" 8; want "nothing is touched" "$DID" ""
run "warm" "50 58 62 66 70 72 70 60 55" 12; want "fan on and its mode back, game left alone" "$DID" "mode 6 mode 4 "; want "fan on before 65" "$(grep -oE 'fan on full at [0-9]+' "$W/out")" "fan on full at 62"
run "one jump to 78" "60 70 78 72 78 70 60" 9; want "a single reading under 80 is no reason to stop" "$DID" "mode 6 mode 4 "
run "stays at 77" "60 70 77 77 77 70 60 60" 10; want "game to the background" "$DID" "mode 6 KEYCODE_HOME mode 4 "
run "peak of a second" "60 70 84 70 60 60" 8; want "game left alone, peak named" "$DID$(grep -c '^peak 84 C' "$W/out")" "mode 6 mode 4 1"
run "two seconds at 80" "60 70 80 81 70 60 60" 9; want "game to the background" "$DID" "mode 6 KEYCODE_HOME mode 4 "
run "jump to 88" "60 70 88 70 60 60" 8; want "game to the background at once" "$DID" "mode 6 KEYCODE_HOME mode 4 "
run "something else heats" "60 78 78 79" 25; want "background, then closed" "$DID" "mode 6 KEYCODE_HOME closed mode 4 "
WAKE=Asleep run "asleep" "62 60 48 45 45 45" 6; want "fan off at the end" "$(cat "$W/s/gpio5_pwm2/state")" "0"
NOFAN=1 run "unknown fan" "60 70 77 77 77 70" 8; want "says so and still stops" "$DID$(grep -c '^FAN' "$W/out")" "KEYCODE_HOME 1"
NOGAME=1 START=200 run "building game files" "49 49" 70; want "guards on after a minute without the game" "$(grep -c '^time is up' "$W/out")" 1
NOGAME=1 START=200 run "building stays hot" "60 70 80 81 82 70 60 60" 10; want "closed at once, it wouldn't pause" "$DID" "mode 6 closed mode 4 "
NOGAME=1 START=900 run "start screen left behind" "45 45" 70; want "ends by itself" "$(grep -c '^time is up' "$W/out")$DID" 0
NOPERIOD=1 run "fan of the Duo" "60 62 62" 4; want "full speed without an error" "$(cat "$W/duty")$(grep -c "period" "$W/out")" 500000
run "no sensor" "0 0" 3; want "refuses" "$(tail -1 "$W/out")" "no temperature sensor found, don't test on this device"
# The computer's side: what the guard says is in a file, whoever started it, and stop ends it
N="by hand"; A="$W/sdk/platform-tools"; mkdir -p "$A" "$W/root"; printf '#!/bin/sh\ncase "$1 $2" in get-state*) echo device ;; "shell ps"*) ;; *) echo "guarding game: 50 C"; exec sleep 30 ;; esac\n' > "$A/adb"; chmod +x "$A/adb"
c() { ANDROID_HOME=$W/sdk DM_ROOT=$W/root ANDROID_SERIAL=x1 ./cool.sh "$@"; }
c > "$W/out" 2>&1 & for i in $(seq 50); do grep -qs ^guarding "$W/root/runs/bench/cool-x1.log" && break; sleep 0.1; done
want "its words on the screen and in the file" "$(cat "$W/out" "$W/root/runs/bench/cool-x1.log" | grep -c ^guarding)" 2; c check; want "bench.sh finds it" $? 0; c stop; c check; want "stopped" $? 1
echo "cool_test: $fails failed"; exit $((fails > 0))
