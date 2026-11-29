package com.embasic.rgbstudio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import android.os.Build

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("EMBASIC RGB Studio", style = MaterialTheme.typography.headlineMedium)
                        Text("TUR 001 · v0.1.0-dev")
                        Text("Model: ${Build.MODEL} / ${Build.DEVICE}")
                        Text("Donanım doğrulanmadı / Hardware unverified")
                        Text("Bu başlangıç sürümü fiziksel LED komutu göndermez. / No physical LED commands in this scaffold.")
                        Button(onClick = {}, enabled = false) { Text("LED kontrolü / LED control") }
                    }
                }
            }
        }
    }
}
