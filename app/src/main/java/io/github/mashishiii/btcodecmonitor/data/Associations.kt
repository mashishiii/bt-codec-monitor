package io.github.mashishiii.btcodecmonitor.data

import android.companion.AssociationInfo
import android.companion.AssociationRequest
import android.companion.BluetoothDeviceFilter
import android.companion.CompanionDeviceManager
import android.content.Context
import android.content.IntentSender
import java.util.concurrent.Executor

data class AssocItem(val id: Int, val address: String?, val name: String?)

/** CompanionDeviceManager で機器と関連付ける（標準モードでコーデックを読むのに要る）。 */
class Associations(context: Context, private val executor: Executor) {
    private val cdm: CompanionDeviceManager? =
        if (context.packageManager.hasSystemFeature(PackageManagerFeature)) context.getSystemService(CompanionDeviceManager::class.java) else null

    val supported: Boolean get() = cdm != null

    fun list(): List<AssocItem> = runCatching {
        cdm?.myAssociations.orEmpty().map { a: AssociationInfo ->
            AssocItem(a.id, a.deviceMacAddress?.toString()?.uppercase(), a.displayName?.toString())
        }
    }.getOrDefault(emptyList())

    fun addresses(): Set<String> = list().mapNotNull { it.address }.toSet()

    /** 指定した MAC アドレスだけに絞って関連付けの確認ダイアログを出す。 */
    fun associate(address: String, onPending: (IntentSender) -> Unit, onCreated: () -> Unit, onFailure: (String) -> Unit) {
        val m = cdm ?: return onFailure("この端末は機器の関連付けに対応していません")
        val request = AssociationRequest.Builder()
            .addDeviceFilter(BluetoothDeviceFilter.Builder().setAddress(address).build())
            .setSingleDevice(true)
            .build()
        try {
            m.associate(request, executor, object : CompanionDeviceManager.Callback() {
                override fun onAssociationPending(intentSender: IntentSender) = onPending(intentSender)
                override fun onAssociationCreated(associationInfo: AssociationInfo) = onCreated()
                override fun onFailure(error: CharSequence?) = onFailure(error?.toString() ?: "関連付けできませんでした")
            })
        } catch (e: Exception) {
            onFailure(e.message ?: "関連付けできませんでした")
        }
    }

    fun disassociate(id: Int) {
        runCatching { cdm?.disassociate(id) }
    }

    private companion object {
        const val PackageManagerFeature = "android.software.companion_device_setup"
    }
}
