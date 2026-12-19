package in.delhiparatha.miniprint

import android.Manifest
import android.app.Activity
import android.bluetooth.*
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.widget.*
import java.io.ByteArrayOutputStream
import java.util.UUID
import kotlin.math.max

class MainActivity : Activity() {
    private val serviceId = UUID.fromString("0000ae30-0000-1000-8000-00805f9b34fb")
    private val writeId = UUID.fromString("0000ae01-0000-1000-8000-00805f9b34fb")
    private val notifyId = UUID.fromString("0000ae02-0000-1000-8000-00805f9b34fb")
    private val cccdId = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var status: TextView
    private lateinit var scanButton: Button
    private lateinit var pickButton: Button
    private lateinit var printButton: Button
    private var adapter: BluetoothAdapter? = null
    private var gatt: BluetoothGatt? = null
    private var writeChar: BluetoothGattCharacteristic? = null
    private var selectedDevice: BluetoothDevice? = null
    private var photoBytes: ByteArray? = null
    private val chunks = ArrayDeque<ByteArray>()
    private var printing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val btManager = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        adapter = btManager.adapter
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 36, 28, 28); setBackgroundColor(0xFFFFF8EE.toInt())
        }
        val title = TextView(this).apply { text = "DELHI PARATHA\nMINI PRINT"; textSize = 25f; gravity = Gravity.CENTER; setTextColor(0xFF542D16.toInt()) }
        status = TextView(this).apply { text = "Printer: not connected\nExpected device: SC03h-DFBE"; textSize = 16f; gravity = Gravity.CENTER; setPadding(0,24,0,24) }
        scanButton = Button(this).apply { text = "1. Find / Connect Printer"; setOnClickListener { ensurePermissionsAndScan() } }
        pickButton = Button(this).apply { text = "2. Choose Photo"; isEnabled = false; setOnClickListener { pickPhoto() } }
        printButton = Button(this).apply { text = "3. Print Photo"; isEnabled = false; setOnClickListener { startPrint() } }
        val note = TextView(this).apply { text = "First version: manual photo selection + Bluetooth print test. Cloudflare/WhatsApp auto-queue will be integrated after hardware test."; textSize = 13f; gravity = Gravity.CENTER; setPadding(0,28,0,0) }
        layout.addView(title); layout.addView(status); layout.addView(scanButton); layout.addView(pickButton); layout.addView(printButton); layout.addView(note)
        setContentView(layout)
    }

    private fun ensurePermissionsAndScan() {
        val needed = if (Build.VERSION.SDK_INT >= 31) arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT) else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        val missing = needed.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) requestPermissions(missing.toTypedArray(), 11) else scan()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 11 && grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) scan()
        else setStatus("Bluetooth permission needed. Allow it and try again.")
    }

    private fun scan() {
        val bt = adapter
        if (bt == null || !bt.isEnabled) { startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)); setStatus("Turn Bluetooth on, then tap Find / Connect Printer."); return }
        setStatus("Scanning for SC03h printer…")
        try { bt.bluetoothLeScanner.startScan(scanCallback) } catch (e: Exception) { setStatus("Scan error: ${e.message}") }
        mainHandler.postDelayed({ try { bt.bluetoothLeScanner.stopScan(scanCallback) } catch (_: Exception) {}; if (selectedDevice == null) setStatus("No SC03h found. Keep printer powered and retry.") }, 12000)
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val name = result.device.name ?: result.scanRecord?.deviceName ?: ""
            if (name.startsWith("SC03h", ignoreCase = false) || name.contains("SC03h", ignoreCase = false)) {
                selectedDevice = result.device
                try { adapter?.bluetoothLeScanner?.stopScan(this) } catch (_: Exception) {}
                setStatus("Found $name. Connecting…")
                try { gatt = result.device.connectGatt(this@MainActivity, false, gattCallback, BluetoothDevice.TRANSPORT_LE) }
                catch (e: Exception) { setStatus("Connect failed: ${e.message}") }
            }
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, statusCode: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) { g.discoverServices() }
            else if (newState == BluetoothProfile.STATE_DISCONNECTED) { runOnUiThread { setStatus("Printer disconnected."); pickButton.isEnabled = false; printButton.isEnabled = false } }
        }
        override fun onServicesDiscovered(g: BluetoothGatt, statusCode: Int) {
            val svc = g.getService(serviceId)
            writeChar = svc?.getCharacteristic(writeId)
            val notifyChar = svc?.getCharacteristic(notifyId)
            if (writeChar != null && notifyChar != null) {
                g.setCharacteristicNotification(notifyChar, true)
                notifyChar.getDescriptor(cccdId)?.let { descriptor ->
                    descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                    if (Build.VERSION.SDK_INT >= 33) g.writeDescriptor(descriptor) else @Suppress("DEPRECATION") g.writeDescriptor(descriptor)
                }
                runOnUiThread { setStatus("Connected to ${selectedDevice?.name ?: "SC03h"}. Ready."); pickButton.isEnabled = true }
            } else runOnUiThread { setStatus("Connected, but expected SC03h BLE service/characteristics were not found.") }
        }
        override fun onCharacteristicWrite(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic, statusCode: Int) {
            if (statusCode != BluetoothGatt.GATT_SUCCESS) { runOnUiThread { setStatus("Bluetooth write failed ($statusCode)"); printing = false }; return }
            mainHandler.postDelayed({ sendNextChunk() }, 18)
        }
    }

    private fun pickPhoto() {
        val i = Intent(Intent.ACTION_GET_CONTENT).apply { type = "image/*" }
        startActivityForResult(i, 22)
    }

    @Deprecated("Use Activity Result API in production")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 22 && resultCode == RESULT_OK && data?.data != null) {
            contentResolver.openInputStream(data.data!!)?.use { input -> photoBytes = input.readBytes() }
            printButton.isEnabled = photoBytes != null
            setStatus(if (photoBytes != null) "Photo selected. Tap Print Photo." else "Could not read selected photo.")
        }
    }

    private fun startPrint() {
        val bytes = photoBytes ?: return
        if (gatt == null || writeChar == null) { setStatus("Connect printer first."); return }
        try {
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: run { setStatus("Unsupported photo."); return }
            val job = makePrintJob(bitmap)
            chunks.clear()
            var index = 0
            while (index < job.size) { val end = minOf(index + 180, job.size); chunks.add(job.copyOfRange(index, end)); index = end }
            printing = true; setStatus("Sending photo to printer (${chunks.size} chunks)…"); sendNextChunk()
        } catch (e: Exception) { setStatus("Prepare print error: ${e.message}") }
    }

    private fun sendNextChunk() {
        if (!printing) return
        val g = gatt; val ch = writeChar
        if (g == null || ch == null) { printing = false; setStatus("Printer connection lost."); return }
        val data = chunks.removeFirstOrNull()
        if (data == null) { printing = false; setStatus("Print data sent. Keep printer connected for a few seconds."); mainHandler.postDelayed({ try { g.disconnect() } catch (_: Exception) {} }, 3500); return }
        if (Build.VERSION.SDK_INT >= 33) {
            val result = g.writeCharacteristic(ch, data, BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE)
            if (result != BluetoothGatt.GATT_SUCCESS) { printing = false; setStatus("Write failed: $result") }
            else mainHandler.postDelayed({ sendNextChunk() }, 18)
        } else {
            @Suppress("DEPRECATION")
            ch.value = data
            @Suppress("DEPRECATION")
            ch.writeType = BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
            @Suppress("DEPRECATION")
            val ok = g.writeCharacteristic(ch)
            if (!ok) { printing = false; setStatus("Bluetooth write could not be queued.") }
            // Legacy callback advances the queue.
        }
    }

    private fun makePrintJob(source: Bitmap): ByteArray {
        val targetW = 384
        val targetH = max(1, (source.height * targetW.toFloat() / source.width).toInt()).coerceAtMost(1600)
        val scaled = Bitmap.createScaledBitmap(source, targetW, targetH, true)
        val out = ByteArrayOutputStream()
        fun packet(op: Int, payload: ByteArray) {
            out.write(0x51); out.write(0x78); out.write(op); out.write(0x00)
            out.write(payload.size and 0xFF); out.write((payload.size shr 8) and 0xFF)
            out.write(payload); out.write(crc8(payload)); out.write(0xFF)
        }
        packet(0xA3, byteArrayOf(0x00)); packet(0xA4, byteArrayOf(0x33)); packet(0xAF, byteArrayOf(0x70, 0x44)); packet(0xBE, byteArrayOf(0x00)); packet(0xBD, byteArrayOf(0x23))
        val row = ByteArray(48)
        for (y in 0 until targetH) {
            row.fill(0)
            for (x in 0 until targetW) {
                val c = scaled.getPixel(x, y)
                val gray = (0.299 * ((c shr 16) and 255) + 0.587 * ((c shr 8) and 255) + 0.114 * (c and 255)).toInt()
                // Simple 1-bit threshold for first hardware test: black pixel -> bit 1.
                if (gray < 150) row[x / 8] = (row[x / 8].toInt() or (1 shl (7 - x % 8))).toByte()
            }
            packet(0xA2, row.copyOf())
        }
        repeat(50) { packet(0xBD, byteArrayOf(0x23)) }
        return out.toByteArray()
    }

    private fun crc8(data: ByteArray): Int {
        var crc = 0
        for (b in data) {
            crc = crc xor (b.toInt() and 0xFF)
            repeat(8) { crc = if ((crc and 0x80) != 0) ((crc shl 1) xor 0x07) and 0xFF else (crc shl 1) and 0xFF }
        }
        return crc and 0xFF
    }

    private fun setStatus(message: String) { runOnUiThread { status.text = message } }
}
