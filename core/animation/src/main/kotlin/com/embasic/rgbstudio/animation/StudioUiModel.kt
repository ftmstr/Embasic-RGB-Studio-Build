package com.embasic.rgbstudio.animation

import com.embasic.rgbstudio.hardware.Rgb

enum class StudioLanguage { TR, EN; fun text(tr:String,en:String)=if(this==TR) tr else en }
enum class StudioTheme { AMOLED, DARK, LIGHT }
enum class StudioPage { HOME, EFFECTS, STUDIO, AUTOMATION, SETTINGS }
enum class RingSide { FIRST, SECOND }
/** Immutable manual preview state. No clock, command queue, Android IPC or hardware transport. */
data class StudioUiState(val selected: EffectId = EffectId.FIRE, val sample: Int = 0,
    val manual: DualRings = DualRings.OFF) {
    init {
        val tiles=EffectCatalog.get(selected).tiles
        require(if(tiles.isEmpty()) sample==0 else sample in tiles.indices)
        require(manual.first.brightness in 0..20 && manual.second.brightness in 0..20)
    }
    val effect get()=EffectCatalog.get(selected)
    val catalogPreview get()=if(effect.kind==EffectKind.STATIC_PALETTE) effect.tile(sample) else DualRings.OFF
    fun select(id:EffectId)=copy(selected=id,sample=0)
    fun chooseSample(index:Int):StudioUiState { require(effect.kind==EffectKind.STATIC_PALETTE); return copy(sample=index) }
    fun chooseColor(side:RingSide,color:Rgb):StudioUiState = edit(side){it.copy(color=color)}
    fun chooseBrightness(side:RingSide,value:Int):StudioUiState {require(value in 0..20); return edit(side){it.copy(brightness=value)}}
    fun solidColor(color:Rgb)=copy(manual=DualRings(Ring(color,20),Ring(color,20)))
    fun clearManual()=copy(manual=DualRings.OFF)
    private fun edit(side:RingSide, f:(Ring)->Ring)=copy(manual=when(side){RingSide.FIRST->manual.copy(first=f(manual.first));RingSide.SECOND->manual.copy(second=f(manual.second))})
    val physicalEnabled get()=false
    val autoplayEnabled get()=false
}
object StudioPresentation {
    fun visible(category:EffectCategory?,kind:EffectKind?)=EffectCatalog.all().filter{(category==null||it.category==category)&&(kind==null||it.kind==kind)}
    fun title(e:EffectSpec,lang:StudioLanguage)=lang.text(e.titleTr,e.titleEn)
    fun language(value:String?)=StudioLanguage.values().firstOrNull{it.name==value}?:StudioLanguage.TR
    fun theme(value:String?)=StudioTheme.values().firstOrNull{it.name==value}?:StudioTheme.AMOLED
    fun morse(input:String):MorseTimeline?=runCatching{MorseModel.text(input)}.getOrNull()
}
