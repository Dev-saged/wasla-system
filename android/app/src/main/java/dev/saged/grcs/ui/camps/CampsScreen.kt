package dev.saged.grcs.ui.camps

import dev.saged.grcs.ui.components.ToolTile
import dev.saged.grcs.data.ArText
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Icon
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.saged.grcs.auth.AuthState
import dev.saged.grcs.data.CampInfo
import dev.saged.grcs.data.CampSummary
import dev.saged.grcs.data.DataRepo
import dev.saged.grcs.data.Quality
import dev.saged.grcs.ui.components.AppHeader
import dev.saged.grcs.ui.components.Btn
import dev.saged.grcs.ui.components.BtnKind
import dev.saged.grcs.ui.components.EmptyState
import dev.saged.grcs.ui.components.HeaderBtn
import dev.saged.grcs.ui.components.QCard
import dev.saged.grcs.ui.components.QField
import dev.saged.grcs.ui.components.Ring
import dev.saged.grcs.ui.components.SearchBox
import dev.saged.grcs.ui.components.fa
import dev.saged.grcs.ui.icons.Fa
import dev.saged.grcs.ui.icons.QIcons
import dev.saged.grcs.ui.theme.LocalPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** شاشة المخيمات للمدير كما في الويب: أدوات عامة أعلى الشاشة، بحث موحّد، ثم بطاقة لكل مخيم (أرقام، اكتمال، تفاصيل، كشف، حذف). */
/** محسوبات شاشة المخيمات على مستوى العملية: تُعرض فوراً عند العودة وتُحدَّث للمخيم المتغيّر فقط. */
private data class CampMemo(val quality: Map<String, Int> = emptyMap(), val critFam: Map<String, Int> = emptyMap(), val lastEdit: Map<String, Long> = emptyMap(),
    val waiting: Map<String, Int> = emptyMap(), val infos: Map<String, CampInfo> = emptyMap(), val vers: Map<String, Long> = emptyMap())
@Volatile private var campMemo = CampMemo()

@Composable
fun CampsScreen(auth: AuthState, data: DataRepo, onOpen: (String) -> Unit = {}, onFamily: (String, String) -> Unit = { _, _ -> }) {
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()
    var camps by remember { mutableStateOf(data.cached(auth).sortedByDescending { it.stats.total }) }
    val admin = auth.user.role == "admin"
    var del by remember { mutableStateOf<CampSummary?>(null) }
    var critFam by remember { mutableStateOf(campMemo.critFam) }
    var sub by remember { mutableStateOf("") }
    LaunchedEffect(dev.saged.grcs.ui.shell.ShellState.campsRoute) { dev.saged.grcs.ui.shell.ShellState.campsRoute?.let { if (it.startsWith("detail:")) onOpen(it.removePrefix("detail:")) else sub = it; dev.saged.grcs.ui.shell.ShellState.campsRoute = null } }
    var q by remember { mutableStateOf("") }
    var hits by remember { mutableStateOf<List<Triple<String, String, org.json.JSONObject>>>(emptyList()) }
    var quality by remember { mutableStateOf(campMemo.quality) }
    var infos by remember { mutableStateOf(campMemo.infos) }
    var note by remember { mutableStateOf("") }
    var lastEdit by remember { mutableStateOf(campMemo.lastEdit) }
    var waiting by remember { mutableStateOf(campMemo.waiting) }
    fun reload() { camps = data.cached(auth).sortedByDescending { it.stats.total } }
    val fmt = remember { SimpleDateFormat("yyyy/MM/dd", Locale.US) }

    LaunchedEffect(camps.size) {
        // يُعاد الحساب للمخيم الذي تغيّرت بياناته فقط
        withContext(Dispatchers.IO) {
            val q = HashMap(campMemo.quality); val cf = HashMap(campMemo.critFam); val le = HashMap(campMemo.lastEdit); val vs = HashMap(campMemo.vers)
            for (c in camps) {
                val v = data.version(c.id); if (vs[c.id] == v) continue
                val ps = data.people.readOnly(c.id)
                q[c.id] = runCatching { Quality.report(ps).first }.getOrDefault(0)
                cf[c.id] = runCatching { dev.saged.grcs.data.Vuln.families(ps).count { it.result.tier == "critical" } }.getOrDefault(0)
                le[c.id] = ps.maxOfOrNull { it.optLong("updatedAt", it.optLong("createdAt")) } ?: 0L
                vs[c.id] = v
            }
            campMemo = campMemo.copy(quality = q, critFam = cf, lastEdit = le, vers = vs, waiting = camps.associate { c -> c.id to data.people.pendingCount(c.id) })
        }
        quality = campMemo.quality; critFam = campMemo.critFam; lastEdit = campMemo.lastEdit; waiting = campMemo.waiting
        infos = withContext(Dispatchers.IO) { camps.mapNotNull { c -> runCatching { c.id to data.campInfo(auth, c.id) }.getOrNull() }.toMap() }.also { campMemo = campMemo.copy(infos = it) }
    }
    LaunchedEffect(q) {
        hits = if (q.trim().length < 2) emptyList() else withContext(Dispatchers.IO) {
            val n = q.trim()
            data.campList(auth).flatMap { (cid, cn) -> data.people.search(cid, n, 30).map { Triple(cid, cn, it) } }.take(30)
        }
    }
    when {
        sub == "cats" -> { CatsPage(auth, data) { sub = "" }; return }
        sub == "aid" -> { dev.saged.grcs.ui.more.AidScreen(auth, data) { sub = "" }; return }
        sub == "quality" -> { dev.saged.grcs.ui.more.QualityPage(auth, data) { sub = "" }; return }
        sub == "export" -> { dev.saged.grcs.ui.more.ExportPage(auth, data) { sub = "" }; return }
        sub == "reconcile" -> { dev.saged.grcs.ui.more.ReconcilePage(auth, data) { sub = "" }; return }
        sub == "danger" -> { dev.saged.grcs.ui.more.CampDangerPage(auth, data) { sub = ""; reload() }; return }
    }
    Column(Modifier.fillMaxSize()) {
        AppHeader("المخيمات", "", conn = null, mark = Fa.Tents, search = true)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (admin) {
                Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ToolTile(Fa.UsersViewfinder, "مطابقة كشف وطني", "مطابقة وتكميل البيانات الناقصة", Modifier.weight(1f).fillMaxHeight()) { sub = "reconcile" }
                    ToolTile(Fa.LayerGroup, "كشوفات التصنيفات", "أيتام، حوامل، مرضى… لكل المخيمات", Modifier.weight(1f).fillMaxHeight()) { sub = "cats" }
                }
                Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ToolTile(Fa.BoxOpen, "المساعدات", "المستحقون والمستلمون", Modifier.weight(1f).fillMaxHeight()) { sub = "aid" }
                    ToolTile(Fa.ShieldHalved, "مركز الجودة", "نواقص وأخطاء الكشوف", Modifier.weight(1f).fillMaxHeight()) { sub = "quality" }
                }
                Btn("تصدير بيانات المخيمات", { sub = "export" }, Modifier.fillMaxWidth(), BtnKind.Navy, Fa.FileExcel)
                SearchBox(q, { q = it }, "بحث موحّد: اسم شخص أو مخيم...")
                hits.forEach { (cid, cn, ps) ->
                    QCard(Modifier, { onFamily(cid, ps.optString("familyId").ifEmpty { "i_" + ps.optString("id") }) }) {
                        Text(ps.optString("fullName"), color = p.ink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(cn + " · " + ps.optString("nationalId").ifEmpty { "بلا هوية" }, color = p.mute, fontSize = 12.sp)
                    }
                }
            }
            if (admin) {
                val stale = camps.filter { c -> c.stats.total > 0 && lastEdit[c.id]?.let { it > 0 && System.currentTimeMillis() - it > 3 * 86_400_000L } == true }
                if (stale.isNotEmpty()) dev.saged.grcs.ui.components.OfflineBanner("${ArText.camps(stale.size)} بلا تعديل منذ أكثر من 3 أيام: " + stale.take(4).joinToString("، ") { it.name } + if (stale.size > 4) "…" else "")
            }
            if (note.isNotEmpty()) Text(note, color = p.mute, fontSize = 12.sp)
            if (camps.isEmpty()) EmptyState(Fa.Tent, "لا توجد مخيمات بعد", "أنشئ حساب مندوب مخيم من شاشة الحسابات")
            camps.filter { q.isBlank() || it.name.contains(q.trim()) }.forEach { c ->
                val info = infos[c.id]
                val crit = critFam[c.id] ?: 0
                QCard(Modifier, { onOpen(c.id) }) {
                    val pct = quality[c.id] ?: 0
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(c.name, color = p.head, fontSize = 16.5.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold)
                            Text(info?.supervisor?.ifEmpty { null } ?: "لم يُحدَّد مسؤول", color = p.mute, fontSize = 12.5.sp)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Ring(pct / 100f, if (pct >= 85) p.success else if (pct >= 60) p.warn else p.danger, 48.dp, "$pct%")
                            Text("اكتمال", color = p.mute, fontSize = 11.sp, lineHeight = 17.sp)
                        }
                    }
                    val days = lastEdit[c.id]?.takeIf { it > 0 }?.let { ((System.currentTimeMillis() - it) / 86_400_000L).toInt() }
                    val wait = waiting[c.id] ?: 0
                    val cells = listOfNotNull(
                        Triple(fa(c.stats.total), "فرد", null), Triple(fa(c.stats.families), "أسرة", null),
                        if (crit > 0) Triple(fa(crit), "أسرة حرجة", p.danger) else null,
                        days?.let { Triple(if (it <= 0) "اليوم" else "قبل ${ArText.days(it)}", "آخر تعديل", if (it > 3) p.warn else null) },
                        info?.lastUpdated?.takeIf { it > 0 }?.let { Triple(fmt.format(Date(it)), "آخر تحديث", null) },
                        if (wait > 0) Triple(fa(wait), "بانتظار الرفع", p.warn) else null,
                    )
                    cells.chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { (v, l, col) -> Box(Modifier.weight(1f)) { Stat(v, l, col) } }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Btn("التفاصيل", { onOpen(c.id) }, Modifier.weight(1f), BtnKind.Outline, Fa.ArrowLeft, small = true)
                        Btn("كشف Excel", {
                            scope.launch {
                                val r = withContext(Dispatchers.IO) { data.export.run("xlsx", c.id, c.name, data.people.persons(c.id), false) }
                                note = if (r.ok) "تم حفظ ${ArText.records(r.count)}: ${r.name}" else "تعذّر الحفظ — تحقق من إذن التخزين"
                            }
                        }, Modifier.weight(1f), BtnKind.Outline, Fa.Download, small = true)
                        if (admin) Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(p.danger.copy(alpha = if (p.dark) .18f else .08f)).clickable(role = androidx.compose.ui.semantics.Role.Button) { del = c }, contentAlignment = Alignment.Center) {
                            Icon(Fa.Trash, "حذف ${c.name}", Modifier.size(15.dp), tint = p.danger)
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
    del?.let { c ->
        dev.saged.grcs.ui.components.ConfirmSheet("سيتم حذف مخيم \"${c.name}\" مع كل بياناته (الأفراد، الأسر، الرسائل، أي حسابات متبقية تابعة له) من هذا الجهاز ومن قاعدة البيانات المركزية. تبقى نسخة من المخيم وأفراده وحساباته في سلة المحذوفات 30 يوماً (الرسائل لا تُستعاد).", "حذف المخيم نهائياً", "حذف نهائي", icon = Fa.Trash, onCancel = { del = null }) {
            del = null
            scope.launch { val e = withContext(Dispatchers.IO) { data.wipeCamp(auth, c.id, c.name, true) }; note = e ?: "تم حذف المخيم"; reload() }
        }
    }
}

@Composable
private fun Stat(value: String, label: String, color: androidx.compose.ui.graphics.Color? = null) {
    val p = LocalPalette.current
    Column {
        Text(value, color = color ?: p.head, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text(label, color = p.mute, fontSize = 12.5.sp)
    }
}
