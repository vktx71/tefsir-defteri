package com.vktx71.tefsirdefteri.uygulama

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okio.Path
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DefterTasiyiciTest {
    private val fs = FakeFileSystem()
    private val kaynak = "/telefon/Defterler".toPath()
    private val hedef = "/kart/Defterler".toPath()
    private val gunluk = "/ayar/depolama-tasima.json".toPath()
    private val tasiyici = DefterTasiyici(fs, gunluk)

    /** Ayar dosyasının yerine geçen kayıt: taşıyıcının yazdığı son yer. */
    private var kayitliYer: DepolamaYeri? = DepolamaYeri.TELEFON
    private val ayariKaydet: suspend (DepolamaYeri) -> Boolean = { kayitliYer = it; true }

    @AfterTest fun kapat() = fs.checkNoOpenFiles()

    private fun yaz(yol: Path, metin: String) {
        fs.createDirectories(yol.parent!!)
        fs.write(yol) { writeUtf8(metin) }
    }

    private fun oku(yol: Path) = fs.read(yol) { readUtf8() }

    @Test fun kopyalarDogrularKaydederVeEskisiniSiler() = runTest {
        yaz(kaynak / "Kursi/Kursi.tdp", "{\"ad\":\"Kürsî\"}")
        yaz(kaynak / "Kursi/exports/Kursi.epub", "epub-baytlari")
        yaz(kaynak / "Fatiha/Fatiha.tdp", "{}")
        val asamalar = mutableListOf<TasimaIlerlemesi>()
        val sonuc = tasiyici.tasi(kaynak, hedef, DepolamaYeri.HAFIZA_KARTI, ayariKaydet) { asamalar += it }

        assertEquals(TasimaSonucu.Tamamlandi, sonuc)
        assertEquals(DepolamaYeri.HAFIZA_KARTI, kayitliYer)
        assertFalse(fs.exists(kaynak))
        assertEquals("{\"ad\":\"Kürsî\"}", oku(hedef / "Kursi/Kursi.tdp"))
        assertEquals("epub-baytlari", oku(hedef / "Kursi/exports/Kursi.epub"))
        assertTrue(fs.exists(hedef / "Fatiha/Fatiha.tdp"))
        assertEquals(TasimaIlerlemesi.Asama.entries, asamalar.map { it.asama }.distinct())
        assertEquals(1f, asamalar.last().oran)
        // Günlük ve hazırlık klasörü kalmaz
        assertFalse(fs.exists(gunluk))
        assertFalse(fs.exists("/kart".toPath() / DefterTasiyici.HAZIRLIK_KLASORU))
        assertTrue(fs.list(hedef).none { it.name.startsWith(DefterTasiyici.HAZIRLIK_KLASORU) })
    }

    /** Astra kritik: hedefin yanındaki eski sabit adlı yabancı klasöre asla dokunulmaz. */
    @Test fun hedefinYanindakiAyniAdliYabanciKlasorKorunur() = runTest {
        yaz(kaynak / "Kursi/Kursi.tdp", "v1")
        val yabanci = "/kart".toPath() / DefterTasiyici.HAZIRLIK_KLASORU
        yaz(yabanci / "kisisel/fotograf.jpg", "kullanici-verisi")
        yaz(hedef / ".tefsir-defteri-tasima/not.txt", "hedefteki-yabanci")
        assertEquals(TasimaSonucu.Tamamlandi, tasiyici.tasi(kaynak, hedef, DepolamaYeri.HAFIZA_KARTI, ayariKaydet))
        assertEquals("kullanici-verisi", oku(yabanci / "kisisel/fotograf.jpg"))
        assertEquals("hedefteki-yabanci", oku(hedef / ".tefsir-defteri-tasima/not.txt"))
        assertEquals("v1", oku(hedef / "Kursi/Kursi.tdp"))
    }

    /** Astra kritik: başarısız taşımanın geri alınması da yabancı klasöre dokunmaz. */
    @Test fun geriAlmadaYabanciKlasorKorunur() = runTest {
        yaz(kaynak / "Kursi/Kursi.tdp", "v1")
        val yabanci = "/kart".toPath() / DefterTasiyici.HAZIRLIK_KLASORU
        yaz(yabanci / "kisisel.txt", "kullanici-verisi")
        assertFailsWith<TasimaHatasi> { tasiyici.tasi(kaynak, hedef, DepolamaYeri.HAFIZA_KARTI, { false }) }
        assertEquals("kullanici-verisi", oku(yabanci / "kisisel.txt"))
        assertEquals("v1", oku(kaynak / "Kursi/Kursi.tdp"))
        assertTrue(fs.listOrNull(hedef).orEmpty().none { it.name.startsWith(DefterTasiyici.HAZIRLIK_KLASORU) })
        assertFalse(fs.exists(gunluk))
    }

    /** Eski sürümün sabit adlı hazırlık günlüğünde geri almada yalnız listedeki dosyalar silinir. */
    @Test fun eskiSabitAdliHazirliktaYalnizKendiDosyalarimizSilinir() = runTest {
        yaz(kaynak / "Kursi/Kursi.tdp", "v1")
        val k = kayitlar()
        val eski = "/kart/${DefterTasiyici.HAZIRLIK_KLASORU}"
        yaz("$eski/Kursi/Kursi.tdp".toPath(), "v1")
        yaz("$eski/baska/dosya.txt".toPath(), "yabanci")
        gunlukYaz(GunlukAsamasi.KOPYALANIYOR, k, eski)
        assertNull(tasiyici.yarimKalaniTamamla(DepolamaYeri.TELEFON, ayariKaydet))
        assertFalse(fs.exists("$eski/Kursi/Kursi.tdp".toPath()))
        assertEquals("yabanci", oku("$eski/baska/dosya.txt".toPath()))
        assertFalse(fs.exists(gunluk))
    }

    /** Opus Ö2: hazırlık hedefin içinde açılır; üst klasör yazılamasa da taşıma olur. */
    @Test fun hazirlikHedefinIcindeAcilir() = runTest {
        yaz(kaynak / "Kursi/Kursi.tdp", "v1")
        val gorulenler = mutableListOf<String>()
        tasiyici.tasi(kaynak, hedef, DepolamaYeri.HAFIZA_KARTI, {
            gorulenler += tasiyici.bekleyenGunluk()!!.hazirlik
            ayariKaydet(it)
        })
        val h = gorulenler.single().toPath()
        assertEquals(hedef, h.parent)
        assertTrue(DefterTasiyici.hazirlikAdiMi(h.name), h.name)
    }

    @Test fun hamDosyaSistemiHatasiYerellestirilebilirNedeneCevrilir() {
        assertEquals("Klasör oluşturulamadı: /a/b", DefterTasiyici.nedenMetni(okio.IOException("failed to create directory: /a/b")))
        assertEquals("Diskte yeterli yer yok", DefterTasiyici.nedenMetni(okio.IOException("No space left on device")))
        assertEquals("Dosya işlemi başarısız oldu", DefterTasiyici.nedenMetni(okio.IOException("weird")))
        assertTrue(DefterTasiyici.nedenMetni(okio.IOException("/x: Permission denied")).startsWith("Yazma izni yok"))
    }

    /** K02: eski kopya ancak yeni yer kalıcı yazıldıktan sonra silinir. */
    @Test fun eskiKopyaAyarKaydindanSonraSilinir() = runTest {
        yaz(kaynak / "Kursi/Kursi.tdp", "v1")
        var kayitAnindaKaynakVardi = false
        tasiyici.tasi(kaynak, hedef, DepolamaYeri.HAFIZA_KARTI, { yer ->
            kayitAnindaKaynakVardi = fs.exists(kaynak / "Kursi/Kursi.tdp")
            kayitliYer = yer
            true
        })
        assertTrue(kayitAnindaKaynakVardi)
        assertFalse(fs.exists(kaynak / "Kursi/Kursi.tdp"))
    }

    /** K02: ayar yazılamazsa taşıma geri alınır; kaynak sağlam, hedefte bu taşımadan dosya kalmaz. */
    @Test fun ayarYazilamazsaGeriAlinir() = runTest {
        yaz(kaynak / "Kursi/Kursi.tdp", "v1")
        yaz(hedef / "Baska/Baska.tdp", "kartta zaten vardı")
        assertFailsWith<TasimaHatasi> {
            tasiyici.tasi(kaynak, hedef, DepolamaYeri.HAFIZA_KARTI, { false })
        }
        assertEquals("v1", oku(kaynak / "Kursi/Kursi.tdp"))
        assertFalse(fs.exists(hedef / "Kursi"))
        assertEquals("kartta zaten vardı", oku(hedef / "Baska/Baska.tdp"))
        assertFalse(fs.exists(gunluk))
        assertEquals(DepolamaYeri.TELEFON, kayitliYer)
    }

    @Test fun hedefteAyniDosyaVarsaHicbirSeyDegismez() = runTest {
        yaz(kaynak / "Kursi/Kursi.tdp", "yeni")
        yaz(kaynak / "Kursi/notlar.txt", "not")
        yaz(hedef / "Kursi/Kursi.tdp", "eski")
        assertFailsWith<TasimaHatasi> { tasiyici.tasi(kaynak, hedef, DepolamaYeri.HAFIZA_KARTI, ayariKaydet) }
        assertEquals("yeni", oku(kaynak / "Kursi/Kursi.tdp"))
        assertEquals("eski", oku(hedef / "Kursi/Kursi.tdp"))
        assertFalse(fs.exists(hedef / "Kursi/notlar.txt"))
        assertEquals(DepolamaYeri.TELEFON, kayitliYer)
    }

    /** O01: taşıma listesine girmemiş ya da sonradan değişmiş dosya silinmez, temizlik eksik raporlanır. */
    @Test fun listedeOlmayanVeDegisenDosyaSilinmez() = runTest {
        yaz(kaynak / "Kursi/Kursi.tdp", "v1")
        yaz(kaynak / "Kursi/eski.txt", "x")
        val sonuc = tasiyici.tasi(kaynak, hedef, DepolamaYeri.HAFIZA_KARTI, { yer ->
            // Ayar kaydı anında (kilit dışından gelmiş varsayılan) bir yazıcı kaynağa dokunur
            yaz(kaynak / "Kursi/sonradan.txt", "yeni dosya")
            yaz(kaynak / "Kursi/eski.txt", "degisti")
            kayitliYer = yer
            true
        })
        assertIs<TasimaSonucu.TemizlikEksik>(sonuc)
        assertEquals(2, sonuc.kalan)
        assertEquals("yeni dosya", oku(kaynak / "Kursi/sonradan.txt"))
        assertEquals("degisti", oku(kaynak / "Kursi/eski.txt"))
        assertFalse(fs.exists(kaynak / "Kursi/Kursi.tdp"))
        // Günlük durur; bir sonraki taşıma önce temizliği bitirmek ister
        assertTrue(fs.exists(gunluk))
        assertFailsWith<TasimaHatasi> { tasiyici.tasi(hedef, kaynak, DepolamaYeri.TELEFON, ayariKaydet) }
    }

    @Test fun temizlikYenidenDenenebilir() = runTest {
        yaz(kaynak / "Kursi/Kursi.tdp", "v1")
        tasiyici.tasi(kaynak, hedef, DepolamaYeri.HAFIZA_KARTI, { yer ->
            yaz(kaynak / "Kursi/sonradan.txt", "y")
            kayitliYer = yer
            true
        })
        assertIs<TasimaSonucu.TemizlikEksik>(tasiyici.temizligiYenidenDene())
        fs.delete(kaynak / "Kursi/sonradan.txt")
        assertEquals(TasimaSonucu.Tamamlandi, tasiyici.temizligiYenidenDene())
        assertFalse(fs.exists(kaynak))
        assertFalse(fs.exists(gunluk))
    }

    private val benzersizHazirlik = "$hedef/${DefterTasiyici.HAZIRLIK_KLASORU}-1a2b3c"

    private fun gunlukYaz(asama: GunlukAsamasi, dosyalar: List<TasimaKaydi>, hazirlik: String = benzersizHazirlik) {
        val g = TasimaGunlugu(kaynak.toString(), hedef.toString(), hazirlik, DepolamaYeri.HAFIZA_KARTI, asama, dosyalar)
        fs.createDirectories(gunluk.parent!!)
        fs.write(gunluk) { writeUtf8(Json.encodeToString(TasimaGunlugu.serializer(), g)) }
    }

    /** Taşımanın gerçek kaydını üretir; yarıda kesilme senaryoları bunun üzerine kurulur. */
    private suspend fun kayitlar(): List<TasimaKaydi> {
        var yakalanan: List<TasimaKaydi> = emptyList()
        val gecici = DefterTasiyici(fs, "/gecici/g.json".toPath())
        // Ayar kaydı reddedilir: taşıma geri alınır, yalnız günlükteki kayıtlar yakalanır
        runCatching {
            gecici.tasi(kaynak, "/kopya/Defterler".toPath(), DepolamaYeri.HAFIZA_KARTI, {
                yakalanan = gecici.bekleyenGunluk()!!.dosyalar
                false
            })
        }
        return yakalanan
    }

    /** K02: kopyalama sırasında süreç ölürse açılışta hazırlık silinir, kaynak ve ayar yerinde kalır. */
    @Test fun kopyalamadaKesilenTasimaGeriAlinir() = runTest {
        yaz(kaynak / "Kursi/Kursi.tdp", "v1")
        val k = kayitlar()
        yaz("$benzersizHazirlik/Kursi/Kursi.tdp".toPath(), "v")
        gunlukYaz(GunlukAsamasi.KOPYALANIYOR, k)
        assertNull(tasiyici.yarimKalaniTamamla(DepolamaYeri.TELEFON, ayariKaydet))
        assertEquals("v1", oku(kaynak / "Kursi/Kursi.tdp"))
        assertFalse(fs.exists(benzersizHazirlik.toPath()))
        assertFalse(fs.exists(gunluk))
        assertEquals(DepolamaYeri.TELEFON, kayitliYer)
    }

    /** K02: yerleştirme sırasında kesildi, ayar hâlâ eski yer: hedefe konanlar geri alınır. */
    @Test fun yerlestirmedeKesilipAyarEskiyseGeriAlinir() = runTest {
        yaz(kaynak / "Kursi/Kursi.tdp", "v1")
        val k = kayitlar()
        yaz(hedef / "Kursi/Kursi.tdp", "v1")
        gunlukYaz(GunlukAsamasi.YERLESTIRILIYOR, k)
        assertNull(tasiyici.yarimKalaniTamamla(DepolamaYeri.TELEFON, ayariKaydet))
        assertFalse(fs.exists(hedef / "Kursi/Kursi.tdp"))
        assertEquals("v1", oku(kaynak / "Kursi/Kursi.tdp"))
        assertFalse(fs.exists(gunluk))
    }

    /** K02: ayar yeni yere yazılmış ama günlük güncellenememişse geri alınmaz, temizlik biter. */
    @Test fun ayarYeniyseTemizlikTamamlanir() = runTest {
        yaz(kaynak / "Kursi/Kursi.tdp", "v1")
        val k = kayitlar()
        yaz(hedef / "Kursi/Kursi.tdp", "v1")
        gunlukYaz(GunlukAsamasi.YERLESTIRILIYOR, k)
        kayitliYer = DepolamaYeri.HAFIZA_KARTI
        assertEquals(TasimaSonucu.Tamamlandi, tasiyici.yarimKalaniTamamla(DepolamaYeri.HAFIZA_KARTI, ayariKaydet))
        assertEquals("v1", oku(hedef / "Kursi/Kursi.tdp"))
        assertFalse(fs.exists(kaynak))
        assertFalse(fs.exists(gunluk))
    }

    /** K02: günlük "ayar kaydedildi" diyorsa ve ayar dosyası eski kalmışsa ayar yeniden yazılır. */
    @Test fun ayarKaydedildiAsamasindaAyarTamamlanir() = runTest {
        yaz(kaynak / "Kursi/Kursi.tdp", "v1")
        val k = kayitlar()
        yaz(hedef / "Kursi/Kursi.tdp", "v1")
        gunlukYaz(GunlukAsamasi.AYAR_KAYDEDILDI, k)
        assertEquals(TasimaSonucu.Tamamlandi, tasiyici.yarimKalaniTamamla(DepolamaYeri.TELEFON, ayariKaydet))
        assertEquals(DepolamaYeri.HAFIZA_KARTI, kayitliYer)
        assertFalse(fs.exists(kaynak))
    }

    /** Hedefteki kopya bozuksa eski kopya silinmez. */
    @Test fun hedefKopyasiBozuksaEskisiSilinmez() = runTest {
        yaz(kaynak / "Kursi/Kursi.tdp", "v1")
        val k = kayitlar()
        yaz(hedef / "Kursi/Kursi.tdp", "bozuk")
        gunlukYaz(GunlukAsamasi.AYAR_KAYDEDILDI, k)
        assertIs<TasimaSonucu.TemizlikEksik>(tasiyici.yarimKalaniTamamla(DepolamaYeri.HAFIZA_KARTI, ayariKaydet))
        assertEquals("v1", oku(kaynak / "Kursi/Kursi.tdp"))
    }

    @Test fun kaynakYoksaHedefKlasoruAcilirVeAyarYazilir() = runTest {
        assertEquals(TasimaSonucu.Tamamlandi, tasiyici.tasi(kaynak, hedef, DepolamaYeri.HAFIZA_KARTI, ayariKaydet))
        assertTrue(fs.exists(hedef))
        assertEquals(DepolamaYeri.HAFIZA_KARTI, kayitliYer)
    }

    @Test fun boyutToplanir() {
        yaz(kaynak / "a/b.txt", "12345")
        yaz(kaynak / "c.txt", "123")
        assertEquals(8L, tasiyici.boyut(kaynak))
        assertEquals(0L, tasiyici.boyut("/yok".toPath()))
    }
}
