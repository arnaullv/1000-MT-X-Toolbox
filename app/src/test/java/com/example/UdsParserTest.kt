package com.example

import com.example.protocol.DiagnosticResult
import com.example.protocol.EcuTarget
import com.example.protocol.MtxProtocolProfile
import com.example.protocol.MtxProtocolSpec
import com.example.protocol.MtxSecurity
import com.example.protocol.UdsParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UdsParserTest {

    @Test
    fun verifiedGenerateKeyExMatchesReferenceAlgorithm() {
        // Hand-computed from cfmoto.py compute_key(seed=11223344, const=34662E8D):
        // b0=25, b1=44, b2=1D, b3=C9
        // k0=C0, k1=((C9&EF)*4)&FF | (44&3) = (C9*4)&FF = 24 | 00 = 24
        // shifted=(44>>2)=11; k2=((11^25)&3F)^25 = (34&3F)^25 = 34^25 = 11
        // k3=((25<<4)&FF)|(1D&0F) = 50|0D = 5D
        val key = MtxSecurity.computeKeyHex("11223344", MtxSecurity.DASH_KEY_CONST_HEX)
        assertEquals("C024115D", key)

        // Check arithmetic right shift sign-extension when bit 7 of b1 is set:
        // seed=00 80 00 00, const=00 00 00 00 -> b=(00,80,00,00)
        // shifted = (0x80>>2)|0xC0 = 0xE0; k2 = ((0xE0^0)&0x3F)^0 = 0x20
        val signKey = MtxSecurity.computeKeyHex("00800000", "00000000")
        assertEquals("00002000", signKey)

        assertEquals("11223344", MtxSecurity.extractSeedHex("67 01 11 22 33 44"))

        // Confirmed real CF900-2H Engine ECU (MSE8.0_ECU.dll) unlock exchange:
        // 2701 -> 67 01 2B 7C A8 42 ; 2702 708ECB8B -> 67 02
        val engineKey = MtxSecurity.computeKeyHex("2B7CA842", MtxSecurity.ENGINE_KEY_CONST_HEX)
        assertEquals("708ECB8B", engineKey)
    }

    @Test
    fun parsesStandardObdAndCf9002LivePids() {
        assertEquals(3000, UdsParser.parseRpm("41 0C 2E E0"))
        assertEquals(82, UdsParser.parseSpeedKmh("41 0D 52"))
        assertEquals(88, UdsParser.parseCoolantTempC("41 05 80"))
        assertEquals(25, UdsParser.parseIntakeTempC("41 0F 41"))
        assertEquals(12.6, UdsParser.parseVoltage("12.6V")!!, 0.01)
        assertEquals(0.45, UdsParser.parseO2Voltage("41 14 5A 80", "14")!!, 0.01)

        // Real CF9002 Engine DIDs
        assertEquals("N", UdsParser.parseGear("62 01 32 00"))
        assertEquals("4", UdsParser.parseGear("62 01 32 04"))
        assertEquals(2.50, UdsParser.parseShifterVoltage("62 03 21 02 00")!!, 0.01)
        assertEquals(12.4, UdsParser.parseEcuBatteryVoltage("62 01 0A 7C")!!, 0.01)
        assertEquals(1500, UdsParser.parseEcuRpm("62 01 04 0B B8"))
    }

    @Test
    fun parsesTpmsMultiFrameAndLearnPollStatus() {
        val multiFrame = """
            0: 62 08 02 1A 2B 3C 4D
            1: 5E 6F 7A 8B
        """.trimIndent()
        assertEquals("1A2B3C4D" to "5E6F7A8B", UdsParser.parseTpmsIds(multiFrame))
        assertEquals(2, UdsParser.parseTpmsLearnPollStatus("71 03 53 90 02", "5390"))
        assertEquals(0, UdsParser.parseTpmsLearnPollStatus("71 03 53 91 00", "5391"))
    }

    @Test
    fun parsesServiceCountAndBuildsConfirmedResetCommands() {
        val countResult = UdsParser.parseDidBytes("62 F2 05 03", "F205")
        assertTrue(countResult is DiagnosticResult.Success)
        assertEquals(3, UdsParser.parseUnsignedInt((countResult as DiagnosticResult.Success).data))

        val kmResult = UdsParser.parseDidBytes("62 F2 06 13 88", "F206")
        assertTrue(kmResult is DiagnosticResult.Success)
        assertEquals(5000, UdsParser.parseUnsignedInt((kmResult as DiagnosticResult.Success).data))

        val profile = MtxProtocolProfile()
        assertEquals("714", profile.dashboardTxId)
        assertEquals("794", profile.dashboardRxId)
        assertEquals("7E1", profile.absTxId)
        assertEquals("7E9", profile.absRxId)
        assertEquals("2EF2061388", MtxProtocolSpec.buildWriteServiceKmCommand(profile, 5000))
        // Confirmed real-bike F200 reset command: 2E F2 00 01
        assertEquals("2EF20001", MtxProtocolSpec.buildDefaultServiceResetCommand(profile))
    }

    @Test
    fun parsesNegativeResponseAndDtcs() {
        val result = UdsParser.parseDidBytes("7F 2E 33", "F206")
        assertTrue(result is DiagnosticResult.Failure)
        assertEquals("33", (result as DiagnosticResult.Failure).nrcHex)

        val obd = UdsParser.parseObdDtcs("43 02 01 18 05 20", isPending = false, ecu = EcuTarget.ENGINE)
        assertEquals(2, obd.size)
        assertEquals("P0118", obd[0].code)
        assertEquals("P0520", obd[1].code)

        val uds = UdsParser.parseUdsDtcs("59 02 FF 40 31 00 09", EcuTarget.ABS)
        assertTrue(uds is DiagnosticResult.Success)
        val entries = (uds as DiagnosticResult.Success).data
        assertEquals(1, entries.size)
        assertEquals("C0031", entries[0].code)
        assertNotNull(entries[0].description)
    }

    @Test
    fun avoidsPhantomObdDtcsOnNoFaultMultiEcuAndPaddedReplies() {
        // Regression: broadcast 7DF caused multiple ECUs to reply "43 00" / "47 00",
        // which previously merged into phantom C0300 / C0700.
        assertTrue(UdsParser.parseObdDtcs("43 00\n43 00", isPending = false, ecu = EcuTarget.ENGINE).isEmpty())
        assertTrue(UdsParser.parseObdDtcs("47 00\r47 00", isPending = true, ecu = EcuTarget.ENGINE).isEmpty())
        assertTrue(UdsParser.parseObdDtcs("43 00 00 00", isPending = false, ecu = EcuTarget.ENGINE).isEmpty())
        assertTrue(UdsParser.parseObdDtcs("43 00 00 00 00 00", isPending = false, ecu = EcuTarget.ENGINE).isEmpty())
        assertTrue(UdsParser.parseObdDtcs("7F 03 11", isPending = false, ecu = EcuTarget.ENGINE).isEmpty())

        // Real single-ECU Mode 03 reply with trailing zero padding
        val singlePadded = UdsParser.parseObdDtcs("43 01 01 18 00 00", isPending = false, ecu = EcuTarget.ENGINE)
        assertEquals(1, singlePadded.size)
        assertEquals("P0118", singlePadded[0].code)

        // Multi-frame ISO-TP Mode 03 reply with length line and zero padding
        val multiFrame = """
            00A
            0: 43 02 01 18 05 20
            1: 00 00 00 00 00 00
        """.trimIndent()
        val parsedMulti = UdsParser.parseObdDtcs(multiFrame, isPending = false, ecu = EcuTarget.ENGINE)
        assertEquals(2, parsedMulti.size)
        assertEquals("P0118", parsedMulti[0].code)
        assertEquals("P0520", parsedMulti[1].code)
    }

    @Test
    fun filtersUdsPaddingAndInactiveDtcs() {
        // Zero and FF padding must not decode as phantom P0000
        val zeroPad = UdsParser.parseUdsDtcs("59 02 FF 00 00 00 00", EcuTarget.ABS)
        assertTrue(zeroPad is DiagnosticResult.Success)
        assertTrue((zeroPad as DiagnosticResult.Success).data.isEmpty())

        val ffPad = UdsParser.parseUdsDtcs("59 02 FF FF FF FF FF", EcuTarget.ABS)
        assertTrue(ffPad is DiagnosticResult.Success)
        assertTrue((ffPad as DiagnosticResult.Success).data.isEmpty())

        // Inactive records (status 0x00 and 0x20 testFailedSinceLastClear only) must be skipped
        val inactiveOnly = UdsParser.parseUdsDtcs("59 02 FF 40 31 00 00 01 18 00 20", EcuTarget.DASHBOARD)
        assertTrue(inactiveOnly is DiagnosticResult.Success)
        assertTrue((inactiveOnly as DiagnosticResult.Success).data.isEmpty())

        // Mixed reply with inactive, padding, confirmed (0x08), testFailed (0x01), and active+confirmed (0x09)
        val mixed = """
            018
            0: 59 02 FF 40 31 00 00
            1: 40 32 00 09 01 18 00 01
            2: 05 20 00 08 00 00 00 00
        """.trimIndent()
        val mixedRes = UdsParser.parseUdsDtcs(mixed, EcuTarget.ABS)
        assertTrue(mixedRes is DiagnosticResult.Success)
        val codes = (mixedRes as DiagnosticResult.Success).data.map { it.code }
        assertEquals(listOf("C0032", "P0118", "P0520"), codes)

        // Response pending (7F 19 78) followed by empty positive reply
        val pendingThenEmpty = UdsParser.parseUdsDtcs("7F 19 78\r59 02 FF", EcuTarget.BCM)
        assertTrue(pendingThenEmpty is DiagnosticResult.Success)
        assertTrue((pendingThenEmpty as DiagnosticResult.Success).data.isEmpty())
    }

    @Test
    fun parsesVinFromObdMode09AndUdsF190() {
        val sampleVin = "LCE266123S6000123"
        val vinBytesHex = sampleVin.map { "%02X".format(it.code) }

        // Multi-frame ISO-TP Mode 09 02 reply (length line + 0:, 1:, 2:)
        val mode09Payload = listOf("49", "02", "01") + vinBytesHex
        val multiFrameMode09 = """
            014
            0: ${mode09Payload.subList(0, 6).joinToString(" ")}
            1: ${mode09Payload.subList(6, 13).joinToString(" ")}
            2: ${mode09Payload.subList(13, 20).joinToString(" ")}
        """.trimIndent()
        assertEquals(sampleVin, UdsParser.parseVin(multiFrameMode09))

        // Single-line Mode 09 02 reply
        val singleLineMode09 = mode09Payload.joinToString(" ")
        assertEquals(sampleVin, UdsParser.parseVin(singleLineMode09))

        // UDS 22 F1 90 reply with trailing 00 padding
        val udsF190 = (listOf("62", "F1", "90") + vinBytesHex + listOf("00", "00")).joinToString(" ")
        assertEquals(sampleVin, UdsParser.parseVin(udsF190))

        // Invalid / unavailable responses must return null
        assertEquals(null, UdsParser.parseVin("NO DATA"))
        assertEquals(null, UdsParser.parseVin("7F 09 11"))
        val allZeros = (listOf("49", "02", "01") + List(17) { "30" }).joinToString(" ")
        assertEquals(null, UdsParser.parseVin(allZeros))
    }

    @Test
    fun parsesShifterStatusAndGearDeviationAngle() {
        assertEquals("01", UdsParser.parseSingleByteHex("62 02 53 01", "0253"))
        assertEquals("00", UdsParser.parseSingleByteHex("62 02 54 00", "0254"))
        assertEquals("03", UdsParser.parseSingleByteHex("62 02 53 03", "0253"))
        assertEquals("01", UdsParser.parseSingleByteHex("62 02 40 01", "0240"))
        assertEquals(null, UdsParser.parseSingleByteHex("7F 22 31", "0253"))

        // DID 0231: raw 0x0014 (20) * 0.05 = 1.00 deg
        assertEquals(1.00, UdsParser.parseGearDevAngleDeg("62 02 31 00 14")!!, 0.001)
    }
}

