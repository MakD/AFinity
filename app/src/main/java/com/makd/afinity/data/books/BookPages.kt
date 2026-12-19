package com.makd.afinity.data.books

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.Build
import android.os.ParcelFileDescriptor
import java.io.Closeable
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import me.zhanghai.android.libarchive.Archive
import me.zhanghai.android.libarchive.ArchiveEntry
import me.zhanghai.android.libarchive.ArchiveException
import timber.log.Timber

enum class BookContainer {
    PDF,
    ARCHIVE,
    UNKNOWN,
}

object BookFileSniffer {
    fun detect(file: File): BookContainer {
        val header = ByteArray(HEADER_BYTES)
        val read = file.inputStream().use { it.read(header) }
        if (read <= 0) return BookContainer.UNKNOWN
        return when {
            header.startsWith("%PDF") -> BookContainer.PDF
            header.startsWith("PK") -> BookContainer.ARCHIVE
            header.startsWith("Rar!") -> BookContainer.ARCHIVE
            header.startsWith(SEVEN_ZIP) -> BookContainer.ARCHIVE
            read >= 262 && String(header, 257, 5, Charsets.US_ASCII) == "ustar" ->
                BookContainer.ARCHIVE
            else -> BookContainer.UNKNOWN
        }
    }

    private fun ByteArray.startsWith(prefix: String): Boolean =
        startsWith(prefix.toByteArray(Charsets.US_ASCII))

    private fun ByteArray.startsWith(prefix: ByteArray): Boolean =
        size >= prefix.size && prefix.indices.all { this[it] == prefix[it] }

    private const val HEADER_BYTES = 512
    private val SEVEN_ZIP = byteArrayOf(0x37, 0x7A, 0xBC.toByte(), 0xAF.toByte(), 0x27, 0x1C)
}

interface BookPageSource : Closeable {
    val pageCount: Int

    suspend fun page(index: Int): File

    suspend fun thumbnail(index: Int): File = page(index)
}

class ComicPageSource
private constructor(
    private val pages: List<File>,
    private val progress: StateFlow<Progress>? = null,
    private val extraction: Job? = null,
) : BookPageSource {
    private data class Progress(val written: Int = 0, val finished: Boolean = false)

    override val pageCount: Int
        get() = pages.size

    override suspend fun page(index: Int): File {
        val file = pages[index]
        val state = progress ?: return file
        if (file.exists()) return file
        state.first { it.finished || file.exists() }
        if (file.exists()) return file
        throw BookOpenException(BookOpenError.CORRUPT)
    }

    override fun close() {
        extraction?.cancel()
    }

    companion object {
        private const val PAGES_DIR = "pages"
        private const val MANIFEST = "pages.list"
        private const val PARTIAL_SUFFIX = ".part"
        private const val BLOCK_SIZE = 64L * 1024L
        private val IMAGE_EXTENSIONS =
            setOf("jpg", "jpeg", "png", "webp", "gif", "avif", "bmp", "heic", "heif")
        private val ZIP_MAGIC = byteArrayOf(0x50, 0x4B, 0x03, 0x04)

        fun cached(bookDir: File): ComicPageSource? {
            val manifest = File(bookDir, MANIFEST)
            if (!manifest.exists()) return null
            val pagesDir = File(bookDir, PAGES_DIR)
            val pages = manifest.readLines().filter { it.isNotBlank() }.map { File(pagesDir, it) }
            if (pages.isEmpty() || pages.any { !it.exists() }) return null
            return ComicPageSource(pages)
        }

        suspend fun open(
            bookDir: File,
            source: File,
            deleteSource: Boolean = true,
        ): ComicPageSource {
            if (!withContext(Dispatchers.IO) { isZip(source) }) {
                return extract(bookDir, source, deleteSource)
            }
            return withContext(Dispatchers.IO) {
                val pagesDir = File(bookDir, PAGES_DIR)
                pagesDir.deleteRecursively()
                pagesDir.mkdirs()
                File(bookDir, MANIFEST).delete()
                val entries = mutableListOf<Pair<String, String>>()
                readArchive(source) { archive, name, extension ->
                    if (extension != null) {
                        entries += name to "%05d.%s".format(entries.size, extension)
                    }
                    Archive.readDataSkip(archive)
                }
                if (entries.isEmpty()) throw BookOpenException(BookOpenError.NO_PAGES)
                val ordered = entries.sortedWith { a, b -> NaturalOrder.compare(a.first, b.first) }
                val progress = MutableStateFlow(Progress())
                val job =
                    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                        try {
                            var written = 0
                            readArchive(source) { archive, _, extension ->
                                ensureActive()
                                if (extension == null || written >= entries.size) {
                                    Archive.readDataSkip(archive)
                                    return@readArchive
                                }
                                val fileName = entries[written++].second
                                val partial = File(pagesDir, fileName + PARTIAL_SUFFIX)
                                ParcelFileDescriptor.open(
                                        partial,
                                        ParcelFileDescriptor.MODE_WRITE_ONLY or
                                            ParcelFileDescriptor.MODE_CREATE or
                                            ParcelFileDescriptor.MODE_TRUNCATE,
                                    )
                                    .use { pfd -> Archive.readDataIntoFd(archive, pfd.fd) }
                                if (
                                    partial.length() == 0L ||
                                        !partial.renameTo(File(pagesDir, fileName))
                                ) {
                                    partial.delete()
                                }
                                progress.update { it.copy(written = it.written + 1) }
                            }
                            val present = ordered.filter { File(pagesDir, it.second).exists() }
                            if (present.isNotEmpty()) {
                                File(bookDir, MANIFEST)
                                    .writeText(present.joinToString("\n") { it.second })
                                if (deleteSource) source.delete()
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Timber.w(e, "Comic archive read failed: ${source.name}")
                        } finally {
                            progress.update { it.copy(finished = true) }
                        }
                    }
                ComicPageSource(ordered.map { File(pagesDir, it.second) }, progress, job)
            }
        }

        private fun isZip(file: File): Boolean {
            val header = ByteArray(ZIP_MAGIC.size)
            val read = file.inputStream().use { it.read(header) }
            return read == header.size && header.contentEquals(ZIP_MAGIC)
        }

        private inline fun readArchive(
            source: File,
            onEntry: (archive: Long, name: String, extension: String?) -> Unit,
        ) {
            val archive =
                try {
                    Archive.readNew()
                } catch (e: ArchiveException) {
                    throw BookOpenException(BookOpenError.CORRUPT, e)
                }
            try {
                Archive.readSupportFilterAll(archive)
                Archive.readSupportFormatAll(archive)
                Archive.readOpenFileName(
                    archive,
                    source.absolutePath.toByteArray(Charsets.UTF_8),
                    BLOCK_SIZE,
                )
                var entry = Archive.readNextHeader(archive)
                while (entry != 0L) {
                    val name = ArchiveEntry.pathnameUtf8(entry).orEmpty()
                    val isFile = ArchiveEntry.filetype(entry) == ArchiveEntry.AE_IFREG
                    val extension = name.substringAfterLast('.', "").lowercase()
                    val isPage =
                        isFile &&
                            extension in IMAGE_EXTENSIONS &&
                            !isHiddenPath(name) &&
                            !ArchiveEntry.isEncrypted(entry)
                    onEntry(archive, name, if (isPage) extension else null)
                    entry = Archive.readNextHeader(archive)
                }
            } catch (e: ArchiveException) {
                Timber.w(e, "Comic archive read failed: ${source.name}")
                throw BookOpenException(BookOpenError.CORRUPT, e)
            } finally {
                runCatching { Archive.readClose(archive) }
                runCatching { Archive.readFree(archive) }
            }
        }

        suspend fun extract(
            bookDir: File,
            source: File,
            deleteSource: Boolean = true,
        ): ComicPageSource =
            withContext(Dispatchers.IO) {
                val pagesDir = File(bookDir, PAGES_DIR)
                pagesDir.deleteRecursively()
                pagesDir.mkdirs()
                val extracted = mutableListOf<Pair<String, String>>()
                val archive =
                    try {
                        Archive.readNew()
                    } catch (e: ArchiveException) {
                        throw BookOpenException(BookOpenError.CORRUPT, e)
                    }
                try {
                    Archive.readSupportFilterAll(archive)
                    Archive.readSupportFormatAll(archive)
                    Archive.readOpenFileName(
                        archive,
                        source.absolutePath.toByteArray(Charsets.UTF_8),
                        BLOCK_SIZE,
                    )
                    var entry = Archive.readNextHeader(archive)
                    while (entry != 0L) {
                        ensureActive()
                        val name = ArchiveEntry.pathnameUtf8(entry).orEmpty()
                        val isFile = ArchiveEntry.filetype(entry) == ArchiveEntry.AE_IFREG
                        val extension = name.substringAfterLast('.', "").lowercase()
                        if (
                            isFile &&
                                extension in IMAGE_EXTENSIONS &&
                                !isHiddenPath(name) &&
                                !ArchiveEntry.isEncrypted(entry)
                        ) {
                            val fileName = "%05d.%s".format(extracted.size, extension)
                            val out = File(pagesDir, fileName)
                            ParcelFileDescriptor.open(
                                    out,
                                    ParcelFileDescriptor.MODE_WRITE_ONLY or
                                        ParcelFileDescriptor.MODE_CREATE or
                                        ParcelFileDescriptor.MODE_TRUNCATE,
                                )
                                .use { pfd -> Archive.readDataIntoFd(archive, pfd.fd) }
                            if (out.length() > 0) {
                                extracted += name to fileName
                            } else {
                                out.delete()
                            }
                        } else {
                            Archive.readDataSkip(archive)
                        }
                        entry = Archive.readNextHeader(archive)
                    }
                } catch (e: ArchiveException) {
                    Timber.w(e, "Comic archive read failed: ${source.name}")
                    throw BookOpenException(BookOpenError.CORRUPT, e)
                } finally {
                    runCatching { Archive.readClose(archive) }
                    runCatching { Archive.readFree(archive) }
                }
                if (extracted.isEmpty()) throw BookOpenException(BookOpenError.NO_PAGES)
                val ordered = extracted.sortedWith { a, b ->
                    NaturalOrder.compare(a.first, b.first)
                }
                File(bookDir, MANIFEST).writeText(ordered.joinToString("\n") { it.second })
                if (deleteSource) source.delete()
                ComicPageSource(ordered.map { File(pagesDir, it.second) })
            }

        private fun isHiddenPath(path: String): Boolean =
            path.split('/', '\\').any { segment ->
                segment.startsWith(".") || segment.equals("__MACOSX", ignoreCase = true)
            }
    }
}

class PdfPageSource
private constructor(
    private val descriptor: ParcelFileDescriptor,
    private val renderer: PdfRenderer,
    private val cacheDir: File,
    private val targetWidth: Int,
) : BookPageSource {
    private val rendererLock = Mutex()
    @Volatile private var closed = false
    private val pageTarget = RenderTarget()
    private val thumbnailTarget = RenderTarget()

    override val pageCount: Int = renderer.pageCount

    override suspend fun page(index: Int): File = render(index, targetWidth, pageTarget)

    override suspend fun thumbnail(index: Int): File =
        render(index, THUMBNAIL_WIDTH, thumbnailTarget)

    suspend fun pageText(index: Int): String = rendererLock.withLock {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            withContext(Dispatchers.IO) {
                checkOpen()
                renderer.openPage(index).use { page ->
                    page.textContents.joinToString(" ") { it.text.orEmpty() }
                }
            }
        } else {
            ""
        }
    }

    suspend fun hasText(): Boolean {
        for (index in 0 until minOf(pageCount, TEXT_PROBE_PAGES)) {
            if (pageText(index).isNotBlank()) return true
        }
        return false
    }

    private suspend fun render(index: Int, width: Int, target: RenderTarget): File {
        val out = File(cacheDir, "%05d_%d.$CACHE_EXTENSION".format(index, width))
        withContext(Dispatchers.IO) { out.takeIf { it.exists() && it.length() > 0 } }
            ?.let {
                return it
            }
        return target.lock.withLock {
            withContext(Dispatchers.IO) {
                if (out.exists() && out.length() > 0) return@withContext out
                val bitmap = rendererLock.withLock {
                    checkOpen()
                    renderer.openPage(index).use { page ->
                        val height =
                            (width.toFloat() * page.height / page.width.coerceAtLeast(1))
                                .toInt()
                                .coerceAtLeast(1)
                        target.obtain(width, height).also { bitmap ->
                            bitmap.eraseColor(Color.WHITE)
                            page.render(
                                bitmap,
                                null,
                                null,
                                PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY,
                            )
                        }
                    }
                }
                val partial = File(cacheDir, "${out.name}.part")
                FileOutputStream(partial).use {
                    bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSY, WEBP_QUALITY, it)
                }
                if (!partial.renameTo(out)) {
                    partial.delete()
                    throw IOException("Could not store rendered page $index")
                }
                out
            }
        }
    }

    private fun checkOpen() {
        if (closed) throw IOException("PDF renderer is closed")
    }

    override fun close() {
        CoroutineScope(Dispatchers.IO).launch {
            rendererLock.withLock {
                closed = true
                runCatching { renderer.close() }
                runCatching { descriptor.close() }
            }
        }
    }

    private class RenderTarget {
        val lock = Mutex()
        private var bitmap: Bitmap? = null

        fun obtain(width: Int, height: Int): Bitmap {
            val current = bitmap
            val needed = width.toLong() * height * BYTES_PER_PIXEL
            if (current != null && !current.isRecycled && current.allocationByteCount >= needed) {
                if (current.width != width || current.height != height) {
                    current.reconfigure(width, height, Bitmap.Config.ARGB_8888)
                }
                return current
            }
            current?.recycle()
            return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
                bitmap = it
            }
        }
    }

    companion object {
        private const val RENDER_DIR = "pdf"
        private const val THUMBNAIL_WIDTH = 240
        private const val TEXT_PROBE_PAGES = 5
        private const val CACHE_EXTENSION = "webp"
        private const val WEBP_QUALITY = 92
        private const val BYTES_PER_PIXEL = 4

        fun open(bookDir: File, source: File, targetWidth: Int): PdfPageSource {
            val descriptor =
                try {
                    ParcelFileDescriptor.open(source, ParcelFileDescriptor.MODE_READ_ONLY)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    throw BookOpenException(BookOpenError.CORRUPT, e)
                }
            val renderer =
                try {
                    PdfRenderer(descriptor)
                } catch (e: SecurityException) {
                    descriptor.close()
                    throw BookOpenException(BookOpenError.PASSWORD_PROTECTED, e)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    descriptor.close()
                    throw BookOpenException(BookOpenError.CORRUPT, e)
                }
            if (renderer.pageCount == 0) {
                renderer.close()
                descriptor.close()
                throw BookOpenException(BookOpenError.NO_PAGES)
            }
            val cacheDir = File(bookDir, RENDER_DIR).apply { mkdirs() }
            cacheDir
                .listFiles { file -> file.extension == "png" || file.extension == "part" }
                ?.forEach { it.delete() }
            return PdfPageSource(descriptor, renderer, cacheDir, targetWidth)
        }
    }
}

object NaturalOrder : Comparator<String> {
    override fun compare(a: String, b: String): Int {
        var i = 0
        var j = 0
        while (i < a.length && j < b.length) {
            val ca = a[i]
            val cb = b[j]
            if (ca.isDigit() && cb.isDigit()) {
                val startA = i
                val startB = j
                while (i < a.length && a[i].isDigit()) i++
                while (j < b.length && b[j].isDigit()) j++
                val numA = a.substring(startA, i).trimStart('0')
                val numB = b.substring(startB, j).trimStart('0')
                if (numA.length != numB.length) return numA.length - numB.length
                val cmp = numA.compareTo(numB)
                if (cmp != 0) return cmp
            } else {
                val cmp = ca.lowercaseChar().compareTo(cb.lowercaseChar())
                if (cmp != 0) return cmp
                i++
                j++
            }
        }
        return (a.length - i) - (b.length - j)
    }
}
