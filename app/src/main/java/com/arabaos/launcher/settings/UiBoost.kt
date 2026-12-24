package com.arabaos.launcher.settings

import android.content.Context
import android.content.res.Configuration

/** Gerçek dp ile çizilen yerler (medya paneli, açılır menüler, pencereler, yüzen çubuk) için %15 büyütme. */
object UiBoost {
    const val FACTOR = 1.15f
    /** 0.9.43'e kadarki varsayılan boyut */
    const val OLD_SCALE = 0.75f
    const val MIN = 0.5f
    const val MAX = 1.3f

    /** Yeni boyut ayarı; eski ayar varsa kullanıcının seçtiği boyut da %15 büyür. */
    fun scale(saved: Float?, old: Float?): Float = (saved ?: ((old ?: OLD_SCALE) * FACTOR)).coerceIn(MIN, MAX)

    fun config(base: Context) = Configuration().apply {
        fontScale = 0f // sistemin yazı ayarı değişmez
        densityDpi = (base.resources.configuration.densityDpi * FACTOR).toInt()
    }
}
