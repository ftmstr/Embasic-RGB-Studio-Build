package com.embasic.rgbstudio.hardware

import java.util.Locale

data class DeviceIdentity(val manufacturer: String, val brand: String, val model: String,
    val device: String, val sdk: Int, val fingerprint: String, val display: String,
    val incremental: String)
enum class DeviceMatch { TARGET_CANDIDATE, SIBLING_ONLY, UNKNOWN }
object DeviceMatcher {
    fun classify(d: DeviceIdentity): DeviceMatch {
        val maker = d.manufacturer.trim().lowercase(Locale.ROOT)
        val brand = d.brand.trim().lowercase(Locale.ROOT)
        if (maker !in setOf("xiaomi", "poco", "redmi") || brand !in setOf("xiaomi", "poco", "redmi")) return DeviceMatch.UNKNOWN
        if (d.device.equals("klee", true)) return DeviceMatch.SIBLING_ONLY
        val m = d.model.trim().lowercase(Locale.ROOT)
        return if (d.device.equals("dash", true) && m in setOf("2602bpc18g", "poco x8 pro max", "redmi turbo 5 max") && d.sdk >= 36 && d.fingerprint.isNotBlank()) DeviceMatch.TARGET_CANDIDATE else DeviceMatch.UNKNOWN
    }
}
enum class Privilege { OFFLINE, ROOT_REJECTED, OTHER_UID, DENIED, ADB_AUTHORIZED, ERROR }
object PrivilegePolicy {
    fun classify(alive: Boolean, uid: Int?, granted: Boolean): Privilege = when {
        !alive -> Privilege.OFFLINE
        uid == null -> Privilege.ERROR
        uid == 0 -> Privilege.ROOT_REJECTED
        uid != 2000 -> Privilege.OTHER_UID
        !granted -> Privilege.DENIED
        else -> Privilege.ADB_AUTHORIZED
    }
}
enum class BinderState { NOT_CHECKED, MISSING, DEAD, DESCRIPTOR_MISMATCH, PRESENT_UNVERIFIED, ERROR }
const val LIGHTS_DESCRIPTOR = "miui.lights.ILightsManager"
fun classifyBinder(present: Boolean, alive: Boolean, descriptor: String?): BinderState = when {
    !present -> BinderState.MISSING
    !alive -> BinderState.DEAD
    descriptor != LIGHTS_DESCRIPTOR -> BinderState.DESCRIPTOR_MISMATCH
    else -> BinderState.PRESENT_UNVERIFIED
}
data class DiagnosticSnapshot(val match: DeviceMatch, val privilege: Privilege, val binder: BinderState)
fun mayInspect(match: DeviceMatch, privilege: Privilege): Boolean = match == DeviceMatch.TARGET_CANDIDATE && privilege == Privilege.ADB_AUTHORIZED

enum class ProbeBlock { DEVICE, PERMISSION, BINDER, THERMAL, BATTERY, FRAME, FIRMWARE_UNVERIFIED, CALLER_UNVERIFIED, TIMEOUT_UNVERIFIED, STOP_UNVERIFIED, RESTORE_UNVERIFIED, TRANSPORT_DISABLED }
/** Evidence flags are planning inputs, not permission or proof. No physical write transport exists in TUR002. */
data class ProbeEvidence(val exactFirmware: Boolean = false, val authorizedCaller: Boolean = false,
    val hardwareTimeout: Boolean = false, val stopObserved: Boolean = false, val restoreObserved: Boolean = false)
object StaticProbeGate {
    fun blockers(snapshot: DiagnosticSnapshot, frame: Frame, thermalOk: Boolean, batteryOk: Boolean,
        evidence: ProbeEvidence = ProbeEvidence()): Set<ProbeBlock> = buildSet {
        if (snapshot.match != DeviceMatch.TARGET_CANDIDATE) add(ProbeBlock.DEVICE)
        if (snapshot.privilege != Privilege.ADB_AUTHORIZED) add(ProbeBlock.PERMISSION)
        if (snapshot.binder != BinderState.PRESENT_UNVERIFIED) add(ProbeBlock.BINDER)
        if (!thermalOk) add(ProbeBlock.THERMAL)
        if (!batteryOk) add(ProbeBlock.BATTERY)
        if (!ProbePolicy.allows(frame, true, true, true) || frame.first == Rgb.OFF) add(ProbeBlock.FRAME)
        if (!evidence.exactFirmware) add(ProbeBlock.FIRMWARE_UNVERIFIED)
        if (!evidence.authorizedCaller) add(ProbeBlock.CALLER_UNVERIFIED)
        if (!evidence.hardwareTimeout) add(ProbeBlock.TIMEOUT_UNVERIFIED)
        if (!evidence.stopObserved) add(ProbeBlock.STOP_UNVERIFIED)
        if (!evidence.restoreObserved) add(ProbeBlock.RESTORE_UNVERIFIED)
        add(ProbeBlock.TRANSPORT_DISABLED)
    }
}
class ReadOnlyHardwareBackend : RgbHardwareController {
    override val capabilities = HardwareCapabilities(Access.PHYSICAL_UNVERIFIED, false, false)
    override fun apply(frame: Frame) = Outcome.REJECTED
    override fun stop() = Outcome.UNAVAILABLE // not an observed physical off
}
