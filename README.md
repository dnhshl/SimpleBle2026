# 📶 SimpleBle2026 Educational App

Welcome to the **SimpleBle2026** project! This app focuses on **Bluetooth Low Energy (BLE)** communication between an Android device and an ESP32 microcontroller. 

Instead of reading local sensors or fetching data via HTTP, this app uses the **Kable** library to scan for, connect to, and interact with a BLE peripheral in real-time.

## 🎓 The "Discovery" Approach
We continue our **"Reverse Engineering"** approach:
1.  **Explore**: Run the app, grant permissions, and scan for your ESP32. Connect and watch the potentiometer values update in the speedometer.
2.  **Understand**: Trace the data from the ESP32's JSON notifications, through the `BleRepository`, into the `AppViewModel`, and finally onto the UI.
3.  **Modify**: Your goal is to customize the command logic, handle new data fields, and tune the BLE interaction.

---

## 🏗️ Architecture: The BLE Pipeline
We follow a robust 3-layer architecture tailored for reactive BLE communication:

### 1. The Repository (The "Gateway")
*   **Location**: `com.example.main.repositories.BleRepository`
*   **Purpose**: Manages the BLE lifecycle (Scanning, Connecting, Notifying).
*   **Concepts**: 
    *   **Kable**: A Kotlin Multiplatform library for BLE.
    *   **Scanner**: Configured with filters to find specifically the ESP32 via its Service UUID.
    *   **Peripheral**: Represents the connected device and provides Flows for notifications.

### 2. The ViewModel (The "Orchestrator")
*   **Location**: `com.example.main.statemgmt.AppViewModel`
*   **Purpose**: Orchestrates the UI state and background tasks.
*   **Logic**: 
    *   Manages the `scanJob` and `dataJob`.
    *   Updates the UI state whenever new JSON data arrives from the ESP32.
    *   Handles clean disconnection and error reporting (e.g., if Bluetooth is off).

### 3. The UI (The "Dashboard")
*   **Location**: `com.example.main.ui.screens`
*   **Purpose**: Interactive control and visualization.
*   **Key Files**: 
    *   `HomeScreen.kt`: Handle permissions, device scanning, and connection.
    *   `SpeedometerScreen.kt`: Real-time visualization of the ESP32 sensor values using a custom Canvas.
    *   `ConfigScreen.kt`: Send commands (LED status) to the ESP32.

---

## 📈 Key Technologies

### 📶 BLE & Kable
The app uses the **Juul Labs Kable** library. It simplifies the complex Android BLE API into coroutine-friendly `Flow`s.
*   **Services & Characteristics**: Defined in `BleRepository.kt` to match the ESP32 firmware.
*   **Notifications**: The app subscribes to characteristic notifications to receive asynchronous updates.

### 🔄 The Auto-Connect Logic (Reactive Programming)
The app uses a **reactive** approach to handle automatic connections. Instead of checking manually, it "listens" to multiple sources of truth at once using the `combine` operator.

*   **How it works**: The ViewModel watches three streams: the user's settings, the scanner's findings, and the current connection state.
*   **The "Brain"**: If Auto-Connect is enabled and the app is disconnected, it looks for the "Last Used Device" in the list of nearby peripherals.
*   **Discovery**: If the device is found, it connects. If not, it triggers the scanner automatically. This teaches students how to link persistent preferences with real-time hardware data.

---

## 🛠️ Your Tasks

### Task 1: Command Customization (PWM Control)
The app currently sends an `Esp32Command` with basic LED status (High/Low).
1.  **Android Side**: Modify `ConfigScreen.kt` to add a slider (0-255). Update `Esp32Command` in `UiState.kt` to include a `brightness` field.
2.  **ESP32 Side**: Update the firmware to parse this new `brightness` key from the incoming JSON. Use `analogWrite()` (or `ledcWrite`) to control the LED intensity via PWM.

### Task 2: Robustness & Error Handling
Improve the reliability of the communication pipeline.
1.  **Connection Timeout**: Currently, if a device is unreachable, the app might stay in "Connecting" forever. Add a timeout to the `connect()` call in `BleRepository` or `AppViewModel`.
2.  **Bluetooth State**: Test what happens if you turn off Bluetooth mid-scan. How does the `try-catch` in `AppViewModel.startScanning()` handle this?

---

## 📚 Helpful Resources
*   **Kable Documentation**: [Juul Kable GitHub](https://github.com/JuulLabs/kable)
*   **Android BLE Overview**: [Official Documentation](https://developer.android.com/develop/connectivity/bluetooth/ble/ble-overview)

---

## 📁 Project Quick-Link
*   **BLE Logic**: `BleRepository.kt` -> Where the Kable magic happens.
*   **State Management**: `AppViewModel.kt` -> The heart of the application logic.
*   **Data Models**: `UiState.kt` -> Definitions for ESP32 JSON data and commands.
*   **UI Components**: `ui/screens/` -> Compose screens for Home, Speedometer, and Config.

---

## ⚖️ License
This project is licensed under the **MIT License**.
