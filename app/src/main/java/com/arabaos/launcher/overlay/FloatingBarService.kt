package com.arabaos.launcher.overlay

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.arabaos.launcher.car.CarBridge
import com.arabaos.launcher.car.CarCommand
import com.arabaos.launcher.car.ClimateRepo
import com.arabaos.launcher.data.Prefs
import com.arabaos.launcher.media.MediaRepo

/**
 * Yüzen kontrol çubuğu: her uygulamanın üstünde duran küçük sürüklenebilir düğme.
 * Dokununca açılır: ana ekran, müzik, klima, bagaj, Android Auto, Mirror.
 * "Diğer uygulamaların üzerinde göster" izni gerekir.
 */
class FloatingBarService : Service() {
    private lateinit var wm: WindowManager
    private var root: LinearLayout? = null
    private var bar: LinearLayout? = null
    private lateinit var lp: WindowManager.LayoutParams

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        if (!canDraw(this)) { stopSelf(); return }
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = Prefs.getDouble("float_x").toInt().takeIf { it != 0 } ?: 24
            y = Prefs.getDouble("float_y").toInt().takeIf { it != 0 } ?: 200
        }
        build()
    }

    override fun attachBaseContext(base: android.content.Context) = super.attachBaseContext(base.createConfigurationContext(com.arabaos.launcher.settings.UiBoost.config(base)))
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun bg(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat()
    }

    private fun btn(label: String, onClick: () -> Unit) = TextView(this).apply {
        text = label; textSize = 15f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
        setPadding(dp(12), dp(10), dp(12), dp(10))
        background = bg(0xFF2B3440.toInt(), 12)
        val m = LinearLayout.LayoutParams(-2, -2).apply { setMargins(dp(3), 0, dp(3), 0) }
        layoutParams = m
        setOnClickListener { onClick() }
    }

    private fun launchSlot(key: String, name: String) {
        val pkg = Prefs.getString(key)
        val i = pkg?.let { packageManager.getLaunchIntentForPackage(it) }
        if (i == null) Toast.makeText(this, "$name için önce SkyView üst çubuğundan uygulama seçin", Toast.LENGTH_LONG).show()
        else startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun build() {
        val handle = TextView(this).apply {
            text = "☰"; textSize = 22f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            background = bg(0xCC1E2630.toInt(), 28)
            layoutParams = LinearLayout.LayoutParams(dp(56), dp(56))
        }
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; visibility = View.GONE
            setPadding(dp(6), dp(6), dp(6), dp(6)); background = bg(0xEE1E2630.toInt(), 20)
            addView(btn("⌂ Ana ekran") {
                packageManager.getLaunchIntentForPackage(packageName)?.let { startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            })
            addView(btn("⏮") { MediaRepo.previous() })
            addView(btn("⏯") { MediaRepo.playPause() })
            addView(btn("⏭") { MediaRepo.next() })
            addView(btn("❄ Klima") {
                val on = ClimateRepo.state.value?.power == true
                CarBridge.send(this@FloatingBarService, CarCommand.AcPower(!on))
            })
            addView(btn("Bagaj") { CarBridge.send(this@FloatingBarService, CarCommand.TrunkOpen) })
            addView(btn("Android Auto") { launchSlot("slot_aa", "Android Auto") })
            addView(btn("Mirror") { launchSlot("slot_mirror", "Mirror") })
            addView(btn("✕") { Prefs.putBool("float_on", false); stopSelf() })
        }
        this.bar = bar
        val r = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            addView(handle); addView(bar)
        }
        root = r

        // Sürükle; kısa dokunuş çubuğu açar/kapatır
        var sx = 0f; var sy = 0f; var ox = 0; var oy = 0; var moved = false
        handle.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { sx = e.rawX; sy = e.rawY; ox = lp.x; oy = lp.y; moved = false }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (e.rawX - sx).toInt(); val dy = (e.rawY - sy).toInt()
                    if (Math.abs(dx) > dp(6) || Math.abs(dy) > dp(6)) moved = true
                    if (moved) { lp.x = ox + dx; lp.y = oy + dy; wm.updateViewLayout(r, lp) }
                }
                MotionEvent.ACTION_UP -> {
                    if (moved) { Prefs.putDouble("float_x", lp.x.toDouble()); Prefs.putDouble("float_y", lp.y.toDouble()) }
                    else bar.visibility = if (bar.visibility == View.VISIBLE) View.GONE else View.VISIBLE
                }
            }
            true
        }
        wm.addView(r, lp)
    }

    override fun onDestroy() {
        root?.let { runCatching { wm.removeView(it) } }
        root = null
        super.onDestroy()
    }

    companion object {
        fun canDraw(c: Context) = Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(c)

        /** Açık/kapalı değiştirir; izin yoksa izin ekranını açar. */
        fun toggle(c: Context) {
            if (Prefs.getBool("float_on", false)) {
                Prefs.putBool("float_on", false); c.stopService(Intent(c, FloatingBarService::class.java)); return
            }
            if (!canDraw(c)) {
                Toast.makeText(c, "SkyView için 'Diğer uygulamaların üzerinde göster' iznini açın", Toast.LENGTH_LONG).show()
                runCatching {
                    c.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${c.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
                return
            }
            Prefs.putBool("float_on", true); c.startService(Intent(c, FloatingBarService::class.java))
        }

        /** Uygulama açılırken, kullanıcı açık bıraktıysa yeniden başlatır. */
        fun restoreIfEnabled(c: Context) {
            if (Prefs.getBool("float_on", false) && canDraw(c)) c.startService(Intent(c, FloatingBarService::class.java))
        }
    }
}
