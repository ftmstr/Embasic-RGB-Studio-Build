package com.embasic.rgbstudio.hardware

enum class Access { SIMULATION, UNSUPPORTED, PHYSICAL_UNVERIFIED }
enum class Outcome { SIMULATED, REJECTED, UNAVAILABLE }
data class Rgb(val red: Int, val green: Int, val blue: Int) {
    init { require(listOf(red, green, blue).all { it in 0..255 }) }
    companion object { val OFF = Rgb(0, 0, 0) }
}
data class Frame(val first: Rgb, val second: Rgb, val brightness: Int, val durationMs: Long) {
    init { require(brightness in 0..100); require(durationMs > 0) }
}
data class HardwareCapabilities(val access: Access, val independentRings: Boolean, val physicalVerified: Boolean = false)
interface RgbHardwareController {
    val capabilities: HardwareCapabilities
    fun apply(frame: Frame): Outcome
    fun stop(): Outcome
}
/** TUR001: deliberately no Android IPC, shell, root or persistent writes. */
class UnsupportedHardwareBackend : RgbHardwareController {
    override val capabilities = HardwareCapabilities(Access.UNSUPPORTED, false)
    override fun apply(frame: Frame) = Outcome.UNAVAILABLE
    override fun stop() = Outcome.UNAVAILABLE
}
/** Static, non-flashing simulation only; no Android hardware calls. */
class SimulationBackend : RgbHardwareController {
    override val capabilities = HardwareCapabilities(Access.SIMULATION, true)
    var current: Frame? = null
        private set
    override fun apply(frame: Frame): Outcome {
        current = frame
        return Outcome.SIMULATED
    }
    override fun stop(): Outcome { current = null; return Outcome.SIMULATED }
}
/** Conservative proposed probe envelope; not a certification of safe exposure. */
object ProbePolicy {
    const val MAX_BRIGHTNESS = 20
    const val MAX_DURATION_MS = 1000L
    fun allows(frame: Frame, permission: Boolean, deviceProfileVerified: Boolean, thermalOk: Boolean): Boolean =
        permission && deviceProfileVerified && thermalOk && frame.first == frame.second &&
        frame.brightness in 1..MAX_BRIGHTNESS && frame.durationMs in 1..MAX_DURATION_MS
}
