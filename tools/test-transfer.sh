#!/usr/bin/env bash
set -euo pipefail
adb install -g app/build/outputs/apk/debug/app-debug.apk
adb install app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w com.arabaos.launcher.test/androidx.test.runner.AndroidJUnitRunner | tee result.txt
grep -F 'OK (7 tests)' result.txt
