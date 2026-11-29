package com.embasic.rgbstudio.animation
import com.embasic.rgbstudio.hardware.Rgb
/** Symbolic Morse notation only: no playback, millisecond conversion or hardware adapter. */
enum class MorseElement(val units:Int,val mark:Boolean){DOT(1,true),DASH(3,true),ELEMENT_GAP(1,false),LETTER_GAP(3,false),WORD_GAP(7,false)}
class MorseTimeline internal constructor(elements:List<MorseElement>){
 private val data=boundedSnapshot(elements, 255)
 init{require(data.isNotEmpty()&&data.size<=255&&data.sumOf{it.units}<=512)}
 val elements get()=data.toList()
 val totalUnits get()=data.sumOf{it.units}
 val notation get()=data.joinToString(""){when(it){MorseElement.DOT->"·";MorseElement.DASH->"−";MorseElement.ELEMENT_GAP->"";MorseElement.LETTER_GAP->" ";MorseElement.WORD_GAP->" / "}}
}
object MorseModel{
 private val codes=".- -... -.-. -.. . ..-. --. .... .. .--- -.- .-.. -- -. --- .--. --.- .-. ... - ..- ...- .-- -..- -.-- --.. ----- .---- ..--- ...-- ....- ..... -.... --... ---.. ----.".split(' ').let{(('A'..'Z')+('0'..'9')).zip(it).toMap()}
 private fun append(out:MutableList<MorseElement>,code:String){code.forEachIndexed{i,c->if(i>0)out.add(MorseElement.ELEMENT_GAP);out.add(if(c=='.')MorseElement.DOT else MorseElement.DASH)}}
 fun text(input:String):MorseTimeline{
  require(input.length in 1..32&&input.all{it in 'A'..'Z'||it in 'a'..'z'||it in '0'..'9'||it==' '})
  val words=input.trim().split(Regex(" +"));require(words.first().isNotEmpty());val out=mutableListOf<MorseElement>()
  words.forEachIndexed{wi,w->if(wi>0)out.add(MorseElement.WORD_GAP);w.forEachIndexed{ci,c->if(ci>0)out.add(MorseElement.LETTER_GAP);append(out,codes.getValue(c.uppercaseChar()))}}
  return MorseTimeline(out)
 }
 /** Distress prosign: no letter gaps. */
 fun sos()=MorseTimeline(mutableListOf<MorseElement>().also{append(it,"...---...")})
}
enum class SignalId{SOS,MORSE,BEACON,AMBER_WARNING,LOCATOR,SOLID_RGB,DUAL_COLOR}
data class SignalTile(val rings:DualRings,val label:String)
/** Static storyboard tiles; no runtime sequence adapter. */
class SignalStoryboard internal constructor(val id:SignalId,tiles:List<SignalTile>){
 private val data=boundedSnapshot(tiles, 8)
 init{require(data.size in 1..8);require(data.all{it.label.isNotBlank()&&it.rings.first.brightness<=20&&it.rings.second.brightness<=20})}
 val tiles get()=data.toList()
 val physicalVerified=false
}
object SignalModels{
 private val amber=Rgb(255,170,0);private val teal=Rgb(0,180,160);private val white=Rgb(255,255,255)
 private fun pair(a:Rgb,b:Rgb=a)=DualRings(Ring(a,20),Ring(b,20))
 fun storyboard(id:SignalId,first:Rgb=teal,second:Rgb=amber):SignalStoryboard{
  val tiles=when(id){
   SignalId.BEACON->listOf(SignalTile(pair(amber),"Marker"),SignalTile(DualRings.OFF,"Rest"))
   SignalId.AMBER_WARNING->listOf(SignalTile(pair(amber),"Amber"),SignalTile(pair(Rgb(255,110,0)),"Orange"))
   SignalId.LOCATOR->listOf(SignalTile(pair(white),"Locate"))
   SignalId.SOLID_RGB->listOf(SignalTile(pair(first),"Solid"))
   SignalId.DUAL_COLOR->listOf(SignalTile(pair(first,second),"A / B"),SignalTile(pair(second,first),"B / A"))
   SignalId.SOS,SignalId.MORSE->throw IllegalArgumentException("Use symbolic Morse timeline")
  };return SignalStoryboard(id,tiles)
 }
 /** Only one steady frame in the in-memory simulation engine. */
 fun steadyQueue(id:SignalId,color:Rgb,durationMs:Long):CommandQueue{
  require(id==SignalId.SOLID_RGB||id==SignalId.LOCATOR);require(durationMs in 500..10000)
  return CommandQueue(listOf(Step(storyboard(id,color).tiles.single().rings,durationMs)))
 }
}
