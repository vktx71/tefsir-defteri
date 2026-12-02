package com.vktx71.tefsirdefteri.cekirdek

/** Tek ayet göstergesi. Sıralama önce sure, sonra ayet numarasına göredir. */
data class AyetRef(val sure: Int, val ayet: Int) : Comparable<AyetRef> {
    override fun compareTo(other: AyetRef): Int =
        if (sure != other.sure) sure.compareTo(other.sure) else ayet.compareTo(other.ayet)

    val gecerli: Boolean get() = Sureler.gecerliMi(sure, ayet)

    /** "2:255" biçimi. */
    override fun toString(): String = "$sure:$ayet"
}
