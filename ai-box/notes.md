# PDF ve EPUB Export - transliterate_arabic Durumu (2026-04-21)

PDF export'ta `transliterate_arabic` yerine `wrap_arabic_text` kullanıldı.
Sorun: transliterate_arabic, Arapçayı ʾ, ā, ḥ gibi akademik Unicode karakterlere
çeviriyordu; PDF'in varsayılan serif fontu bu karakterleri desteklemediğinden
bozuk görünüyordu. wrap_arabic_text ise Arapçayı `<span lang="ar" dir="rtl">`
ile sararak CSS'deki Amiri font kuralını devreye sokuyor.

EPUB, HTML exporter ve reader_panel hâlâ transliterate_arabic kullanıyor.
EPUB test edildi, sorun gözlemlenmedi. Sorun çıkarsa incelenecek.

# ai desteği
bu projeye ai desteği eklemeyi
bir düşünelim.
# okuma için renk filitreleme ✓
Çözüldü (2026-07-08): color_adjuster güncellendi. Yazı renkleri
açıklaştırılıyor, açık arka planlar koyulaştırılıyor, bgcolor
özelliği de işleniyor. Manuel test bekleniyor.

Eski not: dark modda okuma panelindeki bazı metinlerin
rengi görünmüyor. web engine de bir renk
aralığı belirleyim renkleri bu aralığa
sıkıştırmayı bir düşünelim.
