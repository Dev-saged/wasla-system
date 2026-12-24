package dev.saged.grcs.ui.home

import dev.saged.grcs.config.BrandConfig.Fixed
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.saged.grcs.data.Quality
import dev.saged.grcs.data.Vuln
import dev.saged.grcs.ui.components.Btn
import dev.saged.grcs.ui.components.BtnKind
import dev.saged.grcs.ui.components.KpiCard
import dev.saged.grcs.ui.components.QCard
import dev.saged.grcs.ui.components.SectionTitle
import dev.saged.grcs.ui.components.fa
import dev.saged.grcs.ui.icons.QIcons
import dev.saged.grcs.ui.theme.LocalPalette

/** أقسام رئيسية المخيم بترتيب الويب: الهشاشة (قابلة للنقر)، مهام الجودة، توزيع الجنس، توزيع الأعمار. */
@Composable
fun CampSections(tiers: Map<String, Int>, qpct: Int, qcounts: Map<String, Int>, sim: Int, onFilter: (String) -> Unit, onGo: (String) -> Unit) {
    val p = LocalPalette.current
    val order = listOf("critical" to p.acc, "high" to p.tierHigh, "medium" to p.tierMedium, "stable" to p.tierStable)
    val n = order.sumOf { tiers[it.first] ?: 0 }
    if (n > 0) {
        SectionTitle("مؤشر الهشاشة") { Text("$n أسرة", color = p.mute, fontSize = 12.sp) }
        QCard {
            Row(Modifier.fillMaxWidth().height(12.dp).clip(CircleShape)) {
                order.forEach { (k, c) -> val v = tiers[k] ?: 0; if (v > 0) Box(Modifier.weight(v.toFloat()).fillMaxHeight().background(c).clickable { onFilter("tier:$k") }) }
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Vuln.tiers.forEach { (k, label) ->
                    val c = order.first { it.first == k }.second
                    Column(Modifier.weight(1f).heightIn(min = 44.dp).clickable { onFilter("tier:$k") }, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(fa(tiers[k] ?: 0), color = p.ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(Modifier.size(8.dp).background(c, CircleShape)); Text(label, color = p.mute, fontSize = 11.5.sp)
                        }
                    }
                }
            }
        }
    }
    val open = Quality.rules.filter { (qcounts[it.key] ?: 0) > 0 }
    val doneN = Quality.rules.size - open.size
    val pc = if (qpct < 60) p.danger else if (qpct < 85) p.warn else p.ok
    SectionTitle("مهام جودة البيانات") { Box(Modifier.background(pc.copy(alpha = .14f), RoundedCornerShape(12.dp)).padding(horizontal = 10.dp, vertical = 3.dp)) { Text("جودة البيانات \u2066$qpct%\u2069", color = pc, fontSize = 12.sp, fontWeight = FontWeight.Bold) } }
    QCard {
        // أهم 4 مهام فقط على الرئيسية، والباقي في مركز الجودة
        open.take(4).forEach { r ->
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { onFilter("q:" + r.key) }, verticalAlignment = Alignment.CenterVertically) {
                Text(fa(qcounts[r.key] ?: 0), color = p.warn, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.background(p.warn.copy(alpha = .14f), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 2.dp))
                Text(r.label, color = p.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
            }
        }
        if (sim > 0 && open.size < 4) Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { onGo("similar") }, verticalAlignment = Alignment.CenterVertically) {
            Text("$sim", color = p.warn, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.background(p.warn.copy(alpha = .14f), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 2.dp))
            Text("أسماء متشابهة محتملة التكرار", color = p.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
        }
        if (open.size > 4) Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp)).clickable { onGo("quality") }, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Text("عرض كل المهام (${open.size + if (sim > 0) 1 else 0})", color = p.pri, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
            androidx.compose.material3.Icon(dev.saged.grcs.ui.icons.Fa.ChevronLeft, null, Modifier.padding(start = 6.dp).size(11.dp), tint = p.pri)
        }
        if (open.isEmpty() && sim == 0) Text("كل مهام الجودة منجزة", color = p.ok, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp))
        if (doneN > 0 && open.isNotEmpty()) Text("$doneN من ${Quality.rules.size} مهام مكتملة", color = p.mute, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
    }
}

/** رئيسية مدخل البيانات: بطاقتان (ما أدخله، اليوم) وبطاقة تلميح بزر إدخال سريع — كما في refreshDataEntryDashboard. */
@Composable
fun DataEntryBody(mine: Int, today: Int, onRapid: () -> Unit) {
    val p = LocalPalette.current
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        KpiCard("إجمالي ما أدخلتَه", mine, p.tealL, QIcons.Person, Modifier.weight(1f), index = 0)
        KpiCard("اليوم", today, p.navy.takeIf { !p.dark } ?: p.blue, QIcons.Clock, Modifier.weight(1f), index = 1)
    }
    Spacer(Modifier.height(12.dp))
    QCard {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("استخدم زر «+» لإضافة فرد جديد، أو الإدخال السريع للأسر المتتابعة", color = p.mute, fontSize = 14.sp, textAlign = TextAlign.Center)
            Btn("إدخال سريع", onRapid, Modifier.fillMaxWidth(), BtnKind.Primary, QIcons.Bolt)
        }
    }
}
