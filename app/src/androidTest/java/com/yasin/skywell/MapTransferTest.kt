package com.yasin.skywell

import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.arabaos.launcher.car.PhoneLink
import com.arabaos.launcher.data.Prefs
import com.arabaos.launcher.ui.SkyPrefs
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import java.net.Socket
import java.net.ServerSocket
import java.net.InetAddress
import java.security.Security
import kotlin.concurrent.thread

@RunWith(AndroidJUnit4::class)
class MapTransferTest {
    @Test fun pairedTransfer() {
        val inst = InstrumentationRegistry.getInstrumentation()
        val ctx = inst.targetContext
        check(android.os.Build.VERSION.SDK_INT == 28)
        if (Security.getProvider("Conscrypt") == null) {
            Security.insertProviderAt(org.conscrypt.Conscrypt.newProviderBuilder().provideTrustManager(false).build(), 1)
        }
        val store = Store(ctx, "telefon")
        store.prefs().edit().putBoolean("acik", true).commit()
        PhoneLink.init(ctx)
        val host = Host(PhoneLink.devices, PhoneLink, null, store)
        host.markRunning()
        fun <T> request(block: (Socket) -> T): T {
            ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { server ->
                val peer = thread(isDaemon = true) {
                    server.accept().use { client ->
                        client.soTimeout = 8000
                        try { host.serve(client.getInputStream(), client.getOutputStream()) }
                        catch (_: java.io.EOFException) {}
                    }
                }
                val result = Socket(server.inetAddress, server.localPort).use { socket ->
                    socket.soTimeout = 8000
                    block(socket)
                }
                peer.join(2000)
                return result
            }
        }
        try {
            val offer = PhoneLink.devices.offer(Host.mono())
            val pair = request { Client.pair(it.getInputStream(), it.getOutputStream(),
                Secure.decode(offer.pairKey), offer.code, "Test", "") }
            check(pair.getBoolean("ok"))
            val sample = java.util.UUID.randomUUID().toString()
            request { socket ->
                val link = Client.open(socket.getInputStream(), socket.getOutputStream(),
                    pair.getString("cihaz"), Secure.decode(pair.getString("anahtar")))
                fun send(key: String?, error: String? = null): Boolean {
                    link.send("anahtarlar " + JSONObject().put("yandex", key))
                    val answer = link.receive()
                    check(!answer.contains(sample))
                    val result = JSONObject(answer)
                    if (error != null) check(result.optString("hata") == error)
                    return result.getBoolean("ok")
                }
                check(send(sample)) { "valid transfer denied" }
                inst.waitForIdleSync()
                check(Prefs.readMapKey() == sample) { "protected key read failed" }
                check(SkyPrefs.yandexKey == sample && SkyPrefs.mapEngine == "yandex")
                check(!send("invalid", "format"))
                check(!send("https://example.invalid/?key=$sample", "format"))
                check(!send(null, "missing"))
                check(Prefs.readMapKey() == sample)
                check(send("\u200B" + sample.replace("-", "‑\n") + "\uFEFF"))
                check(!send("invalid", "format"))
                check(Prefs.readMapKey() == sample)
                check(!Prefs.getString("mapkit_protected").orEmpty().contains(sample))
                check(Prefs.getString("yandex_key")==null)
                val dotted = "AQ." + java.util.UUID.randomUUID().toString().replace("-", "") + sample.take(18).replace("-", "0")
                check(send(dotted)) { "dotted token rejected" }
                inst.waitForIdleSync()
                check(SkyPrefs.yandexKey == dotted && Prefs.readMapKey() == dotted)
                check(!send("AQ..$sample", "format"))
                check(!send("$sample.", "format"))
                check(Prefs.readMapKey() == dotted)
                check(!Prefs.getString("mapkit_protected").orEmpty().contains(dotted))
            }
        } finally {
            host.stop()
        }
    }
}
