package com.xp.transfer.ui.components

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
fun HeroTitle() {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text("Your console.", color = Silver, fontSize = 29.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Your files. ", color = Silver, fontSize = 29.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp)
            Text("Connected.", color = Red, fontSize = 29.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp)
        }
        Text("Send game packages from your phone to PS4.", color = Muted, fontSize = 13.sp)
    }
}

@Composable
fun ConsoleCard(onScan: () -> Unit, onManual: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF24262C), Color(0xFF15171C), Color(0xFF171316))))
            .border(1.dp, Color(0xFF34363D), RoundedCornerShape(24.dp)).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(15.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFFFFB84D)))
                Text("CONSOLE STATUS", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
            }
            Spacer(Modifier.weight(1f))
            StatusPill("NOT CONNECTED")
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(54.dp).clip(RoundedCornerShape(17.dp)).background(Color(0xFF292C33)), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.SportsEsports, null, tint = Silver, modifier = Modifier.size(29.dp))
            }
            Spacer(Modifier.width(13.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("PlayStation 4", color = Silver, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("Waiting for a console on your network", color = Muted, fontSize = 11.sp)
            }
        }
        HorizontalDivider(color = Line)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Wifi, null, tint = Muted, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(7.dp))
            Text("Local network scan", color = Muted, fontSize = 11.sp)
            Spacer(Modifier.weight(1f))
            Text("READY", color = Color(0xFFFFC078), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        }
        Button(
            onClick = onScan, modifier = Modifier.fillMaxWidth().height(49.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Red, contentColor = Color.White)
        ) {
            Icon(Icons.Rounded.Radar, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(9.dp))
            Text("Find my PS4", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.weight(1f))
            Icon(Icons.Rounded.ArrowForward, null, modifier = Modifier.size(18.dp))
        }
        TextButton(onClick = onManual, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("Connect with IP address", color = Muted, fontSize = 11.sp)
        }
    }
}

@Composable
fun QuickActions(onPhone: () -> Unit, onUrl: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
        SectionHeading("START TRANSFER", "Choose a source")
        Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            ActionCard(Modifier.weight(1f).height(132.dp), Icons.Rounded.FolderOpen, "Phone storage", "Select PKG files", Red, onPhone)
            ActionCard(Modifier.weight(1f).height(132.dp), Icons.Rounded.Link, "Direct URL", "Paste a file link", Color(0xFFB9BEC7), onUrl)
        }
    }
}

@Composable
fun ActionCard(
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        color = Panel, shape = RoundedCornerShape(20.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Line)
    ) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Box(Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(accent.copy(alpha = 0.13f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, color = Silver, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(subtitle, color = Muted, fontSize = 10.sp, maxLines = 2)
            }
        }
    }
}

@Composable
fun TransferOverview() {
    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
        SectionHeading("TRANSFER ACTIVITY", "Recent")
        Surface(color = Panel, shape = RoundedCornerShape(20.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line)) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(Raised), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Inventory2, null, tint = Muted, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("No transfers yet", color = Silver, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text("Your activity will appear here", color = Muted, fontSize = 10.sp)
                }
                Spacer(Modifier.weight(1f))
                Icon(Icons.Rounded.ChevronRight, null, tint = Muted)
            }
        }
    }
}