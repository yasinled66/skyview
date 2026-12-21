#!/usr/bin/env bash
set -euo pipefail
cd out
sha256sum -c SHA256SUMS.txt
[[ $(adb shell getprop ro.build.version.sdk | tr -d '\r') == "$API" ]]
pkg=com.arabaos.launcher
curl -fsSL --retry 2 'https://github.com/yasinled66/skyview/releases/download/v0.9.33/SkyView-0.9.33-a9.apk' -o ../v33.apk
echo '3754651b84a78c6fc492a1f800b3f56c749a0efaab5b518acbc3c70c1d59196e  ../v33.apk' | sha256sum -c -
adb install -g ../v33.apk
adb install -r -g "$APK"
adb shell dumpsys package "$pkg" > package.txt
grep -F 'versionCode=44 ' package.txt
adb logcat -c
adb shell am start -W -n "$pkg/.MainActivity" | tee launch.txt
grep -q 'Status: ok' launch.txt
sleep 12
adb shell pidof "$pkg"
adb shell dumpsys activity activities > activities.txt
grep -E '(mResumedActivity|topResumedActivity|ResumedActivity).*com.arabaos.launcher/.*MainActivity' activities.txt
if adb logcat -b crash -d | grep -F "Process: $pkg,"; then exit 1; fi
