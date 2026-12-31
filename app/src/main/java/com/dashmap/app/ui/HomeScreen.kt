package com.dashmap.app.ui

import android.content.res.Configuration
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dashmap.app.R
import com.dashmap.app.service.Phase
import com.dashmap.app.service.Projection
import com.dashmap.app.ui.components.DashFace
import com.dashmap.app.ui.components.HoldToStop
import com.dashmap.app.ui.components.LocalBackdrop
import com.dashmap.app.ui.components.MapInk
import com.dashmap.app.ui.components.NightMap
import com.dashmap.app.ui.components.backdrop
import com.dashmap.app.ui.components.glass
import com.dashmap.app.ui.components.motionOff

/** What is still to be allowed on the phone, and the dash's Wi-Fi. */
data class SetupUi(
    val permissions: Boolean = false,
    val battery: Boolean = false,
    /** The names of the apps that notify; null in the build without them (BuildConfig.APP_NAMES). */
    val notifications: Boolean? = null,
    val androidAutoInstalled: Boolean = true,
    val saverMap: Boolean = false,
    val fillApps: Boolean = false,
    val dashName: String = "",
    val dashPassword: String = "",
) {
    /** The steps Android can confirm; the Android Auto server only shows when the map is started. */
    val left: Int get() = listOf(permissions, battery, notifications).count { it == false }
}

class HomeActions(
    val onToggle: () -> Unit = {},
    val onSetup: () -> Unit = {},
    val onBack: () -> Unit = {},
    val onGarage: () -> Unit = {},
    val onAndroidAuto: () -> Unit = {},
    val onWifi: () -> Unit = {},
    val onPermissions: () -> Unit = {},
    val onBattery: () -> Unit = {},
    val onNotifications: () -> Unit = {},
    val onDashName: (String) -> Unit = {},
    val onDashPassword: (String) -> Unit = {},
    val onForgetDash: () -> Unit = {},
    val onSaverMap: (Boolean) -> Unit = {},
    val onFillApps: (Boolean) -> Unit = {},
    val onShareLogs: () -> Unit = {},
    val onDeveloper: () -> Unit = {},
)

private val EDGE = 20.dp
internal val WIDE = 480.dp
private val DIAL = 300.dp
private const val WORDS_MS = 180
private const val NANOS_PER_MS = 1_000_000f
private val PRESS_KEYS = setOf(Key.Enter, Key.NumPadEnter, Key.Spacebar, Key.DirectionCenter)
private const val PRESSED = 0.96f

private val NIGHT = MapInk(
    ground = Color(0xFF0A1220), low = Color(0xFF111A2B), street = Color(0xFF24324A), water = Color(0x991C5FA8), park = Color(0x80176B57), route = Color(0xFFFF7A1A),
)
private val DAY = MapInk(
    ground = Color(0xFFE9EEF4), low = Color(0xFFDDE6EE), street = Color(0xFFFFFFFF), water = Color(0xB38CC4F2), park = Color(0xB3A5DDB8), route = Color(0xFFFF7A1A),
)

/** The map behind everything, and the glass that lies on it. */
@Composable
internal fun OverMap(content: @Composable BoxScope.() -> Unit) {
    val picture = rememberGraphicsLayer()
    val ink = if (isSystemInDarkTheme()) NIGHT else DAY
    Box(Modifier.fillMaxSize().background(ink.ground)) {
        NightMap(ink, Modifier.backdrop(picture))
        CompositionLocalProvider(LocalBackdrop provides picture) {
            Box(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = EDGE), Alignment.TopCenter, content = content)
        }
    }
}

/** The glass's own tint: enough of the ground's colour for the words to read over any part of the map. */
@Composable
internal fun tint(): Color = if (isSystemInDarkTheme()) Color(0x990D1524) else Color(0xB8FFFFFF)

/** The whole app in one look: the dash in small, what is going on in words, and one dock of glass with the two sides and the button. */
@Composable
fun HomeScreen(p: Projection, setup: SetupUi, garageDue: Boolean, actions: HomeActions) = OverMap {
    val said = HomeText.of(p.headline)
    val sideways = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        TopBar(stringResource(R.string.app_name)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val garage = if (garageDue) R.string.garage_title_due else R.string.garage_title
                RoundButton(R.drawable.ic_ms_garage_home, garage, actions.onGarage, Modifier.testTag("garage"), dot = garageDue)
                RoundButton(R.drawable.ic_ms_tune, R.string.setup_title, actions.onSetup, Modifier.testTag("setup"), dot = setup.left > 0)
            }
        }
        if (sideways) {
            Row(Modifier.weight(1f).padding(bottom = 12.dp), Arrangement.spacedBy(28.dp), Alignment.CenterVertically) {
                Dial(said, Modifier.weight(1f, fill = false).heightIn(max = DIAL).aspectRatio(1f, matchHeightConstraintsFirst = true))
                Column(Modifier.weight(1f)) {
                    Words(p, said, Modifier.weight(1f))
                    Dock(p, said, setup, actions)
                }
            }
        } else {
            Words(p, said, Modifier.weight(1f).widthIn(max = WIDE)) {
                Dial(said, Modifier.widthIn(max = DIAL).fillMaxWidth(0.86f).aspectRatio(1f))
            }
            Dock(p, said, setup, actions, Modifier.widthIn(max = WIDE).padding(bottom = 12.dp))
        }
    }
}

/** The state in words, always in the same place; only the words change. */
@Composable
private fun Words(p: Projection, said: HomeText.Said, modifier: Modifier, first: @Composable () -> Unit = {}) = Column(
    modifier.verticalScroll(rememberScrollState()).padding(vertical = 16.dp),
    Arrangement.spacedBy(28.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
) {
    first()
    Crossfade(
        said.title to (p.problem ?: stringResource(said.help)), Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        tween(if (motionOff()) 0 else WORDS_MS), label = "words",
    ) { (title, help) ->
        Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
            Text(
                stringResource(title), Modifier.testTag("headline"), MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center,
            )
            Text(help, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** One piece of glass for all there is to touch; what lies in it is flat, never glass on glass. */
@Composable
private fun Dock(p: Projection, said: HomeText.Said, setup: SetupUi, actions: HomeActions, modifier: Modifier = Modifier) = Column(
    modifier.fillMaxWidth().glass(38.dp, tint()).padding(12.dp), Arrangement.spacedBy(12.dp),
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Side(R.drawable.ic_ms_directions_car, R.string.side_android_auto, HomeText.androidAuto(p))
        Box(Modifier.size(1.dp, 36.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)))
        Side(R.drawable.ic_ms_speed, R.string.side_dash, HomeText.dash(p))
    }
    Fix(said.fix, p.phase == Phase.STOPPED && setup.left > 0, actions)
    Toggle(on = p.phase != Phase.STOPPED, enabled = !p.stopping, actions.onToggle)
}

/**
 * Start with a touch, stop with a hold: the button fills while it is held and empties when let go. It is one button in both states, so a keyboard's focus stays
 * on it; Enter or space work as the finger does, and a screen reader stops with its usual double tap.
 */
@Composable
private fun Toggle(on: Boolean, enabled: Boolean, onToggle: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val go by rememberUpdatedState(onToggle)
    val buzz = LocalHapticFeedback.current
    val touch = remember { MutableInteractionSource() }
    var held by remember { mutableStateOf(false) }
    var full by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(on, enabled) { if (!on || !enabled) held = false }
    LaunchedEffect(held) {
        var last = withFrameNanos { it }
        while (if (held) full < 1f else full > 0f) {
            val now = withFrameNanos { it }
            full = HoldToStop.next(full, held, (now - last) / NANOS_PER_MS)
            last = now
        }
        if (held) {
            held = false
            buzz.performHapticFeedback(HapticFeedbackType.LongPress)
            go()
        }
    }
    val size by animateFloatAsState(if (held && !motionOff()) PRESSED else 1f, spring(Spring.DampingRatioMediumBouncy), label = "press")
    val text = stringResource(if (!on) R.string.action_start else if (held) R.string.action_holding else R.string.action_hold)
    val stop = stringResource(R.string.action_stop)
    val ink = if (on) scheme.onSurface else scheme.onPrimary
    Row(
        Modifier.fillMaxWidth().scale(size).testTag("toggle")
            .semantics(mergeDescendants = true) {
                role = Role.Button
                if (enabled) onClick(if (on) stop else null) { go(); true } else disabled()
            }
            .onFocusChanged { if (!it.isFocused) held = false }
            .onKeyEvent { key ->
                if (!enabled || key.key !in PRESS_KEYS) return@onKeyEvent false
                val first = key.type == KeyEventType.KeyDown && key.nativeKeyEvent.repeatCount == 0
                if (key.type == KeyEventType.KeyUp) held = false else if (first && on) held = true else if (first) go()
                true
            }
            .focusable(enabled, touch).focusRing(touch, 26.dp)
            .pointerInput(on, enabled) {
                if (enabled) {
                    detectTapGestures(
                        onPress = {
                            if (on) {
                                held = true
                                tryAwaitRelease()
                                held = false
                            }
                        },
                        onTap = { if (!on) go() },
                    )
                }
            }
            .clip(RoundedCornerShape(26.dp))
            .background(if (on) scheme.onSurface.copy(alpha = 0.10f) else scheme.primary.copy(alpha = if (enabled) 1f else 0.5f))
            .drawBehind { drawRect(scheme.error.copy(alpha = 0.55f), size = Size(this.size.width * full, this.size.height)) }
            .heightIn(min = 68.dp).padding(horizontal = 24.dp),
        Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
    ) {
        Icon(painterResource(if (on) R.drawable.ic_ms_stop_circle else R.drawable.ic_ms_power_settings_new), null, Modifier.size(28.dp), tint = ink)
        Text(text, style = MaterialTheme.typography.titleLarge, color = ink)
    }
}

@Composable
internal fun TopBar(title: String, button: @Composable () -> Unit) = Row(
    Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically,
) {
    Text(title, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
    button()
}

/** Where a keyboard is. */
@Composable
private fun Modifier.focusRing(touch: MutableInteractionSource, radius: Dp): Modifier {
    val here by touch.collectIsFocusedAsState()
    return if (here) border(3.dp, MaterialTheme.colorScheme.onSurface, RoundedCornerShape(radius)) else this
}

/** A button gives a little under the finger. */
@Composable
internal fun Modifier.press(enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val touch = remember { MutableInteractionSource() }
    val down by touch.collectIsPressedAsState()
    val size by animateFloatAsState(if (down && !motionOff()) PRESSED else 1f, spring(Spring.DampingRatioMediumBouncy), label = "press")
    return this.scale(size).focusRing(touch, 26.dp).clickable(touch, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
}

@Composable
internal fun RoundButton(@DrawableRes icon: Int, @StringRes name: Int, onClick: () -> Unit, modifier: Modifier = Modifier, dot: Boolean = false) =
    Box(modifier.press(onClick = onClick)) {
        Box(Modifier.size(52.dp).glass(26.dp, tint()), Alignment.Center) {
            Icon(painterResource(icon), stringResource(name), Modifier.size(26.dp), tint = MaterialTheme.colorScheme.onSurface)
        }
        if (dot) Box(Modifier.align(Alignment.TopEnd).size(14.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
    }

/** What a state asks for: solid orange when the map needs it, quiet when it is only the setup still to finish. */
@Composable
private fun Fix(fix: HomeText.Fix, setupLeft: Boolean, actions: HomeActions) {
    val (icon, text, go) = when {
        fix == HomeText.Fix.ANDROID_AUTO -> Triple(R.drawable.ic_ms_directions_car, R.string.action_open_aa, actions.onAndroidAuto)
        fix == HomeText.Fix.WIFI -> Triple(R.drawable.ic_ms_wifi, R.string.action_wifi, actions.onWifi)
        fix == HomeText.Fix.SETUP || setupLeft -> Triple(R.drawable.ic_ms_tune, R.string.action_finish_setup, actions.onSetup)
        else -> return
    }
    val scheme = MaterialTheme.colorScheme
    val strong = fix != HomeText.Fix.NONE
    val ink = if (strong) scheme.onPrimary else scheme.onSurface
    Row(
        Modifier.testTag("fix").press(onClick = go).fillMaxWidth()
            .background(if (strong) scheme.primary else scheme.onSurface.copy(alpha = 0.10f), RoundedCornerShape(26.dp))
            .heightIn(min = 60.dp).padding(horizontal = 24.dp),
        Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), null, Modifier.size(26.dp), tint = ink)
        Text(stringResource(text), style = MaterialTheme.typography.titleMedium, color = ink)
    }
}

@Composable
private fun colorOf(tone: HomeText.Tone): Color = when (tone) {
    HomeText.Tone.OFF -> MaterialTheme.colorScheme.onSurfaceVariant
    HomeText.Tone.BUSY -> MaterialTheme.colorScheme.primary
    HomeText.Tone.GOOD -> MaterialTheme.colorScheme.tertiary
    HomeText.Tone.BAD -> MaterialTheme.colorScheme.error
}

/** The dash in small, set in a round lens of clear glass. */
@Composable
private fun Dial(said: HomeText.Said, modifier: Modifier) = Box(modifier.glass(DIAL / 2, tint().copy(alpha = 0.20f), blur = 2f)) {
    DashFace(
        if (isSystemInDarkTheme()) NIGHT else DAY, colorOf(said.tone), MaterialTheme.colorScheme.onSurfaceVariant,
        busy = said.tone == HomeText.Tone.BUSY, on = said.tone == HomeText.Tone.GOOD, bad = said.tone == HomeText.Tone.BAD,
    )
}

@Composable
private fun RowScope.Side(@DrawableRes icon: Int, @StringRes name: Int, state: HomeText.Side) = Row(
    Modifier.weight(1f).padding(horizontal = 8.dp).semantics(mergeDescendants = true) {}, Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
) {
    Box {
        Icon(painterResource(icon), null, Modifier.size(28.dp), tint = MaterialTheme.colorScheme.onSurface)
        Box(Modifier.align(Alignment.BottomEnd).size(10.dp).background(colorOf(state.tone), CircleShape))
    }
    Column {
        Text(stringResource(name), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        Text(stringResource(state.text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Everything done once, in three panes: what Android has to allow, Android Auto, and the dash's Wi-Fi. What is left to do comes with its number. */
@Composable
fun SetupScreen(setup: SetupUi, version: String, actions: HomeActions) = OverMap {
    Column(Modifier.fillMaxSize().widthIn(max = WIDE)) {
        TopBar(stringResource(R.string.setup_title)) {
            RoundButton(R.drawable.ic_ms_arrow_back, R.string.action_done, actions.onBack, Modifier.testTag("done"))
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 16.dp), Arrangement.spacedBy(14.dp)) {
            Pane(R.string.setup_allow, if (setup.left == 0) stringResource(R.string.setup_all_done) else stringResource(R.string.setup_left, setup.left)) {
                Step(R.drawable.ic_pin, R.string.setup_permissions, R.string.setup_permissions_help, setup.permissions, actions.onPermissions)
                Step(R.drawable.ic_ms_battery_alert, R.string.setup_battery, R.string.setup_battery_help, setup.battery, actions.onBattery)
                if (setup.notifications != null) Step(R.drawable.ic_bell, R.string.setup_notifications, R.string.setup_notifications_help, setup.notifications, actions.onNotifications)
            }
            Pane(R.string.setup_aa) {
                val here = setup.androidAutoInstalled
                Step(R.drawable.ic_ms_directions_car, if (here) R.string.setup_server else R.string.action_get_aa, if (here) R.string.setup_aa_help else R.string.setup_get_help, null, actions.onAndroidAuto)
                if (here) Step(R.drawable.ic_ms_music_off, R.string.setup_music, R.string.setup_music_help, null, actions.onAndroidAuto)
            }
            DashWifi(setup, actions)
            Pane(R.string.setup_map) {
                Choice(R.drawable.ic_ms_fullscreen, R.string.setup_fill, R.string.setup_fill_help, setup.fillApps, "fill_apps", actions.onFillApps)
                Choice(R.drawable.ic_ms_map, R.string.setup_saver, R.string.setup_saver_help, setup.saverMap, "saver_map", actions.onSaverMap)
            }
            Pane(null) { Step(R.drawable.ic_ms_share, R.string.action_share_logs, R.string.share_logs_help, null, actions.onShareLogs) }
            Pane(null) {
                Step(R.drawable.ic_ms_link, R.string.made_by, R.string.made_by_help, null, actions.onDeveloper)
                Text(
                    stringResource(R.string.about, version), Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** One pane of glass with a title and flat rows in it. */
@Composable
private fun Pane(@StringRes title: Int?, note: String? = null, rows: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxWidth().glass(32.dp, tint()).padding(8.dp),
) {
    if (title != null) {
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 4.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(stringResource(title), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            if (note != null) Text(note, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    rows()
}

/** One thing to do: a touch anywhere on it does it. [done] is null for what Android cannot confirm. */
@Composable
private fun Step(@DrawableRes icon: Int, @StringRes title: Int, @StringRes help: Int, done: Boolean?, onClick: () -> Unit) = Row(
    Modifier.press(enabled = done != true, onClick).fillMaxWidth().heightIn(min = 72.dp).padding(horizontal = 12.dp, vertical = 10.dp),
    Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
) {
    val scheme = MaterialTheme.colorScheme
    Badge(icon, if (done == false) scheme.primary else null)
    Column(Modifier.weight(1f)) {
        Text(stringResource(title), style = MaterialTheme.typography.titleMedium, color = scheme.onSurface)
        Text(stringResource(help), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
    }
    Icon(
        painterResource(if (done == true) R.drawable.ic_ms_check_circle else R.drawable.ic_ms_chevron_right),
        if (done == true) stringResource(R.string.setup_allowed) else null, Modifier.size(26.dp), tint = if (done == true) scheme.tertiary else scheme.onSurfaceVariant,
    )
}

/** Something on or off: the whole row is the switch. */
@Composable
private fun Choice(@DrawableRes icon: Int, @StringRes title: Int, @StringRes help: Int, on: Boolean, tag: String, change: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = change).testTag(tag).heightIn(min = 72.dp)
        .padding(horizontal = 12.dp, vertical = 10.dp),
    Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
) {
    val scheme = MaterialTheme.colorScheme
    Badge(icon)
    Column(Modifier.weight(1f)) {
        Text(stringResource(title), style = MaterialTheme.typography.titleMedium, color = scheme.onSurface)
        Text(stringResource(help), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
    }
    Switch(on, null)
}

/** An icon in a round: solid when it waits for the rider. */
@Composable
internal fun Badge(@DrawableRes icon: Int, solid: Color? = null) {
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.size(48.dp).background(solid ?: scheme.onSurface.copy(alpha = 0.10f), CircleShape), Alignment.Center) {
        Icon(painterResource(icon), null, Modifier.size(24.dp), tint = if (solid != null) scheme.onPrimary else scheme.onSurface)
    }
}

@Composable
private fun DashWifi(setup: SetupUi, actions: HomeActions) = Pane(R.string.setup_wifi) {
    Column(Modifier.padding(12.dp), Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.setup_wifi_help), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(
            setup.dashName, actions.onDashName, Modifier.fillMaxWidth().testTag("dash_name"), singleLine = true, shape = RoundedCornerShape(18.dp),
            label = { Text(stringResource(R.string.setup_wifi_name)) },
        )
        OutlinedTextField(
            setup.dashPassword, actions.onDashPassword, Modifier.fillMaxWidth().testTag("dash_password"), singleLine = true, shape = RoundedCornerShape(18.dp),
            label = { Text(stringResource(R.string.setup_wifi_password)) },
        )
        if (setup.dashName.isNotEmpty()) {
            Text(
                stringResource(R.string.action_forget_dash), Modifier.press(onClick = actions.onForgetDash).heightIn(min = 48.dp).padding(vertical = 12.dp),
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error,
            )
        }
    }
}
