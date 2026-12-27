package dev.saged.grcs.ui.shell

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.saged.grcs.auth.AuthState
import dev.saged.grcs.data.DataRepo
import dev.saged.grcs.ui.ben.BenHome
import dev.saged.grcs.ui.camps.CampsScreen
import dev.saged.grcs.ui.home.HomeScreen
import dev.saged.grcs.ui.icons.Fa
import dev.saged.grcs.ui.icons.QIcons
import dev.saged.grcs.ui.messages.MessagesScreen
import dev.saged.grcs.ui.more.ExportPage
import dev.saged.grcs.ui.more.MoreScreen
import dev.saged.grcs.ui.more.StaffPage
import androidx.compose.foundation.layout.padding
import dev.saged.grcs.ui.people.PeopleScreen
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.runtime.LaunchedEffect
import dev.saged.grcs.ui.theme.LocalPalette
import dev.saged.grcs.ui.theme.rememberReduceMotion

/** عدّاد الشاشات التي تخفي الشريط السفلي وزر الإضافة (نموذج الفرد والمحادثة) كما في الويب. */
object ShellState {
    var immersive by androidx.compose.runtime.mutableIntStateOf(0)
    var search by mutableStateOf(false)
    var homeRoute by mutableStateOf<String?>(null)
    var moreRoute by mutableStateOf<String?>(null)
    var campsRoute by mutableStateOf<String?>(null)
    /** انتقال مباشر لفرد: المخيم، مفتاح الأسرة، معرّف الفرد. */
    var jump by mutableStateOf<Triple<String, String, String>?>(null)
    /** المخيم الذي يتصفحه المسؤول (adminViewingCampId في الويب). */
    var adminCamp by mutableStateOf<String?>(null)
    /** طلب فتح نموذج «إضافة فرد» مرة واحدة من زر الإضافة العائم. */
    var newPerson by mutableStateOf(false)
    /** يفتح تبويب الرسائل (من نقر إشعار الرسالة). */
    var openChat by mutableStateOf(false)
}

/** يخفي الشريط السفلي ما دامت الشاشة معروضة. */
@Composable
fun Immersive() { androidx.compose.runtime.DisposableEffect(Unit) { ShellState.immersive++; onDispose { ShellState.immersive-- } } }

private enum class Tab(val label: String, val icon: ImageVector) {
    Home("الرئيسية", Fa.House), Camps("المخيمات", Fa.Tents), People("الأفراد", Fa.Users),
    Chat("الرسائل", Fa.Comments), Accounts("الحسابات", Fa.UsersGear), Export("تصدير", Fa.ChartSimple),
    Settings("الإعدادات", Fa.Gear),
}

/** مجموعات التبويب السفلي حسب الدور كما في الويب (NAV_SETS). */
private fun tabsFor(role: String) = when (role) {
    "admin" -> listOf(Tab.Home, Tab.Camps, Tab.Chat, Tab.Accounts, Tab.Settings)
    "delegate" -> listOf(Tab.Home, Tab.People, Tab.Chat, Tab.Export, Tab.Settings)
    "dataentry" -> listOf(Tab.Home, Tab.People, Tab.Chat, Tab.Settings)
    else -> listOf(Tab.Home, Tab.Chat, Tab.Settings)
}

private val Silk = CubicBezierEasing(.2f, .8f, .2f, 1f)

/** القشرة المعتمدة: محتوى الدور وشريط سفلي بتبويبات الدور ومؤشر ينزلق. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun AppShell(auth: AuthState, data: DataRepo, onLogout: () -> Unit) {
    val p = LocalPalette.current
    val reduce = rememberReduceMotion()
    val tabs = remember(auth.user.role) { tabsFor(auth.user.role) }
    var sel by rememberSaveable { mutableStateOf(0) }
    var homeFilter by remember { mutableStateOf<String?>(null) }
    dev.saged.grcs.ui.theme.UiPrefs.init(androidx.compose.ui.platform.LocalContext.current)
    var unread by remember { mutableStateOf(0) }
    LaunchedEffect(sel) {
        while (true) {
            unread = withContext(Dispatchers.IO) { dev.saged.grcs.data.Messages().unreadTotal(auth, data.campList(auth).map { it.first }) }
            kotlinx.coroutines.delay(180_000)
        }
    }
    val pushCtx = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(auth.idToken) { dev.saged.grcs.data.Push.register(pushCtx, auth) }
    LaunchedEffect(ShellState.openChat) { if (ShellState.openChat) { tabs.indexOf(Tab.Chat).takeIf { it >= 0 }?.let { sel = it }; ShellState.openChat = false } }
    var importing by remember { mutableStateOf(false) }
    val tab = tabs[sel.coerceIn(0, tabs.lastIndex)]
    val ben = auth.user.role == "beneficiary"
    // حساب طاقم بلا مخيم: لا بيانات يعمل عليها حتى تربطه الإدارة بمخيم
    if (!ben && auth.user.role != "admin" && auth.user.campId.isEmpty()) {
        Column(Modifier.fillMaxSize().background(p.bg).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
            dev.saged.grcs.ui.components.EmptyState(Fa.Tent, "حسابك غير مرتبط بمخيم بعد", "اطلب من الإدارة ربط حسابك بمخيم لتبدأ إدخال البيانات")
            dev.saged.grcs.ui.components.Btn("تسجيل الخروج", onLogout, kind = dev.saged.grcs.ui.components.BtnKind.Outline, icon = Fa.ArrowRightFromBracket)
        }
        return
    }
    val admin = auth.user.role == "admin"
    val adminCamp = if (admin) ShellState.adminCamp else null
    data.scope = adminCamp
    fun go(t: Tab) { sel = tabs.indexOf(t).coerceAtLeast(0) }
    /** الخروج من سياق المخيم والعودة للرئيسية العامة: يُنهي أي شاشة فرعية مفتوحة. */
    fun leaveCamp() { ShellState.adminCamp = null; homeFilter = null; importing = false; ShellState.newPerson = false }
    fun enterCamp(id: String) { homeFilter = null; importing = false; ShellState.newPerson = false; ShellState.adminCamp = id; go(Tab.Home) }
    BackHandler(importing) { importing = false }
    BackHandler(!importing && tab == Tab.Home && homeFilter != null) { homeFilter = null }
    BackHandler(!importing && tab == Tab.Home && homeFilter == null && adminCamp != null) { leaveCamp() }
    BackHandler(sel != 0 && !importing) { sel = 0 }
    // الأزرار العائمة تنسحب عند التمرير للأسفل حتى لا تغطي أزرار التعديل، وتعود عند التمرير للأعلى
    var fabShown by remember(tab, homeFilter) { mutableStateOf(true) }
    val fabScroll = remember(tab, homeFilter) {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            override fun onPostScroll(consumed: androidx.compose.ui.geometry.Offset, available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                if (consumed.y < -6f) fabShown = false else if (consumed.y > 6f) fabShown = true
                return androidx.compose.ui.geometry.Offset.Zero
            }
        }
    }
    // طيّ الترويسة الكبيرة: النزول يطويها قبل أن يتحرك المحتوى، والصعود يفتحها حين يصل المحتوى لأوله
    val headerScroll = remember {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            override fun onPreScroll(available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                val r = dev.saged.grcs.ui.components.HeaderState.range; val c0 = dev.saged.grcs.ui.components.HeaderState.collapse
                if (available.y >= 0f || r <= 0f || c0 >= 1f) return androidx.compose.ui.geometry.Offset.Zero
                val c1 = (c0 - available.y / r).coerceAtMost(1f)
                dev.saged.grcs.ui.components.HeaderState.collapse = c1
                return androidx.compose.ui.geometry.Offset(0f, -(c1 - c0) * r)
            }
            override fun onPostScroll(consumed: androidx.compose.ui.geometry.Offset, available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                val r = dev.saged.grcs.ui.components.HeaderState.range; val c0 = dev.saged.grcs.ui.components.HeaderState.collapse
                if (available.y <= 0f || r <= 0f || c0 <= 0f) return androidx.compose.ui.geometry.Offset.Zero
                val c1 = (c0 - available.y / r).coerceAtLeast(0f)
                dev.saged.grcs.ui.components.HeaderState.collapse = c1
                return androidx.compose.ui.geometry.Offset(0f, (c0 - c1) * r)
            }
        }
    }
    val fabT by androidx.compose.animation.core.animateFloatAsState(if (fabShown) 1f else 0f, tween(if (reduce) 0 else 220, easing = Silk), label = "fab")
    val imeOpen = androidx.compose.foundation.layout.WindowInsets.isImeVisible
    val navShown = !ben && ShellState.immersive == 0 && !imeOpen
    // حواف الهاتف: الكاميرا/النوتش وأزرار النظام الجانبية لا تغطي المحتوى (بالعرض)، وأسفل الشاشة يُحجز لشريط النظام إن غاب شريطنا
    Column(Modifier.fillMaxSize().background(p.bg)
        .windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.displayCutout.union(androidx.compose.foundation.layout.WindowInsets.navigationBars).only(androidx.compose.foundation.layout.WindowInsetsSides.Horizontal))
        .imePadding()) {
        Box(Modifier.weight(1f).nestedScroll(fabScroll).nestedScroll(headerScroll).then(if (!navShown && !imeOpen && ShellState.immersive == 0) Modifier.navigationBarsPadding() else Modifier)) {
        if (importing) { dev.saged.grcs.ui.more.ImportPage(auth, data) { importing = false }; return@Box }
        AnimatedContent(
            tab, Modifier.fillMaxSize(),
            transitionSpec = {
                if (reduce) EnterTransition.None togetherWith ExitTransition.None else {
                    // تبديل سريع (180م): الشاشة الجديدة تظهر شبه فوراً ولا تُرسم الشاشتان معاً طويلاً
                    val dir = if (tabs.indexOf(targetState) > tabs.indexOf(initialState)) -1 else 1
                    (slideInHorizontally(tween(180, easing = Silk)) { it * dir / 16 } + fadeIn(tween(160))) togetherWith fadeOut(tween(90))
                }
            },
            label = "dest",
        ) { t ->
            when (t) {
                // الرئيسية: لوحة عامة للمسؤول، أو لوحة المخيم (مع رجوع) إن دخل مخيماً؛ بطاقات الإحصاء تفتح كشف الأفراد بفلترها
                Tab.Home -> if (ben) BenHome(auth, data, onLogout) else androidx.compose.runtime.key(adminCamp) {
                    val hf = homeFilter
                    if (hf != null) PeopleScreen(auth, data, startCamp = adminCamp, startFilter = hf) { homeFilter = null }
                    else HomeScreen(auth, data, onLogout, { homeFilter = it }, { go(Tab.Camps) }, { enterCamp(it) }, onlyCamp = adminCamp, onBack = if (adminCamp != null) ({ leaveCamp() }) else null, onPeople = { homeFilter = "head" })
                }
                Tab.Camps -> CampsScreen(auth, data, { enterCamp(it) }) { c, f -> enterCamp(c); ShellState.jump = Triple(c, f, ""); homeFilter = "head" }
                Tab.People -> PeopleScreen(auth, data)
                Tab.Chat -> MessagesScreen(auth, data)
                Tab.Accounts -> StaffPage(auth, data, onPerson = { ps ->
                    val camp = ps.optString("campId")
                    enterCamp(camp); ShellState.jump = Triple(camp, ps.optString("familyId").ifEmpty { "i_" + ps.optString("id") }, ps.optString("id")); homeFilter = "head"
                }) { sel = 0 }
                Tab.Export -> ExportPage(auth, data) { sel = 0 }
                Tab.Settings -> MoreScreen(auth, data, onLogout)
            }
        }
        // زر الإضافة: للمندوب ومدخل البيانات، وللمسؤول داخل مخيم فقط، على الرئيسية والأفراد
        val field = auth.user.role == "delegate" || auth.user.role == "dataentry" || adminCamp != null
        if (field && !importing && ShellState.immersive == 0 && (tab == Tab.Home || tab == Tab.People) && fabT > .01f) Column(Modifier.align(Alignment.BottomEnd).graphicsLayer { alpha = fabT; translationY = (1f - fabT) * 90.dp.toPx() }.padding(start = 16.dp, end = 16.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(44.dp).shadow(4.dp, CircleShape).background(p.surface, CircleShape).border(1.5.dp, p.line, CircleShape).clickable { importing = true }, contentAlignment = Alignment.Center) { Icon(Fa.FileArrowUp, "استيراد Excel", tint = p.head, modifier = Modifier.size(16.dp)) }
            Box(Modifier.size(56.dp).shadow(8.dp, CircleShape).background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(p.tealL, p.tealD)), CircleShape).clickable {
                if (tab == Tab.Home && homeFilter == null) { if (admin) homeFilter = "head" else go(Tab.People) }
                ShellState.newPerson = true
            }, contentAlignment = Alignment.Center) { Icon(Fa.Plus, "إضافة فرد", tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(22.dp)) }
        }
        }
        if (ShellState.search && !ben) GlobalSearch(auth, data, { ShellState.search = false },
            goTab = { t -> importing = t == "import"; if (t != "import") { homeFilter = null; if (t == "Home" && admin) leaveCamp(); sel = tabs.indexOfFirst { it.name == t }.coerceAtLeast(0) } },
            goCamp = { id -> enterCamp(id) },
            goPerson = { ps ->
                val camp = ps.optString("campId")
                if (admin) enterCamp(camp) else { importing = false; go(Tab.People) }
                ShellState.jump = Triple(camp, ps.optString("familyId").ifEmpty { "i_" + ps.optString("id") }, ps.optString("id"))
                if (admin) homeFilter = "head"
            })
        if (ShellState.immersive == 0) dev.saged.grcs.ui.components.UpdateBar()
        dev.saged.grcs.ui.components.UpdatePrompt()
        CrashNotice()
        // كما في الويب: الضغط على «الرئيسية» يُخرج المسؤول من المخيم، و«الأفراد» تبدأ من فلتر رب الأسرة
        if (navShown) NavBar(tabs, sel, if (tabs[sel] == Tab.Chat) 0 else unread) { i -> importing = false; ShellState.newPerson = false; if (tabs[i] == Tab.Home) { homeFilter = null; if (admin) ShellState.adminCamp = null }; sel = i }
    }
}

@Composable
private fun NavBar(tabs: List<Tab>, sel: Int, unread: Int, onSelect: (Int) -> Unit) {
    val p = LocalPalette.current
    val reduce = rememberReduceMotion()
    val haptic = LocalHapticFeedback.current
    Column(Modifier.fillMaxWidth().shadow(8.dp).background(p.surface).navigationBarsPadding()) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
        BoxWithConstraints(Modifier.fillMaxWidth().heightIn(min = 64.dp)) {
            val w = maxWidth / tabs.size
            val x by animateDpAsState(w * sel, tween(if (reduce) 0 else 450, easing = Silk), label = "ind")
            Box(
                Modifier.offset(x = x + (w - 40.dp) / 2).width(40.dp).height(3.dp)
                    .clip(RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp)).background(p.pri),
            )
            Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min).heightIn(min = 64.dp)) {
                tabs.forEachIndexed { i, d ->
                    val on = i == sel
                    val tint by animateColorAsState(if (on) p.head else p.mute, tween(200), label = "tint")
                    val ic by animateColorAsState(if (on) p.head else p.mute, tween(200), label = "ic")
                    val lift by animateDpAsState(if (on) (-2).dp else 0.dp, tween(300, easing = Silk), label = "lift")
                    Column(
                        Modifier.weight(1f).fillMaxSize().clickable(
                            interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Tab,
                        ) {
                            if (!on && dev.saged.grcs.ui.theme.UiPrefs.haptic) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(i)
                        },
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(Modifier.height(24.dp), contentAlignment = Alignment.Center) {
                            Icon(d.icon, null, Modifier.offset(y = lift).size(if (d.icon.viewportWidth > 512f) 24.dp else 19.dp), tint = ic)
                            if (d == Tab.Chat && unread > 0) Text(if (unread > 99) "99+" else "$unread", color = androidx.compose.ui.graphics.Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.align(Alignment.TopEnd).offset(x = 8.dp, y = (-4).dp).clip(RoundedCornerShape(8.dp)).background(p.danger).padding(horizontal = 4.dp))
                        }
                        Text(d.label, color = tint, fontSize = 11.5.sp, lineHeight = 17.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(top = 3.dp))
                    }
                }
            }
        }
    }
}

/** بعد إغلاق مفاجئ: طمأنة بأن البيانات محفوظة على الهاتف، ونسخ التفاصيل لإرسالها للمطور. */
@Composable
private fun CrashNotice() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var text by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { text = withContext(Dispatchers.IO) { dev.saged.grcs.data.CrashLog.unseen(ctx) } }
    val t = text ?: return
    val close = { dev.saged.grcs.data.CrashLog.markSeen(ctx); text = null }
    dev.saged.grcs.ui.components.ConfirmSheet(
        "أُغلق التطبيق بشكل غير متوقع في المرة السابقة. بياناتك محفوظة على الهاتف ولم يضع شيء. يمكنك نسخ تفاصيل العطل وإرسالها للمطور ليصلحه.",
        title = "عاد التطبيق للعمل", okText = "نسخ التفاصيل", okKind = dev.saged.grcs.ui.components.BtnKind.Primary,
        icon = dev.saged.grcs.ui.icons.Fa.ShieldHalved, cancelText = "حسناً", onCancel = close,
    ) {
        val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        cm.setPrimaryClip(android.content.ClipData.newPlainText("GRCS crash", t))
        close()
    }
}
