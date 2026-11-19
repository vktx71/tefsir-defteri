---
baslik: Karşılama ekranında son açılma saati UTC gösteriliyor
tarih: 2026-11-19
surum: v0.12.1
kaynak: windows-testi
oncelik: bos-zamanda
durum: cozuldu
cozum_surumu: 0.13.0
---

`recent_projects.json` saati UTC olarak yazıyor (`+00:00`), karşılama
ekranı (`src/gui/welcome_widget.py`, "Son açılma") onu yerel saate
çevirmeden basıyor. Türkiye saatiyle 14:23'te açılan proje "11:23"
görünüyor. Düzeltme: `datetime.fromisoformat(...).astimezone()` ile
yerel saate çevirip biçimlemek. `recent` komutu yalnız tarih bastığı
için orada sorun görünmüyor ama aynı yardımcıya bağlanmalı.
