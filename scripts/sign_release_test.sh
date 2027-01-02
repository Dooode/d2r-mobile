#!/bin/bash
# sign_release.sh with a made-up app and a key for this test only: the first key, the second release, and everything it has to refuse. Needs Java and the Android build tools.
cd "$(dirname "$0")"; source ./env.sh > /dev/null 2>&1
B=$(ls -d "$ANDROID_HOME"/build-tools/* 2> /dev/null | tail -1); [ -f "$B/lib/apksigner.jar" ] || { echo "no Android build tools"; exit 1; }
W=$(mktemp -d); trap 'rm -rf "$W"' EXIT; mkdir "$W/r" "$W/app"; bad=0; export DM_SIGN_DIR="$W/key"
# the smallest app that can be signed: a manifest, packed by aapt2
echo '<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="t.sign" android:versionCode="'$((10#$(python3 ./update_json.py | sed -n 's/.*"code": \([0-9]*\),/\1/p')))'" android:versionName="'"$(python3 ./update_json.py | sed -n 's/^  "version": "\(.*\)",/\1/p')"'"><uses-sdk android:minSdkVersion="31" android:targetSdkVersion="36"/><application/></manifest>' > "$W/app/AndroidManifest.xml"
"$B/aapt2" link -o "$W/r/u.apk" --manifest "$W/app/AndroidManifest.xml" -I "$(ls "$ANDROID_HOME"/platforms/android-*/android.jar | tail -1)" || exit 1
# keytool and apksigner ask in the terminal; without one they read what is here. Each takes all there is, so the next answer comes later: '@' waits until the key is there
go() { { printf "${1%%@*}"; case $1 in *@*) for i in $(seq 100); do [ ! -s "$W/key/d2r-mobile.p12" ] || break; sleep 0.1; done; sleep 1; printf "${1#*@}" ;; esac; } | ./sign_release.sh "$W/r/u.apk" "$B/lib/apksigner.jar" > "$W/out" 2>&1; RC=$?; }
want() { if [ "$2" = "$3" ]; then echo "ok   $1"; else echo "FAIL $1: got $2, wanted $3"; bad=1; cat "$W/out"; fi; }
P=test-only-password; python3 ./update_json.py > "$W/r/update.in.json"
go 'no\n'; want "no key without the words" "$RC $(ls "$W/key" 2> /dev/null | wc -l | tr -d ' ')" "1 0"
go "new key\n$P\n$P\n@$P\n"; want "first release: key made, app signed" "$RC $(grep -c '^SIGNED' "$W/out") $(ls "$W/r" | tr '\n' ' ')" "0 1 D2RMobile-android.apk D2RMobile-android.apk.sha256 u.apk update.in.json update.json "
F=$(cat "$W/key/fingerprint.txt"); (cd "$W/r" && shasum -a 256 -c D2RMobile-android.apk.sha256 > /dev/null); want "its SHA-256 is right" $? 0
J=../dm/android/app/src/main/java/com/xiaoboluo/d2r; mkdir "$W/j"; "$JAVA_HOME/bin/javac" -encoding UTF-8 -d "$W/j" $J/UpdateInfo.java ../dm/android/tests/UpdateInfoTest.java && "$JAVA_HOME/bin/java" -cp "$W/j" com.xiaoboluo.d2r.UpdateInfoTest "$W/r/update.json" > "$W/info" 2>&1
want "the app can read update.json" "$? $(grep -c "^update.json of .*, $(wc -c < "$W/r/D2RMobile-android.apk" | tr -d ' ') bytes" "$W/info")" "0 1"
want "and it has the APK's SHA-256" "$(grep -c "\"sha256\": \"$(cut -d' ' -f1 "$W/r/D2RMobile-android.apk.sha256")\"" "$W/r/update.json")" 1
want "key readable by its owner only" "$(stat -f %Lp "$W/key/d2r-mobile.p12" 2> /dev/null || stat -c %a "$W/key/d2r-mobile.p12")" 600
go "$P\n"; want "next release: same key" "$RC $(cat "$W/key/fingerprint.txt")" "0 $F"
go 'wrong-password\n'; want "wrong password: nothing left that looks finished" "$RC $(ls "$W/r" | tr '\n' ' ')" "1 u.apk update.in.json "
mv "$W/key/d2r-mobile.p12" "$W/kept"; go "new key\n$P\n$P\n"; want "key lost: no new one in silence" "$RC $(ls "$W/key" | tr '\n' ' ')" "1 fingerprint.txt "
echo 00 > "$W/key/fingerprint.txt"; mv "$W/kept" "$W/key/d2r-mobile.p12"; go "$P\n"; want "another key than before" "$RC $(grep -c 'not the key of the earlier' "$W/out") $(ls "$W/r" | tr '\n' ' ')" "1 1 u.apk update.in.json "
sed 's/"version": ".*"/"version": "99.9.9"/' "$W/r/update.in.json" > "$W/r/x"; mv "$W/r/update.in.json" "$W/form"; mv "$W/r/x" "$W/r/update.in.json"; go "$P\n"; want "update.json about another version" "$RC $(grep -c 'about version 99.9.9' "$W/out")" "1 1"
rm "$W/r/update.in.json"; go "$P\n"; want "no update.json" "$RC $(grep -c 'update.in.json is missing' "$W/out")" "1 1"; mv "$W/form" "$W/r/update.in.json"
DM_SIGN_DIR="$W/r/key"; go 'no\n'; want "key inside the release folder" "$RC $(grep -c 'must not be in the folder' "$W/out")" "1 1"
exit $bad
