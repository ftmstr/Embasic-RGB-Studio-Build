// SPDX-License-Identifier: GPL-3.0-only
package com.embasic.rgbstudio.hardware

import java.util.Collections

/** Detached presentation snapshot. Values and identity tokens are not cloned; callers
 * supply immutable value/receipt types. This does not grant action admission. */
class PreferenceUiSnapshot<L,T,O,R,S> private constructor(
    val language:L, val theme:T, val owner:O?, val actionsEnabled:Boolean,
    val receipts:Map<PreferenceKey,R>, val readStates:Map<PreferenceKey,S>,
    val readOrigins:Map<PreferenceKey,PreferenceValueSource>,
    val readDelayed:Set<PreferenceKey>, val writeDelayed:Set<PreferenceKey>) {
    companion object {
        fun <L,T,O,R,S> capture(language:L, theme:T, owner:O?, active:Boolean,
            receipts:Map<PreferenceKey,R>, readStates:Map<PreferenceKey,S>,
            readOrigins:Map<PreferenceKey,PreferenceValueSource>,
            readDelayed:Set<PreferenceKey>, writeDelayed:Set<PreferenceKey>):PreferenceUiSnapshot<L,T,O,R,S> =
            PreferenceUiSnapshot(language,theme,owner,active && owner != null,
                Collections.unmodifiableMap(LinkedHashMap(receipts)),
                Collections.unmodifiableMap(LinkedHashMap(readStates)),
                Collections.unmodifiableMap(LinkedHashMap(readOrigins)),
                Collections.unmodifiableSet(LinkedHashSet(readDelayed)),
                Collections.unmodifiableSet(LinkedHashSet(writeDelayed)))
    }
}
