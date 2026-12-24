#!/usr/bin/env bash
set -x
adb shell id
adb shell getprop ro.build.version.sdk
adb shell dumpsys package com.android.shell | grep -E 'SET_TIME|WRITE_SECURE'
adb shell settings get global auto_time
adb shell date
adb shell cmd alarm help
adb shell 'cmd alarm set-time 1655000000000; echo "rc=$?"'
adb shell date
adb shell "cmd alarm set-time $(($(date +%s)*1000)); echo rc=\$?"
adb shell date; date
sleep 20; adb shell date
adb shell 'date 010100002022; echo "rc=$?"'
