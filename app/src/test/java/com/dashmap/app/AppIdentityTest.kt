package com.dashmap.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AppIdentityTest {
    private val gradle = File("build.gradle.kts").readText()
    private val manifest = File("src/main/AndroidManifest.xml").readText()

    @Test
    fun `DashMap is its own package, so it installs beside REau`() {
        assertEquals(if (BuildConfig.DEBUG) "com.dashmap.app.dev" else "com.dashmap.app", BuildConfig.APPLICATION_ID)
        assertTrue("the icon's shortcut", "resValue(\"string\", \"dashmap_application_id\", \"com.dashmap.app\")" in gradle)
        assertTrue("<string name=\"app_name\" translatable=\"false\">DashMap</string>" in File("src/main/res/values/strings.xml").readText())
    }

    @Test
    fun `the version code follows the version name`() {
        val (major, minor, patch) = Regex("""val appVersionName = "(\d+)\.(\d+)\.(\d+)"""").find(gradle)!!.destructured
        val code = Regex("""val releaseVersionCode = ([0-9_]+)""").find(gradle)!!.groupValues[1].replace("_", "").toInt()
        // The 2_000_000 keeps the public releases above the private test builds (see app/build.gradle.kts).
        assertEquals(2_000_000 + major.toInt() * 1_000_000 + minor.toInt() * 10_000 + patch.toInt() * 100, code)
    }

    @Test
    fun `a maps-only app asks for no microphone, calls or phone state`() {
        for (name in listOf("RECORD_AUDIO", "ANSWER_PHONE_CALLS", "READ_PHONE_STATE", "FOREGROUND_SERVICE_MICROPHONE")) assertFalse(name, name in manifest)
    }

    @Test
    fun `REau, its author and the licence are credited in the app and beside the code`() {
        val about = File("src/main/res/values/home.xml").readText()
        assertTrue("Based on REau" in about && "AGPL 3.0" in about)
        assertTrue("and who makes DashMap", "Made by Manikantaraavi" in about && "github.com/manikantaraavi/DashMap" in about)
        assertTrue(File("../LICENSE").isFile && File("../NOTICE").isFile)
    }

    @Test
    fun `the app asks for these permissions and has these services, and no other`() {
        val permissions = Regex("""<uses-permission android:name="android\.permission\.(\w+)"""").findAll(manifest).map { it.groupValues[1] }.toSet()
        assertEquals(
            setOf(
                "INTERNET", "ACCESS_NETWORK_STATE", "ACCESS_WIFI_STATE", "CHANGE_WIFI_STATE", "CHANGE_NETWORK_STATE", "ACCESS_COARSE_LOCATION",
                "ACCESS_FINE_LOCATION", "FOREGROUND_SERVICE", "FOREGROUND_SERVICE_CONNECTED_DEVICE", "FOREGROUND_SERVICE_LOCATION", "WAKE_LOCK",
                "POST_NOTIFICATIONS", "REQUEST_IGNORE_BATTERY_OPTIMIZATIONS",
            ),
            permissions,
        )
        assertEquals("the map and the tile", 2, Regex("<service").findAll(manifest).count())
        assertFalse("Play Protect blocks a download that has notification access", "NOTIFICATION_LISTENER" in manifest)
        assertTrue("only the build that asks for it", "BIND_NOTIFICATION_LISTENER_SERVICE" in File("src/appNames/AndroidManifest.xml").readText())
        assertEquals(false, BuildConfig.APP_NAMES)
        assertTrue("the name Play Protect shows", "android:label=\"\${appLabel}\"" in manifest)
        assertFalse("no accessibility service", "BIND_ACCESSIBILITY_SERVICE" in manifest)
    }

    @Test
    fun `nothing turns the lit lock screen on by itself, since there is no switch to turn it off`() {
        val callers = File("src/main/java").walk().filter { it.extension == "kt" && it.name != "LockModeNotice.kt" }
            .filter { "LockModeNotice.autoOn(" in it.readText() }.map { it.name }.toList()
        assertEquals(emptyList<String>(), callers)
    }

    @Test
    fun `opening the app takes back its removal from the recent apps`() {
        val onResume = File("src/main/java/com/dashmap/app/MainActivity.kt").readText().substringAfter("override fun onResume()").substringBefore("\n    }")
        assertTrue("forgetRemovalFromRecents()" in onResume)
    }
}
