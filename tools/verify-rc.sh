#!/usr/bin/env bash
# $1 klasöründeki APK'nın paket adını, sürümünü ve imzasını denetler. VERSION_NAME ve VERSION_CODE: tools/surum.sh
set -euo pipefail
: "${VERSION_NAME:?}" "${VERSION_CODE:?}" "${EXPECTED_PACKAGE:?}" "${EXPECTED_CERT_SHA256:?}"
bt=$(find "${ANDROID_HOME:?}/build-tools" -mindepth 1 -maxdepth 1 -type d | sort -Vr | while read -r d; do
  if [[ -x $d/aapt && -x $d/apksigner ]]; then echo "$d"; fi
done | sed -n '1p')
test -n "$bt"
echo "Build tools $bt"
cd "${1:-out}"
for f in *.apk; do
  case "$f" in
    "SkyView-$VERSION_NAME-a9.apk") sdk=28 ;;
    *) echo "::error::Beklenmeyen dosya: $f"; exit 1 ;;
  esac
  version=${f#SkyView-}
  echo "aapt: $f"
  "$bt/aapt" dump badging "$f" > ../badging.txt
  grep -E '^(package:|targetSdkVersion:)' ../badging.txt
  grep '^package:' ../badging.txt | grep -F "package: name='$EXPECTED_PACKAGE' versionCode='$VERSION_CODE' versionName='${version%.apk}'"
  grep -Fx "targetSdkVersion:'$sdk'" ../badging.txt
  echo "apksigner: $f"
  "$bt/apksigner" verify --verbose --print-certs "$f" | tee ../cert.txt
  grep -Fx 'Number of signers: 1' ../cert.txt
  cert=$(sed -nE 's/^(Signer #[0-9]+|V[0-9.]+ Signer:) certificate SHA-256 digest:[[:space:]]*//p' ../cert.txt | tr -d ':\r' | tr A-F a-f | sort -u)
  [[ "$cert" == "$EXPECTED_CERT_SHA256" ]] || { echo '::error::Sertifika uyuşmuyor'; exit 1; }
done
sha256sum *.apk > SHA256SUMS.txt
sha256sum -c SHA256SUMS.txt
