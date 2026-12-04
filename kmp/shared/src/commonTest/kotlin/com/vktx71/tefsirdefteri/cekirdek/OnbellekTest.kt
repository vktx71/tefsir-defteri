package com.vktx71.tefsirdefteri.cekirdek

import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OnbellekTest {
    private val fs = FakeFileSystem()
    private val onbellek = OnbellekYoneticisi(fs, "/onbellek".toPath()) { kaynak, icerik ->
        kaynak == "005" && "غير موجود" in icerik
    }
    private val a = OnbellekAnahtari("001", "taberi", AyetRef(2, 5))

    @Test fun masaustuKlasorDuzeni() {
        assertEquals("/onbellek/sources/001/tefsirs/002/taberi/005.html".toPath(), onbellek.yol(a))
        assertEquals(
            "/onbellek/sources/005/tefsirs/112/razi/001.html".toPath(),
            onbellek.yol(OnbellekAnahtari("005", "razi", AyetRef(112, 1))),
        )
    }

    @Test fun kaydetOkuSil() {
        assertEquals(OnbellekIcerigi.Yok, onbellek.oku(a))
        assertFalse(onbellek.varMi(a))
        onbellek.kaydet(a, "<p>metin</p>")
        assertTrue(onbellek.varMi(a))
        assertEquals(OnbellekIcerigi.Metin("<p>metin</p>"), onbellek.oku(a))
        assertTrue(onbellek.sil(a))
        assertFalse(onbellek.sil(a))
        assertEquals(OnbellekIcerigi.Yok, onbellek.oku(a))
    }

    @Test fun bulunamadiIsaretcisi() {
        onbellek.bulunamadiOlarakIsaretle(a)
        assertTrue(onbellek.varMi(a))
        assertTrue(onbellek.bulunamadiIsaretliMi(a))
        assertEquals(OnbellekIcerigi.Bulunamadi, onbellek.oku(a))
        assertEquals(OnbellekYoneticisi.BULUNAMADI_ISARETI, fs.read(onbellek.yol(a)) { readUtf8() })
    }

    @Test fun masaustuIsaretcisiBoslukluOlsaBileTaninir() {
        fs.createDirectories(onbellek.yol(a).parent!!)
        fs.write(onbellek.yol(a)) { writeUtf8("  <!-- TEFSIR_NOT_FOUND -->\n") }
        assertTrue(onbellek.bulunamadiIsaretliMi(a))
        assertEquals(OnbellekIcerigi.Bulunamadi, onbellek.oku(a))
    }

    @Test fun bosDosyaYokSayilir() {
        fs.createDirectories(onbellek.yol(a).parent!!)
        fs.write(onbellek.yol(a)) { }
        assertFalse(onbellek.varMi(a))
        assertEquals(OnbellekIcerigi.Yok, onbellek.oku(a))
    }

    @Test fun htmUzantisiOkunur() {
        val htm = onbellek.yol(a).parent!! / "005.htm"
        fs.createDirectories(htm.parent!!)
        fs.write(htm) { writeUtf8("eski") }
        assertEquals(OnbellekIcerigi.Metin("eski"), onbellek.oku(a))
        assertTrue(onbellek.sil(a))
    }

    @Test fun kaynagaOzguGecersizIcerik() {
        val b = OnbellekAnahtari("005", "razi", AyetRef(1, 1))
        onbellek.kaydet(b, "<html>تفسير هذه الآية غير موجود</html>")
        assertEquals(OnbellekIcerigi.Bulunamadi, onbellek.oku(b))
        assertFalse(onbellek.bulunamadiIsaretliMi(b), "ucuz yoklama yalnız işaretçiye bakar")
    }

    @Test fun boyutSayiVeTemizlik() {
        onbellek.kaydet(a, "12345")
        onbellek.kaydet(OnbellekAnahtari("002", "x", AyetRef(1, 1)), "123")
        val yabanci = "/onbellek/sources/001/notlarim.txt".toPath()
        fs.write(yabanci) { writeUtf8("kullanıcı dosyası") }
        assertEquals(2, onbellek.dosyaSayisi())
        assertEquals(8L, onbellek.boyut())

        onbellek.kaynagiTemizle("002")
        assertEquals(1, onbellek.dosyaSayisi())
        assertFalse(fs.exists("/onbellek/sources/002".toPath()), "boş klasörler silinir")

        onbellek.temizle()
        assertEquals(0, onbellek.dosyaSayisi())
        assertTrue(fs.exists(yabanci), "yabancı dosya korunur")
    }

    /** Madde 4: silinemeyen dosyalar sessizce geçilmez, sayısı döner. */
    @Test fun temizleSilinemeyenDosyaSayisiniDondurur() {
        val kilitli = OnbellekAnahtari("001", "kilitli", AyetRef(1, 1))
        val kilitliYol = onbellek.yol(kilitli)
        val engelli = object : okio.ForwardingFileSystem(fs) {
            override fun delete(path: okio.Path, mustExist: Boolean) {
                if (path == kilitliYol) throw okio.IOException("kullanımda")
                super.delete(path, mustExist)
            }
        }
        val o = OnbellekYoneticisi(engelli, "/onbellek".toPath()) { _, _ -> false }
        o.kaydet(a, "1")
        o.kaydet(kilitli, "2")
        assertEquals(1, o.temizle())
        assertEquals(1, o.dosyaSayisi())
        fs.delete(kilitliYol)
        assertEquals(0, o.temizle())
    }

    @Test fun guvensizKimlikReddedilir() {
        assertFailsWith<IllegalArgumentException> { OnbellekAnahtari("../x", "t", AyetRef(1, 1)) }
        assertFailsWith<IllegalArgumentException> { OnbellekAnahtari("001", "a/b", AyetRef(1, 1)) }
        assertFailsWith<IllegalArgumentException> { OnbellekAnahtari("001", "t", AyetRef(1, 8)) }
        assertFailsWith<IllegalArgumentException> { onbellek.kaynagiTemizle("..") }
    }
}
