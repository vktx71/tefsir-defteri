package com.vktx71.tefsirdefteri.uygulama

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred

/**
 * Seçici sonuçlarının uygulama ölçeğindeki sahibi. Etkinlik örneğinden
 * bağımsız yaşar: etkinlik yeniden kurulup sonuç yeni etkinliğe
 * teslim edilse de bekleyen istek aynı nesnede durur.
 *
 * Aynı anda tek istek açılır (ekranda tek seçici olur). Her istek bir
 * kimlik ve tür taşır; başka türden ya da artık beklenmeyen sonuç yok
 * sayılır. Yalnız ana iş parçacığından kullanılır.
 */
class SonucSahibi<T>(private val bos: T) {
    class Istek<T> internal constructor(val kimlik: Long, val tur: String, internal val sonuc: CompletableDeferred<T>) {
        suspend fun bekle(): T = sonuc.await()
    }

    private var sonKimlik = 0L
    private var bekleyen: Istek<T>? = null

    val mesgul: Boolean get() = bekleyen != null
    val bekleyenTur: String? get() = bekleyen?.tur

    /** Yeni istek açar; başka bir istek sürüyorsa null döner. */
    fun ac(tur: String): Istek<T>? {
        if (bekleyen != null) return null
        return Istek(++sonKimlik, tur, CompletableDeferred<T>()).also { bekleyen = it }
    }

    /** Sonucu bekleyen isteğe verir; tür uymuyorsa ya da istek yoksa false. */
    fun teslim(tur: String, sonuc: T): Boolean {
        val b = bekleyen ?: return false
        if (b.tur != tur) return false
        bekleyen = null
        b.sonuc.complete(sonuc)
        return true
    }

    /** Seçici hiç açılamadı: istek kapatılır, bekleyen boş sonuç alır. */
    fun kapat(kimlik: Long) {
        val b = bekleyen ?: return
        if (b.kimlik != kimlik) return
        bekleyen = null
        b.sonuc.complete(bos)
    }

    /** Etkinlik gerçekten bittiğinde (yeniden kurulmayacak) bekleyen boş sonuçla biter. */
    fun vazgec() {
        bekleyen?.let { kapat(it.kimlik) }
    }
}

/**
 * Aynı anda gelen istekleri tek platform isteğinde birleştirir (ör.
 * birkaç üretimin birlikte istediği bildirim izni). Yalnız ana iş
 * parçacığından kullanılır.
 */
class BirlesikIstek<T>(private val bos: T) {
    private var suren: CompletableDeferred<T>? = null

    val suruyor: Boolean get() = suren != null

    /** Süren istek varsa ona katılır; yoksa [baslat] bir kez çağrılır. */
    fun katil(baslat: () -> Unit): Deferred<T> {
        suren?.let { return it }
        val d = CompletableDeferred<T>()
        suren = d
        try {
            baslat()
        } catch (e: Exception) {
            suren = null
            d.complete(bos)
        }
        return d
    }

    fun teslim(sonuc: T) {
        val d = suren ?: return
        suren = null
        d.complete(sonuc)
    }

    fun vazgec() = teslim(bos)
}
