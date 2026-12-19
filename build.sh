#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
project=$PWD
export PATH="$JAVA_HOME/bin:$BT:$PATH"
export BUILD_ARCH="${BUILD_ARCH:-armhf}"
case "$BUILD_ARCH" in armhf) suffix=ARMhf ;; arm64) suffix=ARM64 ;; *) exit 1 ;; esac
if [[ -z "${BUILD:-}" ]]; then
    if [[ "$BUILD_ARCH" == armhf ]]; then export BUILD="$project/build"; else export BUILD="$project/build-arm64"; fi
fi
export BUILD
B="$BUILD"
if [[ "${FDROID_CLEAN:-0}" == 1 ]]; then
    [[ -z "${PREVIOUS_APK:-}" ]] || { echo "A clean build may not reuse a previous APK" >&2; exit 1; }
    [[ "$B" = /* && ! -e "$B" ]] || { echo "Use a new absolute BUILD directory" >&2; exit 1; }
    [[ -d "${NDK:-/missing-ndk}" ]] || { echo "An Android NDK is required" >&2; exit 1; }
fi
mkdir -p "$B"/{apk/assets,classes,java}
find "$B/classes" -name "*.class" -delete
sha256sum -c third_party.sha256
# Never reuse a rootfs or native library directory from another ABI.
if [[ -f "$B/architecture" && "$(cat "$B/architecture")" != "$BUILD_ARCH" ]]; then
    echo "Use a separate BUILD directory for each ABI" >&2; exit 1
fi
printf '%s\n' "$BUILD_ARCH" > "$B/architecture"
# Store build contains no Linux root filesystem or offline package archives.
[[ -z "${PREVIOUS_APK:-}" ]] || { echo "Do not reuse an earlier APK"; exit 1; }
[[ ! -e "$B/apk/assets/linux.pak" && ! -e "$B/apk/assets/offline-tools.zip" ]] || { echo "Use a fresh build directory"; exit 1; }
case "$BUILD_ARCH" in
    armhf) digest=a361dca67700a6a54bbd25a2e219903eddf0cfbfdce5008ed8b2aab63ded7a31; records=32580 ;;
    arm64) digest=96aeced81a857a987715a14417af05c2934e3e19052d6151c398a1c215448b60; records=34308 ;;
esac
url="https://kali.download/nethunter-images/kali-2026.3/rootfs/kali-nethunter-rootfs-minimal-$BUILD_ARCH.tar.xz"
python3 fdroid-prep/runtime-meta.py "$B/apk/assets/runtime.properties" "$BUILD_ARCH" "$records" "$digest" "$url"
./native/build.sh
cd "$B"
term="$B/deps/termux-app-0.118.3"
anno="$project/third_party/annotation.jar"
vpn="$project/third_party"
case "$BUILD_ARCH" in armhf) abi=armeabi-v7a;; arm64) abi=arm64-v8a;; esac
mkdir -p "apk/lib/$abi"
unzip -p "$vpn/tunnel.aar" "jni/$abi/libwg-go.so" > "apk/lib/$abi/libwg-go.so"
test -s "apk/lib/$abi/libwg-go.so"
runtimejars=("$vpn/tar.jar" "$vpn/io.jar" "$vpn/lang.jar" "$vpn/codec.jar" "$vpn/xz.jar")
vpncp="$vpn/tunnel.jar:$vpn/collection.jar:$vpn/kotlin.jar:$anno$(printf ":%s" "${runtimejars[@]}")"
sed -i 's/mSession.onCopyTextToClipboard(clipboardText);/\/\/ OSC clipboard changes are disabled./' "$term/terminal-emulator/src/main/java/com/termux/terminal/TerminalEmulator.java"
sed -i 's/" - press Enter]"/" - tap to restart]"/' "$term/terminal-emulator/src/main/java/com/termux/terminal/TerminalSession.java"
aapt2 compile --dir "$project/res" -o compiled.zip
aapt2 link --version-code "${PUBLIC_VERSION_CODE:?Public build version code is required}" -o resources.apk -I "$ANDROID_JAR" --manifest "$project/AndroidManifest.xml" --java "$B/java" --custom-package pk.falak.linux --extra-packages com.termux.view compiled.zip
find "$project/src" "$term/terminal-emulator/src/main/java" "$term/terminal-view/src/main/java" java -name '*.java' >sources.txt
javac -source 8 -target 8 -encoding UTF-8 -Xlint:-options -bootclasspath "$ANDROID_JAR:$BT/core-lambda-stubs.jar" -classpath "$vpncp" -d classes @sources.txt
jar cf project.jar -C classes .
rm -f apk/classes*.dex
# Java 8+ library API compatibility, especially WireGuard's java.time on Android 7.
d8 --release --lib "$ANDROID_JAR" --min-api 24 --desugared-lib "$vpn/desugar.json" --desugared-lib-pg-conf-output desugar-keep.pro --output apk project.jar "$vpn/tunnel.jar" "$vpn/collection.jar" "$vpn/kotlin.jar" "$anno" "${runtimejars[@]}"
mkdir -p l8dex; rm -f l8dex/classes*.dex
java -cp "$BT/lib/d8.jar" com.android.tools.r8.L8 --release --lib "$ANDROID_JAR" --min-api 24 --desugared-lib "$vpn/desugar.json" --pg-conf desugar-keep.pro --output l8dex "$vpn/desugar.jar"
nextdex=2
while [[ -f "apk/classes${nextdex}.dex" ]]; do nextdex=$((nextdex+1)); done
for dex in l8dex/classes*.dex; do cp "$dex" "apk/classes${nextdex}.dex"; nextdex=$((nextdex+1)); done
mkdir -p apk/assets/licenses
cp "$project"/licenses/* apk/assets/licenses/
cp resources.apk unsigned.apk
( cd apk; TZ=Asia/Karachi zip -q -X -D -0 -r ../unsigned.apk classes*.dex lib assets )
zipalign -f -p 4 unsigned.apk aligned.apk
if [[ "${FDROID_CLEAN:-0}" == 1 ]]; then
    zipalign -c -p 4 aligned.apk
    aapt dump badging aligned.apk | grep -E 'package:|sdkVersion|targetSdkVersion|native-code|launchable-activity|permission:'
    sha256sum aligned.apk
    exit 0
fi
umask 077
if [[ -z "${KEYSTORE:-}" ]]; then
  export KEYSTORE=$B/testkey.p12
  if [[ ! -f "$KEYSTORE" ]]; then
    openssl rand -hex 28 > "$B/.local-key-password"
    export STOREPASS="$(cat "$B/.local-key-password")"
    keytool -genkeypair -keystore "$KEYSTORE" -storepass:env STOREPASS -keyalg RSA -keysize 3072 -alias falak -validity 4380 -dname 'CN=Falak Linux Local Test'
  fi
  export STOREPASS="$(cat "$B/.local-key-password")"
fi
apksigner sign --v4-signing-enabled false --ks "$KEYSTORE" --ks-pass env:STOREPASS --out "H-Studio-Shell-$suffix.apk" aligned.apk
apksigner verify --verbose --print-certs "H-Studio-Shell-$suffix.apk"
zipalign -c -p 4 "H-Studio-Shell-$suffix.apk"
aapt dump badging "H-Studio-Shell-$suffix.apk" | grep -E 'package:|sdkVersion|targetSdkVersion|native-code|launchable-activity|permission:'
sha256sum "H-Studio-Shell-$suffix.apk"
