package com.reau.app.garage

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The garage in the app's own folder, on this phone only. Read when the app is opened and written when something changes, never in between. */
class GarageStore(private val folder: File) {
    private val records = File(folder, "garage.txt")
    private val disk = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val now = MutableStateFlow<Garage?>(null)

    /** Null until it is read, and when it could not be: nothing is then written over it. */
    val garage: StateFlow<Garage?> = now.asStateFlow()

    fun load() {
        if (now.value != null) return
        scope.launch {
            disk.withLock {
                if (now.value == null) runCatching { read() }.onSuccess { now.value = it }
            }
        }
    }

    /** From the main thread only. [failed] is called on another one. */
    fun change(failed: () -> Unit, edit: (Garage) -> Garage) {
        now.value = edit(now.value ?: return)
        scope.launch {
            disk.withLock { runCatching { now.value?.let(::write) } }.onFailure { failed() }
        }
    }

    /** Copies an invoice or a paper in and gives its name to [done], or null when it did not work. Both are told on another thread. */
    fun keep(extension: String, open: () -> InputStream?, done: (String?) -> Unit) {
        scope.launch { done(disk.withLock { runCatching { copy(extension, open) }.getOrNull() }) }
    }

    fun file(name: String) = File(folder, name)

    internal fun read(): Garage {
        if (!records.isFile) return Garage()
        val read = GarageText.read(records.readText())
        if (read.clean) {
            sweep(read.garage.files)
        } else {
            // What could not be read is kept beside it: the next change writes the records again without it.
            records.copyTo(File(folder, "garage-damaged-${System.currentTimeMillis()}.txt"), overwrite = true)
        }
        return read.garage
    }

    /** The new file takes the old one's place in one step, so a phone that dies in the middle keeps the old records. */
    internal fun write(garage: Garage) {
        Files.createDirectories(folder.toPath())
        val next = File(folder, "garage.txt.new")
        FileOutputStream(next).use {
            it.write(GarageText.write(garage).toByteArray())
            it.fd.sync()
        }
        Files.move(next.toPath(), records.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }

    private fun copy(extension: String, open: () -> InputStream?): String {
        Files.createDirectories(folder.toPath())
        val file = File(folder, "$KEPT${UUID.randomUUID()}.$extension")
        try {
            val from = open() ?: throw IOException("nothing to read")
            from.use { input ->
                file.outputStream().use { output ->
                    val buffer = ByteArray(BUFFER)
                    var total = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        total += n
                        if (total > MAX_BYTES) throw IOException("over $MAX_BYTES bytes")
                        output.write(buffer, 0, n)
                    }
                }
            }
        } catch (e: IOException) {
            file.delete()
            throw e
        }
        return file.name
    }

    /** Files no record names any more: of a deleted record, or picked in a form that was cancelled. A day old at least, so one just picked is safe. */
    private fun sweep(used: Set<String>) {
        val old = System.currentTimeMillis() - DAY_MS
        folder.listFiles { f -> f.name.startsWith(KEPT) && f.name !in used && f.lastModified() < old }?.forEach { it.delete() }
    }

    companion object {
        const val FOLDER = "garage"
        private const val KEPT = "file-"
        private const val BUFFER = 64 * 1024
        private const val MAX_BYTES = 30L * 1024 * 1024
        private const val DAY_MS = 24L * 60 * 60 * 1000

        @Volatile private var one: GarageStore? = null

        fun open(context: Context): GarageStore =
            one ?: synchronized(this) { one ?: GarageStore(File(context.applicationContext.filesDir, FOLDER)).also { one = it } }
    }
}
