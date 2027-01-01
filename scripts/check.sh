#!/bin/bash
# The one test command: every check this fork relies on, run side by side (about a minute).
#   scripts/check.sh          all tests; anything it cannot run here is listed as SKIP
#   scripts/check.sh --apk    also builds the debug APK (about 1.5 more minutes)
#   scripts/check.sh --strict SKIP counts as a failure; use it before a handoff
# iOS, tvOS, macOS and HarmonyOS builds are not checked: this fork ships Android only.
set -u
cd "$(dirname "$0")/.." || exit 1
source scripts/env.sh
APK=0; STRICT=0
for a in "$@"; do case $a in --apk) APK=1 ;; --strict) STRICT=1 ;; *) echo "unknown option $a"; exit 2 ;; esac; done
O=$(mktemp -d "${TMPDIR:-/tmp}/d2r-check.XXXXXX")
V=dm/gfx/vulkan/engine; T=$V/tests; A=dm/android; J=$A/app/src/main/java/com/xiaoboluo/d2r
CXX=(clang++ -std=c++17 -O1 -Wno-unused-function -I"$V" -I dm/gfx/nvn/include)
VK=""; for d in /opt/homebrew/include /usr/local/include /usr/include; do [ -f "$d/vulkan/vulkan.h" ] && { VK=$d; break; }; done
WASM=$(ls "$DM_NDK"/toolchains/llvm/prebuilt/*/bin/clang++ 2>/dev/null | head -1)
GAME=$DM_ROOT/data/switch/3.3.94012/Update/RomFS/data/build_manifest.psv
names=(); pids=(); skips=()
run() { local n=$1; shift; ( "$@" ) > "$O/$n.log" 2>&1 & pids+=($!); names+=("$n"); }
skip() { skips+=("$1: $2"); }

cpp() { "${CXX[@]}" "$T/$1.cpp" "${@:2}" -o "$O/$1" && "$O/$1"; }
c() { clang -O1 -I. "$1" "${@:3}" -lm -o "$O/$2" && "$O/$2"; }
java_test() { local P=; [[ "${*:2}" == */widget/* ]] && P=widget.; mkdir -p "$O/j$1" && "$JAVA_HOME/bin/javac" -encoding UTF-8 -d "$O/j$1" "${@:2}" "$A/tests/$1.java" && "$JAVA_HOME/bin/java" -cp "$O/j$1" "com.xiaoboluo.d2r.$P$1"; }
touch_snapshot() { c "$A/tests/test_touch_snapshot.c" touch; }
touch_shared() { make -j4 -C dm/ios/tests test; }
host() { python3 scripts/host_tests.py; }
no_private_files() {
  # Tracked or about to be: keys, game archives, saves, packages, signing material.
  local bad; bad=$(git ls-files -co --exclude-standard | grep -iE '(^|/)(prod|title|console)\.keys$|\.(nsp|xci|nca|nso|d2s|d2i|apk|aab|keystore|jks|p12|xgs|data)$')
  [ -z "$bad" ] || { echo "must not be in the repository:"; echo "$bad"; return 1; }
}
apk() { bash $A/tools/shell_apk.sh -PdmAppId=com.xiaoboluo.d2r.dev && python3 scripts/no_russian.py --apk "$DM_ROOT/build/android_shell/D2RMobile-android.apk"; }
bundle_files() {   # what a handheld needs to build the pack: every line still names a file
  local p; while read -r p; do case $p in ""|\#*) ;; *) [ -n "$(git ls-files -co --exclude-standard -- "$p")" ] || { echo "$A/python/files.txt: nothing at $p"; return 1; } ;; esac; done < $A/python/files.txt
}
shell_syntax() { local f; for f in scripts/*.sh $A/tools/*.sh $A/shaders/*.sh $A/python/*.sh; do bash -n "$f" || return 1; done; }

run private_files no_private_files
run shell_syntax shell_syntax
run cool scripts/cool_test.sh
run perf_report python3 scripts/perf_report.py --selftest
run late_frames python3 scripts/late_frames.py --selftest
run bundle_files bundle_files
run pack_cache python3 dm/tools/tests/test_pack_cache.py
run pack_list python3 dm/tools/tests/test_pack_list.py
run page python3 scripts/page_check.py
run page_check python3 scripts/page_check_test.py
run i18n_literals python3 dm/i18n/scan_literals.py
run i18n_table python3 dm/ios/tools/dm_i18n.py --check
run no_russian python3 scripts/no_russian.py
run launch_title python3 dm/android/tools/gen_title.py --check
run network python3 $A/tests/test_network.py
run news python3 scripts/update_json.py --check
run notices python3 dm/android/tools/gen_notices.py --check
run mode_scan python3 dm/host/tests/mode_scan.py dm
run native_write_scan python3 dm/host/tests/native_write_scan.py dm/host
run lifecycle c $A/tests/lifecycle_dispatch_test.c lifecycle
run romfs_link c $A/tests/test_romfs_link.c romfs_link
run debug_env c $A/tests/test_debug_env.c debug_env
run movie c $A/tests/test_movie.c movie -Idm/host -Wno-unused-function -fsanitize=address,undefined -fno-sanitize-recover=all
run webm c $A/tests/test_webm.c webm -fsanitize=address,undefined -fno-sanitize-recover=all
run log_trim c $A/tests/test_log_trim.c log_trim
run audio_reopen c $A/tests/test_audio_reopen.c audio_reopen -w -I$A/tests/fake_aaudio -Idm/host -lpthread
run pin_policy c $A/tests/pin_policy_test.c pin_policy
run vk_driver c $A/tests/test_vk_driver.c vk_driver -Wall -Wextra -fsanitize=address,undefined -fno-sanitize-recover=all
run touch_assets python3 $A/tests/test_touch_assets.py
if python3 -c 'import numpy, PIL' 2> /dev/null; then run sharpen python3 $A/tests/test_sharpen.py; else skip "sharpen" "no numpy or Pillow"; fi
run touch_snapshot touch_snapshot
run shader_runner python3 $A/tests/test_dmsh_run.py
for t in cam writeback_skip adreno_policy memo_table; do run "$t" cpp "${t}_test"; done
for t in dispatch_guard:dispatch spirv_quad:quad forward_temps:temps ldc_fold:ldc raster_facts:raster warp32:warp; do run "${t%:*}" cpp "${t%:*}_test" "$V/xbg_spirv_${t#*:}.cpp"; done
for t in copy_stride_test event_order_test pipeline_memo_source_test resident_texel_test source_structure_test test_read_preflight_order; do run "$t" python3 "$T/$t.py"; done
run pace c dm/gfx/tests/t_pace.c pace
run adaptive_pace c dm/gfx/tests/t_adaptive_pace.c adaptive_pace
run companion_mark c dm/gfx/tests/t_companion_mark.c companion_mark
run companion_row c dm/host/tests/t_companion_row.c companion_row
run front c dm/host/tests/t_front.c front
run depth24_float c $T/depth24_float_test.c depth24 $V/xbg_depth.c -I"$V" -I dm/gfx/nvn/include
run pool_flags_registry c $T/pool_flags_registry_test.c poolflags -I"$V" -I dm/gfx/nvn/include
if [ -n "$VK" ]; then
  run native_bc_policy cpp native_bc_policy_test -I"$VK" "$V/xbg_blit.cpp"
  run pipeline_memo cpp pipeline_memo_test -I"$VK"
else skip "native_bc_policy, pipeline_memo" "no Vulkan headers (brew install vulkan-headers)"; fi
if [ -n "$WASM" ]; then for t in occlusion_batch_test texel_memo_lifetime_test texture_cache_regression; do run "$t" python3 "$T/$t.py" --compiler "$WASM"; done
  run vk_table python3 $A/tests/test_vk_table.py "$DM_NDK"
else skip "occlusion_batch, texel_memo_lifetime, texture_cache, vk_table" "no Android NDK"; fi
if [ -x "${JAVA_HOME:-/nonexistent}/bin/javac" ]; then
  run java_text_input java_test TextInputRulesTest $J/TextInputRules.java
  run java_update_info java_test UpdateInfoTest $J/UpdateInfo.java
  run java_update_job java_test UpdateJobTest $J/UpdateJob.java $J/UpdateLoad.java $J/UpdateInfo.java
  run java_save_transfer java_test SaveTransferTest $J/SaveTransfer.java
  run java_game_folder java_test GameFolderTest $J/GameFolder.java $J/Films.java
  run java_films java_test FilmsTest $J/Films.java $J/GameFolder.java
  run java_pack_job java_test PackJobTest $J/PackJob.java $J/PackParts.java $J/PackProgress.java $J/GameLock.java $J/GameFolder.java $J/Films.java
  run java_driver_zip java_test DriverZipTest $J/DriverZip.java
  run java_driver_elf java_test DriverElfTest $J/DriverElf.java
  run java_drivers java_test DriversTest $J/Drivers.java $J/DriverZip.java $J/DriverElf.java $J/PackParts.java $A/tests/DriverZipTest.java $A/tests/DriverElfTest.java
  run java_game_lock java_test GameLockTest $J/GameLock.java
  run java_pad_nav java_test PadNavTest $J/PadNav.java $J/MenuFocus.java
  run java_map_motion java_test MapMotionTest $J/MapMotion.java
  run java_load_rules java_test LoadRulesTest $J/LoadRules.java
  run java_menu_focus java_test MenuFocusTest $J/MenuFocus.java $J/PadNav.java
  if ls "$ANDROID_HOME"/build-tools/*/lib/apksigner.jar > /dev/null 2>&1; then run sign_release scripts/sign_release_test.sh; else skip "sign_release" "no Android build tools"; fi
  run java_share_log java_test ShareLogTest $J/ShareLog.java
  run java_save_summary java_test SaveSummaryReaderTest $J/widget/SaveSummaryReader.java
else skip "Java tests" "no JDK 17 (JAVA_HOME)"; fi
if [ -f "$GAME" ]; then run host host; run touch_shared touch_shared
else skip "host, touch_shared" "no game files at $DM_ROOT/data/switch/3.3.94012/Update"; fi
if [ $APK = 1 ]; then
  if dm_env_missing > "$O/env.txt"; then run apk apk; else skip "apk" "$(tr '\n' ';' < "$O/env.txt")"; fi
fi

bad=0
for i in "${!pids[@]}"; do
  if wait "${pids[$i]}"; then echo "PASS ${names[$i]}"
  else bad=$((bad + 1)); echo "FAIL ${names[$i]}  (log: $O/${names[$i]}.log)"; grep '^ *FAIL' "$O/${names[$i]}.log" | head -5 | sed 's/^ */  >  /'   # what failed can be above the last lines
    tail -15 "$O/${names[$i]}.log" | sed 's/^/     /'; fi
done
for s in ${skips[@]+"${skips[@]}"}; do echo "SKIP $s"; done
[ $APK = 1 ] && [ -f "$O/apk.log" ] && tail -3 "$O/apk.log"
echo "check: ${#pids[@]} ran, $bad failed, ${#skips[@]} skipped"
[ $bad = 0 ] && { [ $STRICT = 0 ] || [ ${#skips[@]} = 0 ]; }
