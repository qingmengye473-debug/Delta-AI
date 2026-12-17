package com.example.deltaai

/**
 * Persistable state for a transaction-hall scan session.
 * This core only tracks user-controlled session state; it does not read the game screen.
 */
enum class TradingScanSessionStatus { IDLE, RUNNING, PAUSED, FINISHED }

data class TradingScanSessionSnapshot(
    val sessionId: String? = null,
    val status: TradingScanSessionStatus = TradingScanSessionStatus.IDLE,
    val startedAtMs: Long? = null,
    val endedAtMs: Long? = null,
    val recordCount: Int = 0,
    val lastUpdatedAtMs: Long = 0L
) {
    init {
        require(recordCount >= 0) { "记录数量不能为负数" }
        when (status) {
            TradingScanSessionStatus.IDLE -> require(sessionId == null && startedAtMs == null && endedAtMs == null)
            TradingScanSessionStatus.RUNNING, TradingScanSessionStatus.PAUSED ->
                require(!sessionId.isNullOrBlank() && startedAtMs != null && endedAtMs == null)
            TradingScanSessionStatus.FINISHED ->
                require(!sessionId.isNullOrBlank() && startedAtMs != null && endedAtMs != null && endedAtMs >= startedAtMs)
        }
    }

    companion object {
        val IDLE = TradingScanSessionSnapshot()
    }
}


/** Small deterministic state machine; persistence is intentionally supplied by the caller. */
class TradingScanSessionMachine(initial: TradingScanSessionSnapshot = TradingScanSessionSnapshot.IDLE) {
    var snapshot: TradingScanSessionSnapshot = initial
        private set


    fun start(sessionId: String, nowMs: Long): Boolean {
        if (snapshot.status != TradingScanSessionStatus.IDLE && snapshot.status != TradingScanSessionStatus.FINISHED) return false
        if (sessionId.isBlank()) return false
        snapshot = TradingScanSessionSnapshot(
            sessionId = sessionId.trim(),
            status = TradingScanSessionStatus.RUNNING,
            startedAtMs = nowMs,
            recordCount = 0,
            lastUpdatedAtMs = nowMs
        )
        return true
    }


    fun pause(nowMs: Long): Boolean {
        if (snapshot.status != TradingScanSessionStatus.RUNNING) return false
        snapshot = snapshot.copy(status = TradingScanSessionStatus.PAUSED, lastUpdatedAtMs = monotonicTime(nowMs))
        return true
    }


    fun resume(nowMs: Long): Boolean {
        if (snapshot.status != TradingScanSessionStatus.PAUSED) return false
        snapshot = snapshot.copy(status = TradingScanSessionStatus.RUNNING, lastUpdatedAtMs = monotonicTime(nowMs))
        return true
    }


    fun finish(nowMs: Long): Boolean {
        if (snapshot.status != TradingScanSessionStatus.RUNNING && snapshot.status != TradingScanSessionStatus.PAUSED) return false
        val start = snapshot.startedAtMs ?: return false
        val end = maxOf(nowMs, start, snapshot.lastUpdatedAtMs)
        snapshot = snapshot.copy(status = TradingScanSessionStatus.FINISHED, endedAtMs = end, lastUpdatedAtMs = end)
        return true
    }


    fun addRecord(nowMs: Long): Boolean {
        if (snapshot.status != TradingScanSessionStatus.RUNNING) return false
        snapshot = snapshot.copy(recordCount = snapshot.recordCount + 1, lastUpdatedAtMs = monotonicTime(nowMs))
        return true
    }


    private fun monotonicTime(nowMs: Long): Long = maxOf(nowMs, snapshot.lastUpdatedAtMs)
}
