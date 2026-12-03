package com.vktx71.tefsirdefteri.kaynak

import io.ktor.http.URLBuilder
import io.ktor.http.Url
import io.ktor.http.takeFrom
import kotlinx.io.IOException

/** Tek HTTP yanıtı; yönlendirmeler izlenmez, [konum] Location başlığıdır. */
class HttpYaniti(
    val durum: Int,
    val govde: ByteArray,
    val konum: String? = null,
    val bildirilenBoyut: Long? = null,
) {
    val yonlendirmeMi: Boolean get() = durum in YONLENDIRME_KODLARI

    companion object {
        val YONLENDIRME_KODLARI = setOf(301, 302, 303, 307, 308)
    }
}

/**
 * Ham HTTP istemcisi: tek GET, yönlendirme izlemeden. Gövde [enCokBayt]
 * sınırını aşarsa [AgEngeli] atılmalı. Gerçeği Ktor ile
 * ([KtorHttpIstemcisi]), testlerde sahte istemci.
 */
interface HttpIstemcisi {
    suspend fun getir(adres: String, enCokBayt: Long, sslDogrula: Boolean = true): HttpYaniti
}

/** Güvenlik denetiminden geçmeyen istek; yeniden denenmez. */
open class AgEngeli(mesaj: String) : Exception(mesaj)

/** Ağ hatasının gerçek sebebi; arayüz buna göre ileti seçer. */
enum class AgHatasiTuru {
    /** Cihazda etkin internet bağlantısı yok. */
    BAGLANTI_YOK,
    /** Ağ var ama sunucu adı çözülemedi ya da sunucuya ulaşılamadı. */
    SUNUCUYA_ULASILAMADI,
    /** SSL/TLS el sıkışması ya da sertifika hatası. */
    GUVENLI_BAGLANTI,
    /** Diğer giriş/çıkış hataları (bağlantı koptu, şifresiz trafik engeli vb.). */
    DIGER,
}

/** Bağlantı kurulamadı ya da koptu; [mesaj] gerçek sebebi taşır. */
class AgHatasi(
    mesaj: String,
    neden: Throwable? = null,
    val tur: AgHatasiTuru = AgHatasiTuru.DIGER,
) : Exception(mesaj, neden)

/**
 * Platform istisnasını sınıflandırır ve okunur bir ileti çıkarır. R8
 * sınıf adlarını karıştırdığından ileti sınıf adına dayanmaz.
 */
expect fun agHatasinaCevir(e: Throwable): AgHatasi

/** İstek zaman aşımına uğradı. */
class AgZamanAsimi(mesaj: String, neden: Throwable? = null) : Exception(mesaj, neden)

/**
 * Ağ güvenlik denetimleri; masaüstü src/core/net_guard.py karşılığı.
 * Kaynak içeriğinden gelen iframe ve yönlendirme adresleri yerel ağa,
 * loopback'e ya da bulut metadata uçlarına istek attıramaz; yanıt boyutu
 * sınırlanır.
 */
object AgKorumasi {
    const val EN_COK_YANIT_BAYTI: Long = 10L * 1024 * 1024
    const val EN_COK_YONLENDIRME = 5
    private val IZINLI_SEMALAR = setOf("http", "https")
    private val IZINLI_PORTLAR = setOf(80, 443)

    fun alanEslesir(ad: String?, izinli: String?): Boolean {
        val a = (ad ?: "").lowercase().trimEnd('.')
        val i = (izinli ?: "").lowercase().trimEnd('.')
        if (a.isEmpty() || i.isEmpty()) return false
        return a == i || a.endsWith(".$i")
    }

    /** Kaynağın adres kalıbından izinli alan adı. */
    fun izinliAdlar(kalip: String?): List<String> {
        if (kalip.isNullOrBlank()) return emptyList()
        val ad = kalibinAdi(kalip) ?: return emptyList()
        return listOf(ad)
    }

    private fun kalibinAdi(kalip: String): String? {
        // Kalıpta {} yer tutucuları olabilir; yalnız ana bilgisayar kısmı gerekir
        val sema = kalip.indexOf("://").takeIf { it > 0 } ?: return null
        val kalan = kalip.substring(sema + 3)
        val son = kalan.indexOfFirst { it == '/' || it == '?' || it == '#' }.let { if (it < 0) kalan.length else it }
        var yetki = kalan.substring(0, son).substringAfterLast('@')
        if (yetki.startsWith("[")) return yetki.substringBefore(']').removePrefix("[").lowercase().ifEmpty { null }
        yetki = yetki.substringBefore(':')
        return yetki.lowercase().ifEmpty { null }
    }

    /** Ayrıştırılmış ve denetlenmiş adres; istek yalnız [adres] ile yapılır. */
    data class DenetlenmisAdres(val adres: String, val ad: String, val ipMi: Boolean, val sema: String = "https", val port: Int = 443)

    /**
     * Şema, alan adı, port ve IP denetimi. Denetim ayrıştırılmış adres
     * üzerinde yapılır ve istek de yalnız bu ayrıştırılmış biçimle
     * ([DenetlenmisAdres.adres]) gönderilir; ham metinle ayrıştırıcının
     * farklı okuduğu adres (kullanıcı bilgisi, çelişen şema ya da port)
     * reddedilir. DNS denetimi ayrıca [GuvenliIstemci] içinde, bağlantı
     * anındaki asıl denetim ise platformun HTTP katmanında yapılır.
     * Uygun değilse [AgEngeli].
     */
    fun denetle(adres: String, izinliler: List<String>): DenetlenmisAdres {
        val hamSema = adres.substringBefore(':', "").lowercase()
        if (hamSema !in IZINLI_SEMALAR) throw AgEngeli("İzin verilmeyen şema: ${hamSema.take(16)}")
        val url = try {
            Url(adres)
        } catch (e: Exception) {
            throw AgEngeli("Geçersiz adres")
        }
        val sema = url.protocol.name.lowercase()
        if (sema != hamSema) throw AgEngeli("İzin verilmeyen şema: ${sema.take(16)}")
        if (!url.encodedUser.isNullOrEmpty() || !url.encodedPassword.isNullOrEmpty()) {
            throw AgEngeli("Adreste kullanıcı bilgisi olamaz")
        }
        val ad = url.host.lowercase().trimEnd('.')
        if (ad.isEmpty()) throw AgEngeli("Adreste ana bilgisayar adı yok")
        val acikPort = acikPort(adres)
        if (acikPort != null) {
            val p = acikPort.takeIf { it.length <= 5 }?.toIntOrNull() ?: throw AgEngeli("Geçersiz port")
            if (p !in IZINLI_PORTLAR) throw AgEngeli("İzin verilmeyen port: $p")
            if (p != url.port) throw AgEngeli("Geçersiz port")
        }
        val port = url.port
        if (port !in IZINLI_PORTLAR) throw AgEngeli("İzin verilmeyen port: $port")
        if (izinliler.isNotEmpty() && izinliler.none { alanEslesir(ad, it) }) {
            throw AgEngeli("İzin verilmeyen alan adı: $ad")
        }
        val ip = IpAdresi.coz(ad)
        if (ip != null && !IpAdresi.genelMi(ip)) throw AgEngeli("İzin verilmeyen IP adresi: $ad")
        return DenetlenmisAdres(url.toString(), ad, ip != null, sema, port)
    }

    /**
     * Yönlendirme adımının denetimi: güvenli (https) adresten şifresiz
     * (http) adrese inilmez. Aksi halde ağdaki biri şifresiz yanıtı
     * değiştirip önbelleğe ve kitaba taşıyabilir.
     */
    fun yonlendirmeyiDenetle(onceki: DenetlenmisAdres, sonraki: DenetlenmisAdres) {
        if (onceki.sema == "https" && sonraki.sema != "https") {
            throw AgEngeli("Güvenli bağlantıdan şifresiz adrese yönlendirme reddedildi: ${sonraki.ad}")
        }
    }

    /**
     * Bağlantı katmanındaki DNS sonucunun denetimi. Adlardan biri bile
     * genel olmayan bir adrese çözülüyorsa bağlantı kurulmaz; platformun
     * DNS çözücüsü (OkHttp `Dns`) her bağlantıda bunu çağırır.
     */
    fun cozumuDenetle(ad: String, ipler: List<ByteArray>) {
        if (ipler.isEmpty()) throw BaglantiHedefiEngeli("Sunucu adı hiçbir adrese çözülmedi: $ad")
        if (ipler.any { !IpAdresi.genelMi(it) }) throw BaglantiHedefiEngeli("Ana bilgisayar yerel bir adrese çözülüyor: $ad")
    }

    /**
     * Kurulmuş bağlantının asıl hedefinin denetimi: soketin bağlandığı IP,
     * istek şeması ve portu. Vekil sunucu kullanılmadığından ([ip]) gerçek
     * hedefin adresidir; IP yazılı adreslerde DNS hiç çağrılmadığı için bu
     * denetim ikisini de kapsar.
     */
    fun baglantiHedefiniDenetle(sema: String, port: Int, ip: ByteArray?) {
        if (sema.lowercase() !in IZINLI_SEMALAR) throw BaglantiHedefiEngeli("İzin verilmeyen şema: $sema")
        if (port !in IZINLI_PORTLAR) throw BaglantiHedefiEngeli("İzin verilmeyen port: $port")
        if (ip == null) throw BaglantiHedefiEngeli("Bağlantı hedefinin adresi bilinmiyor")
        if (!IpAdresi.genelMi(ip)) throw BaglantiHedefiEngeli("Bağlantı yerel bir adrese yöneldi")
    }

    private fun acikPort(adres: String): String? {
        val kalan = adres.substringAfter("://", "")
        val yetki = kalan.substring(0, kalan.indexOfFirst { it == '/' || it == '?' || it == '#' }.let { if (it < 0) kalan.length else it })
            .substringAfterLast('@')
        val ana = if (yetki.startsWith("[")) yetki.substringAfter(']', "") else yetki
        if (!ana.contains(':')) return null
        return ana.substringAfterLast(':')
    }

    /** Göreli Location başlığını mevcut adrese göre çözer (urljoin). */
    fun birlestir(taban: String, konum: String): String =
        URLBuilder(taban).takeFrom(konum).buildString()
}

/** IP adresi ayrıştırma ve genel adres denetimi (Python ipaddress.is_global yaklaşığı). */
object IpAdresi {
    fun coz(metin: String): ByteArray? {
        val m = metin.removePrefix("[").removeSuffix("]")
        return dort(m) ?: alti(m)
    }

    private fun dort(m: String): ByteArray? {
        val p = m.split('.')
        if (p.size != 4) return null
        val b = ByteArray(4)
        for ((i, s) in p.withIndex()) {
            if (s.isEmpty() || s.length > 3 || !s.all { it.isDigit() }) return null
            val v = s.toInt()
            if (v > 255) return null
            b[i] = v.toByte()
        }
        return b
    }

    private fun alti(m: String): ByteArray? {
        if (!m.contains(':')) return null
        var metin = m.substringBefore('%')
        // Sonu IPv4 ile biten yazım (::ffff:1.2.3.4)
        var son4: ByteArray? = null
        val sonParca = metin.substringAfterLast(':')
        if (sonParca.contains('.')) {
            son4 = dort(sonParca) ?: return null
            metin = metin.substringBeforeLast(':') + ":0:0"
        }
        val ciftSay = Regex("::").findAll(metin).count()
        if (ciftSay > 1) return null
        val parcalar: List<String> = if (ciftSay == 1) {
            val sol = metin.substringBefore("::").split(':').filter { it.isNotEmpty() }
            val sag = metin.substringAfter("::").split(':').filter { it.isNotEmpty() }
            val eksik = 8 - sol.size - sag.size
            if (eksik < 1) return null
            sol + List(eksik) { "0" } + sag
        } else metin.split(':')
        if (parcalar.size != 8) return null
        val b = ByteArray(16)
        for ((i, s) in parcalar.withIndex()) {
            if (s.isEmpty() || s.length > 4) return null
            val v = s.toIntOrNull(16) ?: return null
            b[i * 2] = (v shr 8).toByte()
            b[i * 2 + 1] = v.toByte()
        }
        if (son4 != null) son4.copyInto(b, 12)
        return b
    }

    private fun u(b: Byte) = b.toInt() and 0xFF

    /** Yerel, özel, ayrılmış, çoklu yayın ve belgeleme aralıkları genel değildir. */
    fun genelMi(ip: ByteArray): Boolean = if (ip.size == 4) genel4(ip) else genel6(ip)

    private fun genel4(b: ByteArray): Boolean {
        val a = u(b[0]); val c = u(b[1]); val d = u(b[2])
        return when {
            a == 0 || a == 10 || a == 127 -> false
            a == 100 && c in 64..127 -> false
            a == 169 && c == 254 -> false
            a == 172 && c in 16..31 -> false
            a == 192 && c == 0 && d == 0 -> false
            a == 192 && c == 0 && d == 2 -> false
            a == 192 && c == 168 -> false
            a == 198 && (c == 18 || c == 19) -> false
            a == 198 && c == 51 && d == 100 -> false
            a == 203 && c == 0 && d == 113 -> false
            a >= 224 -> false
            else -> true
        }
    }

    private fun genel6(b: ByteArray): Boolean {
        // IPv4 eşlemeli (::ffff:a.b.c.d) adres IPv4 kurallarıyla denetlenir
        if ((0 until 10).all { b[it].toInt() == 0 } && u(b[10]) == 0xFF && u(b[11]) == 0xFF) {
            return genel4(b.copyOfRange(12, 16))
        }
        // NAT64 iyi bilinen önek (64:ff9b::/96, RFC 6052): IPv6-only mobil ve
        // Wi-Fi ağlarında DNS64 IPv4 hedefleri bu önekle döndürür
        if (u(b[0]) == 0x00 && u(b[1]) == 0x64 && u(b[2]) == 0xFF && u(b[3]) == 0x9B &&
            (4 until 12).all { b[it].toInt() == 0 }
        ) {
            return genel4(b.copyOfRange(12, 16))
        }
        val ilk = u(b[0])
        // Yalnız küresel tek noktaya yayın aralığı (2000::/3)
        if (ilk and 0xE0 != 0x20) return false
        // 2001:db8::/32 belgeleme, 2001::/23 IETF özel amaçlı
        if (ilk == 0x20 && u(b[1]) == 0x01) {
            if (u(b[2]) == 0x0d && u(b[3]) == 0xb8) return false
            if (u(b[2]) < 0x02) return false
        }
        // 2002::/16 6to4: gömülü IPv4 genel olmalı
        if (ilk == 0x20 && u(b[1]) == 0x02) return genel4(b.copyOfRange(2, 6))
        return true
    }
}

/**
 * Ana bilgisayar adını IP adreslerine çözer; yalnız JVM ve Android'de
 * gerçek DNS kullanılır. Çözülemezse null.
 */
expect suspend fun adresleriCoz(ad: String): List<ByteArray>?

/**
 * Denetimli GET; masaüstü safe_get. Yönlendirmeler elle izlenir ve her
 * adımda ayrıştırılmış adresin şeması, alan adı, portu ve IP'si yeniden
 * denetlenir; https'ten http'ye inen yönlendirme reddedilir.
 *
 * Ad çözümü iki yerde denetlenir: burada [dnsCozucu] ile erken (açık bir
 * hata iletisi ve platformdan bağımsız sınama için) ve platformun HTTP
 * katmanında, bağlantının gerçekten kurulduğu adresle (Android ve
 * masaüstünde OkHttp `Dns` ve ağ arayıcısı). Bağlayıcı olan ikincisidir:
 * DNS yanıtı iki çözüm arasında değişse bile yerel adrese bağlanılmaz.
 * Bağlantı katmanının reddi [BaglantiHedefiEngeli] olarak gelir ve
 * burada [AgEngeli]'ne çevrilir (yeniden denenmez).
 *
 * Vekil sunucu: platform istemcisi vekil kullanmaz, doğrudan bağlanır.
 * Vekil üzerinden giden istekte hedef adı vekil çözdüğü için gerçek
 * hedefin IP'si uygulamaca denetlenemez; bu yüzden sistem vekil ayarı
 * bilerek yok sayılır.
 */
class GuvenliIstemci(
    private val ham: HttpIstemcisi,
    private val dnsCozucu: suspend (String) -> List<ByteArray>? = ::adresleriCoz,
    private val enCokBayt: Long = AgKorumasi.EN_COK_YANIT_BAYTI,
) {
    data class Sonuc(val yanit: HttpYaniti, val sonAdres: String)

    suspend fun getir(
        adres: String,
        izinliler: List<String>,
        sslDogrula: Boolean = true,
        iptalIstendi: () -> Boolean = { false },
    ): Sonuc {
        var simdiki = AgKorumasi.denetle(adres, izinliler).also { dnsDenetle(it) }
        repeat(AgKorumasi.EN_COK_YONLENDIRME + 1) {
            if (iptalIstendi()) throw IstekIptalEdildi()
            val y = hamGetir(simdiki.adres, sslDogrula)
            if (y.yonlendirmeMi) {
                val konum = y.konum?.trim()?.takeIf { it.isNotEmpty() } ?: throw AgEngeli("Yönlendirme hedefi belirtilmemiş")
                val sonraki = AgKorumasi.denetle(AgKorumasi.birlestir(simdiki.adres, konum), izinliler)
                AgKorumasi.yonlendirmeyiDenetle(simdiki, sonraki)
                dnsDenetle(sonraki)
                simdiki = sonraki
                return@repeat
            }
            if ((y.bildirilenBoyut ?: 0L) > enCokBayt) throw AgEngeli("Yanıt çok büyük: ${y.bildirilenBoyut} bayt")
            if (y.govde.size > enCokBayt) throw AgEngeli("Yanıt boyut sınırını aştı: $enCokBayt bayt")
            return Sonuc(y, simdiki.adres)
        }
        throw AgEngeli("Çok fazla yönlendirme")
    }

    /** Ham istek; bağlantı katmanının hedef reddi neden zincirinde gelirse [AgEngeli] olur. */
    private suspend fun hamGetir(adres: String, sslDogrula: Boolean): HttpYaniti =
        try {
            ham.getir(adres, enCokBayt, sslDogrula)
        } catch (e: AgEngeli) {
            throw e
        } catch (e: Exception) {
            val engel = hedefEngeli(e) ?: throw e
            throw AgEngeli(engel.message ?: "Bağlantı hedefi reddedildi")
        }

    private fun hedefEngeli(e: Throwable): BaglantiHedefiEngeli? {
        var x: Throwable? = e
        var derinlik = 0
        while (x != null && derinlik++ < 8) {
            if (x is BaglantiHedefiEngeli) return x
            x = x.cause
        }
        return null
    }

    private suspend fun dnsDenetle(d: AgKorumasi.DenetlenmisAdres) {
        if (d.ipMi) return
        val ipler = dnsCozucu(d.ad)
        if (ipler.isNullOrEmpty()) {
            // Çözülemeyen ad güvenlik sorunu değil, ağ sorunudur
            throw agHatasinaCevir(AdCozulemedi(d.ad))
        }
        if (ipler.any { !IpAdresi.genelMi(it) }) {
            throw AgEngeli("Ana bilgisayar yerel bir adrese çözülüyor: ${d.ad}")
        }
    }
}

/**
 * Bağlantı katmanında (DNS çözümü ya da kurulmuş soket) reddedilen
 * hedef. OkHttp yalnız G/Ç istisnasını isteğin hatası olarak taşır,
 * başka türü iş parçacığını çökertir; bu yüzden IOException'dan türer.
 */
class BaglantiHedefiEngeli(mesaj: String) : IOException(mesaj)

/** DNS çözümü boş döndü; platform sınıflandırıcısı bağlantı durumuna göre yorumlar. */
class AdCozulemedi(val ad: String) : Exception("Sunucu adı çözülemedi: $ad")

/** İstek iptal edildi; yeniden denenmez. */
class IstekIptalEdildi : AgEngeli("İstek iptal edildi")
