package com.xp.transfer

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

private val Ink = Color(0xFF0B0C0F)
private val Panel = Color(0xFF15171C)
private val Raised = Color(0xFF1C1F25)
private val Line = Color(0xFF2A2D34)
private val Red = Color(0xFFE32636)
private val Silver = Color(0xFFE8E9EC)
private val Muted = Color(0xFF9297A1)

private enum class ActiveDialog { SCAN, MANUAL_IP, DIRECT_URL }

class MainActivity : ComponentActivity() {
    @Suppress("DEPRECATION")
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
    var tab by remember { mutableIntStateOf(0) }
    var dialog by remember { mutableStateOf<ActiveDialog?>(null) }
    var manualIp by remember { mutableStateOf("") }
    var directUrl by remember { mutableStateOf("") }
    var selectedFile by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            selectedFile = it.lastPathSegment ?: "PKG file selected"
            Toast.makeText(context, "File selected. Transfer engine comes in the next phase.", Toast.LENGTH_LONG).show()
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Ink, surface = Panel, primary = Red,
        onBackground = Silver, onSurface = Silver, secondary = Color(0xFFB9BEC7)
    )) {
        Scaffold(
            containerColor = Ink,
            bottomBar = {
                NavigationBar(containerColor = Color(0xFF101115), tonalElevation = 0.dp) {
                    val items = listOf(
                        Triple("Home", Icons.Rounded.Home, 0),
                        Triple("Transfers", Icons.Rounded.SwapHoriz, 1),
                        Triple("Files", Icons.Rounded.FolderOpen, 2),
                        Triple("Settings", Icons.Rounded.Settings, 3)
                    )
                    items.forEach { (label, icon, index) ->
                        NavigationBarItem(
                            selected = tab == index,
                            onClick = { tab = index },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label, fontSize = 10.sp, fontWeight = FontWeight.Medium) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Red, selectedTextColor = Silver,
                                indicatorColor = Color(0xFF32171D),
                                unselectedIconColor = Muted, unselectedTextColor = Muted
                            )
                        )
                    }
                }
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().background(Ink).padding(padding),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                item { Header() }
                when (tab) {
                    0 -> {
                        item { HeroTitle() }
                        item { ConsoleCard(
                            onScan = { dialog = ActiveDialog.SCAN },
                            onManual = { dialog = ActiveDialog.MANUAL_IP }
                        ) }
                        item { QuickActions(
                            onPhone = { filePicker.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream", "*/*")) },
                            onUrl = { dialog = ActiveDialog.DIRECT_URL }
                        ) }
                        item { TransferOverview() }
                        item { TipCard() }
                    }
                    1 -> {
                        item { PageTitle("Transfers", "Track every package sent to your console.") }
                        item { EmptyState(Icons.Rounded.SwapHoriz, "Nothing is moving yet", "Your active and completed transfers will appear here.") }
                    }
                    2 -> {
                        item { PageTitle("Your files", "Choose a package stored on your Android device.") }
                        item { ActionCard(
                            modifier = Modifier.fillMaxWidth().height(150.dp),
                            icon = Icons.Rounded.FolderOpen,
                            title = "Browse phone storage",
                            subtitle = selectedFile ?: "Select a PKG file to prepare it",
                            accent = Red,
                            onClick = { filePicker.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream", "*/*")) }
                        ) }
                        item { TipCard() }
                    }
                    else -> {
                        item { PageTitle("Settings", "Tune your XP-TRANSFER experience.") }
                        item { SettingsCard() }
                        item { AboutCard() }
                    }
                }
            }
        }
    }

    when (dialog) {
        ActiveDialog.SCAN -> InfoDialog(
            title = "PS4 discovery",
            message = "Automatic discovery will scan your local Wi-Fi network for a compatible Remote Package Installer service. The network engine is being added in the next development phase.",
            confirm = { dialog = null },
            confirmLabel = "Got it",
            dismiss = { dialog = null }
        )
        ActiveDialog.MANUAL_IP -> EntryDialog(
            title = "Connect using IP",
            label = "PS4 IP address",
            value = manualIp,
            onValue = { manualIp = it },
            placeholder = "192.168.1.100",
            confirmLabel = "Save address",
            onConfirm = {
                dialog = null
                Toast.makeText(context, "Address saved for the connection phase.", Toast.LENGTH_LONG).show()
            },
            onDismiss = { dialog = null }
        )
        ActiveDialog.DIRECT_URL -> EntryDialog(
            title = "Add package URL",
            label = "Direct download link",
            value = directUrl,
            onValue = { directUrl = it },
            placeholder = "https://example.com/game.pkg",
            confirmLabel = "Save link",
            onConfirm = {
                dialog = null
                Toast.makeText(context, "Link saved for the transfer phase.", Toast.LENGTH_LONG).show()
            },
            onDismiss = { dialog = null }
        )
        null -> Unit
    }
}

@Composable
private fun Header() {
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
private fun ConsoleCard(onScan: () -> Unit, onManual: () -> Unit) {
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
private fun StatusPill(text: String) {
    Surface(color = Color(0xFF30251B), shape = RoundedCornerShape(50)) {
        Text(text, color = Color(0xFFFFC078), fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
    }
}

@Composable
private fun QuickActions(onPhone: () -> Unit, onUrl: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
        SectionHeading("START TRANSFER", "Choose a source")
        Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            ActionCard(Modifier.weight(1f).height(132.dp), Icons.Rounded.FolderOpen, "Phone storage", "Select PKG files", Red, onPhone)
            ActionCard(Modifier.weight(1f).height(132.dp), Icons.Rounded.Link, "Direct URL", "Paste a file link", Color(0xFFB9BEC7), onUrl)
        }
    }
}

@Composable
private fun ActionCard(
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
private fun TransferOverview() {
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

@Composable
private fun TipCard() {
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
private fun PageTitle(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, color = Silver, fontSize = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp)
        Text(subtitle, color = Muted, fontSize = 13.sp)
    }
}

@Composable
private fun EmptyState(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String) {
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
private fun SettingsCard() {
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
private fun SettingRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, value: String) {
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
private fun AboutCard() {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color(0xFF1D1719)).border(1.dp, Color(0xFF42252B), RoundedCornerShape(20.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text("BUILT FOR YOUR LOCAL NETWORK", color = Color(0xFFFF7782), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
        Text("XP-TRANSFER is being developed to send your own PKG files from Android to a compatible PS4 installation service.", color = Color(0xFFC9B9BC), fontSize = 12.sp, lineHeight = 18.sp)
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

@Composable
private fun InfoDialog(title: String, message: String, confirm: () -> Unit, confirmLabel: String, dismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = dismiss,
        containerColor = Panel,
        title = { Text(title, color = Silver, fontWeight = FontWeight.Bold) },
        text = { Text(message, color = Muted, fontSize = 13.sp, lineHeight = 19.sp) },
        confirmButton = { TextButton(onClick = confirm) { Text(confirmLabel, color = Red) } }
    )
}

@Composable
private fun EntryDialog(
    title: String, label: String, value: String, onValue: (String) -> Unit,
    placeholder: String, confirmLabel: String, onConfirm: () -> Unit, onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Panel,
        title = { Text(title, color = Silver, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(label, color = Muted, fontSize = 11.sp)
                OutlinedTextField(
                    value = value, onValueChange = onValue,
                    placeholder = { Text(placeholder, color = Muted) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Red, unfocusedBorderColor = Line,
                        focusedTextColor = Silver, unfocusedTextColor = Silver,
                        cursorColor = Red
                    )
                )
            }
        },
        confirmButton = { TextButton(onClick = onConfirm, enabled = value.isNotBlank()) { Text(confirmLabel, color = Red) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = Muted) } }
    )
}

@Preview(showBackground = true)
@Composable
private fun XPTransferPreview() { XPTransferApp() }
