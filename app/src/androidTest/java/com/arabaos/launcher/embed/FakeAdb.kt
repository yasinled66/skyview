package com.arabaos.launcher.embed

import android.app.Instrumentation
import com.arabaos.launcher.car.Adb
import java.io.DataInputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Yalnızca test: SkyView'un gerçek ADB istemcisi buna bağlanır, komutlar cihazın kabuk kullanıcısıyla çalışır (onay adımı yok). */
class FakeAdb(private val inst: Instrumentation) {
    private val server = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
    init {
        Adb.defaultPort = server.localPort
        Thread { while (!server.isClosed) { val s = runCatching { server.accept() }.getOrNull() ?: break; Thread { runCatching { serve(s) }; runCatching { s.close() } }.start() } }.start()
    }
    fun close() { Adb.defaultPort = 5555; server.close() }

    private fun send(s: Socket, cmd: Int, a0: Int, a1: Int, d: ByteArray = ByteArray(0)) {
        val h = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN).putInt(cmd).putInt(a0).putInt(a1).putInt(d.size).putInt(d.sumOf { it.toInt() and 255 }).putInt(cmd.inv()).array()
        s.getOutputStream().write(h + d); s.getOutputStream().flush()
    }
    private fun read(i: DataInputStream): Triple<Int, Int, ByteArray> {
        val h = ByteArray(24); i.readFully(h); val b = ByteBuffer.wrap(h).order(ByteOrder.LITTLE_ENDIAN)
        val cmd = b.int; val a0 = b.int; b.int; val d = ByteArray(b.int); i.readFully(d); return Triple(cmd, a0, d)
    }
    private fun serve(s: Socket) {
        val i = DataInputStream(s.getInputStream())
        read(i); send(s, 0x4e584e43, 0x01000000, 4096, "device::\u0000".toByteArray())
        val (_, id, d) = read(i)
        val command = String(d).trimEnd('\u0000').removePrefix("shell:")
        send(s, 0x59414b4f, 1, id)
        if (!command.startsWith("dumpsys")) { // araç verisi sorguları emülatörde boş
            val f = java.io.File(inst.targetContext.getExternalFilesDir(null), "k" + System.nanoTime() + ".sh"); f.writeText(command)
            android.os.ParcelFileDescriptor.AutoCloseInputStream(inst.uiAutomation.executeShellCommand("sh " + f.path)).use { o ->
                val buf = ByteArray(2048)
                while (true) { val n = o.read(buf); if (n < 0) break; send(s, 0x45545257, 1, id, buf.copyOf(n)); read(i) }
            }
            f.delete()
        }
        send(s, 0x45534c43, 1, id)
    }
}
