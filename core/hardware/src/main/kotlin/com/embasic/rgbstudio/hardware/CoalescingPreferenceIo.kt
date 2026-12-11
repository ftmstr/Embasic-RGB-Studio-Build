// SPDX-License-Identifier: GPL-3.0-only
package com.embasic.rgbstudio.hardware

import java.util.concurrent.Executor

/** One process-local coordinator, exclusively backed by a dedicated asynchronous executor.
 *  At most one drain, four pending slots (two keys x read/write) and two desired values.
 *  Replaced callbacks are deliberately dropped; a desired value is not a disk receipt.
 */
class CoalescingPreferenceIo(private val executor: Executor,
                            private val readValue: (PreferenceKey) -> String?,
                            private val commitValue: (PreferenceKey, String) -> Boolean) {
    private data class Slot(val key: PreferenceKey, val write: Boolean)
    private val lock = Any()
    private val pending = linkedMapOf<Slot, () -> Unit>()
    private val desired = mutableMapOf<PreferenceKey, String>()
    private var scheduled = false

    fun read(key: PreferenceKey, done: (String?) -> Unit): Boolean = synchronized(lock) {
        offer(Slot(key, false)) {
            val value = synchronized(lock) { desired[key] }
                ?: LocalRuntime.attempt<String?>(null) { readValue(key) }
            done(value)
        }
    }

    fun write(key: PreferenceKey, value: String, done: (Boolean) -> Unit): Boolean = synchronized(lock) {
        val prior = desired.put(key, value)
        val accepted = offer(Slot(key, true)) {
            done(LocalRuntime.attempt(false) { commitValue(key, value) })
        }
        if (!accepted) {
            if (prior == null) desired.remove(key) else desired[key] = prior
        }
        accepted
    }

    // Called with lock held; the production executor never runs tasks on its caller.
    private fun offer(slot: Slot, work: () -> Unit): Boolean {
        pending[slot] = work
        if (scheduled) return true
        scheduled = true
        val accepted = LocalRuntime.attempt(false) { executor.execute { drain() }; true }
        if (!accepted) { pending.remove(slot); scheduled = false }
        return accepted
    }

    private fun drain() {
        while (true) {
            val work = synchronized(lock) {
                val entries = pending.entries.iterator()
                if (!entries.hasNext()) { scheduled = false; return }
                val next = entries.next().value
                entries.remove()
                next
            }
            // Do not hold the state lock during disk operations or callback delivery.
            LocalRuntime.attempt(Unit, work)
        }
    }
}
