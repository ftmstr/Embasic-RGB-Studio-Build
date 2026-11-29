package com.embasic.rgbstudio.animation

import com.embasic.rgbstudio.hardware.*
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.CountDownLatch
import java.util.Random

private class Oversize<T>: AbstractList<T>() {
    override val size = Int.MAX_VALUE
    override fun get(index:Int):T = error("oversized input was traversed")
}
fun main() {
    var n=0
    fun t(name:String, f:()->Unit){f();n++;println("PASS T9 $name")}
    fun reject(f:()->Unit){check(runCatching(f).exceptionOrNull() is IllegalArgumentException)}
    val rings=DualRings(Ring(Rgb(255,0,0),20),Ring(Rgb(0,0,255),20))
    val tile=TimelineTile(rings,500);val draft=TimelineDraft("Audit",listOf(tile));val queue=CommandQueue(listOf(Step(rings,500)))
    val safety=SafetyInput(true,true,true,true)
    t("queue rejects oversize before traversal"){reject{CommandQueue(Oversize())}}
    t("timeline rejects oversize before traversal"){reject{TimelineDraft("Audit",Oversize())}}
    t("favorites reject oversize before traversal"){reject{TimelineFavorites(Oversize())}}
    t("Morse rejects oversize before traversal"){reject{MorseTimeline(Oversize())}}
    t("storyboard rejects oversize before traversal"){reject{SignalStoryboard(SignalId.BEACON,Oversize())}}
    t("effect rejects oversize before traversal"){reject{EffectSpec(EffectId.FIRE,EffectCategory.NATURE,"A","B",EffectKind.STATIC_PALETTE,Oversize())}}
    t("bounded snapshot immutable"){val input=mutableListOf(1,2);val copy=boundedSnapshot(input,2);input.clear();check(copy==listOf(1,2));check(runCatching{(copy as MutableList).clear()}.isFailure)}
    t("bounded snapshot rejects extra iterator elements"){val liar=object:AbstractList<Int>(){override val size=1;override fun get(index:Int)=1;override fun iterator()=listOf(1,2,3).iterator()};reject{boundedSnapshot(liar,2)}}
    t("maximum duration exact"){check(CommandQueue(List(6){Step(rings,10000)}).durationMs==60000L)}
    t("maximum timeline exact"){check(TimelineDraft("Max",List(64){tile}).totalMs==32000)}
    t("clock rollback near signed minimum"){var ns=Long.MIN_VALUE+100;val e=SimulationEngine{ns};val k=e.start(queue,safety)!!;ns--;check(e.tick(k,safety).state==EngineState.CLOCK_ERROR)}
    t("clock huge forward gap clears"){var ns=0L;val e=SimulationEngine{ns};val k=e.start(queue,safety)!!;ns=Long.MAX_VALUE;check(e.tick(k,safety).rings==DualRings.OFF)}
    t("clock ambiguous half range fails closed"){var ns=0L;val e=SimulationEngine{ns};val k=e.start(queue,safety)!!;ns=Long.MIN_VALUE;check(e.tick(k,safety).state==EngineState.CLOCK_ERROR)}
    t("clock exception clears after valid tick"){var broken=false;val e=SimulationEngine{if(broken) error("injected clock failure") else 0L};val k=e.start(queue,safety)!!;e.tick(k,safety);broken=true;check(e.tick(k,safety)==EngineSnapshot(EngineState.CLOCK_ERROR,DualRings.OFF,0))}
    t("repeated cancel and stale ticks remain off"){val e=SimulationEngine{0};val k=e.start(queue,safety)!!;e.cancel(k);repeat(1000){check(e.tick(k,safety).rings==DualRings.OFF);e.cancel(k)}}
    t("concurrent revocation clears session"){val e=SimulationEngine{0};val k=e.start(queue,safety)!!;val pool=Executors.newFixedThreadPool(4);val gate=CountDownLatch(1);try{val jobs=List(16){i->pool.submit{gate.await();repeat(100){e.tick(k,if(i==0)SafetyInput.DENY else safety)}}};gate.countDown();jobs.forEach{it.get(5,TimeUnit.SECONDS)};check(e.snapshot().state==EngineState.SAFETY_STOP&&e.snapshot().rings==DualRings.OFF)}finally{pool.shutdownNow()}}
    t("no stale ticket resurrects restarted session"){val e=SimulationEngine{0};val k=e.start(queue,safety)!!;e.cancel(k);val next=e.start(queue,safety)!!;e.cancel(k);check(next!=k&&e.snapshot().state==EngineState.RUNNING);e.emergencyStop();check(e.snapshot().rings==DualRings.OFF)}
    t("all RGB channel values format roundtrip"){for(i in 0..255)for(c in listOf(Rgb(i,0,0),Rgb(0,i,0),Rgb(0,0,i),Rgb(i,i,i))){check(ColorMath.parseHex(ColorMath.hex(c))==c)}}
    t("random RGB roundtrip 10000"){val r=Random(9);repeat(10000){val c=Rgb(r.nextInt(256),r.nextInt(256),r.nextInt(256));check(ColorMath.parseHex(ColorMath.hex(c))==c);check(ColorMath.rgb(ColorMath.hsv(c))==c)}}
    t("catalog ordinal invariant"){check(EffectId.values().all{EffectCatalog.get(it).id==it});check(EffectCatalog.all().groupingBy{it.kind}.eachCount()==mapOf(EffectKind.STATIC_PALETTE to 30,EffectKind.SYMBOLIC_ONLY to 2,EffectKind.DEFERRED to 8))}
    val bytes=ErsCodec.encode(draft).toByteArray()
    t("ERS size cap before decode"){reject{ErsCodec.decode(ByteArray(ErsCodec.MAX_BYTES+1))}}
    t("ERS every truncated prefix rejected"){for(i in bytes.indices){check(runCatching{ErsCodec.decode(bytes.copyOf(i))}.isFailure)}}
    t("ERS trailing data rejected"){reject{ErsCodec.decode(bytes+byteArrayOf(0))}}
    t("ERS invalid UTF8 rejected"){check(runCatching{ErsCodec.decode(byteArrayOf(0xc3.toByte(),0x28))}.isFailure)}
    t("ERS deterministic malformed bytes 2000"){val r=Random(19);repeat(2000){val b=ByteArray(1+r.nextInt(256));r.nextBytes(b);b[0]=0;check(runCatching{ErsCodec.decode(b)}.isFailure)}}
    t("ERS maximum tile roundtrip"){val d=TimelineDraft("Maximum",List(64){tile});check(ErsCodec.decode(ErsCodec.encode(d).toByteArray())==d)}
    t("ERS malformed import leaves old draft intact"){val h=TimelineHistory(draft);check(runCatching{h.edit(ErsCodec.decode(byteArrayOf(0)))}.isFailure);check(h.draft==draft&&!h.canUndo)}
    t("undo storage bounded after 200 edits"){var h=TimelineHistory(draft);repeat(200){h=h.edit(draft.rename("Name $it"))};var count=0;while(h.canUndo){h=h.undo();count++};check(count==32)}
    val event=MockEvent.Notification(MockApp.CHAT,0);val rule=MockRule(MockSource.NOTIFICATION,EffectId.FOREST);val consent=MockConsent(notification=true);val ok=MockSafety(true,true,80,true)
    t("automation oversized event list rejected"){reject{MockAutomation.decide(Oversize(),listOf(rule),consent,ok,0)}}
    t("automation oversized rule list rejected"){reject{MockAutomation.decide(listOf(event),Oversize(),consent,ok,0)}}
    t("automation clock max exact boundary"){val e=MockEvent.Notification(MockApp.CHAT,Long.MAX_VALUE-5000);check(MockAutomation.decide(listOf(e),listOf(rule),consent,ok,Long.MAX_VALUE).effect==EffectId.FOREST)}
    t("automation critical veto survives denied source"){val critical=MockEvent.Battery(BatterySignal.LOW,10,0);check(MockAutomation.decide(listOf(event,critical),listOf(rule),consent,ok,0).outcome==MockOutcome.SAFETY_BLOCKED)}
    t("automation revocation never starts playback"){repeat(1000){val a=MockAutomation.decide(listOf(event),listOf(rule),consent,ok,0);val b=MockAutomation.decide(listOf(event),listOf(rule),MockConsent(),ok,0);check(!a.autoplay&&!a.physicalEnabled&&b.effect==null)}}
    t("physical probe remains transport disabled with all evidence"){val s=DiagnosticSnapshot(DeviceMatch.TARGET_CANDIDATE,Privilege.ADB_AUTHORIZED,BinderState.PRESENT_UNVERIFIED);val frame=Frame(Rgb(255,0,0),Rgb(255,0,0),20,1000);check(ProbeBlock.TRANSPORT_DISABLED in StaticProbeGate.blockers(s,frame,true,true,ProbeEvidence(true,true,true,true,true)))}
    println("T9 PASS $n")
}
