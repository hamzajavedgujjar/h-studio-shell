#!/bin/bash
# Produce the independently distributed runtime, never bundled in the store APK.
set -euo pipefail
cd "$(dirname "$0")/.."
case "${1:-}" in
  armhf) input=input/kali.tar.xz; expected=f4347cd6fffe4f2cc7e7cb246f62f35bd26ded5374909e6f3afe37f946c755e8 ;;
  arm64) input=input/kali-arm64.tar.xz; expected=102bbed2502f12a62430cd46c97d4773484cc779397266abf39fe6d6a16650a6 ;;
  *) echo "Usage: $0 armhf|arm64" >&2; exit 2 ;;
esac
export BUILD_ARCH="$1"
export ARM64_ROOTFS_SHA256=96aeced81a857a987715a14417af05c2934e3e19052d6151c398a1c215448b60
./fetch-image.sh
out="standalone-images/$BUILD_ARCH"
mkdir -p "$out"
# Keep the gzip header's basename identical to the pinned build.
python3 pack.py "$input" "$out/linux.pak" "$BUILD_ARCH"
printf '%s  %s\n' "$expected" "$out/linux.pak" | sha256sum -c -
