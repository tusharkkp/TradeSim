package com.mit.tradesim

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.mit.tradesim.core.network.NetworkConfig
import com.mit.tradesim.ui.theme.TradeSimTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Initialize dynamic network config for physical device Wi-Fi connection
        NetworkConfig.init(applicationContext)

        // Initialize Firebase Auth Manager
        com.mit.tradesim.core.auth.AuthManager.init()

        enableEdgeToEdge()
        setContent {
            TradeSimTheme(darkTheme = true) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    TradeSimNavApp()
                }
            }
        }
    }
}
