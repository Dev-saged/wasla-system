package dev.saged.grcs.ui.shell

import android.app.Activity
import android.os.Build
import android.view.Window
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.core.view.WindowCompat
import dev.saged.grcs.ui.theme.LocalPalette

/** أيقونات النظام: فاتحة على الحزام العلوي الغامق دائماً، والسفلية تتبع سطح التطبيق. */
fun barIcons(w: Window, dark: Boolean) {
    WindowCompat.getInsetsController(w, w.decorView).apply {
        isAppearanceLightStatusBars = false
        isAppearanceLightNavigationBars = !dark
    }
    if (Build.VERSION.SDK_INT >= 29) { w.isNavigationBarContrastEnforced = false; w.isStatusBarContrastEnforced = false }
}

/**
 * حدود النظام: حزام صلب تحت شريط الحالة وآخر تحت شريط التنقل، والمحتوى بينهما فقط.
 * الهوامش تُستهلك هنا، فـstatusBarsPadding/navigationBarsPadding داخل الشاشات تصير صفراً ولا يتضاعف شيء،
 * وimePadding يعطي ارتفاع لوحة المفاتيح ناقص الحزام السفلي.
 */
@Composable
fun SystemBarsFrame(content: @Composable () -> Unit) {
    val p = LocalPalette.current
    val view = LocalView.current
    if (!view.isInEditMode) SideEffect { (view.context as? Activity)?.window?.let { barIcons(it, p.dark) } }
    val sides = WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal)
    Column(Modifier.fillMaxSize().background(p.surface)) {
        Spacer(Modifier.fillMaxWidth().background(p.bandTop).windowInsetsTopHeight(WindowInsets.statusBars).testTag("band-top"))
        Box(
            Modifier.weight(1f).fillMaxWidth().windowInsetsPadding(sides)
                .consumeWindowInsets(WindowInsets.systemBars.union(WindowInsets.displayCutout)).testTag("app-frame"),
        ) { content() }
        Spacer(Modifier.fillMaxWidth().background(p.surface).windowInsetsBottomHeight(WindowInsets.navigationBars).testTag("band-bottom"))
    }
}
