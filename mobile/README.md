# Dreamex mobile app (Flutter)

Screens so far: log in, sign up, home (shows the logged-in user).

## Get the app on your phone
GitHub builds an APK on every change: open the repo's **Actions** tab, choose the latest **Mobile CI** run,
and download **dreamex-apk** under Artifacts. Unzip it and install `app-release.apk`.

## Run on a computer
```bash
cd mobile
bash tool/prepare_android.sh   # first time only: creates the android/ folder
flutter run --dart-define=API_BASE_URL=http://10.0.2.2:8080
```
The server address can also be changed in the app with the gear icon on the login screen.
