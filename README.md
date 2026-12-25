<p align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" alt="SkillApp icon" width="96">
</p>

<h1 align="center">SkillApp</h1>

<p align="center">Track the time you spend practising skills and see how your habits change.</p>

<p align="center">
  <a href="https://github.com/Wumurt/SkillApp/releases/latest">Download for Android</a> ·
  <a href="#features">Explore the app</a> ·
  <a href="#build">Build from source</a>
</p>

## Features

The screenshots show SkillApp 4.8.0 with a year of synthetic activity covering English practice several times a week, daily reading, and occasional sketching.

| Skills and timers | Colour-coded statistics |
| :---: | :---: |
| <a href="docs/screenshots/skills.webp"><img src="docs/screenshots/skills.webp" alt="The Skills screen with differently coloured cards for English, Reading, and Sketching" width="280"></a> | <a href="docs/screenshots/statistics.webp"><img src="docs/screenshots/statistics.webp" alt="Daily stacked bars and an all-time breakdown with a different colour for each skill" width="280"></a> |
| Set a goal, start a timer, or log activity manually. Choose a colour for each skill and select **Highlight**, **Fill**, or **Standard** for the cards. | Compare daily totals in the stacked chart and see how much each skill contributed. |

| Monthly activity | Last 365 days |
| :---: | :---: |
| <a href="docs/screenshots/calendar-month.webp"><img src="docs/screenshots/calendar-month.webp" alt="Monthly activity calendar with coloured strips for multiple skills and a breakdown of the selected day" width="280"></a> | <a href="docs/screenshots/calendar-year.webp"><img src="docs/screenshots/calendar-year.webp" alt="A dark-theme activity heatmap showing weeks of practice in the last 365 days" width="280"></a> |
| Choose **All skills** to show several skills in one day. Tap a date for the individual totals and entries. | Scroll across weeks or switch to **This year** for activity since January 1. Set three thresholds per skill to divide active days into four shades. |

- **Flexible tracking.** Track hours, distance, repetitions, pages, steps, weight, calories, or simple counts. Group related skills and choose colours from the palette or enter your own.
- **Backups and sync.** Keep a local backup in a folder you choose, or sync across devices through Google Drive with version history.
- **Display options.** Choose light or dark mode and set the date and clock formats independently. The defaults match the original SkillApp: history uses relative dates such as **Today** and **Yesterday**, displayed times use a 24-hour clock, and the time picker follows Android. Numeric and device-based formats are also available.

## Install and transfer data

Download the signed APK from the [latest GitHub release](https://github.com/Wumurt/SkillApp/releases/latest). This fork installs as `io.github.wumurt.skillapp` and can run alongside the original SkillApp, which uses `com.theskillapp.skillapp`.

To transfer your data, open **Settings > Backup & Restore** in the original app and save a backup in a shared folder such as **Documents**. In the fork, select the same folder in **Settings > Backup & Restore**, tap **Restore**, and check your skills and history.

### In-app updates

SkillApp checks for stable releases while the app is open, at most once every 12 hours. Tap **Settings > About > Version** to check immediately, including after postponing a reminder. When an update is offered, tap **Download** and confirm the installation in Android. On Android 8 or later, the first update can require allowing installations from SkillApp.

## Google Drive sync

Open **Settings > Google Drive sync**, connect your Google account, and approve access. Use the same account on each device. SkillApp checks Drive when you open the app and queues edits for background sync, even if you leave the app right after saving. If you are offline, Android waits for a connection. Background restrictions can delay the upload. Tap **Sync now** to check immediately or use **Version history** to resolve overlapping changes.

## Build

Use JDK 17 for Gradle. Set `ANDROID_HOME` to your Android SDK directory, or set `sdk.dir` in the project's `local.properties`.

```bash
git clone https://github.com/Wumurt/SkillApp.git
cd SkillApp
./gradlew assembleDebug
```

On Windows, run `gradlew.bat assembleDebug`. The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

### Release signing

Set `SKILLAPP_KEYSTORE` to the release keystore path if it differs from `~/keystores/skillapp-wumurt-release.jks`. Supply `SKILLAPP_STORE_PASSWORD` and `SKILLAPP_KEY_PASSWORD` in the environment. The default key alias is `skillapp`.

On the release machine, load the private signing environment and build with JDK 17.

```bash
source "$HOME/keystores/skillapp-wumurt-release.env"
./gradlew assembleRelease
```

The signed APK is written to `app/build/outputs/apk/release/app-release.apk`. Use release tags in the form `vMAJOR.MINOR.PATCH` and attach the universal APK as `skillapp-<version>.apk` or `app-release.apk`. The in-app updater verifies the GitHub asset SHA-256 digest or the matching entry in `SHA256SUMS.txt`, along with the package name, signing certificate, and version.

### Enable Drive sync for a local build

Enable the Google Drive API in your Google Cloud project, configure the OAuth consent screen with the `https://www.googleapis.com/auth/drive.appdata` scope, and register an Android OAuth client for `io.github.wumurt.skillapp` and the SHA-1 fingerprint of your signing certificate. Register each signing key you use for sync. Add your Google account as a test user if the consent screen is in testing. [Android OAuth credentials](https://developers.google.com/workspace/guides/create-credentials#android)

The fork's release certificate has SHA-1 `81:02:4D:09:72:76:64:63:4D:54:A4:89:64:B3:6B:62:3F:C2:53:4C`. Run `./gradlew :app:signingReport` to find the fingerprint for debug or other signing configurations.

## Privacy

SkillApp stores your activity on your device. If enabled, Drive sync stores skills, groups, history, and statistics in SkillApp's private app folder in your Google account. Active timers and preferences stay on your device. SkillApp contacts GitHub to check for and download updates, with no activity data in those requests. [Drive app data](https://developers.google.com/workspace/drive/api/guides/appdata)

## Acknowledgments

Thanks to Max Poliakov for creating the original SkillApp and publishing its source. [Original SkillApp](https://github.com/Jaimies/SkillApp) · [F-Droid](https://f-droid.org/en/packages/com.theskillapp.skillapp/)
