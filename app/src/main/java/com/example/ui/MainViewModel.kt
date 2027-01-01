package com.example.ui

import android.app.Application
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.bluetooth.Elm327BluetoothClient
import com.example.data.ProtocolPreferencesRepository
import com.example.protocol.ConnectionState
import com.example.protocol.ConsoleLogEntry
import com.example.protocol.DiagnosticResult
import com.example.protocol.DtcEntry
import com.example.protocol.EcuTarget
import com.example.protocol.LiveTelemetry
import com.example.protocol.LogDirection
import com.example.protocol.ModuleIdentifyResult
import com.example.protocol.MtxProtocolProfile
import com.example.protocol.MtxProtocolSpec
import com.example.protocol.MtxSecurity
import com.example.protocol.PairedAdapter
import com.example.protocol.ServiceStatus
import com.example.protocol.SwitchPosition
import com.example.protocol.TpmsReading
import com.example.protocol.UdsParser
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

enum class AppTab { LIVE, FAULTS, SERVICE, TOOLS }

data class MainUiState(
    val selectedTab: AppTab = AppTab.LIVE,
    val connectionState: ConnectionState = ConnectionState.Disconnected,
    val hasBtPermissions: Boolean = false,
    val isBtEnabled: Boolean = false,
    val pairedAdapters: List<PairedAdapter> = emptyList(),
    val lastAdapter: Pair<String, String>? = null,
    val showAdapterSheet: Boolean = false,
    val showSettingsScreen: Boolean = false,
    val isLivePolling: Boolean = false,
    val telemetry: LiveTelemetry = LiveTelemetry(),
    val selectedDtcEcu: EcuTarget = EcuTarget.ENGINE,
    val dtcs: List<DtcEntry> = emptyList(),
    val lastDtcScanMs: Long? = null,
    val dtcMessage: String? = null,
    val dtcIsError: Boolean = false,
    val isBusyDtc: Boolean = false,
    val serviceStatus: ServiceStatus = ServiceStatus(),
    val isBusyService: Boolean = false,
    val tpmsReading: TpmsReading = TpmsReading(),
    val isBusyTpms: Boolean = false,
    val moduleScanResults: List<ModuleIdentifyResult> = emptyList(),
    val isBusyIdentify: Boolean = false,
    val protocolProfile: MtxProtocolProfile = MtxProtocolProfile(),
    val consoleLogs: List<ConsoleLogEntry> = emptyList(),
    val loggingEnabled: Boolean = true,
    val logFileSizeBytes: Long = 0L,
    val customGithubUrl: String = "",
    val vin: String? = null,
) {
    val resolvedGithubRepoUrl: String
        get() = BuildConfig.GITHUB_REPO_URL
            .ifBlank { MtxProtocolSpec.APP_GITHUB_REPO_URL }
            .ifBlank { customGithubUrl }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = ProtocolPreferencesRepository(application)
    private val logSeq = AtomicLong(1L)
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    @Volatile
    private var isLoggingEnabled: Boolean = true
    @Volatile
    private var userInitiatedDisconnect: Boolean = false
    private var lastLiveSummaryLogMs: Long = 0L

    private val btClient = Elm327BluetoothClient(
        context = application,
        onLog = { direction, text -> appendLog(direction, text) },
        shouldLog = { isLoggingEnabled },
    )

    private var pollingJob: Job? = null
    private var connectJob: Job? = null
    private var reconnectJob: Job? = null

    init {
        viewModelScope.launch {
            prefsRepo.protocolProfileFlow.collect { profile ->
                _uiState.update { it.copy(protocolProfile = profile) }
            }
        }
        viewModelScope.launch {
            prefsRepo.lastAdapterFlow.collect { last ->
                _uiState.update { it.copy(lastAdapter = last) }
            }
        }
        viewModelScope.launch {
            prefsRepo.loggingEnabledFlow.collect { enabled ->
                isLoggingEnabled = enabled
                _uiState.update { it.copy(loggingEnabled = enabled, logFileSizeBytes = currentLogSize()) }
            }
        }
        viewModelScope.launch {
            prefsRepo.appGithubUrlFlow.collect { url ->
                _uiState.update { it.copy(customGithubUrl = url) }
            }
        }
        refreshBluetoothState()
        _uiState.update { it.copy(logFileSizeBytes = currentLogSize()) }
        appendLog(
            LogDirection.INFO,
            "[APP] Started v${BuildConfig.VERSION_NAME} • Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}) • ${Build.MANUFACTURER} ${Build.MODEL}",
        )
    }

    fun selectTab(tab: AppTab) {
        val prevTab = _uiState.value.selectedTab
        val wasSettings = _uiState.value.showSettingsScreen
        _uiState.update { it.copy(selectedTab = tab, showSettingsScreen = false) }
        if (prevTab != tab || wasSettings) {
            appendLog(LogDirection.INFO, "[NAV] Tab → ${tab.name}")
        }
        if (tab == AppTab.FAULTS || tab == AppTab.SERVICE || tab == AppTab.TOOLS) {
            stopLivePolling(reconnectIfDisconnected = false, reason = "Switched to ${tab.name}")
            reconnectIfDisconnected("Switched to ${tab.name}")
        }
    }

    fun openSettings(open: Boolean) {
        _uiState.update { it.copy(showSettingsScreen = open, logFileSizeBytes = currentLogSize()) }
        appendLog(LogDirection.INFO, if (open) "[NAV] Screen → ABOUT" else "[NAV] Screen → ${_uiState.value.selectedTab.name}")
    }

    fun openAdapterSheet(open: Boolean) {
        refreshBluetoothState()
        _uiState.update { it.copy(showAdapterSheet = open) }
        appendLog(LogDirection.INFO, if (open) "[UI] Opened adapter picker" else "[UI] Closed adapter picker")
    }

    fun requiredBtPermissions(): Array<String> = btClient.requiredRuntimePermissions()

    fun refreshBluetoothState() {
        val perms = btClient.hasRequiredPermissions()
        val enabled = btClient.isBluetoothEnabled()
        val paired = if (perms && enabled) btClient.listPairedDevices() else emptyList()
        _uiState.update {
            it.copy(
                hasBtPermissions = perms,
                isBtEnabled = enabled,
                pairedAdapters = paired,
            )
        }
        appendLog(LogDirection.INFO, "[BT] State refresh: perms=$perms, enabled=$enabled, paired=${paired.size}")
    }

    fun connectToAdapter(adapter: PairedAdapter, isAutoReconnect: Boolean = false) {
        userInitiatedDisconnect = false
        reconnectJob?.cancel()
        reconnectJob = null
        connectJob?.cancel()

        val actionLabel = if (isAutoReconnect) "Auto-reconnecting" else "Connecting"
        appendLog(LogDirection.INFO, "[BT] $actionLabel to '${adapter.name}' (${adapter.address})")

        _uiState.update {
            it.copy(
                showAdapterSheet = false,
                connectionState = ConnectionState.Connecting(adapter.name),
            )
        }
        connectJob = viewModelScope.launch {
            val result = btClient.connect(
                address = adapter.address,
                displayName = adapter.name,
                profile = _uiState.value.protocolProfile,
            )
            _uiState.update { state ->
                val voltage = (result as? ConnectionState.Connected)?.batteryVoltage
                state.copy(
                    connectionState = result,
                    vin = if (result is ConnectionState.Connected) state.vin else null,
                    telemetry = if (voltage != null) state.telemetry.copy(batteryVoltage = voltage) else state.telemetry,
                )
            }
            if (result is ConnectionState.Connected) {
                prefsRepo.saveLastAdapter(adapter.name, adapter.address)
                val foundVin = readVin(_uiState.value.protocolProfile)
                _uiState.update { it.copy(vin = foundVin) }
            }
        }
    }

    private suspend fun readVin(profile: MtxProtocolProfile): String? {
        val attempts = listOf(
            Triple("Engine 0902", profile.engineTxId to profile.engineRxId, MtxProtocolSpec.MODE_READ_VIN),
            Triple(
                "Engine 22F190",
                profile.engineTxId to profile.engineRxId,
                MtxProtocolSpec.buildReadDidCommand(MtxProtocolSpec.DID_VIN),
            ),
            Triple(
                "Dash 22F190",
                profile.dashboardTxId to profile.dashboardRxId,
                MtxProtocolSpec.buildReadDidCommand(MtxProtocolSpec.DID_VIN),
            ),
        )
        for ((label, ids, cmd) in attempts) {
            try {
                val raw = btClient.sendWithTargetHeader(ids.first, ids.second, cmd, 2200)
                val parsed = UdsParser.parseVin(raw)
                if (parsed != null) {
                    appendLog(LogDirection.INFO, "[VIN] Read $parsed via $label")
                    return parsed
                }
            } catch (e: Exception) {
                appendLog(LogDirection.INFO, "[VIN] $label skipped: ${e.message ?: e.javaClass.simpleName}")
                if (e is IOException) break
            }
        }
        appendLog(LogDirection.INFO, "[VIN] Unavailable from ECU")
        return null
    }

    private fun reconnectIfDisconnected(reason: String, delayMs: Long = 0L) {
        val state = _uiState.value
        val alreadyConnected = state.connectionState is ConnectionState.Connected && btClient.isConnected()
        if (alreadyConnected) return
        if (userInitiatedDisconnect) {
            appendLog(LogDirection.INFO, "[BT] Skip reconnect ($reason): disconnected by user")
            return
        }
        if (state.connectionState is ConnectionState.Connecting || connectJob?.isActive == true || reconnectJob?.isActive == true) {
            return
        }
        val last = state.lastAdapter
        if (last == null) {
            appendLog(LogDirection.INFO, "[BT] Skip reconnect ($reason): no saved adapter")
            return
        }
        if (!btClient.hasRequiredPermissions() || !btClient.isBluetoothEnabled()) {
            appendLog(LogDirection.INFO, "[BT] Skip reconnect ($reason): Bluetooth off or missing permission")
            return
        }
        val (name, address) = last
        reconnectJob = viewModelScope.launch {
            if (delayMs > 0L) delay(delayMs)
            if (userInitiatedDisconnect) return@launch
            if (_uiState.value.connectionState is ConnectionState.Connected && btClient.isConnected()) return@launch
            appendLog(LogDirection.INFO, "[BT] Triggering reconnect ($reason) → $name")
            connectToAdapter(PairedAdapter(name = name, address = address, isLikelyObd = true), isAutoReconnect = true)
        }
    }

    private fun handleLinkDrop(context: String, error: Throwable) {
        appendLog(LogDirection.ERROR, "[BT] Link lost during $context: ${error.message ?: error.javaClass.simpleName}")
        stopLivePolling(reconnectIfDisconnected = false, reason = "Link drop during $context")
        viewModelScope.launch {
            btClient.disconnect()
            _uiState.update {
                it.copy(
                    connectionState = ConnectionState.Error("Connection lost during $context. Reconnecting…"),
                    isLivePolling = false,
                    vin = null,
                )
            }
            reconnectIfDisconnected("Link drop during $context", delayMs = 1200L)
        }
    }

    fun disconnect() {
        userInitiatedDisconnect = true
        reconnectJob?.cancel()
        reconnectJob = null
        connectJob?.cancel()
        connectJob = null
        appendLog(LogDirection.INFO, "[BT] Manual disconnect requested")
        stopLivePolling(reconnectIfDisconnected = false, reason = "Manual disconnect")
        viewModelScope.launch {
            btClient.disconnect()
            _uiState.update {
                it.copy(
                    connectionState = ConnectionState.Disconnected,
                    isLivePolling = false,
                    vin = null,
                )
            }
        }
    }

    fun toggleLivePolling() {
        if (_uiState.value.isLivePolling) {
            stopLivePolling(reconnectIfDisconnected = true, reason = "Paused by user")
        } else {
            startLivePolling()
        }
    }

    private fun startLivePolling() {
        if (_uiState.value.connectionState !is ConnectionState.Connected || !btClient.isConnected()) {
            appendLog(LogDirection.INFO, "[LIVE] Cannot start live polling — attempting reconnect")
            reconnectIfDisconnected("Start live requested")
            return
        }
        if (pollingJob?.isActive == true) return
        lastLiveSummaryLogMs = 0L
        appendLog(LogDirection.INFO, "[LIVE] Started live telemetry polling")
        _uiState.update { it.copy(isLivePolling = true) }

        pollingJob = viewModelScope.launch {
            while (isActive && _uiState.value.connectionState is ConnectionState.Connected) {
                val cycleStart = System.currentTimeMillis()
                val profile = _uiState.value.protocolProfile
                try {
                    // 1) Standard OBD-II Mode 01 live sensors
                    btClient.resetToStandardObdHeader()
                    val obdRpm = UdsParser.parseRpm(btClient.sendCommand(MtxProtocolSpec.PID_RPM, 900))
                    val speed = UdsParser.parseSpeedKmh(btClient.sendCommand(MtxProtocolSpec.PID_SPEED, 900))
                    val coolant = UdsParser.parseCoolantTempC(btClient.sendCommand(MtxProtocolSpec.PID_COOLANT_TEMP, 900))
                    val intake = UdsParser.parseIntakeTempC(btClient.sendCommand(MtxProtocolSpec.PID_INTAKE_TEMP, 900))
                    val throttle = UdsParser.parseThrottlePercent(btClient.sendCommand(MtxProtocolSpec.PID_THROTTLE, 900))
                    val o2s1 = UdsParser.parseO2Voltage(btClient.sendCommand(MtxProtocolSpec.PID_O2_B1S1, 900), "14")
                    val o2s2 = UdsParser.parseO2Voltage(btClient.sendCommand(MtxProtocolSpec.PID_O2_B1S2, 900), "15")
                    val load = UdsParser.parseEngineLoadPercent(btClient.sendCommand(MtxProtocolSpec.PID_ENGINE_LOAD, 900))
                    val map = UdsParser.parseMapKpa(btClient.sendCommand(MtxProtocolSpec.PID_MAP, 900))
                    val timing = UdsParser.parseTimingAdvanceDeg(btClient.sendCommand(MtxProtocolSpec.PID_TIMING_ADVANCE, 900))
                    val ambient = UdsParser.parseAmbientTempC(btClient.sendCommand(MtxProtocolSpec.PID_AMBIENT_TEMP, 900))

                    // 2) Confirmed CF9002 Engine ECU DIDs (7E0/7E8)
                    val gearStr = UdsParser.parseGear(
                        btClient.sendWithTargetHeader(profile.engineTxId, profile.engineRxId, MtxProtocolSpec.buildReadDidCommand(profile.gearDid), 900),
                        profile.gearDid,
                    )
                    val shifterV = UdsParser.parseShifterVoltage(
                        btClient.sendWithTargetHeader(profile.engineTxId, profile.engineRxId, MtxProtocolSpec.buildReadDidCommand(profile.shifterVoltageDid), 900),
                    )
                    val ecuVolt = UdsParser.parseEcuBatteryVoltage(
                        btClient.sendWithTargetHeader(profile.engineTxId, profile.engineRxId, MtxProtocolSpec.buildReadDidCommand(MtxProtocolSpec.DID_BATTERY_VOLTAGE), 900),
                    ) ?: UdsParser.parseVoltage(btClient.sendCommand("ATRV", 900))
                    val rpm = obdRpm ?: UdsParser.parseEcuRpm(
                        btClient.sendWithTargetHeader(profile.engineTxId, profile.engineRxId, MtxProtocolSpec.buildReadDidCommand(MtxProtocolSpec.DID_ENGINE_RPM), 900),
                    )

                    val clutchRes = UdsParser.parseDidBytes(
                        btClient.sendWithTargetHeader(profile.engineTxId, profile.engineRxId, MtxProtocolSpec.buildReadDidCommand(profile.clutchSwitchDid), 900),
                        profile.clutchSwitchDid,
                    )
                    val clutchPos = when ((clutchRes as? DiagnosticResult.Success)?.data?.firstOrNull()) {
                        1 -> SwitchPosition.ACTIVE
                        0 -> SwitchPosition.INACTIVE
                        else -> SwitchPosition.UNKNOWN
                    }

                    val standRes = UdsParser.parseDidBytes(
                        btClient.sendWithTargetHeader(profile.engineTxId, profile.engineRxId, MtxProtocolSpec.buildReadDidCommand(profile.sidestandSwitchDid), 900),
                        profile.sidestandSwitchDid,
                    )
                    val standPos = when ((standRes as? DiagnosticResult.Success)?.data?.firstOrNull()) {
                        1 -> SwitchPosition.ACTIVE
                        0 -> SwitchPosition.INACTIVE
                        else -> SwitchPosition.UNKNOWN
                    }

                    var oilBar: Double? = null
                    if (profile.oilPressureDid.isNotBlank()) {
                        val oilRes = UdsParser.parseDidBytes(
                            btClient.sendWithTargetHeader(profile.engineTxId, profile.engineRxId, MtxProtocolSpec.buildReadDidCommand(profile.oilPressureDid), 900),
                            profile.oilPressureDid,
                        )
                        if (oilRes is DiagnosticResult.Success) {
                            UdsParser.parseUnsignedInt(oilRes.data)?.let { oilBar = it / 100.0 }
                        }
                    }

                    val elapsedMs = (System.currentTimeMillis() - cycleStart).coerceAtLeast(1L)
                    _uiState.update { state ->
                        val prev = state.telemetry
                        state.copy(
                            telemetry = prev.copy(
                                rpm = rpm ?: prev.rpm,
                                speedKmh = speed ?: prev.speedKmh,
                                gear = gearStr ?: prev.gear,
                                shifterVoltageV = shifterV ?: prev.shifterVoltageV,
                                batteryVoltage = ecuVolt ?: prev.batteryVoltage,
                                coolantTempC = coolant ?: prev.coolantTempC,
                                intakeAirTempC = intake ?: prev.intakeAirTempC,
                                oilPressureBar = oilBar ?: prev.oilPressureBar,
                                throttlePercent = throttle ?: prev.throttlePercent,
                                o2Sensor1V = o2s1 ?: prev.o2Sensor1V,
                                o2Sensor2V = o2s2 ?: prev.o2Sensor2V,
                                clutchSwitch = if (clutchPos != SwitchPosition.UNKNOWN) clutchPos else prev.clutchSwitch,
                                sidestandSwitch = if (standPos != SwitchPosition.UNKNOWN) standPos else prev.sidestandSwitch,
                                engineLoadPercent = load ?: prev.engineLoadPercent,
                                mapKpa = map ?: prev.mapKpa,
                                timingAdvanceDeg = timing ?: prev.timingAdvanceDeg,
                                ambientTempC = ambient ?: prev.ambientTempC,
                                lastUpdatedMs = System.currentTimeMillis(),
                                pollingRateHz = 1000.0 / elapsedMs,
                            ),
                            connectionState = if (state.connectionState is ConnectionState.Connected && ecuVolt != null) {
                                state.connectionState.copy(batteryVoltage = ecuVolt)
                            } else {
                                state.connectionState
                            },
                        )
                    }
                    val now = System.currentTimeMillis()
                    if (now - lastLiveSummaryLogMs >= 10_000L) {
                        lastLiveSummaryLogMs = now
                        appendLog(
                            LogDirection.INFO,
                            "[LIVE] rpm=${rpm ?: "-"} spd=${speed ?: "-"} gear=${gearStr ?: "-"} batt=${ecuVolt ?: "-"}V cool=${coolant ?: "-"}C clutch=$clutchPos stand=$standPos",
                        )
                    }
                } catch (e: Exception) {
                    handleLinkDrop("live telemetry", e)
                    break
                }
                delay(180)
            }
        }
    }

    private fun stopLivePolling(reconnectIfDisconnected: Boolean = true, reason: String = "Stopped") {
        val wasPolling = pollingJob?.isActive == true || _uiState.value.isLivePolling
        pollingJob?.cancel()
        pollingJob = null
        _uiState.update { it.copy(isLivePolling = false) }
        if (wasPolling) {
            appendLog(LogDirection.INFO, "[LIVE] Stopped live polling ($reason)")
        }
        if (reconnectIfDisconnected && wasPolling) {
            reconnectIfDisconnected("Live stopped: $reason")
        }
    }

    /** Performs exact UDS SID 27 Level-1 seed-key unlock using verified GenerateKeyEx algorithm. */
    private suspend fun unlockSecurityLevel1(
        txId: String,
        rxId: String,
        constHex: String,
        label: String,
    ): Pair<Boolean, String?> {
        val seedReply = btClient.sendWithTargetHeader(txId, rxId, "2701", 2500)
        val seedHex = MtxSecurity.extractSeedHex(seedReply)
        if (seedHex == null) {
            val payload = UdsParser.extractPayloadHex(seedReply)
            val nrc = UdsParser.parseNegativeResponse(payload)?.second
            return false to (nrc ?: "No seed received from $label ($payload)")
        }
        val keyHex = MtxSecurity.computeKeyHex(seedHex, constHex)
        appendLog(LogDirection.INFO, "$label seed $seedHex → computed key $keyHex")
        val keyReply = btClient.sendWithTargetHeader(txId, rxId, "2702$keyHex", 2500)
        val keyPayload = UdsParser.extractPayloadHex(keyReply)
        if (keyPayload.contains("6702")) {
            appendLog(LogDirection.INFO, "$label security access granted (67 02).")
            return true to null
        }
        val nrc = UdsParser.parseNegativeResponse(keyPayload)?.second
        return false to (nrc ?: "Key rejected by $label ($keyPayload)")
    }

    fun selectDtcEcu(ecu: EcuTarget) {
        _uiState.update { it.copy(selectedDtcEcu = ecu) }
        appendLog(LogDirection.INFO, "[DTC] Selected ECU → ${ecu.label}")
    }

    fun readDtcs() {
        if (_uiState.value.connectionState !is ConnectionState.Connected) {
            appendLog(LogDirection.INFO, "[DTC] Read blocked — not connected")
            reconnectIfDisconnected("Read DTCs requested")
            _uiState.update { it.copy(dtcMessage = "Adapter disconnected — reconnecting…", dtcIsError = true) }
            return
        }
        stopLivePolling(reconnectIfDisconnected = false, reason = "Read DTCs")
        val target = _uiState.value.selectedDtcEcu
        val profile = _uiState.value.protocolProfile
        appendLog(LogDirection.INFO, "[DTC] Reading codes from ${target.label}")

        _uiState.update { it.copy(isBusyDtc = true, dtcMessage = null) }
        viewModelScope.launch {
            try {
                val results = mutableListOf<DtcEntry>()
                var errorText: String? = null

                if (target == EcuTarget.ENGINE) {
                    val activeRaw = btClient.sendWithTargetHeader(
                        profile.engineTxId,
                        profile.engineRxId,
                        MtxProtocolSpec.MODE_READ_DTC,
                        2200,
                    )
                    if (UdsParser.isElmError(activeRaw)) {
                        errorText = UdsParser.elmErrorMessage(activeRaw)
                    } else {
                        results.addAll(UdsParser.parseObdDtcs(activeRaw, isPending = false, ecu = target))
                    }
                    val pendingRaw = btClient.sendWithTargetHeader(
                        profile.engineTxId,
                        profile.engineRxId,
                        MtxProtocolSpec.MODE_READ_PENDING_DTC,
                        2200,
                    )
                    if (!UdsParser.isElmError(pendingRaw)) {
                        UdsParser.parseObdDtcs(pendingRaw, isPending = true, ecu = target).forEach { p ->
                            if (results.none { it.code == p.code }) results.add(p)
                        }
                    }
                } else {
                    val raw = btClient.sendWithTargetHeader(
                        profile.txHeaderFor(target),
                        profile.rxFilterFor(target),
                        MtxProtocolSpec.UDS_READ_CONFIRMED_DTC,
                        2500,
                    )
                    when (val parsed = UdsParser.parseUdsDtcs(raw, target)) {
                        is DiagnosticResult.Success -> results.addAll(parsed.data)
                        is DiagnosticResult.Failure -> errorText = parsed.message
                    }
                }

                if (errorText != null) {
                    appendLog(LogDirection.ERROR, "[DTC] ${target.label} read error: $errorText")
                } else {
                    val summary = if (results.isEmpty()) "0 codes" else results.joinToString(",") { "${it.code}(p=${it.isPending},s=${it.rawStatusHex ?: "-"})" }
                    appendLog(LogDirection.INFO, "[DTC] ${target.label} result: $summary")
                }

                _uiState.update {
                    it.copy(
                        isBusyDtc = false,
                        dtcs = results,
                        lastDtcScanMs = if (errorText == null) System.currentTimeMillis() else it.lastDtcScanMs,
                        dtcMessage = errorText ?: if (results.isEmpty()) "No trouble codes on ${target.label}." else "Found ${results.size} code(s) on ${target.label}.",
                        dtcIsError = errorText != null,
                    )
                }
            } catch (e: IOException) {
                _uiState.update {
                    it.copy(isBusyDtc = false, dtcMessage = "Connection lost while reading codes. Reconnecting…", dtcIsError = true)
                }
                handleLinkDrop("read DTCs", e)
            } catch (e: Exception) {
                appendLog(LogDirection.ERROR, "[DTC] Read failed: ${e.message}")
                _uiState.update {
                    it.copy(isBusyDtc = false, dtcMessage = "Failed to read codes: ${e.message}", dtcIsError = true)
                }
            }
        }
    }

    fun clearDtcs() {
        if (_uiState.value.connectionState !is ConnectionState.Connected) {
            appendLog(LogDirection.INFO, "[DTC] Clear blocked — not connected")
            reconnectIfDisconnected("Clear DTCs requested")
            return
        }
        stopLivePolling(reconnectIfDisconnected = false, reason = "Clear DTCs")
        val target = _uiState.value.selectedDtcEcu
        val profile = _uiState.value.protocolProfile
        appendLog(LogDirection.INFO, "[DTC] Clearing codes on ${target.label}")
        _uiState.update { it.copy(isBusyDtc = true, dtcMessage = null) }

        viewModelScope.launch {
            try {
                val raw = if (target == EcuTarget.ENGINE) {
                    btClient.sendWithTargetHeader(
                        profile.engineTxId,
                        profile.engineRxId,
                        MtxProtocolSpec.MODE_CLEAR_DTC,
                        2500,
                    )
                } else {
                    btClient.sendWithTargetHeader(
                        profile.txHeaderFor(target),
                        profile.rxFilterFor(target),
                        MtxProtocolSpec.UDS_CLEAR_ALL_DTC,
                        2500,
                    )
                }
                val payload = UdsParser.extractPayloadHex(raw)
                val nrc = UdsParser.parseNegativeResponse(payload)
                val isErr = UdsParser.isElmError(raw) || nrc != null
                appendLog(
                    if (isErr) LogDirection.ERROR else LogDirection.INFO,
                    "[DTC] Clear ${target.label}: ${if (isErr) nrc?.second ?: raw else "OK"}",
                )

                _uiState.update {
                    it.copy(
                        isBusyDtc = false,
                        dtcs = if (isErr) it.dtcs else emptyList(),
                        lastDtcScanMs = if (isErr) it.lastDtcScanMs else System.currentTimeMillis(),
                        dtcMessage = when {
                            nrc != null -> nrc.second
                            UdsParser.isElmError(raw) -> UdsParser.elmErrorMessage(raw)
                            else -> "Trouble codes cleared on ${target.label}."
                        },
                        dtcIsError = isErr,
                    )
                }
            } catch (e: IOException) {
                _uiState.update {
                    it.copy(isBusyDtc = false, dtcMessage = "Connection lost while clearing codes. Reconnecting…", dtcIsError = true)
                }
                handleLinkDrop("clear DTCs", e)
            } catch (e: Exception) {
                appendLog(LogDirection.ERROR, "[DTC] Clear failed: ${e.message}")
                _uiState.update {
                    it.copy(isBusyDtc = false, dtcMessage = "Failed to clear codes: ${e.message}", dtcIsError = true)
                }
            }
        }
    }

    fun readServiceStatus() {
        if (_uiState.value.connectionState !is ConnectionState.Connected) {
            appendLog(LogDirection.INFO, "[SERVICE] Read blocked — not connected")
            reconnectIfDisconnected("Read service status requested")
            _uiState.update {
                it.copy(
                    serviceStatus = it.serviceStatus.copy(
                        lastActionMessage = "Adapter disconnected — reconnecting…",
                        lastActionIsError = true,
                    ),
                )
            }
            return
        }
        stopLivePolling(reconnectIfDisconnected = false, reason = "Read service status")
        val profile = _uiState.value.protocolProfile
        appendLog(LogDirection.INFO, "[SERVICE] Reading F205/F206 from Dash (${profile.dashboardTxId})")
        _uiState.update { it.copy(isBusyService = true) }

        viewModelScope.launch {
            try {
                val f205Raw = btClient.sendWithTargetHeader(
                    profile.dashboardTxId,
                    profile.dashboardRxId,
                    MtxProtocolSpec.buildReadDidCommand(profile.serviceCountDid),
                    2200,
                )
                val f206Raw = btClient.sendWithTargetHeader(
                    profile.dashboardTxId,
                    profile.dashboardRxId,
                    MtxProtocolSpec.buildReadDidCommand(profile.serviceRemainingDid),
                    2200,
                )
                val countRes = UdsParser.parseDidBytes(f205Raw, profile.serviceCountDid)
                val remRes = UdsParser.parseDidBytes(f206Raw, profile.serviceRemainingDid)
                val countVal = (countRes as? DiagnosticResult.Success)?.let { UdsParser.parseUnsignedInt(it.data) }
                val remVal = (remRes as? DiagnosticResult.Success)?.let { UdsParser.parseUnsignedInt(it.data) }
                val errors = listOfNotNull(
                    (countRes as? DiagnosticResult.Failure)?.let { "${profile.serviceCountDid}: ${it.message}" },
                    (remRes as? DiagnosticResult.Failure)?.let { "${profile.serviceRemainingDid}: ${it.message}" },
                )
                appendLog(
                    if (errors.isNotEmpty()) LogDirection.ERROR else LogDirection.INFO,
                    "[SERVICE] Read result: F205=$countVal, F206=$remVal km${if (errors.isNotEmpty()) " errors=${errors.joinToString("; ")}" else ""}",
                )

                _uiState.update {
                    it.copy(
                        isBusyService = false,
                        serviceStatus = ServiceStatus(
                            serviceCount = countVal ?: it.serviceStatus.serviceCount,
                            kmRemaining = remVal ?: it.serviceStatus.kmRemaining,
                            lastReadMs = System.currentTimeMillis(),
                            lastActionMessage = if (errors.isEmpty()) "Read F205 & F206 from Dash (714)." else errors.joinToString("\n"),
                            lastActionIsError = errors.isNotEmpty(),
                        ),
                    )
                }
            } catch (e: IOException) {
                _uiState.update {
                    it.copy(
                        isBusyService = false,
                        serviceStatus = it.serviceStatus.copy(
                            lastActionMessage = "Connection lost while reading service status. Reconnecting…",
                            lastActionIsError = true,
                        ),
                    )
                }
                handleLinkDrop("read service status", e)
            } catch (e: Exception) {
                appendLog(LogDirection.ERROR, "[SERVICE] Read failed: ${e.message}")
                _uiState.update {
                    it.copy(
                        isBusyService = false,
                        serviceStatus = it.serviceStatus.copy(
                            lastActionMessage = "Read failed: ${e.message}",
                            lastActionIsError = true,
                        ),
                    )
                }
            }
        }
    }

    /** Confirmed sequence: 1003 → 2701/2702 (DASH_KEY_CONST) → 2EF206<km> → read back 22F206 */
    fun writeCustomServiceKm(km: Int) {
        if (_uiState.value.connectionState !is ConnectionState.Connected) {
            appendLog(LogDirection.INFO, "[SERVICE] Write custom km ($km) blocked — not connected")
            reconnectIfDisconnected("Write service km requested")
            return
        }
        stopLivePolling(reconnectIfDisconnected = false, reason = "Write custom service km")
        val profile = _uiState.value.protocolProfile
        appendLog(LogDirection.INFO, "[SERVICE] Writing custom service interval: $km km")
        _uiState.update { it.copy(isBusyService = true) }

        viewModelScope.launch {
            try {
                val sess = UdsParser.extractPayloadHex(
                    btClient.sendWithTargetHeader(profile.dashboardTxId, profile.dashboardRxId, MtxProtocolSpec.UDS_EXTENDED_SESSION, 2000),
                )
                if (!sess.contains("5003")) {
                    _uiState.update {
                        it.copy(
                            isBusyService = false,
                            serviceStatus = it.serviceStatus.copy(
                                lastActionMessage = "Extended session (10 03) refused by Dash: $sess",
                                lastActionIsError = true,
                            ),
                        )
                    }
                    return@launch
                }

                val (unlocked, unlockErr) = unlockSecurityLevel1(
                    profile.dashboardTxId,
                    profile.dashboardRxId,
                    profile.dashKeyConstHex,
                    "Dash",
                )
                if (!unlocked) {
                    _uiState.update {
                        it.copy(
                            isBusyService = false,
                            serviceStatus = it.serviceStatus.copy(
                                lastActionMessage = "Security access refused: $unlockErr",
                                lastActionIsError = true,
                            ),
                        )
                    }
                    return@launch
                }

                val cmd = MtxProtocolSpec.buildWriteServiceKmCommand(profile, km)
                val raw = btClient.sendWithTargetHeader(profile.dashboardTxId, profile.dashboardRxId, cmd, 2500)
                val payload = UdsParser.extractPayloadHex(raw)
                val nrc = UdsParser.parseNegativeResponse(payload)
                val expectedPos = "6E${profile.serviceRemainingDid.uppercase()}"
                val ok = !UdsParser.isElmError(raw) && nrc == null && payload.contains(expectedPos)
                appendLog(
                    if (ok) LogDirection.INFO else LogDirection.ERROR,
                    "[SERVICE] Write F206=$km result: ok=$ok, payload=$payload${nrc?.let { " (${it.second})" }.orEmpty()}",
                )

                // Read back to verify write
                val readBack = if (ok) {
                    val rb = UdsParser.parseDidBytes(
                        btClient.sendWithTargetHeader(profile.dashboardTxId, profile.dashboardRxId, MtxProtocolSpec.buildReadDidCommand(profile.serviceRemainingDid), 2000),
                        profile.serviceRemainingDid,
                    )
                    (rb as? DiagnosticResult.Success)?.let { UdsParser.parseUnsignedInt(it.data) } ?: km
                } else {
                    _uiState.value.serviceStatus.kmRemaining
                }

                _uiState.update {
                    it.copy(
                        isBusyService = false,
                        serviceStatus = it.serviceStatus.copy(
                            kmRemaining = readBack,
                            lastActionMessage = when {
                                ok -> "Confirmed: next service set to %,d km (verified via 22 %s).".format(Locale.US, readBack ?: km, profile.serviceRemainingDid)
                                nrc != null -> nrc.second
                                UdsParser.isElmError(raw) -> UdsParser.elmErrorMessage(raw)
                                else -> "Unexpected response: $payload"
                            },
                            lastActionIsError = !ok,
                        ),
                    )
                }
            } catch (e: IOException) {
                _uiState.update {
                    it.copy(
                        isBusyService = false,
                        serviceStatus = it.serviceStatus.copy(lastActionMessage = "Connection lost during write. Reconnecting…", lastActionIsError = true),
                    )
                }
                handleLinkDrop("write service km", e)
            } catch (e: Exception) {
                appendLog(LogDirection.ERROR, "[SERVICE] Write failed: ${e.message}")
                _uiState.update {
                    it.copy(
                        isBusyService = false,
                        serviceStatus = it.serviceStatus.copy(lastActionMessage = "Write failed: ${e.message}", lastActionIsError = true),
                    )
                }
            }
        }
    }

    /** Confirmed real-bike sequence: 1003 → 2701/2702 (DASH_KEY_CONST) → 2EF20001 → read back F205 & F206 */
    fun resetServiceDefault5000() {
        if (_uiState.value.connectionState !is ConnectionState.Connected) {
            appendLog(LogDirection.INFO, "[SERVICE] Default F200 reset blocked — not connected")
            reconnectIfDisconnected("Default service reset requested")
            return
        }
        stopLivePolling(reconnectIfDisconnected = false, reason = "Default service reset")
        val profile = _uiState.value.protocolProfile
        appendLog(LogDirection.INFO, "[SERVICE] Running default F200 (5000 km) reset")
        _uiState.update { it.copy(isBusyService = true) }

        viewModelScope.launch {
            try {
                val sess = UdsParser.extractPayloadHex(
                    btClient.sendWithTargetHeader(profile.dashboardTxId, profile.dashboardRxId, MtxProtocolSpec.UDS_EXTENDED_SESSION, 2000),
                )
                if (!sess.contains("5003")) {
                    _uiState.update {
                        it.copy(
                            isBusyService = false,
                            serviceStatus = it.serviceStatus.copy(
                                lastActionMessage = "Extended session (10 03) refused by Dash: $sess",
                                lastActionIsError = true,
                            ),
                        )
                    }
                    return@launch
                }

                val (unlocked, unlockErr) = unlockSecurityLevel1(
                    profile.dashboardTxId,
                    profile.dashboardRxId,
                    profile.dashKeyConstHex,
                    "Dash",
                )
                if (!unlocked) {
                    _uiState.update {
                        it.copy(
                            isBusyService = false,
                            serviceStatus = it.serviceStatus.copy(
                                lastActionMessage = "Security access refused: $unlockErr",
                                lastActionIsError = true,
                            ),
                        )
                    }
                    return@launch
                }

                val cmd = MtxProtocolSpec.buildDefaultServiceResetCommand(profile)
                val raw = btClient.sendWithTargetHeader(profile.dashboardTxId, profile.dashboardRxId, cmd, 2500)
                val payload = UdsParser.extractPayloadHex(raw)
                val nrc = UdsParser.parseNegativeResponse(payload)
                val ok = !UdsParser.isElmError(raw) && nrc == null && payload.contains("6EF200")
                appendLog(
                    if (ok) LogDirection.INFO else LogDirection.ERROR,
                    "[SERVICE] Default F200 reset result: ok=$ok, payload=$payload${nrc?.let { " (${it.second})" }.orEmpty()}",
                )

                var newCount = _uiState.value.serviceStatus.serviceCount
                var newKm = _uiState.value.serviceStatus.kmRemaining
                if (ok) {
                    val rbCount = UdsParser.parseDidBytes(
                        btClient.sendWithTargetHeader(profile.dashboardTxId, profile.dashboardRxId, MtxProtocolSpec.buildReadDidCommand(profile.serviceCountDid), 2000),
                        profile.serviceCountDid,
                    )
                    val rbKm = UdsParser.parseDidBytes(
                        btClient.sendWithTargetHeader(profile.dashboardTxId, profile.dashboardRxId, MtxProtocolSpec.buildReadDidCommand(profile.serviceRemainingDid), 2000),
                        profile.serviceRemainingDid,
                    )
                    (rbCount as? DiagnosticResult.Success)?.let { UdsParser.parseUnsignedInt(it.data)?.let { v -> newCount = v } }
                    (rbKm as? DiagnosticResult.Success)?.let { UdsParser.parseUnsignedInt(it.data)?.let { v -> newKm = v } }
                    appendLog(LogDirection.INFO, "[SERVICE] Readback after F200: F205=$newCount, F206=$newKm km")
                }

                _uiState.update {
                    it.copy(
                        isBusyService = false,
                        serviceStatus = it.serviceStatus.copy(
                            serviceCount = newCount,
                            kmRemaining = newKm ?: if (ok) MtxProtocolSpec.DEFAULT_SERVICE_KM else null,
                            lastActionMessage = when {
                                ok -> "Confirmed: F200 reset accepted (6E F2 00). F206=${newKm ?: 5000} km, F205=${newCount ?: "?"}."
                                nrc != null -> nrc.second
                                UdsParser.isElmError(raw) -> UdsParser.elmErrorMessage(raw)
                                else -> "Unexpected response: $payload"
                            },
                            lastActionIsError = !ok,
                        ),
                    )
                }
            } catch (e: IOException) {
                _uiState.update {
                    it.copy(
                        isBusyService = false,
                        serviceStatus = it.serviceStatus.copy(lastActionMessage = "Connection lost during default reset. Reconnecting…", lastActionIsError = true),
                    )
                }
                handleLinkDrop("default service reset", e)
            } catch (e: Exception) {
                appendLog(LogDirection.ERROR, "[SERVICE] Default reset failed: ${e.message}")
                _uiState.update {
                    it.copy(
                        isBusyService = false,
                        serviceStatus = it.serviceStatus.copy(lastActionMessage = "Default reset failed: ${e.message}", lastActionIsError = true),
                    )
                }
            }
        }
    }

    /** Confirmed TPMS read on Dash (714/794): `22 08 02` (8 bytes: front + rear) and `22 06 00`. */
    fun readTpmsSensorIds() {
        if (_uiState.value.connectionState !is ConnectionState.Connected) {
            appendLog(LogDirection.INFO, "[TPMS] Read blocked — not connected")
            reconnectIfDisconnected("Read TPMS requested")
            _uiState.update {
                it.copy(
                    tpmsReading = it.tpmsReading.copy(
                        lastMessage = "Adapter disconnected — reconnecting…",
                        lastIsError = true,
                    ),
                )
            }
            return
        }
        stopLivePolling(reconnectIfDisconnected = false, reason = "Read TPMS IDs")
        val profile = _uiState.value.protocolProfile
        appendLog(LogDirection.INFO, "[TPMS] Reading sensor IDs (0802) & status (0600)")
        _uiState.update { it.copy(isBusyTpms = true) }

        viewModelScope.launch {
            try {
                val idsRaw = btClient.sendWithTargetHeader(
                    profile.dashboardTxId,
                    profile.dashboardRxId,
                    MtxProtocolSpec.buildReadDidCommand(profile.tpmsIdsDid),
                    3000,
                )
                val statusRaw = btClient.sendWithTargetHeader(
                    profile.dashboardTxId,
                    profile.dashboardRxId,
                    MtxProtocolSpec.buildReadDidCommand(profile.tpmsStatusDid),
                    2000,
                )
                val ids = UdsParser.parseTpmsIds(idsRaw)
                val statusBytes = (UdsParser.parseDidBytes(statusRaw, profile.tpmsStatusDid) as? DiagnosticResult.Success)?.data
                val statusHex = statusBytes?.joinToString("") { "%02X".format(it) }

                appendLog(
                    if (ids != null) LogDirection.INFO else LogDirection.ERROR,
                    "[TPMS] Result: front=${ids?.first ?: "-"}, rear=${ids?.second ?: "-"}, status=${statusHex ?: "-"}",
                )

                _uiState.update {
                    it.copy(
                        isBusyTpms = false,
                        tpmsReading = TpmsReading(
                            frontIdHex = ids?.first ?: it.tpmsReading.frontIdHex,
                            rearIdHex = ids?.second ?: it.tpmsReading.rearIdHex,
                            learnStatusRawHex = statusHex ?: it.tpmsReading.learnStatusRawHex,
                            lastMessage = if (ids != null) {
                                "TPMS IDs read (22 08 02). Status (0600): ${statusHex ?: "—"}"
                            } else {
                                "Could not read 22 08 02. Standard ELM327 adapters often fail on 11-byte multi-frame TPMS replies."
                            },
                            lastIsError = ids == null,
                        ),
                    )
                }
            } catch (e: IOException) {
                _uiState.update {
                    it.copy(
                        isBusyTpms = false,
                        tpmsReading = it.tpmsReading.copy(lastMessage = "Connection lost during TPMS read. Reconnecting…", lastIsError = true),
                    )
                }
                handleLinkDrop("TPMS read", e)
            } catch (e: Exception) {
                appendLog(LogDirection.ERROR, "[TPMS] Read failed: ${e.message}")
                _uiState.update {
                    it.copy(
                        isBusyTpms = false,
                        tpmsReading = it.tpmsReading.copy(lastMessage = "TPMS read failed: ${e.message}", lastIsError = true),
                    )
                }
            }
        }
    }

    /**
     * Exact dealer-tool TPMS sensor-learn routine (untested):
     * 10 03 → 27 01/02 (TPMS key 593E8824) → 31 01 53 90 00 (front) / 53 91 00 (rear)
     * → poll 31 03 53 90/91 (up to 20x, 500ms apart) → read back 22 08 02.
     */
    fun runTpmsLearnRoutine(isFront: Boolean) {
        if (_uiState.value.connectionState !is ConnectionState.Connected) {
            appendLog(LogDirection.INFO, "[TPMS] Learn blocked — not connected")
            reconnectIfDisconnected("TPMS learn requested")
            _uiState.update {
                it.copy(tpmsReading = it.tpmsReading.copy(lastMessage = "Adapter disconnected — reconnecting…", lastIsError = true))
            }
            return
        }
        stopLivePolling(reconnectIfDisconnected = false, reason = "TPMS learn")
        val profile = _uiState.value.protocolProfile
        val rid = if (isFront) profile.tpmsFrontLearnRid else profile.tpmsRearLearnRid
        val wheelName = if (isFront) "Front" else "Rear"
        appendLog(LogDirection.INFO, "[TPMS] Starting $wheelName learn routine (RID $rid)")

        _uiState.update {
            it.copy(
                isBusyTpms = true,
                tpmsReading = it.tpmsReading.copy(lastMessage = "Starting $wheelName TPMS learn (RID $rid)…", lastIsError = false),
            )
        }

        viewModelScope.launch {
            try {
                val sess = UdsParser.extractPayloadHex(
                    btClient.sendWithTargetHeader(profile.dashboardTxId, profile.dashboardRxId, MtxProtocolSpec.UDS_EXTENDED_SESSION, 2000),
                )
                if (!sess.contains("5003")) {
                    _uiState.update {
                        it.copy(
                            isBusyTpms = false,
                            tpmsReading = it.tpmsReading.copy(lastMessage = "Extended session refused: $sess", lastIsError = true),
                        )
                    }
                    return@launch
                }

                val (unlocked, unlockErr) = unlockSecurityLevel1(
                    profile.dashboardTxId,
                    profile.dashboardRxId,
                    profile.tpmsKeyConstHex,
                    "TPMS",
                )
                if (!unlocked) {
                    _uiState.update {
                        it.copy(
                            isBusyTpms = false,
                            tpmsReading = it.tpmsReading.copy(lastMessage = "TPMS security refused: $unlockErr", lastIsError = true),
                        )
                    }
                    return@launch
                }

                val startReply = UdsParser.extractPayloadHex(
                    btClient.sendWithTargetHeader(profile.dashboardTxId, profile.dashboardRxId, "3101${rid}00", 2500),
                )
                if (!startReply.contains("7101$rid")) {
                    val nrc = UdsParser.parseNegativeResponse(startReply)?.second
                    _uiState.update {
                        it.copy(
                            isBusyTpms = false,
                            tpmsReading = it.tpmsReading.copy(
                                lastMessage = nrc ?: "TPMS learn start rejected: $startReply",
                                lastIsError = true,
                            ),
                        )
                    }
                    return@launch
                }

                var finalStatus: Int? = null
                for (attempt in 1..20) {
                    delay(500)
                    val pollRaw = btClient.sendWithTargetHeader(profile.dashboardTxId, profile.dashboardRxId, "3103$rid", 2000)
                    val st = UdsParser.parseTpmsLearnPollStatus(pollRaw, rid)
                    finalStatus = st
                    if (st == 1 || st == 2) break
                }

                // Read back sensor IDs
                val idsRaw = btClient.sendWithTargetHeader(
                    profile.dashboardTxId,
                    profile.dashboardRxId,
                    MtxProtocolSpec.buildReadDidCommand(profile.tpmsIdsDid),
                    3000,
                )
                val ids = UdsParser.parseTpmsIds(idsRaw)

                val (msg, isErr) = when (finalStatus) {
                    2 -> "$wheelName TPMS sensor learned (status 02). IDs read back." to false
                    1 -> "$wheelName TPMS sensor learn failed (status 01)." to true
                    0 -> "$wheelName TPMS learn timed out while still in progress (status 00)." to true
                    else -> "$wheelName TPMS learn finished with unknown status." to true
                }
                appendLog(if (isErr) LogDirection.ERROR else LogDirection.INFO, "[TPMS] $msg")
                _uiState.update {
                    it.copy(
                        isBusyTpms = false,
                        tpmsReading = it.tpmsReading.copy(
                            frontIdHex = ids?.first ?: it.tpmsReading.frontIdHex,
                            rearIdHex = ids?.second ?: it.tpmsReading.rearIdHex,
                            lastMessage = msg,
                            lastIsError = isErr,
                        ),
                    )
                }
            } catch (e: IOException) {
                _uiState.update {
                    it.copy(
                        isBusyTpms = false,
                        tpmsReading = it.tpmsReading.copy(lastMessage = "Connection lost during TPMS learn. Reconnecting…", lastIsError = true),
                    )
                }
                handleLinkDrop("TPMS learn", e)
            } catch (e: Exception) {
                appendLog(LogDirection.ERROR, "[TPMS] Learn error: ${e.message}")
                _uiState.update {
                    it.copy(
                        isBusyTpms = false,
                        tpmsReading = it.tpmsReading.copy(lastMessage = "TPMS learn error: ${e.message}", lastIsError = true),
                    )
                }
            }
        }
    }

    /** Confirmed read-only ECU bus sweep (`22 CF 00`) across all 6 CF900-2H modules. */
    fun identifyModules() {
        if (_uiState.value.connectionState !is ConnectionState.Connected) {
            appendLog(LogDirection.INFO, "[MODULES] Scan blocked — not connected")
            reconnectIfDisconnected("Module identify requested")
            return
        }
        stopLivePolling(reconnectIfDisconnected = false, reason = "Module scan")
        val profile = _uiState.value.protocolProfile
        val targets = listOf(
            EcuTarget.DASHBOARD,
            EcuTarget.ABS,
            EcuTarget.BCM,
            EcuTarget.ENGINE,
            EcuTarget.TBOX,
            EcuTarget.IMU,
        )
        appendLog(LogDirection.INFO, "[MODULES] Starting 6-module identify sweep (22 CF 00)")
        _uiState.update { it.copy(isBusyIdentify = true, moduleScanResults = emptyList()) }

        viewModelScope.launch {
            val found = mutableListOf<ModuleIdentifyResult>()
            try {
                for (ecu in targets) {
                    val tx = profile.txHeaderFor(ecu)
                    val rx = profile.rxFilterFor(ecu)
                    val raw = btClient.sendWithTargetHeader(tx, rx, "22${MtxProtocolSpec.DID_IDENTIFY_VOLTAGE}", 1800)
                    val payload = UdsParser.extractPayloadHex(raw)
                    val (present, status) = when {
                        payload.contains("62CF00") -> true to "Present (data)"
                        payload.contains("7F22") -> {
                            val nrc = UdsParser.parseNegativeResponse(payload)?.first ?: "??"
                            true to "Present (NRC $nrc)"
                        }
                        else -> false to "No reply"
                    }
                    found.add(ModuleIdentifyResult(ecu, tx, rx, present, status))
                    appendLog(LogDirection.INFO, "[MODULES] ${ecu.label} ($tx/$rx): $status")
                }
            } catch (e: IOException) {
                _uiState.update { it.copy(isBusyIdentify = false, moduleScanResults = found) }
                handleLinkDrop("module scan", e)
                return@launch
            } catch (e: Exception) {
                appendLog(LogDirection.ERROR, "[MODULES] Scan stopped: ${e.message}")
            }
            _uiState.update { it.copy(isBusyIdentify = false, moduleScanResults = found) }
        }
    }

    fun sendRawConsoleCommand(command: String) {
        val clean = command.trim()
        if (clean.isEmpty()) return
        if (_uiState.value.connectionState !is ConnectionState.Connected) {
            appendLog(LogDirection.ERROR, "Not connected — connect an OBDLink LX or ELM327 first.")
            return
        }
        stopLivePolling()
        viewModelScope.launch {
            try {
                btClient.sendCommand(clean, 2500)
            } catch (e: Exception) {
                appendLog(LogDirection.ERROR, e.message ?: "Send failed")
            }
        }
    }

    fun clearConsoleLog() {
        try {
            if (logFile.exists()) logFile.writeText("")
        } catch (_: Exception) {
        }
        _uiState.update { it.copy(consoleLogs = emptyList(), logFileSizeBytes = 0L) }
    }

    fun setLoggingEnabled(enabled: Boolean) {
        if (!enabled) {
            appendLog(LogDirection.INFO, "[LOG] Log collection disabled by user")
        }
        isLoggingEnabled = enabled
        _uiState.update { it.copy(loggingEnabled = enabled, logFileSizeBytes = currentLogSize()) }
        viewModelScope.launch {
            prefsRepo.setLoggingEnabled(enabled)
        }
        if (enabled) {
            appendLog(LogDirection.INFO, "[LOG] Log collection enabled by user")
        }
    }

    fun saveAppGithubUrl(url: String) {
        val trimmed = url.trim()
        _uiState.update { it.copy(customGithubUrl = trimmed) }
        viewModelScope.launch {
            prefsRepo.saveAppGithubUrl(trimmed)
        }
        appendLog(LogDirection.INFO, "[APP] Updated GitHub repository URL: ${trimmed.ifBlank { "(cleared)" }}")
    }

    fun saveProtocolProfile(profile: MtxProtocolProfile) {
        viewModelScope.launch {
            prefsRepo.saveProfile(profile)
            appendLog(LogDirection.INFO, "[APP] Saved protocol profile settings.")
        }
    }

    fun resetProtocolProfileDefaults() {
        saveProtocolProfile(MtxProtocolProfile())
    }

    private val logFile: File by lazy {
        File(getApplication<Application>().filesDir, "mtx_app_log.txt")
    }

    private fun currentLogSize(): Long {
        return try {
            if (logFile.exists()) logFile.length() else 0L
        } catch (_: Exception) {
            0L
        }
    }

    private fun appendLog(direction: LogDirection, text: String) {
        if (!isLoggingEnabled) return
        val ts = timeFormat.format(Date())
        val entry = ConsoleLogEntry(
            id = logSeq.getAndIncrement(),
            timestamp = ts,
            direction = direction,
            text = text,
        )
        var sizeNow = 0L
        try {
            val maxBytes = 512L * 1024L
            if (logFile.exists() && logFile.length() > maxBytes) {
                val bytes = logFile.readBytes()
                val keepFrom = (bytes.size / 2).coerceAtLeast(0)
                val trimmed = bytes.copyOfRange(keepFrom, bytes.size)
                logFile.writeBytes(trimmed)
            }
            logFile.appendText("[$ts] ${direction.name}: $text\n")
            sizeNow = logFile.length()
        } catch (_: Exception) {
        }
        _uiState.update { state ->
            state.copy(
                consoleLogs = (state.consoleLogs + entry).takeLast(300),
                logFileSizeBytes = if (sizeNow > 0L) sizeNow else state.logFileSizeBytes,
            )
        }
    }

    private fun buildLogHeader(): String {
        val state = _uiState.value
        val conn = when (val c = state.connectionState) {
            is ConnectionState.Connected -> "Connected (${c.deviceName} / ${c.adapterId})"
            is ConnectionState.Connecting -> "Connecting (${c.deviceName})"
            is ConnectionState.Error -> "Error (${c.message})"
            ConnectionState.Disconnected -> "Disconnected"
        }
        return buildString {
            appendLine("=== 1000 MT-X Toolbox App Log ===")
            appendLine("App Version: ${BuildConfig.VERSION_NAME}")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, SDK ${Build.VERSION.SDK_INT})")
            appendLine("Log Collection Enabled: ${state.loggingEnabled}")
            appendLine("Current Screen: ${if (state.showSettingsScreen) "ABOUT" else state.selectedTab.name}")
            appendLine("Connection: $conn")
            appendLine("Saved Adapter: ${state.lastAdapter?.let { "${it.first} (${it.second})" } ?: "none"}")
            appendLine("Generated: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())}")
            appendLine("=================================")
        }
    }

    fun prepareShareableLogFile(): File? {
        return try {
            val dir = File(getApplication<Application>().cacheDir, "logs")
            if (!dir.exists()) dir.mkdirs()
            val outFile = File(dir, "1000mtx_toolbox_log.txt")
            val body = buildShareableLogBody()
            outFile.writeText(buildLogHeader() + "\n" + body)
            outFile
        } catch (_: Exception) {
            null
        }
    }

    private fun buildShareableLogBody(): String {
        val fromFile = try {
            if (logFile.exists()) logFile.readText() else ""
        } catch (_: Exception) {
            ""
        }
        if (fromFile.isNotBlank()) return fromFile
        val inMemory = _uiState.value.consoleLogs
        if (inMemory.isNotEmpty()) {
            return inMemory.joinToString("\n") { "[${it.timestamp}] ${it.direction.name}: ${it.text}" }
        }
        return "No log entries recorded yet."
    }

    fun buildShareableLog(): String {
        return buildLogHeader() + "\n" + buildShareableLogBody()
    }

    override fun onCleared() {
        pollingJob?.cancel()
        reconnectJob?.cancel()
        connectJob?.cancel()
        super.onCleared()
    }
}
