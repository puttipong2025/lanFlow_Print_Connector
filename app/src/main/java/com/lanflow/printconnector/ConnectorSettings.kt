package com.lanflow.printconnector

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.connectorSettingsDataStore by preferencesDataStore(name = "connector_settings")

data class ConnectorSettings(
    val printerAddress: String? = null,
    val printerName: String? = null,
    val chunkSize: Int = 2048,
    val interChunkDelayMs: Long = 30,
    val rasterThreshold: Int = BitmapEscPosEncoder.DEFAULT_THRESHOLD,
    val bottomGuardDots: Int = BitmapEscPosEncoder.DEFAULT_BOTTOM_GUARD_DOTS,
    val rasterBandHeightDots: Int = BitmapEscPosEncoder.DEFAULT_BAND_HEIGHT_DOTS,
    val gsV0Mode: EscPosRasterEncoder.GsV0Mode = EscPosRasterEncoder.GsV0Mode.NORMAL_BINARY,
    val feedLines: Int = 4,
    val cutAfterPrint: Boolean = true,
)

class ConnectorSettingsStore(context: Context) {
    private val dataStore = context.applicationContext.connectorSettingsDataStore
    private val address = stringPreferencesKey("printer_address")
    private val name = stringPreferencesKey("printer_name")
    private val chunkSize = intPreferencesKey("chunk_size")
    private val delayMs = intPreferencesKey("inter_chunk_delay_ms")
    private val rasterThreshold = intPreferencesKey("raster_threshold")
    private val bottomGuardDots = intPreferencesKey("bottom_guard_dots")
    private val rasterBandHeightDots = intPreferencesKey("raster_band_height_dots")
    private val gsV0Mode = stringPreferencesKey("gs_v_0_mode")
    private val feedLines = intPreferencesKey("feed_lines")
    private val cutAfterPrint = booleanPreferencesKey("cut_after_print")

    suspend fun get(): ConnectorSettings {
        val saved = dataStore.data.first()
        return ConnectorSettings(
            printerAddress = saved[address],
            printerName = saved[name],
            chunkSize = saved[chunkSize] ?: 2048,
            interChunkDelayMs = (saved[delayMs] ?: 30).toLong(),
            rasterThreshold = (saved[rasterThreshold] ?: BitmapEscPosEncoder.DEFAULT_THRESHOLD).coerceIn(0, 255),
            bottomGuardDots = (saved[bottomGuardDots] ?: BitmapEscPosEncoder.DEFAULT_BOTTOM_GUARD_DOTS).coerceIn(0, 512),
            rasterBandHeightDots = (saved[rasterBandHeightDots] ?: BitmapEscPosEncoder.DEFAULT_BAND_HEIGHT_DOTS)
                .coerceIn(32, 512),
            gsV0Mode = EscPosRasterEncoder.GsV0Mode.fromStoredValue(saved[gsV0Mode]),
            feedLines = saved[feedLines] ?: 4,
            cutAfterPrint = saved[cutAfterPrint] ?: true,
        )
    }

    suspend fun savePrinter(name: String, address: String) = dataStore.edit { it[this.name] = name; it[this.address] = address }
    suspend fun saveGsV0Mode(mode: EscPosRasterEncoder.GsV0Mode) =
        dataStore.edit { it[gsV0Mode] = mode.name }
    suspend fun forgetPrinter() = dataStore.edit { it.remove(address); it.remove(name) }
}
