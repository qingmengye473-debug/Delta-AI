package com.example.deltaai

/** Android preference adapter for restoring session state across app restarts. */
class TradingScanSessionPreferences(context: android.content.Context) {
    private val prefs = context.applicationContext.getSharedPreferences("delta_ai_trade_scan_session_v02", android.content.Context.MODE_PRIVATE)

    fun load(): TradingScanSessionSnapshot {
        val rawStatus = prefs.getString(KEY_STATUS, TradingScanSessionStatus.IDLE.name) ?: TradingScanSessionStatus.IDLE.name
        val status = runCatching { TradingScanSessionStatus.valueOf(rawStatus) }.getOrDefault(TradingScanSessionStatus.IDLE)
        if (status == TradingScanSessionStatus.IDLE) return TradingScanSessionSnapshot.IDLE
        val sessionId = prefs.getString(KEY_SESSION_ID, null)
        val startedAt = if (prefs.contains(KEY_STARTED_AT)) prefs.getLong(KEY_STARTED_AT, 0L) else null
        val endedAt = if (prefs.contains(KEY_ENDED_AT)) prefs.getLong(KEY_ENDED_AT, 0L) else null
        val count = prefs.getInt(KEY_RECORD_COUNT, 0).coerceAtLeast(0)
        val updated = prefs.getLong(KEY_UPDATED_AT, startedAt ?: 0L)
        return runCatching {
            TradingScanSessionSnapshot(sessionId, status, startedAt, endedAt, count, updated)
        }.getOrDefault(TradingScanSessionSnapshot.IDLE)
    }

    fun save(snapshot: TradingScanSessionSnapshot) {
        prefs.edit().apply {
            putString(KEY_STATUS, snapshot.status.name)
            putInt(KEY_RECORD_COUNT, snapshot.recordCount)
            putLong(KEY_UPDATED_AT, snapshot.lastUpdatedAtMs)
            if (snapshot.sessionId == null) remove(KEY_SESSION_ID) else putString(KEY_SESSION_ID, snapshot.sessionId)
            if (snapshot.startedAtMs == null) remove(KEY_STARTED_AT) else putLong(KEY_STARTED_AT, snapshot.startedAtMs)
            if (snapshot.endedAtMs == null) remove(KEY_ENDED_AT) else putLong(KEY_ENDED_AT, snapshot.endedAtMs)
        }.apply()
    }

    fun clear() = prefs.edit().clear().apply()


    private companion object {
        const val KEY_SESSION_ID = "session_id"
        const val KEY_STATUS = "status"
        const val KEY_STARTED_AT = "started_at_ms"
        const val KEY_ENDED_AT = "ended_at_ms"
        const val KEY_RECORD_COUNT = "record_count"
        const val KEY_UPDATED_AT = "last_updated_at_ms"
    }
}
