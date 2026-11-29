package com.embasic.rgbstudio.animation
fun main(){
 var n=0
 fun t(name:String,body:()->Unit){body();n++;println("PASS T8 $name")}
 fun reject(body:()->Unit){check(runCatching(body).isFailure)}
 val ok=MockSafety(true,true,80,true);val all=MockConsent(true,true,true,true)
 val note=MockEvent.Notification(MockApp.CHAT,1000);val low=MockEvent.Battery(BatterySignal.LOW,15,1000);val full=MockEvent.Battery(BatterySignal.FULL,100,1000);val music=MockEvent.Music(80,20,30,1000);val timer=MockEvent.Timer(60,1000)
 val nr=MockRule(MockSource.NOTIFICATION,EffectId.FOREST,app=MockApp.CHAT);val br=MockRule(MockSource.BATTERY,EffectId.AMBER_WARNING,battery=BatterySignal.LOW);val fr=MockRule(MockSource.BATTERY,EffectId.ICE,battery=BatterySignal.FULL);val mr=MockRule(MockSource.MUSIC,EffectId.OCEAN,musicThreshold=70);val tr=MockRule(MockSource.TIMER,EffectId.GALAXY,window=MinuteWindow(0,120));val rules=listOf(nr,br,fr,mr,tr)
 fun decide(vararg e:MockEvent,c:MockConsent=all,s:MockSafety=ok,rs:List<MockRule> =rules,now:Long=1000)=MockAutomation.decide(e.toList(),rs,c,s,now)
 t("default consent denied"){check(decide(note,c=MockConsent()).outcome==MockOutcome.NO_MATCH)}
 t("default safety denied"){check(decide(note,s=MockSafety()).outcome==MockOutcome.SAFETY_BLOCKED)}
 t("notification suggestion"){check(decide(note).effect==EffectId.FOREST)}
 t("battery low suggestion"){check(decide(low).effect==EffectId.AMBER_WARNING)}
 t("battery full suggestion"){check(decide(full).effect==EffectId.ICE)}
 t("synthetic music suggestion"){check(decide(music).effect==EffectId.OCEAN)}
 t("timer suggestion"){check(decide(timer).effect==EffectId.GALAXY)}
 t("notification consent separate"){check(decide(note,c=MockConsent(battery=true)).effect==null)}
 t("battery consent separate"){check(decide(low,c=MockConsent(notification=true)).effect==null)}
 t("music consent separate"){check(decide(music,c=MockConsent(timer=true)).effect==null)}
 t("timer consent separate"){check(decide(timer,c=MockConsent(music=true)).effect==null)}
 t("foreground required"){check(decide(note,s=ok.copy(foreground=false)).outcome==MockOutcome.SAFETY_BLOCKED)}
 t("user enable required"){check(decide(note,s=ok.copy(userEnabled=false)).outcome==MockOutcome.SAFETY_BLOCKED)}
 t("thermal required"){check(decide(note,s=ok.copy(thermalOk=false)).outcome==MockOutcome.SAFETY_BLOCKED)}
 t("critical battery safety"){check(decide(note,s=ok.copy(batteryPercent=10)).outcome==MockOutcome.SAFETY_BLOCKED)}
 t("critical event safety"){check(decide(note,MockEvent.Battery(BatterySignal.LOW,10,1000)).outcome==MockOutcome.SAFETY_BLOCKED)}
 t("stale critical event ignored"){check(decide(note,MockEvent.Battery(BatterySignal.LOW,10,0),now=5500).effect==EffectId.FOREST)}
 t("no events"){check(decide().outcome==MockOutcome.NO_MATCH)}
 t("no rules"){check(decide(note,rs=emptyList()).effect==null)}
 t("disabled rule"){check(decide(note,rs=listOf(nr.copy(enabled=false))).effect==null)}
 t("app mismatch"){check(decide(MockEvent.Notification(MockApp.MAIL,1000)).effect==null)}
 t("battery mismatch"){check(decide(MockEvent.Battery(BatterySignal.CHARGING,40,1000)).effect==null)}
 t("music threshold"){check(decide(MockEvent.Music(69,69,69,1000)).effect==null)}
 t("music boundary"){check(decide(MockEvent.Music(70,0,0,1000)).effect==EffectId.OCEAN)}
 t("timer end exclusive"){check(decide(MockEvent.Timer(120,1000)).effect==null)}
 t("timer overnight"){val w=MinuteWindow(1380,60);check(w.contains(1439)&&w.contains(0)&&!w.contains(60)&&!w.contains(120))}
 t("timer window bounds"){reject{MinuteWindow(1,1)};reject{MinuteWindow(-1,0)};reject{MinuteWindow(0,1440)}}
 t("low outranks others"){check(decide(music,timer,note,low,full).effect==EffectId.AMBER_WARNING)}
 t("notification outranks full"){check(decide(full,note).effect==EffectId.FOREST)}
 t("full outranks timer"){check(decide(timer,full).effect==EffectId.ICE)}
 t("timer outranks music"){check(decide(music,timer).effect==EffectId.GALAXY)}
 t("newest same priority wins"){val r=nr.copy(app=MockApp.MAIL,effect=EffectId.ICE);check(decide(note,MockEvent.Notification(MockApp.MAIL,999),rs=listOf(r,nr)).effect==EffectId.FOREST)}
 t("tie uses input order"){val r=nr.copy(app=MockApp.MAIL,effect=EffectId.ICE);check(decide(MockEvent.Notification(MockApp.MAIL,1000),note,rs=listOf(nr,r)).effect==EffectId.ICE)}
 t("rule order deterministic"){check(decide(note,rs=listOf(nr.copy(effect=EffectId.ICE),nr)).effect==EffectId.ICE)}
 t("no match falls through"){check(decide(MockEvent.Notification(MockApp.OTHER,1000),music).effect==EffectId.OCEAN)}
 t("stale event rejected"){check(decide(note,now=6001).effect==null)}
 t("freshness boundary"){check(decide(note,now=6000).effect==EffectId.FOREST)}
 t("future event rejected"){check(decide(note,now=999).effect==null)}
 t("negative clock rejected"){reject{decide(note,now=-1)}}
 t("negative event time rejected"){reject{MockEvent.Notification(MockApp.CHAT,-1)}}
 t("large clock safe"){check(decide(note,now=Long.MAX_VALUE).effect==null)}
 t("battery values rejected"){reject{MockEvent.Battery(BatterySignal.FULL,99,0)};reject{MockEvent.Battery(BatterySignal.LOW,21,0)};reject{MockEvent.Battery(BatterySignal.CHARGING,101,0)}}
 t("music values rejected"){reject{MockEvent.Music(-1,0,0,0)};reject{MockEvent.Music(0,101,0,0)}}
 t("timer values rejected"){reject{MockEvent.Timer(-1,0)};reject{MockEvent.Timer(1440,0)}}
 t("irrelevant rule fields rejected"){reject{nr.copy(battery=BatterySignal.LOW)};reject{br.copy(app=MockApp.CHAT)};reject{mr.copy(musicThreshold=101)};reject{tr.copy(window=null)}}
 t("deferred symbolic effects rejected"){EffectCatalog.all().filter{it.kind!=EffectKind.STATIC_PALETTE}.forEach{reject{nr.copy(effect=it.id)}}}
 t("batch limits"){check(MockAutomation.decide(List(32){note},rules,all,ok,1000).effect!=null);reject{MockAutomation.decide(List(33){note},rules,all,ok,1000)}}
 t("rule limits"){check(decide(note,rs=List(32){nr}).effect!=null);reject{decide(note,rs=List(33){nr})}}
 t("suggestion has no physical output"){val d=decide(note);check(!d.physicalEnabled&&!d.autoplay)}
 t("inconsistent decision rejected"){reject{MockDecision(MockOutcome.NO_MATCH,EffectId.ICE,MockSource.MUSIC)};reject{MockDecision(MockOutcome.SUGGESTION_ONLY)}}
 t("stateless repeat"){check(decide(note)==decide(note));check(decide().effect==null)}
 t("revocation removes suggestion"){check(decide(note).effect!=null&&decide(note,c=MockConsent()).effect==null)}
 println("T8 PASS $n")
}
