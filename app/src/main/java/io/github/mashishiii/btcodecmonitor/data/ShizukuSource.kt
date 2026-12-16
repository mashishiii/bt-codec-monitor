package io.github.mashishiii.btcodecmonitor.data

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import io.github.mashishiii.btcodecmonitor.BuildConfig
import io.github.mashishiii.btcodecmonitor.ICodecService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json
import rikka.shizuku.Shizuku

/** Shizuku の状態（設定タブにそのまま出す）。 */
data class ShizukuState(
    val installed: Boolean = false,
    val running: Boolean = false,
    val granted: Boolean = false,
    val connected: Boolean = false,
    val error: String? = null,
) {
    /** Shizuku モードに入れる（動いていて許可済み）。 */
    val usable: Boolean get() = running && granted
}

/** Shizuku（Shizuku-Next も同じパッケージ名と API）の UserService 経由で読む。 */
class ShizukuSource(private val context: Context) {
    private val _state = MutableStateFlow(ShizukuState())
    val state: StateFlow<ShizukuState> = _state

    @Volatile private var service: ICodecService? = null
    private var binding = false
    private val json = Json { ignoreUnknownKeys = true }

    private val args = Shizuku.UserServiceArgs(ComponentName(context.packageName, CodecUserService::class.java.name))
        .daemon(false)
        .processNameSuffix("codec")
        .debuggable(BuildConfig.DEBUG)
        .version(BuildConfig.VERSION_CODE)

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            binding = false
            service = if (binder != null && binder.pingBinder()) ICodecService.Stub.asInterface(binder) else null
            refresh()
        }
        override fun onServiceDisconnected(name: ComponentName?) {
            binding = false
            service = null
            refresh()
        }
    }

    private val onBinder = Shizuku.OnBinderReceivedListener { refresh() }
    private val onDead = Shizuku.OnBinderDeadListener {
        service = null
        binding = false
        refresh()
    }
    private val onResult = Shizuku.OnRequestPermissionResultListener { _, _ -> refresh() }

    fun start() {
        Shizuku.addBinderReceivedListenerSticky(onBinder)
        Shizuku.addBinderDeadListener(onDead)
        Shizuku.addRequestPermissionResultListener(onResult)
        refresh()
    }

    fun stop() {
        Shizuku.removeBinderReceivedListener(onBinder)
        Shizuku.removeBinderDeadListener(onDead)
        Shizuku.removeRequestPermissionResultListener(onResult)
        unbind()
    }

    private fun installed(): Boolean = try {
        context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    fun refresh() {
        val running = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        val granted = running && runCatching {
            !Shizuku.isPreV11() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        _state.value = _state.value.copy(
            installed = installed() || running,
            running = running,
            granted = granted,
            connected = service != null,
        )
    }

    fun requestPermission() {
        runCatching { if (Shizuku.pingBinder()) Shizuku.requestPermission(REQUEST_CODE) }
            .onFailure { _state.value = _state.value.copy(error = it.message) }
    }

    /** UserService を起動してつなぐ（つながるまでは read が null を返す）。 */
    fun ensureBound() {
        if (service != null || binding || !_state.value.usable) return
        binding = true
        runCatching { Shizuku.bindUserService(args, connection) }
            .onFailure {
                binding = false
                _state.value = _state.value.copy(error = it.message)
            }
    }

    fun unbind() {
        if (service == null && !binding) return
        runCatching { Shizuku.unbindUserService(args, connection, true) }
        service = null
        binding = false
        refresh()
    }

    /** 読めなければ null（呼び出し側は標準モードに戻る）。 */
    fun read(): List<DeviceReading>? {
        val s = service ?: return null
        return try {
            val reply = json.decodeFromString(ServiceReply.serializer(), s.readDevices())
            _state.value = _state.value.copy(error = reply.error)
            if (reply.error != null) null else reply.devices
        } catch (e: Exception) {
            service = null
            _state.value = _state.value.copy(connected = false, error = e.message ?: e.javaClass.simpleName)
            null
        }
    }

    companion object {
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        private const val REQUEST_CODE = 4210
    }
}
