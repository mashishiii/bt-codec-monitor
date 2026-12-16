package io.github.mashishiii.btcodecmonitor.ui

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import io.github.mashishiii.btcodecmonitor.UiActions
import io.github.mashishiii.btcodecmonitor.UiState
import io.github.mashishiii.btcodecmonitor.ui.theme.BtCodecTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * サンプルデータで主要画面を描く。描けることを毎回確かめ
 * -PshotsDir=/path を付けたときだけ PNG も書き出す。
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ScreenshotTest {
    @get:Rule val rule = createComposeRule()
    private val dir = System.getProperty("shotsDir")?.let(::File)

    private fun shot(name: String, state: UiState, tab: Tab = Tab.CODEC, check: () -> Unit = {}) {
        rule.setContent { BtCodecTheme { AppContent(state, UiActions(), tab) } }
        rule.waitForIdle()
        check()
        val d = dir ?: return
        d.mkdirs()
        File(d, "${name}.png").outputStream().use {
            rule.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test @Config(qualifiers = "w411dp-h841dp-xxhdpi")
    fun codecFolded() = shot("v0.1-codec-folded", SampleData.shizuku) {
        rule.onNodeWithTag("mode").assertExists()
        rule.onNodeWithText("LDAC 音質").assertExists()
    }

    @Test @Config(qualifiers = "w411dp-h841dp-xxhdpi")
    fun notAssociatedFolded() = shot("v0.1-not-associated-folded", SampleData.notAssociated) {
        rule.onNodeWithText("関連付ける").assertExists()
    }

    @Test @Config(qualifiers = "w411dp-h841dp-xxhdpi")
    fun noPermissionFolded() = shot("v0.1-permission-folded", SampleData.noPermission) {
        rule.onNodeWithText("許可する").assertExists()
    }

    @Test @Config(qualifiers = "w411dp-h841dp-xxhdpi")
    fun historyFolded() = shot("v0.1-history-folded", SampleData.shizuku, Tab.HISTORY)

    @Test @Config(qualifiers = "w411dp-h1300dp-xxhdpi")
    fun settingsFolded() = shot("v0.1-settings-folded", SampleData.settings, Tab.SETTINGS) {
        rule.onNodeWithText("Shizuku に許可をもらう").assertExists()
    }

    @Test @Config(qualifiers = "w841dp-h701dp-xhdpi")
    fun codecUnfolded() = shot("v0.1-codec-unfolded", SampleData.shizuku) {
        rule.onNodeWithText("変化の記録").assertExists()
    }
}
