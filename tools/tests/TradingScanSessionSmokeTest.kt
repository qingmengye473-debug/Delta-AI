package com.example.deltaai

fun main() {
    var checks = 0
    fun checkThat(value: Boolean, label: String) {
        check(value) { "FAILED: $label" }
        checks++
    }

    val machine = TradingScanSessionMachine()
    checkThat(machine.snapshot.status == TradingScanSessionStatus.IDLE, "initial idle")
    checkThat(!machine.pause(10), "cannot pause idle")
    checkThat(!machine.addRecord(10), "cannot add before start")
    checkThat(machine.start("session-1", 100), "start session")
    checkThat(!machine.start("session-2", 101), "cannot start duplicate active session")
    checkThat(machine.addRecord(105), "record while running")
    checkThat(machine.addRecord(104), "record count accepts timestamp and clamps update time")
    checkThat(machine.snapshot.recordCount == 2, "count increments")
    checkThat(machine.snapshot.lastUpdatedAtMs == 105L, "updated timestamp monotonic")
    checkThat(machine.pause(110), "pause active session")
    checkThat(!machine.addRecord(111), "paused session rejects records")
    checkThat(!machine.pause(111), "cannot pause twice")
    checkThat(machine.resume(120), "resume paused session")
    checkThat(machine.snapshot.lastUpdatedAtMs == 120L, "resume timestamp")
    checkThat(machine.finish(119), "finish active session clamps end time")
    checkThat(machine.snapshot.status == TradingScanSessionStatus.FINISHED, "finished status")
    checkThat(machine.snapshot.endedAtMs == 120L, "end timestamp not before last update")
    checkThat(!machine.resume(130), "finished session cannot resume")
    checkThat(machine.start("session-3", 200), "start new after finish")
    checkThat(machine.snapshot.recordCount == 0, "new session resets count")
    checkThat(machine.snapshot.sessionId == "session-3", "new id replaces old")

    val prefs = TradingScanSessionPreferences(android.content.Context())
    prefs.save(machine.snapshot)
    checkThat(prefs.load() == machine.snapshot, "persist and restore running session")
    machine.pause(210)
    prefs.save(machine.snapshot)
    checkThat(prefs.load().status == TradingScanSessionStatus.PAUSED, "persist paused state")
    machine.finish(220)
    prefs.save(machine.snapshot)
    checkThat(prefs.load() == machine.snapshot, "persist finished session")
    prefs.clear()
    checkThat(prefs.load() == TradingScanSessionSnapshot.IDLE, "clear saved session")
    println("TradingScanSession smoke tests PASSED: $checks checks.")
}
