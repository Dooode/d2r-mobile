# Tool paths for this fork. Source it: `source scripts/env.sh`. It fails with the install command when something is missing.
# DM_ROOT is the workspace outside the repository: game files, generated output, Python environment, APKs.
export DM_ROOT="${DM_ROOT:-$HOME/dm-work}"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
if [ -z "${JAVA_HOME:-}" ] && [ -d /opt/homebrew/opt/openjdk@17 ]; then
  export JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home
fi
# The build pins this NDK. Checks also accept the newest installed one, so CI can use the runner's.
DM_NDK="$ANDROID_HOME/ndk/29.0.14206865"
[ -d "$DM_NDK" ] || DM_NDK=$(ls -d "$ANDROID_HOME"/ndk/* 2>/dev/null | sort -V | tail -1)
export DM_NDK
DM_PYTHON="$DM_ROOT/build/cache/dm/venv/bin/python"
[ -x "$DM_PYTHON" ] || DM_PYTHON=$(command -v python3)
export DM_PYTHON
# The shader translator is built for .NET 10; Homebrew installs a newer one. Without this every shader of an import pack fails to translate.
export DOTNET_ROLL_FORWARD="${DOTNET_ROLL_FORWARD:-Major}"
export PATH="$(dirname "$DM_PYTHON"):$DM_ROOT/tools/gradle-9.8.1/bin:$ANDROID_HOME/platform-tools:/opt/homebrew/bin:$PATH"

dm_env_missing() {
  local bad=0
  [ -x "${JAVA_HOME:-/nonexistent}/bin/javac" ] || { echo "missing JDK 17:       brew install openjdk@17"; bad=1; }
  [ -d "$ANDROID_HOME/ndk/29.0.14206865" ] || { echo "missing NDK:          sdkmanager 'ndk;29.0.14206865'"; bad=1; }
  [ -d "$ANDROID_HOME/platforms/android-36" ] || { echo "missing SDK platform: sdkmanager 'platforms;android-36' 'build-tools;36.0.0' 'cmake;3.31.6' platform-tools"; bad=1; }
  command -v gradle >/dev/null || { echo "missing Gradle 9.8.1: unpack it to $DM_ROOT/tools/gradle-9.8.1"; bad=1; }
  "$DM_PYTHON" -c 'import PIL, numpy, lz4, capstone, unicorn' 2>/dev/null || { echo "missing Python packages: python3.12 -m venv $DM_ROOT/build/cache/dm/venv, then $DM_ROOT/build/cache/dm/venv/bin/python -m pip install \$(python3 dm/tools/pack_tools.py --pip)"; bad=1; }
  [ -f "$DM_ROOT/data/switch/3.3.94012/Update/RomFS/data/build_manifest.psv" ] || { echo "missing game files:   $DM_ROOT/data/switch/3.3.94012/Update (attach the drive it links to)"; bad=1; }
  return $bad
}
