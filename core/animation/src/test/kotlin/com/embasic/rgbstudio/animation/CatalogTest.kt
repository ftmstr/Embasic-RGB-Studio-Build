package com.embasic.rgbstudio.animation
import com.embasic.rgbstudio.hardware.Rgb
fun main(){
 var n=0
 fun t(name:String,body:()->Unit){body();n++;println("PASS $name")}
 fun reject(body:()->Unit){check(runCatching(body).isFailure)}
 val all=EffectCatalog.all();val palettes=all.filter{it.kind==EffectKind.STATIC_PALETTE};val deferred=all.filter{it.kind==EffectKind.DEFERRED};val symbolic=all.filter{it.kind==EffectKind.SYMBOLIC_ONLY}
 t("catalog exactly forty stable IDs"){check(all.size==40&&all.map{it.id}==EffectId.values().toList())}
 t("catalog IDs unique"){check(all.map{it.id}.toSet().size==40)}
 t("ten entries per category"){for(c in EffectCategory.values())check(EffectCatalog.byCategory(c).size==10)}
 t("catalog kind counts"){check(palettes.size==30&&deferred.size==8&&symbolic.size==2)}
 t("lookup all IDs"){for(e in all)check(EffectCatalog.get(e.id)===e)}
 t("bilingual nonblank labels"){check(all.all{it.titleTr.isNotBlank()&&it.titleEn.isNotBlank()})}
 t("English titles unique"){check(all.map{it.titleEn}.toSet().size==40)}
 t("all catalog entries nonplayable"){check(all.none{it.playable})}
 t("all catalog entries nonphysical"){check(all.none{it.physicalVerified})}
 t("palette tile size bounds"){check(palettes.all{it.tiles.size in 1..8})}
 t("all samples brightness bounded"){check(palettes.flatMap{it.tiles}.all{it.first.brightness in 0..20&&it.second.brightness in 0..20})}
 t("all samples RGB bounded"){check(palettes.flatMap{it.tiles}.flatMap{listOf(it.first.output(),it.second.output())}.all{it.red in 0..51&&it.green in 0..51&&it.blue in 0..51})}
 t("deferred entries empty"){check(deferred.all{it.tiles.isEmpty()})}
 t("symbolic entries empty"){check(symbolic.all{it.tiles.isEmpty()})}
 t("rapid strobe entries deferred"){for(id in listOf(EffectId.POLICE_STYLE,EffectId.DUAL_STROBE,EffectId.ALTERNATING_STROBE,EffectId.EMERGENCY_STYLE))check(EffectCatalog.get(id).kind==EffectKind.DEFERRED)}
 t("audio and custom entries deferred"){for(id in listOf(EffectId.MUSIC_VISUALIZER,EffectId.BASS_REACTIVE,EffectId.AMBIENT_SOUND_REACTIVE,EffectId.CUSTOM_ANIMATION))check(EffectCatalog.get(id).kind==EffectKind.DEFERRED)}
 t("catalog SOS symbolic prosign"){check(EffectCatalog.symbolic(EffectId.SOS).totalUnits==23)}
 t("catalog Morse delegates validated text"){check(EffectCatalog.symbolic(EffectId.MORSE_CODE,"SOS").totalUnits==27);reject{EffectCatalog.symbolic(EffectId.MORSE_CODE,"Ş")}}
 t("non symbolic conversion rejected"){for(e in all.filter{it.kind!=EffectKind.SYMBOLIC_ONLY})reject{EffectCatalog.symbolic(e.id,"E")}}
 t("manual lookup all valid tiles"){for(e in palettes)for(i in e.tiles.indices)check(e.tile(i)==e.tiles[i])}
 t("negative and oversized tile rejected"){for(e in palettes){reject{e.tile(-1)};reject{e.tile(e.tiles.size)};reject{e.tile(Int.MAX_VALUE)}}}
 t("nonpalette lookup rejected"){for(e in deferred+symbolic)reject{e.tile(0)}}
 t("catalog defensive copy"){(EffectCatalog.all() as MutableList).clear();check(EffectCatalog.all().size==40)}
 t("category defensive copy"){(EffectCatalog.byCategory(EffectCategory.NATURE) as MutableList).clear();check(EffectCatalog.byCategory(EffectCategory.NATURE).size==10)}
 t("palette defensive copy"){val e=EffectCatalog.get(EffectId.RAINBOW);(e.tiles as MutableList).clear();check(e.tiles.size==6)}
 t("constructor defensive copy"){val src=mutableListOf(DualRings.OFF,DualRings.OFF);val e=EffectSpec(EffectId.FIRE,EffectCategory.NATURE,"a","b",EffectKind.STATIC_PALETTE,src);src.clear();check(e.tiles.size==2)}
 t("constructor rejects invalid palette length"){reject{EffectSpec(EffectId.FIRE,EffectCategory.NATURE,"a","b",EffectKind.STATIC_PALETTE)};reject{EffectSpec(EffectId.FIRE,EffectCategory.NATURE,"a","b",EffectKind.STATIC_PALETTE,List(9){DualRings.OFF})}}
 t("constructor rejects bright sample"){reject{EffectSpec(EffectId.FIRE,EffectCategory.NATURE,"a","b",EffectKind.STATIC_PALETTE,listOf(DualRings(Ring(Rgb(255,0,0),21),Ring.OFF)))}}
 t("constructor rejects nonpalette samples"){for(k in listOf(EffectKind.DEFERRED,EffectKind.SYMBOLIC_ONLY))reject{EffectSpec(EffectId.FIRE,EffectCategory.NATURE,"a","b",k,listOf(DualRings.OFF))}}
 t("constructor rejects blank titles"){reject{EffectSpec(EffectId.FIRE,EffectCategory.NATURE," ","b",EffectKind.DEFERRED)};reject{EffectSpec(EffectId.FIRE,EffectCategory.NATURE,"a","",EffectKind.DEFERRED)}}
 t("rainbow primary reference colors"){val e=EffectCatalog.get(EffectId.RAINBOW);check(e.tile(0).first.color==Rgb(255,0,0)&&e.tile(2).first.color==Rgb(0,255,0)&&e.tile(4).first.color==Rgb(0,0,255))}
 t("wave independent samples"){check(EffectCatalog.get(EffectId.RAINBOW_WAVE).tiles.all{it.first.color!=it.second.color})}
 t("dual color matches original swap"){check(EffectCatalog.get(EffectId.DUAL_COLOR).tiles==SignalModels.storyboard(SignalId.DUAL_COLOR).tiles.map{it.rings})}
 t("amber matches original samples"){check(EffectCatalog.get(EffectId.AMBER_WARNING).tiles==SignalModels.storyboard(SignalId.AMBER_WARNING).tiles.map{it.rings})}
 t("locator matches original white"){check(EffectCatalog.get(EffectId.LOCATOR).tile(0)==SignalModels.storyboard(SignalId.LOCATOR).tiles.single().rings)}
 t("fire and ice distinguishable"){check(EffectCatalog.get(EffectId.FIRE).tile(0).first.color.red>EffectCatalog.get(EffectId.FIRE).tile(0).first.color.blue);check(EffectCatalog.get(EffectId.ICE).tile(0).first.color.blue>EffectCatalog.get(EffectId.ICE).tile(0).first.color.red)}
 t("random catalog fixed not automatic"){val a=EffectCatalog.get(EffectId.RANDOM_RGB).tiles;repeat(100){check(EffectCatalog.get(EffectId.RANDOM_RGB).tiles==a)}}
 t("catalog does not alter engine state"){val e=SimulationEngine{0L};for(p in palettes)p.tile(0);check(e.snapshot().state==EngineState.IDLE&&e.snapshot().rings==DualRings.OFF)}
 println("TOTAL $n PASS; JVM STATIC CATALOG ONLY")
}
