package com.example.main.repositories

import android.content.Context
import com.example.main.statemgmt.DiscoveredDevice
import com.example.main.statemgmt.Esp32Command
import com.juul.kable.*
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

/**
 * The BleRepository handles Bluetooth Low Energy communication using the Kable library.
 */
@OptIn(ExperimentalUuidApi::class)
class BleRepository(private val context: Context) {

    private val serviceUuid = Uuid.parse("0000ffe0-0000-1000-8000-00805f9b34fb")
    private val characteristicUuid = Uuid.parse("0000ffe1-0000-1000-8000-00805f9b34fb")
    private val bleCharacteristic = characteristicOf(serviceUuid, characteristicUuid)

    // 1. Setup the Scanner
    private val scanner = Scanner {
        filters {
            match {
                services = listOf(serviceUuid)
            }
        }
    }

    /**
     * A Flow that emits discovered BLE devices during a scan.
     */
    val advertisements: Flow<DiscoveredDevice> = scanner.advertisements
        .map { adv -> DiscoveredDevice(adv.name ?: "Unknown Device", adv.address) }

    private var activePeripheral: Peripheral? = null

    /**
     * Connects to a device and returns a Flow of incoming data (Notifications).
     */
    suspend fun connect(address: String): Flow<String> {
        // Create a peripheral instance using the builder function (not an extension)
        val p = Peripheral(address) {
            onServicesDiscovered {
                requestMtu(512)
            }
        }
        activePeripheral = p
        
        // Establish the connection
        p.connect()
        
        // Return a flow that observes the characteristic for data from the ESP32
        return p.observe(bleCharacteristic)
            .map { bytes -> String(bytes) }
    }

    /**
     * Returns the current connection state of the peripheral.
     */
    fun state(): Flow<State>? = activePeripheral?.state

    /**
     * Disconnects from the current device.
     */
    suspend fun disconnect() {
        activePeripheral?.disconnect()
        activePeripheral = null
    }

    /**
     * Sends a command (LED status) to the ESP32.
     */
    suspend fun sendCommand(command: Esp32Command) {
        val jsonString = Json.encodeToString(command)
        activePeripheral?.write(
            bleCharacteristic,
            jsonString.toByteArray(),
            WriteType.WithResponse
        )
    }
}
