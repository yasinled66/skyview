package com.arabaos.launcher.car

import android.content.Context
import android.content.Intent
import android.os.Parcel
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream

/**
 * Aracın ayar uygulamasına (com.skyworth.car.aisettings) komut gönderen yayın kanalı.
 * Komut biçimi: başlık bir Parcel, gövde gzip + Base64 metin. Kod SkyView için yazıldı.
 */
object Tianci {
    private const val ACTION = "com.skyworth.tianci.servicebroadcast"
    private const val TARGET = "com.skyworth.car.aisettings"

    fun send(context: Context, cmdType: String, body: String): Boolean = runCatching {
        val own = context.packageName
        val p = Parcel.obtain()
        val header = try {
            p.writeString("tianci://$own/$own.Trunk")
            p.writeString("tianci://$TARGET/$TARGET.skyipc.VehicleIpcManager?cmd=$cmdType")
            p.writeString(cmdType)
            p.writeString("MID")
            p.writeString("")
            p.writeByte(0)
            p.writeByte(0)
            p.writeString("")
            p.writeString("")
            p.marshall()
        } finally { p.recycle() }
        val bos = ByteArrayOutputStream()
        GZIPOutputStream(bos).use { it.write(body.toByteArray()) }
        val gz = Base64.encode(bos.toByteArray(), Base64.NO_WRAP)
        // Yalnızca ayar uygulamasına ve bir kez: ikinci kopya, hareket eden bagajı durdurabilir
        context.sendBroadcast(
            Intent(ACTION).setPackage(TARGET)
                .putExtra("source", 0)
                .putExtra("cmdheader", header)
                .putExtra("cmdbody", gz)
        )
        true
    }.getOrDefault(false)

    fun installed(context: Context) = runCatching { context.packageManager.getPackageInfo(TARGET, 0) }.isSuccess

    /**
     * Ayar uygulaması kapalıysa komutu duymaz. Okuma sorgusu onu ekran açmadan başlatır.
     * Dönen değer: komuttan önce beklenecek süre (yeni başladıysa 3 sn). Ana iş parçacığında çağrılmaz.
     */
    fun wake(context: Context): Long {
        val t0 = android.os.SystemClock.elapsedRealtime()
        runCatching { context.contentResolver.query(android.net.Uri.parse("content://$TARGET.vehiclecontrol.database/recovery"), null, null, null, null)?.close() }
        return if (android.os.SystemClock.elapsedRealtime() - t0 > 200) 3000 else 300
    }

    fun trunk(context: Context, open: Boolean) =
        send(context, "fast_control", if (open) "@str:command=open_back_door;" else "@str:command=close_back_door;")
}
