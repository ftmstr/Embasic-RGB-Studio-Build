// SPDX-License-Identifier: GPL-3.0-only
package com.embasic.rgbstudio.hardware

/** One render projection; never changes read/write state or grants action admission. */
data class PreferenceFrame private constructor(val source: PreferenceValueSource, val statusCurrent: Boolean) {
    val showSelected: Boolean get() = source != PreferenceValueSource.UNCONFIRMED && source != PreferenceValueSource.STALE

    companion object {
        fun resolve(active: Boolean, displayedValue: String, desiredValue: String?, readReady: Boolean,
                    observed: PreferenceValueSource?): PreferenceFrame {
            val source = if (active && desiredValue != null && desiredValue != displayedValue)
                PreferenceValueSource.UNCONFIRMED
            else PreferenceValueSource.visible(active, desiredValue != null, readReady, observed)
            return PreferenceFrame(source, active)
        }
    }
}
