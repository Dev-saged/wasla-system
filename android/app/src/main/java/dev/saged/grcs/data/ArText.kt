package dev.saged.grcs.data

import org.json.JSONObject
import java.util.Calendar
import java.util.Locale

/** صياغة الأعداد والأعمار بالعربية الصحيحة: مفرد، مثنى، جمع (3-10)، ثم تمييز مفرد. */
object ArText {
    fun count(n: Int, one: String, two: String, few: String, many: String): String = when {
        n == 1 -> one
        n == 2 -> two
        n % 100 in 3..10 -> "${num(n)} $few"
        else -> "${num(n)} $many"
    }

    fun num(n: Int): String = String.format(Locale.US, "%,d", n)
    fun camps(n: Int) = count(n, "مخيم واحد", "مخيمان", "مخيمات", "مخيماً")
    fun days(n: Int) = count(n, "يوم", "يومين", "أيام", "يوماً")
    fun records(n: Int) = count(n, "سجل واحد", "سجلان", "سجلات", "سجلاً")
    fun families(n: Int) = count(n, "أسرة واحدة", "أسرتان", "أسر", "أسرة")
    fun edits(n: Int) = count(n, "تعديل واحد", "تعديلان", "تعديلات", "تعديلاً")
    fun years(n: Int) = if (n == 0) "أقل من سنة" else count(n, "سنة", "سنتان", "سنوات", "سنة")

    /** عمر الفرد نصاً: الرضيع بالأشهر، وغيره بالسنوات؛ null إن كان العمر مجهولاً. */
    fun age(p: JSONObject, now: Calendar = Calendar.getInstance()): String? {
        val a = Stats.ageOf(p) ?: return null
        if (a > 0) return years(a)
        val (y, m, d) = Regex("""^(\d{4})-(\d{1,2})-(\d{1,2})""").find(p.optString("birthDate"))?.destructured ?: return "أقل من سنة"
        var months = (now.get(Calendar.YEAR) - y.toInt()) * 12 + now.get(Calendar.MONTH) + 1 - m.toInt()
        if (now.get(Calendar.DAY_OF_MONTH) < d.toInt()) months--
        return if (months <= 0) "أقل من شهر" else count(months, "شهر", "شهران", "أشهر", "شهراً")
    }
}
