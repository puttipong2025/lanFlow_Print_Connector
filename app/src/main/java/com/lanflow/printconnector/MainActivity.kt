package com.lanflow.printconnector

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlertDialog
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var settingsStore: ConnectorSettingsStore
    private var currentSettings by mutableStateOf(ConnectorSettings())
    private var bluetoothPermissionGranted by mutableStateOf(false)
    private var bluetoothEnabled by mutableStateOf(false)
    private var diagnosticPrinting by mutableStateOf(false)
    private var diagnosticMessage by mutableStateOf<String?>(null)
    private var bluetoothReceiverRegistered = false
    private val bluetoothStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == BluetoothAdapter.ACTION_STATE_CHANGED) refreshBluetoothState()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settingsStore = ConnectorSettingsStore(applicationContext)
        refreshBluetoothState()
        lifecycleScope.launch { currentSettings = settingsStore.get() }
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    VirtualPrinterScreen()
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (!bluetoothReceiverRegistered) {
            ContextCompat.registerReceiver(
                this,
                bluetoothStateReceiver,
                IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            bluetoothReceiverRegistered = true
        }
        refreshBluetoothState()
    }

    override fun onResume() {
        super.onResume()
        refreshBluetoothState()
    }

    override fun onStop() {
        if (bluetoothReceiverRegistered) {
            unregisterReceiver(bluetoothStateReceiver)
            bluetoothReceiverRegistered = false
        }
        super.onStop()
    }

    @Composable
    private fun VirtualPrinterScreen() {
        val previewState by InMemoryPrintSpooler.state.collectAsStateWithLifecycle()
        val permissionLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions(),
        ) { refreshBluetoothState() }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("LanFlow Virtual Printer", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Chrome → Android Print Spooler → PDF Preview → Bluetooth SPP",
                style = MaterialTheme.typography.bodyMedium,
            )

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("การตั้งค่า", style = MaterialTheme.typography.titleMedium)
                    Text(
                        currentSettings.printerName?.let { "เครื่องพิมพ์: $it" }
                            ?: "ยังไม่ได้เลือกเครื่องพิมพ์ Bluetooth ที่จับคู่แล้ว",
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { requestRuntimePermissions(permissionLauncher) }) {
                            Text("อนุญาตสิทธิ์")
                        }
                        OutlinedButton(onClick = { chooseBondedPrinter() }) {
                            Text("เลือกเครื่องพิมพ์")
                        }
                    }
                    OutlinedButton(
                        onClick = { startActivity(Intent(Settings.ACTION_PRINT_SETTINGS)) },
                    ) {
                        Text("เปิดการตั้งค่าบริการพิมพ์")
                    }
                    OutlinedButton(
                        onClick = { chooseGsV0Mode() },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("รูปแบบ GS v 0: ${currentSettings.gsV0Mode.displayName}")
                    }
                    Button(
                        enabled = previewState is PrintPreviewState.Idle &&
                            !diagnosticPrinting &&
                            currentSettings.printerAddress != null &&
                            bluetoothPermissionGranted &&
                            bluetoothEnabled,
                        onClick = { printShortDiagnostic() },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (diagnosticPrinting) "กำลังพิมพ์ทดสอบ…" else "พิมพ์ทดสอบสั้น ๆ")
                    }
                    diagnosticMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
            }

            when (val state = previewState) {
                is PrintPreviewState.Idle -> Text(state.message)
                is PrintPreviewState.Preparing -> Text("กำลังสร้างพรีวิว: ${state.jobName}")
                is PrintPreviewState.Connecting -> {
                    Text("กำลังเชื่อมต่อ Bluetooth: ${state.jobName}")
                    OutlinedButton(
                        onClick = { cancelActivePrintJob() },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("ยกเลิก") }
                }
                is PrintPreviewState.Printing -> {
                    Text("กำลังพิมพ์ ${state.jobName}: หน้า ${state.page}/${state.pageCount}")
                    OutlinedButton(
                        onClick = { cancelActivePrintJob() },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("ยกเลิก") }
                }
                is PrintPreviewState.Ready -> PreviewCard(state)
            }
        }
    }

    @Composable
    private fun PreviewCard(state: PrintPreviewState.Ready) {
        val image = remember(state.bitmap) { state.bitmap.asImageBitmap() }
        Text(state.jobName, style = MaterialTheme.typography.titleMedium)
        Text("${state.media.label} • ${state.pageCount} หน้า • พรีวิวหน้าแรก")
        Card(modifier = Modifier.fillMaxWidth()) {
            Image(
                bitmap = image,
                contentDescription = "พรีวิวหน้าแรกของ ${state.jobName}",
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(state.bitmap.width.toFloat() / state.bitmap.height.coerceAtLeast(1)),
            )
        }
        Spacer(Modifier.height(4.dp))
        Text("งานจาก Chrome จะส่งผ่าน Bluetooth อัตโนมัติเมื่อพรีวิวพร้อม")
        OutlinedButton(
            onClick = { cancelActivePrintJob() },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("ยกเลิกงาน") }
        if (currentSettings.printerAddress == null) {
            Text("เลือกเครื่องพิมพ์ที่จับคู่แล้วก่อนส่งงาน")
        } else if (!bluetoothPermissionGranted) {
            Text("อนุญาต Bluetooth ก่อนส่งงาน")
        } else if (!bluetoothEnabled) {
            Text("เปิด Bluetooth ก่อนส่งงาน")
        }
    }

    private fun requestRuntimePermissions(
        launcher: androidx.activity.result.ActivityResultLauncher<Array<String>>,
    ) {
        val permissions = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(Manifest.permission.BLUETOOTH_CONNECT)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (permissions.isNotEmpty()) launcher.launch(permissions.toTypedArray())
    }

    @SuppressLint("MissingPermission")
    private fun chooseBondedPrinter() {
        if (!hasBluetoothPermission()) {
            showMessage("อนุญาต Bluetooth ก่อนเลือกเครื่องพิมพ์")
            return
        }
        @Suppress("DEPRECATION")
        val adapter = BluetoothAdapter.getDefaultAdapter()
        if (adapter == null || !adapter.isEnabled) {
            showMessage("เปิด Bluetooth แล้วลองอีกครั้ง")
            return
        }
        val devices = adapter.bondedDevices.sortedBy { it.name ?: it.address }
        if (devices.isEmpty()) {
            showMessage("ยังไม่มีอุปกรณ์ที่จับคู่ กรุณาจับคู่เครื่องพิมพ์ใน Android Settings ก่อน")
            return
        }
        AlertDialog.Builder(this)
            .setTitle("เลือกเครื่องพิมพ์ที่จับคู่แล้ว")
            .setItems(devices.map { "${it.name ?: "ไม่ทราบชื่อ"}\n${it.address}" }.toTypedArray()) { _, index ->
                val device = devices[index]
                lifecycleScope.launch {
                    settingsStore.savePrinter(device.name ?: "ไม่ทราบชื่อ", device.address)
                    currentSettings = settingsStore.get()
                    if (InMemoryPrintSpooler.state.value is PrintPreviewState.Ready) {
                        InMemoryPrintSpooler.print(applicationContext, currentSettings)
                    }
                }
            }
            .show()
    }

    private fun cancelActivePrintJob() {
        // Cancellation originates from the app UI; the service callback handles system-dialog cancellation.
        InMemoryPrintSpooler.cancelActive(applicationContext)
    }

    private fun chooseGsV0Mode() {
        val modes = EscPosRasterEncoder.GsV0Mode.entries
        AlertDialog.Builder(this)
            .setTitle("เลือกรูปแบบ GS v 0")
            .setSingleChoiceItems(
                modes.map { it.displayName }.toTypedArray(),
                modes.indexOf(currentSettings.gsV0Mode),
            ) { dialog, index ->
                val mode = modes[index]
                lifecycleScope.launch {
                    settingsStore.saveGsV0Mode(mode)
                    currentSettings = settingsStore.get()
                    diagnosticMessage = "เลือก ${mode.displayName} แล้ว"
                }
                dialog.dismiss()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun printShortDiagnostic() {
        if (currentSettings.printerAddress == null) {
            showMessage("เลือกเครื่องพิมพ์ที่จับคู่แล้วก่อน")
            return
        }
        if (!hasBluetoothPermission()) {
            showMessage("อนุญาต Bluetooth ก่อนพิมพ์ทดสอบ")
            return
        }
        if (!bluetoothEnabled) {
            showMessage("เปิด Bluetooth ก่อนพิมพ์ทดสอบ")
            return
        }

        val settings = currentSettings
        diagnosticPrinting = true
        diagnosticMessage = "กำลังส่ง ASCII และลาย GS v 0 (${settings.gsV0Mode.displayName})"
        lifecycleScope.launch {
            diagnosticMessage = try {
                when (val result = SppPrinterTransport(applicationContext).write(
                    settings,
                    PrinterDiagnostic.shortTest(settings.gsV0Mode, settings.cutAfterPrint),
                )) {
                    PrintTransportResult.Success ->
                        "ส่งสำเร็จ: ตรวจ LANFLOW SPP TEST และกรอบ/แถบดำบนกระดาษ"
                    is PrintTransportResult.Failure -> "พิมพ์ทดสอบไม่สำเร็จ: ${result.reason}"
                }
            } catch (error: Throwable) {
                "พิมพ์ทดสอบไม่สำเร็จ: ${error.message ?: "ข้อผิดพลาดไม่ทราบสาเหตุ"}"
            } finally {
                diagnosticPrinting = false
            }
        }
    }

    private fun showMessage(message: String) {
        AlertDialog.Builder(this).setMessage(message).setPositiveButton(android.R.string.ok, null).show()
    }

    private fun hasBluetoothPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    private fun refreshBluetoothState() {
        bluetoothPermissionGranted = hasBluetoothPermission()
        val adapter = getSystemService(BluetoothManager::class.java)?.adapter
        bluetoothEnabled = bluetoothPermissionGranted && adapter?.isEnabled == true
    }
}
