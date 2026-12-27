package dev.saged.grcs

import android.app.Application
import dev.saged.grcs.data.CrashLog

/** يُثبَّت سجل الأعطال قبل أي شاشة أو عامل خلفي. */
class GrcsApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
    }
}
