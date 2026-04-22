package com.example.main.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.main.statemgmt.AppViewModel
import com.example.main.statemgmt.ConnectionState

/**
 * Screen to configure the ESP32 LED settings.
 * Replaces the old Graph screen.
 */
@Composable
fun ConfigScreen(viewModel: AppViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    
    var ledOn by remember { mutableStateOf(false) }
    var blinking by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Text("ESP32 LED Control", style = MaterialTheme.typography.headlineSmall)

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("LED Power (H/L)")
                    Switch(
                        checked = ledOn,
                        onCheckedChange = { 
                            ledOn = it
                            viewModel.sendLedConfig(ledOn, blinking)
                        },
                        enabled = uiState.connectionState == ConnectionState.Connected
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Blinking Mode")
                    Switch(
                        checked = blinking,
                        onCheckedChange = { 
                            blinking = it
                            viewModel.sendLedConfig(ledOn, blinking)
                        },
                        enabled = uiState.connectionState == ConnectionState.Connected && ledOn
                    )
                }
            }
        }

        if (uiState.connectionState != ConnectionState.Connected) {
            Text(
                "Please connect to a device to control the LED.",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }

        Spacer(modifier = Modifier.weight(1f))
        
        Text(
            text = "Status from ESP32:",
            style = MaterialTheme.typography.labelLarge
        )
        Text(
            text = uiState.lastReceivedData?.ledstatus ?: "Waiting for data...",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary
        )
    }
}
