#!/usr/bin/env bash
set -euo pipefail
adb install -g app/build/outputs/apk/debug/app-debug.apk
adb install app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell wm size 1080x1920
adb shell wm density 160
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 1
adb logcat -G 8M; adb logcat -c
adb shell am instrument -w com.arabaos.launcher.test/androidx.test.runner.AndroidJUnitRunner | tee result.txt
adb logcat -d -s SKYA_MUSIC AndroidRuntime:E chromium cr_media | cut -c1-400
mkdir -p shots
for n in m0 m1 m2 m3 m4; do adb pull "/sdcard/Android/data/com.arabaos.launcher/files/$n.png" shots/ || true; done
grep -F 'OK (8 tests)' result.txt
