// SPDX-License-Identifier: GPL-3.0-only
package com.embasic.rgbstudio.hardware

/** Process-local request codes, never reused before process death. */
class PermissionRequestCodes(start: Int = 2102) {
    init { require(start > 0) }
    private var next: Long = start.toLong()
    @Synchronized fun allocate(): Int? = if (next > Int.MAX_VALUE) null else (next++).toInt()
}

/** UI-thread-only fence for a resumed listener session and its explicit permission request. */
class DiagnosticCallbackFence(private val codes: PermissionRequestCodes) {
    class Session internal constructor()
    private var active: Session? = null
    private var pending: Int? = null

    fun open(): Session? {
        if (active != null) return null
        return Session().also { active = it }
    }
    fun accepts(session: Session): Boolean = active === session
    fun close(session: Session) {
        if (!accepts(session)) return
        active = null
        pending = null
    }
    fun beginPermission(session: Session): Int? {
        if (!accepts(session) || pending != null) return null
        return codes.allocate()?.also { pending = it }
    }
    fun finishPermission(session: Session, code: Int): Boolean {
        if (!accepts(session) || pending != code) return false
        pending = null
        return true
    }
    fun cancelPermission(session: Session) {
        if (accepts(session)) pending = null
    }
}
