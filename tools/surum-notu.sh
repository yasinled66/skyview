#!/usr/bin/env bash
# CHANGELOG.md içindeki "# <sürüm>" bölümünü yazar; bölüm yoksa ya da boşsa durur. $1: sürüm, $2: kaynak klasörü
set -euo pipefail
not=$(awk -v v="$1" '/^# /{ic = ($2 == v); next} ic' "${2:-.}/CHANGELOG.md" | tr -d '\r' | sed 's/^- /• /' | sed '/./,$!d')
if [ -z "$not" ]; then
  echo "::error::CHANGELOG.md içinde '# $1' bölümü yok ya da boş. Sürüm notu buradan alınır." >&2
  exit 1
fi
# 0.9.57 ve öncesinde güncelleme kartı kaymaz: uzun not "İndir ve güncelle" düğmesini ekrandan iter
if [ "$(printf '%s' "$not" | LC_ALL=C.UTF-8 wc -m)" -gt 750 ]; then
  echo "::error::'# $1' sürüm notu 750 karakterden uzun. Kısaltın, yoksa eski sürümlerde güncelleme düğmesi görünmez." >&2
  exit 1
fi
printf '%s\n' "$not"
