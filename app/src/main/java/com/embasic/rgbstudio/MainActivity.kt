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
        val permissionCodes = PermissionRequestCodes()
        val processWorker = Executors.newSingleThreadExecutor()
        val storageWorker = preferenceExecutor()
        private var sharedPreferencesIo: CoalescingPreferenceIo? = null

        @Synchronized fun preferences(context: android.content.Context): CoalescingPreferenceIo {
            sharedPreferencesIo?.let { return it }
            val app = context.applicationContext
            return CoalescingPreferenceIo(storageWorker,
                { key -> app.getSharedPreferences("studio_preferences", android.content.Context.MODE_PRIVATE).getString(key.storageKey, null) },
                { key, value -> app.getSharedPreferences("studio_preferences", android.content.Context.MODE_PRIVATE).edit().putString(key.storageKey, value).commit() }, SystemClock::uptimeMillis)
                .also { sharedPreferencesIo = it }
        }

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
    private val callbackFence = DiagnosticCallbackFence(permissionCodes)
    private var listenerSession: DiagnosticCallbackFence.Session? = null
    private val identity by lazy {
        DeviceIdentity(Build.MANUFACTURER, Build.BRAND, Build.MODEL, Build.DEVICE,
            Build.VERSION.SDK_INT, Build.FINGERPRINT, Build.DISPLAY, Build.VERSION.INCREMENTAL)
    }
    private var status by mutableStateOf(DiagnosticSnapshot(DeviceMatch.UNKNOWN, Privilege.OFFLINE, BinderState.NOT_CHECKED))
    private var busy by mutableStateOf(false)
    private var permissionMessage by mutableStateOf<Boolean?>(null)
    private val preferenceRevision = PreferenceRevision()
    private lateinit var prefs: CoalescingPreferenceIo
    private var preferenceObserver: CoalescingPreferenceIo.Observer? = null
    private var preferenceReceipts: Map<PreferenceKey, CoalescingPreferenceIo.Receipt> = emptyMap()
    private var preferenceActionsEnabled = false
    private var readRecovery = PreferenceReadRecovery(SystemClock::uptimeMillis)
    private var readStates: Map<PreferenceKey, PreferenceReadRecovery.State> = emptyMap()
    private var readOrigins: Map<PreferenceKey, PreferenceValueSource> = emptyMap()
    private var readDelayed: Set<PreferenceKey> = emptySet()
    private var writeDelayed: Set<PreferenceKey> = emptySet()
    private val preferenceWaitTask = Runnable { reportPreferenceFailures() }
    private fun refreshPreferenceWaits(snapshot: Map<PreferenceKey, CoalescingPreferenceIo.Receipt>) {
        uiHandler.removeCallbacks(preferenceWaitTask)
        val wait = PreferenceWait.evaluate(readRecovery, snapshot, SystemClock.uptimeMillis())
        readDelayed = wait.readDelayed
        writeDelayed = wait.writeDelayed
        wait.nextDelayMs?.let { uiHandler.postDelayed(preferenceWaitTask, it) }
    }
    private val warnedPreferences = mutableMapOf<PreferenceKey, CoalescingPreferenceIo.Receipt>()
    private var language = StudioPresentation.language(null)
    private var theme = StudioPresentation.theme(null)

    // Main-thread working values above are never read directly by composition.
    private fun capturePreferenceUi() = PreferenceUiSnapshot.capture(language, theme,
        preferenceObserver, preferenceActionsEnabled, preferenceReceipts, readStates,
        readOrigins, readDelayed, writeDelayed)
    private var preferenceUi by mutableStateOf(capturePreferenceUi())
    private fun publishPreferenceUi() {
        val previous = preferenceUi
        val next = previous.retainOrReplace(capturePreferenceUi())
        if (next !== previous) preferenceUi = next
    }

    private fun unavailable(privilege: Privilege = Privilege.OFFLINE) =
        DiagnosticSnapshot(DeviceMatcher.classify(identity), privilege, BinderState.NOT_CHECKED)

    private fun registerDiagnostics() {
        if (!epoch.active || !resumed || subscriptions != null) return
        val session = callbackFence.open() ?: return
        listenerSession = session
        val weak = WeakReference(this)
        val handler = uiHandler
        // Always enqueue, including callbacks already on main: do not reenter the SDK listener dispatch.
        subscriptions = LocalRuntime.attempt<LocalSubscriptions?>(null) {
            val received = Shizuku.OnBinderReceivedListener {
                handler.post { weak.get()?.onDiagnosticCallback(session, false) }
            }
            val dead = Shizuku.OnBinderDeadListener {
                handler.post { weak.get()?.onDiagnosticCallback(session, true) }
            }
            val permission = Shizuku.OnRequestPermissionResultListener { code, _ ->
                handler.post { weak.get()?.onPermissionCallback(session, code) }
            }
            LocalSubscriptions.install(
                LocalSubscriptions.Hook({ Shizuku.addBinderReceivedListener(received) }, { Shizuku.removeBinderReceivedListener(received) }),
                LocalSubscriptions.Hook({ Shizuku.addBinderDeadListener(dead) }, { Shizuku.removeBinderDeadListener(dead) }),
                LocalSubscriptions.Hook({ Shizuku.addRequestPermissionResultListener(permission) }, { Shizuku.removeRequestPermissionResultListener(permission) })
            )
        }
        if (subscriptions == null) closeDiagnostics()
    }

    private fun closeDiagnostics() {
        listenerSession?.let { callbackFence.close(it) }
        listenerSession = null
        val old = subscriptions
        subscriptions = null
        old?.close()
    }

    private fun onDiagnosticCallback(session: DiagnosticCallbackFence.Session, dead: Boolean) {
        if (!epoch.active || !resumed || !callbackFence.accepts(session)) return
        if (dead) callbackFence.cancelPermission(session)
        invalidate()
    }

    private fun onPermissionCallback(session: DiagnosticCallbackFence.Session, code: Int) {
        if (!epoch.active || !resumed || !callbackFence.finishPermission(session, code)) return
        // Result is only an invalidation hint; inspect current identity and privilege again.
        invalidate()
    }

    private fun requestDiagnosticsPermission() {
        if (!epoch.active || !resumed || subscriptions == null) return
        val session = listenerSession ?: return
        val code = callbackFence.beginPermission(session) ?: return
        val sent = LocalRuntime.attempt(false) { ShizukuDiagnostics.requestPermission(code) }
        if (!sent) callbackFence.finishPermission(session, code)
        permissionMessage = sent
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
                if (resumed) status = fallback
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

    override fun onResume() {
        super.onResume()
        resumed = true
        readRecovery = PreferenceReadRecovery(SystemClock::uptimeMillis)
        readStates = emptyMap()
        readOrigins = emptyMap()
        observePreferences()
        loadPreferences()
        registerDiagnostics()
        invalidate()
    }

    override fun onPause() {
        resumed = false
        stopObservingPreferences()
        epoch.invalidate()
        permissionMessage = null
        status = unavailable()
        closeDiagnostics()
        super.onPause()
    }

    private fun loadPreferences() {
        for (key in PreferenceKey.values()) startPreferenceRead(key, false)
    }

    private fun startPreferenceRead(key: PreferenceKey, retry: Boolean) {
        val observer = preferenceObserver ?: return
        if (!resumed || !epoch.active || !prefs.isObserving(observer)) return
        if (!readRecovery.begin(key, retry)) return
        val ticket = preferenceRevision.issue(key)
        val weak = WeakReference(this)
        val handler = uiHandler
        if (!prefs.readForOwner(key, observer) { result ->
            handler.post { weak.get()?.acceptPreference(key, observer, ticket, result) }
        }) readRecovery.finish(key, false)
        readStates = readRecovery.snapshot()
        reportPreferenceFailures()
    }

    private fun acceptPreference(key: PreferenceKey, observer: CoalescingPreferenceIo.Observer,
                                 ticket: PreferenceRevision.Ticket, result: CoalescingPreferenceIo.ReadResult) {
        if (!resumed || !epoch.active || preferenceObserver !== observer || !preferenceRevision.accepts(ticket)) return
        val snapshot = prefs.receiptsForOwner(observer) ?: return
        val desired = snapshot[key]
        val success = desired != null || result.success
        if (desired == null) {
            val valid = when (key) {
                PreferenceKey.LANGUAGE -> StudioPresentation.language(result.value).name == result.value
                PreferenceKey.THEME -> StudioPresentation.theme(result.value).name == result.value
            }
            readOrigins = readOrigins + (key to PreferenceValueSource.fromRead(result.value, result.success, valid))
        }
        readRecovery.finish(key, success)
        readStates = readRecovery.snapshot()
        if (success) {
            val current = desired?.value ?: result.value
            when (key) {
                PreferenceKey.LANGUAGE -> language = StudioPresentation.language(current)
                PreferenceKey.THEME -> theme = StudioPresentation.theme(current)
            }
        }
        reportPreferenceFailures()
    }

    private fun supersedePreferenceRead(key: PreferenceKey) {
        preferenceRevision.issue(key)
        readRecovery.supersede(key)
        readStates = readRecovery.snapshot()
    }

    private fun savePreference(key: PreferenceKey, value: String, expected: CoalescingPreferenceIo.Observer?) {
        val observer = preferenceObserver ?: return
        if (observer !== expected) return
        if (!resumed || !epoch.active) return
        if (prefs.writeForOwner(key, value, observer) {}) supersedePreferenceRead(key)
        else showPreferenceWarning()
        reportPreferenceFailures()
    }

    private fun retryPreference(key: PreferenceKey, expected: CoalescingPreferenceIo.Receipt, renderedOwner: CoalescingPreferenceIo.Observer?) {
        val observer = preferenceObserver ?: return
        if (observer !== renderedOwner) return
        if (!resumed || !epoch.active) return
        if (prefs.retry(key, expected, observer)) supersedePreferenceRead(key)
        else Toast.makeText(this, language.text("Yeniden deneme başlatılamadı.", "Retry could not be started."), Toast.LENGTH_SHORT).show()
        reportPreferenceFailures()
    }

    private fun reclaimPreferences(expected: CoalescingPreferenceIo.Observer) {
        if (!resumed || !epoch.active || preferenceObserver !== expected || preferenceActionsEnabled) return
        val fresh = prefs.reacquire(expected) ?: return
        uiHandler.removeCallbacks(preferenceWaitTask)
        preferenceObserver = fresh
        readRecovery.prepareReacquisition()
        readOrigins = emptyMap()
        readStates = readRecovery.snapshot()
        readDelayed = emptySet()
        writeDelayed = emptySet()
        reportPreferenceFailures()
        loadPreferences()
    }

    private fun observePreferences() {
        stopObservingPreferences(publish = false)
        val weak = WeakReference(this)
        val handler = uiHandler
        val hint: () -> Unit = {
            handler.post { weak.get()?.reportPreferenceFailures() }
            Unit
        }
        preferenceObserver = prefs.observe(hint, hint)
        reportPreferenceFailures()
    }

    private fun stopObservingPreferences(publish: Boolean = true) {
        uiHandler.removeCallbacks(preferenceWaitTask)
        preferenceObserver?.let { prefs.stopObserving(it) }
        preferenceObserver = null
        preferenceActionsEnabled = false
        if (publish) publishPreferenceUi()
    }

    private fun reportPreferenceFailures() {
        val observer = preferenceObserver ?: return
        if (!resumed || !epoch.active) return
        val snapshot = prefs.receiptsForOwner(observer) ?: run {
            preferenceActionsEnabled = false
            uiHandler.removeCallbacks(preferenceWaitTask)
            publishPreferenceUi()
            return
        }
        preferenceReceipts = snapshot
        refreshPreferenceWaits(snapshot)
        preferenceActionsEnabled = true
        snapshot[PreferenceKey.LANGUAGE]?.let { language = StudioPresentation.language(it.value) }
        snapshot[PreferenceKey.THEME]?.let { theme = StudioPresentation.theme(it.value) }
        publishPreferenceUi()
        var warn = false
        for (key in PreferenceKey.values()) {
            val receipt = snapshot[key]
            if (receipt?.state == CoalescingPreferenceIo.State.FAILED &&
                warnedPreferences[key] !== receipt) {
                warnedPreferences[key] = receipt
                warn = true
            }
        }
        if (warn) showPreferenceWarning()
    }

    private fun showPreferenceWarning() {
        Toast.makeText(this, language.text("Tercihin diske kaydedildiği doğrulanamadı.",
            "Preference disk write could not be confirmed."), Toast.LENGTH_SHORT).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = preferences(applicationContext)
        setContent {
            val rendered = preferenceUi
            val renderedOwner = rendered.owner
            StudioScreen(identity, status, busy, permissionMessage,
                { registerDiagnostics(); invalidate() },
                { requestDiagnosticsPermission() },
                rendered.language, rendered.theme,
                { savePreference(PreferenceKey.LANGUAGE,it.name,renderedOwner) },
                { savePreference(PreferenceKey.THEME,it.name,renderedOwner) },
                rendered.receipts, rendered.actionsEnabled, { key, receipt -> retryPreference(key, receipt, renderedOwner) },
                rendered.readStates, { if (renderedOwner != null && preferenceObserver === renderedOwner) startPreferenceRead(it, true) },
                rendered.readDelayed, rendered.writeDelayed, renderedOwner?.let { expected -> { reclaimPreferences(expected) } }, rendered.readOrigins)
        }
    }

    override fun onDestroy() {
        resumed = false
        stopObservingPreferences()
        epoch.dispose()
        preferenceRevision.dispose()
        processAdmission.retire(owner)
        probe.dispose()
        clearProbeTimeout()
        closeDiagnostics()
        super.onDestroy()
    }
}
