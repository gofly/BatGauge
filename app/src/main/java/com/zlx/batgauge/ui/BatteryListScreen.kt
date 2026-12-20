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

private enum class DeviceAction { RENAME, RESET_STATISTICS }

@Composable
fun BatteryListScreen(
    devices: List<BatteryData>,
    onRenameDevice: (macAddress: String, name: String) -> Unit,
    onResetStatistics: (macAddress: String) -> Boolean,
    modifier: Modifier = Modifier
) {
    var selectedDevice by remember { mutableStateOf<BatteryData?>(null) }
    var inputName by remember { mutableStateOf("") }
    var activeAction by remember { mutableStateOf<DeviceAction?>(null) }
    var showResetConfirmation by remember { mutableStateOf(false) }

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
                        activeAction = null
                    })
                }
            }
        }

        selectedDevice?.let { device ->
            when (activeAction) {
                null -> AlertDialog(
                    onDismissRequest = { selectedDevice = null },
                    title = { Text(device.deviceName) },
                    text = { Text("请选择要执行的操作") },
                    confirmButton = {
                        TextButton(onClick = {
                            inputName = device.deviceName.takeUnless { it == "未命名" }.orEmpty()
                            activeAction = DeviceAction.RENAME
                        }) { Text("修改名称") }
                    },
                    dismissButton = {
                        androidx.compose.foundation.layout.Row {
                            TextButton(onClick = {
                                showResetConfirmation = true
                                activeAction = DeviceAction.RESET_STATISTICS
                            }) { Text("重置电量统计") }
                            TextButton(onClick = { selectedDevice = null }) { Text("取消") }
                        }
                    }
                )

                DeviceAction.RENAME -> AlertDialog(
                    onDismissRequest = { selectedDevice = null; activeAction = null },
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
                            activeAction = null
                        }) { Text("保存") }
                    },
                    dismissButton = {
                        TextButton(onClick = { selectedDevice = null; activeAction = null }) {
                            Text("取消")
                        }
                    }
                )

                DeviceAction.RESET_STATISTICS -> if (showResetConfirmation) {
                    AlertDialog(
                        onDismissRequest = {
                            showResetConfirmation = false
                            selectedDevice = null
                            activeAction = null
                        },
                        title = { Text("重置电量统计") },
                        text = {
                            Text(
                                "将记录当前充电累计 ${"%.2f".format(device.chargedEnergyWh)} Wh、" +
                                    "放电累计 ${"%.2f".format(device.dischargedEnergyWh)} Wh 和重置时间。" +
                                    "之后设备卡片将显示从本次重置点开始累计的电量。"
                            )
                        },
                        confirmButton = {
                            Button(onClick = {
                                onResetStatistics(device.macAddress)
                                showResetConfirmation = false
                                selectedDevice = null
                                activeAction = null
                            }) { Text("确认重置") }
                        },
                        dismissButton = {
                            TextButton(onClick = {
                                showResetConfirmation = false
                                selectedDevice = null
                                activeAction = null
                            }) { Text("取消") }
                        }
                    )
                }
            }
        }
    }
}
