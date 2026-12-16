package io.github.mashishiii.btcodecmonitor.data

import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothCodecConfig
import android.bluetooth.BluetoothCodecStatus
import android.bluetooth.BluetoothDevice
import android.os.Build
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method

/**
 * BluetoothA2dp#getCodecStatus（@SystemApi）をリフレクションで呼んで素の値にする。
 * アプリのプロセスと Shizuku の UserService の両方から使う。
 */
@SuppressLint("MissingPermission")
object CodecReader {
    private val getCodecStatus: Method? by lazy {
        runCatching { BluetoothA2dp::class.java.getMethod("getCodecStatus", BluetoothDevice::class.java) }.getOrNull()
    }

    /** 失敗した理由をそのまま投げる（SecurityException など）。 */
    fun readStatus(a2dp: BluetoothA2dp, device: BluetoothDevice): BluetoothCodecStatus? {
        val m = getCodecStatus ?: throw UnsupportedOperationException("getCodecStatus が見つかりません")
        try {
            return m.invoke(a2dp, device) as BluetoothCodecStatus?
        } catch (e: InvocationTargetException) {
            throw e.targetException ?: e
        }
    }

    fun toInfo(c: BluetoothCodecConfig): CodecInfo {
        var id: Long? = null
        var raw: String? = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            runCatching {
                c.extendedCodecType?.let { t ->
                    id = t.codecId
                    raw = t.codecName
                }
            }
        }
        @Suppress("DEPRECATION")
        val type = c.codecType
        return CodecInfo(
            codecType = type,
            codecId = id,
            rawName = raw,
            sampleRateHz = CodecMath.sampleRateHz(c.sampleRate),
            bitsPerSample = CodecMath.bitsPerSample(c.bitsPerSample),
            channelMode = c.channelMode,
            codecSpecific1 = c.codecSpecific1,
            codecSpecific2 = c.codecSpecific2,
            codecSpecific3 = c.codecSpecific3,
            codecSpecific4 = c.codecSpecific4,
        )
    }

    fun deviceName(device: BluetoothDevice): String =
        runCatching { device.alias ?: device.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: device.address

    /**
     * 1 台ぶん読む。denied は SecurityException のときに付ける理由（関連付けの有無で変える）。
     */
    fun read(a2dp: BluetoothA2dp, device: BluetoothDevice, denied: Problem): DeviceReading {
        val name = deviceName(device)
        val playing = runCatching { a2dp.isA2dpPlaying(device) }.getOrDefault(false)
        val base = DeviceReading(address = device.address.uppercase(), name = name, playing = playing)
        return try {
            val status = readStatus(a2dp, device) ?: return base.copy(problem = Problem.NO_STATUS)
            val cfg = status.codecConfig ?: return base.copy(problem = Problem.NO_STATUS)
            val info = toInfo(cfg)
            val selectable = status.codecsSelectableCapabilities.map { toInfo(it).displayName }.distinct()
            base.copy(codec = info, selectable = selectable)
        } catch (e: SecurityException) {
            base.copy(problem = denied, detail = e.message)
        } catch (e: Throwable) {
            base.copy(problem = Problem.ERROR, detail = "${e.javaClass.simpleName}: ${e.message}")
        }
    }
}
