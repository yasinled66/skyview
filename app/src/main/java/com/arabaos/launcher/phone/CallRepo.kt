package com.arabaos.launcher.phone

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Telefonun Bluetooth (eller serbest) çağrıları. Araç, telefona "araç kiti" olarak bağlanır;
 * Android bu durumda çağrı değişikliklerini yayınlar. Arayan numara ve durum buradan okunur,
 * Aç/Reddet/Kapat da aynı Bluetooth profiliyle gönderilir. Desteklenmeyen araçta sessiz kalır.
 */
object CallRepo {
    data class Call(val number: String, val state: Int, val device: BluetoothDevice?) {
        val ringing get() = state == INCOMING || state == WAITING
        val active get() = state == ACTIVE
    }

    // Android'in çağrı durumu sayıları (araç kiti profili)
    private const val ACTIVE = 0
    private const val INCOMING = 4
    private const val WAITING = 5
    private const val TERMINATED = 7

    private const val ACTION = "android.bluetooth.headsetclient.profile.action.AG_CALL_CHANGED"
    private const val EXTRA_CALL = "android.bluetooth.headsetclient.extra.CALL"
    private const val PROFILE_HFP_CLIENT = 16

    private val _call = MutableStateFlow<Call?>(null)
    val call: StateFlow<Call?> = _call
    private var proxy: BluetoothProfile? = null
    private var started = false

    @SuppressLint("MissingPermission")
    fun start(context: Context) {
        // Ekran her yenilendiğinde çağrılır; alıcı ve Bluetooth bağlantısı bir kez kurulur
        if (started) return
        started = true
        val app = context.applicationContext
        val rx = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                @Suppress("DEPRECATION") val obj: Any = i.getParcelableExtra(EXTRA_CALL) ?: return
                val state = obj.call("getState") as? Int ?: return
                val number = (obj.call("getNumber") as? String).orEmpty()
                val dev = obj.call("getDevice") as? BluetoothDevice
                _call.value = if (state == TERMINATED) null else Call(number, state, dev)
            }
        }
        val f = IntentFilter(ACTION)
        if (Build.VERSION.SDK_INT >= 33) app.registerReceiver(rx, f, Context.RECEIVER_EXPORTED) else app.registerReceiver(rx, f)
        runCatching {
            BluetoothAdapter.getDefaultAdapter()?.getProfileProxy(app, object : BluetoothProfile.ServiceListener {
                override fun onServiceConnected(p: Int, profile: BluetoothProfile) { proxy = profile }
                override fun onServiceDisconnected(p: Int) { proxy = null }
            }, PROFILE_HFP_CLIENT)
        }
    }

    private fun Any.call(name: String, vararg args: Any?): Any? = runCatching {
        javaClass.methods.first { it.name == name && it.parameterTypes.size == args.size }.invoke(this, *args)
    }.getOrNull()

    /** true: komut Bluetooth'a iletildi */
    fun accept(): Boolean = act("acceptCall", 0)   // 0: bekleyen çağrı yok
    fun reject(): Boolean = act("rejectCall")
    fun hangUp(): Boolean {
        val c = _call.value ?: return false
        val p = proxy ?: return false
        val callObj = runCatching { p.call("getCurrentCalls", c.device) as? List<*> }.getOrNull()?.firstOrNull()
        return (p.call("terminateCall", c.device, callObj) as? Boolean) ?: false
    }

    private fun act(name: String, vararg extra: Any?): Boolean {
        val c = _call.value ?: return false
        val p = proxy ?: return false
        return (p.call(name, c.device, *extra) as? Boolean) ?: false
    }

    fun dismiss() { _call.value = null }
}
