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
    /** Keep the previous published object only when all presentation fields agree.
     * Owner and receipt equality is referential, never value-based. No authority is granted. */
    fun retainOrReplace(next: PreferenceUiSnapshot<L,T,O,R,S>): PreferenceUiSnapshot<L,T,O,R,S> =
        if (language == next.language && theme == next.theme && owner === next.owner &&
            actionsEnabled == next.actionsEnabled && receipts.keys == next.receipts.keys &&
            receipts.all { (key, receipt) -> receipt === next.receipts[key] } &&
            readStates == next.readStates && readOrigins == next.readOrigins &&
            readDelayed == next.readDelayed && writeDelayed == next.writeDelayed) this else next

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
