package com.arabaos.launcher.data

import android.content.Context
import java.io.File

/** Son çökmenin kaydı. Yalnızca cihazda durur, hiçbir yere gönderilmez; anahtar ve konum gibi bilgiler silinir. */
object CrashLog {
    private fun file(c: Context) = File(c.filesDir, "son-hata.txt")

    fun install(context: Context) {
        val app = context.applicationContext
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        if (prev is Handler) return
        Thread.setDefaultUncaughtExceptionHandler(Handler(app, prev))
    }

    private class Handler(val app: Context, val prev: Thread.UncaughtExceptionHandler?) : Thread.UncaughtExceptionHandler {
        override fun uncaughtException(t: Thread, e: Throwable) {
            RunLog.javaCrash()
            runCatching {
                val time = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).format(java.util.Date())
                file(app).writeText("SkyView ${com.arabaos.launcher.BuildConfig.VERSION_NAME} · Android ${android.os.Build.VERSION.RELEASE} · $time\n" +
                    redact(android.util.Log.getStackTraceString(e)).take(12_000))
            }
            prev?.uncaughtException(t, e)
        }
    }

    fun read(c: Context): String? = runCatching { file(c).takeIf { it.exists() }?.readText() }.getOrNull()
    fun clear(c: Context) { runCatching { file(c).delete() } }

    /** Uzun anahtarlar, adres parametreleri, VIN ve koordinatlar kayda girmez */
    fun redact(s: String): String = s
        .replace(Regex("(https?://[^\\s?]+)\\?[^\\s\"')]*"), "$1?[gizlendi]")
        .replace(Regex("\\b[A-HJ-NPR-Z0-9]{17}\\b"), "[gizlendi]")
        .replace(Regex("(?i)\\b[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\b"), "[gizlendi]")
        .replace(Regex("(?<![\\w.$/])[A-Za-z0-9_-]{32,}(?![\\w.(])"), "[gizlendi]")
        .replace(Regex("-?\\d{1,3}\\.\\d{4,}"), "[konum]")
}
