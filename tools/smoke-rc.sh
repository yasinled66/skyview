#!/usr/bin/env bash
set -euo pipefail
cd out
sha256sum -c SHA256SUMS.txt
[[ $(adb shell getprop ro.build.version.sdk | tr -d '\r') == "$API" ]]
pkg=com.arabaos.launcher
curl -fsSL --retry 2 'https://github.com/yasinled66/skyview/releases/download/v0.9.35/SkyView-0.9.35-a9.apk' -o ../v35.apk
echo '65ab5c1017ad00d23dcc108b32eb9f73305276f525d059f3a4bda5d03ca3fdaa  ../v35.apk' | sha256sum -c -
adb install -g ../v35.apk
adb install -r -g "$APK"
adb shell dumpsys package "$pkg" > package.txt
grep -F 'versionCode=46 ' package.txt
# Synthetic stationary position in Pendik followed by a short move.
adb shell settings put secure location_mode 3
adb emu geo fix 29.2330 40.8800 20 9 0
adb logcat -c
adb shell am start -W -n "$pkg/.MainActivity" | tee launch.txt
grep -q 'Status: ok' launch.txt
for i in 1 2 3; do
  adb emu geo fix 29.2330 40.8800 20 9 0
  sleep 1
done
adb exec-out screencap -p > intro.png
sleep 10
for lon in 29.2331 29.2332 29.2333; do
  adb emu geo fix "$lon" 40.8800 20 9 15
  sleep 1
done
sleep 2
adb exec-out screencap -p > gps.png
adb shell pidof "$pkg"
adb shell dumpsys activity activities > activities.txt
grep -E '(mResumedActivity|topResumedActivity|ResumedActivity).*com.arabaos.launcher/.*MainActivity' activities.txt
if adb logcat -b crash -d | grep -F "Process: $pkg,"; then exit 1; fi
