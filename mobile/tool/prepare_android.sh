#!/usr/bin/env bash
# Creates the Android project files (if missing) and allows the app to use the internet.
# Run from the mobile/ folder: bash tool/prepare_android.sh
set -euo pipefail

if [ ! -d android ]; then
  flutter create --platforms=android --org com.rajpolymath --project-name dreamex .
fi

manifest=android/app/src/main/AndroidManifest.xml
if ! grep -q 'android.permission.INTERNET' "$manifest"; then
  sed -i '0,/<application/s//<uses-permission android:name="android.permission.INTERNET"\/>\n    <application android:usesCleartextTraffic="true"/' "$manifest"
fi
sed -i 's/android:label="dreamex"/android:label="Dreamex"/' "$manifest"

# Android's release lint check crashes on some plugin sources; it is not needed to build the APK.
if [ -f android/app/build.gradle.kts ]; then
  grep -q 'checkReleaseBuilds' android/app/build.gradle.kts || \
    printf '\nandroid {\n    lint {\n        checkReleaseBuilds = false\n        abortOnError = false\n    }\n}\n' >> android/app/build.gradle.kts
elif [ -f android/app/build.gradle ]; then
  grep -q 'checkReleaseBuilds' android/app/build.gradle || \
    printf '\nandroid {\n    lint {\n        checkReleaseBuilds false\n        abortOnError false\n    }\n}\n' >> android/app/build.gradle
fi
