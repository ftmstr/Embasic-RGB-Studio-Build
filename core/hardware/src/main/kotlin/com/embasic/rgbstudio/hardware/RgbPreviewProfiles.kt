// SPDX-License-Identifier: GPL-3.0-only
package com.embasic.rgbstudio.hardware

/** Public research labels only, not runtime device identification or API authorization. */
enum class RgbEvidence { RGB_DOCUMENTED, WAIT_RGB }
enum class RgbGeometry { GENERIC, DUAL_RING, LOGO, TRIANGLE, WINDOW, GAMING, X_RGB, STRIP_RGB, DIGITS_03, MECHA_LOOP, FOUR_STRIPS, EAGLE_EYE, EAGLE_EYE_FAN, FAN_LOGO_X, CROSSHAIR_STRIPS, HALO_FAN_TRIGGERS, FLASH_RING, FRAME_FAN_LOGO_TRIGGERS, FAN_RING }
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

/** Normalized schematic segments, not device measurements or independent hardware zones. */
data class RgbPreviewSegment(val ax: Float, val ay: Float, val bx: Float, val by: Float) {
    init { require(listOf(ax, ay, bx, by).all { it.isFinite() && it in -1f..1f }) }
}
object RgbSchematic {
    fun segments(geometry: RgbGeometry): List<RgbPreviewSegment> = when (geometry) {
        RgbGeometry.X_RGB -> listOf(RgbPreviewSegment(-.85f,-.8f,.85f,.8f),RgbPreviewSegment(-.85f,.8f,.85f,-.8f))
        RgbGeometry.STRIP_RGB -> listOf(RgbPreviewSegment(-.9f,.25f,.9f,-.25f))
        // Only the color-adjustable 03 motif. No battery bar or non-color-adjustable fan-like light.
        RgbGeometry.DIGITS_03 -> listOf(
            RgbPreviewSegment(-.9f,-.7f,-.2f,-.7f),RgbPreviewSegment(-.2f,-.7f,-.2f,.7f),
            RgbPreviewSegment(-.2f,.7f,-.9f,.7f),RgbPreviewSegment(-.9f,.7f,-.9f,-.7f),
            RgbPreviewSegment(.2f,-.7f,.9f,-.7f),RgbPreviewSegment(.9f,-.7f,.9f,.7f),
            RgbPreviewSegment(.2f,0f,.9f,0f),RgbPreviewSegment(.2f,.7f,.9f,.7f))
        // Generalized C-shaped loop, not an exact device outline.
        RgbGeometry.MECHA_LOOP -> listOf(
            RgbPreviewSegment(.65f,-.7f,-.35f,-.7f),RgbPreviewSegment(-.35f,-.7f,-.8f,-.3f),
            RgbPreviewSegment(-.8f,-.3f,-.8f,.3f),RgbPreviewSegment(-.8f,.3f,-.35f,.7f),
            RgbPreviewSegment(-.35f,.7f,.65f,.7f))
        // Dark Flare only: two long and two short strips, same preview color.
        RgbGeometry.FOUR_STRIPS -> listOf(
            RgbPreviewSegment(-.8f,-.75f,-.8f,.75f),RgbPreviewSegment(.8f,-.75f,.8f,.75f),
            RgbPreviewSegment(-.35f,-.35f,-.35f,.35f),RgbPreviewSegment(.35f,-.35f,.35f,.35f))
        // Approximate static single-eye motif; not a measured LED map.
        RgbGeometry.EAGLE_EYE -> listOf(
            RgbPreviewSegment(-0.85f,-0.15f,0.45f,-0.85f),
            RgbPreviewSegment(0.45f,-0.85f,0.82f,-0.48f),
            RgbPreviewSegment(0.82f,-0.48f,0.48f,0.05f),
            RgbPreviewSegment(0.48f,0.05f,-0.38f,0.36f),
            RgbPreviewSegment(-0.36f,-0.35f,-0.12f,-0.05f),
            RgbPreviewSegment(-0.12f,-0.05f,0.18f,-0.02f),
            RgbPreviewSegment(0.18f,-0.02f,0.43f,-0.3f))
        // GT: one eye plus two open fan-ring arcs, no illuminated blades.
        RgbGeometry.EAGLE_EYE_FAN -> listOf(
            RgbPreviewSegment(-0.1f,-0.55f,0.68f,-0.95f),
            RgbPreviewSegment(0.68f,-0.95f,0.92f,-0.65f),
            RgbPreviewSegment(0.92f,-0.65f,0.58f,-0.34f),
            RgbPreviewSegment(0.58f,-0.34f,0.04f,-0.34f),
            RgbPreviewSegment(0.18f,-0.65f,0.35f,-0.48f),
            RgbPreviewSegment(0.35f,-0.48f,0.58f,-0.58f),
            RgbPreviewSegment(-0.64f,-0.08f,-0.87f,0.12f),
            RgbPreviewSegment(-0.87f,0.12f,-0.87f,0.48f),
            RgbPreviewSegment(-0.87f,0.48f,-0.64f,0.7f),
            RgbPreviewSegment(-0.48f,-0.08f,-0.25f,0.12f),
            RgbPreviewSegment(-0.25f,0.12f,-0.25f,0.48f),
            RgbPreviewSegment(-0.25f,0.48f,-0.48f,0.7f))
        // Non-Japan REDMAGIC 10 Pro: symbolic fan ring, branding stroke and X motif.
        // Coordinates are abstract, not measured positions; no independently controlled zones.
        RgbGeometry.FAN_LOGO_X -> listOf(
            RgbPreviewSegment(-.65f,-.85f,-.35f,-.85f),RgbPreviewSegment(-.35f,-.85f,-.2f,-.7f),
            RgbPreviewSegment(-.2f,-.7f,-.2f,-.4f),RgbPreviewSegment(-.2f,-.4f,-.35f,-.25f),
            RgbPreviewSegment(-.35f,-.25f,-.65f,-.25f),RgbPreviewSegment(-.65f,-.25f,-.8f,-.4f),
            RgbPreviewSegment(-.8f,-.4f,-.8f,-.7f),RgbPreviewSegment(-.8f,-.7f,-.65f,-.85f),
            RgbPreviewSegment(-.65f,.02f,.65f,.02f),
            RgbPreviewSegment(-.38f,.3f,.38f,.85f),RgbPreviewSegment(-.38f,.85f,.38f,.3f))
        // GT 50 Pro: four symbolic crosshair-style LED strips around an empty center.
        // Not a measured layout; the liquid-cooling channels are not drawn as LEDs.
        RgbGeometry.CROSSHAIR_STRIPS -> listOf(
            RgbPreviewSegment(-.85f,-.8f,-.3f,-.25f),
            RgbPreviewSegment(.85f,-.8f,.3f,-.25f),
            RgbPreviewSegment(-.85f,.8f,-.3f,.25f),
            RgbPreviewSegment(.85f,.8f,.3f,.25f))
        // REDMAGIC 12 Pro: symbolic cooling halo, fan-light ring and trigger strokes.
        // Abstract arrangement only; no measured positions, coolant paths or blade lights.
        RgbGeometry.HALO_FAN_TRIGGERS -> listOf(
            RgbPreviewSegment(-.30f,.00f,.10f,.00f),RgbPreviewSegment(.10f,.00f,.35f,.25f),
            RgbPreviewSegment(.35f,.25f,.35f,.55f),RgbPreviewSegment(.35f,.55f,.10f,.80f),
            RgbPreviewSegment(.10f,.80f,-.30f,.80f),RgbPreviewSegment(-.30f,.80f,-.55f,.55f),
            RgbPreviewSegment(-.55f,.55f,-.55f,.25f),RgbPreviewSegment(-.55f,.25f,-.30f,.00f),
            RgbPreviewSegment(-.50f,-.80f,-.30f,-.80f),RgbPreviewSegment(-.30f,-.80f,-.18f,-.68f),
            RgbPreviewSegment(-.18f,-.68f,-.18f,-.48f),RgbPreviewSegment(-.18f,-.48f,-.30f,-.36f),
            RgbPreviewSegment(-.30f,-.36f,-.50f,-.36f),RgbPreviewSegment(-.50f,-.36f,-.62f,-.48f),
            RgbPreviewSegment(-.62f,-.48f,-.62f,-.68f),RgbPreviewSegment(-.62f,-.68f,-.50f,-.80f),
            RgbPreviewSegment(.85f,-.80f,.85f,-.40f),RgbPreviewSegment(.85f,.40f,.85f,.80f))
        // REDMAGIC 10 Air: only the documented multicolor ring around the flash module.
        // Small symbolic ring, empty center; no white camera flash, fan, logo or triggers.
        RgbGeometry.FLASH_RING -> listOf(
            RgbPreviewSegment(-.48f,-.82f,-.28f,-.82f),RgbPreviewSegment(-.28f,-.82f,-.14f,-.68f),
            RgbPreviewSegment(-.14f,-.68f,-.14f,-.48f),RgbPreviewSegment(-.14f,-.48f,-.28f,-.34f),
            RgbPreviewSegment(-.28f,-.34f,-.48f,-.34f),RgbPreviewSegment(-.48f,-.34f,-.62f,-.48f),
            RgbPreviewSegment(-.62f,-.48f,-.62f,-.68f),RgbPreviewSegment(-.62f,-.68f,-.48f,-.82f))
        // REDMAGIC 11 Pro: symbolic fan ring, branding stroke, triggers and frame strip.
        // No measured placement, coolant illumination, physical transport or separate zones.
        RgbGeometry.FRAME_FAN_LOGO_TRIGGERS -> listOf(
            RgbPreviewSegment(-.50f,-.82f,-.30f,-.82f),RgbPreviewSegment(-.30f,-.82f,-.16f,-.68f),
            RgbPreviewSegment(-.16f,-.68f,-.16f,-.48f),RgbPreviewSegment(-.16f,-.48f,-.30f,-.34f),
            RgbPreviewSegment(-.30f,-.34f,-.50f,-.34f),RgbPreviewSegment(-.50f,-.34f,-.64f,-.48f),
            RgbPreviewSegment(-.64f,-.48f,-.64f,-.68f),RgbPreviewSegment(-.64f,-.68f,-.50f,-.82f),
            RgbPreviewSegment(-.52f,.58f,.42f,.58f),RgbPreviewSegment(.85f,-.85f,.85f,-.48f),
            RgbPreviewSegment(.85f,.48f,.85f,.85f),RgbPreviewSegment(-.85f,-.32f,-.85f,.32f))
        // REDMAGIC 10S Pro: conservative symbolic fan-light ring only.
        // No blade lighting, logo, triggers or independent hardware regions inferred.
        RgbGeometry.FAN_RING -> listOf(
            RgbPreviewSegment(-.55f,-.86f,-.25f,-.86f),RgbPreviewSegment(-.25f,-.86f,-.05f,-.66f),
            RgbPreviewSegment(-.05f,-.66f,-.05f,-.36f),RgbPreviewSegment(-.05f,-.36f,-.25f,-.16f),
            RgbPreviewSegment(-.25f,-.16f,-.55f,-.16f),RgbPreviewSegment(-.55f,-.16f,-.75f,-.36f),
            RgbPreviewSegment(-.75f,-.36f,-.75f,-.66f),RgbPreviewSegment(-.75f,-.66f,-.55f,-.86f))
        else -> emptyList()
    }
}
