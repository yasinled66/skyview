package com.arabaos.launcher.update

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import java.net.HttpURLConnection
import java.net.ServerSocket
import java.net.URL
import kotlin.concurrent.thread

class ApkDownloadTest {
    @get:Rule val tmp = TemporaryFolder()
    private val data = ByteArray(300_000) { (it * 31).toByte() }
    private val asked = java.util.Collections.synchronizedList(mutableListOf<Long>())

    /** Her bağlantıda en çok [cut] bayt gönderip kopan sunucu */
    private fun server(cut: Int, ranges: Boolean = true, block: (String) -> Unit) = ServerSocket(0).use { ss ->
        thread(isDaemon = true) {
            while (true) {
                val s = runCatching { ss.accept() }.getOrNull() ?: break
                s.use {
                    var from = 0
                    val r = it.getInputStream().bufferedReader()
                    while (true) { val l = r.readLine() ?: break; if (l.isEmpty()) break
                        if (ranges && l.startsWith("Range:")) from = l.substringAfter("bytes=").substringBefore("-").trim().toInt() }
                    asked += from.toLong()
                    val o = it.getOutputStream()
                    val head = if (from > 0) "HTTP/1.1 206 Partial\r\nContent-Range: bytes $from-${data.size - 1}/${data.size}\r\n" else "HTTP/1.1 200 OK\r\n"
                    o.write("${head}Content-Length: ${data.size - from}\r\nConnection: close\r\n\r\n".toByteArray())
                    o.write(data, from, minOf(cut, data.size - from)); o.flush()
                }
            }
        }
        block("http://127.0.0.1:${ss.localPort}/a.apk")
    }

    private fun get(url: String) = ApkDownload(open = { from ->
        (URL(url).openConnection(java.net.Proxy.NO_PROXY) as HttpURLConnection).apply { if (from > 0) setRequestProperty("Range", "bytes=$from-") }
    }, waitMs = 1)

    @Test fun continuesAfterEachDrop() = server(cut = 100_000) { url ->
        val f = tmp.newFile("x.part")
        runBlocking { get(url).run(f, 2) }
        assertArrayEquals(data, f.readBytes())
        assertEquals(listOf(0L, 100_000L, 200_000L), asked)
    }

    @Test fun continuesAfterTheAppWasClosed() = server(cut = Int.MAX_VALUE) { url ->
        val f = tmp.newFile("x.part").apply { writeBytes(data.copyOf(250_000)) }
        runBlocking { get(url).run(f, 2) }
        assertArrayEquals(data, f.readBytes()); assertEquals(listOf(250_000L), asked)
    }

    @Test fun startsAgainWhenTheServerIgnoresRange() = server(cut = Int.MAX_VALUE, ranges = false) { url ->
        val f = tmp.newFile("x.part").apply { writeBytes(ByteArray(10)) }
        runBlocking { get(url).run(f, 2) }
        assertArrayEquals(data, f.readBytes())
    }

    @Test fun givesUpWhenNothingArrives() = server(cut = 0) { url ->
        val r = runCatching { runBlocking { get(url).run(tmp.newFile("x.part"), 3) } }
        assertTrue(r.exceptionOrNull() is IOException); assertEquals(3, asked.size)
    }

    @Test fun saysHowMuchSpaceIsMissing() {
        val mb = 1L shl 20
        assertNull(ApkDownload.missingMb(161 * mb, 0, 422 * mb))
        assertEquals(223L, ApkDownload.missingMb(161 * mb, 0, 200 * mb))
        assertNull(ApkDownload.missingMb(161 * mb, 161 * mb, 261 * mb))
        assertNull(ApkDownload.missingMb(0, 0, 1))
    }
}
