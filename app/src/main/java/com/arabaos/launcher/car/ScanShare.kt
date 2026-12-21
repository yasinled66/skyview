package com.arabaos.launcher.car

import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import kotlin.concurrent.thread

/**
 * Tarama metnini aynı Wi-Fi'deki telefona aktarmak için küçük, geçici bir web sayfası.
 * Yalnızca tarama metnini verir, başka hiçbir şey sunmaz; Araç ekranından çıkınca kapanır.
 */
object ScanShare {
    const val PORT = 8765
    @Volatile private var server: ServerSocket? = null
    @Volatile var text: String = ""
    /** Canlı teşhisin JSON hali; adresin sonuna /json eklenince verilir */
    @Volatile var json: String? = null

    /** Başlatır ve telefonda açılacak adresleri döner (boşsa Wi-Fi yok) */
    fun start(content: String): List<String> {
        text = content
        if (server == null) {
            val s = runCatching { ServerSocket(PORT) }.getOrNull() ?: return emptyList()
            server = s
            thread(isDaemon = true, name = "scan-share") {
                while (!s.isClosed) {
                    val c = runCatching { s.accept() }.getOrNull() ?: break
                    runCatching {
                        c.soTimeout = 5000
                        // İsteğin ilk satırlarını oku ve yok say; her isteğe tarama metnini ver
                        val input = c.getInputStream().bufferedReader()
                        val first = input.readLine() ?: ""
                        while (true) { val line = input.readLine() ?: break; if (line.isEmpty()) break }
                        val wantJson = first.split(" ").getOrNull(1)?.startsWith("/json") == true && json != null
                        val body = (if (wantJson) json!! else text).toByteArray(Charsets.UTF_8)
                        val type = if (wantJson) "application/json" else "text/plain"
                        val head = "HTTP/1.1 200 OK\r\nContent-Type: $type; charset=utf-8\r\n" +
                            "Content-Length: ${body.size}\r\nConnection: close\r\n\r\n"
                        c.getOutputStream().apply { write(head.toByteArray()); write(body); flush() }
                    }
                    runCatching { c.close() }
                }
            }
        }
        return addresses().map { "http://$it:$PORT" }
    }

    fun stop() {
        runCatching { server?.close() }
        server = null
    }

    private fun addresses(): List<String> = runCatching {
        NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>()
            .filter { it.isSiteLocalAddress }
            .map { it.hostAddress!! }
    }.getOrElse { emptyList() }
}
