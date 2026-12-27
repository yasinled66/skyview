package com.arabaos.launcher.car

import android.content.Context
import android.util.Base64
import com.arabaos.launcher.data.Prefs
import java.io.DataInputStream
import java.math.BigInteger
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.Signature
import java.security.interfaces.RSAPublicKey
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec

/**
 * Aracın kendi ADB servisine (127.0.0.1:5555) bağlanıp tek bir kabuk komutu çalıştırır.
 * Okuma, yan yana uygulama açma ve kullanıcı açtıysa saat düzeltme (net/ClockFix) için kullanılır. ADB protokolü herkese açık belgelidir (AOSP: adb/protocol.txt).
 * Anahtar ilk kullanımda üretilir; araç ekranında "Bu bilgisayara her zaman izin ver" onayı çıkar.
 */
object Adb {
    sealed interface R {
        data class Out(val text: String) : R
        /** Araç ekranındaki ADB onayı bekleniyor */
        data object Approval : R
        /** Bağlandı ama araç zamanında yanıt vermedi (yoğunluk). Onay beklemiyor; kısa süre sonra yeniden denenir */
        data object Slow : R
        /** ADB açık değil ya da bağlantı kurulamadı */
        data object Unreachable : R
    }

    const val SLOW = "Araç şu an yavaş yanıt veriyor; birazdan yeniden deneyin."

    private const val CNXN = 0x4e584e43
    private const val AUTH = 0x48545541
    private const val OPEN = 0x4e45504f
    private const val OKAY = 0x59414b4f
    private const val WRTE = 0x45545257
    private const val CLSE = 0x45534c43

    private class Msg(val cmd: Int, val a0: Int, val a1: Int, val data: ByteArray)

    private fun send(out: java.io.OutputStream, cmd: Int, a0: Int, a1: Int, data: ByteArray = ByteArray(0)) {
        var crc = 0; for (b in data) crc += b.toInt() and 0xff
        val h = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(cmd).putInt(a0).putInt(a1).putInt(data.size).putInt(crc).putInt(cmd.inv()).array()
        out.write(h); if (data.isNotEmpty()) out.write(data); out.flush()
    }

    private fun read(inp: DataInputStream): Msg {
        val h = ByteArray(24); inp.readFully(h)
        val b = ByteBuffer.wrap(h).order(ByteOrder.LITTLE_ENDIAN)
        val cmd = b.int; val a0 = b.int; val a1 = b.int; val len = b.int
        if (len < 0 || len > 1 shl 20) throw java.io.IOException("bad length")
        val d = ByteArray(len); if (len > 0) inp.readFully(d)
        return Msg(cmd, a0, a1, d)
    }

    private fun keys(context: Context): Pair<PrivateKey, RSAPublicKey> {
        Prefs.init(context)
        val kf = KeyFactory.getInstance("RSA")
        val pr = Prefs.getString("adb_priv"); val pu = Prefs.getString("adb_pub")
        if (pr != null && pu != null) runCatching {
            return kf.generatePrivate(PKCS8EncodedKeySpec(Base64.decode(pr, Base64.NO_WRAP))) to
                (kf.generatePublic(X509EncodedKeySpec(Base64.decode(pu, Base64.NO_WRAP))) as RSAPublicKey)
        }
        val kp = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        Prefs.putString("adb_priv", Base64.encodeToString(kp.private.encoded, Base64.NO_WRAP))
        Prefs.putString("adb_pub", Base64.encodeToString(kp.public.encoded, Base64.NO_WRAP))
        return kp.private to (kp.public as RSAPublicKey)
    }

    /** ADB'nin kendi RSA genel anahtar biçimi (2048 bit, little-endian sözcükler) */
    private fun adbPublicKey(pub: RSAPublicKey): ByteArray {
        val n = pub.modulus
        val two32 = BigInteger.ONE.shiftLeft(32)
        val n0inv = two32.subtract(n.mod(two32).modInverse(two32)).toInt()
        val rr = BigInteger.ONE.shiftLeft(4096).mod(n)
        val mask = two32.subtract(BigInteger.ONE)
        val buf = ByteBuffer.allocate(4 + 4 + 256 + 256 + 4).order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(64).putInt(n0inv)
        for (i in 0 until 64) buf.putInt(n.shiftRight(32 * i).and(mask).toInt())
        for (i in 0 until 64) buf.putInt(rr.shiftRight(32 * i).and(mask).toInt())
        buf.putInt(pub.publicExponent.toInt())
        return Base64.encode(buf.array(), Base64.NO_WRAP) + " skyview@arac\u0000".toByteArray()
    }

    private val SHA1_PREFIX = byteArrayOf(0x30, 0x21, 0x30, 0x09, 0x06, 0x05, 0x2b, 0x0e, 0x03, 0x02, 0x1a, 0x05, 0x00, 0x04, 0x14)

    /** Aracın ADB kapısı; testte sahte sunucununki yazılır */
    @Volatile internal var defaultPort = 5555

    fun shell(context: Context, command: String, port: Int = defaultPort): R = run(context, command, port, 8000, null)

    /** Sürekli okuma: çıktı geldikçe [onText]'e verilir; false dönerse ya da [idleMs] boyunca veri gelmezse biter. */
    fun stream(context: Context, command: String, idleMs: Int, port: Int = defaultPort, onText: (String) -> Boolean): R = run(context, command, port, idleMs, onText)

    /**
     * Uzun süren komut: bağlantı komut bitene kadar açık kalır, çıktı geldikçe [onText]'e verilir. Çağıran iş parçacığını bekletir.
     * (Komutu arka plana atıp bağlantıyı kapatınca, araç kabuğu onu daha başlamadan sonlandırabiliyor.)
     */
    fun hold(context: Context, command: String, onText: (String) -> Unit): R = run(context, command, defaultPort, 0) { onText(it); true }

    private fun run(context: Context, command: String, port: Int, idleMs: Int, onText: ((String) -> Boolean)?): R {
        val sock = Socket()
        try {
            sock.connect(InetSocketAddress("127.0.0.1", port), 1500)
            sock.soTimeout = 6000
        } catch (e: Exception) { runCatching { sock.close() }; return R.Unreachable }
        return try {
            val inp = DataInputStream(sock.getInputStream()); val out = sock.getOutputStream()
            val (priv, pub) = keys(context)
            send(out, CNXN, 0x01000001, 256 * 1024, "host::\u0000".toByteArray())
            var signed = false; var keySent = false; var connected = false
            var guard = 0
            while (!connected && guard++ < 8) {
                val m = try { read(inp) } catch (e: SocketTimeoutException) { return if (keySent) R.Approval else R.Slow }
                when (m.cmd) {
                    CNXN -> connected = true
                    AUTH -> if (m.a0 == 1) {
                        if (!signed) {
                            val sig = Signature.getInstance("NONEwithRSA").apply { initSign(priv); update(SHA1_PREFIX + m.data) }.sign()
                            send(out, AUTH, 2, 0, sig); signed = true
                        } else if (!keySent) {
                            send(out, AUTH, 3, 0, adbPublicKey(pub)); keySent = true
                            sock.soTimeout = 20000 // araç ekranında onay için bekle
                        } else return R.Approval
                    }
                }
            }
            if (!connected) return if (keySent) R.Approval else R.Slow
            sock.soTimeout = idleMs
            send(out, OPEN, 1, 0, "shell:$command\u0000".toByteArray())
            val sb = StringBuilder(); var rid = 0
            while (true) {
                val m = try { read(inp) } catch (e: java.io.EOFException) { break }
                when (m.cmd) {
                    OKAY -> rid = m.a0
                    WRTE -> {
                        rid = m.a0
                        val t = String(m.data, Charsets.UTF_8)
                        if (onText == null) sb.append(t)
                        else if (!onText(t)) return R.Out("")
                        send(out, OKAY, 1, rid)
                    }
                    CLSE -> break
                }
            }
            R.Out(sb.toString())
        } catch (e: SocketTimeoutException) { R.Slow // anahtar zaten kabul edildi: onay değil, gecikme
        } catch (e: Exception) { R.Unreachable
        } finally { runCatching { sock.close() } }
    }
}
