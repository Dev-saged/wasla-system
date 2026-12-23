package dev.saged.grcs.data

import android.content.Context
import dev.saged.grcs.auth.AuthRepo
import dev.saged.grcs.auth.AuthState
import org.json.JSONObject

class CampSummary(val id: String, val name: String, val stats: CampStats)

/** مزامنة قراءة فقط: يسحب التغييرات الجديدة (u >= آخر مزامنة − 60ث) ثم يحسب المؤشرات محلياً. */
class DataRepo(ctx: Context, private val auth: AuthRepo) {
    private val appCtx = ctx.applicationContext
    private val cache = FamCache(ctx)
    val people = People(cache)
    private val writer = FamWriter(cache)
    private val accounts = Accounts(cache)
    val backups = Backups(ctx)
    val export = Export(ctx)
    fun savedQueries() = Query.loadSaved(cache)
    fun saveQueries(l: List<Saved>) = Query.saveAll(cache, l)
    fun similar(camp: String) = Similar.find(people.readOnly(camp), Similar.ignored(cache))
    /** يتغيّر مع أي كتابة على المخيم: مفتاح لحفظ النتائج المحسوبة. */
    fun version(camp: String) = cache.version(camp)
    fun ignoreSimilar(a: JSONObject, b: JSONObject) = Similar.ignore(cache, a, b)
    val trash by lazy { Trash(this) }
    val transfer by lazy { Transfer(this) }
    private var secV = 2L

    init { Clock.init(ctx); Usage.init(ctx); Messages.Outbox.init(ctx); Messages.Seen.init(ctx); GenderInfer.init(ctx); NatRef.dir = java.io.File(ctx.filesDir, "natrefs"); ImportBatch.dir = java.io.File(ctx.filesDir, "import_batches") }

    private fun campsOf(st: AuthState, token: String): List<Pair<String, String>> = when (st.user.role) {
        "admin" -> Fs.listCamps(token)
        "delegate", "dataentry" -> listOf(st.user.campId to st.user.campId)
        else -> emptyList()
    }

    /** المخيمات المتاحة للمستخدم من النسخة المحلية (المعرّف، الاسم). */
    /** المخيم الذي يتصفحه المسؤول حالياً (adminViewingCampId في الويب)؛ null = كل المخيمات. */
    @Volatile var scope: String? = null

    /** مخيمات السياق الحالي: مخيم واحد إن كان المسؤول داخل مخيم، وإلا كل ما يتاح للحساب. */
    fun ctxCamps(st: AuthState): List<Pair<String, String>> = campList(st).let { l -> scope?.let { c -> l.filter { it.first == c }.ifEmpty { l } } ?: l }

    fun campList(st: AuthState): List<Pair<String, String>> {
        val names = cache.meta("camps")?.let { runCatching { org.json.JSONObject(it) }.getOrNull() }
        val fromCache = names?.keys()?.asSequence()?.map { it to names.optString(it).ifBlank { it } }?.toList().orEmpty()
        return if (st.user.role == "admin") fromCache else listOf(st.user.campId to (names?.optString(st.user.campId)?.ifBlank { null } ?: st.user.campId))
    }

    /** الملخصات المخزنة دون شبكة. */
    fun cached(st: AuthState): List<CampSummary> {
        return campList(st).filter { it.first.isNotEmpty() }.map { (id, name) -> summary(id, name) }
    }

    /** مزامنة واحدة في كل لحظة على مستوى العملية (الواجهة + العامل الخلفي). */
    fun sync(st0: AuthState, onProgress: (Int) -> Unit = {}): Pair<AuthState, List<CampSummary>> = synchronized(syncLock) { syncLocked(st0, onProgress) }.also { r -> if (!r.first.offline) runCatching { Messages().flush(r.first) } }

    private fun syncLocked(st0: AuthState, onProgress: (Int) -> Unit): Pair<AuthState, List<CampSummary>> {
        var st = st0
        if (st.offline || st.expiresAt - System.currentTimeMillis() < 120_000) st = auth.restore() ?: st
        if (st.offline) return st to cached(st)
        fun <T> withToken(f: (String) -> T): T = try { f(st.idToken) } catch (e: FsException) {
            if (e.status != 401) throw e
            st = auth.restore() ?: throw e
            f(st.idToken)
        }
        if (st.user.role == "beneficiary") return benSync(st)
        runCatching { withToken { Fs.get("config/app", it) } }.getOrNull()?.let { secV = Fs.intField(it, "secV") }
        val pf = pulseFields(st)
        val sig0 = pf?.let { sigOf(st, it) }
        for (c in cache.campsWithPending()) runCatching { withToken { t -> writer.push(c, t, st.user.id) } }
        val camps = withToken { campsOf(st, it) }
        cache.setMeta("camps", org.json.JSONObject().apply { camps.forEach { put(it.first, it.second) } }.toString())
        if (st.user.role == "admin" && System.currentTimeMillis() - (cache.meta("accts_at")?.toLongOrNull() ?: 0L) > 600_000L) runCatching {
            val s = st
            storeStaff(Staff.list(s)); storeBens(Staff.allBeneficiaries(s, camps)); cache.setMeta("accts_at", System.currentTimeMillis().toString())
        }
        var n = 0
        val now = System.currentTimeMillis()
        for ((id, _) in camps) {
            val key = "since_$id"
            val since = cache.meta(key)
            // نبض المخيم لم يتغيّر منذ آخر سحب: لا جديد فيه (سحب كامل احتياطي كل 10 د كما يفعل الويب كل ساعة)
            val pc = campPulse(pf, id)
            if (since != null && pc != null && pc == cache.meta("pc_$id") && now - (cache.meta("pull_at_$id")?.toLongOrNull() ?: 0L) < 600_000L) continue
            var after: FamDoc? = null
            while (true) {
                val page = withToken { Fs.famPage(id, since, after, it) }
                if (page.isEmpty()) break
                cache.put(id, page); n += page.size; onProgress(n)
                page.last().u.takeIf { it.isNotEmpty() }?.let { cache.setMeta(key, it) }
                if (page.size < 300) break
                after = page.last()
            }
            val main = withToken { runCatching { Fs.get("camps/$id/data/main", it) }.getOrNull() }
            cache.setMeta("cleared_$id", Fs.intField(main, "clearedAt").toString())
            pc?.let { cache.setMeta("pc_$id", it) }; cache.setMeta("pull_at_$id", now.toString())
        }
        sig0?.let { cache.setMeta("pulse_sig", it) }
        // حسابات المستفيدين والفهرس الوطني بعد السحب وبمهلة 25 ث: الاستيراد الكبير يكتمل على دفعات ولا يؤخر البيانات
        val until = System.currentTimeMillis() + 25_000
        for ((cid, cname) in camps) runCatching { withToken { t -> accounts.run(cid, cname, t, secV, until) } }
        return st to camps.map { summary(it.first, it.second) }
    }

    /** توقيع عدّادات sync/pulse الخاصة بهذا الحساب: يتغيّر متى دفع أي جهاز تعديلاً على مخيمه. */
    private fun pulseSig(st: AuthState): String? = pulseFields(st)?.let { sigOf(st, it) }

    private fun pulseFields(st: AuthState): JSONObject? = runCatching { Fs.get("sync/pulse", st.idToken) }.getOrNull()

    /** عدّاد بيانات المخيم في مستند النبض (c.<مخيم>). */
    private fun campPulse(f: JSONObject?, camp: String): String? =
        f?.optJSONObject("c")?.optJSONObject("mapValue")?.optJSONObject("fields")?.optJSONObject(camp)?.optString("integerValue")?.takeIf { it.isNotEmpty() }

    private fun sigOf(st: AuthState, f: JSONObject): String {
        val admin = st.user.role == "admin"
        val parts = ArrayList<String>()
        for (scope in listOf("c", "u", "g")) {
            val node = f.optJSONObject(scope) ?: continue
            node.optString("integerValue").takeIf { it.isNotEmpty() }?.let { parts += "$scope=$it" }
            val m = node.optJSONObject("mapValue")?.optJSONObject("fields") ?: continue
            for (k in m.keys()) if (admin || k == st.user.campId) parts += "$scope.$k=${m.getJSONObject(k).optString("integerValue")}"
        }
        return parts.sorted().joinToString("|")
    }

    /** استطلاع خفيف (قراءة مستند واحد): هل جدّ شيء على الخادم منذ آخر مزامنة ناجحة؟ */
    /** عدد التعديلات والحذوفات التي لم تُرفع بعد لكل مخيمات هذا الحساب. */
    fun pendingTotal(st: AuthState): Int = campList(st).sumOf { people.pendingCount(it.first) }

    fun pulseDirty(st: AuthState): Boolean = !st.offline && pulseSig(st)?.let { it != cache.meta("pulse_sig") } == true

    /** المستفيد لا يستعلم المجموعة: يقرأ مستندات أسرته المختومة بالرمز فقط. */
    private fun benSync(st: AuthState): Pair<AuthState, List<CampSummary>> {
        val camp = st.user.campId
        val sig0 = pulseSig(st)
        val fams = auth.claims(st.idToken)?.optJSONArray("fams")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty().filter { it.isNotEmpty() }
        runCatching { writer.push(camp, st.idToken, st.user.id) }
        val docs = Fs.famBatchGet(camp, fams, st.idToken).values.toList()
        cache.put(camp, docs)
        cache.setMeta("camps", org.json.JSONObject().put(camp, camp).toString())
        sig0?.let { cache.setMeta("pulse_sig", it) }
        return st to listOf(summary(camp, camp))
    }

    private val sumMemo = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, CampSummary>>()
    private fun summary(id: String, name: String): CampSummary {
        val v = cache.version(id)
        sumMemo[id]?.takeIf { it.first == v && it.second.name == name }?.let { return it.second }
        return CampSummary(id, name, Stats.compute(people.readOnly(id))).also { sumMemo[id] = v to it }
    }

    /** تسخين: يحلّل بيانات المخيمات المخزّنة في الخلفية أثناء شاشة البداية حتى تُعرض اللوحة فوراً. */
    fun warm(st: AuthState) { runCatching { cached(st) } }

    /** إدارة المخيمات (للأدمن): إنشاء مخيم بنفس حقول الويب. */
    fun createCamp(st: AuthState, name: String): String? {
        val n = name.trim(); if (n.isEmpty() || st.user.role != "admin") return null
        val id = java.util.UUID.randomUUID().toString(); val now = System.currentTimeMillis()
        val ok = runCatching {
            Fs.set("camps/$id", mapOf("id" to id, "name" to n, "region" to "", "supervisor" to "", "supervisorPhone" to "", "deputy" to "", "deputyPhone" to "",
                "dataEntry" to "", "dataEntryPhone" to "", "createdAt" to now, "lastUpdated" to now, "totalFamilies" to 0), st.idToken)
            Fs.pulse("g", null, st.idToken)
        }.isSuccess
        if (ok) putCampName(id, n)
        return if (ok) id else null
    }

    /** إعادة التسمية: المستند + اسم المخيم في حسابات المخيم (كما propagateCampName). */
    fun renameCamp(st: AuthState, id: String, name: String): Boolean {
        val n = name.trim(); if (n.isEmpty() || st.user.role != "admin") return false
        val ok = runCatching {
            Fs.patch("camps/$id", mapOf("name" to n, "lastUpdated" to System.currentTimeMillis()), st.idToken)
            Fs.pulse("g", null, st.idToken)
        }.isSuccess
        if (!ok) return false
        putCampName(id, n)
        propagateName(st, id, n)
        return true
    }

    /** propagateCampName: اسم المخيم الجديد في كل حسابات المخيم. */
    private fun propagateName(st: AuthState, id: String, n: String) {
        runCatching {
            Fs.queryEq("users", listOf("campId" to id), st.idToken, 500).forEach { d ->
                val uid = d.getString("id")
                Fs.patch("users/$uid", mapOf("campName" to n), st.idToken)
            }
            Fs.pulse("u", null, st.idToken)
        }
    }

    private fun putCampName(id: String, n: String) {
        val m = cache.meta("camps")?.let { runCatching { org.json.JSONObject(it) }.getOrNull() } ?: org.json.JSONObject()
        cache.setMeta("camps", m.put(id, n).toString())
    }

    /** معلومات المخيم (للأدمن والمندوب). */
    private val ciAt = java.util.concurrent.ConcurrentHashMap<String, Long>()
    /** معلومات المخيم: من الخادم مرة كل 5 د، وإلا آخر نسخة محفوظة على الجهاز (بلا انتظار عند انقطاع الشبكة). */
    fun campInfo(st: AuthState, camp: String): CampInfo {
        val fresh = !st.offline && System.currentTimeMillis() - (ciAt[camp] ?: 0L) > 300_000L
        val f = (if (fresh) runCatching { Fs.get("camps/$camp", st.idToken) }.getOrNull()?.also { cache.setMeta("ci_$camp", it.toString()); ciAt[camp] = System.currentTimeMillis() } else null)
            ?: cache.meta("ci_$camp")?.let { runCatching { JSONObject(it) }.getOrNull() }
        fun s(k: String) = Fs.stringField(f, k)
        val name = s("name").ifBlank { cache.meta("camps")?.let { runCatching { org.json.JSONObject(it).optString(camp) }.getOrNull() }.orEmpty().ifBlank { camp } }
        return CampInfo(camp, name, s("region"), s("supervisor"), s("supervisorPhone"), s("deputy"), s("deputyPhone"), s("dataEntry"), s("dataEntryPhone"), s("notes"),
            Fs.intField(f, "createdAt"), Fs.intField(f, "lastUpdated"))
    }

    fun saveCampInfo(st: AuthState, i: CampInfo): Boolean {
        val ok = runCatching {
            Fs.patch("camps/${i.id}", mapOf("name" to i.name.ifBlank { i.id }, "region" to i.region, "supervisor" to i.supervisor, "supervisorPhone" to i.supervisorPhone,
                "deputy" to i.deputy, "deputyPhone" to i.deputyPhone, "dataEntry" to i.dataEntry, "dataEntryPhone" to i.dataEntryPhone, "notes" to i.notes,
                "lastUpdated" to System.currentTimeMillis()), st.idToken)
            Fs.pulse("g", null, st.idToken)
        }.isSuccess
        if (ok) {
            ciAt.remove(i.id)
            val old = cache.meta("camps")?.let { runCatching { org.json.JSONObject(it).optString(i.id) }.getOrNull() }.orEmpty()
            val n = i.name.ifBlank { i.id }
            putCampName(i.id, n); if (old.isNotEmpty() && old != n) propagateName(st, i.id, n)
            Audit.log(st, i.id, "camp_info", i.id, i.name)
        }
        return ok
    }

    /** تشخيص المزامنة لكل مخيم: ما في الجهاز، المعلّق، الشواهد، مؤشر السحب وعلامة الإفراغ. */
    fun diagnostics(st: AuthState): List<CampDiag> = campList(st).map { (id, n) ->
        CampDiag(id, n, cache.docRows(id).size, cache.pending(id).size, cache.tombs(id).size, cache.meta("since_$id").orEmpty(), cache.meta("cleared_$id")?.toLongOrNull() ?: 0L)
    }

    /** يمسح مؤشرات السحب فتُعاد المزامنة كاملة من الخادم (لا يحذف شيئاً). */
    fun resetCursors(st: AuthState) { campList(st).forEach { (id, _) -> cache.setMeta("since_$id", ""); cache.setMeta("pc_$id", "") } }

    /** إفراغ مخيم أو حذفه (أدمن فقط): نسخة احتياطية إلزامية ثم سلة المحذوفات ثم الخادم ثم الجهاز. يعيد رسالة الخطأ أو null عند النجاح. */
    fun wipeCamp(st: AuthState, camp: String, name: String, deleteCamp: Boolean): String? {
        if (st.user.role != "admin") return "العملية للمسؤول فقط"
        if (st.offline) return "تحتاج اتصالاً بالإنترنت ليُطبَّق عند الجميع"
        val persons = people.persons(camp)
        if (!backups.write(backups.fileName(camp, false), backups.build(camp, name, persons))) return "تعذّر حفظ النسخة الاحتياطية — امنح إذن التخزين ثم أعد المحاولة"
        if (persons.isNotEmpty() && !trash.put(st, camp, if (deleteCamp) "camp" else "clear", (if (deleteCamp) "حذف " else "إفراغ ") + name, persons)) return "تعذّر الحفظ في سلة المحذوفات — لم يُحذف شيء"
        val t = st.idToken
        return runCatching {
            val now = Clock.now()
            Audit.log(st, camp, if (deleteCamp) "delete_camp" else "clear_camp", camp, name, "${persons.size} فرد")
            if (!deleteCamp) Fs.set("camps/$camp/data/main", mapOf("v" to 2, "blob" to "", "count" to 0, "updatedAt" to now, "deletedIds" to emptyList<String>(), "clearedAt" to now), t)
            Fs.deleteMany(Fs.listIds("camps/$camp", "fam", t).map { "camps/$camp/fam/$it" }, t)
            val users = Fs.queryEq("users", listOf("campId" to camp), t, 1000).filter { deleteCamp || it.optString("role") == "beneficiary" }
            val paths = LinkedHashSet<String>()
            users.forEach { paths += "users/${it.getString("id")}"; paths += "creds/${it.getString("id")}" }
            persons.map { it.optString("nationalId") }.filter { it.isNotEmpty() }.forEach { paths += "nationalIds/$it" }
            Fs.deleteMany(paths.toList(), t)
            if (deleteCamp) {
                listOf("messages", "benMessages").forEach { c -> Fs.deleteMany(Fs.listIds("camps/$camp", c, t).map { "camps/$camp/$c/$it" }, t) }
                Fs.deleteMany(listOf("camps/$camp/data/main", "camps/$camp/data/v2", "camps/$camp/info/main", "camps/$camp"), t)
            } else runCatching { Fs.patch("camps/$camp", mapOf("totalFamilies" to 0, "lastUpdated" to now), t) }
            runCatching { Fs.pulse("c", camp, t); Fs.pulse("u", null, t); Fs.pulse("g", null, t) }
            cache.wipeCamp(camp)
            if (deleteCamp) {
                val m = cache.meta("camps")?.let { runCatching { org.json.JSONObject(it) }.getOrNull() } ?: org.json.JSONObject()
                m.remove(camp); cache.setMeta("camps", m.toString())
            } else cache.setMeta("cleared_$camp", now.toString())
            null
        }.getOrElse { "تعذّر إكمال العملية: ${it.message ?: "خطأ شبكة"} — النسخة محفوظة في الجهاز والسلة" }
    }

    fun autoBackup(camp: String, name: String) {
        runCatching { backups.autoDaily(cache, camp, name) { people.readOnly(camp) } }
    }

    fun clear() { if (!cache.hasPending()) cache.clear() }

    fun credentials(st: AuthState, nid: String, camp: String) = accounts.credentials(nid, camp, st.idToken)

    /** فحص الهوية في المخيمات الأخرى بحد أقصى 3.5 ث كالويب: الشبكة الضعيفة لا تحجز الحفظ. */
    fun checkNid(st: AuthState, nid: String, camp: String): String? = if (st.offline) null else
        runCatching { net.submit<String?> { accounts.checkNid(nid, camp, st.idToken) }.get(3_500, java.util.concurrent.TimeUnit.MILLISECONDS) }.getOrNull()

    private val net = java.util.concurrent.Executors.newCachedThreadPool()
    // عمل الشبكة بعد الحفظ (الفهرس الوطني، حسابات المستفيدين، الرفع) بالترتيب وخارج الواجهة
    private val bg = java.util.concurrent.Executors.newSingleThreadExecutor()
    /** نسخة في سلة المحذوفات على الخادم دون انتظار الشبكة. */
    fun trashLater(st: AuthState, camp: String, p: JSONObject) {
        val snap = Merge.copy(p)
        bg.execute { runCatching { trash.put(st, camp, "person", snap.optString("fullName").ifEmpty { "—" }, listOf(snap)) } }
    }

    private fun afterLocal(st: AuthState, camp: String) {
        val name = campList(st).firstOrNull { it.first == camp }?.second ?: camp
        bg.execute { runCatching { accounts.run(camp, name, st.idToken, secV, System.currentTimeMillis() + 20_000) }; pushNow(st, camp) }
    }

    /** بعد حفظ/حذف فرد: يؤجّل الفهرس الوطني وحساب المستفيد ثم يحاول تنفيذهما فوراً. */
    fun afterSave(st: AuthState, camp: String, p: JSONObject, deleted: Boolean) {
        localLog(st, if (deleted) "delete_person" else "edit_person", p)
        Thread { Audit.log(st, camp, if (deleted) "delete_person" else "edit_person", p.optString("id"), p.optString("fullName")) }.start()
        if (deleted) accounts.enqueueDelete(camp, p) else accounts.enqueueSave(camp, p)
        val name = campList(st).firstOrNull { it.first == camp }?.second ?: camp
        bg.execute { runCatching { accounts.run(camp, name, st.idToken, secV, System.currentTimeMillis() + 20_000) } }
    }

    /**
     * حفظ نموذج الفرد كما في الويب: فحص المخيمات الأخرى للهويات الجديدة أو المعدّلة فقط (NidField.crossCamp)،
     * ثم حفظ الفرد والزوج/ة والأبناء، وحذف من أُزيل من النموذج، ثم الرفع. يعيد نص الخطأ أو null.
     */
    fun saveForm(st: AuthState, camp: String, r: FormResult): String? {
        val before = people.persons(camp).associateBy { it.optString("id") }
        if (!st.offline) {
            val nids = (listOf(r.main) + r.others).mapNotNull { x -> x.optString("nationalId").takeIf { n -> n.isNotEmpty() && Nid.status(n) == "valid" && n != before[x.optString("id")]?.optString("nationalId") } }.distinct()
            if (nids.isNotEmpty()) {
                // كل الهويات معاً بموعد واحد 3.5 ث
                val fs = nids.map { n -> net.submit<String?> { accounts.checkNid(n, camp, st.idToken) } }
                val end = System.currentTimeMillis() + 3_500
                for (f in fs) runCatching { f.get(maxOf(1L, end - System.currentTimeMillis()), java.util.concurrent.TimeUnit.MILLISECONDS) }.getOrNull()?.let { return it }
            }
        }
        val saved = people.save(camp, r.main)
        localLog(st, if (r.isNew) "add_person" else "edit_person", saved)
        Thread { Audit.log(st, camp, if (r.isNew) "add_person" else "edit_person", saved.optString("id"), saved.optString("fullName")) }.start()
        accounts.enqueueSave(camp, saved)
        for (x in r.others) { x.put("familyId", saved.optString("familyId")); accounts.enqueueSave(camp, people.save(camp, x)) }
        for (x in r.removed) { trashLater(st, camp, x); people.delete(camp, x); accounts.enqueueDelete(camp, x) }
        afterLocal(st, camp)
        return null
    }

    /** سجل تعديلات محلي للمستفيد (changelog في الويب): آخر 60 إجراء على هذا الجهاز. */
    private fun localLog(st: AuthState, action: String, p: JSONObject) {
        if (st.user.role != "beneficiary") return
        runCatching {
            val a = org.json.JSONArray().put(JSONObject().put("action", action).put("userName", st.user.fullName).put("targetName", p.optString("fullName")).put("timestamp", System.currentTimeMillis()))
            benLog(st).take(59).forEach { a.put(it) }
            cache.setMeta("benlog_" + st.user.id, a.toString())
        }
    }
    fun benLog(st: AuthState): List<JSONObject> = runCatching { org.json.JSONArray(cache.meta("benlog_" + st.user.id) ?: "[]").let { a -> (0 until a.length()).map { a.getJSONObject(it) } } }.getOrDefault(emptyList())

    /** رفع فوري لمخيم بعد تعديل (يعيد false إن تعذّر وبقي معلّقاً). */
    fun pushNow(st: AuthState, camp: String): Boolean = runCatching { writer.push(camp, st.idToken, st.user.id) }.getOrDefault(false).also { if (!it) BackgroundJobs.kick(appCtx) }

    private fun readList(key: String): List<org.json.JSONObject>? = cache.meta(key)?.let { s -> runCatching { org.json.JSONArray(s).let { a -> (0 until a.length()).map { a.getJSONObject(it) } } }.getOrNull() }
    private fun keepList(key: String, fresh: List<org.json.JSONObject>): List<org.json.JSONObject> =
        if (fresh.isEmpty()) readList(key).orEmpty() else fresh.also {
            val secret = Regex("hash|salt|verif|pass|secret", RegexOption.IGNORE_CASE)
            val safe = it.map { o -> org.json.JSONObject(o.toString()).also { c -> c.keys().asSequence().toList().filter(secret::containsMatchIn).forEach(c::remove) } }
            cache.setMeta(key, org.json.JSONArray(safe).toString())
        }

    /** قوائم حسابات الأدمن المخزّنة: تُعرض فوراً ثم تُحدَّث بالخلفية. */
    fun cachedStaff() = readList("staff")
    fun cachedBens() = readList("bens")
    fun storeStaff(fresh: List<org.json.JSONObject>) = keepList("staff", fresh)
    fun storeBens(fresh: List<org.json.JSONObject>) = keepList("bens", fresh)

    companion object { private val syncLock = Any() }
}
