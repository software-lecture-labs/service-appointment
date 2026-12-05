#!/usr/bin/env bash
# Pull request'in eklediği Flyway migration'larının sürümünün, hedef daldaki en büyük sürümden büyük olduğunu doğrular.
# Flyway, en son uygulanan sürümden küçük numaralı yeni bir migration'ı reddeder; boş veritabanıyla çalışan testler
# bunu göremediği için kontrol dosya adları üzerinden yapılır. Ayrıca var olan migration'ın değiştirilmesi/silinmesi de hata sayılır.
#
# Kullanım: migration-sira-kontrol.sh <hedef-dal-referansı>   (örn. origin/develop)
set -euo pipefail

HEDEF="${1:?hedef dal referansı gerekli, örn. origin/develop}"
KLASOR="backend/src/main/resources/db/migration"

surum() { basename "$1" | sed -E 's/^V([0-9]+)__.*/\1/'; }

en_buyuk=0
while IFS= read -r dosya; do
  [ -z "$dosya" ] && continue
  s=$(surum "$dosya")
  (( s > en_buyuk )) && en_buyuk=$s
done < <(git ls-tree -r --name-only "$HEDEF" -- "$KLASOR")

echo "Hedef daldaki en büyük migration sürümü: V${en_buyuk}"

hata=0
while IFS=$'\t' read -r durum dosya; do
  case "$dosya" in "$KLASOR"/V*) ;; *) continue ;; esac
  if [ "$durum" = "A" ]; then
    s=$(surum "$dosya")
    if (( s <= en_buyuk )); then
      echo "HATA: $dosya (V$s) hedef daldaki en büyük sürümden (V${en_buyuk}) büyük olmalı. Sıradaki numarayı kullanın."
      hata=1
    else
      echo "Tamam: $dosya (V$s)"
    fi
  else
    echo "HATA: $dosya mevcut bir migration; değiştirilemez ya da silinemez (durum: $durum). Düzeltme için yeni bir migration yazın."
    hata=1
  fi
done < <(git diff --name-status "$HEDEF" HEAD -- "$KLASOR")

exit $hata
