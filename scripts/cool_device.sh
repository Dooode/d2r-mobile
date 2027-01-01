# Runs on the handheld, started by scripts/cool.sh, which sets P (the app) and MAX (seconds). Test: scripts/cool_test.sh.
# The limits are the owner's: fan on above 65 C, not over 80 C except for a peak of about a second (accepted on 2026-12-30: loading a level heats one core by 20 C
# within a second). So the game stops at the second reading in a row of 80 C, the third of 77 C, or any of 88 C. The hottest core or GPU sensor counts.
S=${SYS:-/sys/class} T=${TICK:-1} F=${SYS:-/sys/class}/gpio5_pwm2 FAN_AT=${FAN_AT:-60} STOP_AT=77 LIMIT=80 PEAK=88
[ $FAN_AT -le 60 ] || FAN_AT=60
fan=0 old= full=50000 h=0 last=0 top=0 n=0 seen=0 gone=0 stopped=0 at=0 zones= w= hot=0
taskset -p 7 $$ > /dev/null 2>&1   # the small cores: the game's render thread has one of the big ones
for z in $S/thermal/thermal_zone*; do k=; read k < $z/type; case $k in cpu*|gpu*|ddr*) zones="$zones $z/temp:$k" ;; esac; done 2> /dev/null
hottest() { last=$h; h=0; for z in $zones; do v=0; read v < ${z%:*}; [ "$v" -gt $h ] && [ "$v" -lt 150000 ] && h=$v && w=${z##*:}; done 2> /dev/null; h=$((h / 1000)); [ $h -le $top ] || top=$h; }
game() { pidof $P > /dev/null; }
launch() {   # the start screen is open, or the app builds game files: both run in a process of their own. Left behind in the background it has 600 or more here, a build 200 at most
    l=$(pidof $P:launch) || return 1; a=0; { read a < ${PROC:-/proc}/${l%% *}/oom_score_adj; } 2> /dev/null; [ "$a" -lt 500 ]; }
fan_on() {   # AYN: mode 6 (custom) leaves the speed to whoever writes it; in Smart, the system writes its own every 4 s
    if [ ! -w $F/duty ]; then [ $fan = 1 ] || echo "FAN: this device's fan can't be switched from here, switch it on by hand now ($h C)"; fan=1; return; fi
    if [ $fan = 0 ]; then old=$(settings get system fan_mode); case $old in [0-9]*) ;; *) old=4 ;; esac; { read full < $F/period; } 2> /dev/null; settings put system fan_mode 6; sleep $T; echo 1 > $F/state; echo $full > $F/duty; echo "fan on full at $h C, was mode $old"; fan=1; fi
    d=0; s=0; read d < $F/duty; read s < $F/state; [ "$d" = "$full" ] && [ "$s" = 1 ] || { echo 1 > $F/state; echo $full > $F/duty; settings put system fan_mode 6; }   # AYN goes back to Smart when a game opens
}
finish() {   # the owner's fan mode back. On a sleeping device that is cool the fan was off
    trap '' HUP INT TERM PIPE
    if [ -n "$old" ]; then settings put system fan_mode $old
        if [ $h -lt 50 ] && ! dumpsys power | grep -q mWakefulness=Awake; then sleep $T; sleep $T; echo 0 > $F/duty; echo 0 > $F/state; fi; fi
    echo "end: hottest $top C, now $h C"; exit $1
}
trap 'finish 0' HUP INT TERM PIPE
hottest; [ $h -gt 0 ] || { echo "no temperature sensor found, don't test on this device"; exit 4; }
echo "guarding $P: $h C, fan from $FAN_AT C, stop at $LIMIT C"
while [ $n -lt $MAX ]; do
    hottest; [ $h -gt 0 ] || { echo "STOP: no temperature reading, game sent to the background"; input keyevent KEYCODE_HOME; finish 4; }
    if [ $fan = 1 ] || [ $h -ge $FAN_AT ]; then fan_on; fi
    if [ $h -ge $STOP_AT ]; then hot=$((hot + 1)); else hot=0; fi
    if [ $h -ge $LIMIT ]; then echo "peak $h C ($w)"; fi
    if [ $h -ge $PEAK ] || [ $hot -ge 3 ] || { [ $h -ge $LIMIT ] && [ $last -ge $LIMIT ]; }; then
        if ! game && launch; then echo "STOP at $h C ($w): the app closed, because building game files doesn't pause in the background. It goes on from its last step"; am force-stop $P; stopped=1; at=$n
        elif [ $stopped = 0 ]; then echo "STOP at $h C ($w): game sent to the background, where it pauses"; input keyevent KEYCODE_HOME; stopped=1; at=$n
        elif [ $((n - at)) -ge 15 ]; then echo "STOP: still $h C, game closed. Busiest: $(top -b -n 1 -m 3 -q -o PID,%CPU,ARGS 2> /dev/null | cut -c1-60 | tr '\n' ';')"; am force-stop $P; at=$n; fi
    elif [ $h -lt 65 ]; then stopped=0; fi
    if [ $((n % 5)) = 0 ]; then echo "$(date +%T) $h C, fan $fan, $w"
        if game || launch; then seen=1; gone=0; else gone=$((gone + 1)); fi
        # the game is closed (or never came up within a minute): stay until the device is cool
        if { [ $gone -ge 2 ] && [ $seen = 1 ]; } || [ $gone -ge 12 ]; then [ $h -ge 50 ] && [ $gone -lt 40 ] || finish 0; fi; fi
    n=$((n + 1)); sleep $T
done
echo "time is up"; finish 0
