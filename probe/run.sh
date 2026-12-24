#!/usr/bin/env bash
set -x
adb install -g emu/SkyView-0.9.42-a9.apk
adb shell wm size 1080x1920; adb shell wm density 160; adb shell settings put system accelerometer_rotation 0; adb shell settings put system user_rotation 1
adb shell dumpsys package com.android.shell | grep -oE 'android.permission.(INTERNAL_SYSTEM_WINDOW|INJECT_EVENTS|ACTIVITY_EMBEDDING|CAPTURE_VIDEO_OUTPUT|CAPTURE_SECURE_VIDEO_OUTPUT|MANAGE_ACTIVITY_STACKS|START_ANY_ACTIVITY|ADD_TRUSTED_DISPLAY): granted=true' | sort -u
adb push probe/probe.jar /data/local/tmp/
adb shell am start -n com.arabaos.launcher/.MainActivity; sleep 20
adb shell "CLASSPATH=/data/local/tmp/probe.jar app_process /system/bin Probe com.android.settings/.Settings"
mkdir -p shots; for n in vd1 vd2 main; do adb pull /data/local/tmp/$n.png shots/; done
