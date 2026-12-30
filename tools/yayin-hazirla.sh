#!/usr/bin/env bash
# Test edilen APK'dan yayın dosyalarını hazırlar; hiçbir şey yayınlamaz.
# $1: APK ve SHA256SUMS.txt klasörü, $2: birim test sonuçları, $3: kaynak klasörü, $4: çıktı klasörü
# Gerekli değişkenler: VERSION_NAME VERSION_CODE SOURCE RUN_ID GH_REPO EXPECTED_CERT_SHA256 EXPECTED_PACKAGE
set -euo pipefail
girdi=$1 testler=$2 kaynak=$3 cikti=$4
tools=$(cd "$(dirname "$0")" && pwd)
apk="SkyView-$VERSION_NAME-a9.apk"
baslik="SkyView $VERSION_NAME • Android 9"

# Derlemede yazılan özetle aynı mı, sonra paket adı, sürüm ve imza
[ "$(cd "$girdi" && ls *.apk)" = "$apk" ]
(cd "$girdi" && sha256sum -c SHA256SUMS.txt)
sha=$(awk -v f="$apk" '$2==f{print $1}' "$girdi/SHA256SUMS.txt")
[[ "$sha" =~ ^[0-9a-f]{64}$ ]]
bash "$tools/verify-rc.sh" "$girdi"
[ "$(sha256sum "$girdi/$apk" | cut -d' ' -f1)" = "$sha" ]

adet=$( (grep -rhoE '<testcase ' "$testler" || true) | wc -l)
[ "$adet" -gt 0 ] || { echo "::error::Birim test sonucu bulunamadı"; exit 1; }
if grep -rqE '<(failure|error)[ >]' "$testler"; then echo "::error::Birim testlerinde hata var"; exit 1; fi

mkdir -p "$cikti"
cp "$girdi/$apk" "$cikti/"
echo "$sha  $apk" > "$cikti/SHA256SUMS.txt"
{
  echo "$baslik"; echo
  bash "$tools/surum-notu.sh" "$VERSION_NAME" "$kaynak"
  echo; echo "Araç park hâlindeyken güncelleyin."
} > "$cikti/notes.md"
url="https://github.com/$GH_REPO/releases/download/v$VERSION_NAME/$apk"
jq -cn --argjson kod "$VERSION_CODE" --arg ad "$VERSION_NAME" --arg url "$url" --arg sha "$sha" --rawfile not "$cikti/notes.md" \
  '{versionCode:$kod, versionName:$ad, apk:$url, sha256:$sha, apk_a9:$url, sha256_a9:$sha, notes:($not|rtrimstr("\n"))}' > "$cikti/skyview.json"
cat > "$cikti/TEST_REPORT.md" <<R
# $baslik

[Derleme ve test kayıtları](https://github.com/$GH_REPO/actions/runs/$RUN_ID) · Kaynak: $SOURCE

- APK: $apk, kod $VERSION_CODE, SHA-256 $sha
- Paket: $EXPECTED_PACKAGE
- Sertifika: $EXPECTED_CERT_SHA256 (önceki sürümlerle aynı)
- Geçen: $adet birim testi, imzalı sürümün Android 9 emülatöründe açılışı, 16 cihaz testi (tek sayfalık PDF oluşturma ve okuma dahil), Firefox ve Opera paket denetimi.
- Emülatörde açılan APK aynı kaynak ve imzayla, emülatör işlemcisi (x86_64) eklenerek ayrıca derlenir.
- Bu iş gerçek araçta deneme yapmaz.
R
echo "Hazır: $cikti"; cat "$cikti/SHA256SUMS.txt"
