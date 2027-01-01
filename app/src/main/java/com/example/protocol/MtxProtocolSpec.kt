package com.example.protocol

/**
 * Exact CFMoto 1000 MT-X (CF900-2H / CF9002) protocol profile.
 * Source: https://github.com/arnaullv/Test-Cfmoto-MTX-1000-OBD
 */
data class MtxProtocolProfile(
    // Confirmed module addresses on CF900-2H / CF9002
    val engineTxId: String = "7E0",
    val engineRxId: String = "7E8",
    val dashboardTxId: String = "714",
    val dashboardRxId: String = "794",
    val absTxId: String = "7E1",
    val absRxId: String = "7E9",
    val bcmTxId: String = "715",
    val bcmRxId: String = "795",
    val tboxTxId: String = "717",
    val tboxRxId: String = "797",
    val imuTxId: String = "7D4",
    val imuRxId: String = "7DC",
    // Protocol init (STP33 on OBDLink LX/STN, fallback ATSP6 on standard ELM327)
    val obdProtocolCommand: String = "ATSP6",
    val useExtendedSession: Boolean = true,
    // Confirmed Service DIDs on Dash (714/794)
    val serviceCountDid: String = "F205",        // Read-only 1 byte ("Maintaince times")
    val serviceRemainingDid: String = "F206",    // Read/write 2 bytes unsigned big-endian (km)
    val serviceDefaultResetDid: String = "F200", // Write-only 1 byte: write 01 -> fixed 5000 km
    val serviceDefaultUsesRoutine: Boolean = false, // Confirmed: 2E F2 00 01 (not 31 01)
    val serviceKmByteWidth: Int = 2,
    // Confirmed Engine ECU (7E0/7E8) live DIDs from ActiaDiag.db / repo
    val gearDid: String = "0132",                // 1 byte, 0 = N, 1..6 = gear
    val shifterVoltageDid: String = "0321",      // 2 bytes, * 0.004883 V
    val clutchSwitchDid: String = "0190",        // Quickshifter precondition check (1 = pulled)
    val sidestandSwitchDid: String = "0237",     // Quickshifter precondition check (0/1 up/down)
    val oilPressureDid: String = "",             // Not present in CF9002 repo dump (optional)
    // Confirmed TPMS DIDs & dealer-tool routine IDs on Dash (714/794)
    val tpmsIdsDid: String = "0802",             // Read: 4 bytes front + 4 bytes rear
    val tpmsStatusDid: String = "0600",          // 1 byte/wheel status
    val tpmsFrontLearnRid: String = "5390",      // 31 01 53 90 00, poll 31 03 53 90
    val tpmsRearLearnRid: String = "5391",       // 31 01 53 91 00, poll 31 03 53 91
    // Confirmed Level 1 Security Access constants (DASH.dll / TPMS.dll / MSE8.0_ECU.dll)
    val dashKeyConstHex: String = MtxSecurity.DASH_KEY_CONST_HEX,
    val tpmsKeyConstHex: String = MtxSecurity.TPMS_KEY_CONST_HEX,
    val engineKeyConstHex: String = MtxSecurity.ENGINE_KEY_CONST_HEX,
) {
    fun txHeaderFor(target: EcuTarget): String = when (target) {
        EcuTarget.ENGINE -> engineTxId.trim().uppercase()
        EcuTarget.DASHBOARD -> dashboardTxId.trim().uppercase()
        EcuTarget.ABS -> absTxId.trim().uppercase()
        EcuTarget.BCM -> bcmTxId.trim().uppercase()
        EcuTarget.TBOX -> tboxTxId.trim().uppercase()
        EcuTarget.IMU -> imuTxId.trim().uppercase()
    }

    fun rxFilterFor(target: EcuTarget): String = when (target) {
        EcuTarget.ENGINE -> engineRxId.trim().uppercase()
        EcuTarget.DASHBOARD -> dashboardRxId.trim().uppercase()
        EcuTarget.ABS -> absRxId.trim().uppercase()
        EcuTarget.BCM -> bcmRxId.trim().uppercase()
        EcuTarget.TBOX -> tboxRxId.trim().uppercase()
        EcuTarget.IMU -> imuRxId.trim().uppercase()
    }
}

object MtxProtocolSpec {
    /** GitHub repository URL for this Android APK (set once published). */
    const val APP_GITHUB_REPO_URL = ""
    const val SOURCE_REPO_URL = "https://github.com/arnaullv/Test-Cfmoto-MTX-1000-OBD"
    const val DEFAULT_SERVICE_KM = 5000

    /** Standard Bluetooth Classic SPP UUID used by OBDLink LX and ELM327 adapters. */
    const val SPP_UUID = "00001101-0000-1000-8000-00805F9B11FB"

    // Confirmed STN / OBDLink LX initialization commands for CF9002 multi-frame ISO-TP
    val STN_INIT_COMMANDS = listOf(
        "ATE0",
        "ATL0",
        "STP33",
        "ATH0",
        "ATCAF1",
        "ATSTFF",
        "ATSH714",
        "ATCRA794",
        "STCFCPA714,794",
        "STCSEGR1",
        "STCSEGT1",
        "ATFCSH714",
        "ATFCSD300000",
        "ATFCSM1",
    )

    // Engine ECU CF9002 specific DIDs (confirmed in repo)
    const val DID_ENGINE_RPM = "0104"         // 0.5 rpm/bit
    const val DID_BATTERY_VOLTAGE = "010A"    // 0.1 V/bit
    const val DID_ENGAGED_GEAR = "0132"       // 0 = neutral
    const val DID_SHIFTER_VOLTAGE = "0321"    // * 0.004883 V
    const val DID_CLUTCH_SWITCH = "0190"      // QS precondition check
    const val DID_CLUTCH_SWITCH_ALT = "0238"  // Gear learn precondition check
    const val DID_SIDESTAND_SWITCH = "0237"   // QS/Gear precondition check
    const val DID_IDENTIFY_VOLTAGE = "CF00"   // Present check across all 6 CF9002 modules

    // Quickshifter & Gear Self-Learning DIDs / Routine IDs (Engine ECU 7E0/7E8)
    const val DID_QS_STEP_STATUS_1 = "0253"   // 00=retry, 01=done, 03=aborted
    const val DID_QS_STEP_STATUS_2 = "0254"   // 00=retry, 01=done, 03=aborted
    const val DID_QS_LEARN_RESULT = "0240"    // 01=learning completed
    const val DID_QS_CLEAR_RESULT = "0256"    // 01=cleared
    const val DID_GEAR_LEARN_RESULT = "0230"  // 01=success
    const val DID_GEAR_DEV_ANGLE = "0231"     // factor 0.05 deg
    const val DID_GEAR_CLEAR_RESULT = "0232"  // 01=cleared

    const val RID_QS_SELF_LEARN = "FF04"
    const val RID_QS_CLEAR_LEARN = "FF05"
    const val RID_GEAR_SELF_LEARN = "FF02"
    const val RID_GEAR_CLEAR_LEARN = "FF03"

    val QS_SHIFT_SEQUENCE = listOf("N", "1", "2", "3", "4", "5", "6", "5", "4", "3", "2", "1", "N")

    // Standard OBD-II Mode 01 PIDs
    const val PID_ENGINE_LOAD = "0104"
    const val PID_COOLANT_TEMP = "0105"
    const val PID_MAP = "010B"
    const val PID_RPM = "010C"
    const val PID_SPEED = "010D"
    const val PID_TIMING_ADVANCE = "010E"
    const val PID_INTAKE_TEMP = "010F"
    const val PID_THROTTLE = "0111"
    const val PID_O2_B1S1 = "0114"
    const val PID_O2_B1S2 = "0115"
    const val PID_CONTROL_VOLTAGE = "0142"
    const val PID_AMBIENT_TEMP = "0146"

    // Standard OBD-II DTC & Vehicle Info Modes
    const val MODE_READ_DTC = "03"
    const val MODE_CLEAR_DTC = "04"
    const val MODE_READ_PENDING_DTC = "07"
    const val MODE_READ_VIN = "0902"

    // Standard UDS Services (ISO 14229)
    const val UDS_EXTENDED_SESSION = "1003"
    const val UDS_CLEAR_ALL_DTC = "14FFFFFF"
    const val UDS_READ_CONFIRMED_DTC = "190209"
    const val DID_VIN = "F190"

    // Confirmed 3 Quickshifter / Gear procedures from dealer tool XML
    // Engine ECU security access (MSE8.0_ECU.dll, constant D3522331) is confirmed on real hardware.
    val quickshifterProcedures: List<QuickshifterProcedure> = listOf(
        QuickshifterProcedure(
            id = "qs_self_learning",
            title = "Quickshifter Self-Learning",
            subtitle = "Full up/down gear shift calibration sequence",
            commandHint = "Engine 7E0/7E8 • 31 01 FF 04 → poll 22 02 53 / 02 54 → 22 02 40",
            preconditions = listOf(
                "Battery voltage > 12.0 V (DID 010A, factor 0.1)",
                "Gear = Neutral (DID 0132 = 00)",
                "Clutch pulled in (DID 0190)",
                "Side stand up (DID 0237)",
                "Engine idling 1,200 – 1,800 rpm (DID 0104, factor 0.5)",
                "Motorcycle stable on rear-wheel paddock stand",
            ),
            steps = listOf(
                "Enter Extended Session (10 03) and unlock Engine ECU security (27 01 / 27 02, key D3522331).",
                "Send RoutineControl 31 01 FF 04 to start quickshifter self-learning.",
                "Shift cleanly in this exact order, pausing ~2 seconds in each gear: N → 1 → 2 → 3 → 4 → 5 → 6 → 5 → 4 → 3 → 2 → 1 → N.",
                "Between shifts, poll DID 0253 / 0254 (01 = done, 00 = retry up to 6–20x, 03 = aborted).",
                "After returning to Neutral, read DID 0240 (01 = learning completed successfully).",
            ),
            reasonDisabled = "Engine ECU security access is solved and confirmed. Routine itself is untested on a real bike — proceed carefully.",
        ),
        QuickshifterProcedure(
            id = "gear_self_learning",
            title = "Gear Position Self-Learning",
            subtitle = "Calibrate gear sensor angle & deviation",
            commandHint = "Engine 7E0/7E8 • 31 01 FF 02 → 22 02 30 / 22 02 31",
            preconditions = listOf(
                "Battery voltage > 12.0 V (DID 010A)",
                "Side stand up (DID 0237)",
                "Clutch switch active (DID 0238)",
                "No active Engine or Gear Position Sensor fault codes",
            ),
            steps = listOf(
                "Unlock Engine ECU security access (27 01 / 27 02, key D3522331).",
                "Send RoutineControl 31 01 FF 02 to trigger gear position self-learning.",
                "Wait for routine completion, then read DID 0230 (01 = success).",
                "Read DID 0231 to verify learned deviation angle (factor 0.05°).",
            ),
            reasonDisabled = "Engine ECU security access is solved and confirmed. Routine itself is untested on a real bike — proceed carefully.",
        ),
        QuickshifterProcedure(
            id = "qs_clear_learning",
            title = "Clear Learned Shift & Gear Values",
            subtitle = "Erase stored quickshifter & gear adaptation data",
            commandHint = "Engine 7E0/7E8 • 31 01 FF 05 (QS) / 31 01 FF 03 (Gear)",
            preconditions = listOf(
                "Engine ECU unlocked via Service 0x27 (key D3522331)",
                "Motorcycle stationary with ignition ON",
                "Plan to run self-learning immediately afterwards",
            ),
            steps = listOf(
                "To clear quickshifter self-learning: send 31 01 FF 05, then confirm DID 0256 reads 01.",
                "To clear gear self-learning: send 31 01 FF 03, then confirm DID 0232 reads 01.",
                "Cycle ignition OFF briefly before starting a fresh calibration pass.",
            ),
            reasonDisabled = "Engine ECU security access is solved and confirmed. Routines are untested on a real bike — proceed carefully.",
        ),
    )

    fun buildReadDidCommand(didHex: String): String =
        "22${didHex.trim().uppercase().replace(" ", "")}"

    fun buildWriteServiceKmCommand(profile: MtxProtocolProfile, km: Int): String {
        val clamped = km.coerceIn(1, 25000)
        val hexValue = clamped.toString(16).uppercase().padStart(profile.serviceKmByteWidth * 2, '0')
        return "2E${profile.serviceRemainingDid.trim().uppercase()}$hexValue"
    }

    /** Confirmed real-bike command: `2E F2 00 01` (resets F206 to fixed 5000 km and increments F205). */
    fun buildDefaultServiceResetCommand(profile: MtxProtocolProfile): String {
        val did = profile.serviceDefaultResetDid.trim().uppercase()
        return if (profile.serviceDefaultUsesRoutine) {
            "3101$did"
        } else {
            "2E${did}01"
        }
    }
}
