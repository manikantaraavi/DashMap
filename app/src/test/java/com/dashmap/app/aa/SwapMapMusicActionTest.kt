package com.dashmap.app.aa

import com.dashmap.app.aa.JoystickBindings.Action
import com.dashmap.app.aa.JoystickBindings.Control
import com.dashmap.app.aa.JoystickBindings.Gesture
import com.dashmap.app.aa.JoystickBindings.Mode
import com.dashmap.app.aa.JoystickBindings.Slot
import com.dashmap.app.dash.EchoLabel
import com.dashmap.app.dash.protocol.DashButtonEvent
import com.dashmap.app.settings.DashMapSettings
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The joystick action "Switch map and music" (P32A), which took the place of "Open the navigation" and "Open the music app", and the three-way change of the list:
 * "Open the phone" and "Switch app" are gone. The page's side of it: what the press hands out, where the rider can pick it, how pages saved with the old names
 * read, that the removed actions are not on the screen's list, and the words in the three languages. What the tap decides is [SwapMapMusicTest].
 */
class SwapMapMusicActionTest {
    private val mediaUp = Slot(Mode.MEDIA, Control.UP, Gesture.ONCE)
    private val mediaLeft = Slot(Mode.MEDIA, Control.LEFT, Gesture.ONCE)
    private val mapDown = Slot(Mode.MAP, Control.DOWN, Gesture.ONCE)

    private fun source(path: String) = File("src/main/java/com/dashmap/app/$path").readText()

    // ── the action ──

    @Test
    fun `the action is the swap command, with or without Gemini's switch`() {
        assertEquals(AaCommand.SwapMapMusic, Action.SWAP_MAP_MUSIC.command(assistant = false))
        assertEquals(AaCommand.SwapMapMusic, Action.SWAP_MAP_MUSIC.command(assistant = true))
    }

    @Test
    fun `the joystick hands out the command, echoes the legend's name and says so in the log, in both modes`() {
        val page = JoystickBindings.DEFAULT.with(mediaUp, Action.SWAP_MAP_MUSIC).with(mapDown, Action.SWAP_MAP_MUSIC)
        val map = JoystickMap(page)
        val media = map.press(DashButtonEvent.VolumeUp(0x06), 0)
        assertEquals(listOf<AaCommand>(AaCommand.SwapMapMusic), media.sent)
        assertEquals(listOf("media up once -> SwapMapMusic"), media.lines)
        assertEquals(EchoLabel.SWAP_MAP_MUSIC, media.echo)
        val mapPress = map.press(DashButtonEvent.Unknown(0x15), 1_000)
        assertEquals(listOf<AaCommand>(AaCommand.SwapMapMusic), mapPress.sent)
        assertEquals(EchoLabel.SWAP_MAP_MUSIC, mapPress.echo)
    }

    @Test
    fun `it is a command for Android Auto, as far as the focus clearer's quiet spell goes`() {
        assertTrue(FocusClearer.toAndroidAuto(listOf(AaCommand.SwapMapMusic)))
    }

    @Test
    fun `it is not a music control, so the music card does not wait for it`() {
        assertFalse(JoystickBindings.DEFAULT.with(mediaUp, Action.SWAP_MAP_MUSIC).mediaControls)
    }

    @Test
    fun `the volume actions stay, as the steps the page still offers`() {
        val names = Action.entries.map { it.name }
        assertTrue(names.containsAll(listOf("VOLUME_UP", "VOLUME_DOWN")))
        assertEquals(AaCommand.Volume(1), Action.VOLUME_UP.command(assistant = false))
        assertEquals(AaCommand.Volume(-1), Action.VOLUME_DOWN.command(assistant = false))
    }

    @Test
    fun `it is on the list of every control, and no control has it by default or on a new install`() {
        for (slot in JoystickBindings.SLOTS) {
            assertTrue("${slot.key} offers it", Action.SWAP_MAP_MUSIC in Action.entries.filter { it.allowedAt(slot) })
            if (!JoystickBindings.isLocked(slot)) {
                assertEquals("${slot.key}: picked", Action.SWAP_MAP_MUSIC, JoystickBindings.DEFAULT.with(slot, Action.SWAP_MAP_MUSIC)[slot])
            }
            assertNotEquals("${slot.key} does not start with it", Action.SWAP_MAP_MUSIC, JoystickBindings.defaultOf(slot))
            assertNotEquals(
                "${slot.key} does not start with it on a new install",
                Action.SWAP_MAP_MUSIC, JoystickBindings.decode(DashMapSettings.DEFAULT_JOYSTICK)[slot],
            )
        }
        assertFalse(DashMapSettings.DEFAULT_JOYSTICK, "SWAP_MAP_MUSIC" in DashMapSettings.DEFAULT_JOYSTICK)
    }

    @Test
    fun `the info ring's switch is still the only one tied to its slot`() {
        // allowedAt answers for the removed actions' successor like for any other: everywhere but the ring's own slot is free of INFO_RING, and the swap is free everywhere.
        for (slot in JoystickBindings.SLOTS) assertTrue(slot.key, Action.SWAP_MAP_MUSIC.allowedAt(slot))
        assertTrue(Action.INFO_RING.allowedAt(JoystickBindings.INFO_RING_SLOT))
        assertFalse(Action.INFO_RING.allowedAt(mediaUp))
    }

    @Test
    fun `a locked control still takes no action, this one included`() {
        val locked = Slot(Mode.MAP, Control.UP, Gesture.ONCE)
        assertEquals(Action.NOTHING, JoystickBindings.DEFAULT.with(locked, Action.SWAP_MAP_MUSIC)[locked])
        assertEquals(Action.NOTHING, JoystickBindings.decode("map.up.once=SWAP_MAP_MUSIC")[locked])
    }

    @Test
    fun `the swap warns on the right side, where the dash's stray press lands`() {
        for (mode in Mode.entries) for (gesture in Gesture.entries) {
            assertTrue(GhostSideWarning.warns(Slot(mode, Control.RIGHT, gesture), Action.SWAP_MAP_MUSIC))
            assertFalse(GhostSideWarning.warns(Slot(mode, Control.LEFT, gesture), Action.SWAP_MAP_MUSIC))
        }
    }

    // ── what is saved ──

    @Test
    fun `it is saved by its name and read back, next to older choices`() {
        val page = JoystickBindings.DEFAULT.with(mediaUp, Action.SWAP_MAP_MUSIC)
        assertEquals("media.up.once=SWAP_MAP_MUSIC", page.encode())
        assertEquals(Action.SWAP_MAP_MUSIC, JoystickBindings.decode("media.up.once=SWAP_MAP_MUSIC")[mediaUp])
        assertEquals(page, JoystickBindings.decode(page.encode()))
        assertEquals(Action.HOME, JoystickBindings.decode("media.up.once=SWAP_MAP_MUSIC;media.left.once=HOME")[mediaLeft])
    }

    @Test
    fun `a page saved with the phone or the switch of apps drops them, and the slot goes back to its default`() {
        for (old in listOf("OPEN_PHONE", "CYCLE_APPS")) {
            val page = JoystickBindings.decode("media.up.once=$old;media.left.once=$old;media.down.once=$old")
            assertEquals(old, JoystickBindings.defaultOf(mediaUp), page[mediaUp])
            assertEquals(old, JoystickBindings.defaultOf(mediaLeft), page[mediaLeft])
            assertEquals(old, JoystickBindings.defaultOf(Slot(Mode.MEDIA, Control.DOWN, Gesture.ONCE)), page[Slot(Mode.MEDIA, Control.DOWN, Gesture.ONCE)])
            assertEquals("nothing is kept of them: $old", "", page.encode())
        }
    }

    @Test
    fun `the old names in one saved page, each read by its own rule, the rest kept`() {
        val saved = "media.up.once=OPEN_NAVIGATION;media.left.once=OPEN_PHONE;media.right.once=OPEN_MUSIC;media.center.once=CYCLE_APPS;" +
            "map.left.once=ZOOM_OUT;map.right.once=ZOOM_IN;media.down.once=VOLUME_UP"
        val page = JoystickBindings.decode(saved)
        assertEquals("the opener of the map is an action again, read as itself", Action.OPEN_NAVIGATION, page[mediaUp])
        assertEquals("the phone's slot is the default again", Action.WHEEL_PREVIOUS, page[mediaLeft])
        assertEquals(Action.OPEN_MUSIC, page[Slot(Mode.MEDIA, Control.RIGHT, Gesture.ONCE)])
        assertEquals("the switch of apps' slot is the default again", Action.CONFIRM, page[Slot(Mode.MEDIA, Control.CENTER, Gesture.ONCE)])
        assertEquals(Action.ZOOM_OUT, page[Slot(Mode.MAP, Control.LEFT, Gesture.ONCE)])
        assertEquals(Action.ZOOM_IN, page[Slot(Mode.MAP, Control.RIGHT, Gesture.ONCE)])
        assertEquals(Action.VOLUME_UP, page[Slot(Mode.MEDIA, Control.DOWN, Gesture.ONCE)])
        // Written back as read, the dropped ones gone, in the page's order.
        assertEquals(
            "media.right.once=OPEN_MUSIC;media.up.once=OPEN_NAVIGATION;media.down.once=VOLUME_UP;map.left.once=ZOOM_OUT;map.right.once=ZOOM_IN",
            page.encode(),
        )
        assertEquals("what is written is read the same", page, JoystickBindings.decode(page.encode()))
    }

    @Test
    fun `the old names are not actions any more, and are never written`() {
        val names = Action.entries.map { it.name }
        for (gone in listOf("OPEN_PHONE", "CYCLE_APPS")) assertFalse(gone, gone in names)
        val page = JoystickBindings.decode("media.up.once=OPEN_PHONE;media.left.once=CYCLE_APPS")
        for (gone in listOf("OPEN_PHONE", "CYCLE_APPS")) assertFalse(gone, gone in page.encode())
    }

    @Test
    fun `the pages saved before still read as they did`() {
        val before = listOf(
            "NOTHING", "WHEEL_PREVIOUS", "WHEEL_NEXT", "CONFIRM", "BACK", "HOME", "PLAY_PAUSE", "NEXT_SONG", "PREVIOUS_SONG",
            "VOLUME_UP", "VOLUME_DOWN", "ASSISTANT", "ZOOM_IN", "ZOOM_OUT", "INFO_RING",
        )
        assertTrue(Action.entries.map { it.name }.containsAll(before))
        assertEquals("nothing else but the swap and the two that open the map and the music, and the four focus arrows are gone", before.size + 3, Action.entries.size)
    }

    @Test
    fun `the removed code is gone from the app`() {
        assertFalse(File("src/main/java/com/dashmap/app/aa/AppCycle.kt").exists())
        for (path in listOf("aa/JoystickMap.kt", "aa/JoystickBindings.kt", "aa/AaReceiver.kt", "service/LiveSides.kt", "dash/ActionEcho.kt")) {
            val text = source(path)
            assertFalse("$path still has CycleApps", text.contains("CycleApps"))
            assertFalse("$path still has AppCycle", text.contains("AppCycle") || text.contains("appCycle"))
        }
    }

    // ── the live service ──

    @Test
    fun `the live service reads the screen from the watch, never from the net, and sends what the swap resolves`() {
        val live = source("service/LiveSides.kt")
        val made = live.substringAfter("private val swapMapMusic = com.dashmap.app.aa.SwapMapMusic(").substringBefore("\n    )")
        assertTrue(made, made.contains("screen = { com.dashmap.app.aa.AaScreens.watch.screen.value }"))
        assertTrue(made, made.contains("app = { com.dashmap.app.aa.AaScreens.watch.app.value }"))
        assertTrue(made, made.contains("RideDiagnostics.log(\"dash\", it)"))
        assertTrue(live, live.contains("AaCommand.SwapMapMusic -> receiver?.sendInput(swapMapMusic.resolve())"))
        // ScreenNet's buffers belong to the compositor's thread: nothing outside it classifies.
        assertFalse(source("aa/SwapMapMusic.kt").contains("classify("))
        assertFalse(live.contains("ScreenNet.classify"))
    }

    @Test
    fun `the echo of the swap is the destination's, chosen after the tap was sent`() {
        val live = source("service/LiveSides.kt")
        assertTrue(live, live.contains("com.dashmap.app.aa.SwapMapMusic.echoFor(named, swapMapMusic.lastTarget)"))
        // The tap is sent before its echo is shown (onButton: send, then echoAndLegend).
        val button = live.substringAfter("session.onButton = { event ->").substringBefore("releaseHeldSide()")
        assertTrue(button, button.indexOf("send(press.sent)") in 0 until button.indexOf("echoAndLegend("))
    }

    @Test
    fun `the receiver never takes the swap for an input`() {
        val receiver = source("aa/AaReceiver.kt")
        assertTrue(receiver, receiver.contains("AaCommand.SwapMapMusic -> return"))
    }

    @Test
    fun `the media and navigation buttons stay declared to Android Auto`() {
        // The swap sends them; the declaration is why Android Auto takes them. The phone button stays declared too, though no action sends it.
        assertEquals(65538, ServiceDiscoveryResponse.KEY_NAVIGATION)
        assertEquals(65537, ServiceDiscoveryResponse.KEY_MEDIA)
        assertTrue(ServiceDiscoveryResponse.KEY_NAVIGATION in ServiceDiscoveryResponse.SUPPORTED_KEYCODES)
        assertTrue(ServiceDiscoveryResponse.KEY_MEDIA in ServiceDiscoveryResponse.SUPPORTED_KEYCODES)
        assertEquals(ServiceDiscoveryResponse.SUPPORTED_KEYCODES.distinct(), ServiceDiscoveryResponse.SUPPORTED_KEYCODES)
        assertEquals(listOf(65536, 19, 20, 21, 22, 23, 4, 3, 84, 87, 88, 85, 5, 6, 65538, 65537, 65540), ServiceDiscoveryResponse.SUPPORTED_KEYCODES)
    }
}
