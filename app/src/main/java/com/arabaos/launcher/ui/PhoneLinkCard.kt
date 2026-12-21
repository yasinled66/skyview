package com.arabaos.launcher.ui

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arabaos.launcher.car.PhoneLink
import com.arabaos.launcher.car.TimeDiag
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.yasin.skywell.Devices
import com.yasin.skywell.Host
import kotlinx.coroutines.delay

private fun qrBitmap(text: String): ImageBitmap {
    val m = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 520, 520)
    val bm = Bitmap.createBitmap(520, 520, Bitmap.Config.RGB_565)
    for (x in 0 until 520) for (y in 0 until 520) bm.setPixel(x, y, if (m.get(x, y)) 0xff000000.toInt() else 0xffffffff.toInt())
    return bm.asImageBitmap()
}

/** Araç ekranı: SKYAyça telefon uygulamasıyla eşleştirme ve paylaşım (yalnızca okuma) */
@Composable
fun PhoneLinkCard() {
    val context = LocalContext.current
    PhoneLink.init(context)
    var on by remember { mutableStateOf(PhoneLink.enabled) }
    var offer by remember { mutableStateOf<Devices.Offer?>(null) }
    var qr by remember { mutableStateOf<ImageBitmap?>(null) }
    var now by remember { mutableLongStateOf(Host.mono()) }
    var cloudDialog by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<Devices.Device?>(null) }
    val version by PhoneLink.devicesVersion.collectAsState()
    val keyStatus by PhoneLink.mapKeyStatus.collectAsState()
    LaunchedEffect(Unit) { while (true) { now = Host.mono(); delay(1000) } }

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Telefon (SkyView Mobile)", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Switch(checked = on, onCheckedChange = { on = it; PhoneLink.setEnabled(context, it); if (!it) { offer = null } })
            Text("Telefonla paylaş: batarya, menzil, km, hız, şarj, konum. Araca komut gönderilmez.")
        }
        keyStatus?.let { Text("Son aktarım · $it", fontSize = 15.sp) }
        var snapshot by remember { mutableStateOf(com.arabaos.launcher.car.LinkSnapshot.read(context)) }
        var checked by remember { mutableLongStateOf(now) }
        Text("T-Box ve bağlantı teşhisi", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        snapshot.forEach { (label, value) -> Text("$label · $value", fontSize = 15.sp) }
        Text("Tabletin internete çıkması, araç uyurken erişim sağlandığını göstermez. Araç uyandırılmaz.", fontSize = 13.sp)
        OutlinedButton(onClick = {
            snapshot = com.arabaos.launcher.car.LinkSnapshot.read(context)
            checked = Host.mono()
        }) { Text("Yenile · " + ((now - checked).coerceAtLeast(0) / 1000) + " sn önce") }
        val h = PhoneLink.host
        if (on) Text(
            "Wi-Fi: ${h?.wifiState ?: "başlıyor"} · adres ${PhoneLink.addresses().joinToString(", ").ifEmpty { "yok" }}\n" +
                "Bluetooth: ${h?.btState ?: "başlıyor"} · ad ${PhoneLink.btName().ifEmpty { "—" }}\n" +
                "İnternet: ${h?.cloudState ?: "—"}" + if (now < 0) "" else "",
            fontFamily = FontFamily.Monospace, fontSize = 15.sp,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = {
                if (!on) { Toast.makeText(context, "Önce telefonla paylaşımı açın", Toast.LENGTH_LONG).show(); return@Button }
                val o = PhoneLink.devices.offer(Host.mono())
                offer = o; qr = qrBitmap(PhoneLink.qr(o))
            }) { Text("Telefon ekle (QR + kod)") }
            OutlinedButton(onClick = { cloudDialog = true }) { Text("İnternet (Firebase) ayarı") }
        }
        val o = offer
        if (o != null) {
            if (PhoneLink.devices.offering(now)) {
                // QR ve kod büyük pencerede: panelin altında yarım kalmasın, kamera tamamını görsün
                androidx.compose.ui.window.Dialog(onDismissRequest = { PhoneLink.devices.cancelOffer(); offer = null }) {
                Row(
                    Modifier.clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surface).padding(24.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Beyaz kenar boşluğu: okuma için QR etrafında sessiz alan
                    qr?.let { Image(it, contentDescription = "Eşleştirme QR kodu", modifier = Modifier.size(300.dp).background(androidx.compose.ui.graphics.Color.White).padding(10.dp)) }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Güvenlik kodu", color = Muted)
                        Text(o.code.substring(0, 3) + " " + o.code.substring(3), fontSize = 48.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        val left = ((o.until - now) / 1000).coerceAtLeast(0)
                        Text("Kalan süre ${left / 60}:${"%02d".format(left % 60)} · tek kullanımlık", color = Muted)
                        Text("Telefonda: SkyView Mobile > Aracım > Eşleştir. QR'ı okutun, sonra bu kodu girin.\nTelefon aynı Wi-Fi'da olmalı ya da Bluetooth ile eşleşmiş olmalı.")
                        TextButton(onClick = { PhoneLink.devices.cancelOffer(); offer = null }) { Text("İptal") }
                    }
                }
                }
            } else {
                offer = null; PhoneLink.devicesChanged()
            }
        }
        Text("Eşleşmiş telefonlar", fontWeight = FontWeight.Bold)
        val list = remember(version, offer, now / 5000) { PhoneLink.devices.list() }
        if (list.isEmpty()) Text("Henüz telefon yok.", color = Muted)
        val f = java.text.SimpleDateFormat("d MMM HH:mm", java.util.Locale("tr"))
        list.forEach { d ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("${d.name} · eklendi ${f.format(java.util.Date(d.added))} · son görülme ${f.format(java.util.Date(d.seen))}" +
                    if (d.uid.isEmpty()) " · yalnızca Wi-Fi/Bluetooth" else " · internet de", modifier = Modifier.weight(1f))
                OutlinedButton(onClick = { removing = d }) { Text("Kaldır") }
            }
        }
        Text("Tarih ve saat", fontWeight = FontWeight.Bold)
        Text(remember(now / 10_000) { TimeDiag.text() }, fontSize = 14.sp)
        OutlinedButton(onClick = {
            runCatching { context.startActivity(Intent(android.provider.Settings.ACTION_DATE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }) { Text("Tarih ayarlarını aç") }
    }

    removing?.let { d ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("${d.name} kaldırılsın mı?") },
            text = { Text("Bu telefon bir daha bağlanamaz. Tekrar eklemek için yeni QR ve kod gerekir.") },
            confirmButton = { Button(onClick = { PhoneLink.removeDevice(d.id); removing = null }) { Text("Kaldır") } },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Vazgeç") } },
        )
    }

    if (cloudDialog) {
        var db by remember { mutableStateOf(PhoneLink.kv.get("db", "")) }
        var api by remember { mutableStateOf(PhoneLink.kv.get("api", "")) }
        AlertDialog(
            onDismissRequest = { cloudDialog = false },
            title = { Text("İnternet bağlantısı (Firebase)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Kurulum adımları: SkyView Mobile README > Firebase. Boş bırakılırsa yalnızca Wi-Fi ve Bluetooth çalışır.")
                    OutlinedTextField(db, { db = it.trim() }, label = { Text("Veritabanı adresi (https://…firebasedatabase.app)") }, singleLine = true)
                    OutlinedTextField(api, { api = it.trim() }, label = { Text("Web API anahtarı") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    PhoneLink.kv.put("db", db); PhoneLink.kv.put("api", api)
                    if (on) { PhoneLink.setEnabled(context, false); PhoneLink.setEnabled(context, true) }
                    cloudDialog = false
                    Toast.makeText(context, "Kaydedildi. İnternetten bağlanacak telefonları yeniden ekleyin.", Toast.LENGTH_LONG).show()
                }) { Text("Kaydet") }
            },
            dismissButton = { TextButton(onClick = { cloudDialog = false }) { Text("Vazgeç") } },
        )
    }
}

/** Telefondan gelen rota: kendiliğinden açılmaz, sürücü seçer */
@Composable
fun PhoneRouteDialog(onShowMap: () -> Unit) {
    val r by PhoneLink.route.collectAsState()
    val context = LocalContext.current
    val req = r ?: return
    AlertDialog(
        onDismissRequest = { PhoneLink.dismissRoute() },
        title = { Text("Telefondan rota geldi") },
        text = { Text("${req.name}\nGönderen: ${req.from}") },
        confirmButton = {
            Button(onClick = {
                com.arabaos.launcher.drive.Navigator.plan(req.name, req.lat, req.lon)
                PhoneLink.dismissRoute(); onShowMap()
            }) { Text("Haritada göster") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = {
                    val ok = runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("yandexnavi://build_route_on_map?lat_to=${req.lat}&lon_to=${req.lon}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }.isSuccess
                    if (!ok) Toast.makeText(context, "Yandex Navigasyon yüklü değil", Toast.LENGTH_LONG).show()
                    PhoneLink.dismissRoute()
                }) { Text("Yandex'te aç") }
                TextButton(onClick = { PhoneLink.dismissRoute() }) { Text("Yok say") }
            }
        },
    )
}
