package com.example.protocol

/**
 * Verified CFMoto 1000 MT-X (CF900-2H / CF9002) UDS & Security Access implementation.
 * Source: https://github.com/arnaullv/Test-Cfmoto-MTX-1000-OBD
 */
object MtxSecurity {

    // Verified GenerateKeyEx level-1 constants (identical key formula across all modules)
    const val DASH_KEY_CONST_HEX = "34662E8D"
    const val TPMS_KEY_CONST_HEX = "593E8824"
    const val MCU_KEY_CONST_HEX = "5A1C3368"
    const val TBOX_KEY_CONST_HEX = "2E4863B9"
    const val ENGINE_KEY_CONST_HEX = "D3522331" // Confirmed on real CF900-2H (MSE8.0_ECU.dll)

    fun hexToBytes(hex: String): ByteArray {
        val clean = hex.trim().uppercase().replace(" ", "")
        require(clean.length % 2 == 0) { "Hex string must have even length: $hex" }
        return ByteArray(clean.length / 2) { i ->
            clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }

    fun bytesToHex(bytes: ByteArray): String =
        bytes.joinToString("") { "%02X".format(it.toInt() and 0xFF) }

    /**
     * Exact algorithm recovered from DASH.dll / TPMS.dll / MCU.dll / TBOX.dll GenerateKeyEx
     * and verified against 200 random seeds + real CF900-2H bike unlock (`67 02`).
     */
    fun computeKey(seed: ByteArray, constBytes: ByteArray): ByteArray {
        require(seed.size == 4) { "Seed must be 4 bytes, got ${seed.size}" }
        require(constBytes.size == 4) { "Constant must be 4 bytes, got ${constBytes.size}" }

        val b0 = (seed[0].toInt() xor constBytes[0].toInt()) and 0xFF
        val b1 = (seed[1].toInt() xor constBytes[1].toInt()) and 0xFF
        val b2 = (seed[2].toInt() xor constBytes[2].toInt()) and 0xFF
        val b3 = (seed[3].toInt() xor constBytes[3].toInt()) and 0xFF

        val k0 = b3 and 0xF0
        val k1 = (((b3 and 0xEF) * 4) and 0xFF) or (b1 and 0x03)
        // Arithmetic right shift by 2 on signed 8-bit byte
        val shifted = if ((b1 and 0x80) != 0) ((b1 ushr 2) or 0xC0) and 0xFF else (b1 ushr 2) and 0xFF
        val k2 = ((shifted xor b0) and 0x3F) xor b0
        val k3 = ((b0 shl 4) and 0xFF) or (b2 and 0x0F)

        return byteArrayOf(k0.toByte(), k1.toByte(), k2.toByte(), k3.toByte())
    }

    fun computeKeyHex(seedHex: String, constHex: String): String =
        bytesToHex(computeKey(hexToBytes(seedHex), hexToBytes(constHex)))

    /** Extracts 4-byte seed from `67 01 <8 hex chars>` reply. */
    fun extractSeedHex(rawResponse: String): String? {
        val payload = UdsParser.extractPayloadHex(rawResponse)
        val match = Regex("6701([0-9A-F]{8})").find(payload)
        return match?.groupValues?.get(1)
    }
}
