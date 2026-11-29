package com.embasic.rgbstudio.animation

import java.util.Collections
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

/** Static storyboard only. No conversion to a playable queue or physical backend. */
data class TimelineTile(val rings: DualRings, val durationMs: Int) {
    init { require(durationMs in 500..10000); require(rings.first.brightness in 0..20 && rings.second.brightness in 0..20) }
}
class TimelineDraft(val name: String, tiles: List<TimelineTile>) {
    companion object {
        const val MAX_TILES=64; const val MAX_MS=60000; const val MAX_NAME=40
        fun empty()=TimelineDraft("Draft",listOf(TimelineTile(DualRings.OFF,1000)))
    }
    val tiles: List<TimelineTile> = Collections.unmodifiableList(ArrayList(tiles))
    init {
        require(name.length in 1..MAX_NAME && name==name.trim() && name.any{it.isLetterOrDigit()} && name.all{it.isLetterOrDigit() || it==' ' || it=='_' || it=='-'})
        require(this.tiles.size in 1..MAX_TILES && this.tiles.sumOf{it.durationMs} <= MAX_MS)
    }
    val totalMs get()=tiles.sumOf{it.durationMs}
    fun rename(n:String)=TimelineDraft(n,tiles)
    fun replace(i:Int,t:TimelineTile)=change{it[i]=t}
    fun add(t:TimelineTile)=change{it.add(t)}
    fun remove(i:Int)=change{it.removeAt(i)}
    fun duplicate(i:Int)=change{it.add(i+1,it[i])}
    fun move(from:Int,to:Int):TimelineDraft { require(from in tiles.indices && to in tiles.indices); return change{it.add(to,it.removeAt(from))} }
    private fun change(f:(MutableList<TimelineTile>)->Unit)=TimelineDraft(name,tiles.toMutableList().also(f))
    override fun equals(other:Any?)=other is TimelineDraft && name==other.name && tiles==other.tiles
    override fun hashCode()=31*name.hashCode()+tiles.hashCode()
}
class TimelineHistory private constructor(val draft:TimelineDraft, private val past:List<TimelineDraft>,private val future:List<TimelineDraft>) {
    constructor(draft:TimelineDraft=TimelineDraft.empty()):this(draft,emptyList(),emptyList())
    val canUndo get()=past.isNotEmpty(); val canRedo get()=future.isNotEmpty()
    fun edit(next:TimelineDraft)=if(next==draft)this else TimelineHistory(next,(past+draft).takeLast(32),emptyList())
    fun undo()=if(!canUndo)this else TimelineHistory(past.last(),past.dropLast(1),listOf(draft)+future)
    fun redo()=if(!canRedo)this else TimelineHistory(future.first(),past+draft,future.drop(1))
}
class TimelineFavorites(items:List<TimelineDraft> = emptyList()) {
    val items:List<TimelineDraft> = Collections.unmodifiableList(ArrayList(items))
    init { require(this.items.size<=8 && this.items.map{it.name}.distinct().size==this.items.size) }
    fun save(d:TimelineDraft)=TimelineFavorites(items.filterNot{it.name==d.name}+d)
    fun remove(name:String)=TimelineFavorites(items.filterNot{it.name==name})
}
/** Strict version-1 JSON subset; ordered keys, no escapes in restricted strings, no extra/duplicate keys. */
object ErsCodec {
    const val MAX_BYTES=16384
    fun encode(d:TimelineDraft):String = "{\"version\":1,\"name\":\"${d.name}\",\"steps\":[" + d.tiles.joinToString(","){t->
        "{\"left\":\"${ColorMath.hex(t.rings.first.color)}\",\"right\":\"${ColorMath.hex(t.rings.second.color)}\",\"leftBrightness\":${t.rings.first.brightness},\"rightBrightness\":${t.rings.second.brightness},\"durationMs\":${t.durationMs}}"
    }+"]}"
    fun decode(bytes:ByteArray):TimelineDraft {
        require(bytes.size in 1..MAX_BYTES)
        val s=Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString()
        val p=Parser(s);p.token("{");p.key("version");require(p.number()==1);p.token(",");p.key("name");val name=p.string();p.token(",");p.key("steps");p.token("[")
        val steps=mutableListOf<TimelineTile>()
        if(!p.peek("]")) while(true){
            require(steps.size<TimelineDraft.MAX_TILES);p.token("{");p.key("left");val a=ColorMath.parseHex(p.string());p.token(",");p.key("right");val b=ColorMath.parseHex(p.string());p.token(",");p.key("leftBrightness");val ab=p.number();p.token(",");p.key("rightBrightness");val bb=p.number();p.token(",");p.key("durationMs");val ms=p.number();p.token("}");steps.add(TimelineTile(DualRings(Ring(a,ab),Ring(b,bb)),ms));if(p.peek("]"))break;p.token(",")
        }
        p.token("]");p.token("}");p.end();return TimelineDraft(name,steps)
    }
    private class Parser(val s:String){
        var i=0
        fun ws(){while(i<s.length && s[i] in " \t\r\n")i++}
        fun peek(t:String):Boolean {ws();return s.startsWith(t,i)}
        fun token(t:String){require(peek(t));i+=t.length}
        fun key(k:String){require(string()==k);token(":")}
        fun string():String {token("\"");val start=i;while(i<s.length && s[i]!='"'){require(s[i]!='\\' && s[i].code>=32);i++;require(i-start<=64)};require(i<s.length);return s.substring(start,i++)}
        fun number():Int {ws();val start=i;while(i<s.length && s[i] in '0'..'9'){i++;require(i-start<=5)};require(i>start && (i-start==1 || s[start]!='0'));return s.substring(start,i).toInt()}
        fun end(){ws();require(i==s.length)}
    }
}
