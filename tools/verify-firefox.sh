#!/usr/bin/env bash
# Uygulamadaki Firefox adresinin, boyutunun, özetinin ve yayıncı imzasının doğru olduğunu denetler
set -euo pipefail
src=app/src/main/java/com/arabaos/launcher/update/CompanionApp.kt
block=$(sed -n '/FIREFOX("Firefox"/,/);/p' "$src")
url=$(grep -oE 'https://[^"]+' <<<"$block"); size=$(grep -oE '[0-9]+L' <<<"$block" | tr -d L)
mapfile -t h < <(grep -oE '"[0-9a-f]{64}"' <<<"$block" | tr -d '"')
curl -fsSL -o firefox.apk "$url"
[[ $(stat -c %s firefox.apk) == "$size" ]]
echo "${h[0]}  firefox.apk" | sha256sum -c
bt=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)
"$bt/apksigner" verify --print-certs --min-sdk-version 28 firefox.apk | tee cert.txt | head -8
grep -F "${h[1]}" cert.txt
"$bt/aapt" dump badging firefox.apk | grep -E "^(package|sdkVersion|native-code)" | tee badging.txt
grep -F "name='org.mozilla.firefox'" badging.txt
min=$(sed -nE "s/^sdkVersion:'([0-9]+)'.*/\1/p" badging.txt); [[ "$min" -le 28 ]]
