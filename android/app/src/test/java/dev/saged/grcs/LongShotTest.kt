package dev.saged.grcs

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureRoboImage
import dev.saged.grcs.auth.AuthRepo
import dev.saged.grcs.auth.AuthState
import dev.saged.grcs.auth.AuthUser
import dev.saged.grcs.auth.SessionStore
import dev.saged.grcs.data.DataRepo
import dev.saged.grcs.data.FamCache
import dev.saged.grcs.ui.login.LoginScreen
import dev.saged.grcs.ui.shell.AppShell
import dev.saged.grcs.ui.theme.GrcsTheme
import dev.saged.grcs.ui.theme.ThemePref
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** لقطات بطول الشاشة كاملة (GRCS_SHOTS=مجلد) لمراجعة التصميم من أعلى لأسفل. نسخة من ShotTest بارتفاع 2400. */
/** لقطات مرجعية بنفس بيانات docs/web-spec/fixture.json للمقارنة مع لقطات الويب. تعمل فقط مع GRCS_SHOTS=مجلد. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "ar-w412dp-h2400dp-mdpi")
class LongShotTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val out get() = System.getenv("GRCS_SHOTS")

    private fun settle(n: Int = 8) { repeat(n) { rule.waitForIdle(); Thread.sleep(120); rule.mainClock.advanceTimeBy(400) }; rule.waitForIdle() }
    private fun shot(name: String) { settle(); com.github.takahirom.roborazzi.captureScreenRoboImage("$out/$name.png") }
    /** i = -1: العنصر الأدنى الظاهر على الشاشة (الشريط السفلي). */
    private fun tap(text: String, i: Int = 0): Boolean {
        val n = rule.onAllNodesWithText(text)
        val all = n.fetchSemanticsNodes()
        if (all.size <= maxOf(i, 0)) { println("MISSING[$text]"); return false }
        val idx = if (i >= 0) i else all.indices.filter { all[it].boundsInRoot.top < 2400f }.maxByOrNull { all[it].boundsInRoot.top } ?: 0
        n[idx].performClick(); settle(); return true
    }

    private fun run(role: String, content: (@androidx.compose.runtime.Composable (AuthState, DataRepo) -> Unit)? = null, steps: () -> Unit) {
        assumeTrue(out != null)
        dev.saged.grcs.ui.shell.ShellState.adminCamp = null
        val ctx = rule.activity.applicationContext
        val fx = JSONObject(File("../../docs/web-spec/fixture.json").readText())
        val cache = FamCache(ctx)
        val camps = fx.getJSONArray("camps"); val names = JSONObject()
        for (i in 0 until camps.length()) camps.getJSONObject(i).let { names.put(it.getString("id"), it.getString("name")) }
        cache.setMeta("camps", names.toString())
        val ps = fx.getJSONArray("persons")
        for (i in 0 until ps.length()) ps.getJSONObject(i).let { cache.putPend(it.getString("campId"), it.getString("id"), it.getString("familyId"), it.toString(), it.optLong("updatedAt")) }
        val u = fx.getJSONObject("users").getJSONObject(role).apply { put("fullName", optString("displayName")) }
        val auth = AuthState(AuthUser(u), "", Long.MAX_VALUE, true)
        val repo = AuthRepo(SessionStore(ctx)); val data = DataRepo(ctx, repo)
        ThemePref.init(ctx); ThemePref.set(if (System.getenv("GRCS_DARK") != null) 2 else 1)
        rule.mainClock.autoAdvance = false
        // GRCS_FONT=2 يحاكي تكبير الخط من إعدادات الهاتف
        val fs = System.getenv("GRCS_FONT")?.toFloatOrNull() ?: 1f
        rule.setContent { val d = androidx.compose.ui.platform.LocalDensity.current; androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, fs)) { GrcsTheme { if (content != null) content(auth, data) else AppShell(auth, data) {} } } }
        settle(20); if (content == null) shot("$role-home"); if (System.getenv("GRCS_DUMP") != null) rule.onAllNodes(androidx.compose.ui.test.SemanticsMatcher("any") { it.boundsInRoot.top > 800f }).fetchSemanticsNodes().forEach { println("NODE ${it.boundsInRoot} ${it.config}") }; steps()
    }

    @Test fun admin() = run("admin") { }
    @Test fun delegate() = run("delegate") { }
    @Test fun dataentry() = run("dataentry") { }
    @Test fun beneficiary() = run("beneficiary") { tap("أسرتي"); shot("beneficiary-family") }
    @Test fun adminCamp() = run("admin") { tap("المخيمات", -1); shot("admin-camps"); tap("مخيم الأمل"); shot("admin-camp-dash") }
    @Test fun delegateForm() = run("delegate") { tap("الأفراد", -1); settle(10); rule.onAllNodes(androidx.compose.ui.test.hasContentDescription("تعديل"))[0].performClick(); settle(); shot("delegate-person-edit") }
    @Test fun rapid() = run("delegate", { a, d -> dev.saged.grcs.ui.more.RapidPage(a, d) {} }) { shot("delegate-rapid") }
}
