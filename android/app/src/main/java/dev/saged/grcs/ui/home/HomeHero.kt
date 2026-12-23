package dev.saged.grcs.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.saged.grcs.config.BrandConfig.Fixed
import dev.saged.grcs.ui.components.fa
import dev.saged.grcs.ui.motion.autoEntrance
import dev.saged.grcs.ui.motion.pressScale
import dev.saged.grcs.ui.motion.rememberMotionEnabled
import dev.saged.grcs.ui.motion.shimmer
import dev.saged.grcs.ui.theme.LocalPalette

class HeroStat(val value: String, val label: String, val icon: ImageVector, val onClick: () -> Unit)

/**
 * لوحة الصدر وبصمة التطبيق «شمس الاكتمال»: شمس الفجر ترتفع فوق الخيام بقدر اكتمال البيانات (الأفق = 0%، القمة = 100%).
 * الأرقام الرئيسية هنا قابلة للضغط كبقية البطاقات.
 */
@Composable
fun HomeHero(total: Int, pct: Int?, stats: List<HeroStat>, foot: String?, onTotal: () -> Unit, onPct: () -> Unit) {
    val p = LocalPalette.current
    val motion = rememberMotionEnabled()
    val n by animateIntAsState(total, tween(if (motion) 800 else 0), label = "hero")
    val sun = remember { Animatable(0f) }
    LaunchedEffect(pct) {
        val to = (pct ?: 0) / 100f
        if (motion) sun.animateTo(to, tween(1100, easing = CubicBezierEasing(.2f, .8f, .2f, 1f))) else sun.snapTo(to)
    }
    Box(Modifier.fillMaxWidth().autoEntrance().clip(RoundedCornerShape(20.dp)).background(Brush.verticalGradient(listOf(Fixed.navyNight, Fixed.navyBase, Fixed.tealDeep)))) {
        Canvas(Modifier.matchParentSize()) { dawn(sun.value) }
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onTotal).padding(end = 12.dp)) {
                    Text("إجمالي الأفراد", color = Fixed.onNavyMute, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(fa(n), color = Color.White, fontSize = 40.sp, lineHeight = 50.sp, fontWeight = FontWeight.ExtraBold)
                }
                if (pct != null) Column(Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = "مركز الجودة", onClick = onPct).heightIn(min = 44.dp).padding(horizontal = 6.dp), horizontalAlignment = Alignment.End) {
                    Text("$pct%", color = Fixed.sunCore, fontSize = 18.sp, lineHeight = 26.sp, fontWeight = FontWeight.ExtraBold)
                    Text("اكتمال البيانات", color = Fixed.onNavyMute, fontSize = 11.5.sp)
                }
            }
            Spacer(Modifier.height(34.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                stats.forEach { s ->
                    val src = remember { MutableInteractionSource() }
                    Row(
                        Modifier.weight(1f).pressScale(src).clip(RoundedCornerShape(12.dp)).background(Fixed.navyNight.copy(alpha = .62f))
                            .clickable(interactionSource = src, indication = ripple(color = Color.White), onClick = s.onClick).heightIn(min = 52.dp).padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(s.icon, null, Modifier.size(18.dp), tint = Fixed.sunCore)
                        Column {
                            Text(s.value, color = Color.White, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.ExtraBold)
                            Text(s.label, color = Fixed.onNavyMute, fontSize = 11.5.sp, lineHeight = 17.sp)
                        }
                    }
                }
            }
            if (foot != null) Text(foot, color = Fixed.onNavySoft, fontSize = 11.5.sp, modifier = Modifier.padding(top = 10.dp))
        }
    }
}

/** مشهد الفجر: مسار الشمس المنقّط، الشمس وهالتها، ثم صف خيام عند الأفق. */
private fun DrawScope.dawn(f: Float) {
    val horizon = size.height - 78.dp.toPx()
    val cx = size.width * .40f; val rx = size.width * .22f; val ry = horizon - 26.dp.toPx()
    fun at(t: Float): Offset { val a = Math.toRadians(180.0 - 90.0 * t); return Offset(cx + rx * kotlin.math.cos(a).toFloat(), horizon - ry * kotlin.math.sin(a).toFloat()) }
    val arc = Path().apply { for (i in 0..24) at(i / 24f).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } }
    drawPath(arc, Color.White.copy(alpha = .22f), style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 5.dp.toPx()))))
    val s = at(f)
    drawCircle(Brush.radialGradient(listOf(Fixed.sunCore.copy(alpha = .5f), Fixed.sunCore.copy(alpha = .12f), Color.Transparent), s, 58.dp.toPx()), 58.dp.toPx(), s)
    drawCircle(Fixed.sunCore, 12.dp.toPx(), s)
    val ground = horizon + 8.dp.toPx()
    drawRect(Brush.verticalGradient(listOf(Fixed.tentNear, Fixed.navyNight), ground, size.height), Offset(0f, ground), androidx.compose.ui.geometry.Size(size.width, size.height - ground))
    val u = size.width / 100f
    // موضع كل خيمة وعرضها كنسبة من العرض، والباب مضاء بلون الشمس كلما ارتفعت
    listOf(4f to 13f, 20f to 17f, 41f to 12f, 57f to 18f, 79f to 15f).forEach { (x, w) -> tent(x * u, w * u, ground, f) }
}

private fun DrawScope.tent(x: Float, w: Float, base: Float, light: Float) {
    val h = w * .52f
    val body = Path().apply { moveTo(x, base); lineTo(x + w * .36f, base - h); lineTo(x + w * .72f, base); close() }
    val side = Path().apply { moveTo(x + w * .36f, base - h); lineTo(x + w * .78f, base - h * .9f); lineTo(x + w, base); lineTo(x + w * .72f, base); close() }
    val door = Path().apply { moveTo(x + w * .36f, base - h * .62f); lineTo(x + w * .25f, base); lineTo(x + w * .47f, base); close() }
    drawPath(side, Fixed.tentFar); drawPath(body, Fixed.tentLit)
    drawPath(door, Fixed.sunCore.copy(alpha = .25f + .6f * light))
}

/** هيكل تحميل الرئيسية قبل اكتمال أول مزامنة. */
@Composable
fun HomeSkeleton() {
    val p = LocalPalette.current
    val sh = RoundedCornerShape(16.dp)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(20.dp)).shimmer(p.track, p.surface))
        repeat(4) { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { repeat(2) { Box(Modifier.weight(1f).height(72.dp).clip(sh).shimmer(p.track, p.surface)) } } }
        Text("جارٍ تحميل بيانات المخيم لأول مرة، وستبقى محفوظة على هاتفك", color = p.mute, fontSize = 12.5.sp, modifier = Modifier.padding(top = 4.dp))
    }
}
