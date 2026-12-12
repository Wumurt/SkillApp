# SkillApp

SkillApp is a native time-tracking application for Android that focuses on simplicity that doesn't collect any of your personal data.

## Features

* Track skills offline and optionally sync through your Google account
* Organize related skills into groups
* Various measurement units: Hours, Kilometers, Times, Pages, Reps, Steps, Calories
* Set your goals and achieve them
* See your productivity at a glance with statistics
* Local backup into a folder of your choosing
* Optional Google Drive sync across devices, with version history
* Stay productive at any time of day with the Dark mode

## Download

* The app is available for download on [F-Droid](https://f-droid.org/en/packages/com.theskillapp.skillapp/).
* You can also download get the latest version under [releases](https://github.com/Jaimies/SkillApp/releases).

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
1. If you want to perform a release build, add appropriate signing information to `buildSrc/src/main/kotlin/Signing.kt`.
1. Run `./gradlew assembleDebug` (for Linux and MacOS) or `gradle assembleDebug` (for Windows). That will produce a debug APK.

## Google Drive sync

Open **Settings > Google Drive sync**, connect your Google account and approve access. Use the same account on each device. SkillApp syncs when you open the app, after edits while the app is open, and when you tap **Sync now**. Overlapping changes can be resolved in **Version history**.

To enable Google sign-in for your build, enable the Google Drive API in your Google Cloud project, configure the OAuth consent screen with the `https://www.googleapis.com/auth/drive.appdata` scope, and register an Android OAuth client for `com.theskillapp.skillapp` and the SHA-1 fingerprint of your signing certificate. Register each signing key you use for sync in the same project. Add your Google account as a test user if the OAuth app is in testing. [Android OAuth credentials](https://developers.google.com/workspace/guides/create-credentials#android)

Run `./gradlew :app:signingReport` to find the SHA-1 for each signing configuration.

Drive sync stores skills, groups, history and statistics in SkillApp's private app folder on your Google Drive. Active timers and preferences stay on the device. [Drive app data](https://developers.google.com/workspace/drive/api/guides/appdata)


