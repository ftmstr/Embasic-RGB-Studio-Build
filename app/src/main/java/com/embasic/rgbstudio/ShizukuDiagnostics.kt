package com.embasic.rgbstudio

import android.content.pm.PackageManager
import android.os.Build
import com.embasic.rgbstudio.hardware.*
import rikka.shizuku.Shizuku
import rikka.shizuku.SystemServiceHelper

/** Read-only discovery; never sends vendor control transactions or shell commands. */
object ShizukuDiagnostics {
    fun identity() = DeviceIdentity(Build.MANUFACTURER, Build.BRAND, Build.MODEL, Build.DEVICE,
        Build.VERSION.SDK_INT, Build.FINGERPRINT, Build.DISPLAY, Build.VERSION.INCREMENTAL)
    fun privilege(): Privilege = try {
        if (!Shizuku.pingBinder()) Privilege.OFFLINE
        else PrivilegePolicy.classify(true, Shizuku.getUid(), Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED)
    } catch (_: Exception) { Privilege.ERROR } catch (_: LinkageError) { Privilege.ERROR }
    fun requestPermission(requestCode: Int): Boolean = try {
        if (DeviceMatcher.classify(identity()) != DeviceMatch.TARGET_CANDIDATE || privilege() != Privilege.DENIED || Shizuku.shouldShowRequestPermissionRationale()) false
        else { Shizuku.requestPermission(requestCode); true }
    } catch (_: Exception) { false } catch (_: LinkageError) { false }
    fun inspect(): DiagnosticSnapshot {
        val match = DeviceMatcher.classify(identity())
        val access = privilege()
        if (!mayInspect(match, access)) return DiagnosticSnapshot(match, access, BinderState.NOT_CHECKED)
        val result = try {
            val binder = SystemServiceHelper.getSystemService(LIGHTS_DESCRIPTOR)
            if (binder == null) BinderState.MISSING
            else if (!binder.pingBinder()) BinderState.DEAD
            else classifyBinder(true, true, binder.interfaceDescriptor)
        } catch (_: Exception) { BinderState.ERROR } catch (_: LinkageError) { BinderState.ERROR }
        // Do not retain a positive observation after revocation or loss.
        val after = privilege()
        return DiagnosticSnapshot(match, after, if (mayInspect(match, after)) result else BinderState.NOT_CHECKED)
    }
}
