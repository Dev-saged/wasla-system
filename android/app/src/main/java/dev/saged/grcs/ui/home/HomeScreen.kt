package dev.saged.grcs.ui.home

import dev.saged.grcs.data.ArText
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.saged.grcs.auth.AuthState
import dev.saged.grcs.config.BrandConfig
import dev.saged.grcs.config.BrandConfig.Fixed
import dev.saged.grcs.data.CampStats
import dev.saged.grcs.data.CampSummary
import dev.saged.grcs.data.DataRepo
import dev.saged.grcs.data.Quality
import dev.saged.grcs.data.Vuln
import dev.saged.grcs.ui.components.AppHeader
import dev.saged.grcs.ui.components.Bar
import dev.saged.grcs.ui.components.Conn
import dev.saged.grcs.ui.components.ConnState
import dev.saged.grcs.ui.components.EmptyState
import dev.saged.grcs.ui.components.HeaderBtn
import dev.saged.grcs.data.PFilter
import dev.saged.grcs.ui.components.KpiCard
import dev.saged.grcs.ui.components.QCard
import dev.saged.grcs.ui.components.Ring
import dev.saged.grcs.ui.components.SectionTitle
import dev.saged.grcs.ui.components.fa
import dev.saged.grcs.ui.icons.Fa
import dev.saged.grcs.ui.icons.QIcons
import dev.saged.grcs.ui.theme.LocalPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val roleLabel = mapOf("admin" to "مسؤول عام", "delegate" to "مندوب المخيم", "dataentry" to "مدخل بيانات", "beneficiary" to "مستفيد")

private class Insight(
    val tiers: Map<String, Int>, val quality: Map<String, Int>, val counts: Map<String, Int> = emptyMap(),
    val criticalCamps: Int = 0, val critical: Map<String, Int> = emptyMap(), val pyramid: List<Pair<Int, Int>> = emptyList(),
    val qpct: Int = 100, val qcounts: Map<String, Int> = emptyMap(), val sim: Int = 0, val mine: Int = 0, val today: Int = 0,
)

private val countKeys = listOf("orphan", "child", "preschool", "school", "youth", "midAdult")

private var insMemo: Pair<String, Insight>? = null

/** المؤشرات تُحسب مرة لكل تغيّر في بيانات المخيمات؛ [net]=false يعني من الجهاز فقط بلا انتظار شبكة. */
private fun insight(data: DataRepo, token: String, camps: List<CampSummary>, uid: String = "", net: Boolean = true): Insight {
    if (net) runCatching { Vuln.load(token) }
    val key = camps.joinToString("|") { it.id + ":" + data.version(it.id) } + "#" + uid + "#" + Vuln.weights.hashCode() + Vuln.cuts.hashCode()
    insMemo?.takeIf { it.first == key }?.let { return it.second }
    return insightOf(data, camps, uid).also { insMemo = key to it }
}

private fun insightOf(data: DataRepo, camps: List<CampSummary>, uid: String): Insight {
    val tiers = HashMap<String, Int>()
    val q = HashMap<String, Int>()
    val counts = HashMap<String, Int>(); val critical = HashMap<String, Int>(); var critCamps = 0
    val pyr = Array(17) { IntArray(2) }
    var qp = 100; var qc: Map<String, Int> = emptyMap(); var sim = 0; var mine = 0; var today = 0
    val day0 = java.util.Calendar.getInstance().apply { set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0) }.timeInMillis
    camps.forEach { c ->
        val ps = data.people.readOnly(c.id)
        if (ps.isEmpty()) return@forEach
        runCatching { Vuln.families(ps).forEach { f -> tiers[f.result.tier] = (tiers[f.result.tier] ?: 0) + 1 } }
        runCatching { q[c.id] = Quality.report(ps).first }
        if (camps.size == 1) {
            runCatching { Quality.counts(ps).let { qp = it.first; qc = it.second } }
            runCatching { sim = data.similar(c.id).size }
            ps.filter { it.optString("createdBy") == uid }.let { m -> mine = m.size; today = m.count { it.optLong("createdAt") >= day0 } }
        }
        dev.saged.grcs.data.Derive.counts(ps).let { dc -> countKeys.forEach { k -> counts[k] = (counts[k] ?: 0) + (dc[k] ?: 0) } }
        val st = c.stats
        critical[c.id] = st.infant + st.pregnant + st.chronic
        if (st.infant >= 50 || st.pregnant >= 30 || st.chronic >= 100) critCamps++
        ps.forEach { m -> dev.saged.grcs.data.Stats.ageOf(m)?.let { a -> val b = (a / 5).coerceAtMost(16); pyr[b][if (m.optString("gender") == "female") 1 else 0]++ } }
    }
    return Insight(tiers, q, counts, critCamps, critical, pyr.map { it[0] to it[1] }, qp, qc, sim, mine, today)
}

/** الرئيسية بتصميم الويب: ترويسة كحلية، بطاقات إحصاء بحافة ملوّنة، مؤشر الهشاشة، جودة البيانات لكل مخيم. */
@Composable
fun HomeScreen(auth0: AuthState, data: DataRepo, onLogout: () -> Unit, onKpi: (String) -> Unit = {}, onCamps: () -> Unit = {}, onCamp: (String) -> Unit = { onCamps() }, onlyCamp: String? = null, onBack: (() -> Unit)? = null, onPeople: () -> Unit = {}) {
    val p = LocalPalette.current
    var auth by remember { mutableStateOf(auth0) }
    var camps by remember { mutableStateOf(data.cached(auth0).let { l -> if (onlyCamp != null) l.filter { it.id == onlyCamp } else l }) }
    var sub by remember { mutableStateOf("") }
    LaunchedEffect(dev.saged.grcs.ui.shell.ShellState.homeRoute) { if (onlyCamp == null) dev.saged.grcs.ui.shell.ShellState.homeRoute?.let { sub = it; dev.saged.grcs.ui.shell.ShellState.homeRoute = null } }
    var info by remember { mutableStateOf<dev.saged.grcs.data.CampInfo?>(null) }
    val infoCamp = onlyCamp ?: if (auth0.user.role != "admin") camps.firstOrNull()?.id else null
    androidx.compose.runtime.LaunchedEffect(infoCamp, camps.size) { if (infoCamp != null) info = withContext(Dispatchers.IO) { runCatching { data.campInfo(auth0, infoCamp) }.getOrNull() } }
    var ins by remember { mutableStateOf<Insight?>(null) }
    var busy by remember { mutableStateOf(true) }
    var pulled by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    var pend by remember { mutableIntStateOf(0) }
    LaunchedEffect(busy) { if (!busy) pend = withContext(Dispatchers.IO) { runCatching { data.pendingTotal(auth) }.getOrDefault(0) } }
    val ctx = androidx.compose.ui.platform.LocalContext.current

    // مزامنة حيّة: ما دام التطبيق ظاهراً نسأل الخادم كل 45 ث (قراءة واحدة) وتبدأ المزامنة فور تغيّر مخيمنا
    LaunchedEffect(Unit) {
        var prev = false; var last = 0L
        while (true) {
            val on = dev.saged.grcs.Fg.on
            val now = System.currentTimeMillis()
            if (on && !busy && auth.offline && now - last >= 15_000L && online(ctx)) { last = now; tick++ }
            else if (on && !busy && !auth.offline && (!prev || now - last >= 45_000L)) {
                last = now
                if (withContext(Dispatchers.IO) { runCatching { data.pulseDirty(auth) }.getOrDefault(false) }) tick++
            }
            prev = on
            delay(3_000)
        }
    }

    LaunchedEffect(tick) {
        busy = true; error = null; ConnState.state = Conn.Sync
        withContext(Dispatchers.IO) { runCatching { insight(data, auth.idToken, camps, auth.user.id, net = false) } }.getOrNull()?.let { ins = it }
        try {
            val (st, list) = withContext(Dispatchers.IO) { data.sync(auth) { pulled = it } }
            auth = st; camps = if (onlyCamp != null) list.filter { it.id == onlyCamp } else list
            withContext(Dispatchers.IO) { list.forEach { data.autoBackup(it.id, it.name) } }
            withContext(Dispatchers.IO) { runCatching { insight(data, st.idToken, camps, auth.user.id) } }.getOrNull()?.let { ins = it }
            if (st.offline) { error = "أنت غير متصل — البيانات تعمل محلياً وستُزامَن عند توفر الإنترنت"; ConnState.state = Conn.Off } else { ConnState.state = Conn.On; ConnState.lastSync = System.currentTimeMillis() }
        } catch (e: Exception) {
            error = "أنت غير متصل — البيانات تعمل محلياً وستُزامَن عند توفر الإنترنت"; ConnState.state = Conn.Off
        } finally {
            busy = false
        }
    }

    when (sub) {
        "import" -> { dev.saged.grcs.ui.more.ImportPage(auth, data) { sub = "" }; return }
        "export" -> { dev.saged.grcs.ui.more.ExportPage(auth, data) { sub = "" }; return }
        "caminfo" -> { dev.saged.grcs.ui.more.CampInfoPage(auth, data) { sub = "" }; return }
        "msg" -> { dev.saged.grcs.ui.messages.MessagesScreen(auth, data, onlyCamp, { sub = "" }); return }
        "benmsg" -> { dev.saged.grcs.ui.messages.MessagesScreen(auth, data, "bl:$onlyCamp", { sub = "" }); return }
        "rapid" -> { dev.saged.grcs.ui.more.RapidPage(auth, data) { sub = "" }; return }
        "quality" -> { dev.saged.grcs.ui.more.QualityPage(auth, data) { sub = "" }; return }
        "aid" -> { dev.saged.grcs.ui.more.AidScreen(auth, data) { sub = "" }; return }
        "similar" -> { dev.saged.grcs.ui.more.SimilarPage(auth, data) { sub = "" }; return }
    }
    val t = camps.fold(CampStats.ZERO) { a, c -> a + c.stats }
    Column(Modifier.fillMaxSize()) {
        AppHeader(if (onlyCamp != null || auth.user.role != "admin") camps.firstOrNull()?.name ?: BrandConfig.NAME else "كل المخيمات", "${roleLabel[auth.user.role] ?: auth.user.role}: ${auth.user.fullName}" + if (auth.user.role == "admin" && onlyCamp != null) " — عرض مخيم" else "", endBack = onBack, search = true)
        @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
        androidx.compose.material3.pulltorefresh.PullToRefreshBox(busy && tick > 0, { if (!busy) tick++ }, Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 640.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                if (!busy && error != null) dev.saged.grcs.ui.components.OfflineBanner(error.orEmpty())
                else if (!busy && pend > 0) dev.saged.grcs.ui.components.OfflineBanner("${dev.saged.grcs.data.ArText.edits(pend)} بانتظار الرفع — اسحب للتحديث لمزامنتها الآن")
                if (onlyCamp != null) info?.let { i ->
                    val dlScope = androidx.compose.runtime.rememberCoroutineScope()
                    QCard {
                        Text("معلومات المخيم", color = p.head, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Spacer(Modifier.height(6.dp))
                        listOf("المنطقة/الحي" to i.region, "مسؤول المخيم" to listOf(i.supervisor, i.supervisorPhone).filter { it.isNotEmpty() }.joinToString(" — "),
                            "نائب المسؤول" to listOf(i.deputy, i.deputyPhone).filter { it.isNotEmpty() }.joinToString(" — "),
                            "مدخل البيانات" to listOf(i.dataEntry, i.dataEntryPhone).filter { it.isNotEmpty() }.joinToString(" — "),
                            "عدد الأسر المسجَّلة" to fa(camps.firstOrNull()?.stats?.families ?: 0)).forEach { (k, v) ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(k, color = p.mute, fontSize = 14.sp); Text(v.ifEmpty { "—" }, color = p.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        dev.saged.grcs.ui.components.Btn("الأفراد", onPeople, Modifier.weight(1f), dev.saged.grcs.ui.components.BtnKind.Outline, dev.saged.grcs.ui.icons.Fa.Users, small = true)
                        dev.saged.grcs.ui.components.Btn("استيراد", { sub = "import" }, Modifier.weight(1f), dev.saged.grcs.ui.components.BtnKind.Outline, dev.saged.grcs.ui.icons.Fa.FileArrowUp, small = true)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        dev.saged.grcs.ui.components.Btn("تحميل كشف", { dlScope.launch { val c = camps.firstOrNull(); if (c != null) { val r = withContext(Dispatchers.IO) { data.export.run("xlsx", c.id, c.name, data.people.persons(c.id), false) }; error = if (r.ok) "تم حفظ ${ArText.records(r.count)}: ${r.name}" else "تعذّر الحفظ — تحقق من إذن التخزين" } } }, Modifier.weight(1f), dev.saged.grcs.ui.components.BtnKind.Outline, dev.saged.grcs.ui.icons.Fa.FileExcel, small = true)
                        dev.saged.grcs.ui.components.Btn("معلومات المخيم", { sub = "caminfo" }, Modifier.weight(1f), dev.saged.grcs.ui.components.BtnKind.Outline, dev.saged.grcs.ui.icons.Fa.Pen, small = true)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        dev.saged.grcs.ui.components.Btn("مراسلة المندوب", { sub = "msg" }, Modifier.weight(1f), dev.saged.grcs.ui.components.BtnKind.Outline, dev.saged.grcs.ui.icons.Fa.Comment, small = true)
                        dev.saged.grcs.ui.components.Btn("رسائل المستفيدين", { sub = "benmsg" }, Modifier.weight(1f), dev.saged.grcs.ui.components.BtnKind.Outline, dev.saged.grcs.ui.icons.Fa.Users, small = true)
                    }
                    Spacer(Modifier.height(12.dp))
                }
                if (auth.user.role == "dataentry") {
                    dev.saged.grcs.ui.home.DataEntryBody(ins?.mine ?: 0, ins?.today ?: 0) { sub = "rapid" }
                } else if (busy && t.total == 0) {
                    HomeSkeleton()
                } else if (camps.isEmpty() || t.total == 0) {
                    EmptyState(QIcons.Camp, "لا بيانات بعد", "ستظهر الأرقام فور اكتمال أول مزامنة")
                } else {
                    val c = ins?.counts.orEmpty()
                    val lastUpd = info?.lastUpdated?.takeIf { it > 0 }?.let { "آخر تحديث للمخيم " + java.text.SimpleDateFormat("yyyy/MM/dd HH:mm", java.util.Locale.US).format(java.util.Date(it)) }
                    val admin = auth.user.role == "admin" && onlyCamp == null
                    val pctAll = ins?.let { i ->
                        if (!admin) i.qpct else camps.filter { i.quality.containsKey(it.id) }.let { l -> val w = l.sumOf { it.stats.total }; if (w == 0) null else Math.round(l.sumOf { (i.quality[it.id] ?: 0) * it.stats.total }.toFloat() / w) }
                    }
                    HomeHero(t.total, pctAll,
                        listOfNotNull(HeroStat(fa(t.families), "أسرة", Fa.HouseChimney) { onKpi("head") }, if (admin) HeroStat(fa(camps.size), "مخيم", Fa.Tents, onCamps) else null),
                        lastUpd, { onKpi("all") }) { sub = "quality" }
                    val care = listOf(
                        K("رضّع أقل من سنة", t.infant, p.danger, Fa.Baby, "infant"), K("أيتام", c["orphan"] ?: 0, p.warn, Fa.ChildReaching, "orphan"),
                        K("حوامل", t.pregnant, p.pregnant, Fa.BabyCarriage, "pregnant"), K("كبار السن +60", t.elderly, p.purple, Fa.PersonCane, "elderly"),
                        K("أمراض مزمنة", t.chronic, p.warn, Fa.NotesMedical, "chronic"), K("ذوو إعاقة", t.disability, p.blue, Fa.Wheelchair, "disability"),
                    )
                    val gaps = listOfNotNull(
                        if (admin) K("مخيمات بحالات حرجة", ins?.criticalCamps ?: 0, p.danger, Fa.TriangleExclamation, "criticalCamps") else null,
                        K("بلا رقم هوية", t.noId, p.danger, Fa.IdCardClip, "noid"), K("أسر بلا هاتف", t.familiesNoPhone, p.gray, Fa.PhoneSlash, "nophone"),
                    )
                    val ages = listOfNotNull(
                        if (admin) null else K("أطفال 1-18", c["child"] ?: 0, p.warn, Fa.Child, "child"),
                        K("أطفال 1-5 سنوات", c["preschool"] ?: 0, p.danger, Fa.ChildReaching, "preschool"), K("سن مدرسي 6-18", c["school"] ?: 0, p.warn, Fa.School, "school"),
                        K("شباب 18-30", c["youth"] ?: 0, p.pri, Fa.User, "youth"), K("بالغون 30-60", c["midAdult"] ?: 0, p.navy, Fa.UserTie, "midAdult"),
                    )
                    val social = listOfNotNull(
                        if (admin) null else K("الذكور", t.male, p.blue, Fa.Mars, "male", pct(t.male, t.total)), if (admin) null else K("الإناث", t.female, Fixed.female, Fa.Venus, "female", pct(t.female, t.total)),
                        K("أرامل", t.widowed, p.gray, Fa.Ring, "widowed"), K("مطلّقات/ين", t.divorced, p.gray, Fa.HeartCrack, "divorced"),
                    )
                    listOf("الأولى بالرعاية" to care, "نواقص وتنبيهات" to gaps, "الأعمار" to ages, (if (admin) "الحالة الاجتماعية" else "الجنس والحالة الاجتماعية") to social).forEach { (title, items) ->
                        SectionTitle(title)
                        Grid(items, t.total) { k -> if (k == "camps" || k == "criticalCamps") onCamps() else onKpi(k) }
                    }
                    if (admin) {
                        ins?.let { if (it.tiers.isNotEmpty()) Risk(it.tiers, true) { k -> onKpi("tier:$k") } }
                        if (camps.size > 1 || ins?.quality?.isNotEmpty() == true) ins?.let { Quality(camps, it.quality, onCamp) }
                        if (camps.size > 1) ins?.let { HomeCharts(camps, it.critical) }
                    } else ins?.let { CampSections(it.tiers, it.qpct, it.qcounts, it.sim, t.male, t.female, t.infant, t.child, t.elderly, t.total, onKpi) { k -> sub = k } }
                    ins?.let { if (it.pyramid.any { b -> b.first + b.second > 0 }) Pyramid(it.pyramid, if (auth.user.role == "admin") "الهرم السكاني — كل المخيمات" else "الهرم السكاني") }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

private class K(val label: String, val value: Int, val color: Color, val icon: ImageVector, val key: String, val sub: String? = null, val text: String? = null)

private val ringKeys = setOf("male", "female", "infant", "orphan", "child", "elderly", "pregnant", "chronic", "disability", "preschool", "school", "youth", "midAdult", "widowed", "divorced", "nophone", "noid")

private fun pct(a: Int, b: Int) = if (b == 0) "0%" else "${fa(Math.round(a * 100f / b))}%"

@Composable
private fun Grid(items: List<K>, total: Int, onKpi: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.chunked(2).forEachIndexed { ri, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEachIndexed { ci, it -> KpiCard(it.label, it.value, it.color, it.icon, Modifier.weight(1f), sub = it.sub, index = ri * 2 + ci, onClick = if (it.key == "none") null else ({ onKpi(it.key) }), text = it.text, ring = if (total > 0 && it.key in ringKeys) it.value.toFloat() / total else null) }
            }
        }
    }
}

@Composable
private fun Risk(tiers: Map<String, Int>, admin: Boolean, onTier: (String) -> Unit = {}) {
    val p = LocalPalette.current
    val order = listOf("critical" to p.acc, "high" to p.tierHigh, "medium" to p.tierMedium, "stable" to p.tierStable)
    val total = order.sumOf { tiers[it.first] ?: 0 }.coerceAtLeast(1)
    SectionTitle(if (admin) "مؤشر الهشاشة — كل المخيمات" else "مؤشر الهشاشة")
    QCard {
        Row(Modifier.fillMaxWidth().height(12.dp).clip(CircleShape)) {
            order.forEach { (k, c) ->
                val n = tiers[k] ?: 0
                if (n > 0) Box(Modifier.weight(n.toFloat()).fillMaxSize().background(c))
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Vuln.tiers.forEach { (k, label) ->
                val c = order.first { it.first == k }.second
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f).heightIn(min = 44.dp).clickable { onTier(k) }) {
                    Text(fa(tiers[k] ?: 0), color = p.ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.height(8.dp).widthIn(min = 8.dp, max = 8.dp).background(c, CircleShape))
                        Text(label, color = p.mute, fontSize = 11.5.sp)
                    }
                }
            }
        }
        Text("إجمالي ${fa(total)} أسرة مُقيَّمة", color = p.mute, fontSize = 11.sp, modifier = Modifier.padding(top = 10.dp))
    }
}

@Composable
private fun Quality(camps: List<CampSummary>, q: Map<String, Int>, onOpen: (String) -> Unit = {}) {
    val p = LocalPalette.current
    SectionTitle("جودة البيانات حسب المخيم")
    QCard {
        camps.filter { q.containsKey(it.id) }.sortedBy { q[it.id] ?: 0 }.forEachIndexed { i, c ->
            val s = q[c.id] ?: 0
            val col = if (s >= 80) p.success else if (s >= 60) p.warn else p.danger
            if (i > 0) Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable { onOpen(c.id) }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(c.name, color = p.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text("$s%", color = col, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
            }
            Spacer(Modifier.height(6.dp))
            Bar(s / 100f, col)
        }
    }
}

/** يوجد اتصال شبكة فعلي: يعيد المزامنة تلقائياً عند عودة الإنترنت بعد عمل دون اتصال. */
private fun online(ctx: android.content.Context) = runCatching {
    val cm = ctx.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
    cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
}.getOrDefault(false)
