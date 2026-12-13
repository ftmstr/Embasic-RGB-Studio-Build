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
    private var clock: () -> Long = PreferenceWait::now
    constructor(executor: Executor, readValue: (PreferenceKey) -> String?,
                commitValue: (PreferenceKey, String) -> Boolean, clock: () -> Long) :
        this(executor, readValue, commitValue) { this.clock = clock }
    private data class Slot(val key: PreferenceKey, val write: Boolean)
    private val lock = Any()
    private val pending = linkedMapOf<Slot, () -> Unit>()
    enum class State { PENDING, COMMIT_CONFIRMED, FAILED }
    /** Immutable identity receipt for the latest admitted selection; not crash durability. */
    class Receipt internal constructor(val value: String, val state: State, val retried: Boolean = false, val startedAtMs: Long = PreferenceWait.now()) {
        val canRetry: Boolean get() = state == State.FAILED && !retried
    }
    class Observer internal constructor(internal val displaced: () -> Unit, internal val changed: () -> Unit,
                                        internal val issuer: Any) {
        internal var retired = false // guarded by the issuing coordinator lock
    }
    private val issuer = Any()
    private val desired = mutableMapOf<PreferenceKey, Receipt>()
    private var observer: Observer? = null

    fun receipt(key: PreferenceKey): Receipt? = synchronized(lock) { desired[key] }
    fun receipts(): Map<PreferenceKey, Receipt> = synchronized(lock) { desired.toMap() }
    /** Only one resumed owner is retained. Notifications are hints; re-read current receipts. */
    fun observe(changed: () -> Unit): Observer = observe({}, changed)
    fun observe(onDisplaced: () -> Unit, changed: () -> Unit): Observer {
        val (fresh, prior) = synchronized(lock) {
            val old = observer
            val next = Observer(onDisplaced, changed, issuer)
            observer = next
            next to old
        }
        prior?.let { LocalRuntime.attempt(Unit, it.displaced) }
        return fresh
    }
    /** Explicit handoff only. Rotate the displaced live token; old actions cannot use it again. */
    fun reacquire(expected: Observer): Observer? {
        val (fresh, prior) = synchronized(lock) {
            if (expected.issuer !== issuer || expected.retired || observer === expected) return null
            expected.retired = true
            val old = observer
            val next = Observer(expected.displaced, expected.changed, issuer)
            observer = next
            next to old
        }
        prior?.let { LocalRuntime.attempt(Unit, it.displaced) }
        return fresh
    }
    /** Null means this owner no longer has current status authority. */
    fun receiptsForOwner(owner: Observer): Map<PreferenceKey, Receipt>? = synchronized(lock) {
        if (observer === owner) desired.toMap() else null
    }
    fun stopObserving(owner: Observer) = synchronized(lock) {
        if (owner.issuer === issuer) {
            owner.retired = true
            if (observer === owner) observer = null
        }
    }
    fun isObserving(owner: Observer): Boolean = synchronized(lock) { observer === owner }
    private var scheduled = false

    fun read(key: PreferenceKey, done: (String?) -> Unit): Boolean = synchronized(lock) {
        offer(Slot(key, false)) {
            val value = synchronized(lock) { desired[key]?.value }
                ?: LocalRuntime.attempt<String?>(null) { readValue(key) }
            done(value)
        }
    }

    /** Successful null means no stored value; failure is not a default value. */
    data class ReadResult(val value: String?, val success: Boolean)

    /** Latest owner only; replaced pending reads still occupy one slot per key. */
    fun readForOwner(key: PreferenceKey, owner: Observer, done: (ReadResult) -> Unit): Boolean = synchronized(lock) {
        if (observer !== owner) return@synchronized false
        offer(Slot(key, false)) work@{
            val initial = synchronized(lock) {
                if (observer !== owner) return@work
                desired[key]?.value
            }
            val result = if (initial != null) ReadResult(initial, true)
                else LocalRuntime.attempt(ReadResult(null, false)) { ReadResult(readValue(key), true) }
            val current = synchronized(lock) {
                if (observer !== owner) return@work
                desired[key]?.let { ReadResult(it.value, true) } ?: result
            }
            // Delivery may be delayed: the UI must recheck owner and revision.
            done(current)
        }
    }

    fun write(key: PreferenceKey, value: String, done: (Boolean) -> Unit): Boolean = synchronized(lock) {
        writeLocked(key, value, false, done)
    }

    /** Atomically gate UI selections against the current observer. */
    fun writeForOwner(key: PreferenceKey, value: String, owner: Observer, done: (Boolean) -> Unit): Boolean = synchronized(lock) {
        if (observer !== owner) return@synchronized false
        writeLocked(key, value, false, done)
    }

    /** One admitted explicit retry per selection, only for the current owner and exact failed receipt. */
    fun retry(key: PreferenceKey, expected: Receipt, owner: Observer): Boolean = synchronized(lock) {
        if (observer !== owner || desired[key] !== expected || !expected.canRetry) return@synchronized false
        writeLocked(key, expected.value, true) {}
    }

    private fun writeLocked(key: PreferenceKey, value: String, retried: Boolean, done: (Boolean) -> Unit): Boolean {
        val request = Receipt(value, State.PENDING, retried, clock())
        val prior = desired.put(key, request)
        val accepted = offer(Slot(key, true)) {
            val success = LocalRuntime.attempt(false) { commitValue(key, value) }
            val notify = synchronized(lock) {
                if (desired[key] !== request) null else {
                    desired[key] = Receipt(value, if (success) State.COMMIT_CONFIRMED else State.FAILED, retried, request.startedAtMs)
                    observer
                }
            }
            // A captured observer can be replaced before delivery. Its owner must recheck identity.
            notify?.let { LocalRuntime.attempt(Unit, it.changed) }
            done(success)
        }
        if (!accepted) {
            if (prior == null) desired.remove(key) else desired[key] = prior
        }
        return accepted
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

/** UI-thread-only read recovery, one explicit retry per key per activation. */
class PreferenceReadRecovery(private val clock: () -> Long = PreferenceWait::now) {
    enum class State { PENDING, READY, FAILED, EXHAUSTED }
    private val states = mutableMapOf<PreferenceKey, State>()
    private val retried = mutableSetOf<PreferenceKey>()
    private val started = mutableMapOf<PreferenceKey, Long>()
    fun pendingSince(key: PreferenceKey): Long? = started[key]?.takeIf { states[key] == State.PENDING }
    fun state(key: PreferenceKey): State? = states[key]
    fun snapshot(): Map<PreferenceKey, State> = states.toMap()
    fun begin(key: PreferenceKey, retry: Boolean): Boolean {
        if (retry) {
            if (states[key] != State.FAILED || !retried.add(key)) return false
        } else if (states.containsKey(key)) return false
        states[key] = State.PENDING
        started[key] = clock()
        return true
    }
    fun finish(key: PreferenceKey, success: Boolean) {
        if (states[key] != State.PENDING) return
        started.remove(key)
        states[key] = if (success) State.READY else if (key in retried) State.EXHAUSTED else State.FAILED
    }
    /** Same resumed lifecycle: retain failure and retry budget, refresh only eligible reads. */
    fun prepareReacquisition() {
        for (key in PreferenceKey.values()) {
            when (states[key]) {
                State.FAILED, State.EXHAUSTED -> Unit
                State.PENDING -> if (key in retried) states[key] = State.EXHAUSTED else states.remove(key)
                else -> states.remove(key)
            }
        }
        started.clear()
    }
    fun supersede(key: PreferenceKey) { started.remove(key); states[key] = State.READY }
}

/** Presentation-only deadline: never changes a receipt or cancels I/O. */
object PreferenceWait {
    const val LIMIT_MS = 5000L
    fun now(): Long = System.nanoTime() / 1_000_000L
    data class Snapshot(val readDelayed: Set<PreferenceKey>, val writeDelayed: Set<PreferenceKey>, val nextDelayMs: Long?)
    fun evaluate(reads: PreferenceReadRecovery, receipts: Map<PreferenceKey, CoalescingPreferenceIo.Receipt>, nowMs: Long): Snapshot {
        val readDelayed = mutableSetOf<PreferenceKey>()
        val writeDelayed = mutableSetOf<PreferenceKey>()
        var next: Long? = null
        fun visit(key: PreferenceKey, start: Long, delayed: MutableSet<PreferenceKey>) {
            val remaining = LIMIT_MS - (nowMs - start).coerceAtLeast(0L)
            if (remaining <= 0L) delayed.add(key) else next = minOf(next ?: remaining, remaining)
        }
        for (key in PreferenceKey.values()) {
            reads.pendingSince(key)?.let { visit(key, it, readDelayed) }
            receipts[key]?.takeIf { it.state == CoalescingPreferenceIo.State.PENDING }?.let { visit(key, it.startedAtMs, writeDelayed) }
        }
        return Snapshot(readDelayed.toSet(), writeDelayed.toSet(), next)
    }
}
