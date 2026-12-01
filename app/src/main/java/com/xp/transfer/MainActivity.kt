package com.xp.transfer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent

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
