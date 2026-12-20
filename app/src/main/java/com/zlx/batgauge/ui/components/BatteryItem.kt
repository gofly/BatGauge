package com.zlx.batgauge.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zlx.batgauge.data.BatteryData
import com.zlx.batgauge.domain.BatteryCalculator
import kotlinx.coroutines.delay
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BatteryItem(device: BatteryData, onLongClick: () -> Unit) {
    val liveIndicatorAlpha = remember { Animatable(0f) }
    var isTimeout by remember { mutableStateOf(false) }

    LaunchedEffect(device.timestamp) {
        isTimeout = false
        delay(5_000)
        isTimeout = true
    }

    LaunchedEffect(device.timestamp) {
        liveIndicatorAlpha.snapTo(1f)
        liveIndicatorAlpha.animateTo(0f, animationSpec = tween(durationMillis = 400))
    }

    val batteryProgress = BatteryCalculator.percentage(
        voltage = device.voltage,
        current = device.current,
        temperatureC = device.temperature / 10
    )
    val advice = BatteryCalculator.advice(batteryProgress, device.current)
    // BatteryAdvice stores an Android-style 32-bit ARGB value.
    val adviceColor = Color(advice.colorArgb.toInt())

    Card(
        modifier = Modifier.fillMaxWidth().combinedClickable(
            onClick = {},
            onLongClick = onLongClick
        ),
        colors = CardDefaults.cardColors(
            containerColor = if (device.isUnderVoltage) Color(0xB2FF7057)
            else MaterialTheme.colorScheme.surfaceVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(device.deviceName, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(
                    "● 接收数据",
                    fontSize = 12.sp,
                    color = Color(0xFF1BA153),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.alpha(liveIndicatorAlpha.value)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    device.macAddress,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    if (isTimeout) "无信号" else "信号: ${device.rssi} dBm",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        isTimeout -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        device.rssi < -85 -> Color(0xFFE65100)
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DataRow(
                    "电压: ${String.format(Locale.getDefault(), "%.2f", device.voltage)} V",
                    "电流: ${device.current} mA"
                )
                DataRow(
                    "功率: ${String.format(Locale.getDefault(), "%.2f", device.power)} W",
                    "温度: ${String.format(Locale.getDefault(), "%.1f", device.temperature / 10.0)} ℃"
                )
                DataRow(
                    "充电电量: ${String.format(Locale.getDefault(), "%.2f", device.chargedEnergyWh)} Wh",
                    "放电电量: ${String.format(Locale.getDefault(), "%.2f", device.dischargedEnergyWh)} Wh"
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("电量: ", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                LinearProgressIndicator(
                    progress = { batteryProgress },
                    modifier = Modifier.weight(1f).height(8.dp),
                    color = adviceColor,
                    trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f),
                    strokeCap = StrokeCap.Butt,
                    gapSize = 0.dp
                )
                Text(
                    "${(batteryProgress * 100).toInt()}%",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 8.dp)
                )
                Text(
                    advice.text,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = adviceColor,
                    modifier = Modifier.padding(start = 16.dp)
                )
            }
        }
    }
}

@Composable
private fun DataRow(left: String, right: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            left,
            modifier = Modifier.weight(1f),
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            right,
            modifier = Modifier.weight(1f),
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
