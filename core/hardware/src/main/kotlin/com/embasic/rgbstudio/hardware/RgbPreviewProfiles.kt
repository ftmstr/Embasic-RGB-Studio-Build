// SPDX-License-Identifier: GPL-3.0-only
package com.embasic.rgbstudio.hardware

/** Public research labels only, not runtime device identification or API authorization. */
enum class RgbEvidence { RGB_DOCUMENTED, WAIT_RGB }
enum class RgbGeometry { GENERIC, DUAL_RING, LOGO, TRIANGLE, WINDOW, GAMING }
data class RgbPreviewProfile(val id: String, val label: String, val productCode: String?, val evidence: RgbEvidence, val geometry: RgbGeometry)
data class RgbPreviewSample(val profile: RgbPreviewProfile?, val color: Rgb, val brightness: Int) {
    init { require(brightness in 0..20) }
    val geometry: RgbGeometry get() = profile?.geometry ?: RgbGeometry.GENERIC
    val physicalLocked: Boolean get() = true
    val runtimeVerified: Boolean get() = false
    val authorizedApiVerified: Boolean get() = false
    val displayColor: Rgb get() = Rgb(color.red * brightness / 100, color.green * brightness / 100, color.blue * brightness / 100)
}
/** Explicit UI selection only. No Build identity, IPC, permissions, timers or hardware transport. */
object RgbOnlyPreview {
    private val catalog = GeneratedRgbPreview.rows
    fun profiles(): List<RgbPreviewProfile> = catalog.toList()
    fun sample(selectedId: String?, color: Rgb, brightness: Int): RgbPreviewSample {
        val profile = catalog.firstOrNull { it.id == selectedId && it.evidence == RgbEvidence.RGB_DOCUMENTED }
        return RgbPreviewSample(profile, color, brightness)
    }
}
