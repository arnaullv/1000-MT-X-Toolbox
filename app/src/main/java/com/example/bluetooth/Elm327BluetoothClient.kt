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
import android.util.Log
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
    private val shouldLog: () -> Boolean = { true },
) {
    companion object {
        private const val TAG = "MTX-BT"
    }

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

    private fun log(dir: LogDirection, msg: String) {
        if (!shouldLog()) return
        when (dir) {
            LogDirection.ERROR -> Log.e(TAG, msg)
            else -> Log.d(TAG, "[$dir] $msg")
        }
        onLog(dir, msg)
    }

    @SuppressLint("MissingPermission")
    private fun openRfcommSocket(device: BluetoothDevice): BluetoothSocket {
        val errors = mutableListOf<String>()

        // Strategy 1: Standard secure SPP UUID
        run {
            var s: BluetoothSocket? = null
            try {
                log(LogDirection.INFO, "Attempt 1: secure RFCOMM SPP ($sppUuid)…")
                s = device.createRfcommSocketToServiceRecord(sppUuid)
                s.connect()
                log(LogDirection.INFO, "Secure RFCOMM SPP connected.")
                return s
            } catch (e: IOException) {
                errors.add("secure SPP: ${e.message ?: e.javaClass.simpleName}")
                log(LogDirection.ERROR, "Secure SPP failed: ${e.message ?: e.javaClass.simpleName}")
                try {
                    s?.close()
                } catch (_: IOException) {
                }
            }
        }

        Thread.sleep(300)

        // Strategy 2: Insecure SPP UUID (common for OBDLink LX / ELM327 on Android 12+)
        run {
            var s: BluetoothSocket? = null
            try {
                log(LogDirection.INFO, "Attempt 2: insecure RFCOMM SPP…")
                s = device.createInsecureRfcommSocketToServiceRecord(sppUuid)
                s.connect()
                log(LogDirection.INFO, "Insecure RFCOMM SPP connected.")
                return s
            } catch (e: IOException) {
                errors.add("insecure SPP: ${e.message ?: e.javaClass.simpleName}")
                log(LogDirection.ERROR, "Insecure SPP failed: ${e.message ?: e.javaClass.simpleName}")
                try {
                    s?.close()
                } catch (_: IOException) {
                }
            }
        }

        Thread.sleep(300)

        // Strategy 3: Direct RFCOMM channel 1 reflection fallback
        run {
            var s: BluetoothSocket? = null
            try {
                log(LogDirection.INFO, "Attempt 3: direct RFCOMM channel 1…")
                val method = device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
                s = method.invoke(device, 1) as BluetoothSocket
                s.connect()
                log(LogDirection.INFO, "Direct RFCOMM channel 1 connected.")
                return s
            } catch (e: Exception) {
                val cause = e.cause ?: e
                errors.add("channel 1: ${cause.message ?: cause.javaClass.simpleName}")
                log(LogDirection.ERROR, "Channel 1 failed: ${cause.message ?: cause.javaClass.simpleName}")
                try {
                    s?.close()
                } catch (_: IOException) {
                }
            }
        }

        throw IOException(errors.joinToString(" | "))
    }

    @SuppressLint("MissingPermission")
    suspend fun connect(
        address: String,
        displayName: String,
        profile: MtxProtocolProfile,
    ): ConnectionState = withContext(Dispatchers.IO) {
        if (!hasRequiredPermissions()) {
            log(LogDirection.ERROR, "Missing BLUETOOTH_CONNECT permission.")
            return@withContext ConnectionState.Error("Bluetooth permission is required.")
        }
        val adapter = bluetoothAdapter
            ?: return@withContext ConnectionState.Error("Bluetooth is not available on this device.")
        if (!adapter.isEnabled) {
            return@withContext ConnectionState.Error("Bluetooth is turned off.")
        }

        ioMutex.withLock {
            disconnectInternal()
        }

        try {
            adapter.cancelDiscovery()
        } catch (e: SecurityException) {
            log(LogDirection.INFO, "cancelDiscovery skipped: ${e.message}")
        }

        val device: BluetoothDevice = try {
            adapter.getRemoteDevice(address)
        } catch (_: IllegalArgumentException) {
            return@withContext ConnectionState.Error("Invalid Bluetooth device address.")
        }

        val bondState = try {
            device.bondState
        } catch (_: SecurityException) {
            -1
        }
        val uuidsStr = try {
            device.uuids?.joinToString(",") { it.uuid.toString() } ?: "none cached"
        } catch (_: SecurityException) {
            "unavailable"
        }
        log(
            LogDirection.INFO,
            "Connecting to '$displayName' ($address) • Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}) • bond=$bondState • UUIDs=$uuidsStr",
        )

        var connectedSocket: BluetoothSocket? = null
        try {
            connectedSocket = openRfcommSocket(device)
            socket = connectedSocket
            inputStream = connectedSocket.inputStream
            outputStream = connectedSocket.outputStream
            currentHeader = null

            // Give OBDLink LX Bluetooth link a moment to wake up before ATZ
            Thread.sleep(500)
            try {
                outputStream?.write("\r".toByteArray(Charsets.US_ASCII))
                outputStream?.flush()
                Thread.sleep(250)
            } catch (_: IOException) {
            }

            // Reset & detect STN (OBDLink LX) vs standard ELM327
            val atzReply = sendRawUnlocked("ATZ", timeoutMs = 3500)
            if (atzReply.isEmpty()) {
                log(LogDirection.ERROR, "ATZ returned no data — retrying wakeup + ATZ.")
                Thread.sleep(500)
                sendRawUnlocked("ATZ", timeoutMs = 3500)
            }
            sendRawUnlocked("ATE0", timeoutMs = 1500)
            sendRawUnlocked("ATL0", timeoutMs = 1500)

            val stnProbe = sendRawUnlocked("STI", timeoutMs = 1200)
            isStnChipset = stnProbe.contains("STN", ignoreCase = true) ||
                displayName.contains("OBDLink", ignoreCase = true)

            if (isStnChipset) {
                log(LogDirection.INFO, "STN chipset detected — applying CF9002 flow-control init.")
                for (cmd in MtxProtocolSpec.STN_INIT_COMMANDS.drop(2)) {
                    sendRawUnlocked(cmd, timeoutMs = 1500)
                }
                currentHeader = profile.dashboardTxId
            } else {
                log(LogDirection.INFO, "Standard ELM327 mode — applying ISO 15765-4 CAN 11/500.")
                sendRawUnlocked(profile.obdProtocolCommand.ifBlank { "ATSP6" }, timeoutMs = 1500)
                sendRawUnlocked("ATH0", timeoutMs = 1500)
                sendRawUnlocked("ATCAF1", timeoutMs = 1500)
                sendRawUnlocked("ATSTFF", timeoutMs = 1500)
                sendRawUnlocked("ATSH${profile.dashboardTxId}", timeoutMs = 1500)
                sendRawUnlocked("ATCRA${profile.dashboardRxId}", timeoutMs = 1500)
                sendRawUnlocked("ATFCSH${profile.dashboardTxId}", timeoutMs = 1500)
                sendRawUnlocked("ATFCSD300000", timeoutMs = 1500)
                sendRawUnlocked("ATFCSM1", timeoutMs = 1500)
                currentHeader = profile.dashboardTxId
            }

            val adapterId = sendRawUnlocked("ATI", timeoutMs = 1500)
                .replace("\r", " ")
                .replace("\n", " ")
                .trim()
                .ifBlank { if (isStnChipset) "OBDLink / STN" else "ELM327 Compatible" }

            val voltage = UdsParser.parseVoltage(sendRawUnlocked("ATRV", timeoutMs = 1500))
            val protoDesc = sendRawUnlocked("ATDP", timeoutMs = 1500)
                .replace("\r", " ")
                .replace("\n", " ")
                .trim()
                .ifBlank { if (isStnChipset) "ISO 15765-4 (CAN 11/500, STP33)" else profile.obdProtocolCommand }

            log(LogDirection.INFO, "Connected: $adapterId • $protoDesc • voltage=${voltage ?: "?"}V")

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
            ioMutex.withLock { disconnectInternal() }
            val detail = e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
            val msg = "Could not connect to $displayName ($detail). Close other OBD apps (like OBDLink) and retry."
            log(LogDirection.ERROR, msg)
            ConnectionState.Error(msg)
        } catch (e: SecurityException) {
            ioMutex.withLock { disconnectInternal() }
            val msg = "Bluetooth permission denied (${e.message ?: "SecurityException"})."
            log(LogDirection.ERROR, msg)
            ConnectionState.Error(msg)
        }
    }

    suspend fun disconnect() = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            disconnectInternal()
            log(LogDirection.INFO, "Disconnected from adapter.")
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
        log(LogDirection.TX, cleanCmd)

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
        log(LogDirection.RX, response.ifEmpty { "(timeout)" })
        return response
    }
}
