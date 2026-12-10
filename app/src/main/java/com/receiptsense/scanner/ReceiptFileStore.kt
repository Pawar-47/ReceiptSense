package com.receiptsense.scanner

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import com.receiptsense.data.db.entity.ReceiptDocumentEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.MessageDigest
import java.time.Clock
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A file copied into the app's private storage, ready to be referenced by a record. */
data class StoredFile(
    val relativePath: String,
    val mimeType: String,
    val byteSize: Long,
    val sha256: String,
)

/**
 * Owns the on-device document store. Files live under the app's private files directory so
 * nothing is readable by other apps, and the original capture is always copied, never
 * re-encoded.
 */
@Singleton
class ReceiptFileStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val clock: Clock,
) {

    companion object {
        private const val DIRECTORY = "receipts"
    }

    suspend fun save(uri: Uri, pageIndex: Int): StoredFile? = withContext(Dispatchers.IO) {
        runCatching {
            val mime = context.contentResolver.getType(uri) ?: guessMime(uri)
            val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
                ?: uri.lastPathSegment?.substringAfterLast('.', "")?.takeIf { it.isNotBlank() }
                ?: "jpg"
            val directory = File(context.filesDir, DIRECTORY).apply { mkdirs() }
            val name = "receipt-${UUID.randomUUID()}-$pageIndex.$extension"
            val target = File(directory, name)
            try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                } ?: return@runCatching null
            } catch (error: Exception) {
                // A half-written copy is not a receipt: remove it, so no record can point at it.
                target.delete()
                throw error
            }

            StoredFile(
                relativePath = "$DIRECTORY/$name",
                mimeType = mime,
                byteSize = target.length(),
                sha256 = sha256(target),
            )
        }.getOrNull()
    }

    fun toEntity(purchaseId: Long, pageIndex: Int, file: StoredFile): ReceiptDocumentEntity =
        ReceiptDocumentEntity(
            purchaseId = purchaseId,
            storagePath = file.relativePath,
            mimeType = file.mimeType,
            pageIndex = pageIndex,
            byteSize = file.byteSize,
            sha256 = file.sha256,
            isOriginal = true,
            createdAt = Instant.now(clock),
        )

    /** Resolve only files owned by the receipt store; reject traversal and absolute paths. */
    fun fileFor(relativePath: String): File {
        require(relativePath.isNotBlank()) { "Receipt path is empty." }
        val root = File(context.filesDir, DIRECTORY).canonicalFile
        val candidate = File(context.filesDir, relativePath).canonicalFile
        require(candidate.path.startsWith(root.path + File.separator)) {
            "Receipt path is outside private receipt storage."
        }
        return candidate
    }

    /** Removes a stored file once its record has gone, without allowing path traversal. */
    suspend fun delete(relativePath: String) = withContext(Dispatchers.IO) {
        if (relativePath.isNotBlank()) runCatching { fileFor(relativePath).delete() }
        Unit
    }

    private fun guessMime(uri: Uri): String {
        val extension = uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension ?: "")
            ?: "image/jpeg"
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(8 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
