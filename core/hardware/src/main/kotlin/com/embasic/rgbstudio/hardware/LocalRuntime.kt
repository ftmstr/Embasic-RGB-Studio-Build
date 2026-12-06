// SPDX-License-Identifier: GPL-3.0-only
package com.embasic.rgbstudio.hardware

/** Optional local services must not prevent the core UI from opening. Fatal VM errors are not swallowed. */
object LocalRuntime {
    fun <T> attempt(fallback: T, operation: () -> T): T = try {
        operation()
    } catch (_: Exception) {
        fallback
    } catch (_: LinkageError) {
        fallback
    }
}

/** Add/remove operations are owned by the UI thread; rollback includes the failing add. */
class LocalSubscriptions private constructor(private val removals: MutableList<() -> Unit>) {
    data class Hook(val add: () -> Unit, val remove: () -> Unit)
    fun close() {
        val pending = removals.toList().asReversed()
        removals.clear()
        pending.forEach { LocalRuntime.attempt(Unit, it) }
    }
    companion object {
        fun install(vararg hooks: Hook): LocalSubscriptions? {
            val session = LocalSubscriptions(mutableListOf())
            for (hook in hooks) {
                session.removals.add(hook.remove)
                if (!LocalRuntime.attempt(false) { hook.add(); true }) {
                    session.close()
                    return null
                }
            }
            return session
        }
    }
}

/** UI-thread generation fence. A stale or disposed probe cannot update diagnostics. */
class DiagnosticEpoch {
    var active = true
        private set
    private var generation = 0L
    fun invalidate() { generation++ }
    fun ticket(): Long = generation
    fun accepts(ticket: Long): Boolean = active && ticket == generation
    fun dispose() { active = false; invalidate() }
}

/** Local storage adapter; accepted write is not proof of disk durability. */
class LocalStringPreferences(
    private val readValue: (String) -> String?,
    private val writeValue: (String, String) -> Unit
) {
    fun read(key: String): String? = LocalRuntime.attempt<String?>(null) { readValue(key) }
    fun write(key: String, value: String): Boolean = LocalRuntime.attempt(false) {
        writeValue(key, value)
        true
    }
}
