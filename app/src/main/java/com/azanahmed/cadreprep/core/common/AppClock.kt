package com.azanahmed.cadreprep.core.common

import android.content.Context
import android.provider.Settings

interface AppClock {
    fun nowEpochMs(): Long
    fun elapsedRealtimeMs(): Long
    fun bootCount(): Int = -1
}

class SystemAppClock(
    private val context: Context? = null,
) : AppClock {
    override fun nowEpochMs(): Long = System.currentTimeMillis()
    override fun elapsedRealtimeMs(): Long = android.os.SystemClock.elapsedRealtime()
    override fun bootCount(): Int {
        val appContext = context ?: return -1
        return runCatching {
            Settings.Global.getInt(appContext.contentResolver, Settings.Global.BOOT_COUNT, -1)
        }.getOrDefault(-1)
    }
}
