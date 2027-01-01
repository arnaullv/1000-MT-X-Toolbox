package com.example.protocol

object DtcDictionary {
    private val knownCodes = mapOf(
        "P0030" to "O2 Sensor Heater Control Circuit (Bank 1 Sensor 1)",
        "P0031" to "O2 Sensor Heater Control Circuit Low (Bank 1 Sensor 1)",
        "P0032" to "O2 Sensor Heater Control Circuit High (Bank 1 Sensor 1)",
        "P0036" to "O2 Sensor Heater Control Circuit (Bank 1 Sensor 2)",
        "P0105" to "Manifold Absolute Pressure (MAP) Sensor Circuit",
        "P0107" to "MAP Sensor Circuit Low Input",
        "P0108" to "MAP Sensor Circuit High Input",
        "P0110" to "Intake Air Temperature (IAT) Sensor Circuit",
        "P0112" to "Intake Air Temperature Sensor Low Input",
        "P0113" to "Intake Air Temperature Sensor High Input",
        "P0115" to "Engine Coolant Temperature (ECT) Sensor Circuit",
        "P0117" to "Engine Coolant Temperature Sensor Low Input",
        "P0118" to "Engine Coolant Temperature Sensor High Input",
        "P0120" to "Throttle Position Sensor (TPS) A Circuit",
        "P0122" to "Throttle Position Sensor A Circuit Low",
        "P0123" to "Throttle Position Sensor A Circuit High",
        "P0130" to "O2 Sensor Circuit (Bank 1 Sensor 1)",
        "P0131" to "O2 Sensor Circuit Low Voltage (Bank 1 Sensor 1)",
        "P0132" to "O2 Sensor Circuit High Voltage (Bank 1 Sensor 1)",
        "P0136" to "O2 Sensor Circuit (Bank 1 Sensor 2)",
        "P0171" to "System Too Lean (Bank 1)",
        "P0172" to "System Too Rich (Bank 1)",
        "P0201" to "Injector Circuit Open — Cylinder 1",
        "P0202" to "Injector Circuit Open — Cylinder 2",
        "P0220" to "Throttle Position Sensor (TPS) B Circuit",
        "P0222" to "Throttle Position Sensor B Circuit Low",
        "P0223" to "Throttle Position Sensor B Circuit High",
        "P0230" to "Fuel Pump Primary Circuit",
        "P0300" to "Random / Multiple Cylinder Misfire Detected",
        "P0301" to "Cylinder 1 Misfire Detected",
        "P0302" to "Cylinder 2 Misfire Detected",
        "P0335" to "Crankshaft Position Sensor A Circuit",
        "P0340" to "Camshaft Position Sensor A Circuit",
        "P0351" to "Ignition Coil A Primary / Secondary Circuit",
        "P0352" to "Ignition Coil B Primary / Secondary Circuit",
        "P0480" to "Cooling Fan 1 Control Circuit",
        "P0500" to "Vehicle Speed Sensor (VSS) Malfunction",
        "P0520" to "Engine Oil Pressure Sensor Circuit",
        "P0522" to "Engine Oil Pressure Sensor Low Voltage",
        "P0523" to "Engine Oil Pressure Sensor High Voltage",
        "P0560" to "System Voltage Malfunction",
        "P0562" to "System Voltage Low",
        "P0563" to "System Voltage High",
        "P0606" to "ECU Processor Fault",
        "P0650" to "Malfunction Indicator Lamp (MIL) Control Circuit",
        "P0705" to "Gear Position / Transmission Range Sensor Circuit",
        "P0850" to "Sidestand / Neutral Switch Input Circuit",
        "P2101" to "Throttle Actuator Control Motor Range / Performance",
        "P2135" to "TPS / Pedal Position Sensor A/B Voltage Correlation",
        "C0031" to "Front Wheel Speed Sensor Circuit",
        "C0034" to "Rear Wheel Speed Sensor Circuit",
        "C0040" to "Brake Switch / ABS Pressure Sensor Signal",
        "U0100" to "Lost Communication with Engine ECU",
        "U0121" to "Lost Communication with ABS Module",
        "U0140" to "Lost Communication with Body / Dashboard Module",
        "U0155" to "Lost Communication with Instrument Cluster",
    )

    fun describe(code: String): String {
        val base = code.substringBefore("-").uppercase()
        return knownCodes[base] ?: when (base.firstOrNull()) {
            'P' -> "Manufacturer-specific or generic powertrain fault ($base)"
            'C' -> "Chassis / ABS / traction control fault ($base)"
            'B' -> "Body / instrument / lighting fault ($base)"
            'U' -> "CAN network communication fault ($base)"
            else -> "Diagnostic trouble code ($base)"
        }
    }
}
