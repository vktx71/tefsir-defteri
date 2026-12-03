package com.vktx71.tefsirdefteri.kaynak

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/** Ağ güvenlik katmanı: ayrıştırılmış adres denetimi, yönlendirme ve bağlantı hedefi (O04, M06). */
class AgGuvenligiTest {
    private val genel = byteArrayOf(93, -72, -40, 34)
    private val yerel = byteArrayOf(10, 0, 0, 5)

    /** Adres -> yanıt sözlüğüyle sahte ham istemci; tanımsız adres 404. */
    private class Sahte(val yanitlar: Map<String, HttpYaniti>, val hata: Exception? = null) : HttpIstemcisi {
        val istekler = mutableListOf<String>()
        override suspend fun getir(adres: String, enCokBayt: Long, sslDogrula: Boolean): HttpYaniti {
            istekler += adres
            hata?.let { throw it }
            return yanitlar[adres] ?: HttpYaniti(404, ByteArray(0))
        }
    }

    private fun yonlendir(hedef: String) = HttpYaniti(302, ByteArray(0), konum = hedef)
    private fun tamam(metin: String = "ok") = HttpYaniti(200, metin.encodeToByteArray())

    @Test fun ayristirilmisAdresDenetlenir() {
        val izin = listOf("ornek.com")
        // Kullanıcı bilgisi ana bilgisayarı gizleyebilir
        assertFailsWith<AgEngeli> { AgKorumasi.denetle("https://ornek.com@10.0.0.1/a", izin) }
        assertFailsWith<AgEngeli> { AgKorumasi.denetle("https://kullanici:sifre@ornek.com/a", izin) }
        assertFailsWith<AgEngeli> { AgKorumasi.denetle("https://ornek.com:0/a", izin) }
        assertFailsWith<AgEngeli> { AgKorumasi.denetle("https://ornek.com:99999999999/a", izin) }
        assertFailsWith<AgEngeli> { AgKorumasi.denetle("javascript:alert(1)", izin) }
        assertFailsWith<AgEngeli> { AgKorumasi.denetle("https://[::1]/a", emptyList()) }
        val d = AgKorumasi.denetle("HTTPS://Www.Ornek.com./a?b=1", izin)
        assertEquals("https", d.sema)
        assertEquals(443, d.port)
        assertEquals("www.ornek.com", d.ad)
        assertEquals(80, AgKorumasi.denetle("http://ornek.com/a", izin).port)
    }

    @Test fun httpsdenHttpyeYonlendirmeReddedilir() = runTest {
        val ham = Sahte(mapOf("https://ornek.com/a" to yonlendir("http://ornek.com/b"), "http://ornek.com/b" to tamam()))
        val e = assertFailsWith<AgEngeli> { GuvenliIstemci(ham, { listOf(genel) }).getir("https://ornek.com/a", listOf("ornek.com")) }
        assertTrue("şifresiz" in e.message.orEmpty())
        // Şifresiz adrese hiç istek atılmaz
        assertEquals(listOf("https://ornek.com/a"), ham.istekler)
    }

    @Test fun httpdenHttpsyeYonlendirmeIzlenir() = runTest {
        val ham = Sahte(mapOf("http://ornek.com/a" to yonlendir("https://ornek.com/b"), "https://ornek.com/b" to tamam("tefsir")))
        val s = GuvenliIstemci(ham, { listOf(genel) }).getir("http://ornek.com/a", listOf("ornek.com"))
        assertEquals("https://ornek.com/b", s.sonAdres)
        assertEquals("tefsir", s.yanit.govde.decodeToString())
    }

    @Test fun herYonlendirmeAdimiYenidenDenetlenir() = runTest {
        val izin = listOf("ornek.com")
        for (hedef in listOf("https://kotu.com/", "https://ornek.com:8443/", "ftp://ornek.com/", "https://10.0.0.1/", "https://x@ornek.com/")) {
            val ham = Sahte(mapOf("https://ornek.com/a" to yonlendir(hedef)))
            assertFailsWith<AgEngeli>(hedef) { GuvenliIstemci(ham, { listOf(genel) }).getir("https://ornek.com/a", izin) }
            assertEquals(1, ham.istekler.size, hedef)
        }
        // Yönlendirilen ad yerel adrese çözülüyorsa
        val ham = Sahte(mapOf("https://ornek.com/a" to yonlendir("https://ic.ornek.com/")))
        val dns: suspend (String) -> List<ByteArray>? = { ad -> if (ad == "ic.ornek.com") listOf(yerel) else listOf(genel) }
        assertFailsWith<AgEngeli> { GuvenliIstemci(ham, dns).getir("https://ornek.com/a", izin) }
    }

    @Test fun baglantiKatmanininHedefReddiYenidenDenenmeyenEngelOlur() = runTest {
        // Platform istemcisi bağlantı anındaki DNS sonucunu reddetti (DNS yeniden bağlama)
        val sarili = AgHatasi("Bağlantı hatası", BaglantiHedefiEngeli("Ana bilgisayar yerel bir adrese çözülüyor: ornek.com"))
        val ham = Sahte(emptyMap(), hata = sarili)
        val e = assertFailsWith<AgEngeli> { GuvenliIstemci(ham, { listOf(genel) }).getir("https://ornek.com/a", listOf("ornek.com")) }
        assertTrue("yerel" in e.message.orEmpty())
        // Başka ağ hatası olduğu gibi geçer
        val ham2 = Sahte(emptyMap(), hata = AgHatasi("koptu"))
        assertFailsWith<AgHatasi> { GuvenliIstemci(ham2, { listOf(genel) }).getir("https://ornek.com/a", listOf("ornek.com")) }
    }

    @Test fun baglantiHedefiDenetimleri() {
        AgKorumasi.cozumuDenetle("ornek.com", listOf(genel))
        assertFailsWith<BaglantiHedefiEngeli> { AgKorumasi.cozumuDenetle("ornek.com", listOf(genel, yerel)) }
        assertFailsWith<BaglantiHedefiEngeli> { AgKorumasi.cozumuDenetle("ornek.com", emptyList()) }
        AgKorumasi.baglantiHedefiniDenetle("https", 443, genel)
        assertFailsWith<BaglantiHedefiEngeli> { AgKorumasi.baglantiHedefiniDenetle("https", 443, byteArrayOf(127, 0, 0, 1)) }
        assertFailsWith<BaglantiHedefiEngeli> { AgKorumasi.baglantiHedefiniDenetle("https", 8443, genel) }
        assertFailsWith<BaglantiHedefiEngeli> { AgKorumasi.baglantiHedefiniDenetle("ws", 443, genel) }
        assertFailsWith<BaglantiHedefiEngeli> { AgKorumasi.baglantiHedefiniDenetle("https", 443, null) }
    }
}
