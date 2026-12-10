package com.zlx.batgauge

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import com.zlx.batgauge.ui.theme.DcmTheme
import com.zlx.batgauge.data.BatteryData
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds

class MainActivity : ComponentActivity() {

    // 存储扫描到的设备数据，使用 runtime 状态以便驱动 Compose UI 刷新
    private val deviceMapState = mutableStateMapOf<String, BatteryData>()

    private val bluetoothAdapter: BluetoothAdapter? by lazy {
        val bluetoothManager = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        bluetoothManager.adapter
    }

    @OptIn(ExperimentalMaterial3Api::class) // ➕ 声明使用 Material 3 的顶栏 API
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DcmTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    // ➕ 在这里添加顶部标题栏
                    topBar = {
                        TopAppBar(
                            title = {
                                Text(
                                    text = getString(R.string.app_name),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 20.sp
                                )
                            },
                            // 可选：定制标题栏的颜色，使其更符合科技感
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer, // 背景色
                                titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer // 文字颜色
                            )
                        )
                    }
                ) { innerPadding ->
                    BluetoothPermissionScreen(
                        modifier = Modifier.padding(innerPadding),
                        deviceMap = deviceMapState,
                        onStartScan = { startBleScan() }
                    )
                }
            }
        }
    }


    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val scanRecord = result.scanRecord?.bytes ?: return

            // 提取 Manufacturer Specific Data (Type 0xFF) 中 Company ID (2字节) 之后的 19 字节负载
            val payload = parseManufacturerPayload(scanRecord)

            if (payload != null && payload.size >= 19) {
                val macAddress = result.device.address

                try {
                    val sp = getSharedPreferences("DeviceNames", Context.MODE_PRIVATE)
                    val savedName = sp.getString(macAddress, "未命名") ?: "未命名"

                    // 1. 总线电压 (payload[0..1], 2字节大端序, 单位10mV -> 转换为V)
                    val busVoltageRaw =
                        ((payload[0].toInt() and 0xFF) shl 8) or (payload[1].toInt() and 0xFF)
                    val voltageVal = busVoltageRaw * 0.01

                    // 2. 电流 (payload[2..3], 2字节大端序有符号数, 单位mA)
                    var currentVal =
                        ((payload[2].toInt() and 0xFF) shl 8) or (payload[3].toInt() and 0xFF)
                    if (currentVal > 32767) currentVal -= 65536

                    // 3. 功率 (payload[4..7], 4字节大端序有符号数, 单位10mW -> 转换为W)
                    var powerRaw = ((payload[4].toLong() and 0xFF) shl 24) or
                            ((payload[5].toLong() and 0xFF) shl 16) or
                            ((payload[6].toLong() and 0xFF) shl 8) or
                            (payload[7].toLong() and 0xFF)
                    if (powerRaw > 2147483647L) {
                        powerRaw -= 4294967296L
                    }
                    val powerVal = powerRaw * 0.01

                    // 4. 累计充电电量 Wh (payload[8..11], 4字节大端序, 单位0.01Wh)
                    val chargedWhRaw = ((payload[8].toLong() and 0xFF) shl 24) or
                            ((payload[9].toLong() and 0xFF) shl 16) or
                            ((payload[10].toLong() and 0xFF) shl 8) or
                            (payload[11].toLong() and 0xFF)
                    val chargedWhVal = chargedWhRaw / 100.0

                    // 5. 累计放电电量 Wh (payload[12..15], 4字节大端序, 单位0.01Wh)
                    val dischargedWhRaw = ((payload[12].toLong() and 0xFF) shl 24) or
                            ((payload[13].toLong() and 0xFF) shl 16) or
                            ((payload[14].toLong() and 0xFF) shl 8) or
                            (payload[15].toLong() and 0xFF)
                    val dischargedWhVal = dischargedWhRaw / 100.0

                    // 6. 温度 (payload[16..17], 2字节大端序有符号数, 单位0.1℃)
                    var temperatureVal =
                        ((payload[16].toInt() and 0xFF) shl 8) or (payload[17].toInt() and 0xFF)
                    if (temperatureVal > 32767) temperatureVal -= 65536

                    // 7. 状态字节 (payload[18], bit0=低电压告警, bit7=寄存器自检通过)
                    val statusByte = payload[18].toInt() and 0xFF
                    val isUnderVoltage = (statusByte and 0x01) != 0
//                    val isRegsOk = (statusByte and 0x80) != 0

                    val batteryData = BatteryData(
                        macAddress = macAddress,
                        deviceName = savedName,
                        voltage = voltageVal,
                        current = currentVal,
                        power = powerVal,
                        isUnderVoltage = isUnderVoltage,
                        chargedEnergyWh = chargedWhVal,
                        dischargedEnergyWh = dischargedWhVal,
                        temperature = temperatureVal,
                        rssi = result.rssi,
                        timestamp = System.currentTimeMillis()
                    )

                    runOnUiThread {
                        deviceMapState[macAddress] = batteryData
                    }
                } catch (e: Exception) {
                    println("BLE_DEBUG_ERROR: 广播解析出错 -> ${e.message}")
                    e.printStackTrace()
                }
            }
        }
    }

    /**
     * 遍历广播包，查找 Type 0xFF (Manufacturer Specific Data)，
     * 跳过 2 字节 Company ID 后提取 19 字节自定义负载。
     */
    private fun parseManufacturerPayload(scanRecord: ByteArray): ByteArray? {
        var index = 0
        while (index < scanRecord.size) {
            val length = scanRecord[index].toInt() and 0xFF
            if (length == 0) break
            if (index + length >= scanRecord.size) break

            val type = scanRecord[index + 1].toInt() and 0xFF

            // AD Type 0xFF: Manufacturer Specific Data
            // 结构: [length(1)] [type(1)] [companyId(2)] [payload(length - 3)]
            if (type == 0xFF && length >= 1 + 2 + 19 && index + 3 < scanRecord.size) {
                val companyId = ((scanRecord[index + 3].toInt() and 0xFF) shl 8) or
                        (scanRecord[index + 2].toInt() and 0xFF)

                if (companyId == 0x07BA) {
                    val payloadStart = index + 1 + 1 + 2 // 跳过 type(1) 和 companyId(2)
                    val payload = ByteArray(19)
                    System.arraycopy(scanRecord, payloadStart, payload, 0, 19)
                    return payload
                }
            }

            index += length + 1
        }
        return null
    }

    private fun startBleScan() {
        val scanner = bluetoothAdapter?.bluetoothLeScanner
        if (scanner == null) {
            Toast.makeText(this, "蓝牙不可用或未开启", Toast.LENGTH_SHORT).show()
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.BLUETOOTH_SCAN
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        // ➕ 构建扫描设置，强制使用低延迟、高频率模式扫描
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY) // 👈 低延迟高频扫描
            .setCallbackType(ScanSettings.CALLBACK_TYPE_ALL_MATCHES)
            .build()

        // 使用带设置的 startScan 方法
        scanner.startScan(null, settings, scanCallback)
    }

    // 提取 Type 0x09 Complete Local Name 逻辑
    private fun parseLocalName(scanRecord: ByteArray): String? {
        var index = 0
        while (index < scanRecord.size - 1) {
            val length = scanRecord[index++].toInt() and 0xFF
            if (length == 0) break
            if (index + length > scanRecord.size) break
            val type = scanRecord[index].toInt() and 0xFF
            if (type == 0x09) {
                return String(scanRecord, index + 1, length - 1).trim()
            }
            index += length
        }
        return null
    }
}

/**
 * 权限请求与主界面包装
 */
@Composable
fun BluetoothPermissionScreen(
    modifier: Modifier = Modifier,
    deviceMap: Map<String, BatteryData>,
    onStartScan: () -> Unit
) {
    val context = LocalContext.current
    // 根据系统版本决定请求哪些权限
    val requiredPermissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
    } else {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }
        if (allGranted) {
            onStartScan()
        } else {
            Toast.makeText(context, "请授予蓝牙/定位权限以扫描设备", Toast.LENGTH_LONG).show()
        }
    }

    LaunchedEffect(Unit) {
        val hasPermission = requiredPermissions.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
        if (hasPermission) {
            onStartScan()
        } else {
            launcher.launch(requiredPermissions)
        }
    }

    // 显示列表界面
    BatteryListScreen(modifier = modifier, devices = deviceMap.values.toList())
}

/**
 * 列表主界面
 */
@SuppressLint("UseKtx")
@Composable
fun BatteryListScreen(modifier: Modifier = Modifier, devices: List<BatteryData>) {
    var showDialog by remember { mutableStateOf(false) }
    var selectedDevice by remember { mutableStateOf<BatteryData?>(null) }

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
                    BatteryItem(
                        device = device,
                        onLongClick = {
                            selectedDevice = device
                            showDialog = true
                        }
                    )
                }
            }
        }

        // 命名悬浮窗（AlertDialog）
        if (showDialog && selectedDevice != null) {
            val context = LocalContext.current
            var inputName by remember {
                mutableStateOf(if (selectedDevice!!.deviceName == "未命名") "" else selectedDevice!!.deviceName)
            }

            AlertDialog(
                onDismissRequest = { showDialog = false },
                title = { Text(text = "修改设备名称") },
                text = {
                    OutlinedTextField(
                        value = inputName,
                        onValueChange = { inputName = it },
                        label = { Text("请输入设备名称") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    Button(onClick = {
                        val finalName = inputName.trim().ifEmpty { "未命名" }
                        // 1. 持久化保存
                        val sp = context.getSharedPreferences("DeviceNames", Context.MODE_PRIVATE)
                        sp.edit { putString(selectedDevice!!.macAddress, finalName) }

                        // 2. 更新当前内存状态
                        selectedDevice!!.deviceName = finalName

                        showDialog = false
                    }) {
                        Text("保存")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDialog = false }) {
                        Text("取消")
                    }
                }
            )
        }
    }
}

/**
 * 根据电压获取电量百分比（0.0 ~ 1.0）
 */
fun getBatteryPercentage(voltage: Double, current: Int, temperature: Int): Float {
    // 1. 标准温度补偿（以25度为基准）
    val standardTemp = 25
    val tempCoefficient = -0.024
    val tempDelta = (temperature - standardTemp) * tempCoefficient

    // 2. 根据电流正负号判定是否处于充电状态（current > 50mA 为充电）
    val isCharging = current > 50

    return if (isCharging) {
        // ==========================================
        // 🔋 状态 A：充电时的全新对应关系
        // ==========================================
        // 充电电压基准同样受温度漂移影响，做动态修正
        val chargeEmptyLine = 13.0 + tempDelta // 充电起始线
        val chargeFullLine = 14.2 + tempDelta  // 充电饱和线

        when {
            // 电压顶到发电机极限（14.2V以上），电量至少在 90% 以上
            voltage >= chargeFullLine -> {
                // 如果电流已经变得很微弱（如小于300mA），说明电池吸饱了，直接 100%，否则锁在 95% 闪烁
                if (current < 300) 1.0f else 0.95f
            }
            // 处于主要充电区间 (13.0V ~ 14.2V)，将其映射到 30% 到 90% 的电量区间
            voltage >= chargeEmptyLine -> {
                val ratio = (voltage - chargeEmptyLine) / (chargeFullLine - chargeEmptyLine)
                // 线性插值公式：最低 30%(0.3f)，最高 90%(0.9f)
                (0.3f + ratio * (0.9f - 0.3f)).toFloat()
            }
            // 刚开始充电，电压还在 13.0V 以下，映射到 0% 到 30% 区间
            voltage >= 11.5 -> {
                val ratio = (voltage - 11.5) / (chargeEmptyLine - 11.5)
                (0.0f + ratio * 0.3f).toFloat()
            }

            else -> 0.0f
        }
    } else {
        // ==========================================
        // 🪫 状态 B：未充电时的静置/放电对应关系
        // ==========================================
        val fullVoltage = 12.7 + tempDelta
        val emptyVoltage = 11.7 + tempDelta

        // 熄火大电流放电内阻补偿补偿
        val correctedVoltage = if (current < -1000) {
            val internalResistanceDrop = (Math.abs(current) / 1000.0) * 0.02
            voltage + internalResistanceDrop
        } else {
            voltage
        }

        when {
            correctedVoltage >= fullVoltage -> 1.0f
            correctedVoltage >= emptyVoltage -> ((correctedVoltage - emptyVoltage) / (fullVoltage - emptyVoltage)).toFloat()
            else -> 0.0f
        }
    }
}


/**
 * 根据电量百分比获取建议和对应的警示颜色
 */
@Composable
fun getBatteryAdvice(isUnderVoltage: Boolean, percentage: Float, current: Int): Pair<String, Color> {
    val isCharging = current > 50  // 电流大于 50mA，判定为正在充电
    val isDischarging = current < -50 // 电流小于 -50mA，判定为正在耗电

    return when {
        // ======= 状态一：正在充电 (current > 50) =======
        isCharging -> {
            when {
                // 铅酸电池在 14.4V 恒压充电下，当电流衰减至极其微弱（如小于 300mA），且电量已满，才是真正的充满
                current < 300 && percentage >= 0.95f -> "已充满" to Color(0xFF00C853) // 绿色
                // 正常的充电状态
                current >= 300 -> "正在充电" to Color(0xFFFDAB3B) // 科技橙/黄色
                // 充电电压虽然高，但电流却小得不正常（除非已经充满了），可能是电瓶内部硫化电阻过大
                else -> "涓流浮充" to Color(0xFF85CB25) // 黄绿色（代表安全的微弱浮充）
            }
        }

        // ======= 状态二：严重放电/漏电状态 (current < -50) =======
        isDischarging -> {
            // 熄火后电流如果是负的，代表电瓶在持续失血
            "正在放电" to Color(0xFFFF1744) // 红色警告，提示车主注意漏电或大灯没关
        }

        // ======= 状态三：常规静置/微弱待机状态 (-50 <= current <= 50) =======
        else -> {
            when {
                percentage >= 0.95f -> "电量已满" to Color(0xFF00C853) // 绿色
                percentage >= 0.9f -> "电量充足" to Color(0xFF85CB25)  // 绿黄色
                percentage >= 0.7f -> "电量尚可" to Color(0xFFC9B300)  // 浅黄色
                percentage >= 0.5f -> "建议充电" to Color(0xFFFF9100)  // 橙色
                else -> "立即充电" to Color(0xFFFF1744)                // 红色
            }
        }
    }
}


/**
 * 列表项卡片
 */
@SuppressLint("DefaultLocale")
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BatteryItem(device: BatteryData, onLongClick: () -> Unit) {
    // 1. 创建一个可动的浮点数状态，默认值为 0f（完全隐藏）
    val liveIndicatorAlpha = remember<Animatable<Float, *>> { Animatable(0f) }
    // 1. 是否超时的状态标识，默认未超时
    var isTimeout by remember { mutableStateOf(false) }

    // 2. 核心：5秒倒计时看门狗定时器
    // 每当收到新数据，device.timestamp 会改变，这里的 LaunchedEffect 会自动重启并重新倒计时 5 秒
    LaunchedEffect(key1 = device.timestamp) {
        isTimeout = false // 收到新包，重置为未超时状态
        delay(5.seconds)       // 异步挂起 5 秒钟
        isTimeout = true  // 5秒内如果没有新包进来中断这行代码，说明超时了，标记为 true
    }


    // 2. 核心：每当 device.timestamp 随着每秒新数据而更新时，触发单次脉冲动画
    LaunchedEffect(key1 = device.timestamp) {
        // 瞬间闪亮：透明度直接跳到 1f
        liveIndicatorAlpha.snapTo(1f)

        // 随后在 400 毫秒内，平滑地淡出到 0f 隐藏起来
        liveIndicatorAlpha.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 400)
        )
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = {}, onLongClick = onLongClick),
        colors = CardDefaults.cardColors(
            containerColor = if (device.isUnderVoltage) Color(0xB2FF7057) else MaterialTheme.colorScheme.surfaceVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // 第一行：设备名 ─── ●实时
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = device.deviceName, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = "● 接收数据",
                    fontSize = 12.sp,
                    color = Color(0xFF1BA153),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.alpha(liveIndicatorAlpha.value)
                )
            }

            // 第二行：MAC 地址 ─── 信号强度
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = device.macAddress,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // 根据是否超时，动态切换显示“无信号”或真实的 dBm 数值
                Text(
                    text = if (isTimeout) "无信号" else "信号: ${device.rssi} dBm",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    // 超时显示温和的灰色，未超时且信号差显示橙色，正常显示默认色
                    color = when {
                        isTimeout -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        device.rssi < -85 -> Color(0xFFE65100)
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

            // 数据网格 (2x2)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "电压: ${String.format("%.2f", device.voltage)} V",
                        modifier = Modifier.weight(1f),
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "电流: ${device.current} mA",
                        modifier = Modifier.weight(1f),
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                    Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "功率: ${String.format("%.2f", device.power)} W",
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                            text = "温度: ${
                                String.format(
                                    "%d.%d",
                                    device.temperature / 10,
                                    device.temperature % 10
                                )
                            } ℃",
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "充电电量: ${String.format("%.2f", device.chargedEnergyWh)} Wh",
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "放电电量: ${String.format("%.2f", device.dischargedEnergyWh)} Wh",
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 计算当前电量和建议
            var batteryProgress =
                getBatteryPercentage(device.voltage, device.current, device.temperature/10)
            val (adviceText, adviceColor) = getBatteryAdvice(device.isUnderVoltage,batteryProgress, device.current)

            batteryProgress = when {
                batteryProgress > 1.0f -> 1.0f
                else -> batteryProgress
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "电量: ",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                // 1. 左侧：进度条占据最大的剩余空间（通过 weight(1f) 自适应撑满）
                LinearProgressIndicator(
                    progress = { batteryProgress },
                    modifier = Modifier
                        .weight(1f)
                        .height(8.dp),
                    color = adviceColor,
                    trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f),
                    strokeCap = StrokeCap.Butt,
                    gapSize = 0.dp
                )

                // 2. 中间：电量百分比文字（放在进度条右侧，左边留出 8.dp 间距）
                Text(
                    text = "${(batteryProgress * 100).toInt()}%",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 8.dp)
                )

                // 3. 右侧：用车建议文本（预留固定 16.dp 间距，右对齐）
                Text(
                    text = adviceText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = adviceColor,
                    modifier = Modifier.padding(start = 16.dp)
                )
            }
        }
    }
}
