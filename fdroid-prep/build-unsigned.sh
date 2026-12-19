#!/bin/bash
# Engineering entry point. Use from a clean copy of the public-edition repository.
set -euo pipefail
base="$(cd "$(dirname "$0")/.." && pwd)"
cd "$base"
: "${JAVA_HOME:?JDK path required}" "${BT:?Android build-tools path required}"
: "${ANDROID_JAR:?Android platform 35 jar required}" "${NDK:?Android NDK r27c path required}"
: "${BUILD:?Set a new absolute output directory}"
case "${1:-}" in
  armhf) BUILD_ARCH=armhf PUBLIC_VERSION_CODE=11 ;;
  arm64) BUILD_ARCH=arm64 PUBLIC_VERSION_CODE=12 ;;
  *) echo "Usage: build-unsigned.sh armhf|arm64" >&2; exit 2 ;;
esac
export BUILD_ARCH PUBLIC_VERSION_CODE FDROID_CLEAN=1
if [[ -n "${PREVIOUS_APK:-}" ]]; then
    echo "Unset PREVIOUS_APK first; no previous APK may be used." >&2; exit 2
fi
./build.sh
test -s "$BUILD/aligned.apk"
