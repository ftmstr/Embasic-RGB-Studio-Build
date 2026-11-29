package com.embasic.rgbstudio

import android.os.Bundle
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
    private var message by mutableStateOf("")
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
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("EMBASIC RGB Studio", style = MaterialTheme.typography.headlineMedium)
                        Text("TUR 005 · v0.5.0-dev")
                        Text("40 candidate modes · Static catalog only · No physical playback")
                        Text("Salt okunur tanılama / Read-only diagnostics")
                        Text("Model: ${id.model} · ${id.device} · API ${id.sdk}")
                        Text("Build: ${id.display}\nIncremental: ${id.incremental}\nFingerprint: ${id.fingerprint}")
                        Text("Device: ${status.match}\nPrivilege: ${status.privilege}\nBinder: ${status.binder}")
                        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                        Button(onClick = { invalidate() }, enabled = !busy) { Text("Yenile / Refresh") }
                        Button(onClick = { message = if (ShizukuDiagnostics.requestPermission()) "İzin isteği gönderildi / Permission requested" else "İzin isteği mümkün değil / Check Shizuku manager" }, enabled = !busy && status.match == DeviceMatch.TARGET_CANDIDATE && status.privilege == Privilege.DENIED) { Text("Shizuku izni / Request permission") }
                        if (message.isNotEmpty()) Text(message)
                        Text("Fiziksel LED kontrolü kilitli / Physical writes disabled")
                        Text("Zaman aşımı, kapatma ve geri yükleme kanıtı eksik. / Timeout, stop and restore evidence missing.")
                        Button(onClick = {}, enabled = false) { Text("LED testi / LED test") }
                    }
                }
            }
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
