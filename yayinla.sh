#!/usr/bin/env bash
# SkyAyça (SkyView) sürümünü GitHub'a yükler. Kullanım: bash yayinla.sh "Bu sürümde neler var"
# Varsa SkyView-<sürüm>-a9.apk (Android 9, targetSdk 28) da yüklenir.
# Araçtaki uygulama skyview.json'daki versionCode'a bakar, SHA-256 ve imzayı doğrulayıp kurar.
set -e
cd "$(dirname "$0")"
NOTES="${1:-Yeni sürüm}"
GH="/c/Program Files/GitHub CLI/gh.exe"
REPO=yasinled66/skyview
CODE=$(grep -oP "versionCode = .*\?: \K[0-9]+" app/build.gradle.kts)
NAME=$(grep -oP 'versionName = "\K[^"]+' app/build.gradle.kts)
APK="SkyView-$NAME.apk"; A9="SkyView-$NAME-a9.apk"
cp app/build/outputs/apk/release/app-release.apk "$APK"
SHA=$(sha256sum "$APK" | cut -d' ' -f1)
URL="https://github.com/$REPO/releases/download/v$NAME/$APK"
FILES=("$APK" skyview.json)
EXTRA=""
if [ -f "$A9" ]; then
  EXTRA=$(printf ', "apk_a9": "https://github.com/%s/releases/download/v%s/%s", "sha256_a9": "%s"' "$REPO" "$NAME" "$A9" "$(sha256sum "$A9" | cut -d' ' -f1)")
  FILES+=("$A9")
fi
printf '{"versionCode": %s, "versionName": "%s", "apk": "%s", "sha256": "%s"%s, "notes": "%s"}\n' \
  "$CODE" "$NAME" "$URL" "$SHA" "$EXTRA" "$NOTES" > skyview.json
"$GH" release create "v$NAME" "${FILES[@]}" --repo "$REPO" --title "SkyView $NAME" --notes "$NOTES" --latest
rm skyview.json
echo "Yayınlandı: https://github.com/$REPO/releases/tag/v$NAME"
