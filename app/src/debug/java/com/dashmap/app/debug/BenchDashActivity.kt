package com.dashmap.app.debug

import android.app.Activity
import android.net.Network
import android.os.Bundle
import android.util.Log
import com.dashmap.app.dash.DashSocket
import com.dashmap.app.dash.FakeDashPeer
import com.dashmap.app.data.RideDiagnostics
import com.dashmap.app.service.DashLinkUp
import com.dashmap.app.service.LiveSides
import com.dashmap.app.service.ProjectionService
import java.io.File
import kotlin.concurrent.thread

/**
 * Debug builds only, driven by adb (`--es do start|stop|voice|rest|save|press|silent|loud|analog|digital`): the projection goes to a fake dash inside this app
 * ([FakeDashPeer], over loopback), with no bike and no Wi-Fi asked for. `save` writes the video the dash got to files/bench.h264 and what it
 * counted to the log (tag DashBench). `press` takes `--ei code` (0x14 left, 0x13 right, 0x15 down, 0x12 up, 0x18 middle). It stays so until
 * the process ends.
 */
class BenchDashActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val order = intent.getStringExtra("do")
        val code = intent.getIntExtra("code", 0)
        when (order) {
            "start" -> start(intent.getIntExtra("density", 0))
            "stop" -> ProjectionService.stop(this)
            "voice" -> beep()
            "rest" -> rest(intent.getIntExtra("draw", 0), intent.getIntExtra("pause", 0))
            else -> tell(order, code)
        }
        finish()
    }

    private fun rest(draw: Int, pause: Int) {
        com.dashmap.app.service.MapRest.benchDrawMs = draw.toLong()
        com.dashmap.app.service.MapRest.benchRestMs = pause.toLong()
        RideDiagnostics.log("ui", "bench: the map draws $draw ms, rests $pause ms")
    }

    /** Two seconds of a soft tone of the usage a map speaks with: silent on the phone when Android Auto takes it. */
    private fun beep() {
        val rate = 16_000
        val tone = ShortArray(rate * 2) { (2_000 * kotlin.math.sin(it * 0.17)).toInt().toShort() }
        val usage = android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE).build()
        val format = android.media.AudioFormat.Builder().setSampleRate(rate).setEncoding(android.media.AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(android.media.AudioFormat.CHANNEL_OUT_MONO).build()
        thread(name = "beep") {
            val track = android.media.AudioTrack(usage, format, tone.size * 2, android.media.AudioTrack.MODE_STATIC, android.media.AudioManager.AUDIO_SESSION_ID_GENERATE)
            track.write(tone, 0, tone.size)
            track.play()
            Thread.sleep(1_000)
            RideDiagnostics.log("audio", "bench: the voice goes to device type ${track.routedDevice?.type} (25 is Android Auto, 2 the speaker)")
            Thread.sleep(1_500)
            track.release()
        }
    }

    /** Off the main thread: the fake dash's answers are network sends. */
    private fun tell(order: String?, code: Int) {
        val file = File(filesDir, "bench.h264")
        thread(name = "bench") {
            val dash = peer ?: return@thread
            when (order) {
                "save" -> Log.i(TAG, "saved ${dash.video.writeTo(file)} bytes; ${dash.told()}")
                "press" -> dash.pressButton(code)
                "silent" -> dash.silent = true
                "loud" -> dash.silent = false
                "analog" -> dash.showScreen(0x55)
                "digital" -> dash.showScreen(0xAA)
            }
        }
    }

    private fun FakeDashPeer.told(): String =
        "key=${sessionKey != null} ssid=$lastSsid packets=${packetsReceived.get()} frames=${video.frames.size} keyframes=${keyframeArrivals.size} " +
            "faults=${video.faults.size} ${video.faults.take(FAULTS_TOLD)} fpsLast10s=${lastFps()}"

    private fun FakeDashPeer.lastFps(): Double {
        val now = android.os.SystemClock.elapsedRealtime()
        return frameArrivals.count { now - it < WINDOW_MS } * MS_PER_S / WINDOW_MS
    }

    /** [density]: the dots per inch announced to Android Auto (0: the settings' own); fewer make its buttons smaller and show more of them. */
    private fun start(density: Int) {
        peer?.close()
        val dash = FakeDashPeer().apply { autoAck = true }
        peer = dash
        ProjectionService.sidesFactory = { context, report ->
            val setup = LiveSides.Setup.forPhone(context)
            val aa = if (density > 0) setup.aaConfig.copy(density = density) else setup.aaConfig
            LiveSides(context, report, setup.copy(aaConfig = aa, dashSocket = { DashSocket(null, dash.ctrlDest, dash.rtpDest) }, linkUp = { _, _ -> AlreadyThere }))
        }
        thread(name = "bench-beat") { runCatching { dash.beatEverySecond() } }
        RideDiagnostics.log("ui", "bench: the projection goes to the fake dash")
        ProjectionService.start(this)
    }

    private object AlreadyThere : DashLinkUp {
        override fun start(onReady: (ssid: String, network: Network?) -> Unit, onFailed: (String) -> Unit) = onReady("RE_BENCH_0001", null)

        override fun stop() = Unit
    }

    private companion object {
        const val TAG = "DashBench"
        const val FAULTS_TOLD = 3
        const val WINDOW_MS = 10_000L
        const val MS_PER_S = 1_000.0

        @Volatile var peer: FakeDashPeer? = null
    }
}
