package com.arabaos.launcher.phone

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Gelen/süren çağrı kartı: büyük numara, yeşil Aç, kırmızı Reddet/Kapat */
@Composable
fun CallOverlay(modifier: Modifier = Modifier) {
    val call by CallRepo.call.collectAsState()
    val c = call ?: return
    val ctx = LocalContext.current
    fun fail() = Toast.makeText(ctx, "Araç bu komutu kabul etmedi; telefondan yanıtlayın", Toast.LENGTH_SHORT).show()
    Column(
        modifier.widthIn(min = 420.dp)
            .shadow(16.dp, RoundedCornerShape(24.dp))
            .background(Color(0xF0101828), RoundedCornerShape(24.dp))
            .padding(horizontal = 28.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(if (c.ringing) "📞 Gelen arama" else "📞 Görüşmede", color = Color(0xFFB3E5FC), fontSize = 18.sp)
        Text(c.number.ifBlank { "Numara gizli" }, color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(40.dp)) {
            if (c.ringing) {
                FilledIconButton(
                    onClick = { if (!CallRepo.accept()) fail() },
                    modifier = Modifier.size(76.dp), shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFF2E7D32)),
                ) { Icon(Icons.Filled.Call, "Aç", tint = Color.White, modifier = Modifier.size(38.dp)) }
            }
            FilledIconButton(
                onClick = { if (!(if (c.ringing) CallRepo.reject() else CallRepo.hangUp())) fail() },
                modifier = Modifier.size(76.dp), shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFFC62828)),
            ) { Icon(Icons.Filled.CallEnd, if (c.ringing) "Reddet" else "Kapat", tint = Color.White, modifier = Modifier.size(38.dp)) }
        }
        Text("Gizle", color = Color(0xFF90A4AE), fontSize = 15.sp,
            modifier = Modifier.padding(top = 2.dp).clickable { CallRepo.dismiss() })
    }
}
