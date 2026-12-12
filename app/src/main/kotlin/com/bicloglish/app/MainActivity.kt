package com.bicloglish.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.bicloglish.app.ui.navigation.BicLogLishRoot
import com.bicloglish.app.ui.theme.BicLogLishTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BicLogLishTheme {
                BicLogLishRoot()
            }
        }
    }
}
