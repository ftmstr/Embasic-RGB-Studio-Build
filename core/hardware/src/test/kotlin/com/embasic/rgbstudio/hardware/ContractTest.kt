package com.embasic.rgbstudio.hardware

fun main() {
    var count = 0
    fun test(name: String, body: () -> Unit) { body(); count++; println("PASS $name") }
    val a = Rgb(0, 0, 255); val b = Rgb(255, 0, 0)
    val valid = Frame(a, a, 20, 1000)
    test("invalid RGB rejected") { check(runCatching { Rgb(-1, 0, 0) }.isFailure) }
    test("invalid brightness rejected") { check(runCatching { Frame(a, b, 101, 100) }.isFailure) }
    test("invalid duration rejected") { check(runCatching { Frame(a, b, 20, 0) }.isFailure) }
    test("unsupported apply unavailable") { check(UnsupportedHardwareBackend().apply(valid) == Outcome.UNAVAILABLE) }
    test("unsupported stop not falsely confirmed") { check(UnsupportedHardwareBackend().stop() == Outcome.UNAVAILABLE) }
    test("simulation not physical") { check(!SimulationBackend().capabilities.physicalVerified) }
    test("simulation static state and stop") { val s = SimulationBackend(); check(s.apply(Frame(a,b,10,1000)) == Outcome.SIMULATED); check(s.current?.second == b); s.stop(); check(s.current == null) }
    test("probe allowed only inside envelope") { check(ProbePolicy.allows(valid, true, true, true)) }
    test("permission denied") { check(!ProbePolicy.allows(valid, false, true, true)) }
    test("unknown device profile denied") { check(!ProbePolicy.allows(valid, true, false, true)) }
    test("thermal unavailable or unsafe denied") { check(!ProbePolicy.allows(valid, true, true, false)) }
    test("independent colors denied in initial probe") { check(!ProbePolicy.allows(valid.copy(second=b), true, true, true)) }
    test("excess brightness denied") { check(!ProbePolicy.allows(valid.copy(brightness=21), true, true, true)) }
    test("excess duration denied") { check(!ProbePolicy.allows(valid.copy(durationMs=1001), true, true, true)) }
    println("TOTAL $count PASS; JVM ONLY")
}
