package com.arabaos.launcher.data

/** Keep the token case-sensitive. Never combine separate words or accept a URL as a key. */
internal object MapKeyInput {
    private val plain = Regex("[A-Za-z0-9_-]+(?:[.][A-Za-z0-9_-]+)*")
    private val uuid = Regex("[A-Fa-f0-9]{8}(-[A-Fa-f0-9]{4}){3}-[A-Fa-f0-9]{12}")
    private val dash = Regex("[‐‑‒–−]")
    private val invisible = Regex("[\u200B\u200E\u200F\uFEFF\u2060]")

    fun parse(raw: String): String? {
        if (raw.length > 512) return null
        val s = raw.replace(invisible, "").trim()
            .removeSurrounding("\"").removeSurrounding("'").trim()
        if (s.length in 16..128 && plain.matches(s)) return s
        // Some phones format UUID hyphens and wrap lines when copying.
        return s.replace(dash, "-").filterNot { it.isWhitespace() }.takeIf(uuid::matches)
    }
}
