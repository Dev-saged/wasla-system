package dev.saged.grcs.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.saged.grcs.data.ArText
import dev.saged.grcs.data.CampSummary
import dev.saged.grcs.ui.components.Bar
import dev.saged.grcs.ui.components.IconTile
import dev.saged.grcs.ui.components.QCard
import dev.saged.grcs.ui.components.SectionTitle
import dev.saged.grcs.ui.components.SegTabs
import dev.saged.grcs.ui.components.fa
import dev.saged.grcs.ui.icons.Fa
import dev.saged.grcs.ui.motion.autoEntrance
import dev.saged.grcs.ui.motion.pressScale
import dev.saged.grcs.ui.theme.rememberReduceMotion
import dev.saged.grcs.config.BrandConfig.Fixed
import dev.saged.grcs.ui.theme.LocalPalette

/** أداة في شبكة الأدوات السريعة. */
class QuickAction(val icon: ImageVector, val label: String, val color: Color? = null, val onClick: () -> Unit)

/** شبكة أدوات بأيقونات (3 أو 4 في الصف): بديل صفوف الأزرار المتشابهة، والأكثر استعمالاً أولاً. */
@Composable
fun QuickActions(items: List<QuickAction>, title: String? = "أدوات سريعة") {
    if (items.isEmpty()) return
    val p = LocalPalette.current
    if (title != null) SectionTitle(title)
    // عدد الأعمدة يمنع بقاء أداة وحيدة في الصف الأخير (5 → 3+2، 7 → 4+3)
    val cols = when { items.size <= 4 -> items.size; items.size % 4 == 0 || items.size % 4 == 3 -> 4; else -> 3 }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.chunked(cols).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { a ->
                    val src = remember { MutableInteractionSource() }
                    Column(
                        Modifier.weight(1f).fillMaxHeight().autoEntrance().pressScale(src).clip(RoundedCornerShape(16.dp)).background(p.surface)
                            .clickable(src, ripple(), role = Role.Button, onClick = a.onClick).heightIn(min = 84.dp).padding(horizontal = 4.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        IconTile(a.icon, a.color ?: p.pri, 40.dp, solid = false)
                        Text(a.label, color = p.head, fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2)
                    }
                }
                repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** شريحة عمرية في بطاقة التركيبة السكانية. */
private class Band(val key: String, val label: String, val n: Int, val color: Color)

/**
 * التركيبة السكانية في بطاقة واحدة: شريط الأعمار المكدّس وصفوف الفئات (تفتح الكشف)، ثم الذكور والإناث،
 * ثم الحالة الاجتماعية. تحل محل بطاقات الأعمار والجنس المنفصلة والمخططات المكررة (الهرم، الدائرة، الأعمدة).
 */
@Composable
fun Demography(total: Int, infant: Int, preschool: Int, school: Int, youth: Int, midAdult: Int, elderly: Int, male: Int, female: Int, widowed: Int, divorced: Int, onKpi: (String) -> Unit) {
    if (total <= 0) return
    val p = LocalPalette.current
    val bands = listOf(
        Band("infant", "رضّع أقل من سنة", infant, p.danger), Band("preschool", "أطفال 1-5 سنوات", preschool, p.warn),
        Band("school", "سن مدرسي 6-18", school, p.pri), Band("youth", "شباب 18-30", youth, p.blue),
        Band("midAdult", "بالغون 30-60", midAdult, if (p.dark) androidx.compose.ui.graphics.lerp(p.navyL, Color.White, .45f) else p.navy), Band("elderly", "كبار السن +60", elderly, p.purple),
    )
    val known = bands.sumOf { it.n }.coerceAtLeast(1)
    SectionTitle("التركيبة السكانية") { Text(ArText.num(total) + " فرد", color = p.mute, fontSize = 12.sp) }
    QCard(pad = 16.dp) {
        Row(Modifier.fillMaxWidth().height(14.dp).clip(CircleShape)) {
            bands.forEach { b -> if (b.n > 0) Box(Modifier.weight(b.n.toFloat()).fillMaxHeight().background(b.color).clickable { onKpi(b.key) }) }
        }
        Spacer(Modifier.height(8.dp))
        bands.forEach { b ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button) { onKpi(b.key) }.heightIn(min = 44.dp).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(Modifier.size(10.dp).background(b.color, CircleShape))
                Text(b.label, color = p.ink, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text(pctOf(b.n, known), color = p.mute, fontSize = 12.sp)
                Text(fa(b.n), color = p.head, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.End, modifier = Modifier.width(48.dp))
            }
        }
        Box(Modifier.fillMaxWidth().padding(vertical = 10.dp).height(1.dp).background(p.line))
        // الذكور والإناث: شريط مزدوج والضغط على أيٍّ منهما يفتح كشفه
        val g = (male + female).coerceAtLeast(1)
        val femaleC = if (p.dark) Color(0xFFF472B6) else Fixed.female
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GenderSide(Fa.Mars, "الذكور", male, pctOf(male, g), p.blue, Modifier.weight(1f)) { onKpi("male") }
            GenderSide(Fa.Venus, "الإناث", female, pctOf(female, g), femaleC, Modifier.weight(1f)) { onKpi("female") }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape)) {
            if (male > 0) Box(Modifier.weight(male.toFloat()).fillMaxHeight().background(p.blue))
            if (female > 0) Box(Modifier.weight(female.toFloat()).fillMaxHeight().background(femaleC))
            if (male + female == 0) Box(Modifier.weight(1f).fillMaxHeight().background(p.line))
        }
        if (widowed + divorced > 0) Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SocialChip(Fa.Ring, "أرامل", widowed, Modifier.weight(1f)) { onKpi("widowed") }
            SocialChip(Fa.HeartCrack, "مطلّقات/ين", divorced, Modifier.weight(1f)) { onKpi("divorced") }
        }
    }
}

@Composable
private fun GenderSide(icon: ImageVector, label: String, n: Int, pct: String, color: Color, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(
        modifier.clip(RoundedCornerShape(12.dp)).background(color.copy(alpha = if (p.dark) .14f else .07f)).clickable(role = Role.Button, onClick = onClick).heightIn(min = 52.dp).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, null, Modifier.size(16.dp), tint = color)
        Column(Modifier.weight(1f)) {
            Text(fa(n), color = p.head, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 22.sp)
            Text(label, color = p.mute, fontSize = 12.sp, lineHeight = 17.sp)
        }
        Text(pct, color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SocialChip(icon: ImageVector, label: String, n: Int, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(
        modifier.clip(RoundedCornerShape(12.dp)).background(p.surface2).clickable(role = Role.Button, onClick = onClick).heightIn(min = 44.dp).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, null, Modifier.size(13.dp), tint = p.mute)
        Text(label, color = p.ink, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(fa(n), color = p.head, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
    }
}

private fun pctOf(a: Int, b: Int) = if (b <= 0) "0%" else "${Math.round(a * 100f / b)}%"

/**
 * لوحة المخيمات للمدير: مخيم واحد في كل صف (السكان، الأسر، الجودة، الحالات الحرجة) بترتيب قابل للتبديل.
 * تحل محل «ترتيب المخيمات بالسكان» و«الحالات الحرجة حسب المخيم» و«جودة البيانات حسب المخيم».
 */
@Composable
fun CampsBoard(camps: List<CampSummary>, quality: Map<String, Int>, critical: Map<String, Int>, onCamp: (String) -> Unit, onAll: () -> Unit) {
    if (camps.isEmpty()) return
    val p = LocalPalette.current
    val reduce = rememberReduceMotion()
    var mode by rememberSaveable { mutableIntStateOf(0) }
    SectionTitle("المخيمات") { Text(ArText.camps(camps.size), color = p.mute, fontSize = 12.sp) }
    QCard(pad = 12.dp) {
        SegTabs(listOf("الأكثر سكاناً", "الحالات الحرجة", "الأضعف جودة"), mode, { mode = it })
        Spacer(Modifier.height(6.dp))
        AnimatedContent(mode, transitionSpec = { if (reduce) fadeIn(tween(0)) togetherWith fadeOut(tween(0)) else fadeIn(tween(220)) togetherWith fadeOut(tween(120)) }, label = "board") { m ->
            val sorted = when (m) {
                1 -> camps.sortedByDescending { critical[it.id] ?: 0 }
                2 -> camps.sortedBy { quality[it.id] ?: 101 }
                else -> camps.sortedByDescending { it.stats.total }
            }
            val maxT = (camps.maxOfOrNull { it.stats.total } ?: 1).coerceAtLeast(1)
            Column {
                sorted.take(6).forEachIndexed { i, c ->
                    if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(p.line.copy(alpha = .6f)))
                    CampRow(i + 1, c, quality[c.id], critical[c.id] ?: 0, c.stats.total.toFloat() / maxT) { onCamp(c.id) }
                }
                if (camps.size > 6) Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClick = onAll).heightIn(min = 44.dp),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("كل المخيمات (${fa(camps.size)})", color = p.pri, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                    Icon(Fa.ChevronLeft, null, Modifier.padding(start = 6.dp).size(11.dp), tint = p.pri)
                }
            }
        }
    }
}

@Composable
private fun CampRow(rank: Int, c: CampSummary, q: Int?, crit: Int, frac: Float, onClick: () -> Unit) {
    val p = LocalPalette.current
    val qc = when { q == null -> p.mute; q >= 85 -> p.ok; q >= 60 -> p.warn; else -> p.danger }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClick = onClick).heightIn(min = 64.dp).padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(28.dp).background(p.surface2, CircleShape), contentAlignment = Alignment.Center) {
            Text(fa(rank), color = p.head, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(c.name, color = p.head, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (crit > 0) Row(Modifier.clip(CircleShape).background(p.danger.copy(alpha = .1f)).padding(horizontal = 8.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Fa.TriangleExclamation, null, Modifier.size(10.dp), tint = p.danger)
                    Text(fa(crit), color = p.danger, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }
            Bar(frac, p.tealL, h = 6.dp)
            Text("${fa(c.stats.total)} فرد · ${ArText.families(c.stats.families)}", color = p.mute, fontSize = 12.sp)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (q == null) "—" else "$q%", color = qc, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
            Text("الجودة", color = p.mute, fontSize = 10.5.sp)
        }
    }
}

/** معلومات المخيم مختصرة للمدير: الحقول المعبأة فقط، ورابط لإكمالها إن كانت فارغة. */
@Composable
fun CampInfoCard(rows: List<Pair<String, String>>, families: Int, onEdit: () -> Unit) {
    val p = LocalPalette.current
    val filled = rows.filter { it.second.isNotBlank() }
    QCard(pad = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IconTile(Fa.Tents, p.pri, 36.dp, solid = false)
            Column(Modifier.weight(1f)) {
                Text("معلومات المخيم", color = p.head, fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
                Text(ArText.families(families) + " مسجّلة", color = p.mute, fontSize = 12.sp)
            }
            Row(Modifier.clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClick = onEdit).heightIn(min = 44.dp).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Fa.Pen, null, Modifier.size(12.dp), tint = p.pri)
                Text(if (filled.isEmpty()) "إكمال" else "تعديل", color = p.pri, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
        if (filled.isEmpty()) Text("لم تُعبّأ بيانات المسؤولين والمنطقة بعد", color = p.mute, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp))
        filled.forEach { (k, v) ->
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(k, color = p.mute, fontSize = 13.sp, modifier = Modifier.width(96.dp))
                Text(v, color = p.ink, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            }
        }
    }
}
