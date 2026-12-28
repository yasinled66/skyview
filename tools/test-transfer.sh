#!/usr/bin/env bash
set -euo pipefail
# Önce özellik kapalıyken: SkyView yine denemeli, reddedilince nedenini söylemeli
adb install -g app/build/outputs/apk/debug/app-debug.apk
adb install app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -e class com.arabaos.launcher.embed.EmbedDeviceTest#saysWhyWhenTheCarRefuses com.arabaos.launcher.test/androidx.test.runner.AndroidJUnitRunner | tee refused.txt
adb logcat -d -s SKYA_MUSIC SKYA_EMBED | cut -c1-600
grep -F 'OK (1 test)' refused.txt
# Araçlardaki "ikinci ekranda uygulama" özelliği bu emülatörde kapalıdır; testte açılır.
adb root; sleep 4; adb wait-for-device
adb shell 'cp -r /system/etc/permissions /data/local/perm; echo "<permissions><feature name=\"android.software.activities_on_secondary_displays\" /></permissions>" > /data/local/perm/sec.xml; chmod 755 /data/local/perm; chmod 644 /data/local/perm/*.xml; chcon -R u:object_r:system_file:s0 /data/local/perm; mount -o bind /data/local/perm /system/etc/permissions; setprop sys.boot_completed 0; stop; sleep 3; start'
while [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" != 1 ]; do sleep 2; done; sleep 15
adb unroot; sleep 4; adb wait-for-device
adb shell wm size 1080x1920
adb shell wm density 160
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 1
# Chrome'un ilk açılış sayfaları sorulmasın (yalnızca bu test emülatöründe)
adb shell 'echo "chrome --disable-fre --no-first-run --no-default-browser-check" > /data/local/tmp/chrome-command-line; chmod 644 /data/local/tmp/chrome-command-line; am set-debug-app --persistent com.android.chrome'
adb logcat -G 8M; adb logcat -c
adb shell am instrument -w com.arabaos.launcher.test/androidx.test.runner.AndroidJUnitRunner | tee result.txt
# Art arda: ara sıra çıkan çökmeleri yakalamak için
for i in 1 2 3 4; do
  adb shell am instrument -w -e class com.arabaos.launcher.embed.EmbedDeviceTest,com.arabaos.launcher.ui.MusicPaneTest com.arabaos.launcher.test/androidx.test.runner.AndroidJUnitRunner | tee "again$i.txt"
done
adb logcat -d -s SKYA_MUSIC SKYA_EMBED AndroidRuntime:E InputDispatcher InputManager | cut -c1-400
adb logcat -b crash -d | cut -c1-220 | sed "s/^/CRASH /" | head -90 || true
adb logcat -d | grep -E "am_crash|Force stopping com.arabaos|Killing .*arabaos|has died" | cut -c1-250 | sed "s/^/CRASH /" | tail -12
mkdir -p shots
for n in m0 m1 m2 m3 m4 e1 e2 e3 e4 b1 b2 b3 bad1 bad2 bad3 bad4; do adb pull "/sdcard/Android/data/com.arabaos.launcher/files/$n.png" shots/ || true; done
grep -F 'OK (15 tests)' result.txt
for i in 1 2 3 4; do grep -F 'OK (4 tests)' "again$i.txt"; done
