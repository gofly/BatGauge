package com.zlx.batgauge

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import com.zlx.batgauge.ui.BatteryListScreen
import com.zlx.batgauge.ui.BatteryViewModel
import com.zlx.batgauge.ui.BluetoothPermissionScreen
import com.zlx.batgauge.ui.theme.DcmTheme

class MainActivity : ComponentActivity() {
    private lateinit var viewModel: BatteryViewModel

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel = ViewModelProvider(this)[BatteryViewModel::class.java]

        setContent {
            val devices by viewModel.devices.collectAsState()

            DcmTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    topBar = {
                        TopAppBar(
                            title = {
                                Text(
                                    text = getString(R.string.app_name),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 20.sp
                                )
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                ) { innerPadding ->
                    BluetoothPermissionScreen(
                        onStartScan = {
                            if (!viewModel.startScanning()) {
                                Toast.makeText(
                                    this,
                                    "蓝牙不可用或未开启，无法开始扫描",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    )
                    BatteryListScreen(
                        devices = devices,
                        onRenameDevice = viewModel::renameDevice,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        if (::viewModel.isInitialized) viewModel.stopScanning()
        super.onDestroy()
    }
}
