#!/bin/bash
# Signs the app for a release, on the computer that has the key:  sign_release.sh <unsigned APK> <apksigner.jar>
# The result is D2RMobile-android.apk beside the unsigned one, with its SHA-256 in D2RMobile-android.apk.sha256, and update.json, in which the app on the
# players' devices finds the new version. All three belong into the release. update.in.json has to be beside the unsigned APK (scripts/update_json.py).
# A person runs this, not an assistant: it asks for the key's password. The key is made once, at the first release, in ~/d2r-signing (or DM_SIGN_DIR).
# Lose the key or its password, and nobody can ever update the app again. Needs Java 17 or later. Test: scripts/sign_release_test.sh
set -eu
stop() { echo "STOPPED: $*" >&2; exit 1; }
[ $# = 2 ] && [ -f "$1" ] && [ -f "$2" ] || stop "usage: sign_release.sh <unsigned APK> <apksigner.jar>"
in=$1; jar=$2; dir=${DM_SIGN_DIR:-$HOME/d2r-signing}; key=$dir/d2r-mobile.p12; print=$dir/fingerprint.txt; alias=d2r-mobile
out=$(cd "$(dirname "$in")" && pwd)/D2RMobile-android.apk
if [ -z "${JAVA_HOME:-}" ]; then for j in /opt/homebrew/opt/openjdk@17 /usr/local/opt/openjdk@17; do [ ! -x "$j/bin/java" ] || JAVA_HOME=$j; done; fi
new=$(dirname "$out")/update.json; form=$(dirname "$out")/update.in.json
[ -f "$form" ] || stop "update.in.json is missing beside the unsigned APK. Without it, no app would find this release"
version=$(sed -n 's/^  "version": "\(.*\)",$/\1/p' "$form")
[ -n "$version" ] && unzip -p "$in" AndroidManifest.xml | LC_ALL=C tr -d '\0' | LC_ALL=C grep -qaF "$version" || stop "update.in.json is about version $version, but the app is another one"
[ "$(grep -c '^  "size": 0,$' "$form") $(grep -c '^  "sha256": "",$' "$form")" = "1 1" ] || stop "update.in.json has no place for the size and the SHA-256"
java=${JAVA_HOME:+$JAVA_HOME/bin/}java; keytool=${JAVA_HOME:+$JAVA_HOME/bin/}keytool
"$java" -version > /dev/null 2>&1 || stop "no Java found. Install it with: brew install openjdk@17"
case "$dir/" in "$(cd "$(dirname "$in")" && pwd)"/*) stop "the key must not be in the folder of the release" ;; esac

if [ ! -f "$key" ]; then
  [ ! -f "$print" ] || stop "$key is gone, but the app was signed with it before. Get it back from your backup. A new key can't update the app"
  echo "There is no key in $dir yet. Make one only for the very first release."
  printf 'Type "new key" to make it: '; read -r answer; [ "$answer" = "new key" ] || stop "nothing was made"
  mkdir -p "$dir"; chmod 700 "$dir"
  echo "Choose a password of at least 12 characters and put it into your password manager first. Nothing is shown while you type."
  "$keytool" -genkeypair -keystore "$key" -storetype PKCS12 -alias $alias -keyalg RSA -keysize 4096 -validity 36500 -dname "CN=D2R Mobile, O=D2R Mobile" || { rm -f "$key"; stop "no key was made"; }
  chmod 600 "$key"
fi

rm -f "$out" "$out.sha256" "$new"
echo "Signing. Type the password of the key:"
"$java" -jar "$jar" sign --v1-signing-enabled false --v2-signing-enabled true --v3-signing-enabled true --v4-signing-enabled false \
  --ks "$key" --ks-key-alias $alias --out "$out.part" "$in" || { rm -f "$out.part"; stop "not signed"; }   # v1 is for Android 6 and older
certs=$("$java" -jar "$jar" verify --print-certs "$out.part") || { rm -f "$out.part"; stop "the signature is not valid"; }
now=$(echo "$certs" | sed -n 's/.*certificate SHA-256 digest: //p' | head -1)
[ -n "$now" ] || { rm -f "$out.part"; stop "the certificate can't be read"; }
if [ -f "$print" ]; then [ "$now" = "$(cat "$print")" ] || { rm -f "$out.part"; stop "this is not the key of the earlier releases ($(cat "$print")). Nobody could update"; }
else echo "$now" > "$print"; echo "Back up the folder $dir now, in two places that are not this computer. The key is no use without its password, so keep that too."; fi
# The signed file has to hold the same files as the one that was tested and handed over
list() { unzip -lv "$1" | awk 'NF >= 8 && $7 ~ /^[0-9a-f]+$/ {print $7, $1, $8}' | sort; }
[ -n "$(list "$in")" ] && [ "$(list "$in")" = "$(list "$out.part")" ] || { rm -f "$out.part"; stop "the signed app differs from the unsigned one"; }
mv "$out.part" "$out"; (cd "$(dirname "$out")" && shasum -a 256 "$(basename "$out")" > "$(basename "$out").sha256")
sum=$(cut -d' ' -f1 "$out.sha256"); size=$(wc -c < "$out" | tr -d ' ')
sed "s/^  \"size\": 0,\$/  \"size\": $size,/; s/^  \"sha256\": \"\",\$/  \"sha256\": \"$sum\",/" "$form" > "$new"
echo; echo "SIGNED: $out"; echo "SHA-256: $sum"; echo "KEY: $now"; echo "FOR THE APP: $new, version $version"
