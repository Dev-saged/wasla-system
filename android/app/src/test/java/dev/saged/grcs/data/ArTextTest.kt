package dev.saged.grcs.data

import androidx.test.core.app.ApplicationProvider
import dev.saged.grcs.auth.AuthRepo
import dev.saged.grcs.auth.AuthState
import dev.saged.grcs.auth.AuthUser
import dev.saged.grcs.auth.SessionStore
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35])
class ArTextTest {
    @Test fun arabicCounts() {
        assertEquals("مخيمان", ArText.camps(2)); assertEquals("5 أيام", ArText.days(5))
        assertEquals("43 يوماً", ArText.days(43)); assertEquals("103 أيام", ArText.days(103)); assertEquals("44 سنة", ArText.years(44))
    }

    @Test fun infantAgeInMonths() {
        val now = Calendar.getInstance()
        fun born(monthsAgo: Int) = (now.clone() as Calendar).apply { add(Calendar.MONTH, -monthsAgo) }.let { "%04d-%02d-%02d".format(java.util.Locale.US, it.get(Calendar.YEAR), it.get(Calendar.MONTH) + 1, it.get(Calendar.DAY_OF_MONTH)) }
        assertEquals("4 أشهر", ArText.age(JSONObject().put("birthDate", born(4)), now))
        assertEquals("أقل من شهر", ArText.age(JSONObject().put("birthDate", born(0)), now))
        assertEquals(null, ArText.age(JSONObject(), now))
    }

    /** مندوب يدخل على هاتف بقيت فيه بيانات مسؤول: لا يرى إلا مخيمه. */
    @Test fun cachedCampsRespectRole() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val cache = FamCache(ctx)
        cache.setMeta("camps", JSONObject().put("c1", "الأمل").put("c2", "الصمود").toString())
        for (c in listOf("c1", "c2")) cache.putPend(c, "p$c", "f$c", JSONObject().put("id", "p$c").put("campId", c).put("familyId", "f$c").put("isFamilyHead", true).put("fullName", "اسم").toString(), 1L)
        val data = DataRepo(ctx, AuthRepo(SessionStore(ctx)))
        fun st(role: String, camp: String) = AuthState(AuthUser(JSONObject().put("id", "u").put("role", role).put("campId", camp)), "", Long.MAX_VALUE, true)
        assertEquals(listOf("c1"), data.cached(st("delegate", "c1")).map { it.id })
        assertEquals(1, data.cached(st("delegate", "c1")).sumOf { it.stats.total })
        assertEquals(2, data.cached(st("admin", "")).size)
    }
}
