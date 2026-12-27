#!/usr/bin/env bash
# Bu sürüm yayınlanabilir mi? Hiçbir şeyi değiştirmez. $1: sürüm, $2: sürüm kodu, $3: kaynak commit
# Yalnızca v* sürümlerine bakar; telefon-v* sürümleri dikkate alınmaz.
set -euo pipefail
v=$1 kod=$2 kaynak=$3
dur() { echo "::error::$1"; exit 1; }

surumler=$(gh api --paginate "repos/$GH_REPO/releases?per_page=100" --jq '.[] | select(.draft|not) | select(.prerelease|not) | .tag_name')
if grep -Fxq "v$v" <<<"$surumler"; then dur "v$v zaten yayınlanmış. Yayınlanmış sürümün üstüne yazılmaz."; fi

etiket=$(gh api "repos/$GH_REPO/git/matching-refs/tags/v$v" --jq ".[] | select(.ref==\"refs/tags/v$v\") | .object.sha")
if [ -n "$etiket" ] && [ "$etiket" != "$kaynak" ]; then dur "v$v etiketi başka bir commit'i gösteriyor: $etiket"; fi

son=$(grep -E '^v[0-9]+\.[0-9]+\.[0-9]+$' <<<"$surumler" | sort -V | tail -1)
[ -n "$son" ] || dur "Önceki sürüm bulunamadı."
[ "$(printf '%s\n' "$son" "v$v" | sort -V | tail -1)" = "v$v" ] || dur "v$v, yayındaki $son sürümünden eski."
no=$(gh api "repos/$GH_REPO/releases/tags/$son" --jq '.assets[] | select(.name=="skyview.json") | .id')
[ -n "$no" ] || dur "$son sürümünde skyview.json yok; sürüm kodu karşılaştırılamadı."
eski=$(gh api -H 'Accept: application/octet-stream' "repos/$GH_REPO/releases/assets/$no" | jq -er .versionCode)
[ "$kod" -gt "$eski" ] || dur "Sürüm kodu $kod, yayındaki $son sürümünün kodundan ($eski) büyük olmalı; yoksa araçlar güncellemeyi görmez."
echo "Yayınlanabilir: v$v (kod $kod). Yayındaki son sürüm: $son (kod $eski)"
