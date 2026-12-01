package com.xp.transfer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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

private val Ink = Color(0xFF0B0C0F)
private val Panel = Color(0xFF15171C)
private val PanelRaised = Color(0xFF1C1F25)
private val Line = Color(0xFF2A2D34)
private val Red = Color(0xFFE32636)
private val Silver = Color(0xFFE8E9EC)
private val Muted = Color(0xFF9297A1)
private val Green = Color(0xFF49D69A)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(11, 12, 15)
        window.navigationBarColor = android.graphics.Color.rgb(11, 12, 15)
        window.decorView.systemUiVisibility = 0
        setContent { XPTransferApp() }
    }
}

@Composable
fun XPTransferApp() {
    var selectedTab by remember { mutableStateOf(0) }
    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Ink, surface = Panel, primary = Red,
            onBackground = Silver, onSurface = Silver,
            secondary = Color(0xFFB9BEC7)
        )
    ) {
        Scaffold(
            containerColor = Ink,
            bottomBar = {
                NavigationBar(
                    containerColor = Color(0xFF101115),
                    contentColor = Silver,
                    tonalElevation = 0.dp
                ) {
                    val items = listOf(
                        Triple("Home", Icons.Rounded.Home, 0),
                        Triple("Transfers", Icons.Rounded.SwapHoriz, 1),
                        Triple("Files", Icons.Rounded.FolderOpen, 2),
                        Triple("Settings", Icons.Rounded.Settings, 3)
                    )
                    items.forEach { (label, icon, index) ->
                        NavigationBarItem(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label, fontSize = 10.sp, fontWeight = FontWeight.Medium) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Red,
                                selectedTextColor = Silver,
                                indicatorColor = Color(0xFF32171D),
                                unselectedIconColor = Muted,
                                unselectedTextColor = Muted
                            )
                        )
                    }
                }
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().background(Ink).padding(padding),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                item { Header() }
                item { HeroTitle() }
                item { ConsoleCard() }
                item { QuickActions() }
                item { TransferOverview() }
                item { TipCard() }
            }
        }
    }
}

@Composable
private fun Header() {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier.size(42.dp).clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(listOf(Color(0xFFFF4856), Color(0xFF9D1423)))),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Bolt, contentDescription = null, tint = Color.White, modifier = Modifier.size(25.dp))
        }
        Spacer(Modifier.width(11.dp))
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text("XP-TRANSFER", color = Silver, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.1.sp)
            Text("PLAYSTATION FILE LINK", color = Muted, fontSize = 9.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.weight(1f))
        Box(
            modifier = Modifier.size(40.dp).clip(CircleShape).background(PanelRaised)
                .border(1.dp, Line, CircleShape),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Rounded.NotificationsNone, contentDescription = "Notifications", tint = Silver, modifier = Modifier.size(20.dp)) }
    }
}

@Composable
private fun HeroTitle() {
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
private fun ConsoleCard() {
    Box(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF24262C), Color(0xFF15171C), Color(0xFF171316))))
            .border(1.dp, Color(0xFF34363D), RoundedCornerShape(24.dp))
            .padding(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFFFFB84D)))
                    Text("CONSOLE STATUS", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                }
                Spacer(Modifier.weight(1f))
                Surface(color = Color(0xFF30251B), shape = RoundedCornerShape(50)) {
                    Text("NOT CONNECTED", color = Color(0xFFFFC078), fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(54.dp).clip(RoundedCornerShape(17.dp)).background(Color(0xFF292C33)),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Rounded.SportsEsports, contentDescription = null, tint = Silver, modifier = Modifier.size(29.dp)) }
                Spacer(Modifier.width(13.dp))
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("PlayStation 4", color = Silver, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("Waiting for a console on your network", color = Muted, fontSize = 11.sp)
                }
            }
            HorizontalDivider(color = Line)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Wifi, contentDescription = null, tint = Muted, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(7.dp))
                Text("Local network scan ready", color = Muted, fontSize = 11.sp)
                Spacer(Modifier.weight(1f))
                Text("— — —", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = { },
                modifier = Modifier.fillMaxWidth().height(49.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Red, contentColor = Color.White)
            ) {
                Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(9.dp))
                Text("Find my PS4", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(Modifier.weight(1f))
                Icon(Icons.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            Text("You can also connect using an IP address", color = Muted, fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

@Composable
private fun QuickActions() {
    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
        SectionHeading("START TRANSFER", "Choose a source")
        Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            ActionCard(
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.FolderOpen,
                title = "Phone storage",
                subtitle = "Select PKG files",
                accent = Red
            )
            ActionCard(
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.Link,
                title = "Direct URL",
                subtitle = "Paste a file link",
                accent = Color(0xFFB9BEC7)
            )
        }
    }
}

@Composable
private fun ActionCard(
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    accent: Color
) {
    Surface(
        modifier = modifier.height(132.dp),
        color = Panel,
        shape = RoundedCornerShape(20.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Line)
    ) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Box(Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(accent.copy(alpha = 0.13f)), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, color = Silver, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(subtitle, color = Muted, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun TransferOverview() {
    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
        SectionHeading("TRANSFER ACTIVITY", "View all")
        Surface(
            color = Panel,
            shape = RoundedCornerShape(20.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, Line)
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(PanelRaised), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Inventory2, contentDescription = null, tint = Muted, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("No transfers yet", color = Silver, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("Your recent activity will appear here", color = Muted, fontSize = 10.sp)
                    }
                    Spacer(Modifier.weight(1f))
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = Muted)
                }
            }
        }
    }
}

@Composable
private fun TipCard() {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF1D1719)).border(1.dp, Color(0xFF42252B), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = Color(0xFFFF7782), modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text("Make sure your phone and PS4 are connected to the same Wi-Fi network.", color = Color(0xFFC9B9BC), fontSize = 11.sp, lineHeight = 16.sp)
    }
}

@Composable
private fun SectionHeading(title: String, action: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
        Spacer(Modifier.weight(1f))
        Text(action, color = Silver, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Preview(showBackground = true)
@Composable
private fun XPTransferPreview() { XPTransferApp() }
