package dev.saged.grcs

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import dev.saged.grcs.ui.shell.SystemBarsFrame
import dev.saged.grcs.ui.theme.GrcsTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** يحاكي شريط حالة 24 وشريط أزرار 48: المحتوى بين الحزامين فقط، والهوامش داخل الشاشات لا تتضاعف. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ar-w412dp-h915dp-mdpi")
class SystemBarsTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun contentStaysBetweenBands() {
        rule.activity.runOnUiThread { WindowCompat.setDecorFitsSystemWindows(rule.activity.window, false) }
        rule.setContent { GrcsTheme { SystemBarsFrame { Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().testTag("inner")) } } }
        fakeBars(rule.activity, top = 24, bottom = 48)
        rule.waitForIdle()
        val root = rule.onNodeWithTag("band-top").getBoundsInRoot()
        assertEquals(24.dp, root.bottom - root.top)
        val inner = rule.onNodeWithTag("inner").getBoundsInRoot()
        assertEquals(24.dp, inner.top)
        assertEquals(915.dp - 48.dp, inner.bottom)
        val nav = rule.onNodeWithTag("band-bottom").getBoundsInRoot()
        assertEquals(48.dp, nav.bottom - nav.top)
    }

    companion object {
        fun fakeBars(a: ComponentActivity, top: Int, bottom: Int) = a.runOnUiThread {
            val wi = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, top, 0, 0))
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, bottom))
                .setVisible(WindowInsetsCompat.Type.statusBars(), true).setVisible(WindowInsetsCompat.Type.navigationBars(), true)
                .build()
            ViewCompat.dispatchApplyWindowInsets(a.window.decorView, wi)
        }
    }
}
