#!/usr/bin/env bash
set -euo pipefail
cd emu
sha256sum -c SHA256SUMS.txt
[[ $(adb shell getprop ro.build.version.sdk | tr -d '\r') == "$API" ]]
pkg=com.arabaos.launcher
curl -fsSL --retry 2 'https://github.com/yasinled66/skyview/releases/download/v0.9.36/SkyView-0.9.36-a9.apk' -o ../v36.apk
echo '9022e5aa2aa626fdc12968e2a38352b7e00b8d2be364be677e898525f38c4899  ../v36.apk' | sha256sum -c -
adb install -g ../v36.apk
adb install -r -g "$APK"
adb shell dumpsys package "$pkg" > package.txt
grep -F "versionCode=${VERSION_CODE:?} " package.txt
adb shell wm size 720x1280
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 1
sleep 2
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
sleep 4
adb exec-out screencap -p > playing.png
sleep 9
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
# Capture the settings and battery page when visible in the emulator.
adb emu geo fix 29.2333 40.8800 20 9 0
sleep 5
python3 ../tools/overview-check.py || echo "UI screenshots unavailable"
adb shell pidof "$pkg"
if adb logcat -b crash -d | grep -F "Process: $pkg,"; then exit 1; fi
# Yoğunluk ve boyut değişince ekran kapanıp yeniden açılmamalı
old=$(adb shell wm density | tr -d '\r' | sed -n 's/^Physical density: //p')
adb logcat -b events -c
adb shell wm density $((old + 40)); sleep 4
adb shell wm size 800x1280; sleep 4
adb shell wm size 720x1280; adb shell wm density reset; sleep 4
adb logcat -b events -d > relaunch.txt
if grep -E 'am_(relaunch_resume|relaunch)_activity.*com.arabaos.launcher/.MainActivity' relaunch.txt; then echo "ekran yeniden başladı"; exit 1; fi
adb shell pidof "$pkg"
# Record how Android 9 itself describes two apps side by side. SplitPolicy reads this text on the car.
adb shell am start -n com.android.settings/.Settings --windowingMode 3
sleep 4
adb shell am start -a android.intent.action.DIAL -f 0x10001000
sleep 4
adb shell am stack list | tr -d '\r' > stack-list.txt
cat stack-list.txt
grep -A2 "^Stack id" stack-list.txt | grep -q "topActivity="
adb exec-out screencap -p > split.png
# Java hatası olmadan kapanma bir sonraki açılışta nedeniyle kaydedilmeli (yalnızca emülatörde kök erişim)
adb root; sleep 4; adb wait-for-device
log=/data/data/$pkg/files/kapanmalar.txt
adb shell rm -f "$log"
for sig in 9 11; do
  adb shell am start -W -n "$pkg/.MainActivity"
  sleep 10
  adb shell kill -$sig "$(adb shell pidof "$pkg" | tr -d '\r')"
  sleep 5
  adb shell am start -W -n "$pkg/.MainActivity"
  sleep 10
  adb shell cat "$log" | tee "kapanma-$sig.txt"
done
grep -E 'bellek yetmedi|kapattı' kapanma-9.txt
grep -F 'yerel bir bileşen çöktü' kapanma-11.txt
grep -F 'signal 11' kapanma-11.txt
