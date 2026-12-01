package com.xp.transfer.ui.components

package com.xp.transfer

import com.xp.transfer.ui.theme.*
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast


@Composable
fun Header() {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Box(
            Modifier.size(42.dp).clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(listOf(Color(0xFFFF4856), Color(0xFF9D1423)))),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Rounded.Bolt, null, tint = Color.White, modifier = Modifier.size(25.dp)) }
        Spacer(Modifier.width(11.dp))
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text("XP-TRANSFER", color = Silver, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.1.sp)
            Text("PLAYSTATION FILE LINK", color = Muted, fontSize = 9.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.weight(1f))
        Box(Modifier.size(40.dp).clip(CircleShape).background(Raised).border(1.dp, Line, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Shield, "App status", tint = Silver, modifier = Modifier.size(19.dp))
        }
    }
}

@Composable
fun TipCard() {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xFF1D1719))
            .border(1.dp, Color(0xFF42252B), RoundedCornerShape(16.dp)).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Lightbulb, null, tint = Color(0xFFFF7782), modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text("For best results, connect your phone and PS4 to the same Wi-Fi network.", color = Color(0xFFC9B9BC), fontSize = 11.sp, lineHeight = 16.sp)
    }
}

@Composable
fun PageTitle(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, color = Silver, fontSize = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp)
        Text(subtitle, color = Muted, fontSize = 13.sp)
    }
}

@Composable
fun EmptyState(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Panel)
            .border(1.dp, Line, RoundedCornerShape(22.dp)).padding(vertical = 38.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(Modifier.size(58.dp).clip(RoundedCornerShape(18.dp)).background(Raised), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Red, modifier = Modifier.size(27.dp))
        }
        Text(title, color = Silver, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
    }
}

@Composable
fun SettingRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Red, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = Silver, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(value, color = Muted, fontSize = 10.sp)
        }
    }
}

@Composable
fun SectionHeading(title: String, action: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
        Spacer(Modifier.weight(1f))
        Text(action, color = Silver, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun StatusPill(text: String) {
    Surface(color = Color(0xFF30251B), shape = RoundedCornerShape(50)) {
        Text(text, color = Color(0xFFFFC078), fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
    }
}

@Composable
fun SettingsCard() {
    Column(Modifier.clip(RoundedCornerShape(20.dp)).background(Panel).border(1.dp, Line, RoundedCornerShape(20.dp)).padding(16.dp)) {
        SettingRow(Icons.Rounded.Palette, "Appearance", "Titanium Red · Dark")
        HorizontalDivider(color = Line, modifier = Modifier.padding(vertical = 12.dp))
        SettingRow(Icons.Rounded.Language, "Language", "English")
        HorizontalDivider(color = Line, modifier = Modifier.padding(vertical = 12.dp))
        SettingRow(Icons.Rounded.Wifi, "Connection", "Automatic discovery + Manual IP")
        HorizontalDivider(color = Line, modifier = Modifier.padding(vertical = 12.dp))
        SettingRow(Icons.Rounded.Info, "App version", "0.1.0 · Preview")
    }
}

@Composable
fun AboutCard() {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color(0xFF1D1719)).border(1.dp, Color(0xFF42252B), RoundedCornerShape(20.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text("BUILT FOR YOUR LOCAL NETWORK", color = Color(0xFFFF7782), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
        Text("XP-TRANSFER is being developed to send your own PKG files from Android to a compatible PS4 installation service.", color = Color(0xFFC9B9BC), fontSize = 12.sp, lineHeight = 18.sp)
    }
}
