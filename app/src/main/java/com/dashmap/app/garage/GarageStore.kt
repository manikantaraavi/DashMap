package com.dashmap.app.garage

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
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

    /** A zip of the records with their invoices and papers, written where the rider chose. [done] is told on another thread. */
    fun backup(open: () -> OutputStream?, done: (Boolean) -> Unit) {
        scope.launch { done(disk.withLock { runCatching { pack(open() ?: throw IOException("nowhere to write")) }.isSuccess }) }
    }

    /** Takes a [backup] in place of what is here. A file that is not one, or is damaged, changes nothing. */
    fun restore(open: () -> InputStream?, done: (Boolean) -> Unit) {
        scope.launch {
            done(disk.withLock { runCatching { now.value = unpack(open() ?: throw IOException("nothing to read")) }.isSuccess })
        }
    }

    internal fun pack(to: OutputStream) = ZipOutputStream(to.buffered()).use { zip ->
        val garage = now.value ?: read()
        zip.putNextEntry(ZipEntry(records.name))
        zip.write(GarageText.write(garage).toByteArray())
        for (kept in garage.files.map(::file).filter { it.isFile }) {
            zip.putNextEntry(ZipEntry(kept.name))
            kept.inputStream().use { it.copyTo(zip) }
        }
    }

    /** Everything is unpacked and read beside the records first; only a whole backup is then moved in. */
    internal fun unpack(from: InputStream): Garage {
        val aside = File(folder, "restoring")
        aside.deleteRecursively()
        Files.createDirectories(aside.toPath())
        try {
            ZipInputStream(from.buffered()).use { zip ->
                var total = 0L
                while (true) {
                    val name = (zip.nextEntry ?: break).name
                    // Only the names a backup has: any other could point outside the folder.
                    if (name != records.name && !NAME.matches(name)) throw IOException("not a garage backup")
                    total += pour(zip, File(aside, name), MAX_BACKUP - total)
                }
            }
            val read = GarageText.read(File(aside, records.name).readText())
            if (!read.clean) throw IOException("the backup is damaged")
            if (records.isFile) records.copyTo(File(folder, "garage-before-restore.txt"), overwrite = true)
            for (kept in read.garage.files) {
                val file = File(aside, kept)
                if (NAME.matches(kept) && file.isFile) Files.move(file.toPath(), file(kept).toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
            write(read.garage)
            return read.garage
        } finally {
            aside.deleteRecursively()
        }
    }

    /** Copies [from] into [to] and says how much it was; over [most] bytes it stops. */
    private fun pour(from: InputStream, to: File, most: Long): Long = to.outputStream().use { output ->
        val buffer = ByteArray(BUFFER)
        var total = 0L
        while (true) {
            val n = from.read(buffer)
            if (n < 0) break
            total += n
            if (total > most) throw IOException("over $most bytes")
            output.write(buffer, 0, n)
        }
        total
    }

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
            from.use { pour(it, file, MAX_BYTES) }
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
        private const val MAX_BACKUP = 1024L * 1024 * 1024
        private val NAME = Regex("file-[0-9A-Za-z-]+\\.[a-z]{1,5}")
        private const val DAY_MS = 24L * 60 * 60 * 1000

        @Volatile private var one: GarageStore? = null

        fun open(context: Context): GarageStore =
            one ?: synchronized(this) { one ?: GarageStore(File(context.applicationContext.filesDir, FOLDER)).also { one = it } }
    }
}
