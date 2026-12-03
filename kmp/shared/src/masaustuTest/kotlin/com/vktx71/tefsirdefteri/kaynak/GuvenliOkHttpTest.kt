package com.vktx71.tefsirdefteri.kaynak

import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json

import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Dns

/**
 * Hedef denetiminin gerçek bağlantıya bağlanması (O04): OkHttp'nin kendi
 * DNS çözümü ve kurulmuş soket denetlenir. Android ağ güvenliği
 * yapılandırmasının katalogla uyumu (M06).
 */
class GuvenliOkHttpTest {
    private val genel = byteArrayOf(93, -72, -40, 34)

    private fun sabitDns(vararg ip: String) = Dns { _ -> ip.map { InetAddress.getByName(it) } }

    @Test fun guvenliDnsYerelCozumuReddeder() {
        assertFailsWith<BaglantiHedefiEngeli> { GuvenliDns(sabitDns("127.0.0.1")).lookup("ornek.test") }
        assertFailsWith<BaglantiHedefiEngeli> { GuvenliDns(sabitDns("93.184.216.34", "192.168.1.2")).lookup("ornek.test") }
        assertEquals(1, GuvenliDns(sabitDns("93.184.216.34")).lookup("ornek.test").size)
    }

    @Test fun dnsYenidenBaglamaBaglantidaYakalanir() = runBlocking {
        // Erken denetim genel adres görür, bağlantı anındaki çözüm loopback döner
        val ham = KtorHttpIstemcisi(guvenliHttpIstemcisi(GuvenliDns(sabitDns("127.0.0.1"))))
        val istemci = GuvenliIstemci(ham, { listOf(genel) })
        val e = assertFailsWith<AgEngeli> { istemci.getir("http://yeniden-baglama.test/", listOf("yeniden-baglama.test")) }
        assertTrue("yerel" in e.message.orEmpty(), e.message)
    }

    @Test fun kurulmusBaglantininHedefiDenetlenir() = runBlocking {
        // IP yazılı adreste DNS çağrılmaz; ağ arayıcısı soketin hedefini ve portu denetler
        ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { sunucu ->
            val istekGeldi = java.util.concurrent.atomic.AtomicBoolean(false)
            val dinleyici = thread(isDaemon = true) {
                try {
                    sunucu.accept().use { s ->
                        s.soTimeout = 2000
                        if (s.getInputStream().read() >= 0) istekGeldi.set(true)
                    }
                } catch (_: Exception) {
                }
            }
            val ham = KtorHttpIstemcisi(guvenliHttpIstemcisi())
            val e = assertFailsWith<Exception> { ham.getir("http://127.0.0.1:${sunucu.localPort}/", 1024) }
            var x: Throwable? = e
            var bulundu = false
            while (x != null) {
                if (x is BaglantiHedefiEngeli) bulundu = true
                x = x.cause
            }
            assertTrue(bulundu, "beklenen hedef engeli yok: $e")
            dinleyici.join(3000)
            // İstek satırı gönderilmeden kesildi
            assertTrue(!istekGeldi.get())
        }
    }

    @Test fun sifresizTrafikYalnizHttpKaynaklarinaAcik() {
        val kok = depoKoku()
        val xml = File(kok, "kmp/androidApp/src/main/res/xml/ag_guvenligi.xml").readText()
        assertTrue(Regex("""<base-config\s+cleartextTrafficPermitted="false"""").containsMatchIn(xml), "genel şifresiz izin kapalı olmalı")
        val alanlar = Regex("""<domain\s+includeSubdomains="true">([^<]+)</domain>""").findAll(xml).map { it.groupValues[1].trim() }.toSet()
        val katalog = File(kok, "kmp/shared/src/commonMain/composeResources/files/katalog/kaynaklar.json").readText()
        val httpAdlari = Json.parseToJsonElement(katalog).jsonObject.values
            .mapNotNull { it.jsonObject["url_pattern"]?.jsonPrimitive?.content }
            .filter { it.startsWith("http://") }
            .mapNotNull { AgKorumasi.izinliAdlar(it).firstOrNull() }
            .toSet()
        assertTrue(httpAdlari.isNotEmpty())
        for (ad in httpAdlari) assertTrue(alanlar.any { AgKorumasi.alanEslesir(ad, it) }, "$ad için şifresiz izin yok")
        // Gereksiz istisna yok: her izinli alan bir http kaynağına karşılık gelir
        for (alan in alanlar) assertTrue(httpAdlari.any { AgKorumasi.alanEslesir(it, alan) }, "$alan gereksiz şifresiz izin")
    }
}
