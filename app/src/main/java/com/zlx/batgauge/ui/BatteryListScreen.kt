package com.zlx.batgauge.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.zlx.batgauge.data.BatteryData
import com.zlx.batgauge.ui.components.BatteryItem

@Composable
fun BatteryListScreen(
    devices: List<BatteryData>,
    onRenameDevice: (macAddress: String, name: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedDevice by remember { mutableStateOf<BatteryData?>(null) }
    var inputName by remember { mutableStateOf("") }

    Box(modifier = modifier.fillMaxSize()) {
        if (devices.isEmpty()) {
            Text(
                text = "正在等待蓝牙广播数据...",
                modifier = Modifier.align(Alignment.Center),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(items = devices, key = { it.macAddress }) { device ->
                    BatteryItem(device = device, onLongClick = {
                        selectedDevice = device
                        inputName = device.deviceName.takeUnless { it == "未命名" }.orEmpty()
                    })
                }
            }
        }

        selectedDevice?.let { device ->
            AlertDialog(
                onDismissRequest = { selectedDevice = null },
                title = { Text("修改设备名称") },
                text = {
                    OutlinedTextField(
                        value = inputName,
                        onValueChange = { inputName = it },
                        label = { Text("请输入设备名称") },
                        singleLine = true
                    )
                },
                confirmButton = {
                    Button(onClick = {
                        onRenameDevice(device.macAddress, inputName)
                        selectedDevice = null
                    }) { Text("保存") }
                },
                dismissButton = {
                    TextButton(onClick = { selectedDevice = null }) { Text("取消") }
                }
            )
        }
    }
}
