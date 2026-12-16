package io.github.mashishiii.btcodecmonitor.data

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.pm.PackageManager

/** アプリのプロセスで A2DP プロキシを持って読む（標準モード）。 */
class StandardSource(private val context: Context) {
    private val manager = context.getSystemService(BluetoothManager::class.java)
    val adapterAvailable: Boolean get() = manager?.adapter != null

    @Volatile private var a2dp: BluetoothA2dp? = null
    private var requested = false

    fun hasPermission(): Boolean =
        context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun isEnabled(): Boolean = runCatching { manager?.adapter?.isEnabled == true }.getOrDefault(false)

    /** プロキシを取りに行く（権限がないと取れないので何度でも呼んでよい）。 */
    fun ensureProxy() {
        if (requested || !hasPermission()) return
        val adapter = manager?.adapter ?: return
        requested = runCatching {
            adapter.getProfileProxy(context, object : BluetoothProfile.ServiceListener {
                override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                    a2dp = proxy as? BluetoothA2dp
                }
                override fun onServiceDisconnected(profile: Int) {
                    a2dp = null
                }
            }, BluetoothProfile.A2DP)
        }.getOrDefault(false)
    }

    val ready: Boolean get() = a2dp != null

    /** associated は関連付け済みの MAC アドレス（大文字）。 */
    @SuppressLint("MissingPermission")
    fun read(associated: Set<String>): List<DeviceReading> {
        val proxy = a2dp ?: return emptyList()
        val devices = runCatching { proxy.connectedDevices }.getOrDefault(emptyList())
        return devices.map { d ->
            val denied = if (d.address.uppercase() in associated) Problem.ACCESS_DENIED else Problem.NOT_ASSOCIATED
            CodecReader.read(proxy, d, denied)
        }
    }

    fun close() {
        val p = a2dp ?: return
        runCatching { manager?.adapter?.closeProfileProxy(BluetoothProfile.A2DP, p) }
        a2dp = null
        requested = false
    }
}
