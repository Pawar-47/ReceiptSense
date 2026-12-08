package com.receiptsense.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.receiptsense.data.db.ReceiptSenseDatabase
import com.receiptsense.data.db.dao.CategoryDao
import com.receiptsense.data.db.dao.DeadlineDao
import com.receiptsense.data.db.dao.ProtectionDao
import com.receiptsense.data.db.dao.PurchaseDao
import com.receiptsense.data.db.entity.ActivityEventEntity
import com.receiptsense.data.db.entity.AttachmentEntity
import com.receiptsense.data.db.entity.CategoryEntity
import com.receiptsense.data.db.entity.ClaimEntity
import com.receiptsense.data.db.entity.DeadlineEntity
import com.receiptsense.data.db.entity.PurchaseEntity
import com.receiptsense.data.db.entity.PurchaseItemEntity
import com.receiptsense.data.db.entity.ReceiptDocumentEntity
import com.receiptsense.data.db.entity.RepairRecordEntity
import com.receiptsense.data.db.entity.WarrantyEntity
import com.receiptsense.data.repository.SettingsRepository
import com.receiptsense.domain.reminder.ReminderEngine
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.time.Clock
import java.time.Instant
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class BackupSettings(
    val userName: String = "",
    val defaultCurrency: String = "USD",
    val defaultReturnDays: Int = 30,
    val defaultWarrantyMonths: Int = 12,
    val reminderOffsets: List<Int> = listOf(7, 3, 1, 0),
    val reminderHour: Int = 9,
    val reminderMinute: Int = 0,
    val themeMode: String = "SYSTEM",
    val highContrast: Boolean = false,
    val comfortableSpacing: Boolean = false,
    val notificationsEnabled: Boolean = true,
)

/**
 * The portable backup document. Intentional omissions: reminder rows (rebuilt after
 * restore so no stale alarm survives) and the Pro entitlement (it belongs to the Play
 * account, not the file).
 */
@Serializable
data class BackupArchive(
    val format: String = BackupManager.FORMAT,
    val version: Int = BackupManager.VERSION,
    val createdAt: String = "",
    val settings: BackupSettings = BackupSettings(),
    val purchases: List<PurchaseEntity> = emptyList(),
    val items: List<PurchaseItemEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val documents: List<ReceiptDocumentEntity> = emptyList(),
    val attachments: List<AttachmentEntity> = emptyList(),
    val deadlines: List<DeadlineEntity> = emptyList(),
    val warranties: List<WarrantyEntity> = emptyList(),
    val claims: List<ClaimEntity> = emptyList(),
    val repairs: List<RepairRecordEntity> = emptyList(),
    val activity: List<ActivityEventEntity> = emptyList(),
)

sealed interface BackupResult {
    data class Success(val purchases: Int, val files: Int) : BackupResult
    data class Failure(val message: String) : BackupResult
}

@Singleton
class BackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: ReceiptSenseDatabase,
    private val purchaseDao: PurchaseDao,
    private val deadlineDao: DeadlineDao,
    private val protectionDao: ProtectionDao,
    private val categoryDao: CategoryDao,
    private val settingsRepository: SettingsRepository,
    private val reminderEngine: ReminderEngine,
    private val clock: Clock,
) {

    companion object {
        const val FORMAT = "receiptsense-backup"
        const val VERSION = 1
        private const val MANIFEST = "backup.json"
        private const val FILES_PREFIX = "files/"
        private const val MAX_ENTRY_BYTES = 512L * 1024 * 1024

        /** The manifest is metadata, not pictures: a huge one is damaged or hostile. */
        private const val MAX_MANIFEST_BYTES = 8L * 1024 * 1024
    }

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    suspend fun export(uri: Uri): BackupResult = withContext(Dispatchers.IO) {
        try {
            val settings = settingsRepository.current()
            val archive = BackupArchive(
                createdAt = Instant.now(clock).toString(),
                settings = BackupSettings(
                    userName = settings.userName,
                    defaultCurrency = settings.defaultCurrency,
                    defaultReturnDays = settings.defaultReturnDays,
                    defaultWarrantyMonths = settings.defaultWarrantyMonths,
                    reminderOffsets = settings.reminderOffsets,
                    reminderHour = settings.reminderHour,
                    reminderMinute = settings.reminderMinute,
                    themeMode = settings.themeMode.name,
                    highContrast = settings.highContrast,
                    comfortableSpacing = settings.comfortableSpacing,
                    notificationsEnabled = settings.notificationsEnabled,
                ),
                purchases = purchaseDao.getAll(),
                items = purchaseDao.getAllItems(),
                categories = categoryDao.getAll(),
                documents = purchaseDao.getAllDocuments(),
                attachments = purchaseDao.getAllAttachments(),
                deadlines = deadlineDao.getAll(),
                warranties = protectionDao.getAllWarranties(),
                claims = protectionDao.getAllClaims(),
                repairs = protectionDao.getAllRepairs(),
                activity = protectionDao.getAllActivity(),
            )

            val stream = context.contentResolver.openOutputStream(uri)
                ?: return@withContext BackupResult.Failure("That location could not be written to.")
            var files = 0
            ZipOutputStream(BufferedOutputStream(stream)).use { zip ->
                zip.putNextEntry(ZipEntry(MANIFEST))
                zip.write(json.encodeToString(BackupArchive.serializer(), archive).toByteArray())
                zip.closeEntry()

                val storagePaths = (archive.documents.map { it.storagePath } +
                    archive.attachments.map { it.storagePath }).distinct()
                storagePaths.forEach { relative ->
                    val file = File(context.filesDir, relative)
                    if (file.exists() && file.isFile) {
                        zip.putNextEntry(ZipEntry(FILES_PREFIX + relative))
                        file.inputStream().use { it.copyTo(zip) }
                        zip.closeEntry()
                        files += 1
                    }
                }
            }
            settingsRepository.markBackup(Instant.now(clock).toEpochMilli())
            BackupResult.Success(archive.purchases.size, files)
        } catch (error: Exception) {
            BackupResult.Failure(error.message ?: "The backup could not be written.")
        }
    }

    suspend fun restore(uri: Uri): BackupResult = withContext(Dispatchers.IO) {
        val stagingDir = File(context.cacheDir, "restore-staging-${System.currentTimeMillis()}")
        try {
            stagingDir.mkdirs()
            val stagingRoot = stagingDir.canonicalFile
            var archiveJson: String? = null
            var stagedFiles = 0

            context.contentResolver.openInputStream(uri)?.use { input ->
                ZipInputStream(BufferedInputStream(input)).use { zip ->
                    var entry: ZipEntry? = zip.nextEntry
                    var total = 0L
                    var manifestBytes = 0L
                    val buffer = ByteArray(16 * 1024)
                    while (entry != null) {
                        val name = entry.name
                        if (!entry.isDirectory) {
                            if (name == MANIFEST) {
                                val out = java.io.ByteArrayOutputStream()
                                var read: Int
                                while (zip.read(buffer).also { read = it } != -1) {
                                    total += read
                                    manifestBytes += read
                                    if (total > MAX_ENTRY_BYTES || manifestBytes > MAX_MANIFEST_BYTES) {
                                        return@withContext BackupResult.Failure(
                                            "That backup is larger than this app can safely restore.",
                                        )
                                    }
                                    out.write(buffer, 0, read)
                                }
                                archiveJson = out.toString(Charsets.UTF_8.name())
                            } else if (name.startsWith(FILES_PREFIX)) {
                                val relative = name.removePrefix(FILES_PREFIX)
                                val staged = File(stagingRoot, relative).canonicalFile
                                if (staged.path.startsWith(stagingRoot.path + File.separator)) {
                                    staged.parentFile?.mkdirs()
                                    staged.outputStream().use { out ->
                                        var read: Int
                                        while (zip.read(buffer).also { read = it } != -1) {
                                            total += read
                                            if (total > MAX_ENTRY_BYTES) {
                                                return@withContext BackupResult.Failure(
                                                    "That backup is larger than this app can safely restore.",
                                                )
                                            }
                                            out.write(buffer, 0, read)
                                        }
                                    }
                                    stagedFiles += 1
                                }
                            }
                        }
                        zip.closeEntry()
                        entry = zip.nextEntry
                    }
                }
            } ?: return@withContext BackupResult.Failure("That file could not be opened.")

            val payload = archiveJson
                ?: return@withContext BackupResult.Failure(
                    "This is not a ReceiptSense backup: the manifest is missing.",
                )

            val archive = try {
                json.decodeFromString(BackupArchive.serializer(), payload)
            } catch (error: Exception) {
                return@withContext BackupResult.Failure(
                    "The backup file is damaged and could not be read.",
                )
            }

            if (archive.format != FORMAT) {
                return@withContext BackupResult.Failure("This file was not created by ReceiptSense.")
            }
            if (archive.version > VERSION) {
                return@withContext BackupResult.Failure(
                    "This backup comes from a newer version of ReceiptSense. Update the app first.",
                )
            }

            // Files first, so no restored record ever points at a missing document.
            val root = context.filesDir.canonicalFile
            var files = 0
            val restoredPaths = HashSet<String>()
            if (stagedFiles > 0) {
                stagingRoot.walkTopDown().filter { it.isFile }.forEach { staged ->
                    val relative = staged.relativeTo(stagingRoot).path
                    val target = File(root, relative).canonicalFile
                    if (target.path.startsWith(root.path + File.separator)) {
                        target.parentFile?.mkdirs()
                        staged.inputStream().use { src ->
                            target.outputStream().use { dst -> src.copyTo(dst) }
                        }
                        files += 1
                        restoredPaths += relative
                    }
                }
            }

            database.withTransaction {
                categoryDao.insertAll(archive.categories.filterNot { it.isDefault })
                purchaseDao.upsertAll(archive.purchases)
                purchaseDao.upsertAllItems(archive.items)
                // A record only comes back with its file, so no purchase points at a page
                // that is not on the device.
                purchaseDao.upsertAllDocuments(
                    archive.documents.filter { filePresent(it.storagePath, restoredPaths, root) },
                )
                purchaseDao.upsertAllAttachments(
                    archive.attachments.filter { filePresent(it.storagePath, restoredPaths, root) },
                )
                deadlineDao.upsertAll(archive.deadlines)
                protectionDao.upsertAllWarranties(archive.warranties)
                protectionDao.upsertAllClaims(archive.claims)
                protectionDao.upsertAllRepairs(archive.repairs)
                protectionDao.upsertAllActivity(archive.activity)
            }

            val settings = archive.settings
            val restoredTheme = com.receiptsense.domain.model.ThemeMode.entries
                .firstOrNull { it.name == settings.themeMode }
            settingsRepository.update {
                it.copy(
                    userName = settings.userName,
                    defaultCurrency = settings.defaultCurrency,
                    defaultReturnDays = settings.defaultReturnDays,
                    defaultWarrantyMonths = settings.defaultWarrantyMonths,
                    reminderOffsets = settings.reminderOffsets,
                    reminderHour = settings.reminderHour,
                    reminderMinute = settings.reminderMinute,
                    themeMode = restoredTheme ?: it.themeMode,
                    highContrast = settings.highContrast,
                    comfortableSpacing = settings.comfortableSpacing,
                    notificationsEnabled = settings.notificationsEnabled,
                )
            }

            // Alarms are device state, never file state: rebuild them from the restored rows.
            reminderEngine.syncAll()

            BackupResult.Success(archive.purchases.size, files)
        } catch (error: Exception) {
            BackupResult.Failure(error.message ?: "The backup could not be restored.")
        } finally {
            stagingDir.deleteRecursively()
        }
    }

    /** True when a record's file came back with the backup, or is already on the device. */
    private fun filePresent(storagePath: String, restored: Set<String>, root: File): Boolean =
        storagePath.isNotBlank() && (storagePath in restored || File(root, storagePath).isFile)
}
