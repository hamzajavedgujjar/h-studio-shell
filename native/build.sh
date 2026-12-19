#!/bin/bash
set -euo pipefail
project="$(cd "$(dirname "$0")/.." && pwd)"
build="$BUILD"
case "${BUILD_ARCH:-armhf}" in
  armhf) abi=armeabi-v7a; target=armv7a-linux-androideabi24 ;;
  arm64) abi=arm64-v8a; target=aarch64-linux-android24 ;;
  *) echo "Unsupported BUILD_ARCH" >&2; exit 1 ;;
esac
mkdir -p "$build"/{deps,native} "$build/apk/lib/$abi"
out="$build/apk/lib/$abi"
cd "$build/deps"
for file in proot.tgz term.tgz talloc.tar.gz; do
  if [[ ! -f "$file.done" ]]; then tar -xf "$project/third_party/$file"; touch "$file.done"; fi
done
export PATH="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin:$PATH"
export CC="$target-clang" AR=llvm-ar STRIP=llvm-strip OBJCOPY=llvm-objcopy OBJDUMP=llvm-objdump
deps="$build/deps"
cd "$build/native"
"$CC" -std=gnu11 -D_GNU_SOURCE -I"$project/native" -fPIC -O2 -c "$deps/talloc-2.4.2/talloc.c" -o talloc.o
"$AR" rcs libtalloc.a talloc.o
export CPPFLAGS="-DARG_MAX=131072 -DVERSION=\\\"5.1-falak\\\" -I$deps/talloc-2.4.2"
export LDFLAGS="-L$build/native -static -Wl,--gc-sections"
export CFLAGS="-O2 -fno-ident -fno-omit-frame-pointer"
mkdir -p pr
if [[ ! -e pr/GNUmakefile ]]; then cp -r "$deps/proot-master/src/." pr/; fi
cp "$project/native/loader-info.py" pr/loader/loader-info.py
sed -i 's/readelf -s \$< | awk -f loader\/loader-info.awk/readelf -sW $< | python3 loader\/loader-info.py/' pr/GNUmakefile
grep -q "#include <string.h>" pr/extension/ashmem_memfd/ashmem_memfd.c || sed -i '1i#include <string.h>' pr/extension/ashmem_memfd/ashmem_memfd.c
export LOADER_CFLAGS="-fno-stack-protector"
make -C pr -j5 GIT=false PROOT_UNBUNDLE_LOADER=/nonexistent
"$STRIP" -o "$out/libguest.so" pr/proot
"$STRIP" -o "$out/libloader.so" pr/loader/loader
"$CC" -std=c11 -Os -fPIC -shared -Wl,-z,relro,-z,now -Wl,-soname,libtermux.so -o "$out/libtermux.so" "$deps/termux-app-0.118.3/terminal-emulator/src/main/jni/termux.c"
if [[ -f "$project/native/install.c" ]]; then
 "$CC" -std=gnu11 -Oz -Wall -Werror -fPIC -shared -Wl,-z,relro,-z,now -Wl,-soname,libunpack.so -o "$out/libunpack.so" "$project/native/install.c" -lz
fi
