package com.embasic.rgbstudio

import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.widget.Toast
import com.embasic.rgbstudio.animation.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import com.embasic.rgbstudio.hardware.*
import rikka.shizuku.Shizuku
import java.util.concurrent.Executors
import java.lang.ref.WeakReference

private const val PROBE_TIMEOUT_MS = 5_000L

class MainActivity : ComponentActivity() {
    private companion object {
        val processAdmission = ProcessProbeAdmission()
        val processWorker = Executors.newSingleThreadExecutor()

        fun submitProbe(owner: WeakReference<MainActivity>, lease: ProcessProbeAdmission.Lease,
                        flight: DiagnosticProbeGate.Ticket, ticket: Long, fallback: DiagnosticSnapshot) {
            processWorker.execute {
                val value = try {
                    LocalRuntime.attempt(fallback) { ShizukuDiagnostics.inspect() }
                } finally {
                    processAdmission.release(lease)
                }
                Handler(Looper.getMainLooper()).post {
                    owner.get()?.completeProbe(flight, ticket, fallback, value)
                }
            }
        }
    }
    private val owner = processAdmission.newOwner()
    private var resumed = false
    private val epoch = DiagnosticEpoch()
    private val probe = DiagnosticProbeGate(PROBE_TIMEOUT_MS)
    private val uiHandler = Handler(Looper.getMainLooper())
    private var timeoutTask: Runnable? = null
    private var subscriptions: LocalSubscriptions? = null
    private val identity by lazy {
        DeviceIdentity(Build.MANUFACTURER, Build.BRAND, Build.MODEL, Build.DEVICE,
            Build.VERSION.SDK_INT, Build.FINGERPRINT, Build.DISPLAY, Build.VERSION.INCREMENTAL)
    }
    private var status by mutableStateOf(DiagnosticSnapshot(DeviceMatch.UNKNOWN, Privilege.OFFLINE, BinderState.NOT_CHECKED))
    private var busy by mutableStateOf(false)
    private var permissionMessage by mutableStateOf<Boolean?>(null)

    private fun unavailable(privilege: Privilege = Privilege.OFFLINE) =
        DiagnosticSnapshot(DeviceMatcher.classify(identity), privilege, BinderState.NOT_CHECKED)

    private fun registerDiagnostics() {
        if (!epoch.active || subscriptions != null) return
        // Construct and register optional listeners only after the core content has been installed.
        subscriptions = LocalRuntime.attempt<LocalSubscriptions?>(null) {
            val received = Shizuku.OnBinderReceivedListener { runOnUiThread { invalidate() } }
            val dead = Shizuku.OnBinderDeadListener { runOnUiThread { invalidate() } }
            val permission = Shizuku.OnRequestPermissionResultListener { code, _ ->
                if (code == 2102) runOnUiThread { invalidate() }
            }
            LocalSubscriptions.install(
                LocalSubscriptions.Hook({ Shizuku.addBinderReceivedListener(received) }, { Shizuku.removeBinderReceivedListener(received) }),
                LocalSubscriptions.Hook({ Shizuku.addBinderDeadListener(dead) }, { Shizuku.removeBinderDeadListener(dead) }),
                LocalSubscriptions.Hook({ Shizuku.addRequestPermissionResultListener(permission) }, { Shizuku.removeRequestPermissionResultListener(permission) })
            )
        }
    }

    private fun invalidate() {
        if (!epoch.active || !resumed) return
        epoch.invalidate()
        permissionMessage = null
        status = unavailable(if (probe.timedOut) Privilege.ERROR else Privilege.OFFLINE)
        refresh()
    }

    private fun clearProbeTimeout() {
        timeoutTask?.let { uiHandler.removeCallbacks(it) }
        timeoutTask = null
    }

    private fun refresh() {
        if (!epoch.active || !resumed || subscriptions == null) return
        val flight = probe.begin(SystemClock.elapsedRealtime()) ?: return
        val lease = processAdmission.acquire(owner)
        if (lease == null) {
            probe.finish(flight, SystemClock.elapsedRealtime())
            busy = false
            status = unavailable(Privilege.ERROR)
            return
        }
        busy = true
        val ticket = epoch.ticket()
        val fallback = unavailable(Privilege.ERROR)
        val deadline = Runnable {
            if (epoch.active && probe.expire(flight, SystemClock.elapsedRealtime())) {
                busy = false
                status = fallback
            }
        }
        timeoutTask = deadline
        uiHandler.postDelayed(deadline, PROBE_TIMEOUT_MS)
        val submitted = LocalRuntime.attempt(false) {
            submitProbe(WeakReference(this), lease, flight, ticket, fallback)
            true
        }
        if (!submitted) {
            processAdmission.release(lease)
            probe.finish(flight, SystemClock.elapsedRealtime())
            clearProbeTimeout()
            busy = false
            if (epoch.accepts(ticket)) status = fallback
        }
    }

    private fun completeProbe(flight: DiagnosticProbeGate.Ticket, ticket: Long,
                              fallback: DiagnosticSnapshot, value: DiagnosticSnapshot) {
        when (probe.finish(flight, SystemClock.elapsedRealtime())) {
            DiagnosticProbeGate.Completion.IGNORED -> Unit
            DiagnosticProbeGate.Completion.EXPIRED -> {
                clearProbeTimeout()
                busy = false
                if (epoch.active && resumed) status = fallback
            }
            DiagnosticProbeGate.Completion.ACCEPT -> {
                clearProbeTimeout()
                busy = false
                if (epoch.active && resumed) {
                    if (epoch.accepts(ticket)) status = value else refresh()
                }
            }
        }
    }

    override fun onResume() { super.onResume(); resumed = true; registerDiagnostics(); invalidate() }

    override fun onPause() {
        resumed = false
        epoch.invalidate()
        permissionMessage = null
        status = unavailable()
        super.onPause()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = LocalStringPreferences(
            { key -> getSharedPreferences("studio_preferences", MODE_PRIVATE).getString(key, null) },
            { key, value -> getSharedPreferences("studio_preferences", MODE_PRIVATE).edit().putString(key, value).apply() }
        )
        setContent {
            var language by remember { mutableStateOf(StudioPresentation.language(prefs.read("language"))) }
            var theme by remember { mutableStateOf(StudioPresentation.theme(prefs.read("theme"))) }
            fun save(key: String, value: String) {
                if (!prefs.write(key, value)) Toast.makeText(this@MainActivity,
                    language.text("Tercih kaydedilemedi; bu oturumda kullanılacak.", "Preference could not be saved; it is used for this session."),
                    Toast.LENGTH_SHORT).show()
            }
            StudioScreen(identity, status, busy, permissionMessage,
                { registerDiagnostics(); invalidate() },
                { permissionMessage = if (subscriptions == null) false else LocalRuntime.attempt(false) { ShizukuDiagnostics.requestPermission() } },
                language, theme,
                { language=it; save("language",it.name) },
                { theme=it; save("theme",it.name) })
        }
        registerDiagnostics()
    }

    override fun onDestroy() {
        resumed = false
        epoch.dispose()
        processAdmission.retire(owner)
        probe.dispose()
        clearProbeTimeout()
        subscriptions?.close()
        subscriptions = null
        super.onDestroy()
    }
}
