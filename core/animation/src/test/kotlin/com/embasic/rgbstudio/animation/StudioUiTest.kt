package com.embasic.rgbstudio.animation
import com.embasic.rgbstudio.hardware.Rgb
fun main(){
 var n=0
 fun t(name:String,body:()->Unit){body();n++;println("PASS $name")}
 fun reject(body:()->Unit){check(runCatching(body).isFailure)}
 val s=StudioUiState();val red=Rgb(255,0,0);val blue=Rgb(0,0,255)
 t("UI default fire preview"){check(s.selected==EffectId.FIRE&&s.sample==0&&s.catalogPreview==EffectCatalog.get(EffectId.FIRE).tile(0))}
 t("UI all IDs selectable"){EffectId.values().forEach{check(s.select(it).selected==it)}}
 t("UI all static samples exact"){EffectCatalog.all().filter{it.kind==EffectKind.STATIC_PALETTE}.forEach{e->e.tiles.indices.forEach{check(s.select(e.id).chooseSample(it).catalogPreview==e.tile(it))}}}
 t("UI selection resets sample"){check(s.chooseSample(1).select(EffectId.ICE).sample==0)}
 t("UI negative sample rejected"){reject{s.chooseSample(-1)}}
 t("UI excessive sample rejected"){reject{s.chooseSample(Int.MAX_VALUE)}}
 t("UI symbolic no output"){listOf(EffectId.SOS,EffectId.MORSE_CODE).forEach{check(s.select(it).catalogPreview==DualRings.OFF)}}
 t("UI deferred no output"){EffectCatalog.all().filter{it.kind==EffectKind.DEFERRED}.forEach{check(s.select(it.id).catalogPreview==DualRings.OFF)}}
 t("UI nonstatic tile rejected"){EffectCatalog.all().filter{it.kind!=EffectKind.STATIC_PALETTE}.forEach{reject{s.select(it.id).chooseSample(0)}}}
 t("UI first color independent"){val a=s.chooseColor(RingSide.FIRST,red);check(a.manual.first.color==red&&a.manual.second==Ring.OFF)}
 t("UI second color independent"){val a=s.chooseColor(RingSide.SECOND,blue);check(a.manual.second.color==blue&&a.manual.first==Ring.OFF)}
 t("UI first brightness independent"){val a=s.chooseBrightness(RingSide.FIRST,20);check(a.manual.first.brightness==20&&a.manual.second.brightness==0)}
 t("UI second brightness independent"){val a=s.chooseBrightness(RingSide.SECOND,10);check(a.manual.second.brightness==10&&a.manual.first.brightness==0)}
 t("UI negative brightness rejected"){reject{s.chooseBrightness(RingSide.FIRST,-1)}}
 t("UI high brightness rejected"){reject{s.chooseBrightness(RingSide.SECOND,21)}}
 t("UI constructor bright rings rejected"){reject{StudioUiState(manual=DualRings(Ring(red,21),Ring.OFF))}}
 t("UI clear only manual"){val a=s.chooseColor(RingSide.FIRST,red).chooseBrightness(RingSide.FIRST,20).clearManual();check(a.manual==DualRings.OFF&&a.catalogPreview==s.catalogPreview)}
 t("UI selection preserves manual"){val a=s.chooseColor(RingSide.FIRST,red);check(a.select(EffectId.ICE).manual==a.manual)}
 t("UI manual preserves catalog"){check(s.chooseColor(RingSide.SECOND,blue).catalogPreview==s.catalogPreview)}
 t("UI solid utility separate"){val a=s.solidColor(red);check(a.manual==DualRings(Ring(red,20),Ring(red,20))&&a.selected==s.selected)}
 t("UI all filter count"){check(StudioPresentation.visible(null,null).size==40)}
 t("UI category filter exact"){EffectCategory.values().forEach{c->check(StudioPresentation.visible(c,null)==EffectCatalog.byCategory(c))}}
 t("UI kind filter counts"){check(StudioPresentation.visible(null,EffectKind.STATIC_PALETTE).size==30&&StudioPresentation.visible(null,EffectKind.SYMBOLIC_ONLY).size==2&&StudioPresentation.visible(null,EffectKind.DEFERRED).size==8)}
 t("UI combined filters exact"){EffectCategory.values().forEach{c->EffectKind.values().forEach{k->check(StudioPresentation.visible(c,k)==EffectCatalog.all().filter{it.category==c&&it.kind==k})}}}
 t("UI bilingual titles exact"){EffectCatalog.all().forEach{check(StudioPresentation.title(it,StudioLanguage.TR)==it.titleTr&&StudioPresentation.title(it,StudioLanguage.EN)==it.titleEn)}}
 t("UI invalid language fallback"){check(StudioPresentation.language(null)==StudioLanguage.TR&&StudioPresentation.language("bad")==StudioLanguage.TR)}
 t("UI language round trips"){StudioLanguage.values().forEach{check(StudioPresentation.language(it.name)==it)}}
 t("UI invalid theme fallback"){check(StudioPresentation.theme(null)==StudioTheme.AMOLED&&StudioPresentation.theme("bad")==StudioTheme.AMOLED)}
 t("UI theme round trips"){StudioTheme.values().forEach{check(StudioPresentation.theme(it.name)==it)}}
 t("UI five page IDs"){check(StudioPage.values().size==5)}
 t("UI symbolic valid Morse"){check(StudioPresentation.morse("SOS")?.totalUnits==27)}
 t("UI malformed Morse rejected"){listOf("", " ","Ş", "A".repeat(33)).forEach{check(StudioPresentation.morse(it)==null)}}
 t("UI physical autoplay disabled"){EffectId.values().forEach{val a=s.select(it);check(!a.physicalEnabled&&!a.autoplayEnabled)}}
 t("UI no effect on simulation engine"){val engine=SimulationEngine();val before=engine.snapshot();s.chooseColor(RingSide.FIRST,red).chooseSample(1).clearManual();check(engine.snapshot()==before)}
 println("TOTAL $n PASS; JVM UI STATE ONLY")
}
