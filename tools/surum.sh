#!/usr/bin/env bash
# Sürüm adını ve kodunu app/build.gradle.kts dosyasından okur. $1: kaynak klasörü (boşsa bulunulan klasör)
set -euo pipefail
f="${1:-.}/app/build.gradle.kts"
name=$(grep -oP 'versionName = "\K[0-9]+\.[0-9]+\.[0-9]+(?=")' "$f")
code=$(grep -oP 'versionCode = .*\?: \K[0-9]+' "$f")
[[ -n "$name" && "$code" =~ ^[0-9]+$ ]]
echo "VERSION_NAME=$name"
echo "VERSION_CODE=$code"
