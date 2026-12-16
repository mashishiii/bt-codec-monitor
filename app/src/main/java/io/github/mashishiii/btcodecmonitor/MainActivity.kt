package io.github.mashishiii.btcodecmonitor

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import io.github.mashishiii.btcodecmonitor.ui.AppContent
import io.github.mashishiii.btcodecmonitor.ui.theme.BtCodecTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { vm.onPermissionResult() }
    private val association = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { vm.onAssociationResult() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) = vm.setVisible(true)
            override fun onStop(owner: LifecycleOwner) = vm.setVisible(false)
        })
        lifecycleScope.launch {
            vm.intents.collect { sender ->
                runCatching { association.launch(IntentSenderRequest.Builder(sender).build()) }
            }
        }
        val actions = UiActions(
            requestPermission = { permission.launch(Manifest.permission.BLUETOOTH_CONNECT) },
            select = vm::select,
            associate = vm::associate,
            disassociate = vm::disassociate,
            requestShizuku = vm::requestShizuku,
            setForceStandard = vm::setForceStandard,
            setPollMs = vm::setPollMs,
            clearHistory = vm::clearHistory,
            dismissMessage = vm::dismissMessage,
            openBluetoothSettings = { runCatching { startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) } },
        )
        setContent {
            BtCodecTheme {
                val state by vm.state.collectAsStateWithLifecycle()
                AppContent(state, actions)
            }
        }
    }
}
