package com.embasic.rgbstudio.animation

/** Stable master-plan IDs. No entry represents verified physical output. */
enum class EffectId {
    POLICE_STYLE, DUAL_STROBE, ALTERNATING_STROBE, AMBER_WARNING, EMERGENCY_STYLE,
    SOS, MORSE_CODE, BEACON, LOCATOR, FLASHLIGHT,
    RAINBOW, RAINBOW_WAVE, RGB_SPECTRUM, COLOR_SHIFT, COLOR_FADE,
    COLOR_CHASE, DUAL_COLOR, COLOR_BOUNCE, BREATHING, HEARTBEAT,
    FIRE, ICE, OCEAN, GALAXY, AURORA_BOREALIS,
    THUNDER, SUNSET, SUNRISE, VOLCANO, FOREST,
    CYBERPUNK, NEON, GAMING, MATRIX, DISCO,
    MUSIC_VISUALIZER, BASS_REACTIVE, AMBIENT_SOUND_REACTIVE, RANDOM_RGB, CUSTOM_ANIMATION
}
enum class EffectKind { STATIC_PALETTE, SYMBOLIC_ONLY, DEFERRED }
enum class EffectCategory { SIGNAL, RGB, NATURE, ENTERTAINMENT }
/** Static samples only. No duration, playback or hardware transport. */
class EffectSpec internal constructor(val id: EffectId, val category: EffectCategory,
    val titleTr: String, val titleEn: String, val kind: EffectKind, tiles: List<DualRings> = emptyList()) {
    private val samples = boundedSnapshot(tiles, 8)
    init {
        require(titleTr.isNotBlank() && titleEn.isNotBlank())
        require(if(kind==EffectKind.STATIC_PALETTE) samples.size in 1..8 else samples.isEmpty())
        require(samples.all { it.first.brightness <= 20 && it.second.brightness <= 20 })
    }
    val tiles get() = samples.toList()
    val physicalVerified get() = false
    val playable get() = false
    fun tile(index: Int): DualRings { require(kind==EffectKind.STATIC_PALETTE && index in samples.indices); return samples[index] }
}
object EffectCatalog {
    private fun entry(id: EffectId, category: EffectCategory, tr: String, en: String, kind: EffectKind, vararg colors: Pair<String,String>) =
        EffectSpec(id,category,tr,en,kind,colors.map { DualRings(Ring(ColorMath.parseHex("#"+it.first),20),Ring(ColorMath.parseHex("#"+it.second),20)) })
    private val entries = listOf(
        entry(EffectId.POLICE_STYLE, EffectCategory.SIGNAL, "Dekoratif çakar", "Police Style", EffectKind.DEFERRED),
        entry(EffectId.DUAL_STROBE, EffectCategory.SIGNAL, "Çift darbe", "Dual Strobe", EffectKind.DEFERRED),
        entry(EffectId.ALTERNATING_STROBE, EffectCategory.SIGNAL, "Dönüşümlü darbe", "Alternating Strobe", EffectKind.DEFERRED),
        entry(EffectId.AMBER_WARNING, EffectCategory.SIGNAL, "Sarı ikaz", "Amber Warning", EffectKind.STATIC_PALETTE, "FFAA00" to "FFAA00", "FF6E00" to "FF6E00"),
        entry(EffectId.EMERGENCY_STYLE, EffectCategory.SIGNAL, "Dekoratif acil durum", "Emergency Style", EffectKind.DEFERRED),
        entry(EffectId.SOS, EffectCategory.SIGNAL, "SOS", "SOS", EffectKind.SYMBOLIC_ONLY),
        entry(EffectId.MORSE_CODE, EffectCategory.SIGNAL, "Mors alfabesi", "Morse Code", EffectKind.SYMBOLIC_ONLY),
        entry(EffectId.BEACON, EffectCategory.SIGNAL, "İşaret", "Beacon", EffectKind.STATIC_PALETTE, "FFAA00" to "FFAA00"),
        entry(EffectId.LOCATOR, EffectCategory.SIGNAL, "Yer bulucu", "Locator", EffectKind.STATIC_PALETTE, "FFFFFF" to "FFFFFF"),
        entry(EffectId.FLASHLIGHT, EffectCategory.SIGNAL, "Sabit beyaz", "Flashlight", EffectKind.STATIC_PALETTE, "FFFFFF" to "FFFFFF"),
        entry(EffectId.RAINBOW, EffectCategory.RGB, "Gökkuşağı", "Rainbow", EffectKind.STATIC_PALETTE, "FF0000" to "FF0000", "FFFF00" to "FFFF00", "00FF00" to "00FF00", "00FFFF" to "00FFFF", "0000FF" to "0000FF", "FF00FF" to "FF00FF"),
        entry(EffectId.RAINBOW_WAVE, EffectCategory.RGB, "Gökkuşağı dalgası", "Rainbow Wave", EffectKind.STATIC_PALETTE, "FF0000" to "FFFF00", "00FF00" to "00FFFF", "0000FF" to "FF00FF"),
        entry(EffectId.RGB_SPECTRUM, EffectCategory.RGB, "RGB spektrumu", "RGB Spectrum", EffectKind.STATIC_PALETTE, "FF0000" to "00FF00", "00FF00" to "0000FF", "0000FF" to "FF0000"),
        entry(EffectId.COLOR_SHIFT, EffectCategory.RGB, "Renk değişimi", "Color Shift", EffectKind.STATIC_PALETTE, "2255CC" to "8833CC", "CC4488" to "22AA88"),
        entry(EffectId.COLOR_FADE, EffectCategory.RGB, "Renk geçişi", "Color Fade", EffectKind.STATIC_PALETTE, "234C90" to "234C90", "795699" to "795699", "CD60A2" to "CD60A2"),
        entry(EffectId.COLOR_CHASE, EffectCategory.RGB, "Renk takibi", "Color Chase", EffectKind.STATIC_PALETTE, "1FBBAA" to "8144CC", "8144CC" to "1FBBAA"),
        entry(EffectId.DUAL_COLOR, EffectCategory.RGB, "Çift renk", "Dual Color", EffectKind.STATIC_PALETTE, "00B4A0" to "FFAA00", "FFAA00" to "00B4A0"),
        entry(EffectId.COLOR_BOUNCE, EffectCategory.RGB, "Renk sıçraması", "Color Bounce", EffectKind.STATIC_PALETTE, "3455DD" to "DD7733", "DD7733" to "3455DD"),
        entry(EffectId.BREATHING, EffectCategory.RGB, "Nefes", "Breathing", EffectKind.STATIC_PALETTE, "184066" to "184066", "326BA0" to "326BA0", "6AB6DD" to "6AB6DD"),
        entry(EffectId.HEARTBEAT, EffectCategory.RGB, "Kalp atışı", "Heartbeat", EffectKind.STATIC_PALETTE, "92354B" to "92354B", "C66178" to "C66178"),
        entry(EffectId.FIRE, EffectCategory.NATURE, "Ateş", "Fire", EffectKind.STATIC_PALETTE, "F04719" to "FFB524", "A93616" to "E97822", "E5611A" to "FFD477"),
        entry(EffectId.ICE, EffectCategory.NATURE, "Buz", "Ice", EffectKind.STATIC_PALETTE, "5ADFFF" to "E2F5FF", "287FC4" to "8BCFEA"),
        entry(EffectId.OCEAN, EffectCategory.NATURE, "Okyanus", "Ocean", EffectKind.STATIC_PALETTE, "2266BB" to "19C1AC", "1D4E80" to "27A7B1"),
        entry(EffectId.GALAXY, EffectCategory.NATURE, "Galaksi", "Galaxy", EffectKind.STATIC_PALETTE, "7645CC" to "32439B", "A45BCF" to "495DC1"),
        entry(EffectId.AURORA_BOREALIS, EffectCategory.NATURE, "Kuzey ışıkları", "Aurora Borealis", EffectKind.STATIC_PALETTE, "24C98B" to "7564DD", "20AEB4" to "A36DD1"),
        entry(EffectId.THUNDER, EffectCategory.NATURE, "Fırtına", "Thunder", EffectKind.STATIC_PALETTE, "495A88" to "828CA5", "626A91" to "A6B1C7"),
        entry(EffectId.SUNSET, EffectCategory.NATURE, "Gün batımı", "Sunset", EffectKind.STATIC_PALETTE, "FF8035" to "D84D8F", "E56341" to "704BA1"),
        entry(EffectId.SUNRISE, EffectCategory.NATURE, "Gün doğumu", "Sunrise", EffectKind.STATIC_PALETTE, "EAA366" to "FFDB99", "F5BB74" to "FFCC88"),
        entry(EffectId.VOLCANO, EffectCategory.NATURE, "Volkan", "Volcano", EffectKind.STATIC_PALETTE, "B3321C" to "F8792C", "E04A24" to "C79235"),
        entry(EffectId.FOREST, EffectCategory.NATURE, "Orman", "Forest", EffectKind.STATIC_PALETTE, "287A48" to "80A544", "386D32" to "2BA67C"),
        entry(EffectId.CYBERPUNK, EffectCategory.ENTERTAINMENT, "Cyberpunk", "Cyberpunk", EffectKind.STATIC_PALETTE, "D63ABF" to "7650DC", "20BFD9" to "AC4CCB"),
        entry(EffectId.NEON, EffectCategory.ENTERTAINMENT, "Neon", "Neon", EffectKind.STATIC_PALETTE, "E343A7" to "29CCA0", "8C55E6" to "30BFE8"),
        entry(EffectId.GAMING, EffectCategory.ENTERTAINMENT, "Oyun", "Gaming", EffectKind.STATIC_PALETTE, "375DCC" to "6BCB42", "D47436" to "9361CD"),
        entry(EffectId.MATRIX, EffectCategory.ENTERTAINMENT, "Matrix", "Matrix", EffectKind.STATIC_PALETTE, "1F8843" to "54B848", "318B65" to "8CBD50"),
        entry(EffectId.DISCO, EffectCategory.ENTERTAINMENT, "Disko", "Disco", EffectKind.STATIC_PALETTE, "CF519C" to "4F97C8", "C39C43" to "7B62CC"),
        entry(EffectId.MUSIC_VISUALIZER, EffectCategory.ENTERTAINMENT, "Müzik görselleştirici", "Music Visualizer", EffectKind.DEFERRED),
        entry(EffectId.BASS_REACTIVE, EffectCategory.ENTERTAINMENT, "Bas tepkisi", "Bass Reactive", EffectKind.DEFERRED),
        entry(EffectId.AMBIENT_SOUND_REACTIVE, EffectCategory.ENTERTAINMENT, "Ortam sesi", "Ambient Sound Reactive", EffectKind.DEFERRED),
        entry(EffectId.RANDOM_RGB, EffectCategory.ENTERTAINMENT, "RGB örnekleri", "Random RGB", EffectKind.STATIC_PALETTE, "6259B2" to "D39156", "399F8A" to "AB5D90", "4879BC" to "9CB458"),
        entry(EffectId.CUSTOM_ANIMATION, EffectCategory.ENTERTAINMENT, "Özel animasyon", "Custom Animation", EffectKind.DEFERRED)
    )
    init { require(entries.map { it.id } == EffectId.values().toList()) }
    fun all() = entries.toList()
    fun get(id: EffectId) = entries[id.ordinal]
    fun byCategory(category: EffectCategory) = entries.filter { it.category==category }
    fun symbolic(id: EffectId, text: String = ""): MorseTimeline = when(id) {
        EffectId.SOS -> MorseModel.sos()
        EffectId.MORSE_CODE -> MorseModel.text(text)
        else -> throw IllegalArgumentException("Not a symbolic effect")
    }
}
