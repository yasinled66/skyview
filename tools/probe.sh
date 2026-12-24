#!/usr/bin/env bash
set -x
shot(){ adb exec-out screencap -p > "$1.png"; }
adb install -g emu/SkyView-0.9.41-a9.apk
adb shell wm size 1920x1080; adb shell wm density 200
adb shell settings put system accelerometer_rotation 0
adb shell dumpsys webviewupdate | head -20
adb shell cmd webviewupdate 2>/dev/null
adb root; sleep 4; adb wait-for-device
adb logcat -c
adb shell am start -n com.arabaos.launcher/.ui.WebPlayerActivity
sleep 30; shot web1; sleep 20; shot web2
adb logcat -d | grep -iE "chromium|CONSOLE" | cut -c1-260 | tail -25
adb unroot; sleep 4; adb wait-for-device
# freeform as the plain shell user
adb shell id -u
adb shell settings get global enable_freeform_support
adb shell am start -n com.arabaos.launcher/.MainActivity; sleep 22
adb shell am start -n com.android.settings/.Settings --windowingMode 5; sleep 4
shot free0; adb shell am stack list | tr -d '\r' | grep -E "Stack id|windowingMode|WindowingMode|taskId" | cut -c1-400
adb shell settings put global enable_freeform_support 1
adb shell settings put global force_resizable_activities 1
adb reboot; adb wait-for-device; while [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" != 1 ]; do sleep 2; done; sleep 12
adb shell wm size; adb shell input keyevent 82
adb shell am start -n com.arabaos.launcher/.MainActivity; sleep 24
adb shell am start -n com.android.settings/.Settings --windowingMode 5; sleep 4
T=$(adb shell am stack list | tr -d '\r' | grep com.android.settings/ | sed -nE 's/.*taskId=([0-9]+):.*/\1/p' | head -1)
adb shell am task resize $T 500 200 1700 850; sleep 3; shot free1
adb shell input tap 60 500; sleep 3; shot free2
adb shell am stack list | tr -d '\r' | grep -E "Stack id|WindowingMode|taskId" | sed -E 's/.*(mWindowingMode=[a-z-]+).*/\1/' | cut -c1-300
