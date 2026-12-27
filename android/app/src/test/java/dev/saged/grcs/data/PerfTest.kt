package dev.saged.grcs.data

import androidx.test.core.app.ApplicationProvider
import dev.saged.grcs.auth.AuthRepo
import dev.saged.grcs.auth.AuthState
import dev.saged.grcs.auth.AuthUser
import dev.saged.grcs.auth.SessionStore
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35])
class PerfTest {
    private val ctx get() = ApplicationProvider.getApplicationContext<android.content.Context>()
    private fun person(id: String, name: String, nid: String = "", phone: String = "") =
        JSONObject().put("id", id).put("campId", "c1").put("familyId", "f$id").put("isFamilyHead", true).put("fullName", name).put("nationalId", nid).put("phone", phone)

    /** البحث يوحّد الحروف والأرقام، ويرى الإضافة الجديدة فوراً. */
    @Test fun indexedSearch() {
        val cache = FamCache(ctx)
        val people = People(cache)
        people.save("c1", person("a", "أحمد عبد الله الشاعر", "401234567", "0599123456"))
        people.save("c1", person("b", "فاطمة محمود"))
        assertEquals(listOf("a"), people.search("c1", "احمد").map { it.optString("id") })
        assertEquals(listOf("a"), people.search("c1", "عبدالله").map { it.optString("id") })
        assertEquals(listOf("b"), people.search("c1", "فاطمه").map { it.optString("id") })
        assertEquals(listOf("a"), people.search("c1", "٤٠١٢٣").map { it.optString("id") })
        assertEquals(listOf("a"), people.search("c1", "0599").map { it.optString("id") })
        assertEquals(0, people.search("c1", "").size)
        people.save("c1", person("c", "أحمد سالم"))
        assertEquals(2, people.search("c1", "احمد").size)
        assertEquals(1, people.search("c1", "احمد", limit = 1).size)
        // النتيجة نسخة: تعديلها لا يغيّر المخزّن
        people.search("c1", "سالم").first().put("fullName", "تغيير")
        assertEquals(1, people.search("c1", "سالم").size)
    }

    /** الحفظ بلا اتصال محلي وفوري: يظهر في القائمة ويُعلَّم للرفع. */
    @Test fun offlineSaveIsLocalAndFast() {
        val data = DataRepo(ctx, AuthRepo(SessionStore(ctx)))
        val st = AuthState(AuthUser(JSONObject().put("id", "u").put("role", "delegate").put("campId", "c1")), "", Long.MAX_VALUE, true)
        val t0 = System.currentTimeMillis()
        val err = data.saveForm(st, "c1", FormResult(person("z", "يوسف خليل", "401234567"), emptyList(), emptyList(), true, 0))
        assertEquals(null, err)
        assertTrue("الحفظ استغرق ${System.currentTimeMillis() - t0}م", System.currentTimeMillis() - t0 < 1_500)
        assertEquals(1, data.people.search("c1", "يوسف").size)
        assertTrue(data.people.pendingCount("c1") >= 1)
    }

    /** مزامنة بلا جديد لا تغيّر النسخة: الشاشات لا تعيد حساب شيء. */
    @Test fun unchangedSyncKeepsVersion() {
        val cache = FamCache(ctx)
        val d = FamDoc("d1", "", "[{\"id\":\"a\"}]", "", "", "f1", "1")
        cache.put("c9", listOf(d))
        val v = cache.version("c9")
        cache.put("c9", listOf(d)); cache.put("c9", emptyList())
        cache.setMeta("cleared_c9", "0"); val v2 = cache.version("c9"); cache.setMeta("cleared_c9", "0")
        assertEquals(v2, cache.version("c9"))
        assertTrue(v2 >= v)
        cache.put("c9", listOf(FamDoc("d1", "", "[{\"id\":\"a\"},{\"id\":\"b\"}]", "", "", "f1", "2")))
        assertTrue(cache.version("c9") > v2)
    }

    /** العطل يُكتب قبل الإغلاق ويظهر مرة واحدة عند الفتح التالي، ويُحفظ آخر 5 فقط. */
    @Test fun crashLogRecordsAndShowsOnce() {
        val old = Thread.getDefaultUncaughtExceptionHandler()
        try {
            Thread.setDefaultUncaughtExceptionHandler(null)
            CrashLog.install(ctx)
            repeat(7) { i -> Thread.getDefaultUncaughtExceptionHandler()!!.uncaughtException(Thread.currentThread(), IllegalStateException("boom$i")) }
            val u = CrashLog.unseen(ctx)
            assertTrue(u != null && u.contains("boom6"))
            assertEquals(5, CrashLog.all(ctx).size)
            CrashLog.markSeen(ctx)
            assertEquals(null, CrashLog.unseen(ctx))
        } finally { Thread.setDefaultUncaughtExceptionHandler(old) }
    }
}
