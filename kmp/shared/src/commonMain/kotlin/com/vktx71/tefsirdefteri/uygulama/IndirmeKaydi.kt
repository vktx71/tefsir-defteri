package com.vktx71.tefsirdefteri.uygulama

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** Önbelleğe yazan, durdurulabilen bir arka plan indirmesi. */
interface DurdurulabilirIndirme {
    val suruyor: Boolean

    /** Durma isteği; her kaynak elindeki öğeyi bitirip durur. */
    fun iptalEt()
}

/**
 * Süren arka plan indirmelerinin kaydı. Önbellek temizlenmeden ya da
 * taşınmadan önce hepsi durdurulur ve bitmeleri beklenir (Python
 * sürümündeki `cancel_and_wait`); durmayan iş varsa işlem yapılmaz.
 */
class IndirmeKaydi {
    private val isler = MutableStateFlow<Set<DurdurulabilirIndirme>>(emptySet())

    fun basladi(i: DurdurulabilirIndirme) = isler.update { it + i }

    fun bitti(i: DurdurulabilirIndirme) = isler.update { it - i }

    val surenVar: Boolean get() = isler.value.any { it.suruyor }

    /**
     * Süren indirmeleri durdurur ve en çok [sure] kadar bitmelerini bekler.
     * Hepsi durduysa true, süre dolduysa false.
     */
    suspend fun hepsiniDurdur(sure: Duration = 30.seconds): Boolean {
        val suren = isler.value.filter { it.suruyor }
        if (suren.isEmpty()) return true
        suren.forEach { it.iptalEt() }
        return withTimeoutOrNull(sure) {
            while (suren.any { it.suruyor }) delay(50.milliseconds)
            true
        } ?: false
    }
}
