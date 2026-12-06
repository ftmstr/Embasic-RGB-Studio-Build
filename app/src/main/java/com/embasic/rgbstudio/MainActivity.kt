package com.embasic.rgbstudio

import android.os.Build
import android.os.Bundle
import android.widget.Toast
import com.embasic.rgbstudio.animation.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import com.embasic.rgbstudio.hardware.*
import rikka.shizuku.Shizuku
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {
    private val worker = Executors.newSingleThreadExecutor()
    private val epoch = DiagnosticEpoch()
    private var running = false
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
        if (!epoch.active) return
        epoch.invalidate()
        permissionMessage = null
        status = unavailable()
        refresh()
    }

    private fun refresh() {
        if (!epoch.active || running || subscriptions == null) return
        running = true; busy = true
        val ticket = epoch.ticket()
        val fallback = unavailable(Privilege.ERROR)
        val submitted = LocalRuntime.attempt(false) {
            worker.execute {
                val value = LocalRuntime.attempt(fallback) { ShizukuDiagnostics.inspect() }
                runOnUiThread {
                    if (epoch.active) {
                        running = false; busy = false
                        if (epoch.accepts(ticket)) status = value else refresh()
                    }
                }
            }
            true
        }
        if (!submitted) {
            running = false; busy = false
            if (epoch.accepts(ticket)) status = fallback
        }
    }

    override fun onResume() { super.onResume(); registerDiagnostics(); invalidate() }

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
        epoch.dispose()
        subscriptions?.close()
        subscriptions = null
        worker.shutdownNow()
        super.onDestroy()
    }
}
