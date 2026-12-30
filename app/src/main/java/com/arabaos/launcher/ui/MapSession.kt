package com.arabaos.launcher.ui

/** A MapView can leave composition before its Activity stops, or after it is destroyed. */
internal class MapSession(
    private val start: () -> Unit, private val resume: () -> Unit,
    private val pause: () -> Unit, private val stop: () -> Unit,
    private val destroy: () -> Unit
) {
    private var started = false
    private var resumed = false
    private var closed = false

    fun onStart() {
        if (closed || started) return
        started = true
        start()
    }

    fun onResume() {
        if (closed || resumed) return
        onStart()
        resumed = true
        resume()
    }

    fun onPause() {
        if (!resumed) return
        resumed = false
        pause()
    }

    fun onStop() {
        if (!started) return
        onPause()
        started = false
        stop()
    }

    fun close() {
        if (closed) return
        closed = true
        onStop()
        destroy()
    }
}
