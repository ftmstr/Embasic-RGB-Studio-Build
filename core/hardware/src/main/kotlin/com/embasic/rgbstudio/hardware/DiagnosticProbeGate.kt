// SPDX-License-Identifier: GPL-3.0-only
package com.embasic.rgbstudio.hardware

/** UI-thread-only single-flight admission and logical deadline; no new worker on timeout. */
class DiagnosticProbeGate(private val timeoutMillis: Long) {
    init { require(timeoutMillis > 0) }
    data class Ticket internal constructor(val id: Long, val startedAt: Long)
    enum class Completion { ACCEPT, EXPIRED, IGNORED }
    private var sequence = 0L
    private var current: Ticket? = null
    private var disposed = false
    var timedOut = false
        private set

    fun begin(now: Long): Ticket? {
        if (disposed || current != null) return null
        timedOut = false
        return Ticket(++sequence, now).also { current = it }
    }

    fun expire(ticket: Ticket, now: Long): Boolean {
        if (disposed || current != ticket || timedOut || now - ticket.startedAt < timeoutMillis) return false
        timedOut = true
        return true
    }

    fun finish(ticket: Ticket, now: Long): Completion {
        if (disposed || current != ticket) return Completion.IGNORED
        val expired = timedOut || now - ticket.startedAt >= timeoutMillis
        current = null
        timedOut = false
        return if (expired) Completion.EXPIRED else Completion.ACCEPT
    }

    fun dispose() { disposed = true; current = null; timedOut = false }
}
