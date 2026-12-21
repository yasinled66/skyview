#!/usr/bin/env bash
set -euo pipefail
bt=$(find "${ANDROID_HOME:?}/build-tools" -mindepth 1 -maxdepth 1 -type d | sort -Vr | while read -r d; do
  if [[ -x $d/aapt && -x $d/apksigner ]]; then echo "$d"; fi
done | sed -n '1p')
test -n "$bt"
echo "Build tools $bt"
cd out
for f in *.apk; do
  case "$f" in
    SkyView-0.9.32-et5-a9.apk) sdk=28 ;;
    SkyView-0.9.32-et5.apk) sdk=35 ;;
    *) exit 1 ;;
  esac
  version=${f#SkyView-}
  echo "aapt: $f"
  "$bt/aapt" dump badging "$f" > ../badging.txt
  grep -E '^(package:|targetSdkVersion:)' ../badging.txt
  grep '^package:' ../badging.txt | grep -F "package: name='$EXPECTED_PACKAGE' versionCode='42' versionName='${version%.apk}'"
  grep -Fx "targetSdkVersion:'$sdk'" ../badging.txt
  echo "apksigner: $f"
  "$bt/apksigner" verify --verbose --print-certs "$f" | tee ../cert.txt
  grep -Fx 'Number of signers: 1' ../cert.txt
  cert=$(sed -nE 's/^(Signer #[0-9]+|V[0-9.]+ Signer:) certificate SHA-256 digest:[[:space:]]*//p' ../cert.txt | tr -d ':\r' | tr A-F a-f | sort -u)
  [[ "$cert" == "$EXPECTED_CERT_SHA256" ]] || { echo '::error::Sertifika uyuşmuyor'; exit 1; }
done
sha256sum *.apk > SHA256SUMS.txt
sha256sum -c SHA256SUMS.txt
