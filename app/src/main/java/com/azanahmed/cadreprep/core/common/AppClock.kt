package com.azanahmed.cadreprep.core.common

interface AppClock {
    fun nowEpochMs(): Long
    fun elapsedRealtimeMs(): Long
}

class SystemAppClock : AppClock {
    override fun nowEpochMs(): Long = System.currentTimeMillis()
    override fun elapsedRealtimeMs(): Long = android.os.SystemClock.elapsedRealtime()
}
