package com.example.main.statemgmt

import kotlinx.serialization.Serializable

/**
 * Data model for the ESP32 BLE response.
 * ESP32 sends: {"potiArray":[...], "ledstatus":"..."}
 */
@Serializable
data class Esp32Data(
    val potiArray: List<Int> = emptyList(),
    val ledstatus: String = ""
)

/**
 * Data model for sending commands to the ESP32.
 * ESP32 expects: {"LED":"H"/"L", "LEDBlinken":true/false}
 */
@Serializable
data class Esp32Command(
    val LED: String,
    val LEDBlinken: Boolean
)

/**
 * Represent a discovered BLE Device for the selection list.
 */
data class DiscoveredDevice(
    val name: String?,
    val address: String
)

/**
 * 1. UI STATE (Volatile)
 */
data class UiState(
    // BLE Connection State
    val isScanning: Boolean = false,
    val foundDevices: List<DiscoveredDevice> = emptyList(),
    val connectionState: ConnectionState = ConnectionState.Disconnected,
    
    val lastReceivedData: Esp32Data? = null,

    val rawResponse: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

enum class ConnectionState {
    Disconnected, Connecting, Connected, Disconnecting
}

/**
 * 2. PERSISTENT UI STATE (Saved to Disk)
 */
@Serializable
data class PersistantUiState(
    val lastUsedDeviceAddress: String = "",
    val autoConnectEnabled: Boolean = false
)
