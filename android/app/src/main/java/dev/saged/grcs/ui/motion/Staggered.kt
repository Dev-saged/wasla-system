// compose-ui-motion-managed
package dev.saged.grcs.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

fun Modifier.staggeredEntrance(index: Int, enabled: Boolean = true): Modifier = composed {
    val motion = rememberMotionEnabled() && enabled
    val progress = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (motion) {
            delay(index.coerceIn(0, MotionSpecs.MaxStaggerItems) * MotionSpecs.StaggerMs.toLong())
            progress.animateTo(1f, MotionSpecs.enter<Float>())
        }
    }
    graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 24.dp.toPx()
    }
}

/** ترقيم الدخول المتتابع: يعمل في اللحظات الأولى من فتح الشاشة فقط، وما يظهر بعدها (تمرير أو إعادة رسم) يظهر فوراً بلا وميض. */
object AutoStagger {
    private const val WINDOW_MS = 700L
    private var opened = -WINDOW_MS
    private var count = 0
    private val seen = HashSet<String>()
    /** الدخول المتتابع في أول فتح للشاشة فقط؛ العودة إليها تعرضها فوراً كما تُركت. */
    @Synchronized fun screen(key: String = "") { if (key.isNotEmpty() && !seen.add(key)) { opened = -WINDOW_MS; return }; opened = android.os.SystemClock.uptimeMillis(); count = 0 }
    /** ترتيب العنصر، أو -1 إن انتهت نافذة الدخول. */
    @Synchronized fun next(): Int = if (android.os.SystemClock.uptimeMillis() - opened > WINDOW_MS) -1 else count++
}

/** دخول متتابع بلا تمرير رقم: يناسب المكوّنات المشتركة. */
fun Modifier.autoEntrance(): Modifier = composed {
    val i = remember { AutoStagger.next() }
    if (i < 0) this else staggeredEntrance(i)
}
