package com.example.protocol

object UdsParser {

    /**
     * Normalizes raw ELM327 / STN output lines into contiguous uppercase hex bytes (no spaces).
     * Matches cfmoto.py `payload()` logic — joins ISO-TP multi-frame lines ("0: ...", "1: ...").
     */
    fun extractPayloadHex(rawResponse: String): String {
        val out = StringBuilder()
        val lines = rawResponse
            .replace("\r", "\n")
            .split("\n")

        for (rawLine in lines) {
            val cleaned = rawLine
                .replace(Regex("^\\s*[0-9A-Fa-f]:"), "")
                .replace(" ", "")
                .trim()
                .uppercase()
            if (cleaned.isNotEmpty() && cleaned.length % 2 == 0 && cleaned.matches(Regex("^[0-9A-F]+$"))) {
                out.append(cleaned)
            }
        }
        return out.toString()
    }

    fun isElmError(rawResponse: String): Boolean {
        val up = rawResponse.uppercase()
        return up.contains("NO DATA") ||
            up.contains("UNABLE TO CONNECT") ||
            up.contains("BUS INIT") ||
            up.contains("CAN ERROR") ||
            up.contains("FB ERROR") ||
            up.contains("BUFFER FULL") ||
            up.trim() == "?"
    }

    fun elmErrorMessage(rawResponse: String): String {
        val up = rawResponse.uppercase()
        return when {
            up.contains("UNABLE TO CONNECT") -> "Unable to connect to ECU. Check ignition is ON."
            up.contains("NO DATA") -> "No response from ECU (NO DATA)."
            up.contains("CAN ERROR") -> "CAN bus error. Verify OBD cable and protocol (500 kbit/s)."
            up.contains("BUS INIT") -> "Bus initialization failed."
            up.contains("BUFFER FULL") -> "Adapter buffer full."
            else -> "Adapter error: ${rawResponse.trim().take(48)}"
        }
    }

    /** Detects UDS negative response `7F <sid> <nrc>` and returns NRC hex + readable message. */
    fun parseNegativeResponse(payloadHex: String): Pair<String, String>? {
        val clean = payloadHex.uppercase().replace(" ", "")
        val match = Regex("7F([0-9A-F]{2})([0-9A-F]{2})").find(clean) ?: return null
        val nrc = match.groupValues[2]
        val msg = when (nrc) {
            "10" -> "General reject (NRC 10)"
            "11" -> "Service not supported (NRC 11)"
            "12" -> "Sub-function not supported (NRC 12)"
            "13" -> "Wrong length (NRC 13)"
            "22" -> "Conditions not met — check ignition ON, engine OFF (NRC 22)"
            "24" -> "Request sequence error (NRC 24)"
            "31" -> "Not supported or out of range (NRC 31)"
            "33" -> "Security access needed (NRC 33)"
            "35" -> "Invalid security key (NRC 35)"
            "36" -> "Exceeded security attempts (NRC 36)"
            "37" -> "Required time delay not expired (NRC 37)"
            "78" -> "Response pending (NRC 78)"
            "7E" -> "Wrong session for sub-function (NRC 7E)"
            "7F" -> "Wrong session for service (NRC 7F)"
            else -> "Negative ECU response (NRC $nrc)"
        }
        return nrc to msg
    }

    fun parseVoltage(rawResponse: String): Double? {
        val match = Regex("(\\d{1,2}(?:\\.\\d{1,2})?)\\s*V", RegexOption.IGNORE_CASE)
            .find(rawResponse)
        return match?.groupValues?.get(1)?.toDoubleOrNull()
    }

    fun parseObdBytes(rawResponse: String, expectedHeaderHex: String): List<Int>? {
        val payload = extractPayloadHex(rawResponse)
        if (payload.isEmpty() || parseNegativeResponse(payload) != null) return null
        val header = expectedHeaderHex.uppercase()
        val idx = payload.indexOf(header)
        if (idx < 0) return null
        val dataHex = payload.substring(idx + header.length)
        if (dataHex.length < 2) return null
        return dataHex.chunked(2).mapNotNull {
            if (it.length == 2) it.toIntOrNull(16) else null
        }
    }

    fun parseRpm(raw: String): Int? {
        val b = parseObdBytes(raw, "410C") ?: return null
        if (b.size < 2) return null
        return ((b[0] * 256) + b[1]) / 4
    }

    fun parseSpeedKmh(raw: String): Int? = parseObdBytes(raw, "410D")?.firstOrNull()

    fun parseCoolantTempC(raw: String): Int? = parseObdBytes(raw, "4105")?.firstOrNull()?.let { it - 40 }

    fun parseIntakeTempC(raw: String): Int? = parseObdBytes(raw, "410F")?.firstOrNull()?.let { it - 40 }

    fun parseAmbientTempC(raw: String): Int? = parseObdBytes(raw, "4146")?.firstOrNull()?.let { it - 40 }

    fun parseThrottlePercent(raw: String): Double? =
        parseObdBytes(raw, "4111")?.firstOrNull()?.let { (it * 100.0) / 255.0 }

    fun parseEngineLoadPercent(raw: String): Double? =
        parseObdBytes(raw, "4104")?.firstOrNull()?.let { (it * 100.0) / 255.0 }

    fun parseMapKpa(raw: String): Int? = parseObdBytes(raw, "410B")?.firstOrNull()

    fun parseTimingAdvanceDeg(raw: String): Double? =
        parseObdBytes(raw, "410E")?.firstOrNull()?.let { (it / 2.0) - 64.0 }

    fun parseO2Voltage(raw: String, pidHex: String): Double? {
        val bytes = parseObdBytes(raw, "41${pidHex.uppercase()}") ?: return null
        if (bytes.isEmpty()) return null
        return bytes[0] / 200.0
    }

    fun parseControlModuleVoltage(raw: String): Double? {
        val b = parseObdBytes(raw, "4142") ?: return null
        if (b.size < 2) return null
        return ((b[0] * 256) + b[1]) / 1000.0
    }

    /**
     * Parses UDS ReadDataByIdentifier response (`62 <DID_HI> <DID_LO> <DATA...>`).
     */
    fun parseDidBytes(rawResponse: String, didHex: String): DiagnosticResult<List<Int>> {
        if (isElmError(rawResponse)) {
            return DiagnosticResult.Failure(elmErrorMessage(rawResponse), rawResponse.trim())
        }
        val payload = extractPayloadHex(rawResponse)
        val prefix = "62${didHex.trim().uppercase()}"
        val idx = payload.indexOf(prefix)
        if (idx >= 0) {
            val dataHex = payload.substring(idx + prefix.length)
            val bytes = dataHex.chunked(2).mapNotNull {
                if (it.length == 2) it.toIntOrNull(16) else null
            }
            return DiagnosticResult.Success(bytes, payload)
        }
        parseNegativeResponse(payload)?.let { (nrc, msg) ->
            return DiagnosticResult.Failure(msg, payload, nrc)
        }
        return DiagnosticResult.Failure("Unexpected response for DID $didHex", payload)
    }

    /**
     * Parses TPMS `22 08 02` response -> Pair(frontIdHex8, rearIdHex8).
     */
    fun parseTpmsIds(rawResponse: String): Pair<String, String>? {
        val payload = extractPayloadHex(rawResponse)
        val match = Regex("620802([0-9A-F]{8})([0-9A-F]{8})").find(payload) ?: return null
        return match.groupValues[1] to match.groupValues[2]
    }

    /**
     * Parses Engine ECU shifter voltage `22 03 21` (2 bytes, linear * 0.004883 V).
     */
    fun parseShifterVoltage(rawResponse: String): Double? {
        val res = parseDidBytes(rawResponse, MtxProtocolSpec.DID_SHIFTER_VOLTAGE)
        val bytes = (res as? DiagnosticResult.Success)?.data ?: return null
        if (bytes.size < 2) return null
        val raw = (bytes[0] shl 8) or bytes[1]
        return raw * 0.004883
    }

    /**
     * Parses Engine ECU battery voltage `22 01 0A` (factor 0.1 V).
     */
    fun parseEcuBatteryVoltage(rawResponse: String): Double? {
        val res = parseDidBytes(rawResponse, MtxProtocolSpec.DID_BATTERY_VOLTAGE)
        val v = (res as? DiagnosticResult.Success)?.let { parseUnsignedInt(it.data) } ?: return null
        return v * 0.1
    }

    /**
     * Parses Engine ECU RPM `22 01 04` (factor 0.5 rpm).
     */
    fun parseEcuRpm(rawResponse: String): Int? {
        val res = parseDidBytes(rawResponse, MtxProtocolSpec.DID_ENGINE_RPM)
        val v = (res as? DiagnosticResult.Success)?.let { parseUnsignedInt(it.data) } ?: return null
        return (v * 0.5).toInt()
    }

    /**
     * Parses Engine ECU engaged gear `22 01 32` (1 byte, 0 = neutral).
     */
    fun parseGear(rawResponse: String, didHex: String = MtxProtocolSpec.DID_ENGAGED_GEAR): String? {
        val res = parseDidBytes(rawResponse, didHex)
        val g = (res as? DiagnosticResult.Success)?.data?.firstOrNull() ?: return null
        return when (g) {
            0 -> "N"
            in 1..6 -> g.toString()
            else -> g.toString()
        }
    }

    /**
     * Parses a 1-byte UDS DID response into uppercase 2-char hex (e.g. "00", "01", "03").
     */
    fun parseSingleByteHex(rawResponse: String, didHex: String): String? {
        val res = parseDidBytes(rawResponse, didHex)
        val b = (res as? DiagnosticResult.Success)?.data?.firstOrNull() ?: return null
        return "%02X".format(b and 0xFF)
    }

    /**
     * Parses Engine ECU gear learning deviation angle `22 02 31` (factor 0.05 degrees).
     */
    fun parseGearDevAngleDeg(rawResponse: String): Double? {
        val res = parseDidBytes(rawResponse, MtxProtocolSpec.DID_GEAR_DEV_ANGLE)
        val raw = (res as? DiagnosticResult.Success)?.let { parseUnsignedInt(it.data) } ?: return null
        return raw * 0.05
    }

    /**
     * Parses TPMS routine poll `31 03 53 90` / `31 03 53 91`.
     * Repo spec: byte at index 4 (hex offset 8) => 00 = in progress, 01 = failed, 02 = done.
     */
    fun parseTpmsLearnPollStatus(rawResponse: String, ridHex: String): Int? {
        val payload = extractPayloadHex(rawResponse)
        val prefix = "7103${ridHex.trim().uppercase()}"
        val idx = payload.indexOf(prefix)
        if (idx < 0) return null
        val byteHexStart = idx + prefix.length
        if (byteHexStart + 2 > payload.length) return null
        return payload.substring(byteHexStart, byteHexStart + 2).toIntOrNull(16)
    }

    fun parseUnsignedInt(bytes: List<Int>): Int? {
        if (bytes.isEmpty()) return null
        var value = 0
        for (byte in bytes.take(4)) {
            value = (value shl 8) or (byte and 0xFF)
        }
        return value
    }

    /**
     * Splits raw ELM327 / STN output into individual logical ECU messages.
     * Reassembles ISO-TP multi-frame sequences ("0: ...", "1: ..."), while keeping
     * separate single-frame responses (e.g. multiple ECUs replying "43 00") distinct.
     */
    private fun splitResponseMessages(rawResponse: String): List<String> {
        val lines = rawResponse
            .replace("\r", "\n")
            .split("\n")
            .map { it.trim().uppercase() }
            .filter { it.isNotEmpty() }

        val messages = mutableListOf<String>()
        val currentMulti = StringBuilder()

        fun flushMulti() {
            if (currentMulti.isNotEmpty()) {
                messages.add(currentMulti.toString())
                currentMulti.setLength(0)
            }
        }

        for (line in lines) {
            val isIndexed = line.matches(Regex("^[0-9A-F]:.*"))
            val body = line
                .replace(Regex("^[0-9A-F]:"), "")
                .replace(" ", "")
            if (body.isEmpty() || body.length % 2 != 0 || !body.matches(Regex("^[0-9A-F]+$"))) {
                continue
            }
            if (isIndexed) {
                if (line.startsWith("0:")) flushMulti()
                currentMulti.append(body)
            } else {
                flushMulti()
                messages.add(body)
            }
        }
        flushMulti()
        return messages
    }

    /** Parses standard OBD-II Mode 03 (`43`) or Mode 07 (`47`) CAN ISO 15765-4 DTC responses. */
    fun parseObdDtcs(rawResponse: String, isPending: Boolean, ecu: EcuTarget): List<DtcEntry> {
        if (isElmError(rawResponse)) return emptyList()
        val header = if (isPending) "47" else "43"
        val expectedReqSid = if (isPending) "07" else "03"
        val entries = mutableListOf<DtcEntry>()
        val seenCodes = mutableSetOf<String>()

        for (msg in splitResponseMessages(rawResponse)) {
            if (msg.startsWith("7F$expectedReqSid")) continue
            if (!msg.startsWith(header)) continue

            val bytes = msg.substring(header.length)
                .chunked(2)
                .mapNotNull { if (it.length == 2) it.toIntOrNull(16) else null }

            if (bytes.isEmpty()) continue

            // ISO 15765-4 (CAN 11-bit 500k): first byte after 43/47 is ALWAYS the DTC count byte.
            val count = bytes[0]
            if (count <= 0) continue

            var pairIdx = 0
            var byteIdx = 1
            while (pairIdx < count && byteIdx + 1 < bytes.size) {
                val hi = bytes[byteIdx]
                val lo = bytes[byteIdx + 1]
                // Skip padding / empty slots
                if (!(hi == 0x00 && lo == 0x00) && !(hi == 0xFF && lo == 0xFF)) {
                    val code = decodeDtcCode(hi, lo)
                    if (seenCodes.add(code)) {
                        entries.add(
                            DtcEntry(
                                code = code,
                                description = DtcDictionary.describe(code),
                                isPending = isPending,
                                ecu = ecu,
                            )
                        )
                    }
                }
                pairIdx++
                byteIdx += 2
            }
        }
        return entries
    }

    /**
     * Parses UDS ReadDTCInformation `19 02 09` (`59 02 <availMask> [<DTC hi> <mid> <ftb> <status>]...`).
     * Filters out zero/FF padding and inactive records that don't have testFailed (0x01) or confirmed (0x08).
     */
    fun parseUdsDtcs(rawResponse: String, ecu: EcuTarget): DiagnosticResult<List<DtcEntry>> {
        if (isElmError(rawResponse)) {
            return DiagnosticResult.Failure(elmErrorMessage(rawResponse), rawResponse.trim())
        }
        val messages = splitResponseMessages(rawResponse)
        val positiveMsg = messages.firstOrNull { it.startsWith("5902") }
        if (positiveMsg == null) {
            val payload = extractPayloadHex(rawResponse)
            parseNegativeResponse(payload)?.let { (nrc, msg) ->
                return DiagnosticResult.Failure(msg, payload, nrc)
            }
            return DiagnosticResult.Failure("Unexpected UDS DTC response", payload)
        }

        val rest = positiveMsg.substring(4)
        // Only "59 02 <availabilityMask>" with no DTC records
        if (rest.length <= 2) return DiagnosticResult.Success(emptyList(), positiveMsg)

        // Skip status availability mask byte
        val recordHex = rest.substring(2)
        val entries = mutableListOf<DtcEntry>()
        val seenCodes = mutableSetOf<String>()
        var i = 0
        while (i + 8 <= recordHex.length) {
            val hi = recordHex.substring(i, i + 2).toIntOrNull(16) ?: break
            val lo = recordHex.substring(i + 2, i + 4).toIntOrNull(16) ?: break
            val ftb = recordHex.substring(i + 4, i + 6)
            val status = recordHex.substring(i + 6, i + 8)
            val statusInt = status.toIntOrNull(16) ?: 0
            i += 8

            // Skip empty / padding records
            if ((hi == 0x00 && lo == 0x00) || (hi == 0xFF && lo == 0xFF)) continue
            // Match requested mask 0x09 (testFailed = 0x01 | confirmedDTC = 0x08)
            if ((statusInt and 0x09) == 0) continue

            val code = decodeDtcCode(hi, lo)
            val displayCode = if (ftb == "00") code else "$code-$ftb"
            if (seenCodes.add(displayCode)) {
                entries.add(
                    DtcEntry(
                        code = displayCode,
                        description = DtcDictionary.describe(code),
                        isPending = (statusInt and 0x08) == 0 && (statusInt and 0x04) != 0,
                        ecu = ecu,
                        rawStatusHex = status,
                    )
                )
            }
        }
        return DiagnosticResult.Success(entries, positiveMsg)
    }

    fun decodeDtcCode(hi: Int, lo: Int): String {
        val prefix = when ((hi shr 6) and 0x03) {
            0 -> 'P'
            1 -> 'C'
            2 -> 'B'
            else -> 'U'
        }
        val d1 = (hi shr 4) and 0x03
        val d2 = (hi and 0x0F).toString(16).uppercase()
        val d3 = ((lo shr 4) and 0x0F).toString(16).uppercase()
        val d4 = (lo and 0x0F).toString(16).uppercase()
        return "$prefix$d1$d2$d3$d4"
    }

    /**
     * Parses a vehicle VIN from either:
     * - Standard OBD-II Mode 09 PID 02 (`49 02 <count> <17 ASCII bytes>`)
     * - UDS ReadDataByIdentifier F190 (`62 F1 90 <17 ASCII bytes>`)
     */
    fun parseVin(rawResponse: String): String? {
        if (isElmError(rawResponse)) return null
        for (msg in splitResponseMessages(rawResponse)) {
            val dataHex = when {
                msg.startsWith("4902") -> {
                    val afterHeader = msg.substring(4)
                    // Skip the 1-byte message count (usually "01") before ASCII VIN bytes
                    if (afterHeader.length > 2) afterHeader.substring(2) else continue
                }
                msg.startsWith("62F190") -> msg.substring(6)
                else -> continue
            }

            val chars = StringBuilder()
            var i = 0
            while (i + 2 <= dataHex.length) {
                val b = dataHex.substring(i, i + 2).toIntOrNull(16) ?: break
                i += 2
                if (b in 0x20..0x7E) {
                    val ch = b.toChar().uppercaseChar()
                    if (ch in 'A'..'Z' || ch in '0'..'9') {
                        chars.append(ch)
                    }
                }
            }

            val candidate = chars.toString()
                .let { if (it.length > 17) it.substring(0, 17) else it }

            if (
                candidate.length in 11..17 &&
                !candidate.all { it == '0' } &&
                !candidate.all { it == 'F' }
            ) {
                return candidate
            }
        }
        return null
    }
}
