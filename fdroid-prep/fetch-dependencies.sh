#!/bin/bash
# Download the exact reviewed, freely licensed Maven artifacts before compilation.
set -euo pipefail
base="$(cd "$(dirname "$0")/.." && pwd)"
cd "$base"
cd third_party
mkdir -p .staging
trap 'rm -f "$base/third_party/.staging/"*.tmp; rmdir "$base/third_party/.staging" 2>/dev/null || true' EXIT
fingerprint(){
    local expected
    expected="$(awk -v name="third_party/$1" '$2==name {print $1;count++} END{if(count!=1)exit 1}' ../third_party.sha256)"
    printf '%s  %s\n' "$expected" "$2" | sha256sum -c -
}
while IFS=$'\t' read -r name url; do
  [[ "$name" =~ ^[A-Za-z0-9._-]+$ ]] || { echo "Unexpected filename" >&2; exit 1; }
  case "$url" in
    https://dl.google.com/dl/android/maven2/*|https://repo.maven.apache.org/maven2/*) ;;
    *) echo "Unapproved Maven source: $url" >&2; exit 1 ;;
  esac
  curl -fLsS --proto '=https' --max-time 60 -o ".staging/$name.tmp" "$url"
  fingerprint "$name" ".staging/$name.tmp"
  mv ".staging/$name.tmp" "$name"
done < ../fdroid-prep/maven-origins.tsv
unzip -p tunnel.aar classes.jar >.staging/tunnel.jar.tmp
fingerprint tunnel.jar .staging/tunnel.jar.tmp
mv .staging/tunnel.jar.tmp tunnel.jar
unzip -p desugar-config.jar META-INF/desugar/d8/desugar.json >.staging/desugar.json.tmp
fingerprint desugar.json .staging/desugar.json.tmp
mv .staging/desugar.json.tmp desugar.json
cd "$base"
sha256sum -c third_party.sha256
