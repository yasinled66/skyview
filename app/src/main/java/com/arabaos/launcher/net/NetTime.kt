package com.arabaos.launcher.net

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.nio.ByteBuffer

/**
 * İnternet saati (SNTP, UDP 123). Tarih yanlışken de çalışır, çünkü sertifika kullanmaz.
 * Yalnızca ClockFix kullanır; sertifika denetiminin tarihi buradan alınmaz.
 */
object NetTime {
    private val HOSTS = listOf("time.google.com", "time.cloudflare.com", "pool.ntp.org")
    private const val TO_UNIX = 2_208_988_800L // 1900 → 1970 farkı (saniye)

    /** Unix zamanı (ms); hiçbir sunucu geçerli yanıt vermezse null. Ağ iş parçacığında çağrılır. */
    fun query(): Long? = HOSTS.firstNotNullOfOrNull { ask(it, 123, 3000) }

    internal fun ask(host: String, port: Int, timeoutMs: Int): Long? = runCatching {
        DatagramSocket().use { s ->
            s.soTimeout = timeoutMs
            s.connect(InetAddress.getByName(host), port)
            val req = ByteArray(48)
            req[0] = 0x23 // sürüm 4, istemci
            val nonce = java.security.SecureRandom().nextLong()
            ByteBuffer.wrap(req).putLong(40, nonce)
            s.send(DatagramPacket(req, req.size))
            val answer = DatagramPacket(ByteArray(48), 48)
            s.receive(answer)
            val b = ByteBuffer.wrap(answer.data)
            val stratum = answer.data[1].toInt() and 0xff
            // Sunucu yanıtı mı, saati ayarlı mı ve bizim isteğimize mi ait?
            if (answer.length < 48 || (answer.data[0].toInt() and 7) != 4 || (answer.data[0].toInt() and 0xC0) == 0xC0 ||
                stratum !in 1..15 || b.getLong(24) != nonce) return@use null
            var seconds = b.getInt(40).toLong() and 0xffffffffL
            if (seconds < 0x80000000L) seconds += 0x100000000L // 2036 sonrası
            val fraction = b.getInt(44).toLong() and 0xffffffffL
            (seconds - TO_UNIX) * 1000 + fraction * 1000 / 0x100000000L
        }
    }.getOrNull()
}
