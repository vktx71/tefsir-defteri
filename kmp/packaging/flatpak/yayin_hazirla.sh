#!/bin/sh
#
# Yayın (Flatpak deposu) için KMP manifestini nihai uygulama kimliğiyle
# üretir. Taslak dosyalar (io.github.vktx71.TefsirDefteri.Kmp.*) yerel
# yan yana kurulum (kur.sh) içindir; yayında KMP sürümü, Python sürümünün
# kimliği olan io.github.vktx71.TefsirDefteri ile çıkar. Böylece depoyu
# eklemiş kullanıcılar güncellemeyle KMP'ye geçer ve aynı kum havuzundaki
# Python ayarları ilk açılışta göç edilir.
#
# Üretilen dosyalar bu klasöre yazılır (manifestteki göreli yollar aynı
# kalsın diye) ve .gitignore kapsamındadır. Çıktı: üretilen manifest yolu.
set -eu

BURASI=$(cd "$(dirname "$0")" && pwd)
TASLAK=io.github.vktx71.TefsirDefteri.Kmp
NIHAI=io.github.vktx71.TefsirDefteri

donustur() {
    sed -e "s/${TASLAK}/${NIHAI}/g" \
        -e 's/Tefsir Defteri (KMP)/Tefsir Defteri/g' \
        "$BURASI/$1" > "$BURASI/$2"
}

donustur "$TASLAK.yml" "$NIHAI.yml"
donustur "$TASLAK.desktop" "$NIHAI.desktop"
donustur "$TASLAK.metainfo.xml" "$NIHAI.metainfo.xml"
donustur "$TASLAK.mime.xml" "$NIHAI.mime.xml"

# Taslak kimliği üretilen dosyalarda kalmamalı
if grep -l "$TASLAK" "$BURASI/$NIHAI.yml" "$BURASI/$NIHAI.desktop" "$BURASI/$NIHAI.metainfo.xml" "$BURASI/$NIHAI.mime.xml" >/dev/null 2>&1; then
    echo "HATA: üretilen dosyalarda taslak kimliği kaldı" >&2
    exit 1
fi
printf '%s\n' "$BURASI/$NIHAI.yml"
