package dev.saged.grcs.data

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * سجل الأعطال على الهاتف: أي إغلاق مفاجئ يُكتب (الوقت، الإصدار، الخيط، أثر الاستدعاء) قبل أن يُغلق التطبيق،
 * وعند الفتح التالي يُعرض إشعار بأن البيانات محفوظة مع زر لنسخ التفاصيل وإرسالها للمطور. آخر 5 أعطال فقط.
 */
object CrashLog {
    private const val FILE = "crash.log"
    private const val SEP = "\n===\n"
    private const val PREFS = "grcs_crash"

    fun install(ctx: Context) {
        val app = ctx.applicationContext
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching { write(app, t, e) }
            prev?.uncaughtException(t, e)
        }
    }

    private fun write(ctx: Context, t: Thread, e: Throwable) {
        val ver = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "?"
        val now = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val entry = "$now · v$ver · ${android.os.Build.MODEL} · Android ${android.os.Build.VERSION.RELEASE} · ${t.name}\n" + e.stackTraceToString().take(6000)
        val f = File(ctx.filesDir, FILE)
        val old = runCatching { f.readText().split(SEP).filter { it.isNotBlank() } }.getOrDefault(emptyList())
        f.writeText((listOf(entry) + old).take(5).joinToString(SEP))
        // commit لأن العملية ستنتهي حالاً
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("unseen", true).commit()
    }

    /** آخر عطل لم يُعرض بعد على المستخدم، أو null. */
    fun unseen(ctx: Context): String? {
        if (!ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("unseen", false)) return null
        return all(ctx).firstOrNull()
    }

    fun markSeen(ctx: Context) { ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("unseen", false).apply() }

    fun all(ctx: Context): List<String> = runCatching { File(ctx.filesDir, FILE).readText().split(SEP).filter { it.isNotBlank() } }.getOrDefault(emptyList())
}
