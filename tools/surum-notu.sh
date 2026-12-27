#!/usr/bin/env bash
# CHANGELOG.md içindeki "# <sürüm>" bölümünü yazar; bölüm yoksa ya da boşsa durur. $1: sürüm, $2: kaynak klasörü
set -euo pipefail
not=$(awk -v v="$1" '/^# /{ic = ($2 == v); next} ic' "${2:-.}/CHANGELOG.md" | tr -d '\r' | sed 's/^- /• /' | sed '/./,$!d')
if [ -z "$not" ]; then
  echo "::error::CHANGELOG.md içinde '# $1' bölümü yok ya da boş. Sürüm notu buradan alınır." >&2
  exit 1
fi
printf '%s\n' "$not"
