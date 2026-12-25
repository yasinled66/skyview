#!/usr/bin/env bash
# Uygulamadaki tarayıcı (Firefox, Opera) adresinin, boyutunun, özetinin ve yayıncı imzasının doğru olduğunu denetler
set -euo pipefail
src=app/src/main/java/com/arabaos/launcher/update/CompanionApp.kt
bt=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)
check() { # $1: listedeki ad, $2: paket adı
  block=$(sed -n "/^    $1(\"/,/[0-9a-f]\{64\}\")[,;]\r\?$/p" "$src")
  url=$(grep -oE 'https://[^"]+' <<<"$block"); size=$(grep -oE '[0-9]+L' <<<"$block" | tr -d L)
  mapfile -t h < <(grep -oE '"[0-9a-f]{64}"' <<<"$block" | tr -d '"')
  curl -fsSL --retry 3 -o "$1.apk" "$url"
  [[ $(stat -c %s "$1.apk") == "$size" ]]
  echo "${h[0]}  $1.apk" | sha256sum -c
  "$bt/apksigner" verify --print-certs --min-sdk-version 28 "$1.apk" > cert.txt; head -8 cert.txt
  grep -F "${h[1]}" cert.txt
  "$bt/aapt" dump badging "$1.apk" > full.txt; grep -E "^(package|sdkVersion|native-code)" full.txt | tee badging.txt
  grep -F "name='$2'" badging.txt
  min=$(sed -nE "s/^sdkVersion:'([0-9]+)'.*/\1/p" badging.txt); [[ "$min" -le 28 ]]
}
check FIREFOX org.mozilla.firefox
check OPERA com.opera.browser
