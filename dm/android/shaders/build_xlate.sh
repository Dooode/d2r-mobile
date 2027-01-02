#!/bin/bash
# Builds the shader part of the on-device pack build, on a Mac with an Apple chip:
#   build_xlate.sh <android|mac> <output folder>
# The output folder gets the translator library (libdmsh_xlate.so or .dylib), dmsh_run, queries/ and SOURCES.sha256. "mac" is for comparing without a handheld.
# The .NET SDK (231 MB) and the NuGet packages are downloaded once into $DM_ROOT/build/cache/xlate, nothing is installed. Both are pinned by SHA-512,
# the packages in xlate-packages.txt. Microsoft doesn't promise that an Android library can be built on a Mac; with these versions it can.
# After D2R-Rakanishu 1.1.0 (https://github.com/N1v0k/D2R-Rakanishu, MIT, N1v0k), whose script needs Linux x86_64.
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/../../.."; source scripts/env.sh
KIND=${1:-}; OUT=${2:-}
case $KIND in android) RID=linux-bionic-arm64 LIB=so ;; mac) RID=osx-arm64 LIB=dylib ;; *) echo "usage: build_xlate.sh <android|mac> <output folder>"; exit 2 ;; esac
[ -n "$OUT" ] || { echo "usage: build_xlate.sh <android|mac> <output folder>"; exit 2; }
[ "$(uname -sm)" = "Darwin arm64" ] || { echo "only tried on a Mac with an Apple chip"; exit 1; }
HERE=dm/android/shaders; NDK=$ANDROID_HOME/ndk/29.0.14206865; TC=$NDK/toolchains/llvm/prebuilt/darwin-x86_64/bin
SDK=10.0.403; SDK_SHA=5893c66b48ea3674c7da18501059d606e96f3672fabe4d5e41762e692c7c83df3ee0b2b9dc5a0786191da2dc413d7335158101c14c935ab217f31ac2529770f3
CACHE=$DM_ROOT/build/cache/xlate; NET=$CACHE/dotnet-$SDK; W=$CACHE/work-$KIND; S=$W/src; N=$CACHE/nuget-$KIND
[ "$KIND" = mac ] || [ -d "$TC" ] || { echo "missing NDK: sdkmanager 'ndk;29.0.14206865'"; exit 1; }
CM=$(ls -d "$ANDROID_HOME"/cmake/*/bin | sort -V | tail -1); [ -x "$CM/ninja" ] || { echo "missing CMake: sdkmanager 'cmake;3.31.6'"; exit 1; }
mkdir -p "$CACHE"
if [ ! -x "$NET/dotnet" ]; then
  T=$CACHE/dotnet-sdk-$SDK-osx-arm64.tar.gz
  [ -f "$T" ] || { curl -fL --retry 3 -o "$T.part" "https://builds.dotnet.microsoft.com/dotnet/Sdk/$SDK/${T##*/}"; mv "$T.part" "$T"; }
  echo "$SDK_SHA  $T" | shasum -a 512 -c - > /dev/null || { echo "wrong checksum: $T"; exit 1; }
  rm -rf "$NET.part"; mkdir "$NET.part"; tar -xzf "$T" -C "$NET.part"; mv "$NET.part" "$NET"; rm "$T"
fi

# The translator, from a copy of its sources: no leftovers from other builds, and global.json holds the SDK to its version
rm -rf "$S" "$W/out" "$W/home"; mkdir -p "$S" "$W/home"
SRC=$(git ls-files -co --exclude-standard dm/gfx/tools/dmsh_xlate dm/gfx/tools/dmsh_xlate_native dm/third_party/ryujinx | LC_ALL=C sort)
for f in $SRC; do mkdir -p "$S/${f%/*}"; cp "$f" "$S/$f"; done
echo "{ \"sdk\": { \"version\": \"$SDK\", \"rollForward\": \"disable\" } }" > "$S/global.json"
echo '<configuration><packageSources><clear /><add key="nuget.org" value="https://api.nuget.org/v3/index.json" /></packageSources></configuration>' > "$S/NuGet.Config"
A=(-c Release -r $RID -o "$W/out" -nologo -v quiet -p:ContinuousIntegrationBuild=true -p:Deterministic=true -p:PathMap="$S=/src" -p:DebugType=none -p:StripSymbols=true)
[ "$KIND" = mac ] || A+=(-p:DisableUnsupportedError=true -p:PublishAotUsingRuntimePack=true)
( cd "$S"; unset DOTNET_ROLL_FORWARD; [ "$KIND" = mac ] || PATH=$TC:$PATH
  export DOTNET_ROOT=$NET DOTNET_CLI_HOME=$W/home DOTNET_CLI_TELEMETRY_OPTOUT=1 DOTNET_NOLOGO=1 NUGET_PACKAGES=$N MSBUILDDISABLENODEREUSE=1
  "$NET/dotnet" publish dm/gfx/tools/dmsh_xlate_native/dmsh_xlate_native.csproj "${A[@]}" ) > "$W/publish.log" 2>&1 || { tail -20 "$W/publish.log"; echo "translator failed, see $W/publish.log"; exit 1; }
for d in "$N"/*/*/; do d=${d%/}; v=${d##*/}; p=${d%/*}; p=${p##*/}; echo "$p $v $(cat "$d/$p.$v.nupkg.sha512")"; done | LC_ALL=C sort > "$W/packages.txt"
awk -v k=$KIND '$1 == "all" || $1 == k { print $2, $3, $4 }' $HERE/xlate-packages.txt | LC_ALL=C sort | diff - "$W/packages.txt" || { echo "the packages differ from xlate-packages.txt"; exit 1; }
L=$W/out/dmsh_xlate.$LIB
if [ "$KIND" = android ]; then
  [ "$("$TC/llvm-readelf" -dW "$L" | sed -n 's/.*(NEEDED).*\[\(.*\)\]/\1/p' | sort | tr '\n' ' ')" = "libc.so libdl.so libm.so " ] || { echo "the translator needs other libraries than Android has"; exit 1; }
  [ "$("$TC/llvm-nm" -D --defined-only "$L" | grep -cE ' T dmsh_xlate_(one|free)(@|$)')" = 2 ] || { echo "the translator lacks its two functions"; exit 1; }
  ! "$TC/llvm-readelf" -lW "$L" | awk '$1 == "LOAD" { print $NF }' | grep -vq '^0x4000$' || { echo "the translator isn't built for 16 KB pages"; exit 1; }
fi
! LC_ALL=C grep -aqF "$HOME" "$L" || { echo "the translator names a folder of this computer"; exit 1; }

C=(-S $HERE -B "$W/run" -G Ninja -DCMAKE_MAKE_PROGRAM="$CM/ninja" -DCMAKE_BUILD_TYPE=Release)
[ "$KIND" = mac ] || C+=(-DCMAKE_TOOLCHAIN_FILE="$NDK/build/cmake/android.toolchain.cmake" -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=26 -DANDROID_STL=c++_static)
{ "$CM/cmake" "${C[@]}" && "$CM/cmake" --build "$W/run"; } > "$W/run.log" 2>&1 || { tail -20 "$W/run.log"; echo "dmsh_run failed, see $W/run.log"; exit 1; }
[ "$KIND" = mac ] || "$TC/llvm-strip" "$W/run/dmsh_run"

# The 4 shaders the project wrote itself are the same on every device, so the handheld doesn't need the compiler for them
rm -rf "$W/queries"; "${DM_PYTHON:-python3}" dm/gfx/tools/pack_builtin_queries.py --output "$W/queries" > "$W/queries.log" 2>&1 || { tail -5 "$W/queries.log"; exit 1; }

mkdir -p "$OUT"; rm -rf "$OUT/queries"; cp -R "$W/queries" "$OUT/"; cp "$L" "$OUT/libdmsh_xlate.$LIB"; cp "$W/run/dmsh_run" "$OUT/"
cat "$N"/microsoft.netcore.app.runtime.nativeaot.*/*/{LICENSE,THIRD-PARTY-NOTICES}.TXT > "$OUT/LICENSE-dotnet.txt"
{ for f in $SRC $(git ls-files -co --exclude-standard $HERE); do shasum -a 256 "$f"; done; } > "$OUT/SOURCES.sha256"
(cd "$OUT"; shasum -a 256 libdmsh_xlate.$LIB dmsh_run; ls -l libdmsh_xlate.$LIB dmsh_run | awk '{ print $5, $NF }')
