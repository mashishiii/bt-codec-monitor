package io.github.mashishiii.btcodecmonitor.data

import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Handler
import android.os.Looper
import io.github.mashishiii.btcodecmonitor.ICodecService
import kotlinx.serialization.json.Json
import kotlin.system.exitProcess

/**
 * Shizuku の UserService として shell 権限のプロセスで動く。
 * com.android.shell のコンテキストで A2DP プロキシを取り getCodecStatus を呼ぶ
 * （shell は BLUETOOTH_PRIVILEGED を持つので関連付けなしで読める）。
 * やり方は nixolas1/bluecodec の CodecService を参考にした。
 */
@SuppressLint("MissingPermission", "PrivateApi", "DiscouragedPrivateApi")
class CodecUserService : ICodecService.Stub() {
    @Volatile private var a2dp: BluetoothA2dp? = null
    @Volatile private var state: String = "A2DP サービスを待っています"
    private var adapter: BluetoothAdapter? = null

    init {
        Handler(Looper.getMainLooper()).post {
            try {
                val initializer = Class.forName("android.bluetooth.BluetoothFrameworkInitializer")
                if (initializer.getMethod("getBluetoothServiceManager").invoke(null) == null) {
                    val manager = Class.forName("android.os.BluetoothServiceManager")
                    initializer.getMethod("setBluetoothServiceManager", manager)
                        .invoke(null, manager.getConstructor().newInstance())
                }
                val at = Class.forName("android.app.ActivityThread")
                val thread = at.getMethod("currentActivityThread").invoke(null)
                    ?: at.getMethod("systemMain").invoke(null)
                val system = at.getMethod("getSystemContext").invoke(thread) as Context
                val shell = system.createPackageContext("com.android.shell", 0)
                val a = shell.getSystemService(BluetoothManager::class.java)?.adapter
                    ?: throw IllegalStateException("Bluetooth アダプタがありません")
                adapter = a
                a.getProfileProxy(shell, object : BluetoothProfile.ServiceListener {
                    override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                        a2dp = proxy as? BluetoothA2dp
                        state = "ok"
                    }
                    override fun onServiceDisconnected(profile: Int) {
                        a2dp = null
                        state = "A2DP サービスが切れました"
                    }
                }, BluetoothProfile.A2DP)
            } catch (t: Throwable) {
                state = describe(t)
            }
        }
    }

    override fun readDevices(): String {
        val proxy = a2dp
        val reply = if (proxy == null) {
            ServiceReply(error = state)
        } else {
            try {
                ServiceReply(devices = proxy.connectedDevices.map { CodecReader.read(proxy, it, Problem.ACCESS_DENIED) })
            } catch (t: Throwable) {
                ServiceReply(error = describe(t))
            }
        }
        return Json.encodeToString(ServiceReply.serializer(), reply)
    }

    override fun destroy() {
        exitProcess(0)
    }

    private fun describe(t: Throwable): String {
        var e = t
        while (e is java.lang.reflect.InvocationTargetException && e.cause != null) e = e.cause!!
        return "${e.javaClass.simpleName}: ${e.message}"
    }
}
