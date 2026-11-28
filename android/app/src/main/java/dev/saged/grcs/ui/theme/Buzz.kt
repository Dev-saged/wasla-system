package dev.saged.grcs.ui.theme

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings

/** اهتزاز النجاح والخطأ: يحترم إعداد الاهتزاز وإعداد «إزالة الحركات»، ومتباعد لمنع التكرار أثناء الحفظ الجماعي. */
object Buzz {
    @Volatile private var last = 0L
    @Volatile var app: Context? = null

    private fun vib(c: Context): Vibrator? = if (Build.VERSION.SDK_INT >= 31) (c.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    else @Suppress("DEPRECATION") c.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator

    private fun fire(ctx: Context?, effect: Int) {
        val c = (ctx ?: app)?.applicationContext ?: return
        if (!UiPrefs.haptic) return
        if (runCatching { Settings.Global.getFloat(c.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)) return
        val now = System.currentTimeMillis()
        if (now - last < 700) return
        last = now
        runCatching { vib(c)?.vibrate(VibrationEffect.createPredefined(effect)) }
    }

    fun ok(ctx: Context? = null) = fire(ctx, VibrationEffect.EFFECT_CLICK)
    fun err(ctx: Context? = null) = fire(ctx, VibrationEffect.EFFECT_HEAVY_CLICK)
}
