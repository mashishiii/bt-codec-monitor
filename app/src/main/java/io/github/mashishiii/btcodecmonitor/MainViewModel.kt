package io.github.mashishiii.btcodecmonitor

import android.app.Application
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.IntentSender
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.mashishiii.btcodecmonitor.data.Associations
import io.github.mashishiii.btcodecmonitor.data.DeviceReading
import io.github.mashishiii.btcodecmonitor.data.HistoryRules
import io.github.mashishiii.btcodecmonitor.data.HistoryStore
import io.github.mashishiii.btcodecmonitor.data.Mode
import io.github.mashishiii.btcodecmonitor.data.SettingsStore
import io.github.mashishiii.btcodecmonitor.data.ShizukuSource
import io.github.mashishiii.btcodecmonitor.data.StandardSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.Executors

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx: Context = app
    private val standard = StandardSource(ctx)
    private val shizuku = ShizukuSource(ctx)
    private val worker = Executors.newSingleThreadExecutor()
    private val associations = Associations(ctx, worker)
    private val historyStore = HistoryStore(ctx)
    private val settingsStore = SettingsStore(ctx)

    private val _state = MutableStateFlow(
        UiState(
            bluetoothAvailable = standard.adapterAvailable,
            settings = settingsStore.load(),
            cdmSupported = associations.supported,
            versionName = BuildConfig.VERSION_NAME,
        ),
    )
    val state: StateFlow<UiState> = _state

    /** CDM の確認ダイアログ（Activity が起動する）。 */
    private val _intents = MutableSharedFlow<IntentSender>(extraBufferCapacity = 1)
    val intents: SharedFlow<IntentSender> = _intents

    private val wake = Channel<Unit>(1, BufferOverflow.DROP_OLDEST)
    private val lock = Mutex()
    private var loop: Job? = null
    private var prev: List<DeviceReading>? = null
    private var history = historyStore.load()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            wake.trySend(Unit)
        }
    }

    init {
        _state.update { it.copy(history = history) }
        shizuku.start()
        viewModelScope.launch { shizuku.state.collect { s -> _state.update { it.copy(shizuku = s) } } }
        val filter = IntentFilter().apply {
            addAction(ACTION_CODEC_CONFIG_CHANGED)
            addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothA2dp.ACTION_PLAYING_STATE_CHANGED)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
        }
        // システムの Bluetooth アプリから届くので EXPORTED にする
        ctx.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
    }

    /** 画面が見えている間だけ読み続ける。 */
    fun setVisible(visible: Boolean) {
        if (visible) {
            if (loop?.isActive == true) return
            loop = viewModelScope.launch {
                while (true) {
                    tick()
                    withTimeoutOrNull(_state.value.settings.pollMs) { wake.receive() }
                }
            }
        } else {
            loop?.cancel()
            loop = null
        }
    }

    fun refreshNow() {
        wake.trySend(Unit)
    }

    private suspend fun tick() = lock.withLock {
        val readings = withContext(Dispatchers.IO) { readOnce() }
        val now = System.currentTimeMillis()
        val add = HistoryRules.diff(prev, readings.devices, HistoryRules.lastSignatures(history), now)
        prev = readings.devices
        if (add.isNotEmpty()) {
            history = HistoryRules.append(history, add)
            val snapshot = history
            withContext(Dispatchers.IO) { historyStore.save(snapshot) }
        }
        _state.update { s ->
            val selected = s.selected?.takeIf { sel -> readings.devices.any { it.address == sel } }
            s.copy(
                permission = readings.permission,
                enabled = readings.enabled,
                mode = readings.mode,
                devices = readings.devices,
                selected = selected,
                associations = readings.associations,
                fallbackReason = readings.fallback,
                history = history,
                lastUpdate = now,
            )
        }
    }

    private data class Readings(
        val permission: Boolean,
        val enabled: Boolean,
        val mode: Mode,
        val devices: List<DeviceReading>,
        val associations: List<io.github.mashishiii.btcodecmonitor.data.AssocItem>,
        val fallback: String?,
    )

    private fun readOnce(): Readings {
        val permission = standard.hasPermission()
        val enabled = permission && standard.isEnabled()
        shizuku.refresh()
        val assoc = associations.list()
        val wantShizuku = !_state.value.settings.forceStandard && shizuku.state.value.usable
        if (wantShizuku) {
            shizuku.ensureBound()
            val r = shizuku.read()
            if (r != null) return Readings(permission, enabled || r.isNotEmpty(), Mode.SHIZUKU, r, assoc, null)
        } else {
            shizuku.unbind()
        }
        standard.ensureProxy()
        val devices = if (enabled) standard.read(assoc.mapNotNull { it.address }.toSet()) else emptyList()
        val fallback = if (wantShizuku) shizuku.state.value.error ?: "Shizuku のサービスに接続しています" else null
        return Readings(permission, enabled, Mode.STANDARD, devices, assoc, fallback)
    }

    fun select(address: String) = _state.update { it.copy(selected = address) }

    fun associate(device: DeviceReading) {
        associations.associate(
            device.address,
            onPending = { _intents.tryEmit(it) },
            onCreated = {
                _state.update { it.copy(message = "${device.name} と関連付けました") }
                refreshNow()
            },
            onFailure = { msg -> _state.update { it.copy(message = msg) } },
        )
    }

    fun disassociate(id: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            associations.disassociate(id)
            refreshNow()
        }
    }

    fun onAssociationResult() = refreshNow()

    fun requestShizuku() = shizuku.requestPermission()

    fun setForceStandard(v: Boolean) = updateSettings { it.copy(forceStandard = v) }

    fun setPollMs(v: Long) = updateSettings { it.copy(pollMs = v) }

    private fun updateSettings(f: (io.github.mashishiii.btcodecmonitor.data.Settings) -> io.github.mashishiii.btcodecmonitor.data.Settings) {
        val s = f(_state.value.settings)
        settingsStore.save(s)
        _state.update { it.copy(settings = s) }
        refreshNow()
    }

    fun clearHistory() {
        viewModelScope.launch {
            lock.withLock {
                history = emptyList()
                withContext(Dispatchers.IO) { historyStore.save(history) }
                _state.update { it.copy(history = history) }
            }
        }
    }

    fun dismissMessage() = _state.update { it.copy(message = null) }

    fun onPermissionResult() {
        refreshNow()
    }

    override fun onCleared() {
        runCatching { ctx.unregisterReceiver(receiver) }
        shizuku.stop()
        standard.close()
        worker.shutdown()
    }

    companion object {
        const val ACTION_CODEC_CONFIG_CHANGED = "android.bluetooth.a2dp.profile.action.CODEC_CONFIG_CHANGED"
    }
}
