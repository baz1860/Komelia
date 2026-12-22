# Komelia - Komga media client

### Downloads:

- Latest prebuilt release is available at https://github.com/Snd-R/Komelia/releases
- Google Play Store https://play.google.com/store/apps/details?id=io.github.snd_r.komelia
- F-Droid https://f-droid.org/packages/io.github.snd_r.komelia/
- AUR package https://aur.archlinux.org/packages/komelia

## Screenshots

<details>
  <summary>Mobile</summary>
   <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" alt="Komelia" width="270">  
   <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" alt="Komelia" width="270">  
   <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" alt="Komelia" width="270">  
   <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" alt="Komelia" width="270">  
   <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/5.png" alt="Komelia" width="270">  
   <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/6.png" alt="Komelia" width="270">  
</details>

<details>
  <summary>Tablet</summary>
   <img src="/fastlane/metadata/android/en-US/images/tenInchScreenshots/1.jpg" alt="Komelia" width="400" height="640">  
   <img src="/fastlane/metadata/android/en-US/images/tenInchScreenshots/2.jpg" alt="Komelia" width="400" height="640">  
   <img src="/fastlane/metadata/android/en-US/images/tenInchScreenshots/3.jpg" alt="Komelia" width="400" height="640">  
   <img src="/fastlane/metadata/android/en-US/images/tenInchScreenshots/4.jpg" alt="Komelia" width="400" height="640">  
   <img src="/fastlane/metadata/android/en-US/images/tenInchScreenshots/5.jpg" alt="Komelia" width="400" height="640">  
   <img src="/fastlane/metadata/android/en-US/images/tenInchScreenshots/6.jpg" alt="Komelia" width="400" height="640">  
</details>

<details>
  <summary>Desktop</summary>
   <img src="/screenshots/1.jpg" alt="Komelia" width="1280">  
   <img src="/screenshots/2.jpg" alt="Komelia" width="1280">  
   <img src="/screenshots/3.jpg" alt="Komelia" width="1280">  
   <img src="/screenshots/4.jpg" alt="Komelia" width="1280">  
   <img src="/screenshots/5.jpg" alt="Komelia" width="1280">  
</details>

## Translations
You can help translate this project to your language by using service provided by [Weblate](https://hosted.weblate.org/engage/komelia/)

[![Translation status](https://hosted.weblate.org/widget/komelia/horizontal-auto.svg)](https://hosted.weblate.org/engage/komelia/)

## Build instructions
Make sure you download all git submodules\
`git clone --recurse-submodules https://github.com/baz1860/Komelia` \
if you already cloned repository without recurse command run\
`git submodule update --init --recursive`

Requires jdk 17 or higher\
Android and JVM targets require C and C++ compiler for native libraries and Node.js for epub readers build.\
Recommended way to build is by using docker images that contain all required build dependencies.\
If you want to build with system toolchain and dependencies try running:\
`./gradlew komeliaBuildNonJvmDependencies` (Linux Only)

Run all commands from the repository root.

## Desktop App
Replace <*platform*> placeholder with your target platform. \
Available platforms include: `linux-x86_64`, `windows-x86_64`

- `docker build -t komelia-build-<platform> . -f ./cmake/<platform>.Dockerfile`
- `docker run --rm -v "$PWD":/build komelia-build-<platform>`
- `./gradlew <platform>_copyJniLibs`
- `./gradlew buildEpubReaders`

Then choose your packaging option:
- `./gradlew :desktopRun` to launch desktop app
- `./gradlew :desktopJar` output in `./komelia-app/desktopApp/build/compose/jars`
- `./gradlew :desktopDeb` output in `./komelia-app/desktopApp/build/compose/binaries`
- `./gradlew :desktopMsi` output in `./komelia-app/desktopApp/build/compose/binaries`

## Android App
Replace <*arch*> placeholder with your target architecture.\
Available architectures include:  `aarch64`, `armv7a`, `x86_64`, `x86`

Most current phones and tablets are `aarch64`.

Requires the Android SDK. Set `ANDROID_HOME` to its location, or set `sdk.dir` in `local.properties`.

1. Build the native libraries. This is slow, but only has to be repeated when native code changes
   - `docker build -t komelia-build-android . -f ./cmake/android.Dockerfile`
   - `docker run --rm -v "$PWD":/build komelia-build-android <arch>`
2. Copy the native libraries into the project: `./gradlew android-<arch>_copyJniLibs`
3. Build the epub readers: `./gradlew buildEpubReaders`

The app still builds if the native libraries are missing, but it can't display comic pages.
For `aarch64`, check that `libvips.so` and `libkomelia_vips.so` are in `./komelia-infra/jni/src/androidMain/jniLibs/arm64-v8a`

Then choose app build option:

- `./gradlew :androidDebug` output in `./komelia-app/androidApp/build/outputs/apk/debug`
- `./gradlew :androidOptimised` output in `./komelia-app/androidApp/build/outputs/apk/optimised` (release optimisations, signed so it can be installed directly)
- `./gradlew :androidRelease` output in `./komelia-app/androidApp/build/outputs/apk/release`

`androidRelease` output is unsigned and has to be signed before it can be installed.

### Signing with your own key
By default `androidOptimised` is signed with the debug key, which is different on every machine. Android only installs an update if it's signed with the same key as the installed app, so create your own key if you plan to keep using the build:

```bash
keytool -genkeypair -keystore ~/.android/komelia.jks -alias komelia -keyalg RSA -keysize 4096 -validity 36500 -dname "CN=Komelia"
```

Then add it to `~/.gradle/gradle.properties` (not to the `gradle.properties` in this repository). `storeFile` has to be a full path:

```properties
komelia.signing.storeFile=/Users/<you>/.android/komelia.jks
komelia.signing.storePassword=<password>
komelia.signing.keyAlias=komelia
```

Back up the key file and its password. Without them you can't update the installed app, only uninstall it and start again.

### Building on macOS
Install Android Studio (open it once to download the SDK), Node.js and either Docker Desktop or Colima. Then set these in the terminal used for the build:

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
export ANDROID_HOME="$HOME/Library/Android/sdk"
```

The build image contains x86_64 tools, so on Apple Silicon add `--platform linux/amd64` to both docker commands:

```bash
docker build --platform linux/amd64 -t komelia-build-android . -f ./cmake/android.Dockerfile
docker run --rm --platform linux/amd64 -v "$PWD":/build komelia-build-android aarch64
```

Default Colima resources are too low for the native build. On Apple Silicon start it with Rosetta and more memory. For a Mac with 16 GB or more:

```bash
colima start --vm-type vz --vz-rosetta --mount-type virtiofs --cpu 6 --memory 10 --disk 80
```

For a Mac with 8 GB:

```bash
colima start --vm-type vz --vz-rosetta --mount-type virtiofs --cpu 2 --memory 6 --disk 80
```

Colima exits with `error starting vm` if `--memory` is more than the Mac allows. The build runs one compile job per CPU, so if it is killed for running out of memory, lower `--cpu`. Run `colima stop` before the Gradle build to free the memory.

If `docker run` fails with permission errors, add `--user "$(id -u):$(id -g)" -e HOME=/tmp` before the `-v` option.

## Komf Wasm WebUI
run `./gradlew :komfWebUI` output will be in `./build/komf-webui`

## Komf Wasm Extension
for chrome `./gradlew :komfExtensionChrome` \
for firefox `./gradlew :komfExtensionFirefox` \
output archive will be in `./komelia-komf-extension/app/build/distributions`