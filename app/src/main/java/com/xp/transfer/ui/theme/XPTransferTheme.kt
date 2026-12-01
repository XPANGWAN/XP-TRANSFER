package com.xp.transfer.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Ink = Color(0xFF0B0C0F)
val Panel = Color(0xFF15171C)
val Raised = Color(0xFF1C1F25)
val Line = Color(0xFF2A2D34)
val Red = Color(0xFFE32636)
val Silver = Color(0xFFE8E9EC)
val Muted = Color(0xFF9297A1)

@Composable
fun XPTransferTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Ink,
            surface = Panel,
            primary = Red,
            onBackground = Silver,
            onSurface = Silver,
            secondary = Color(0xFFB9BEC7)
        ),
        content = content
    )
}
