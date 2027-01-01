package com.example.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.protocol.ConnectionState
import com.example.protocol.LogDirection
import com.example.protocol.MtxProtocolProfile
import com.example.protocol.MtxProtocolSpec
import com.example.protocol.PairedAdapter
import com.example.protocol.UdsParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

class Elm327BluetoothClient(
    private val context: Context,
    private val onLog: (LogDirection, String) -> Unit,
) {
    private val sppUuid: UUID = UUID.fromString(MtxProtocolSpec.SPP_UUID)
    private val ioMutex = Mutex()

    private var socket: BluetoothSocket? = null
    private var inputStream: InputStream? = null
    private var outputStream: OutputStream? = null
    private var currentHeader: String? = null
    private var isStnChipset: Boolean = false

    private val bluetoothAdapter: BluetoothAdapter?
        get() = context.getSystemService(BluetoothManager::class.java)?.adapter

    fun isBluetoothEnabled(): Boolean = bluetoothAdapter?.isEnabled == true

    fun hasRequiredPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH) ==
                PackageManager.PERMISSION_GRANTED
        }
    }

    fun requiredRuntimePermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN,
            )
        } else {
            emptyArray()
        }
    }

    @SuppressLint("MissingPermission")
    fun listPairedDevices(): List<PairedAdapter> {
        if (!hasRequiredPermissions() || !isBluetoothEnabled()) return emptyList()
        val adapter = bluetoothAdapter ?: return emptyList()
        return try {
            adapter.bondedDevices
                .orEmpty()
                .map { device ->
                    val name = device.name?.takeIf { it.isNotBlank() } ?: "Unknown Device"
                    val lower = name.lowercase()
                    val likely = lower.contains("obd") ||
                        lower.contains("elm") ||
                        lower.contains("stn") ||
                        lower.contains("vlink") ||
                        lower.contains("vgate") ||
                        lower.contains("carista") ||
                        lower.contains("scan")
                    PairedAdapter(
                        name = name,
                        address = device.address,
                        isLikelyObd = likely,
                    )
                }
                .sortedWith(compareByDescending<PairedAdapter> { it.isLikelyObd }.thenBy { it.name })
        } catch (_: SecurityException) {
            emptyList()
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun connect(
        address: String,
        displayName: String,
        profile: MtxProtocolProfile,
    ): ConnectionState = withContext(Dispatchers.IO) {
        if (!hasRequiredPermissions()) {
            return@withContext ConnectionState.Error("Bluetooth permission is required.")
        }
        val adapter = bluetoothAdapter
            ?: return@withContext ConnectionState.Error("Bluetooth is not available on this device.")
        if (!adapter.isEnabled) {
            return@withContext ConnectionState.Error("Bluetooth is turned off.")
        }

        disconnectInternal()

        try {
            adapter.cancelDiscovery()
        } catch (_: SecurityException) {
        }

        val device: BluetoothDevice = try {
            adapter.getRemoteDevice(address)
        } catch (_: IllegalArgumentException) {
            return@withContext ConnectionState.Error("Invalid Bluetooth device address.")
        }

        var connectedSocket: BluetoothSocket? = null
        try {
            onLog(LogDirection.INFO, "Opening RFCOMM SPP link to $displayName ($address)…")
            connectedSocket = try {
                val s = device.createRfcommSocketToServiceRecord(sppUuid)
                s.connect()
                s
            } catch (_: IOException) {
                val insecure = device.createInsecureRfcommSocketToServiceRecord(sppUuid)
                insecure.connect()
                insecure
            }

            socket = connectedSocket
            inputStream = connectedSocket.inputStream
            outputStream = connectedSocket.outputStream
            currentHeader = null

            // Reset & detect STN (OBDLink LX) vs standard ELM327
            sendRawUnlocked("ATZ", timeoutMs = 3000)
            sendRawUnlocked("ATE0")
            sendRawUnlocked("ATL0")

            val stnProbe = sendRawUnlocked("STI", timeoutMs = 1000)
            isStnChipset = stnProbe.contains("STN", ignoreCase = true) ||
                displayName.contains("OBDLink", ignoreCase = true)

            if (isStnChipset) {
                // Exact confirmed OBDLink LX / STN init sequence from arnaullv/Cfmoto-MTX-1000-OBD
                onLog(LogDirection.INFO, "STN chipset detected — applying CF9002 flow-control init.")
                for (cmd in MtxProtocolSpec.STN_INIT_COMMANDS.drop(2)) {
                    sendRawUnlocked(cmd, timeoutMs = 1200)
                }
                currentHeader = profile.dashboardTxId
            } else {
                onLog(LogDirection.INFO, "Standard ELM327 mode — applying ISO 15765-4 CAN 11/500.")
                sendRawUnlocked(profile.obdProtocolCommand.ifBlank { "ATSP6" })
                sendRawUnlocked("ATH0")
                sendRawUnlocked("ATCAF1")
                sendRawUnlocked("ATSTFF")
                sendRawUnlocked("ATSH${profile.dashboardTxId}")
                sendRawUnlocked("ATCRA${profile.dashboardRxId}")
                sendRawUnlocked("ATFCSH${profile.dashboardTxId}")
                sendRawUnlocked("ATFCSD300000")
                sendRawUnlocked("ATFCSM1")
                currentHeader = profile.dashboardTxId
            }

            val adapterId = sendRawUnlocked("ATI")
                .replace("\r", " ")
                .replace("\n", " ")
                .trim()
                .ifBlank { if (isStnChipset) "OBDLink / STN" else "ELM327 Compatible" }

            val voltage = UdsParser.parseVoltage(sendRawUnlocked("ATRV"))
            val protoDesc = sendRawUnlocked("ATDP")
                .replace("\r", " ")
                .replace("\n", " ")
                .trim()
                .ifBlank { if (isStnChipset) "ISO 15765-4 (CAN 11/500, STP33)" else profile.obdProtocolCommand }

            onLog(LogDirection.INFO, "Connected: $adapterId • $protoDesc")

            ConnectionState.Connected(
                deviceName = displayName,
                address = address,
                adapterId = adapterId,
                protocolName = protoDesc,
                isStnAdapter = isStnChipset,
                isElm327Like = !isStnChipset,
                batteryVoltage = voltage,
            )
        } catch (e: IOException) {
            try {
                connectedSocket?.close()
            } catch (_: IOException) {
            }
            disconnectInternal()
            val msg = "Could not connect to $displayName. Confirm adapter is powered and in range."
            onLog(LogDirection.ERROR, "$msg (${e.message ?: "IOException"})")
            ConnectionState.Error(msg)
        } catch (_: SecurityException) {
            disconnectInternal()
            ConnectionState.Error("Bluetooth permission denied.")
        }
    }

    suspend fun disconnect() = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            disconnectInternal()
            onLog(LogDirection.INFO, "Disconnected from adapter.")
        }
    }

    private fun disconnectInternal() {
        try {
            inputStream?.close()
        } catch (_: IOException) {
        }
        try {
            outputStream?.close()
        } catch (_: IOException) {
        }
        try {
            socket?.close()
        } catch (_: IOException) {
        }
        inputStream = null
        outputStream = null
        socket = null
        currentHeader = null
        isStnChipset = false
    }

    fun isConnected(): Boolean = socket?.isConnected == true

    suspend fun sendCommand(
        command: String,
        timeoutMs: Long = 2200,
    ): String = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            if (!isConnected()) throw IOException("Not connected to adapter.")
            sendRawUnlocked(command, timeoutMs)
        }
    }

    /**
     * Switches CAN header, RX filter, and STN flow-control pair (`STCFCPA`) when addressing a module.
     * Matches cfmoto.py exactly so long multi-frame replies (e.g., TPMS 220802) never drop.
     */
    suspend fun sendWithTargetHeader(
        txHeader: String,
        rxFilter: String,
        command: String,
        timeoutMs: Long = 2500,
    ): String = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            if (!isConnected()) throw IOException("Not connected to adapter.")
            val cleanTx = txHeader.trim().uppercase()
            val cleanRx = rxFilter.trim().uppercase()
            if (cleanTx.isNotEmpty() && currentHeader != cleanTx) {
                sendRawUnlocked("ATSH$cleanTx", 1000)
                if (cleanRx.isNotEmpty()) {
                    sendRawUnlocked("ATCRA$cleanRx", 1000)
                    if (isStnChipset) {
                        sendRawUnlocked("STCFCPA$cleanTx,$cleanRx", 1000)
                    }
                }
                sendRawUnlocked("ATFCSH$cleanTx", 1000)
                currentHeader = cleanTx
            }
            sendRawUnlocked(command, timeoutMs)
        }
    }

    suspend fun sendStnRawFrame(
        txHeader: String,
        dataHex: String,
        timeoutMs: Long = 3500,
    ): String = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            if (!isConnected()) throw IOException("Not connected to adapter.")
            if (isStnChipset) {
                sendRawUnlocked("STPX H:${txHeader.trim().uppercase()}, D:${dataHex.trim().uppercase()}, R:1", timeoutMs)
            } else {
                sendRawUnlocked("ATSH${txHeader.trim().uppercase()}", 1000)
                currentHeader = txHeader.trim().uppercase()
                sendRawUnlocked(dataHex.trim().uppercase(), timeoutMs)
            }
        }
    }

    suspend fun resetToStandardObdHeader() = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            if (!isConnected()) return@withLock
            if (currentHeader != "7DF") {
                sendRawUnlocked("ATCRA", 800)
                sendRawUnlocked("ATSH7DF", 800)
                currentHeader = "7DF"
            }
        }
    }

    private fun sendRawUnlocked(command: String, timeoutMs: Long = 2200): String {
        val out = outputStream ?: throw IOException("Output stream closed")
        val input = inputStream ?: throw IOException("Input stream closed")

        while (input.available() > 0) {
            input.read()
        }

        val cleanCmd = command.trim().uppercase()
        onLog(LogDirection.TX, cleanCmd)

        out.write("$cleanCmd\r".toByteArray(Charsets.US_ASCII))
        out.flush()

        val sb = StringBuilder()
        val deadline = System.currentTimeMillis() + timeoutMs
        val buffer = ByteArray(256)

        while (System.currentTimeMillis() < deadline) {
            if (input.available() > 0) {
                val count = input.read(buffer)
                if (count > 0) {
                    val chunk = String(buffer, 0, count, Charsets.US_ASCII)
                    sb.append(chunk)
                    if (chunk.contains('>')) break
                }
            } else {
                Thread.sleep(15)
            }
        }

        val response = sb.toString().replace(">", "").trim()
        onLog(LogDirection.RX, response.ifEmpty { "(timeout)" })
        return response
    }
}
