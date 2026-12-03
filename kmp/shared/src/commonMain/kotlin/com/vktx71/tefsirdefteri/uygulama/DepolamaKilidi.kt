package com.vktx71.tefsirdefteri.uygulama

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext

/**
 * Defter deposunun eşgüdümü. Defter yazıları, silmeler ve belge üretimleri
 * [paylasimli] çalışır ve birbirini beklemez; depolama taşıması [ozel]
 * çalışır: başlamış paylaşımlı işlerin bitmesini bekler, kendisi sürerken
 * gelen yeni işler taşıma bitene kadar kuyrukta bekler.
 *
 * Özel istek geldikten sonra yeni paylaşımlı iş başlamaz (yazıcı önceliği);
 * böylece sürekli gelen kayıtlar taşımayı aç bırakmaz. Aynı coroutine
 * zincirinde iç içe paylaşımlı çağrı kilidi yeniden almaz, kilitlenme olmaz.
 */
class DepolamaKilidi {
    private data class Durum(val paylasan: Int = 0, val ozelBekliyor: Boolean = false, val ozel: Boolean = false)

    private val durum = MutableStateFlow(Durum())
    private val ozelSirasi = Mutex()
    private val _ozelSuruyor = MutableStateFlow(false)

    /** Taşıma sürüyor ya da başlamak için bekliyor; arayüz yeni işleri "sırada" gösterebilir. */
    val ozelSuruyor: StateFlow<Boolean> = _ozelSuruyor.asStateFlow()

    /** Coroutine bağlamında hangi kilidin içinde olunduğunu taşır. */
    private class Isaret(val kilitler: Set<DepolamaKilidi>) : AbstractCoroutineContextElement(Anahtar) {
        companion object Anahtar : CoroutineContext.Key<Isaret>
    }

    private suspend fun iceride(): Boolean = currentCoroutineContext()[Isaret.Anahtar]?.kilitler?.contains(this) == true

    private suspend fun isaret(): Isaret =
        Isaret((currentCoroutineContext()[Isaret.Anahtar]?.kilitler ?: emptySet()) + this)

    suspend fun <T> paylasimli(blok: suspend () -> T): T {
        if (iceride()) return blok()
        while (true) {
            val d = durum.first { !it.ozel && !it.ozelBekliyor }
            if (durum.compareAndSet(d, d.copy(paylasan = d.paylasan + 1))) break
        }
        try {
            return withContext(isaret()) { blok() }
        } finally {
            durum.update { it.copy(paylasan = it.paylasan - 1) }
        }
    }

    suspend fun <T> ozel(blok: suspend () -> T): T = ozelSirasi.withLock {
        _ozelSuruyor.value = true
        durum.update { it.copy(ozelBekliyor = true) }
        try {
            durum.first { it.paylasan == 0 }
            durum.update { it.copy(ozel = true, ozelBekliyor = false) }
            withContext(isaret()) { blok() }
        } finally {
            durum.update { it.copy(ozel = false, ozelBekliyor = false) }
            _ozelSuruyor.value = false
        }
    }
}
