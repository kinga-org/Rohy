package app.rohy

import android.Manifest
import android.app.ActivityManager
import android.app.NotificationManager
import android.net.Uri
import android.os.PowerManager
import android.app.StatusBarManager
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import app.rohy.core.PairingPayload
import kotlinx.coroutines.delay

/** Screens reached from the home screen. */
private enum class Screen { HOME, RELIABILITY, JOURNAL, HANDLE_PERMISSION, COPY_ACTIVATE, COPY_RESTRICTED }

class MainActivity : ComponentActivity() {
    private lateinit var storage: Storage
    private var pairedMac by mutableStateOf<PairedMac?>(null)
    private var checks by mutableStateOf<List<ReliabilityCheck>>(emptyList())
    private var handleEnabled by mutableStateOf(false)
    private var tileAdded by mutableStateOf(false)
    /** Set while the user is in Android's "Afficher par-dessus les autres apps" screen for the edge handle. */
    private var handlePermissionAsked = false
    private var copySend by mutableStateOf(CopySendState.Off)
    /** Set while the user is in Android's Accessibility settings for "send on copy". */
    private var copySettingsAsked = false
    /** Back from Accessibility settings on Android 13+ without the service: show the "restricted setting" help. */
    private var copyNeedsHelp by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        storage = Storage(this)
        pairedMac = storage.pairedMac
        handleEnabled = storage.handleEnabled && Settings.canDrawOverlays(this)
        requestStartupPermissions()
        if (pairedMac != null) SyncService.start(this)
        enableEdgeToEdge()
        setContent {
            RohyTheme {
                val status by SyncService.status.collectAsState()
                val journal by SyncService.journalEvents.collectAsState()
                val activity by SyncService.lastActivity.collectAsState()
                var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
                LaunchedEffect(Unit) {
                    while (true) {
                        delay(15_000)
                        now = System.currentTimeMillis()
                    }
                }
                var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
                BackHandler(enabled = screen != Screen.HOME) {
                    screen = when (screen) {
                        Screen.COPY_RESTRICTED -> Screen.COPY_ACTIVATE
                        Screen.COPY_ACTIVATE -> { copySendLater(); Screen.HOME }
                        else -> Screen.HOME
                    }
                }
                val mac = pairedMac
                when {
                    mac == null -> OnboardingScreen(onScan = ::scanQrCode, onPasteCode = ::pairFromClipboard)
                    screen == Screen.RELIABILITY -> ReliabilityScreen(checks, ::fix) { screen = Screen.HOME }
                    screen == Screen.HANDLE_PERMISSION -> {
                        // Back on the home screen as soon as the permission came back granted.
                        LaunchedEffect(handleEnabled) { if (handleEnabled) screen = Screen.HOME }
                        HandlePermissionScreen(onAllow = ::askHandlePermission, onLater = { screen = Screen.HOME })
                    }
                    screen == Screen.COPY_ACTIVATE -> {
                        LaunchedEffect(copySend) { if (copySend == CopySendState.On) screen = Screen.HOME }
                        LaunchedEffect(copyNeedsHelp) {
                            if (copyNeedsHelp) {
                                copyNeedsHelp = false
                                screen = Screen.COPY_RESTRICTED
                            }
                        }
                        CopySendActivateScreen(
                            onOpenSettings = ::openAccessibilitySettings,
                            onLater = { copySendLater(); screen = Screen.HOME },
                            onRestrictedHelp = { screen = Screen.COPY_RESTRICTED },
                        )
                    }
                    screen == Screen.COPY_RESTRICTED -> {
                        LaunchedEffect(copySend) { if (copySend == CopySendState.On) screen = Screen.HOME }
                        // Already on the help: "Réessayer" that came back without the service stays here.
                        LaunchedEffect(copyNeedsHelp) { copyNeedsHelp = false }
                        RestrictedSettingsScreen(
                            onOpenAppInfo = ::openAppInfo,
                            onRetry = ::openAccessibilitySettings,
                            onBack = { screen = Screen.COPY_ACTIVATE },
                        )
                    }
                    screen == Screen.JOURNAL ->
                        JournalScreen(journalDays(journal, System.currentTimeMillis())) { screen = Screen.HOME }
                    else -> HomeScreen(
                        content = HomeContent(
                            computer = mac.displayName,
                            pairedDetail = pairedDetail(storage.pairedAtMillis, mac.hosts),
                            header = homeHeader(status, mac.displayName),
                            activity = activity?.describe(now),
                            reliability = summarize(checks),
                        ),
                        onSend = { sendToMac(readClipboard()) },
                        onReconnect = { SyncService.start(this, "reconnexion depuis l'app") },
                        onAllowLocalNetwork = { fix(CheckId.LOCAL_NETWORK) },
                        tileAdded = tileAdded,
                        onAddTile = ::requestTile,
                        onRemoveTile = ::removeTile,
                        handleEnabled = handleEnabled,
                        onToggleHandle = { on ->
                            if (on && !Settings.canDrawOverlays(this)) screen = Screen.HANDLE_PERMISSION else setHandle(on)
                        },
                        copySend = copySend,
                        onToggleCopySend = { on ->
                            storage.copySendEnabled = on
                            refreshCopySend()
                            // Off needs nothing more: the service switches itself off on its next event.
                            if (on && copySend != CopySendState.On) screen = Screen.COPY_ACTIVATE
                        },
                        onOpenReliability = { screen = Screen.RELIABILITY },
                        onOpenJournal = { screen = Screen.JOURNAL },
                        onForget = ::forgetMac,
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        pairedMac = storage.pairedMac
        checks = reliabilityChecks(readFacts())
        tileAdded = storage.tileAdded
        if (handlePermissionAsked && Settings.canDrawOverlays(this)) {
            handlePermissionAsked = false
            setHandle(true)
        }
        // The permission can be withdrawn in Android's settings: the switch follows.
        if (handleEnabled && !Settings.canDrawOverlays(this)) handleEnabled = false
        refreshCopySend()
        if (copySettingsAsked) {
            copySettingsAsked = false
            if (copySend != CopySendState.On && Build.VERSION.SDK_INT >= 33) copyNeedsHelp = true
        }
    }

    private fun refreshCopySend() {
        copySend = copySendState(storage.copySendEnabled, CopyWatchService.isEnabled(this))
    }

    /** "Plus tard" on the activation screen: the switch goes back off instead of showing "Coupé par Android". */
    private fun copySendLater() {
        storage.copySendEnabled = false
        refreshCopySend()
    }

    private fun openAccessibilitySettings() {
        copySettingsAsked = true
        val component = ComponentName(this, CopyWatchService::class.java).flattenToString()
        // Android 13+ has a page for one service, but its action is not in the public SDK and the system may
        // refuse it to apps: tried first, then the Accessibility list with Rohy highlighted where Settings supports it.
        if (Build.VERSION.SDK_INT >= 33) {
            val details = Intent(ACTION_ACCESSIBILITY_DETAILS_SETTINGS).putExtra(Intent.EXTRA_COMPONENT_NAME, component)
            if (runCatching { startActivity(details) }.isSuccess) return
        }
        val list = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            .putExtra(EXTRA_FRAGMENT_ARG_KEY, component)
            .putExtra(EXTRA_SHOW_FRAGMENT_ARGS, Bundle().apply { putString(EXTRA_FRAGMENT_ARG_KEY, component) })
        if (runCatching { startActivity(list) }.isSuccess) return
        // Last resort: Rohy's app info page. If nothing opens, nothing is pending on return.
        val appInfo = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
        if (runCatching { startActivity(appInfo) }.isFailure) copySettingsAsked = false
    }

    private fun openAppInfo() {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
    }

    private fun askHandlePermission() {
        handlePermissionAsked = true
        val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
        runCatching { startActivity(intent) }.onFailure {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        }
    }

    private fun setHandle(on: Boolean) {
        storage.handleEnabled = on
        handleEnabled = on
        SyncService.refreshHandle(this)
    }

    private fun scanQrCode() {
        val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
        GmsBarcodeScanning.getClient(this, options).startScan()
            .addOnSuccessListener { pair(it.rawValue) }
            .addOnFailureListener { toast("Scan impossible : ${it.message}") }
    }

    private fun pairFromClipboard() = pair(readClipboard())

    private fun pair(code: String?) {
        val payload = code?.trim()?.let(PairingPayload::parse) ?: return toast("Code d'association invalide")
        // Saved here, synchronously: onResume (after the scanner closes) must already see it.
        storage.pairedMac = PairedMac.from(payload)
        pairedMac = storage.pairedMac
        SyncService.pair(this, payload.uri)
    }

    private fun forgetMac() {
        SyncService.forget(this)
        pairedMac = null
    }

    private fun readClipboard(): String? =
        getSystemService(ClipboardManager::class.java).primaryClip
            ?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString()

    // The Quick Settings panel opens over the app without pausing it: refresh when the app gets focus back.
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) tileAdded = storage.tileAdded
    }

    private val tileComponent get() = ComponentName(this, ClipTileService::class.java)

    private fun requestTile() {
        // "Retirer" disables the tile service; it must be enabled again to be added back.
        packageManager.setComponentEnabledSetting(
            tileComponent, PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, PackageManager.DONT_KILL_APP,
        )
        if (Build.VERSION.SDK_INT < 33) return toast("Ajoute la tuile « Envoyer à l'ordinateur » depuis l'édition des réglages rapides")
        getSystemService(StatusBarManager::class.java).requestAddTileService(
            tileComponent, getString(R.string.tile_label),
            Icon.createWithResource(this, R.drawable.ic_rohy), mainExecutor,
        ) { result ->
            val onPanel = TileRules.onPanelAfterRequest(
                result, StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED,
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED,
            )
            if (onPanel) {
                storage.tileAdded = true
                tileAdded = true
            }
        }
    }

    /**
     * Android has no call to remove a tile from the panel; disabling the tile service makes the system drop it.
     * "Ajouter" enables it again.
     */
    private fun removeTile() {
        packageManager.setComponentEnabledSetting(
            tileComponent, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP,
        )
        storage.tileAdded = false
        tileAdded = false
        toast("Tuile retirée des réglages rapides")
    }

    private fun requestStartupPermissions() {
        val missing = buildList {
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
            if (Build.VERSION.SDK_INT >= LOCAL_NETWORK_MIN_SDK) add(LOCAL_NETWORK_PERMISSION)
        }.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) requestPermissions(missing.toTypedArray(), REQUEST_STARTUP)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        checks = reliabilityChecks(readFacts())
        val index = permissions.indexOf(LOCAL_NETWORK_PERMISSION)
        if (index < 0) return
        if (grantResults.getOrNull(index) == PackageManager.PERMISSION_GRANTED) {
            if (storage.pairedMac != null) SyncService.start(this, "accès au réseau local autorisé")
        } else if (requestCode == REQUEST_LOCAL_NETWORK && !shouldShowRequestPermissionRationale(LOCAL_NETWORK_PERMISSION)) {
            // Denied for good: only the app settings can grant it now.
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        }
    }

    private fun readFacts() = DeviceFacts(
        manufacturer = Build.MANUFACTURER,
        localNetworkGranted = if (Build.VERSION.SDK_INT >= LOCAL_NETWORK_MIN_SDK) {
            checkSelfPermission(LOCAL_NETWORK_PERMISSION) == PackageManager.PERMISSION_GRANTED
        } else {
            null
        },
        notificationsEnabled = getSystemService(NotificationManager::class.java).areNotificationsEnabled(),
        ignoringBatteryOptimizations = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName),
        backgroundRestricted = getSystemService(ActivityManager::class.java).isBackgroundRestricted,
    )

    private fun fix(id: CheckId) {
        val packageUri = Uri.parse("package:$packageName")
        val appDetails = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri)
        val candidates = when (id) {
            CheckId.LOCAL_NETWORK -> return requestPermissions(arrayOf(LOCAL_NETWORK_PERMISSION), REQUEST_LOCAL_NETWORK)
            CheckId.NOTIFICATIONS -> listOf(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
            )
            CheckId.BATTERY_OPTIMIZATION -> listOf(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri))
            CheckId.BACKGROUND_RESTRICTION -> emptyList()
            CheckId.SAMSUNG_NEVER_SLEEPING -> SAMSUNG_BATTERY_SCREENS.map { Intent().setComponent(it) }
            // Huawei protects this screen on some versions: the app's info page is opened instead.
            CheckId.HUAWEI_APP_LAUNCH -> HUAWEI_APP_LAUNCH_SCREENS.map { Intent().setComponent(it) }
            CheckId.RECENTS_LOCK -> return toast(checks.first { it.id == id }.explanation)
        }
        // Each screen is tried in turn: since Android 11, resolveActivity cannot see other apps' screens
        // without declaring them, and a protected screen only fails when started.
        val opened = candidates.any { runCatching { startActivity(it) }.isSuccess }
        if (!opened) startActivity(appDetails)
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()
}

private const val REQUEST_STARTUP = 1
private const val REQUEST_LOCAL_NETWORK = 2

/** Settings.ACTION_ACCESSIBILITY_DETAILS_SETTINGS (API 33), hidden from the public SDK. */
private const val ACTION_ACCESSIBILITY_DETAILS_SETTINGS = "android.settings.ACCESSIBILITY_DETAILS_SETTINGS"
/** Settings app extras that scroll to and highlight one entry of a list. */
private const val EXTRA_FRAGMENT_ARG_KEY = ":settings:fragment_args_key"
private const val EXTRA_SHOW_FRAGMENT_ARGS = ":settings:show_fragment_args"

private val HUAWEI_APP_LAUNCH_SCREENS = listOf(
    ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
    ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.appcontrol.activity.StartupAppControlActivity"),
)

private val SAMSUNG_BATTERY_SCREENS = listOf(
    ComponentName("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity"),
    ComponentName("com.samsung.android.sm", "com.samsung.android.sm.battery.ui.BatteryActivity"),
)
