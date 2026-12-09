// SPDX-License-Identifier: GPL-3.0-only
package com.embasic.rgbstudio.hardware

/** Process-scoped admission. Retirement never releases an in-flight call. */
class ProcessProbeAdmission {
    class Owner internal constructor(internal val admission: ProcessProbeAdmission) {
        internal var retired = false
    }
    class Lease internal constructor(internal val owner: Owner)
    private var current: Lease? = null

    fun newOwner(): Owner = Owner(this)

    @Synchronized fun acquire(owner: Owner): Lease? {
        if (owner.admission !== this || owner.retired || current != null) return null
        return Lease(owner).also { current = it }
    }

    @Synchronized fun retire(owner: Owner) {
        if (owner.admission === this) owner.retired = true
    }

    /** Called only after the operation returns/throws, or submission is rejected. */
    @Synchronized fun release(lease: Lease): Boolean {
        if (current !== lease) return false
        current = null
        return true
    }
}
