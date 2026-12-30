package com.makd.afinity.data.repository.admin

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import com.makd.afinity.data.models.audiobookshelf.AbsUploadFile
import okhttp3.MediaType
import okhttp3.RequestBody
import okio.Buffer
import okio.BufferedSink
import okio.ForwardingSink
import okio.Sink
import okio.buffer
import timber.log.Timber

private const val PROGRESS_STEP_BYTES = 256 * 1024L
private val DOCUMENT_COLUMNS =
    arrayOf(
        Document.COLUMN_DOCUMENT_ID,
        Document.COLUMN_DISPLAY_NAME,
        Document.COLUMN_MIME_TYPE,
        Document.COLUMN_SIZE,
    )

private class PickedDocument(
    val id: String,
    val name: String,
    val isFolder: Boolean,
    val size: Long?,
)

internal fun ContentResolver.describeFiles(sources: List<Uri>): List<AbsUploadFile> =
    sources.mapNotNull { source ->
        describe(source)?.let { file ->
            AbsUploadFile(
                address = source.toString(),
                name = file.name,
                relativePath = file.name,
                sizeBytes = file.size,
            )
        }
    }

internal fun ContentResolver.describeFolder(tree: Uri): List<AbsUploadFile> {
    val rootId = DocumentsContract.getTreeDocumentId(tree)
    val rootAddress = DocumentsContract.buildDocumentUriUsingTree(tree, rootId)
    val rootName = describe(rootAddress)?.name ?: rootId.substringAfterLast('/')
    val files = mutableListOf<AbsUploadFile>()
    val folders = ArrayDeque(listOf(rootId to rootName))
    while (folders.isNotEmpty()) {
        val (folderId, path) = folders.removeFirst()
        readFolder(tree, folderId).forEach { document ->
            val documentPath = "$path/${document.name}"
            if (document.isFolder) {
                folders.add(document.id to documentPath)
            } else {
                files +=
                    AbsUploadFile(
                        address =
                            DocumentsContract.buildDocumentUriUsingTree(tree, document.id)
                                .toString(),
                        name = document.name,
                        relativePath = documentPath,
                        sizeBytes = document.size,
                    )
            }
        }
    }
    return files
}

private fun ContentResolver.readFolder(tree: Uri, folderId: String): List<PickedDocument> =
    try {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, folderId)
        query(children, DOCUMENT_COLUMNS, null, null, null)
            ?.use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        val name = cursor.getString(1) ?: continue
                        add(
                            PickedDocument(
                                id = cursor.getString(0),
                                name = name,
                                isFolder = cursor.getString(2) == Document.MIME_TYPE_DIR,
                                size = if (cursor.isNull(3)) null else cursor.getLong(3),
                            ),
                        )
                    }
                }
            }
            .orEmpty()
            .sortedBy { it.name.lowercase() }
    } catch (e: SecurityException) {
        Timber.w(e, "Cannot read the picked folder")
        emptyList()
    }

internal class CountedBody(
    private val content: RequestBody,
    private val onProgress: (sentBytes: Long) -> Unit,
) : RequestBody() {

    override fun contentType(): MediaType? = content.contentType()

    override fun contentLength(): Long = content.contentLength()

    override fun writeTo(sink: BufferedSink) {
        val counted = CountedSink(sink, onProgress).buffer()
        content.writeTo(counted)
        counted.flush()
    }
}

private class CountedSink(target: Sink, private val onProgress: (sentBytes: Long) -> Unit) :
    ForwardingSink(target) {

    private var sent = 0L
    private var reported = 0L

    init {
        onProgress(0L)
    }

    override fun write(source: Buffer, byteCount: Long) {
        super.write(source, byteCount)
        sent += byteCount
        if (sent - reported >= PROGRESS_STEP_BYTES) {
            reported = sent
            onProgress(sent)
        }
    }
}
