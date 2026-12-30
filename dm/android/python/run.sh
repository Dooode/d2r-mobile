#!/system/bin/sh
# Builds the import pack on the device, from a folder made by make_bundle.sh:
#   sh run.sh <game folder with ExeFS and RomFS> <output folder> [threads, 4 without it]
# Everything it writes besides the result is in work/ next to this file. dmsh_run lets the build pause from 68 C until 62 C, and ends it at 80 C or when it stays at 77 C.
H=$(cd "$(dirname "$0")" && pwd) || exit 1
[ $# -ge 2 ] || { echo "usage: sh run.sh <game folder> <output folder> [threads]"; exit 2; }
export DM_ROOT="$H/work" TMPDIR="$H/work/tmp" HOME="$H/work" J="${3:-4}" OPENBLAS_NUM_THREADS=1
for l in "$H"/python/libdeswizzle.*; do export DM_DESWIZZLE_LIB="$l"; done
mkdir -p "$TMPDIR" || exit 1
# Not on the fastest core: alone at full speed, it took the Thor from 56 to 77 C in 11 seconds. The others stay near 60 C
C=/sys/devices/system/cpu; top=0 mask=0 n=0
while read -r f < "$C/cpu$n/cpufreq/cpuinfo_max_freq"; do [ "$f" -le $top ] || top=$f; n=$((n + 1)); done 2> /dev/null
while [ $n -gt 0 ]; do n=$((n - 1)); read -r f < "$C/cpu$n/cpufreq/cpuinfo_max_freq"; [ "$f" = $top ] || mask=$((mask | 1 << n)); done
[ $mask = 0 ] || taskset -p "$(printf %x $mask)" $$ > /dev/null
exec "$H/shaders/dmsh_run" --guard "$H/python/python3" "$H/dm/tools/d2rm_android.py" --native "$H/shaders" "$1" "$2"
