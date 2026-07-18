package com.lanflow.printconnector

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.OutputStream
import java.util.UUID

sealed interface PrintTransportResult {
    data object Success : PrintTransportResult
    data class Failure(val reason: String) : PrintTransportResult
}

class SppPrinterSession internal constructor(
    private val output: OutputStream,
    private val chunkSize: Int,
    private val interChunkDelayMs: Long,
    private val connectionCancelled: () -> Boolean = { false },
) {
    /** Keep each write bounded because many low-cost SPP printers have small receive buffers. */
    suspend fun write(bytes: ByteArray, isCancelled: () -> Boolean = { false }) {
        var offset = 0
        while (offset < bytes.size) {
            if (connectionCancelled() || isCancelled()) {
                throw CancellationException("Print job was cancelled")
            }
            val count = minOf(chunkSize, bytes.size - offset)
            output.write(bytes, offset, count)
            output.flush()
            offset += count
            if (offset < bytes.size && interChunkDelayMs > 0) delay(interChunkDelayMs)
        }
    }
}

/** Serializes complete RFCOMM jobs and keeps one socket open for every page in a PDF. */
class SppPrinterTransport(private val context: Context) {
    companion object {
        val SERIAL_PORT_PROFILE_UUID: UUID =
            UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
        private val jobMutex = Mutex()
    }

    private val connectionOwner = CancellableResourceOwner()

    /** BluetoothSocket.close() aborts a blocking connect/read/write from the cancellation path. */
    fun cancelActiveSession() {
        connectionOwner.cancel()
    }

    suspend fun withSession(
        settings: ConnectorSettings,
        block: suspend (SppPrinterSession) -> Unit,
    ): PrintTransportResult = jobMutex.withLock {
        withContext(Dispatchers.IO) {
            try {
                if (connectionOwner.isCancellationRequested) {
                    throw CancellationException("Print job was cancelled")
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) !=
                    PackageManager.PERMISSION_GRANTED
                ) {
                    return@withContext PrintTransportResult.Failure("Bluetooth permission is required")
                }

                @Suppress("DEPRECATION")
                val adapter = BluetoothAdapter.getDefaultAdapter()
                    ?: return@withContext PrintTransportResult.Failure("Bluetooth is not available")
                if (!adapter.isEnabled) {
                    return@withContext PrintTransportResult.Failure("Bluetooth is disabled")
                }
                val address = settings.printerAddress
                    ?: return@withContext PrintTransportResult.Failure("No printer is configured")
                val device = adapter.bondedDevices.firstOrNull { it.address == address }
                    ?: return@withContext PrintTransportResult.Failure("Saved printer is no longer paired")

                val socket = device.createRfcommSocketToServiceRecord(SERIAL_PORT_PROFILE_UUID)
                if (!connectionOwner.attach(socket)) {
                    throw CancellationException("Print job was cancelled")
                }
                try {
                    socket.use {
                        socket.connect()
                        socket.outputStream.use { output ->
                            block(
                                SppPrinterSession(
                                    output = output,
                                    chunkSize = settings.chunkSize.coerceIn(256, 8192),
                                    interChunkDelayMs = settings.interChunkDelayMs.coerceIn(0, 2000),
                                    connectionCancelled = { connectionOwner.isCancellationRequested },
                                ),
                            )
                        }
                    }
                } finally {
                    connectionOwner.release(socket)
                }
                if (connectionOwner.isCancellationRequested) {
                    throw CancellationException("Print job was cancelled")
                }
                PrintTransportResult.Success
            } catch (error: CancellationException) {
                throw error
            } catch (error: IOException) {
                if (connectionOwner.isCancellationRequested) {
                    throw CancellationException("Print job was cancelled", error)
                }
                PrintTransportResult.Failure("SPP write failed: ${error.message ?: "connection error"}")
            } catch (error: SecurityException) {
                PrintTransportResult.Failure("Bluetooth permission was revoked")
            }
        }
    }

    suspend fun write(settings: ConnectorSettings, bytes: ByteArray): PrintTransportResult =
        withSession(settings) { it.write(bytes) }
}
