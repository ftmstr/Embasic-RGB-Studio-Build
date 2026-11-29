package com.embasic.rgbstudio.animation

import com.embasic.rgbstudio.hardware.Rgb
import kotlin.math.*

/** Original implementation. These values describe simulation, not measured LED output. */
data class Hsv(val hue: Double, val saturation: Double, val value: Double) {
    init { require(hue.isFinite() && saturation.isFinite() && value.isFinite()); require(hue >= 0 && hue < 360 && saturation in 0.0..1.0 && value in 0.0..1.0) }
}
object ColorMath {
    private val hexPattern=Regex("#[0-9A-Fa-f]{6}")
    private const val HEX="0123456789ABCDEF"
    fun parseHex(value: String): Rgb {
        require(hexPattern.matches(value))
        return Rgb(value.substring(1,3).toInt(16),value.substring(3,5).toInt(16),value.substring(5,7).toInt(16))
    }
    fun hex(rgb: Rgb): String = String(charArrayOf('#', HEX[rgb.red ushr 4], HEX[rgb.red and 15], HEX[rgb.green ushr 4], HEX[rgb.green and 15], HEX[rgb.blue ushr 4], HEX[rgb.blue and 15]))
    fun hsv(rgb: Rgb): Hsv {
        val r=rgb.red/255.0; val g=rgb.green/255.0; val b=rgb.blue/255.0
        val hi=maxOf(r,g,b); val lo=minOf(r,g,b); val d=hi-lo
        val h=when { d==0.0 -> 0.0; hi==r -> 60*((g-b)/d); hi==g -> 60*((b-r)/d+2); else -> 60*((r-g)/d+4) }
        return Hsv((h+360)%360,if(hi==0.0) 0.0 else d/hi,hi)
    }
    fun rgb(hsv: Hsv): Rgb {
        val c=hsv.value*hsv.saturation; val h=hsv.hue/60; val x=c*(1-abs(h%2-1)); val m=hsv.value-c
        val (r,g,b)=when(h.toInt()) { 0->Triple(c,x,0.0); 1->Triple(x,c,0.0); 2->Triple(0.0,c,x); 3->Triple(0.0,x,c); 4->Triple(x,0.0,c); else->Triple(c,0.0,x) }
        fun channel(v: Double) = ((v+m)*255).roundToInt().coerceIn(0,255)
        return Rgb(channel(r),channel(g),channel(b))
    }
    /** Channel scaling, not perceptual or calibrated physical brightness. */
    fun dim(rgb: Rgb, percent: Int): Rgb {
        require(percent in 0..100)
        fun scale(v: Int)=(v*percent+50)/100
        return Rgb(scale(rgb.red),scale(rgb.green),scale(rgb.blue))
    }
    fun blend(from: Rgb,to: Rgb,fraction: Double): Rgb {
        require(fraction.isFinite() && fraction in 0.0..1.0)
        fun c(a: Int,b: Int)=(a+(b-a)*fraction).roundToInt()
        return Rgb(c(from.red,to.red),c(from.green,to.green),c(from.blue,to.blue))
    }
}
data class Ring(val color: Rgb, val brightness: Int) {
    init { require(brightness in 0..100) }
    fun output() = ColorMath.dim(color,brightness)
    companion object { val OFF=Ring(Rgb.OFF,0) }
}
data class DualRings(val first: Ring,val second: Ring) {
    companion object { val OFF=DualRings(Ring.OFF,Ring.OFF) }
}
data class Step(val rings: DualRings, val durationMs: Long) {
    init { require(durationMs in 500..10_000) }
}
/** Finite queue; defensive copy; no overflow-prone untrusted duration arithmetic. */
class CommandQueue(steps: List<Step>) {
    companion object { const val MAX_STEPS=64; const val MAX_DURATION_MS=60_000L }
    private val frames=boundedSnapshot(steps, MAX_STEPS)
    init { require(frames.size in 1..MAX_STEPS); require(frames.sumOf { it.durationMs } <= MAX_DURATION_MS) }
    val size get()=frames.size
    val durationMs=frames.sumOf { it.durationMs }
    private val ends=frames.runningFold(0L){ total, step -> total+step.durationMs }.drop(1)
    internal fun at(elapsedMs: Long): Step? {
        if(elapsedMs<0 || elapsedMs>=durationMs) return null
        return frames[ends.indexOfFirst { elapsedMs<it }]
    }
}
fun interface MonotonicClock { fun nowNanos(): Long }
object SystemMonotonicClock: MonotonicClock { override fun nowNanos()=System.nanoTime() }
data class SafetyInput(val foreground: Boolean, val thermalOk: Boolean, val batteryOk: Boolean, val userEnabled: Boolean) {
    fun allowed()=foreground && thermalOk && batteryOk && userEnabled
    companion object { val DENY=SafetyInput(false,false,false,false) }
}
enum class EngineState { IDLE, RUNNING, COMPLETED, CANCELLED, SAFETY_STOP, CLOCK_ERROR }
data class EngineSnapshot(val state: EngineState,val rings: DualRings,val remainingMs: Long) {
    val physicalVerified: Boolean get()=false
}
/** Pull scheduler only. No worker, callbacks, Android IPC, or injected hardware backend. All state under one lock.
 * Each tick calculates the current frame from the monotonic start; missed frames are never replayed.
 * Consumers must tick while foreground; a snapshot alone is not a watchdog. No flashing UI is wired. */
class SimulationEngine(private val clock: MonotonicClock=SystemMonotonicClock) {
    private var queue: CommandQueue?=null
    private var started=0L
    private var last=0L
    private var token=0L
    private var state=EngineState.IDLE
    private var rings=DualRings.OFF
    private var remaining=0L
    private fun clear(next: EngineState) { queue=null; rings=DualRings.OFF; remaining=0; state=next }
    @Synchronized fun start(commands: CommandQueue,safety: SafetyInput): Long? {
        // Do not silently replace an active job. Cancel it first.
        if(!safety.allowed()) { clear(EngineState.SAFETY_STOP); return null }
        if(queue!=null || token==Long.MAX_VALUE) return null
        val now=try { clock.nowNanos() } catch(_:Exception) { clear(EngineState.CLOCK_ERROR); return null }
        token++; started=now; last=now; queue=commands; state=EngineState.RUNNING
        rings=commands.at(0)!!.rings; remaining=commands.durationMs
        return token
    }
    @Synchronized fun tick(ticket: Long,safety: SafetyInput): EngineSnapshot {
        if(queue==null) return snapshot()
        // Safety loss applies globally, including calls carrying stale tickets.
        if(!safety.allowed()) { clear(EngineState.SAFETY_STOP); return snapshot() }
        if(ticket!=token) return snapshot()
        val now=try { clock.nowNanos() } catch(_:Exception) { clear(EngineState.CLOCK_ERROR); return snapshot() }
        val delta=now-last; val elapsed=now-started
        if(delta<0 || elapsed<0) { clear(EngineState.CLOCK_ERROR); return snapshot() }
        last=now
        val ms=elapsed/1_000_000L
        val active=queue!!
        val step=active.at(ms)
        if(step==null) clear(EngineState.COMPLETED) else { rings=step.rings; remaining=active.durationMs-ms }
        return snapshot()
    }
    @Synchronized fun cancel(ticket: Long): EngineSnapshot { if(queue!=null && ticket==token) clear(EngineState.CANCELLED); return snapshot() }
    @Synchronized fun emergencyStop(): EngineSnapshot { clear(EngineState.CANCELLED); return snapshot() }
    @Synchronized fun snapshot()=EngineSnapshot(state,rings,remaining)
}
