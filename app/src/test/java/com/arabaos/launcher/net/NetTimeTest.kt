package com.arabaos.launcher.net

import org.junit.Assert.*
import org.junit.Test
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.nio.ByteBuffer
import kotlin.concurrent.thread

class NetTimeTest {
    private val time = 1_798_000_000_000L

    private fun server(reply: (ByteArray) -> ByteArray?): Int {
        val s = DatagramSocket(0, InetAddress.getByName("127.0.0.1"))
        thread(isDaemon = true) {
            val p = DatagramPacket(ByteArray(48), 48)
            s.receive(p)
            reply(p.data)?.let { s.send(DatagramPacket(it, it.size, p.socketAddress)) }
        }
        return s.localPort
    }

    private fun answer(req: ByteArray, echo: Boolean = true, stratum: Int = 2) = ByteArray(48).also {
        it[0] = 0x24; it[1] = stratum.toByte()
        if (echo) req.copyInto(it, 24, 40, 48)
        ByteBuffer.wrap(it).putInt(40, (time / 1000 + 2_208_988_800L).toInt())
    }

    @Test fun readsServerTime() = assertEquals(time, NetTime.ask("127.0.0.1", server { answer(it) }, 2000))
    @Test fun rejectsAnswerToAnotherRequest() = assertNull(NetTime.ask("127.0.0.1", server { answer(it, echo = false) }, 2000))
    @Test fun rejectsUnsetServer() = assertNull(NetTime.ask("127.0.0.1", server { answer(it, stratum = 0) }, 2000))
    @Test fun silentServerGivesNothing() = assertNull(NetTime.ask("127.0.0.1", server { null }, 300))
}
