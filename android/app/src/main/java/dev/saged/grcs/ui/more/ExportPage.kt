package dev.saged.grcs.ui.more

import dev.saged.grcs.config.BrandConfig.Fixed
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.saged.grcs.auth.AuthState
import dev.saged.grcs.data.DataRepo
import dev.saged.grcs.data.ExportResult
import dev.saged.grcs.data.PFilter
import dev.saged.grcs.data.Stats
import dev.saged.grcs.ui.components.AppHeader
import dev.saged.grcs.ui.components.Btn
import dev.saged.grcs.ui.components.BtnKind
import dev.saged.grcs.ui.components.QChip
import dev.saged.grcs.ui.components.QField
import dev.saged.grcs.ui.components.SectionTitle
import dev.saged.grcs.ui.icons.Fa
import dev.saged.grcs.ui.components.FilterLabel
import dev.saged.grcs.ui.icons.QIcons
import dev.saged.grcs.ui.theme.LocalPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** تصدير تقرير مخصص كما في الويب: حسب الأسرة أو حسب الفرد بتصفية مفصّلة، أسرة محددة، عدّاد، Excel وCSV وطباعة وملفات محفوظة. */
@Composable
fun ExportPage(auth: AuthState, data: DataRepo, onBack: () -> Unit) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val camps = remember { data.ctxCamps(auth) }
    var camp by remember { mutableStateOf(if (camps.size > 1) "*" else camps.firstOrNull()?.first.orEmpty()) }
    var mode by remember { mutableStateOf("family") }
    var gender by remember { mutableStateOf("all") }
    var age by remember { mutableStateOf("all") }
    var ageMin by remember { mutableStateOf("") }
    var ageMax by remember { mutableStateOf("") }
    val flags = remember { mutableStateListOf<String>() }
    var family by remember { mutableStateOf("all") }
    var famMenu by remember { mutableStateOf(false) }
    var persons by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var res by remember { mutableStateOf<ExportResult?>(null) }
    val files = remember { mutableStateListOf<dev.saged.grcs.data.ExFile>() }
    var toDelete by remember { mutableStateOf<dev.saged.grcs.data.ExFile?>(null) }
    fun reload() { scope.launch { val l = withContext(Dispatchers.IO) { dev.saged.grcs.data.ExportFiles.list(ctx) }; files.clear(); files.addAll(l) } }
    LaunchedEffect(Unit) { reload() }

    LaunchedEffect(camp) {
        persons = withContext(Dispatchers.IO) { if (camp == "*") camps.flatMap { data.people.persons(it.first) } else data.people.persons(camp) }
        family = "all"
    }
    val heads = remember(persons) { persons.filter { it.optBoolean("isFamilyHead") }.sortedBy { it.optString("fullName") } }
    fun famKey(m: JSONObject) = m.optString("familyId").ifEmpty { "i_" + m.optString("id") }

    fun match(m: JSONObject): Boolean {
        if (gender != "all" && m.optString("gender") != gender) return false
        val a = Stats.ageOf(m)
        if (age == "custom") { val lo = ageMin.toIntOrNull() ?: 0; val hi = ageMax.toIntOrNull() ?: 200; if (a == null || a < lo || a > hi) return false }
        else if (age != "all" && dev.saged.grcs.data.Derive.ageBucket(a) != age) return false
        if ("pregnant" in flags && !m.optBoolean("isPregnant")) return false
        if ("chronic" in flags && !m.optBoolean("hasChronicDisease")) return false
        if ("disability" in flags && !m.optBoolean("hasDisability")) return false
        if ("widowed" in flags && !dev.saged.grcs.data.Derive.isWidowed(m)) return false
        if ("divorced" in flags && !dev.saged.grcs.data.Derive.isDivorced(m)) return false
        if ("nophone" in flags && m.optString("phone").isNotEmpty()) return false
        if ("noid" in flags && m.optString("nationalId").isNotEmpty()) return false
        return true
    }
    val selected = remember(persons, mode, gender, age, ageMin, ageMax, flags.toList(), family) {
        val base = if (family != "all") persons.filter { famKey(it) == family } else persons
        if (mode == "individual") base.filter { match(it) } else base
    }
    val count = if (mode != "individual") selected.map { famKey(it) }.toSet().size else selected.size

    val job by dev.saged.grcs.data.ExportJobs.state.collectAsState()
    LaunchedEffect(job?.result) { job?.result?.let { r -> res = r; dev.saged.grcs.data.ExportJobs.clear(); reload() } }

    fun doExport(kind: String) {
        if (busy || job != null) return
        busy = true
        scope.launch {
            val cn = if (camp == "*") "كل المخيمات" else camps.firstOrNull { it.first == camp }?.second ?: camp
            val started = dev.saged.grcs.data.ExportJobs.start(ctx, "تصدير $cn") { prog ->
                prog(5, "جارٍ تجهيز البيانات")
                data.export.onProgress = { prog(it, "جارٍ بناء الملف") }
                val ex = data.export
                val out = if (mode == "wide") ex.runWide(kind, camp.takeIf { it != "*" }.orEmpty(), cn, selected)
                else if (mode == "heads") { val w = ex.headsOnly(selected); ex.runRows(kind, "$cn-أرباب-الأسر", cn, w.rows, w.headers, w.bands) }
                else if (mode == "family") ex.runRows(kind, "$cn-أسر", cn, ex.familyRows(selected), ex.familyHeaders)
                else {
                    val cols = ex.columns.filter { it.k in listOf("name", "nid", "dob", "age", "gender", "rel", "phone", "phone2", "addr", "marital", "shelter", "preg", "bf", "chronic", "dis") }
                    ex.runRows(kind, "$cn-أفراد", cn, selected.map { m -> cols.map { it.get(m) } }, cols.map { it.label })
                }
                prog(100, "اكتمل"); out
            }
            if (!started) res = null
            busy = false
        }
    }
    fun share(f: dev.saged.grcs.data.ExFile) {
        val uri = dev.saged.grcs.data.ExportFiles.uriOf(ctx, f) ?: return
        ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType(f.mime).putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "مشاركة"))
    }
    fun open(f: dev.saged.grcs.data.ExFile) {
        val uri = dev.saged.grcs.data.ExportFiles.uriOf(ctx, f) ?: return
        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, f.mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    Column(Modifier.fillMaxSize()) {
        AppHeader("تصدير تقرير مخصص", "", conn = null, mark = dev.saged.grcs.ui.icons.Fa.FileExport, endBack = onBack.takeIf { auth.user.role == "admin" }, search = true)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
            FilterLabel("طريقة العرض", Fa.TableList)
            androidx.compose.foundation.layout.FlowRow(Modifier.padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                QChip("حسب الأسرة (صف واحد لكل أسرة)", mode == "family") { mode = "family" } 
                QChip("حسب الفرد (تصفية مفصّلة)", mode == "individual") { mode = "individual" } 
                QChip("كشف الأسر الكامل (صف لكل أسرة بكل بياناتها)", mode == "wide") { mode = "wide" } 
                QChip("أرباب الأسر فقط (بدون أطفال)", mode == "heads") { mode = "heads" } 
            }
            if (mode == "individual") {
                FilterLabel("الجنس", Fa.VenusMars)
                dev.saged.grcs.ui.components.QSelect(gender, listOf("all" to "الكل", "male" to "ذكور", "female" to "إناث"), Modifier.padding(bottom = 14.dp)) { gender = it }
                FilterLabel("الفئة العمرية", Fa.CakeCandles)
                dev.saged.grcs.ui.components.QSelect(age, listOf("all" to "الكل", "infant" to "أقل من سنة", "preschool" to "1-5 سنوات", "school" to "6-18 سنة", "youth" to "شباب 18-30", "midAdult" to "بالغون 30-60", "elderly" to "كبار السن +60", "custom" to "نطاق مخصص"), Modifier.padding(bottom = if (age == "custom") 8.dp else 14.dp)) { age = it }
                if (age == "custom") Row(Modifier.padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QField("", ageMin, { ageMin = it.filter { c -> c.isDigit() } }, Modifier.weight(1f), KeyboardType.Number, placeholder = "من")
                    QField("", ageMax, { ageMax = it.filter { c -> c.isDigit() } }, Modifier.weight(1f), KeyboardType.Number, placeholder = "إلى")
                }
                Column(Modifier.padding(bottom = 14.dp)) { listOf("pregnant" to "الحوامل فقط", "chronic" to "المرضى المزمنون فقط", "disability" to "ذوو الإعاقة فقط", "widowed" to "الأرامل فقط", "divorced" to "المطلّقات/ين فقط", "nophone" to "بدون هاتف", "noid" to "بدون رقم هوية").forEach { (k, l) -> dev.saged.grcs.ui.components.CheckRow(l, k in flags) { if (it) flags.add(k) else flags.remove(k) } } }
            }
            FilterLabel("أسرة محددة", Fa.House)
            dev.saged.grcs.ui.components.QSelect(family, listOf("all" to "كل الأسر") + heads.take(300).map { famKey(it) to it.optString("fullName") }) { family = it }
            Row(Modifier.padding(vertical = 14.dp).fillMaxWidth().background(p.navy, RoundedCornerShape(12.dp)).padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Text("سيتم تصدير ", color = androidx.compose.ui.graphics.Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(if (mode == "family" || mode == "wide" || mode == "heads") "$count أسرة" else "$count", color = Fixed.tealGlow, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(" سجل", color = androidx.compose.ui.graphics.Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Btn("Excel", { doExport("xlsx") }, Modifier.weight(1f), BtnKind.Primary, Fa.FileExcel, enabled = !busy)
                Btn("CSV", { doExport("csv") }, Modifier.weight(1f), BtnKind.Outline, Fa.FileCsv, enabled = !busy)
            }
            if (mode != "wide") Btn("طباعة", { doExport("pdf") }, Modifier.fillMaxWidth().padding(top = 8.dp), BtnKind.Navy, Fa.Print, enabled = !busy)
            job?.let { j ->
                Column(Modifier.padding(top = 12.dp).fillMaxWidth().background(p.surface, RoundedCornerShape(14.dp)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("قيد التحميل — ${j.pct}%", color = p.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    dev.saged.grcs.ui.components.Bar(j.pct / 100f, p.pri)
                    Text("${j.label}. يمكنك مغادرة الشاشة أو التطبيق وسيُحفظ الملف بمجلد التطبيق وتصلك إشعار عند الاكتمال.", color = p.mute, fontSize = 12.sp)
                    Text("إلغاء", Modifier.heightIn(min = 44.dp).clickable { dev.saged.grcs.data.ExportJobs.cancel() }.padding(vertical = 12.dp), color = p.danger, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
            res?.let { if (!it.ok) Text("تعذّر الحفظ — تحقق من إذن التخزين", color = p.danger, fontSize = 13.sp) }
            SectionTitle("ملفاتي المحفوظة على الجهاز")
            if (files.isEmpty()) Text("لا توجد ملفات محفوظة على هذا الجهاز بعد", color = p.mute, fontSize = 13.sp)
            files.forEach { f ->
                Column(Modifier.padding(bottom = 10.dp).fillMaxWidth().background(p.surface, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(f.kind, color = p.onPri, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.background(p.pri, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 2.dp))
                        Text(f.name, color = p.ink, fontSize = 13.sp, modifier = Modifier.weight(1f), maxLines = 2)
                    }
                    Text(java.text.SimpleDateFormat("yyyy/MM/dd HH:mm", java.util.Locale.US).format(java.util.Date(f.modified)) + " · " + (if (f.size >= 1_048_576) "%.1f MB".format(f.size / 1_048_576.0) else "${maxOf(1, f.size / 1024)} KB"), color = p.mute, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("فتح" to { open(f) }, "مشاركة" to { share(f) }, "حذف" to { toDelete = f }).forEach { (t, a) ->
                            Text(t, Modifier.heightIn(min = 44.dp).clickable { a() }.padding(horizontal = 12.dp, vertical = 12.dp), color = if (t == "حذف") p.danger else p.pri, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            toDelete?.let { f -> dev.saged.grcs.ui.components.ConfirmSheet("سيُحذف الملف «${f.name}» من الجهاز نهائياً.", title = "حذف الملف", okText = "حذف", onCancel = { toDelete = null }, onOk = { toDelete = null; scope.launch { withContext(Dispatchers.IO) { dev.saged.grcs.data.ExportFiles.delete(ctx, f) }; reload() } }) }
        }
    }
}
