package com.example.protocol

enum class EcuTarget(val label: String, val shortLabel: String) {
    ENGINE("Engine ECU", "Engine"),
    DASHBOARD("Dash / Cluster", "Dash"),
    ABS("ABS Module", "ABS"),
    BCM("BCM", "BCM"),
    TBOX("T-Box", "T-Box"),
    IMU("IMU (Bosch MM7.1)", "IMU"),
}

data class PairedAdapter(
    val name: String,
    val address: String,
    val isLikelyObd: Boolean,
)

sealed interface ConnectionState {
    data object Disconnected : ConnectionState
    data class Connecting(val deviceName: String) : ConnectionState
    data class Connected(
        val deviceName: String,
        val address: String,
        val adapterId: String,
        val protocolName: String,
        val isStnAdapter: Boolean,
        val isElm327Like: Boolean,
        val batteryVoltage: Double? = null,
    ) : ConnectionState
    data class Error(val message: String) : ConnectionState
}

enum class SwitchPosition {
    UNKNOWN,
    ACTIVE,   // Clutch pulled / Sidestand down
    INACTIVE, // Clutch released / Sidestand up
}

data class ModuleIdentifyResult(
    val target: EcuTarget,
    val txId: String,
    val rxId: String,
    val present: Boolean,
    val statusText: String,
)

data class LiveTelemetry(
    val rpm: Int? = null,
    val speedKmh: Int? = null,
    val gear: String? = null,
    val shifterVoltageV: Double? = null,
    val batteryVoltage: Double? = null,
    val coolantTempC: Int? = null,
    val intakeAirTempC: Int? = null,
    val oilPressureBar: Double? = null,
    val throttlePercent: Double? = null,
    val o2Sensor1V: Double? = null,
    val o2Sensor2V: Double? = null,
    val clutchSwitch: SwitchPosition = SwitchPosition.UNKNOWN,
    val sidestandSwitch: SwitchPosition = SwitchPosition.UNKNOWN,
    val engineLoadPercent: Double? = null,
    val mapKpa: Int? = null,
    val timingAdvanceDeg: Double? = null,
    val ambientTempC: Int? = null,
    val lastUpdatedMs: Long? = null,
    val pollingRateHz: Double? = null,
)

data class DtcEntry(
    val code: String,
    val description: String,
    val isPending: Boolean,
    val ecu: EcuTarget,
    val rawStatusHex: String? = null,
)

data class ServiceStatus(
    val serviceCount: Int? = null,
    val kmRemaining: Int? = null,
    val lastReadMs: Long? = null,
    val lastActionMessage: String? = null,
    val lastActionIsError: Boolean = false,
)

data class TpmsReading(
    val frontIdHex: String? = null,
    val rearIdHex: String? = null,
    val learnStatusRawHex: String? = null,
    val lastMessage: String? = null,
    val lastIsError: Boolean = false,
)

data class QuickshifterProcedure(
    val id: String,
    val title: String,
    val subtitle: String,
    val commandHint: String,
    val preconditions: List<String>,
    val steps: List<String>,
    val reasonDisabled: String,
)

data class EngineShifterState(
    val unlockConfirmed: Boolean? = null,
    val shifterVoltageV: Double? = null,
    val engagedGear: String? = null,
    val batteryVoltageV: Double? = null,
    val rpm: Int? = null,
    val clutchSwitch0190: SwitchPosition = SwitchPosition.UNKNOWN,
    val clutchSwitch0238: SwitchPosition = SwitchPosition.UNKNOWN,
    val sidestandSwitch: SwitchPosition = SwitchPosition.UNKNOWN,
    val qsStep0253Hex: String? = null,
    val qsStep0254Hex: String? = null,
    val qsResult0240Hex: String? = null,
    val qsClear0256Hex: String? = null,
    val gearResult0230Hex: String? = null,
    val gearDevAngleDeg: Double? = null,
    val gearClear0232Hex: String? = null,
    val isBusy: Boolean = false,
    val isQsLoopActive: Boolean = false,
    val qsStepIndex: Int = 0,
    val lastMessage: String? = null,
    val lastIsError: Boolean = false,
)

enum class LogDirection { TX, RX, INFO, ERROR }

data class ConsoleLogEntry(
    val id: Long,
    val timestamp: String,
    val direction: LogDirection,
    val text: String,
)

sealed interface DiagnosticResult<out T> {
    data class Success<T>(val data: T, val rawHex: String = "") : DiagnosticResult<T>
    data class Failure(val message: String, val rawHex: String = "", val nrcHex: String? = null) : DiagnosticResult<Nothing>
}
