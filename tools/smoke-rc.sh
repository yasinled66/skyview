#!/usr/bin/env bash
set -euo pipefail
cd out
sha256sum -c SHA256SUMS.txt
[[ $(adb shell getprop ro.build.version.sdk | tr -d '\r') == "$API" ]]
pkg=com.arabaos.launcher
curl -fsSL --retry 2 'https://github.com/yasinled66/skyview/releases/download/v0.9.34/SkyView-0.9.34-a9.apk' -o ../v34.apk
echo '767579da05b1467258963019fe848adf2216ae9b89f2af584f3a18bf17c2b26d  ../v34.apk' | sha256sum -c -
adb install -g ../v34.apk
adb install -r -g "$APK"
adb shell dumpsys package "$pkg" > package.txt
grep -F 'versionCode=45 ' package.txt
adb logcat -c
adb shell am start -W -n "$pkg/.MainActivity" | tee launch.txt
grep -q 'Status: ok' launch.txt
sleep 12
adb shell pidof "$pkg"
adb shell dumpsys activity activities > activities.txt
grep -E '(mResumedActivity|topResumedActivity|ResumedActivity).*com.arabaos.launcher/.*MainActivity' activities.txt
if adb logcat -b crash -d | grep -F "Process: $pkg,"; then exit 1; fi
