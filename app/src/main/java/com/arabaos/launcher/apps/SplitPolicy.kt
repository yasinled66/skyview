package com.arabaos.launcher.apps

/** Stateless decisions for the two approved Yandex apps and Android 9's split stack list. */
internal object SplitPolicy {
    const val NAVI = "ru.yandex.yandexnavi"
    const val MAPS = "ru.yandex.yandexmaps"
    fun preferred(provider: String, installed: Set<String>): String? {
        val first = if (provider == "yandexmaps") MAPS else NAVI
        val second = if (first == MAPS) NAVI else MAPS
        return when {
            first in installed -> first
            second in installed -> second
            else -> null
        }
    }

    /** An unrelated divider, a background task or a stale icon cannot confirm two foreground apps. */
    fun confirmedStack(text: String, nav: String, music: String): Boolean {
        val sides = mutableMapOf<String,String>()
        // Android 9 may print the window mode on the configuration line following Stack id.
        val headers = Regex("(?m)^[ \t]*(?:Stack|RootTask) id=")
        for (block in text.split(headers).drop(1)) {
            val record = block.lineSequence().map { it.trim() }
                // Android 9 prints visible= and topActivity= on the task line. A bare task line is only history.
                .filterNot { it.startsWith("taskId=") && "topActivity=" !in it }.joinToString(" ")
            if ("visible=false" in record) continue
            val side = when {
                "split-screen-primary" in record -> "primary"
                "split-screen-secondary" in record -> "secondary"
                else -> continue
            }
            if ("topActivity=" !in record) continue
            val activity = record.substringAfter("topActivity=").trim()
                .removePrefix("ComponentInfo{").removePrefix("{")
            if ('/' in activity) sides[side] = activity.substringBefore('/')
        }
        return sides.size == 2 && sides.values.toSet() == setOf(nav, music)
    }
}
