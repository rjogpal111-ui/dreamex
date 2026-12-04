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

# Firebase needs Android 6.0 (API 23) or newer; Android 13+ needs permission to show notifications.
app_gradle=android/app/build.gradle.kts
if [ -f "$app_gradle" ]; then
  sed -i 's/minSdk = flutter.minSdkVersion/minSdk = maxOf(flutter.minSdkVersion, 23)/' "$app_gradle"
fi
if ! grep -q 'android.permission.POST_NOTIFICATIONS' "$manifest"; then
  sed -i 's#<uses-permission android:name="android.permission.INTERNET"/>#<uses-permission android:name="android.permission.INTERNET"/>\n    <uses-permission android:name="android.permission.POST_NOTIFICATIONS"/>#' "$manifest"
fi

# Pop-up notifications switch on when the Firebase file is in the repo (mobile/android-config/google-services.json).
if [ -f android-config/google-services.json ] && [ -f "$app_gradle" ]; then
  cp android-config/google-services.json android/app/google-services.json
  grep -q 'com.google.gms.google-services' android/settings.gradle.kts || \
    sed -i 's#id("dev.flutter.flutter-plugin-loader") version "1.0.0"#id("dev.flutter.flutter-plugin-loader") version "1.0.0"\n    id("com.google.gms.google-services") version "4.4.2" apply false#' android/settings.gradle.kts
  grep -q 'com.google.gms.google-services' "$app_gradle" || \
    sed -i 's#id("dev.flutter.flutter-gradle-plugin")#id("dev.flutter.flutter-gradle-plugin")\n    id("com.google.gms.google-services")#' "$app_gradle"
  echo "Firebase set up for push notifications"
else
  echo "No google-services.json yet: building without push notifications"
fi

# Play Store builds: when android/key.properties exists, sign release builds with the upload key.
if [ -f android/key.properties ] && [ -f "$app_gradle" ] && ! grep -q 'dreamexRelease' "$app_gradle"; then
  cat >> "$app_gradle" <<'KTS'

val dreamexKeyProps = java.util.Properties().apply {
    val f = rootProject.file("key.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
if (!dreamexKeyProps.isEmpty) {
    android {
        signingConfigs {
            create("dreamexRelease") {
                storeFile = file(dreamexKeyProps.getProperty("storeFile"))
                storePassword = dreamexKeyProps.getProperty("storePassword")
                keyAlias = dreamexKeyProps.getProperty("keyAlias")
                keyPassword = dreamexKeyProps.getProperty("keyPassword")
            }
        }
        buildTypes {
            getByName("release") {
                signingConfig = signingConfigs.getByName("dreamexRelease")
            }
        }
    }
}
KTS
  echo "Release signing set up"
fi
