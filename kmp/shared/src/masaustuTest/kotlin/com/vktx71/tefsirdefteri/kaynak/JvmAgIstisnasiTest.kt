package com.vktx71.tefsirdefteri.kaynak

import java.io.IOException
import java.net.ConnectException
import java.net.UnknownHostException
import java.net.UnknownServiceException
import javax.net.ssl.SSLHandshakeException
import kotlin.test.Test
import kotlin.test.assertEquals

class JvmAgIstisnasiTest {
    @Test fun istisnalarDogruSiniflanir() {
        assertEquals(HamAgIstisnasi.AD_COZULEMEDI, jvmAgIstisnasi(UnknownHostException("a.com")))
        assertEquals(HamAgIstisnasi.SSL, jvmAgIstisnasi(SSLHandshakeException("cert")))
        assertEquals(HamAgIstisnasi.SIFRESIZ_ENGELLI, jvmAgIstisnasi(UnknownServiceException("CLEARTEXT communication not permitted")))
        assertEquals(HamAgIstisnasi.BAGLANTI_REDDEDILDI, jvmAgIstisnasi(ConnectException("Connection refused")))
        assertEquals(HamAgIstisnasi.SSL, jvmAgIstisnasi(IOException("sarmalayan", SSLHandshakeException("iç"))))
        assertEquals(HamAgIstisnasi.DIGER, jvmAgIstisnasi(IOException("unexpected end of stream")))
    }
}
