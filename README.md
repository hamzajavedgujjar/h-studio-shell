# H Studio Shell

H Studio Shell is an independent, rootless Linux workspace for Android. It provides a terminal, local files and developer utilities. It is not affiliated with Kali Linux, OffSec, Termux, or F-Droid.

Android 7 or later is required. Choose the APK for the device's Android userspace: ARMhf (32-bit) or ARM64 (64-bit). The app does not root Android. The Linux guest is installed inside the app's private storage.

## First launch and privacy

Choose **Download Linux** to download the pinned Kali NetHunter Minimal 2026.3 image directly from Kali. This is an opt-in download of separate Linux binaries outside F-Droid's build checks. The app verifies the image before unpacking it. Keep at least 1.5 GB free during setup. Once setup completes, the terminal and local files can be used offline.

The onboarding display name stays on the device. The optional hosted assistant needs an internet connection and sends your message to the service when you choose Send. Do not include secrets in chat. The app does not require an account for its local features.

## Build from source

Use JDK 21, Android SDK platform 35, Android build-tools 36.1.0, Android NDK r27c, Python 3, make, zip, unzip and curl.

```sh
bash fdroid-prep/fetch-dependencies.sh
export JAVA_HOME=/path/to/jdk-21
export BT="$ANDROID_HOME/build-tools/36.1.0"
export ANDROID_JAR="$ANDROID_HOME/platforms/android-35/android.jar"
export NDK="$ANDROID_HOME/ndk/27.2.12479018"
BUILD="$PWD/build" bash fdroid-prep/build-unsigned.sh armhf
BUILD="$PWD/build-arm64" bash fdroid-prep/build-unsigned.sh arm64
```

Build output is the unsigned `aligned.apk` in each output directory. The APK does not bundle Linux, offline packages, signing keys, or a copy of any private app. The version-specific F-Droid metadata in `fdroid-prep/` is a draft, not a store listing.

## License

The original H Studio Shell source is licensed under GPL-3.0-only; see [LICENSE](LICENSE). Third-party components have their own notices and terms in [licenses](licenses), in the source archives in `third_party/`, and within attributed asset archives. The build fetches pinned Maven artifacts using `fdroid-prep/maven-origins.tsv`; the source is available from the respective upstream projects. The app name and artwork do not imply endorsement by those projects.
