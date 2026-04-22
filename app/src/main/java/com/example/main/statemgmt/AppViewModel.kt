package com.example.main.statemgmt

import android.app.Application
import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.example.main.repositories.BleRepository
import com.example.main.ui.screens.Screen
import com.juul.kable.State
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * The Central Control Center (ViewModel) of your App.
 * Now updated to handle BLE communication with the ESP32.
 */
class AppViewModel(application: Application, private val savedStateHandle: SavedStateHandle) : AndroidViewModel(application) {

    private val dataStoreManager = DataStoreManager(application)
    private val bleRepository = BleRepository(application)

    // --- 1. UI STATE (Memory only) ---
    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    // --- 2. PERSISTENT STATE (Disk storage) ---
    val persistantUiState: StateFlow<PersistantUiState> = dataStoreManager.persistantUiState
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = PersistantUiState()
        )

    init {
        /**
         * REACTIVE AUTO-CONNECT LOGIC
         * This block acts like a "Smart Observer." Instead of checking once, it stays active
         * and reacts whenever the environment or settings change.
         */
        viewModelScope.launch {
            // 'combine' is a Logic Sensor. It watches multiple Flow streams simultaneously.
            // Whenever 'persistantUiState' (settings on disk) OR '_uiState' (memory) changes,
            // this block triggers to re-evaluate the situation.
            combine(persistantUiState, _uiState) { persistent, ui ->
                // We bundle the latest values into a Triple to process them together.
                Triple(persistent, ui.foundDevices, ui.connectionState)
            }.collect { (persistent, devices, connState) ->
                
                // STEP 1: The "Should we even try?" check
                // We only proceed if:
                // - The user enabled 'Auto-Connect' in the settings.
                // - We are currently 'Disconnected' (we don't want to interrupt an active connection).
                // - We actually have a 'Last Used Address' saved from a previous manual connection.
                if (persistent.autoConnectEnabled && 
                    connState == ConnectionState.Disconnected &&
                    persistent.lastUsedDeviceAddress.isNotEmpty()
                ) {
                    // STEP 2: The "Is the device already here?" check
                    // We look through the list of devices the scanner has found so far.
                    val targetDevice = devices.find { it.address == persistent.lastUsedDeviceAddress }
                    
                    if (targetDevice != null) {
                        // FOUND IT! Since the device is in our list, we can jump straight to connecting.
                        connectToDevice(targetDevice.address)
                    } else if (!_uiState.value.isScanning) {
                        // NOT FOUND YET. If we want to connect but don't see the device,
                        // we automatically trigger the scanner to go look for it.
                        startScanning()
                    }
                }
            }
        }
    }

    private var scanJob: Job? = null
    private var dataJob: Job? = null

    /**
     * Starts scanning for the ESP32 device.
     */
    fun startScanning() {
        if (_uiState.value.isScanning) return
        
        _uiState.update { it.copy(isScanning = true, foundDevices = emptyList()) }
        
        scanJob = viewModelScope.launch {
            try {
                bleRepository.advertisements.collect { device ->
                    _uiState.update { state ->
                        // Only add if not already in the list
                        if (state.foundDevices.any { it.address == device.address }) state
                        else state.copy(foundDevices = state.foundDevices + device)
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _uiState.update { it.copy(
                    isScanning = false,
                    errorMessage = "Scan failed: Bluetooth might be off (${e.localizedMessage})"
                ) }
            }
        }
    }

    /**
     * Stops the BLE scan.
     */
    fun stopScanning() {
        scanJob?.cancel()
        _uiState.update { it.copy(isScanning = false) }
    }

    /**
     * Connects to the selected device and starts listening for JSON notifications.
     */
    fun connectToDevice(address: String) {
        stopScanning()
        _uiState.update { it.copy(
            connectionState = ConnectionState.Connecting, 
            errorMessage = null,
            foundDevices = emptyList() // Clear found devices to avoid re-triggering auto-connect logic
        ) }
        
        // Save the last used address for convenience
        viewModelScope.launch {
            dataStoreManager.saveLastDeviceAddress(address)
        }

        dataJob = viewModelScope.launch {
            try {
                // 1. Establish connection and get data flow
                val dataFlow = bleRepository.connect(address)
                
                // 2. Observe the connection state to update the UI
                launch {
                    bleRepository.state()?.collect { kableState ->
                        val newState = when (kableState) {
                            is State.Connected -> ConnectionState.Connected
                            is State.Connecting.Bluetooth, 
                            is State.Connecting.Services,
                            is State.Connecting.Observes -> ConnectionState.Connecting
                            is State.Disconnecting -> ConnectionState.Disconnecting
                            else -> ConnectionState.Disconnected
                        }
                        _uiState.update { it.copy(connectionState = newState) }
                    }
                }

                // 3. Process incoming JSON data (Notifications)
                dataFlow.collect { rawJson ->
                    try {
                        val data = Json.decodeFromString<Esp32Data>(rawJson)
                        _uiState.update { state ->
                            state.copy(
                                lastReceivedData = data,
                                rawResponse = rawJson,
                                isLoading = false,
                                errorMessage = null
                            )
                        }
                    } catch (e: Exception) {
                        _uiState.update { it.copy(rawResponse = "Parse Error: $rawJson") }
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _uiState.update { it.copy(
                    connectionState = ConnectionState.Disconnected,
                    errorMessage = "Connection Error: ${e.localizedMessage}",
                    isLoading = false
                )}
            }
        }
    }

    /**
     * Disconnects from the current ESP32.
     */
    fun disconnect() {
        viewModelScope.launch {
            bleRepository.disconnect()
            dataJob?.cancel()
            _uiState.update { it.copy(
                connectionState = ConnectionState.Disconnected,
                lastReceivedData = null
            )}
        }
    }

    /**
     * Toggles the auto-connect feature.
     */
    fun toggleAutoConnect(enabled: Boolean) {
        viewModelScope.launch {
            dataStoreManager.updatePersistantState { it.copy(autoConnectEnabled = enabled) }
        }
    }

    /**
     * Sends a control command (LED config) to the ESP32.
     */
    fun sendLedConfig(on: Boolean, blinking: Boolean) {
        viewModelScope.launch {
            val command = Esp32Command(
                LED = if (on) "H" else "L",
                LEDBlinken = blinking
            )
            try {
                bleRepository.sendCommand(command)
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "Failed to send command: ${e.localizedMessage}") }
            }
        }
    }

    // =========================================================================
    // BOILERPLATE AREA: NAVIGATION HANDLING
    // =========================================================================

    private val savedBackStack: List<Screen>? = savedStateHandle.get<String>("backstack_keys")?.let {
        try { Json.decodeFromString<List<Screen>>(it) } catch (e: Exception) { null }
    }
    
    val backStack = mutableStateListOf<Screen>().apply {
        addAll(savedBackStack ?: listOf(Screen.Home))
    }

    private fun saveBackStack() {
        savedStateHandle["backstack_keys"] = Json.encodeToString(backStack.toList())
    }

    fun navigateTo(screen: Screen) {
        if (backStack.lastOrNull() != screen) {
            backStack.clear()
            backStack.add(screen)
            saveBackStack()
        }
    }

    fun popBackStack() {
        if (backStack.size > 1) {
            backStack.removeLastOrNull()
            saveBackStack()
        }
    }
}
