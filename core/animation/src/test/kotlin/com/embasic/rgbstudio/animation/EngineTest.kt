package com.embasic.rgbstudio.animation
import com.embasic.rgbstudio.hardware.Rgb
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
private class FakeClock(var ns: Long=0): MonotonicClock { var broken=false; override fun nowNanos(): Long { if(broken) error("clock unavailable"); return ns }; fun ms(n: Long){ns=n*1_000_000} }
fun main(){
 var count=0
 fun t(name:String,body:()->Unit){body();count++;println("PASS $name")}
 fun rejected(body:()->Unit){check(runCatching(body).isFailure)}
 val red=Rgb(255,0,0); val blue=Rgb(0,0,255); val white=Rgb(255,255,255)
 val a=DualRings(Ring(red,50),Ring(blue,20)); val b=DualRings(Ring(blue,25),Ring(white,75))
 val queue=CommandQueue(listOf(Step(a,500),Step(b,1000))); val safe=SafetyInput(true,true,true,true)
 fun started():Triple<FakeClock,SimulationEngine,Long>{val c=FakeClock();val e=SimulationEngine(c);return Triple(c,e,e.start(queue,safe)!!)}
 t("HEX strict parse and format"){check(ColorMath.parseHex("#ff00aB")==Rgb(255,0,171));check(ColorMath.hex(Rgb(0,3,255))=="#0003FF")}
 t("HEX malformed strings rejected"){for(s in listOf("#FFF","FF0000","#GG0000","#FF000000"," #FF0000","#FF0000\n"))rejected{ColorMath.parseHex(s)}}
 t("HSV primary colors"){check(ColorMath.hsv(red)==Hsv(0.0,1.0,1.0));check(ColorMath.hsv(blue)==Hsv(240.0,1.0,1.0));check(ColorMath.rgb(Hsv(120.0,1.0,1.0))==Rgb(0,255,0))}
 t("HSV grayscale black white"){check(ColorMath.hsv(Rgb.OFF)==Hsv(0.0,0.0,0.0));check(ColorMath.hsv(white)==Hsv(0.0,0.0,1.0));check(ColorMath.rgb(Hsv(212.0,0.0,0.5))==Rgb(128,128,128))}
 t("HSV rejects NaN infinity invalid ranges"){for(h in listOf(Double.NaN,Double.POSITIVE_INFINITY,-1.0,360.0))rejected{Hsv(h,1.0,1.0)};rejected{Hsv(0.0,1.1,0.0)};rejected{Hsv(0.0,0.5,-0.1)}}
 t("RGB HSV round trip grid 5832 colors"){for(r in 0..255 step 15)for(g in 0..255 step 15)for(bl in 0..255 step 15){val c=Rgb(r,g,bl);check(ColorMath.rgb(ColorMath.hsv(c))==c)}}
 t("brightness endpoints and rounding"){check(ColorMath.dim(white,0)==Rgb.OFF);check(ColorMath.dim(white,100)==white);check(ColorMath.dim(red,50)==Rgb(128,0,0));check(ColorMath.dim(Rgb(1,2,3),50)==Rgb(1,1,2))}
 t("invalid brightness rejected"){rejected{Ring(red,-1)};rejected{ColorMath.dim(red,101)}}
 t("independent ring brightness"){check(a.first.output()==Rgb(128,0,0));check(a.second.output()==Rgb(0,0,51))}
 t("blend endpoints midpoint"){check(ColorMath.blend(red,blue,0.0)==red);check(ColorMath.blend(red,blue,1.0)==blue);check(ColorMath.blend(red,blue,0.5)==Rgb(128,0,128))}
 t("invalid blend fraction"){for(v in listOf(Double.NaN,-0.01,1.01))rejected{ColorMath.blend(red,blue,v)}}
 t("queue empty and oversize rejected"){rejected{CommandQueue(emptyList())};rejected{CommandQueue(List(65){Step(a,500)})}}
 t("step duration bounds"){for(v in listOf(-1L,0L,499L,10_001L,Long.MAX_VALUE))rejected{Step(a,v)};check(Step(a,500).durationMs==500L)}
 t("queue total duration capped"){check(CommandQueue(List(6){Step(a,10_000)}).durationMs==60_000L);rejected{CommandQueue(List(7){Step(a,10_000)})}}
 t("queue defensive copy"){val s=mutableListOf(Step(a,500));val q=CommandQueue(s);s.clear();check(q.size==1&&q.at(0)?.rings==a)}
 t("queue boundaries"){check(queue.at(-1)==null);check(queue.at(499)?.rings==a);check(queue.at(500)?.rings==b);check(queue.at(1499)?.rings==b);check(queue.at(1500)==null)}
 t("idle state off"){val e=SimulationEngine(FakeClock());check(e.snapshot()==EngineSnapshot(EngineState.IDLE,DualRings.OFF,0));check(!e.snapshot().physicalVerified)}
 t("start independent rings"){val (_,e,_)=started();check(e.snapshot().rings==a);check(e.snapshot().remainingMs==1500L)}
 t("no implicit replacement"){val (_,e,_)=started();check(e.start(queue,safe)==null);check(e.snapshot().state==EngineState.RUNNING)}
 t("monotonic boundary update"){val(c,e,k)=started();c.ms(499);check(e.tick(k,safe).rings==a);c.ms(500);check(e.tick(k,safe).rings==b)}
 t("late tick skips elapsed frames"){val c=FakeClock();val e=SimulationEngine(c);val k=e.start(CommandQueue(listOf(Step(a,500),Step(b,500),Step(DualRings.OFF,500))),safe)!!;c.ms(1100);check(e.tick(k,safe).rings==DualRings.OFF);check(e.snapshot().remainingMs==400L)}
 t("expiry clears state"){val(c,e,k)=started();c.ms(1500);check(e.tick(k,safe)==EngineSnapshot(EngineState.COMPLETED,DualRings.OFF,0))}
 t("cancel prevents replay"){val(c,e,k)=started();e.cancel(k);c.ms(600);check(e.tick(k,safe)==EngineSnapshot(EngineState.CANCELLED,DualRings.OFF,0))}
 t("stale ticket cannot cancel new job"){val(c,e,k)=started();e.cancel(k);val n=e.start(queue,safe)!!;check(n!=k);e.cancel(k);c.ms(500);check(e.tick(k,safe).rings==a);check(e.tick(n,safe).rings==b)}
 t("emergency stop clears active job"){val(_,e,_)=started();check(e.emergencyStop().rings==DualRings.OFF);check(e.snapshot().state==EngineState.CANCELLED)}
 t("unsafe start fails closed"){for(s in listOf(safe.copy(foreground=false),safe.copy(thermalOk=false),safe.copy(batteryOk=false),safe.copy(userEnabled=false))){val e=SimulationEngine(FakeClock());check(e.start(queue,s)==null);check(e.snapshot().state==EngineState.SAFETY_STOP)}}
 t("unsafe tick clears active job"){for(s in listOf(safe.copy(foreground=false),safe.copy(thermalOk=false),safe.copy(batteryOk=false),safe.copy(userEnabled=false))){val(_,e,k)=started();check(e.tick(k,s)==EngineSnapshot(EngineState.SAFETY_STOP,DualRings.OFF,0))}}
 t("stale unsafe tick still stops"){val(_,e,k)=started();check(e.tick(k-1,SafetyInput.DENY).state==EngineState.SAFETY_STOP)}
 t("backward monotonic clock fails closed"){val(c,e,k)=started();c.ms(400);e.tick(k,safe);c.ms(300);check(e.tick(k,safe).state==EngineState.CLOCK_ERROR);check(e.snapshot().rings==DualRings.OFF)}
 t("clock exception on start and tick"){val c=FakeClock();c.broken=true;val e=SimulationEngine(c);check(e.start(queue,safe)==null);check(e.snapshot().state==EngineState.CLOCK_ERROR);c.broken=false;val k=e.start(queue,safe)!!;c.broken=true;check(e.tick(k,safe).state==EngineState.CLOCK_ERROR)}
 t("nanoTime signed wrap handled"){val c=FakeClock(Long.MAX_VALUE-100_000_000L);val e=SimulationEngine(c);val k=e.start(queue,safe)!!;c.ns+=600_000_000L;check(e.tick(k,safe).rings==b)}
 t("concurrent start admits at most one"){val e=SimulationEngine(FakeClock());val pool=Executors.newFixedThreadPool(8);val gate=CountDownLatch(1);try{val calls=List(32){pool.submit<Long?>{gate.await();e.start(queue,safe)}};gate.countDown();check(calls.count{it.get(5,TimeUnit.SECONDS)!=null}==1)}finally{pool.shutdownNow()}}
 t("concurrent tick cancel cannot resurrect"){val(c,e,k)=started();c.ms(600);val p=Executors.newFixedThreadPool(2);try{val f=p.submit{repeat(500){e.tick(k,safe)}};val g=p.submit{e.cancel(k)};f.get(5,TimeUnit.SECONDS);g.get(5,TimeUnit.SECONDS);check(e.snapshot().state==EngineState.CANCELLED&&e.snapshot().rings==DualRings.OFF)}finally{p.shutdownNow()}}
 t("simulation never physical confirmed"){val(c,e,k)=started();check(!e.snapshot().physicalVerified);c.ms(600);check(!e.tick(k,safe).physicalVerified);check(!e.emergencyStop().physicalVerified)}
 println("TOTAL $count PASS; JVM SIMULATION ONLY")
}
