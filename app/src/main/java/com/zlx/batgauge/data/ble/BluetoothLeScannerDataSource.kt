package com.zlx.batgauge.data.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.util.Log
import com.zlx.batgauge.data.BatteryData

/**
 * Owns the Android BLE scanner lifecycle and translates scan results into application data.
 * Call start/stop only while the required Android Bluetooth permissions are granted.
 */
class BluetoothLeScannerDataSource(context: Context) {
    private val appContext = context.applicationContext
    private val bluetoothManager =
        appContext.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager

    private var activeCallback: ScanCallback? = null

    @SuppressLint("MissingPermission")
    @Synchronized
    fun start(onBatteryData: (BatteryData) -> Unit): Boolean {
        if (activeCallback != null) return true

        val scanner = bluetoothManager.adapter?.bluetoothLeScanner ?: return false
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val record = result.scanRecord?.bytes ?: return
                val address = result.device.address
                val name = result.scanRecord?.deviceName ?: result.device.name ?: "未命名"
                val data = BatteryAdvertisementParser.parse(record, address, result.rssi, name)
                    ?: return
                onBatteryData(data)
            }

            override fun onScanFailed(errorCode: Int) {
                Log.e(TAG, "BLE scan failed: errorCode=$errorCode")
                synchronized(this@BluetoothLeScannerDataSource) {
                    activeCallback = null
                }
            }
        }

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .setCallbackType(ScanSettings.CALLBACK_TYPE_ALL_MATCHES)
            .build()

        // Publish the callback before starting: Android may report a scan failure quickly.
        activeCallback = callback
        return try {
            scanner.startScan(null, settings, callback)
            true
        } catch (exception: SecurityException) {
            activeCallback = null
            Log.e(TAG, "Missing permission while starting BLE scan", exception)
            false
        } catch (exception: IllegalStateException) {
            activeCallback = null
            Log.e(TAG, "BLE scanner is not available", exception)
            false
        }
    }

    @SuppressLint("MissingPermission")
    @Synchronized
    fun stop() {
        val callback = activeCallback ?: return
        activeCallback = null
        try {
            bluetoothManager.adapter?.bluetoothLeScanner?.stopScan(callback)
        } catch (exception: SecurityException) {
            Log.w(TAG, "Missing permission while stopping BLE scan", exception)
        } catch (exception: IllegalStateException) {
            Log.w(TAG, "BLE scanner was already stopped", exception)
        }
    }

    private companion object {
        const val TAG = "BatteryBleScanner"
    }
}
