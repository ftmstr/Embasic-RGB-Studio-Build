package com.embasic.rgbstudio.animation
import com.embasic.rgbstudio.hardware.Rgb
fun main(){
 var n=0
 fun t(name:String,body:()->Unit){body();n++;println("PASS $name")}
 fun reject(body:()->Unit){check(runCatching(body).isFailure)}
 val red=Rgb(255,0,0);val blue=Rgb(0,0,255);val safe=SafetyInput(true,true,true,true)
 t("Morse alphabet A Z"){check(MorseModel.text("AZ").notation=="·− −−··")}
 t("Morse digits 0 9"){check(MorseModel.text("09").notation=="−−−−− −−−−·")}
 t("Morse all 36 ASCII vectors"){val expected=".- -... -.-. -.. . ..-. --. .... .. .--- -.- .-.. -- -. --- .--. --.- .-. ... - ..- ...- .-- -..- -.-- --.. ----- .---- ..--- ...-- ....- ..... -.... --... ---.. ----.".split(' ');for((i,c) in (('A'..'Z')+('0'..'9')).withIndex())check(MorseModel.text(c.toString()).notation.replace('·','.').replace('−','-')==expected[i])}
 t("Morse lowercase equivalent"){check(MorseModel.text("hello").elements==MorseModel.text("HELLO").elements)}
 t("Morse dot dash ratio"){check(MorseModel.text("A").totalUnits==5)}
 t("Morse letter gap"){check(MorseModel.text("EE").elements==listOf(MorseElement.DOT,MorseElement.LETTER_GAP,MorseElement.DOT))}
 t("Morse word gap"){check(MorseModel.text("E E").totalUnits==9);check(MorseModel.text("E   E").elements==MorseModel.text(" E E ").elements)}
 t("Morse no trailing gaps"){val a=MorseModel.text(" TEST ").elements;check(a.first().mark&&a.last().mark)}
 t("SOS single prosign 23 units"){val s=MorseModel.sos();check(s.notation=="···−−−···"&&s.totalUnits==23&&s.elements.size==17)}
 t("SOS not separate letters"){val s=MorseModel.text("SOS");check(s.totalUnits==27&&s.elements.count{it==MorseElement.LETTER_GAP}==2);check(MorseModel.sos().elements.none{it==MorseElement.LETTER_GAP})}
 t("SOS six dots three dashes"){val s=MorseModel.sos().elements;check(s.count{it==MorseElement.DOT}==6&&s.count{it==MorseElement.DASH}==3)}
 t("Morse invalid input"){for(s in listOf("","   ","A!","Ş","ı","A\nB","A\tB","🙂"))reject{MorseModel.text(s)}}
 t("Morse length cap"){check(MorseModel.text("E".repeat(32)).totalUnits==125);reject{MorseModel.text("E".repeat(33))}}
 t("Morse dense input cap"){reject{MorseModel.text("0".repeat(32))}}
 t("Morse defensive copy"){val s=MorseModel.sos();(s.elements as MutableList).clear();check(s.elements.size==17)}
 t("Beacon static tiles"){val s=SignalModels.storyboard(SignalId.BEACON);check(s.tiles.size==2&&s.tiles.last().rings==DualRings.OFF)}
 t("Amber warning colors"){val s=SignalModels.storyboard(SignalId.AMBER_WARNING);check(s.tiles.size==2&&s.tiles.all{it.rings.first.color.red==255})}
 t("Locator static white"){check(SignalModels.storyboard(SignalId.LOCATOR).tiles.single().rings.first.color==Rgb(255,255,255))}
 t("Solid RGB same rings"){val s=SignalModels.storyboard(SignalId.SOLID_RGB,red);check(s.tiles.single().rings.first.color==red&&s.tiles.single().rings.second.color==red)}
 t("Dual storyboard independent swap"){val s=SignalModels.storyboard(SignalId.DUAL_COLOR,red,blue);check(s.tiles[0].rings.first.color==red&&s.tiles[0].rings.second.color==blue&&s.tiles[1].rings.first.color==blue&&s.tiles[1].rings.second.color==red)}
 t("Storyboards bounded not physical"){for(id in SignalId.values().filter{it!=SignalId.SOS&&it!=SignalId.MORSE}){val s=SignalModels.storyboard(id);check(!s.physicalVerified&&s.tiles.all{it.rings.first.brightness<=20&&it.rings.second.brightness<=20})}}
 t("Storyboards reject Morse conversion"){reject{SignalModels.storyboard(SignalId.SOS)};reject{SignalModels.storyboard(SignalId.MORSE)}}
 t("Storyboard defensive copy"){val s=SignalModels.storyboard(SignalId.DUAL_COLOR);(s.tiles as MutableList).clear();check(s.tiles.size==2)}
 t("Storyboard invalid parameters"){reject{SignalStoryboard(SignalId.BEACON,emptyList())};reject{SignalStoryboard(SignalId.BEACON,List(9){SignalTile(DualRings.OFF,"a")})};reject{SignalStoryboard(SignalId.BEACON,listOf(SignalTile(DualRings(Ring(red,21),Ring.OFF),"a")))}}
 t("No timed multi tile or symbolic conversion"){for(id in SignalId.values().filter{it!=SignalId.SOLID_RGB&&it!=SignalId.LOCATOR})reject{SignalModels.steadyQueue(id,red,1000)}}
 t("Steady queue bounds"){for(d in listOf(0L,499L,10001L,Long.MAX_VALUE))reject{SignalModels.steadyQueue(SignalId.SOLID_RGB,red,d)};check(SignalModels.steadyQueue(SignalId.LOCATOR,red,10000).size==1)}
 t("Steady simulation expires"){var now=0L;val e=SimulationEngine{now};val k=e.start(SignalModels.steadyQueue(SignalId.SOLID_RGB,red,1000),safe)!!;check(e.snapshot().rings.first.color==red);now=1_000_000_000;check(e.tick(k,safe).state==EngineState.COMPLETED&&e.snapshot().rings==DualRings.OFF)}
 t("Steady cancel safety stop"){val e=SimulationEngine{0L};val q=SignalModels.steadyQueue(SignalId.LOCATOR,red,500);val k=e.start(q,safe)!!;check(e.cancel(k).rings==DualRings.OFF);val k2=e.start(q,safe)!!;check(e.tick(k2,SafetyInput.DENY).state==EngineState.SAFETY_STOP)}
 println("TOTAL $n PASS; JVM SYMBOLIC / STEADY SIMULATION ONLY")
}
