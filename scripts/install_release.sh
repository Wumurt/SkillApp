#!/bin/bash
./gradlew assembleRelease && 
    adb install app/build/outputs/apk/release/app-release.apk &&
    adb shell am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -p io.github.wumurt.skillapp &&
    adb logcat *:E
