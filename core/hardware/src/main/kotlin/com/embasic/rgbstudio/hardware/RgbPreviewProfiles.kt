// SPDX-License-Identifier: GPL-3.0-only
package com.embasic.rgbstudio.hardware

/** Public research labels only, not runtime device identification or API authorization. */
enum class RgbEvidence { RGB_DOCUMENTED, WAIT_RGB }
data class RgbPreviewProfile(val id: String, val label: String, val productCode: String?, val evidence: RgbEvidence)
data class RgbPreviewSample(val profile: RgbPreviewProfile?, val color: Rgb, val brightness: Int) {
    init { require(brightness in 0..20) }
    val physicalLocked: Boolean get() = true
    val runtimeVerified: Boolean get() = false
    val authorizedApiVerified: Boolean get() = false
    val displayColor: Rgb get() = Rgb(color.red * brightness / 100, color.green * brightness / 100, color.blue * brightness / 100)
}
/** Explicit UI selection only. No Build identity, IPC, permissions, timers or hardware transport. */
object RgbOnlyPreview {
    private val catalog = """
poco-x8-pro-max|POCO X8 Pro Max|2602BPC18G
poco-x8-pro|POCO X8 Pro|2511FPC34G
poco-f4-gt|POCO F4 GT|21121210G
redmi-turbo-5|Redmi Turbo 5 (Turbo White)
redmi-turbo-5-max|Redmi Turbo 5 Max
redmi-17|Redmi 17
redmi-17-5g|Redmi 17 5G|26062RN92G
infinix-gt-20-pro|Infinix GT 20 Pro|X6871
infinix-gt-30-pro|Infinix GT 30 Pro (Dark Flare)
infinix-gt-50-pro|Infinix GT 50 Pro
infinix-note-40|Infinix Note 40 (not Obsidian Black)
infinix-note-40-5g|Infinix Note 40 5G
infinix-note-40-pro-5g|Infinix Note 40 Pro+ 5G||WAIT_RGB
asus-rog-phone-ii|ASUS ROG Phone II
asus-rog-phone-3|ASUS ROG Phone 3
asus-rog-phone-3-strix-edition|ASUS ROG Phone 3 Strix Edition
asus-rog-phone-6|ASUS ROG Phone 6
asus-rog-phone-6d|ASUS ROG Phone 6D
asus-rog-phone-7|ASUS ROG Phone 7
asus-rog-phone-8|ASUS ROG Phone 8
redmagic-7s-pro|REDMAGIC 7S Pro
redmagic-8-pro|REDMAGIC 8 Pro
redmagic-8s-pro|REDMAGIC 8S Pro
redmagic-9-pro|REDMAGIC 9 Pro
redmagic-9s-pro|REDMAGIC 9S Pro
redmagic-10-pro|REDMAGIC 10 Pro (not Japan)
redmagic-10-air|REDMAGIC 10 Air
redmagic-10s-pro|REDMAGIC 10S Pro
redmagic-11-pro|REDMAGIC 11 Pro
redmagic-11-air|REDMAGIC 11 Air
redmagic-11s-pro|REDMAGIC 11S Pro
redmagic-12-pro|REDMAGIC 12 Pro
realme-gt-neo5|realme GT Neo5
realme-gt3|realme GT3
realme-gt5|realme GT5
tecno-pova-5-pro-5g|TECNO POVA 5 Pro 5G (Dark Illusion)
asus-rog-phone|ASUS ROG Phone
razer-phone-2|Razer Phone 2|RZ35-0259
lenovo-legion-phone-duel|Lenovo Legion Phone Duel
lenovo-legion-phone-duel-2|Lenovo Legion Phone Duel 2|L70081
black-shark-5-pro|Black Shark 5 Pro
asus-rog-phone-5|ASUS ROG Phone 5|ZS673KS
asus-rog-phone-5s|ASUS ROG Phone 5s|ZS676KS
black-shark-4-pro|Black Shark 4 Pro (Cosmos Black)
redmagic-7-pro|REDMAGIC 7 Pro
    """.trimIndent().lines().map { row ->
        val fields = row.split('|')
        RgbPreviewProfile(fields[0], fields[1], fields.getOrNull(2)?.takeIf { it.isNotBlank() },
            if (fields.getOrNull(3) == "WAIT_RGB") RgbEvidence.WAIT_RGB else RgbEvidence.RGB_DOCUMENTED)
    }.also { rows -> require(rows.map { it.id }.distinct().size == rows.size) }
    fun profiles(): List<RgbPreviewProfile> = catalog.toList()
    fun sample(selectedId: String?, color: Rgb, brightness: Int): RgbPreviewSample {
        val profile = catalog.firstOrNull { it.id == selectedId && it.evidence == RgbEvidence.RGB_DOCUMENTED }
        return RgbPreviewSample(profile, color, brightness)
    }
}
