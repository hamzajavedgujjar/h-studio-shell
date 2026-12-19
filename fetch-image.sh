#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p input
cd input
case "${BUILD_ARCH:-armhf}" in
  armhf) file="kali-nethunter-rootfs-minimal-armhf.tar.xz"; sha="a361dca67700a6a54bbd25a2e219903eddf0cfbfdce5008ed8b2aab63ded7a31"; target=kali.tar.xz ;;
  arm64) file="kali-nethunter-rootfs-minimal-arm64.tar.xz"; sha="${ARM64_ROOTFS_SHA256:?Set verified official ARM64 image checksum}"; target=kali-arm64.tar.xz ;;
  *) exit 1 ;;
esac
[[ "$sha" =~ ^[0-9a-fA-F]{64}$ ]] || { echo "Invalid SHA-256"; exit 1; }
if [[ ! -f "$target" ]]; then
  curl --fail --show-error --location --proto '=https' --retry 3 -o "$target.tmp" "https://kali.download/nethunter-images/kali-2026.3/rootfs/$file"
  echo "$sha  $target.tmp" | sha256sum -c -
  mv "$target.tmp" "$target"
fi
echo "$sha  $target" | sha256sum -c -
