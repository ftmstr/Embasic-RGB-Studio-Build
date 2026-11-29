package com.embasic.rgbstudio.animation

/** Synthetic metadata only; no actual device sources or user content. */
enum class MockSource { NOTIFICATION, BATTERY, MUSIC, TIMER }
enum class MockApp { CHAT, MAIL, OTHER }
enum class BatterySignal { CHARGING, FULL, LOW }
sealed class MockEvent(val source: MockSource, val elapsedMs: Long) {
    init { require(elapsedMs >= 0) }
    class Notification(val app: MockApp, at: Long): MockEvent(MockSource.NOTIFICATION, at)
    class Battery(val signal: BatterySignal, val percent: Int, at: Long): MockEvent(MockSource.BATTERY, at) {
        init { require(percent in 0..100); require(signal != BatterySignal.FULL || percent == 100); require(signal != BatterySignal.LOW || percent <= 20) }
    }
    class Music(val bass: Int, val mid: Int, val treble: Int, at: Long): MockEvent(MockSource.MUSIC, at) {
        init { require(listOf(bass,mid,treble).all { it in 0..100 }) }
    }
    class Timer(val minuteOfDay: Int, at: Long): MockEvent(MockSource.TIMER, at) { init { require(minuteOfDay in 0..1439) } }
}
data class MockConsent(val notification: Boolean=false,val battery: Boolean=false,val music: Boolean=false,val timer: Boolean=false) {
    fun allows(source: MockSource)=when(source){MockSource.NOTIFICATION->notification;MockSource.BATTERY->battery;MockSource.MUSIC->music;MockSource.TIMER->timer}
}
data class MockSafety(val foreground: Boolean=false,val userEnabled: Boolean=false,val batteryPercent: Int=100,val thermalOk: Boolean=false) {
    init { require(batteryPercent in 0..100) }
    val allows get()=foreground && userEnabled && batteryPercent>10 && thermalOk
}
data class MinuteWindow(val start: Int,val end: Int){
    init { require(start in 0..1439 && end in 0..1439 && start!=end) }
    fun contains(minute:Int):Boolean { require(minute in 0..1439);return if(start<end) minute in start until end else minute>=start||minute<end }
}
data class MockRule(val source: MockSource,val effect: EffectId,val enabled:Boolean=true,val app:MockApp?=null,val battery:BatterySignal?=null,val musicThreshold:Int?=null,val window:MinuteWindow?=null){
    init {
        require(EffectCatalog.get(effect).kind==EffectKind.STATIC_PALETTE)
        require(app==null||source==MockSource.NOTIFICATION)
        require(battery==null||source==MockSource.BATTERY)
        require(musicThreshold==null||source==MockSource.MUSIC&&musicThreshold in 0..100)
        require((window!=null)==(source==MockSource.TIMER))
    }
    fun matches(event:MockEvent):Boolean = enabled && source==event.source && when(event){
        is MockEvent.Notification->app==null||app==event.app
        is MockEvent.Battery->battery==null||battery==event.signal
        is MockEvent.Music->maxOf(event.bass,event.mid,event.treble)>=(musicThreshold?:0)
        is MockEvent.Timer->window?.contains(event.minuteOfDay)==true
    }
}
enum class MockOutcome { SAFETY_BLOCKED, NO_MATCH, SUGGESTION_ONLY }
data class MockDecision(val outcome:MockOutcome,val effect:EffectId?=null,val source:MockSource?=null){
    init { require((effect!=null)==(outcome==MockOutcome.SUGGESTION_ONLY));require((source!=null)==(effect!=null));require(effect==null||EffectCatalog.get(effect).kind==EffectKind.STATIC_PALETTE) }
    val physicalEnabled get()=false
    val autoplay get()=false
}
/** Pure one-shot decision: no IO, scheduling, retained event log, playback or hardware transport. */
object MockAutomation {
    const val MAX_BATCH=32
    const val MAX_RULES=32
    const val MAX_AGE_MS=5000L
    private fun priority(e:MockEvent)=when(e){is MockEvent.Battery->if(e.signal==BatterySignal.LOW) 0 else 2;is MockEvent.Notification->1;is MockEvent.Timer->3;is MockEvent.Music->4}
    fun decide(events:List<MockEvent>,rules:List<MockRule>,consent:MockConsent,safety:MockSafety,nowMs:Long):MockDecision {
        require(nowMs>=0 && events.size<=MAX_BATCH && rules.size<=MAX_RULES)
        if(!safety.allows) return MockDecision(MockOutcome.SAFETY_BLOCKED)
        val batch=boundedSnapshot(events, MAX_BATCH)
        val ruleSnapshot=boundedSnapshot(rules, MAX_RULES)
        if(batch.any{it is MockEvent.Battery && it.percent<=10 && it.elapsedMs<=nowMs && nowMs-it.elapsedMs<=MAX_AGE_MS})return MockDecision(MockOutcome.SAFETY_BLOCKED)
        val candidates=batch.withIndex().filter { (_,e)-> consent.allows(e.source)&&e.elapsedMs<=nowMs&&nowMs-e.elapsedMs<=MAX_AGE_MS }
            .sortedWith(compareBy<IndexedValue<MockEvent>>{priority(it.value)}.thenByDescending{it.value.elapsedMs}.thenBy{it.index})
        for((_,e) in candidates){val r=ruleSnapshot.firstOrNull{it.matches(e)}?:continue;return MockDecision(MockOutcome.SUGGESTION_ONLY,r.effect,e.source)}
        return MockDecision(MockOutcome.NO_MATCH)
    }
}
