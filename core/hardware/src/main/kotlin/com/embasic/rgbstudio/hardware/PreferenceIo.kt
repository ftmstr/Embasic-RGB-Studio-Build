// SPDX-License-Identifier: GPL-3.0-only
package com.embasic.rgbstudio.hardware

import java.util.concurrent.Executor
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

enum class PreferenceKey(val storageKey: String) { LANGUAGE("language"), THEME("theme") }

/** One worker with bounded FIFO admission. Never run rejected disk work on caller. */
fun preferenceExecutor() = ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS,
    ArrayBlockingQueue<Runnable>(16), ThreadPoolExecutor.AbortPolicy())

/** Worker callbacks report the backend result, not a guarantee of crash durability. */
class PreferenceIo(private val executor: Executor,
                   private val readValue: (PreferenceKey) -> String?,
                   private val commitValue: (PreferenceKey, String) -> Boolean) {
    fun read(key: PreferenceKey, done: (String?) -> Unit): Boolean = submit {
        done(LocalRuntime.attempt<String?>(null) { readValue(key) })
    }
    fun write(key: PreferenceKey, value: String, done: (Boolean) -> Unit): Boolean = submit {
        done(LocalRuntime.attempt(false) { commitValue(key, value) })
    }
    private fun submit(work: () -> Unit): Boolean = LocalRuntime.attempt(false) {
        executor.execute { work() }
        true
    }
}

/** UI-thread-only identity tickets; a newer choice invalidates only the same key. */
class PreferenceRevision {
    class Ticket internal constructor(internal val key: PreferenceKey)
    private val latest = mutableMapOf<PreferenceKey, Ticket>()
    private var active = true
    fun issue(key: PreferenceKey): Ticket {
        check(active)
        return Ticket(key).also { latest[key] = it }
    }
    fun accepts(ticket: Ticket): Boolean = active && latest[ticket.key] === ticket
    fun dispose() { active = false; latest.clear() }
}
