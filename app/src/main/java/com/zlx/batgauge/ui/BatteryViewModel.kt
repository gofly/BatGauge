package com.zlx.batgauge.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.zlx.batgauge.data.repository.BatteryRepository
import kotlinx.coroutines.flow.StateFlow

class BatteryViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = BatteryRepository(application)

    val devices = repository.devices

    fun startScanning(): Boolean = repository.startScanning()

    fun stopScanning() = repository.stopScanning()

    fun renameDevice(macAddress: String, name: String) =
        repository.renameDevice(macAddress, name)

    override fun onCleared() {
        repository.stopScanning()
        super.onCleared()
    }
}
