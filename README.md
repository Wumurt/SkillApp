# SkillApp

SkillApp is a native time-tracking application for Android that focuses on simplicity that doesn't collect any of your personal data.

## Features

* Track skills offline and optionally sync through your Google account
* Organize related skills into groups
* Various measurement units: Hours, Kilometers, Times, Pages, Reps, Steps, Calories
* Set your goals and achieve them
* See daily activity by month, over the last 365 days, or in the current calendar year
* Assign skill colors and see each skill's contribution in stacked statistics bars
* Local backup into a folder of your choosing
* Optional Google Drive sync across devices, with version history
* Stay productive at any time of day with the Dark mode

## Install alongside the original

This fork installs as `io.github.wumurt.skillapp`. Android keeps its data separate from the original SkillApp, which uses `com.theskillapp.skillapp`. [Fork releases](https://github.com/Wumurt/SkillApp/releases)

To transfer your data, open **Settings > Backup & Restore** in the original app and save a backup in a shared folder such as **Documents**. Install the fork alongside the original, open **Settings > Backup & Restore**, select the same folder and tap **Restore**. Check your skills and history in the fork before removing the original.

## Build

To build the project, do the following:

1. Clone the repository
1. Enter the directory the repository was cloned to.
1. If the `$ANDROID_HOME` variable is not defined, you have 2 options:
    * Define `$ANDROID_HOME`, .e.g. by adding `export ANDROID_HOME=/path/to/Android/Sdk/` to your `~/.profile`
    * Create the `local.properties` file inside the project root with the following contents:
      
        ```
        sdk.dir=/path/to/Android/Sdk
        ```
1. Select JDK 17 for Gradle. Set `JAVA_HOME` in your shell or select JDK 17 as the Gradle JDK in Android Studio.
1. Run `./gradlew assembleDebug` on Linux or macOS, or `gradlew.bat assembleDebug` on Windows. The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

### Release signing

The fork's release keystore is `~/keystores/skillapp-wumurt-release.jks` by default, with alias `skillapp`. Set `SKILLAPP_KEYSTORE` for a different path. Supply `SKILLAPP_STORE_PASSWORD` and `SKILLAPP_KEY_PASSWORD` as environment variables. Keep the keystore and its credentials in private storage so future APKs can update the installed fork.

On the machine that provisioned the release key, load the private signing environment and build with JDK 17.

```bash
source "$HOME/keystores/skillapp-wumurt-release.env"
./gradlew assembleRelease
```

The signed APK is written to `app/build/outputs/apk/release/app-release.apk`.

## Google Drive sync

Open **Settings > Google Drive sync**, connect your Google account and approve access. Use the same account on each device. SkillApp syncs when you open the app, after edits while the app is open, and when you tap **Sync now**. Overlapping changes can be resolved in **Version history**.

To enable Google sign-in for your build, enable the Google Drive API in your Google Cloud project, configure the OAuth consent screen with the `https://www.googleapis.com/auth/drive.appdata` scope, and register an Android OAuth client for `io.github.wumurt.skillapp` and the SHA-1 fingerprint of your signing certificate. Register each signing key you use for sync in the same project. Add your Google account as a test user if the OAuth app is in testing. [Android OAuth credentials](https://developers.google.com/workspace/guides/create-credentials#android)

The fork's release certificate has SHA-1 `81:02:4D:09:72:76:64:63:4D:54:A4:89:64:B3:6B:62:3F:C2:53:4C`. Run `./gradlew :app:signingReport` to find the SHA-1 for debug or other signing configurations.

Drive sync stores skills, groups, history and statistics in SkillApp's private app folder on your Google Drive. Active timers and preferences stay on the device. [Drive app data](https://developers.google.com/workspace/drive/api/guides/appdata)

## Updates

SkillApp checks the latest public stable release while the app is open. Automatic checks run at most once every 12 hours. Tap **Settings > About > Version** to check immediately, including after postponing a reminder. Use **Download** when an update is offered, then confirm the installation in Android. On Android 8 or later, the first update can require allowing installations from SkillApp.

Release tags use the format `vMAJOR.MINOR.PATCH`, for example `v4.6.0`. Attach the signed universal APK to the release as `skillapp-4.6.0.apk` or `app-release.apk`. SkillApp checks the GitHub asset SHA-256 digest or the matching entry in `SHA256SUMS.txt`, then verifies the package name, signing certificate and version before opening the Android installer.

## Activity calendar

Open **Productivity > Activity calendar** and choose a skill and a period. **Last 365 days** includes today. **This year** runs from January 1 through today. Scroll across weeks in the year views and tap any day to see its total and entries. Use **Intensity** to set the three thresholds that divide nonempty days into four shades for that skill. Enter minutes for time skills and meters for distance skills. Custom thresholds are included in backups and Google Drive sync.

Choose **All skills** to see color bands for the skills you practiced each day. The detail below the calendar shows each skill and its own units. To add a color, open the skill color picker and use **Custom color**. Colors added to the palette are available for other skills on the device.

Use **Settings > Date format** and **Time format** to change how dates and clock times are displayed. The default is ISO with dates like `2026-12-14` and 24-hour time like `19:45`.

Use **Settings > Skill card appearance** to choose how skill colors appear on the main screen. **Highlight** adds a subtle tint and a colored edge, **Fill** tints the whole card more strongly, and **Original** uses the original card appearance.

## Privacy

SkillApp stores your activity on your device. If you connect Google Drive, it sends your skills, groups, history and statistics to the app's private folder in your Google account. SkillApp contacts GitHub to check for releases and to download updates you select. Update requests send no activity data.

## Acknowledgments

Thanks to Max Poliakov for creating the original SkillApp and publishing its source. [Original SkillApp](https://github.com/Jaimies/SkillApp) · [F-Droid](https://f-droid.org/en/packages/com.theskillapp.skillapp/)
