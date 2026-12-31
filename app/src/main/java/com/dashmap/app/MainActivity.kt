package com.dashmap.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.dashmap.app.settings.Credits
import com.dashmap.app.settings.DashMapSettings
import com.dashmap.app.settings.SettingsStore
import com.dashmap.app.aa.AndroidAuto
import com.dashmap.app.aa.AndroidAutoStore
import com.dashmap.app.dash.DashFinder
import com.dashmap.app.dash.DashName
import com.dashmap.app.dash.DashPairing
import com.dashmap.app.dash.DashWifiManager
import com.dashmap.app.dash.DashWifiSuggestions
import com.dashmap.app.data.RideDiagnostics
import com.dashmap.app.garage.GarageStore
import com.dashmap.app.service.AaDialNow
import com.dashmap.app.service.Phase
import com.dashmap.app.service.PhonePlace
import com.dashmap.app.service.ProjectionNotification
import com.dashmap.app.service.ProjectionResumeBook
import com.dashmap.app.service.ProjectionService
import com.dashmap.app.service.QuickStart
import com.dashmap.app.service.WifiPanel
import com.dashmap.app.settings.StartAsks
import com.dashmap.app.ui.BatteryWatch
import com.dashmap.app.ui.GarageActions
import com.dashmap.app.ui.GarageScreen
import com.dashmap.app.ui.HomeActions
import com.dashmap.app.ui.HomeScreen
import com.dashmap.app.ui.SetupScreen
import com.dashmap.app.ui.SetupUi
import com.dashmap.app.ui.theme.DashMapTheme
import com.dashmap.app.util.DiagnosticsExport
import java.time.LocalDate
import kotlin.concurrent.thread

/** DashMap's one activity: the home screen, the setup and the garage. The map itself runs in [ProjectionService]; this switches it on and off. */
class MainActivity : ComponentActivity() {
    private var setup by mutableStateOf(SetupUi())
    private var leftForAndroidAuto = false
    private val garageStore by lazy { GarageStore.open(this) }
    private val garageActions by lazy {
        GarageActions(
            change = { edit -> garageStore.change(failed = { say(R.string.garage_not_saved) }, edit) },
            keep = ::keepFile,
            view = ::viewFile,
            backup = { saveBackup.launch("DashMap-garage-${LocalDate.now()}.zip") },
            restore = { openBackup.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) },
        )
    }

    private val saveBackup = registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { to ->
        if (to != null) {
            garageStore.backup({ contentResolver.openOutputStream(to, "wt") }) { good -> say(if (good) R.string.garage_backup_saved else R.string.garage_backup_failed) }
        }
    }

    private val openBackup = registerForActivityResult(ActivityResultContracts.OpenDocument()) { from ->
        if (from != null) {
            garageStore.restore({ contentResolver.openInputStream(from) }) { good -> say(if (good) R.string.garage_backup_back else R.string.garage_backup_bad) }
        }
    }

    // The map starts whatever was answered: without the location the dash is still found by a name typed in the setup.
    private val askThenStart = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        readSetup()
        ProjectionService.start(this)
    }

    private val askPermissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        readSetup()
        // After two refusals Android shows no window and only its own page of the app can allow it.
        val silent = it.any { (name, granted) -> !granted && !shouldShowRequestPermissionRationale(name) }
        if (silent) open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
        dashSearch.onResume(this)
    }

    // Finds the dash's Wi-Fi name by itself while the app is on the screen near the bike; the permission is asked in the setup, never from here.
    private val dashSearch = DashSearch(
        this,
        step = { DashFinder.step(DashPairing.open(this).ssid.isNotBlank(), PhonePlace.mayScan(this), askedAlready = true) },
        ask = {},
        learn = ::learnDashName,
    )

    private val pairingWatch by lazy { DashPairing.open(this).watch { runOnUiThread(::readSetup) } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lifecycle.addObserver(dashSearch)
        pairingWatch
        garageStore.load()
        if (savedInstanceState == null) handle(intent)
        setContent {
            val projection by ProjectionService.projection.collectAsStateWithLifecycle()
            val garage by garageStore.garage.collectAsStateWithLifecycle()
            var page by rememberSaveable { mutableStateOf(Page.HOME) }
            val actions = actions { page = it }
            DashMapTheme {
                Surface {
                    BackHandler(page != Page.HOME) { page = Page.HOME }
                    when (page) {
                        Page.HOME -> HomeScreen(projection, setup, garage?.needsYou(LocalDate.now()) == true, actions)
                        Page.SETUP -> SetupScreen(setup, BuildConfig.VERSION_NAME, actions)
                        Page.GARAGE -> GarageScreen(garage, garageActions, actions.onBack)
                    }
                }
            }
        }
    }

    /** Day or night may change while the app is open: the clock and battery above have to stay readable on it. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        enableEdgeToEdge()
    }

    override fun onDestroy() {
        pairingWatch.close()
        super.onDestroy()
    }

    private fun actions(go: (Page) -> Unit) = HomeActions(
        onToggle = ::toggle,
        onSetup = { go(Page.SETUP) },
        onBack = { go(Page.HOME) },
        onGarage = { go(Page.GARAGE) },
        onAndroidAuto = ::openAndroidAuto,
        onWifi = { WifiPanel.open(this) },
        onPermissions = { askPermissions.launch(PERMISSIONS.toTypedArray()) },
        onBattery = { BatteryWatch.askExemption(this) },
        onNotifications = { open(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
        onSaverMap = { on ->
            change { it.copy(saverMap = on) }
            setup = setup.copy(saverMap = on)
        },
        onFillApps = { on ->
            change { it.copy(fillApps = on) }
            setup = setup.copy(fillApps = on)
        },
        onDashName = { typed ->
            setup = setup.copy(dashName = typed)
            DashPairing.open(this).ssid = typed
            DashWifiSuggestions.syncSoon(this)
        },
        onDashPassword = { typed ->
            setup = setup.copy(dashPassword = typed)
            DashPairing.open(this).password = typed
        },
        onForgetDash = ::forgetDash,
        onShareLogs = { DiagnosticsExport.shareFrom(this, withRecordings = false) },
        onDeveloper = { open(Intent(Intent.ACTION_VIEW, Uri.parse(Credits.SOURCE_URL))) },
    )

    /** A setting changed in the setup, taken at once by a map that is on. */
    private fun change(to: (DashMapSettings) -> DashMapSettings) {
        val store = SettingsStore.open(this)
        store.save(to(store.load()))
        ProjectionService.refit(this)
    }

    private fun toggle() {
        val now = ProjectionService.projection.value
        when {
            now.stopping -> Unit
            now.phase == Phase.STOPPED -> start()
            else -> {
                ProjectionService.stop(this)
                // Without this access the route in Google Maps cannot be ended for the rider (MapsRoute): said, or it looks as if Stop did not work.
                val left = if (setup.notifications == null) R.string.stop_route_yours else R.string.stop_route_left
                if (setup.notifications != true) android.widget.Toast.makeText(this, left, android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun start() {
        val asks = StartAsks.permissions(
            Build.VERSION.SDK_INT, card = false, granted(StartAsks.NOTIFICATIONS), granted(StartAsks.FINE_LOCATION),
            DashPairing.open(this).ssid.isNotBlank(),
        )
        if (asks.isEmpty()) ProjectionService.start(this) else askThenStart.launch(asks.toTypedArray())
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    /** The icon's shortcut and the Quick Settings tile start the map; the notice about Android Auto opens its settings. Each is taken once. */
    private fun handle(intent: Intent?) {
        intent ?: return
        val unlocked = getSystemService(android.app.KeyguardManager::class.java)?.isKeyguardLocked == false
        val starts = QuickStart.switchesOn(intent.action, ProjectionService.projection.value, termsAccepted = true, unlocked)
        if (intent.action == QuickStart.ACTION) intent.action = null
        if (starts) start()
        if (intent.getBooleanExtra(ProjectionNotification.EXTRA_OPEN_AA_SETTINGS, false)) {
            intent.removeExtra(ProjectionNotification.EXTRA_OPEN_AA_SETTINGS)
            openAndroidAuto()
        }
    }

    override fun onResume() {
        super.onResume()
        readSetup()
        learnDashName()
        forgetRemovalFromRecents()
        // Back from Android Auto's settings, where its server may have been switched on: dial now, not at the end of the wait.
        if (leftForAndroidAuto) AaDialNow.now()
        leftForAndroidAuto = false
    }

    /** The rider is back: a map swiped away from the recent apps may be brought back again if Android closes it later. */
    private fun forgetRemovalFromRecents() {
        val context = applicationContext
        thread(name = "resume-book") { runCatching { ProjectionResumeBook.open(context).reopened() } }
    }

    private fun granted(permission: String) = checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    private fun readSetup() {
        val pairing = DashPairing.open(this)
        val settings = SettingsStore.open(this).load()
        setup = SetupUi(
            permissions = PERMISSIONS.filter { it != Manifest.permission.ACCESS_COARSE_LOCATION }.all(::granted),
            battery = BatteryWatch.read(this).exempt,
            notifications = if (BuildConfig.APP_NAMES) packageName in NotificationManagerCompat.getEnabledListenerPackages(this) else null,
            androidAutoInstalled = AndroidAuto.installedVersion(this) != null,
            saverMap = settings.saverMap,
            fillApps = settings.fillApps,
            dashName = pairing.ssid,
            dashPassword = pairing.password,
        )
    }

    /** Android shows the Wi-Fi list only to an app on the screen, so the dash's name is learned here and is known by the time the map starts. */
    private fun learnDashName() {
        if (!PhonePlace.mayScan(this)) return
        val wifi = DashWifiManager(this, lifecycleScope)
        thread(name = "dash-name") {
            val pairing = DashPairing.open(this)
            val learned = DashName.Learner({ pairing.ssid }, { pairing.ssidPrefix }, wifi::findDashSsid, { pairing.ssid = it }).learn()
            if (learned != null) DashWifiSuggestions.sync(this)
        }
    }

    private fun forgetDash() {
        ProjectionService.stop(this)
        DashPairing.open(this).forget()
        com.dashmap.app.dash.DashReadings.clear()
        DashWifiSuggestions.syncSoon(this)
        readSetup()
    }

    private fun openAndroidAuto() {
        AndroidAutoStore.open(this, say = { RideDiagnostics.log("aa-server", it) })
        leftForAndroidAuto = true
    }

    /** An invoice or a paper picked by the rider is copied in, so it is still here when the first one is moved or deleted. */
    private fun keepFile(from: Uri, done: (String) -> Unit) {
        val extension = when (contentResolver.getType(from)) {
            "application/pdf" -> "pdf"
            "image/png" -> "png"
            "image/webp" -> "webp"
            else -> "jpg"
        }
        garageStore.keep(extension, { contentResolver.openInputStream(from) }) { name ->
            if (name == null) say(R.string.garage_file_failed) else runOnUiThread { done(name) }
        }
    }

    private fun viewFile(name: String) {
        val type = if (name.endsWith(".pdf")) "application/pdf" else "image/*"
        runCatching {
            val file = FileProvider.getUriForFile(this, "$packageName.fileprovider", garageStore.file(name))
            startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(file, type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        }.onFailure { say(R.string.garage_file_no_app) }
    }

    private fun say(text: Int) = runOnUiThread { android.widget.Toast.makeText(this, text, android.widget.Toast.LENGTH_LONG).show() }

    private fun open(page: Intent) {
        runCatching { startActivity(page) }.onFailure { RideDiagnostics.log("ui", "a page of Android did not open: $it") }
    }

    private enum class Page { HOME, SETUP, GARAGE }

    private companion object {
        val PERMISSIONS = StartAsks.LOCATION + listOfNotNull(StartAsks.NOTIFICATIONS.takeIf { Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU })
    }
}
