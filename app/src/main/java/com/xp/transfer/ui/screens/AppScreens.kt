package com.xp.transfer.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xp.transfer.ui.components.*
import com.xp.transfer.ui.theme.*

@Composable
fun HomeScreen(onScan: () -> Unit, onManual: () -> Unit, onPhone: () -> Unit, onUrl: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        HeroTitle()
        ConsoleCard(onScan = onScan, onManual = onManual)
        QuickActions(onPhone = onPhone, onUrl = onUrl)
        TransferOverview()
        TipCard()
    }
}

@Composable
fun TransfersScreen() {
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        PageTitle("Transfers", "Track every package sent to your console.")
        EmptyState(Icons.Rounded.SwapHoriz, "Nothing is moving yet", "Your active and completed transfers will appear here.")
    }
}

@Composable
fun FilesScreen(selectedFile: String?, onBrowse: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        PageTitle("Your files", "Choose a package stored on your Android device.")
        ActionCard(
            modifier = Modifier.fillMaxWidth().height(150.dp),
            icon = Icons.Rounded.FolderOpen,
            title = "Browse phone storage",
            subtitle = selectedFile ?: "Select a PKG file to prepare it",
            accent = Red,
            onClick = onBrowse
        )
        TipCard()
    }
}

@Composable
fun SettingsScreen() {
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        PageTitle("Settings", "Tune your XP-TRANSFER experience.")
        SettingsCard()
        AboutCard()
    }
}
