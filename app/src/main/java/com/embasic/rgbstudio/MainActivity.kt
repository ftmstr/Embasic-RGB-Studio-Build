package com.embasic.rgbstudio

import android.os.Bundle
import com.embasic.rgbstudio.animation.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.embasic.rgbstudio.hardware.*
import rikka.shizuku.Shizuku
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {
    private val worker = Executors.newSingleThreadExecutor()
    private var generation = 0L
    private var running = false
    private var disposed = false
    private var registered = false
    private var status by mutableStateOf(DiagnosticSnapshot(DeviceMatch.UNKNOWN, Privilege.OFFLINE, BinderState.NOT_CHECKED))
    private var busy by mutableStateOf(false)
    private var permissionMessage by mutableStateOf<Boolean?>(null)
    private val received = Shizuku.OnBinderReceivedListener { runOnUiThread { invalidate() } }
    private val dead = Shizuku.OnBinderDeadListener { runOnUiThread { invalidate() } }
    private val permission = Shizuku.OnRequestPermissionResultListener { code, _ -> if (code == 2102) runOnUiThread { invalidate() } }
    private fun invalidate() {
        generation++
        status = DiagnosticSnapshot(DeviceMatcher.classify(ShizukuDiagnostics.identity()), Privilege.OFFLINE, BinderState.NOT_CHECKED)
        if (!disposed) refresh()
    }
    private fun refresh() {
        if (disposed || running) return
        running = true; busy = true
        val ticket = generation
        worker.execute {
            val value = ShizukuDiagnostics.inspect()
            runOnUiThread {
                if (!disposed) {
                    running = false; busy = false
                    if (ticket == generation) status = value else refresh()
                }
            }
        }
    }
    override fun onResume() { super.onResume(); invalidate() }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Shizuku.addBinderReceivedListener(received)
        Shizuku.addBinderDeadListener(dead)
        Shizuku.addRequestPermissionResultListener(permission)
        registered = true
        val id = ShizukuDiagnostics.identity()
        val prefs = getSharedPreferences("studio_preferences", MODE_PRIVATE)
        setContent {
            var language by remember { mutableStateOf(StudioPresentation.language(prefs.getString("language", null))) }
            var theme by remember { mutableStateOf(StudioPresentation.theme(prefs.getString("theme", null))) }
            StudioScreen(id, status, busy, permissionMessage, { invalidate() },
                { permissionMessage = ShizukuDiagnostics.requestPermission() }, language, theme,
                { language=it; prefs.edit().putString("language",it.name).apply() },
                { theme=it; prefs.edit().putString("theme",it.name).apply() })
        }
    }
    override fun onDestroy() {
        disposed = true; generation++
        if (registered) {
            Shizuku.removeBinderReceivedListener(received)
            Shizuku.removeBinderDeadListener(dead)
            Shizuku.removeRequestPermissionResultListener(permission)
        }
        worker.shutdownNow()
        super.onDestroy()
    }
}
