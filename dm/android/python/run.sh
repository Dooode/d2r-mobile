#!/system/bin/sh
# Builds the import pack on the device, from a folder made by make_bundle.sh:
#   sh run.sh <game folder with ExeFS and RomFS> <output folder> [threads, 4 without it]
# Everything it writes besides the result is in work/ next to this file. dmsh_run stops the whole build at 80 C, or when it stays at 77 C.
H=$(cd "$(dirname "$0")" && pwd) || exit 1
[ $# -ge 2 ] || { echo "usage: sh run.sh <game folder> <output folder> [threads]"; exit 2; }
export DM_ROOT="$H/work" TMPDIR="$H/work/tmp" HOME="$H/work" J="${3:-4}" OPENBLAS_NUM_THREADS=1
for l in "$H"/python/libdeswizzle.*; do export DM_DESWIZZLE_LIB="$l"; done
mkdir -p "$TMPDIR" || exit 1
exec "$H/shaders/dmsh_run" --guard "$H/python/python3" "$H/dm/tools/d2rm_android.py" --native "$H/shaders" "$1" "$2"
