#!/bin/bash
# Builds the Python runtime for the pack build on a handheld, on a Mac with an Apple chip:
#   build_runtime.sh <android|mac> <output folder>
# Result: python3 with its library and modules, Pillow, numpy, lz4, capstone, the texture library and the network for the item pictures. Start the build with it like this:
#   DM_DESWIZZLE_LIB=<folder>/libdeswizzle.so DM_SHARPEN_LIB=<folder>/libsharpen.so <folder>/python3 dm/tools/d2rm_android.py --native <folder of build_xlate.sh> <game> <output>
# "mac" makes the same packages from the same sources for the Python 3.14 of this Mac, to compare their files with a pack without a handheld.
# Python itself comes ready from python.org and numpy from its authors. The rest is compiled here with the NDK. Downloads are pinned by SHA-256 and kept
# in $DM_ROOT/build/cache/pyrt; nothing is installed. The idea and launcher.c are from D2R-Rakanishu 1.1.0 (MIT, N1v0k), whose script needs Linux.
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/../../.."; source scripts/env.sh
KIND=${1:-}; OUT=${2:-}
case $KIND in android|mac) ;; *) OUT= ;; esac
[ -n "$OUT" ] || { echo "usage: build_runtime.sh <android|mac> <output folder>"; exit 2; }
[ "$(uname -sm)" = "Darwin arm64" ] || { echo "only tried on a Mac with an Apple chip"; exit 1; }
NDK=$ANDROID_HOME/ndk/29.0.14206865; TC=$NDK/toolchains/llvm/prebuilt/darwin-x86_64/bin
CM=$(ls -d "$ANDROID_HOME"/cmake/*/bin | sort -V | tail -1); [ -x "$CM/ninja" ] || { echo "missing CMake: sdkmanager 'cmake;3.31.6'"; exit 1; }
[ "$KIND" = mac ] || [ -d "$TC" ] || { echo "missing NDK: sdkmanager 'ndk;29.0.14206865'"; exit 1; }
PY314=$(command -v python3.14) || { echo "missing Python 3.14: brew install python@3.14"; exit 1; }
CACHE=$DM_ROOT/build/cache/pyrt; W=$CACHE/work-$KIND; S=$CACHE/src; DL=$CACHE/dl; mkdir -p "$DL" "$S" "$W"

PYV=3.14.10; PILLOW=13.0.0
# folder, SHA-256, address. Keep Pillow, zlib-ng, FreeType, lz4 and capstone at the versions in dm/tools/pack_tools.py: they decide the bytes of the pack
SOURCES="
android-python 423c80b957330cf0ebb92b9b20f2294c292144a441bdb0ceb8c69d14928e569b https://www.python.org/ftp/python/$PYV/python-$PYV-aarch64-linux-android.tar.gz
python de414a57119abef52784d8993e341d53aed635fc2b05c2607d9f98a2c5b72032 https://www.python.org/ftp/python/$PYV/Python-$PYV.tar.xz
zlib 9a93b2b7dfdac77ceba5a558a580e74667dd6fede4585b91eefb60f03b72df23 https://zlib.net/fossils/zlib-1.3.1.tar.gz
zlib-ng f9c65aa9c852eb8255b636fd9f07ce1c406f061ec19a2e7d508b318ca0c907d1 https://github.com/zlib-ng/zlib-ng/archive/refs/tags/2.3.3.tar.gz
freetype e61b31ab26358b946e767ed7eb7f4bb2e507da1cfefeb7a8861ace7fd5c899a1 https://download.savannah.gnu.org/releases/freetype/freetype-2.14.3.tar.gz
pillow cdcd1ba258178f7356d74170c9a81ba4eab6a5d55748bc402a5a2a6fe6be3510 https://files.pythonhosted.org/packages/source/p/pillow/pillow-$PILLOW.tar.gz
lz4 5f0b9e53c1e82e88c10d7c180069363980136b9d7a8306c4dca4f760d60c39f0 https://files.pythonhosted.org/packages/source/l/lz4/lz4-4.4.5.tar.gz
capstone 0429af292ddc604d3c9344696807e281d5e728db029f00e6a4ea9e3bff1aac9e https://files.pythonhosted.org/packages/source/c/capstone/capstone-5.0.9.tar.gz
numpy-android e7ca67e18331d800bae6414d945db97617af1df4f6cc2de65ef550771cad80b8 https://files.pythonhosted.org/packages/cp314/n/numpy/numpy-2.6.0-cp314-cp314-android_24_arm64_v8a.whl
numpy-mac 683d2fc7d9362f0f84911715ba01489b2f39bad8afede38259987926abc66dad https://files.pythonhosted.org/packages/cp314/n/numpy/numpy-2.6.0-cp314-cp314-macosx_11_0_arm64.whl
"
fetch() {   # each source is unpacked once; the digest beside it notices a changed version
  local name=$1 sum=$2 url=$3 f=$DL/$1-${3##*/}
  [ "$(cat "$S/$name.sha256" 2> /dev/null)" = "$sum" ] && return
  [ -f "$f" ] || { curl -fsSL --retry 3 --connect-timeout 20 -o "$f.part" "$url" && mv "$f.part" "$f"; } || { echo "download failed: $url"; return 1; }
  echo "$sum  $f" | shasum -a 256 -c - > /dev/null || { echo "wrong checksum: $f"; return 1; }
  rm -rf "${S:?}/${name:?}"; mkdir "$S/$name"
  case $f in *.whl) unzip -q "$f" -d "$S/$name" ;; *) tar -xf "$f" -C "$S/$name" $([ "$name" = android-python ] || echo --strip-components=1) ;; esac
  echo "$sum" > "$S/$name.sha256"
}
while read -r name sum url; do
  case $name in "") ;; android-python|numpy-android) [ "$KIND" = mac ] || fetch "$name" "$sum" "$url" ;; numpy-mac) [ "$KIND" = android ] || fetch "$name" "$sum" "$url" ;; *) fetch "$name" "$sum" "$url" ;; esac
done <<< "$SOURCES"

C=(-S dm/android/python -B "$W" -G Ninja -DCMAKE_MAKE_PROGRAM="$CM/ninja" -DCMAKE_BUILD_TYPE=Release -DSRC="$S" -DPILLOW=$PILLOW "-DCMAKE_C_FLAGS=-ffile-prefix-map=$S=/src -ffile-prefix-map=$PWD=/d2r")
if [ "$KIND" = android ]; then
  P=$S/android-python/prefix; X=.cpython-314-aarch64-linux-android.so; LIB=so
  C+=(-DCMAKE_TOOLCHAIN_FILE="$NDK/build/cmake/android.toolchain.cmake" -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=26 -DPY_INCLUDE="$P/include/python3.14" -DPY_LIB="$P/lib/libpython3.14.so")
else X=.cpython-314-darwin.so; LIB=dylib; C+=(-DCMAKE_OSX_DEPLOYMENT_TARGET=13.0 -DPY_INCLUDE="$("$PY314" -c 'import sysconfig; print(sysconfig.get_path("include"))')"); fi
rm -rf "${W:?}/site-packages"
{ "$CM/cmake" "${C[@]}" -DSUFFIX=$X && "$CM/cmake" --build "$W"; } > "$W/build.log" 2>&1 || { grep -E "error|Error" "$W/build.log" | head; tail -5 "$W/build.log"; echo "failed, see $W/build.log"; exit 1; }

T=$OUT.part; rm -rf "${OUT:?}.part"; mkdir -p "$T/licenses"; cp -R "$W/site-packages" "$T/"; Q=$T/site-packages
# The Python parts of the packages, and the record of their version that pack_tools.py reads
rsync -a --include '*/' --include '*.py' --exclude '*' "$S/pillow/src/PIL" "$S/lz4/lz4" "$S/capstone/capstone" "$Q/"
for p in pillow lz4 capstone; do d=$Q/$p-$(sed -n 's/^Version: //p' "$S/$p/PKG-INFO" | head -1).dist-info; mkdir "$d"; cp "$S/$p/PKG-INFO" "$d/METADATA"; done
rsync -a --exclude tests --exclude '*.pyi' --exclude '*_tests.*.so' --exclude /numpy/_core/include --exclude /numpy/_core/lib --exclude /numpy/f2py --exclude /bin "$S/numpy-$KIND/" "$Q/"
cp "$W/libdeswizzle.$LIB" "$W/libsharpen.$LIB" "$T/"
if [ "$KIND" = android ]; then
  mkdir "$T/lib"; cp "$P/lib/libpython3.14.so" "$W/python3" "$T/"
  # Without what the pack build doesn't use: tests, windows, installers, encryption, databases
  rsync -a --exclude __pycache__ --exclude test --exclude idlelib --exclude tkinter --exclude turtledemo --exclude ensurepip --exclude pydoc_data --exclude sqlite3 --exclude site-packages \
    --exclude 'config-*' --exclude '_test*' --exclude 'xx*' --exclude '_xx*' --exclude '_ctypes_test*' --exclude '_ssl.*' --exclude '_hashlib.*' --exclude '_sqlite3.*' "$P/lib/python3.14" "$T/lib/"
  LC_ALL=C sed -i '' 's|/Users/runner|/build|g' "$T"/lib/python3.14/_sysconfig*   # python.org's build folder. No APK of ours may name a folder of a computer
  mv "$Q/zlib$X" "$T/lib/python3.14/lib-dynload/"
  find "$T" -name '*.so' -not -path '*/numpy*' -exec "$TC/llvm-strip" --strip-unneeded {} +; "$TC/llvm-strip" "$T/python3"
  "$PY314" -m compileall -q -j 0 --invalidation-mode unchecked-hash -s "$T" "$T/lib" "$Q" > /dev/null || true   # otherwise the first start on the handheld compiles it
  # (binascii uses Android's libz.so for a checksum. The packing doesn't: the zlib module has its own)
  for f in $(find "$T" -name '*.so') "$T/python3"; do
    ! "$TC/llvm-readelf" -lW "$f" | awk '$1 == "LOAD" { print $NF }' | grep -qvE '^0x(4000|10000)$' || { echo "not built for 16 KB pages: $f"; exit 1; }
    for n in $("$TC/llvm-readelf" -dW "$f" | sed -n 's/.*(NEEDED).*\[\(.*\)\]/\1/p'); do
      case $n in libc.so|libm.so|libdl.so|liblog.so|libz.so|libpython3.14.so) ;; *) [ -n "$(find "$T" -name "$n")" ] || { echo "$f needs $n"; exit 1; } ;; esac
    done
  done
else printf '#!/bin/bash\nH=$(cd "$(dirname "$0")" && pwd); PYTHONPATH=$H/site-packages exec %s "$@"\n' "$PY314" > "$T/python3"; chmod +x "$T/python3"; cp dm/android/python/like_android.py "$Q/usercustomize.py"; fi
! LC_ALL=C grep -rlaF "$HOME" "$T" --include='*.so' --include='*.dylib' --include='*.pyc' | grep . || { echo "these name a folder of this computer"; exit 1; }
for p in python zlib zlib-ng freetype pillow lz4 capstone; do
  mkdir "$T/licenses/$p"; find "$S/$p" -maxdepth 1 -type f \( -iname 'LICENSE*' -o -iname 'COPYING*' \) -exec cp {} "$T/licenses/$p/" \;; done
cp "$S/freetype/docs/FTL.TXT" "$T/licenses/freetype/"; cp "$S/zlib/README" "$T/licenses/zlib/"   # numpy's are in its dist-info folder
rm -rf "${OUT:?}"; mv "$T" "$OUT"; du -sh "$OUT" | cut -f1
