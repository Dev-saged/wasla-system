package dev.saged.grcs.data

import android.content.Context
import com.google.android.gms.tasks.Tasks
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dev.saged.grcs.auth.AuthRepo
import dev.saged.grcs.auth.AuthState
import dev.saged.grcs.auth.Http
import dev.saged.grcs.auth.SessionStore
import dev.saged.grcs.config.Backend
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * الإشعار الفوري: يسجّل رمز FCM للجهاز باسم صاحب رمز الدخول، ويطلب من الخادم إشعار مستلمي كل رسالة بعد كتابتها.
 * إن تعذّر شيء يبقى الفحص الدوري (MsgNotifier كل 15 د) احتياطاً، فلا تضيع رسالة.
 */
object Push {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private fun prefs(c: Context) = c.getSharedPreferences("grcs_push", Context.MODE_PRIVATE)
    @Volatile var app: Context? = null

    private fun token(): String? = runCatching { Tasks.await(FirebaseMessaging.getInstance().token, 20, TimeUnit.SECONDS) }.getOrNull()

    /** يسجّل الجهاز مرة لكل (مستخدم، رمز) ويجدّد كل 3 أيام؛ يشترك بالمواضيع التي يحددها الخادم. */
    fun register(ctx: Context, st: AuthState, force: Boolean = false) {
        app = ctx.applicationContext
        if (st.offline || st.idToken.isEmpty()) return
        scope.launch {
            val t = token() ?: return@launch
            val pr = prefs(ctx); val key = st.user.id + "|" + t.hashCode()
            if (!force && pr.getString("key", null) == key && System.currentTimeMillis() - pr.getLong("at", 0) < 3 * 86_400_000L) return@launch
            val r = runCatching { Http.postJson("${Backend.WORKER}/push/register", JSONObject().put("token", t).put("device", android.os.Build.MODEL), st.idToken) }.getOrNull() ?: return@launch
            if (r.code != 200) return@launch
            val topics = r.json?.optJSONArray("topics") ?: JSONArray()
            val old = pr.getString("topics", "").orEmpty().split(',').filter { it.isNotEmpty() }.toSet()
            val now = (0 until topics.length()).map { topics.optString(it) }.toSet()
            (old - now).forEach { runCatching { Tasks.await(FirebaseMessaging.getInstance().unsubscribeFromTopic(it), 15, TimeUnit.SECONDS) } }
            now.forEach { runCatching { Tasks.await(FirebaseMessaging.getInstance().subscribeToTopic(it), 15, TimeUnit.SECONDS) } }
            pr.edit().putString("key", key).putLong("at", System.currentTimeMillis()).putString("topics", now.joinToString(",")).apply()
        }
    }

    /** عند الخروج: يُحذف الرمز من الخادم والجهاز حتى لا يستلم هاتف مشترك رسائل الحساب السابق. يعمل متزامناً قبل مسح الجلسة. */
    fun unregister(ctx: Context, st: AuthState) {
        val pr = prefs(ctx)
        runCatching {
            val t = token()
            if (t != null && !st.offline) Http.postJson("${Backend.WORKER}/push/unregister", JSONObject().put("token", t), st.idToken, 8_000)
            pr.getString("topics", "").orEmpty().split(',').filter { it.isNotEmpty() }.forEach { FirebaseMessaging.getInstance().unsubscribeFromTopic(it) }
            FirebaseMessaging.getInstance().deleteToken()
        }
        pr.edit().clear().apply()
    }

    /** بعد كتابة رسالة: الخادم يقرأها ويحسب مستلميها بنفسه. لا ينتظر ولا يُفشل الإرسال. */
    fun notify(st: AuthState, path: String) {
        if (st.offline) return
        scope.launch { runCatching { Http.postJson("${Backend.WORKER}/push/notify", JSONObject().put("path", path), st.idToken, 15_000) } }
    }

    fun broadcast(st: AuthState, camp: String) {
        if (st.offline) return
        scope.launch { runCatching { Http.postJson("${Backend.WORKER}/push/notify", JSONObject().put("broadcast", true).put("camp", camp), st.idToken, 15_000) } }
    }
}

/** يستقبل رسائل FCM ويعرضها كإشعارات الرسائل نفسها (مجمّعة لكل محادثة، والنقر يفتح الرسائل). */
class PushService : FirebaseMessagingService() {
    override fun onMessageReceived(m: RemoteMessage) {
        val d = m.data
        if (d["type"] != "msg") return
        val id = d["path"].orEmpty().substringAfterLast('/').ifEmpty { m.messageId.orEmpty() }
        MsgNotifier.instant(this, id, d["title"].orEmpty().ifEmpty { "رسالة جديدة" }, d["body"].orEmpty(), d["thread"].orEmpty())
    }

    override fun onNewToken(token: String) {
        val ctx = applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            val st = runCatching { AuthRepo(SessionStore(ctx)).restore() }.getOrNull() ?: return@launch
            Push.register(ctx, st, force = true)
        }
    }
}
