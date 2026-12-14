// SPDX-License-Identifier: GPL-3.0-only
package com.embasic.rgbstudio.hardware

/** Presentation evidence only: a local API result is not physical disk or crash durability proof. */
enum class PreferenceValueSource {
    STORAGE_VALUE, MISSING_DEFAULT, INVALID_DEFAULT, PROCESS_SELECTION, UNCONFIRMED, STALE;

    companion object {
        fun fromRead(value: String?, success: Boolean, valid: Boolean): PreferenceValueSource = when {
            !success -> UNCONFIRMED
            value == null -> MISSING_DEFAULT
            valid -> STORAGE_VALUE
            else -> INVALID_DEFAULT
        }

        /** Current receipt takes precedence over a read; inactive windows never claim freshness. */
        fun visible(active: Boolean, hasSelection: Boolean, readReady: Boolean,
                    observed: PreferenceValueSource?): PreferenceValueSource = when {
            !active -> STALE
            hasSelection -> PROCESS_SELECTION
            !readReady -> UNCONFIRMED
            observed == STORAGE_VALUE || observed == MISSING_DEFAULT || observed == INVALID_DEFAULT -> observed
            else -> UNCONFIRMED
        }
    }
}
