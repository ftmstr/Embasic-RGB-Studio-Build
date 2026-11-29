package com.embasic.rgbstudio.animation
import com.embasic.rgbstudio.hardware.Rgb
import java.lang.management.ManagementFactory
import java.util.Locale
/** Descriptive host JVM only, not Android acceptance. */
fun main(){
 val tile=TimelineTile(DualRings(Ring(Rgb(23,56,89),20),Ring(Rgb(100,23,15),20)),500)
 val draft=TimelineDraft("Benchmark",List(64){tile});val bytes=ErsCodec.encode(draft).toByteArray()
 val events=List(32){MockEvent.Notification(MockApp.CHAT,it.toLong())}
 val rules=List(31){MockRule(MockSource.NOTIFICATION,EffectId.ICE,app=MockApp.MAIL)}+MockRule(MockSource.NOTIFICATION,EffectId.FOREST)
 val consent=MockConsent(notification=true);val safety=MockSafety(true,true,80,true)
 val bean=ManagementFactory.getThreadMXBean() as? com.sun.management.ThreadMXBean
 if(bean?.isThreadAllocatedMemorySupported==true&&!bean.isThreadAllocatedMemoryEnabled)bean.isThreadAllocatedMemoryEnabled=true
 fun allocated():Long=if(bean?.isThreadAllocatedMemoryEnabled==true)bean.getThreadAllocatedBytes(Thread.currentThread().id) else -1
 fun bench(name:String,count:Int,action:(Int)->Int){
  var sum=0L;repeat(2){repeat(count){sum+=action(it)}}
  val time=mutableListOf<Double>();val alloc=mutableListOf<Double>();repeat(5){val b=allocated();val start=System.nanoTime();repeat(count){sum+=action(it)};val ns=System.nanoTime()-start;val a=allocated();time.add(ns.toDouble()/count);if(b>=0&&a>=b)alloc.add((a-b).toDouble()/count)}
  println(String.format(Locale.ROOT,"BENCH %s ops_per_round=%d median_ns_per_op=%.1f min_ns_per_op=%.1f max_ns_per_op=%.1f median_alloc_bytes_per_op=%s checksum=%d",name,count,time.sorted()[2],time.min(),time.max(),if(alloc.size==5)String.format(Locale.ROOT,"%.1f",alloc.sorted()[2])else "NA",sum))
 }
 bench("rgb_hex_roundtrip",20000){i->val c=Rgb(i and 255,(i ushr 3) and 255,(i ushr 7) and 255);ColorMath.parseHex(ColorMath.hex(c)).red}
 bench("ers_decode_64_tiles",1000){ErsCodec.decode(bytes).totalMs}
 bench("automation_32_events_32_rules",5000){MockAutomation.decide(events,rules,consent,safety,32).effect!!.ordinal}
}
