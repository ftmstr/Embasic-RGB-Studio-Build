package com.embasic.rgbstudio.animation
import com.embasic.rgbstudio.hardware.Rgb
fun main(){
 var n=0
 fun t(name:String,body:()->Unit){body();n++;println("PASS T7 $name")}
 fun reject(body:()->Unit){check(runCatching(body).isFailure)}
 val a=TimelineTile(DualRings(Ring(Rgb(255,0,0),12),Ring(Rgb(0,0,255),3)),1000)
 val b=TimelineTile(DualRings.OFF,500)
 val d=TimelineDraft("Deneme ışık",listOf(a,b))
 val json=ErsCodec.encode(d)
 fun parse(s:String)=ErsCodec.decode(s.toByteArray(Charsets.UTF_8))
 t("default draft"){check(TimelineDraft.empty().totalMs==1000)}
 t("independent channel values"){check(d.tiles[0].rings.first.brightness==12&&d.tiles[0].rings.second.brightness==3)}
 t("duration sum"){check(d.totalMs==1500)}
 t("rename"){check(d.rename("New").name=="New"&&d.name=="Deneme ışık")}
 t("append"){check(d.add(a).tiles==listOf(a,b,a))}
 t("replace"){check(d.replace(0,b).tiles==listOf(b,b))}
 t("remove"){check(d.remove(0).tiles==listOf(b))}
 t("duplicate"){check(d.duplicate(0).tiles==listOf(a,a,b))}
 t("move forward"){check(d.move(0,1).tiles==listOf(b,a))}
 t("move backward"){check(d.move(1,0).tiles==listOf(b,a))}
 t("invalid index"){reject{d.move(0,2)};reject{d.replace(-1,b)}}
 t("last step protected"){reject{d.remove(0).remove(0)}}
 t("defensive input copy"){val m=mutableListOf(a);val x=TimelineDraft("A",m);m.clear();check(x.tiles==listOf(a))}
 t("unmodifiable output"){reject{(d.tiles as MutableList).clear()};check(d.tiles.size==2)}
 t("step count bound"){check(TimelineDraft("A",List(64){b}).tiles.size==64);reject{TimelineDraft("A",List(65){b})}}
 t("total duration bound"){val x=a.copy(durationMs=10000);check(TimelineDraft("A",List(6){x}).totalMs==60000);reject{TimelineDraft("A",List(7){x})}}
 t("short long duration rejected"){reject{a.copy(durationMs=499)};reject{a.copy(durationMs=10001)}}
 t("brightness bounds"){reject{a.copy(rings=DualRings(Ring(Rgb.OFF,21),Ring.OFF))}}
 t("invalid names"){listOf(""," "," a","a ","../a","a\n","a\"","a\\","_","a".repeat(41)).forEach{reject{d.rename(it)}}}
 t("history undo redo"){val h=TimelineHistory(d).edit(d.add(a));check(h.canUndo&&h.undo().draft==d&&h.undo().redo().draft==h.draft)}
 t("history redo cleared"){val h=TimelineHistory(d).edit(d.add(a)).undo().edit(d.rename("B"));check(!h.canRedo)}
 t("history bounded"){var h=TimelineHistory(d);repeat(40){h=h.edit(d.rename("N$it"))};var c=0;while(h.canUndo){h=h.undo();c++};check(c==32)}
 t("history no op"){val h=TimelineHistory(d);check(h.edit(d)===h&&!h.canUndo)}
 t("favorites add replace"){val f=TimelineFavorites().save(d).save(d.add(a));check(f.items==listOf(d.add(a)))}
 t("favorites capacity"){var f=TimelineFavorites();repeat(8){f=f.save(d.rename("D$it"))};reject{f.save(d)};check(f.items.size==8)}
 t("favorites remove"){check(TimelineFavorites().save(d).remove(d.name).items.isEmpty())}
 t("favorites duplicate rejected"){reject{TimelineFavorites(listOf(d,d))}}
 t("JSON roundtrip"){check(parse(json)==d);check(ErsCodec.encode(parse(json))==json)}
 t("JSON whitespace"){check(parse(" \n$json\r\t")==d)}
 t("JSON version rejected"){reject{parse(json.replace("\"version\":1","\"version\":2"))}}
 t("JSON unknown duplicate keys"){reject{parse(json.replace("\"name\":","\"x\":1,\"name\":"))};reject{parse(json.replace("\"name\":","\"version\":1,\"name\":"))}}
 t("JSON extra trailing content"){reject{parse(json+"{}")};reject{parse(json.dropLast(1)+",\"run\":true}")}}
 t("JSON nested payload rejected"){reject{parse(json.replace("\"durationMs\":1000","\"durationMs\":{\"cmd\":\"x\"}"))}}
 t("JSON invalid numbers"){listOf("-1","1.2","1e3","01000","9999999999","true").forEach{v->reject{parse(json.replace("\"durationMs\":1000","\"durationMs\":$v"))}}}
 t("JSON malformed color"){reject{parse(json.replace("#FF0000","#GG0000"))}}
 t("JSON oversized input"){reject{ErsCodec.decode(ByteArray(ErsCodec.MAX_BYTES+1))}}
 t("JSON invalid UTF8"){reject{ErsCodec.decode(byteArrayOf(0xc3.toByte(),0x28))}}
 t("JSON empty steps"){reject{parse("{\"version\":1,\"name\":\"A\",\"steps\":[]}")}}
 t("JSON escapes and control rejected"){reject{parse(json.replace("Deneme ışık","a\\u0062"))};reject{parse(json.replace("Deneme ışık","a\n"))}}
 t("JSON truncation rejected"){for(i in json.indices)reject{parse(json.take(i))}}
 t("JSON max tile roundtrip"){val x=TimelineDraft("A",List(64){b});check(parse(ErsCodec.encode(x))==x)}
 t("JSON canonical favorite payload"){check(TimelineFavorites(listOf(parse(json))).items.single()==d)}
 println("TUR007 timeline tests: $n PASS")
}
