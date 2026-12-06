package com.receiptsense.data.export

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.receiptsense.core.util.Dates
import com.receiptsense.core.util.Money
import com.receiptsense.data.db.dao.DeadlineDao
import com.receiptsense.data.db.dao.ProtectionDao
import com.receiptsense.data.db.dao.PurchaseDao
import com.receiptsense.data.db.entity.ClaimEntity
import com.receiptsense.data.db.entity.DeadlineEntity
import com.receiptsense.data.db.entity.PurchaseEntity
import com.receiptsense.data.db.entity.RepairRecordEntity
import com.receiptsense.data.db.entity.WarrantyEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.OutputStream
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

sealed interface ExportResult {
    data class Success(val message: String) : ExportResult
    data class Failure(val message: String) : ExportResult
}

/**
 * Writer for the two things people actually need to hand to someone else: a spreadsheet of
 * everything, and a single document that argues a claim.
 */
@Singleton
class ExportManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val purchaseDao: PurchaseDao,
    private val deadlineDao: DeadlineDao,
    private val protectionDao: ProtectionDao,
    private val clock: Clock,
) {

    suspend fun exportCsv(uri: Uri): ExportResult = withContext(Dispatchers.IO) {
        runCatching {
            val purchases = purchaseDao.getAll()
            val deadlines = deadlineDao.getAll().groupBy { it.purchaseId }
            val warranties = protectionDao.getAllWarranties().groupBy { it.purchaseId }
            val claims = protectionDao.getAllClaims().groupBy { it.purchaseId }

            val header = listOf(
                "Purchase ID", "Product", "Store", "Purchase date", "Amount", "Currency",
                "Serial number", "Order number", "Archived",
                "Next deadline", "Deadline type", "Warranty ends", "Open claims", "Notes",
            )
            val builder = StringBuilder()
            builder.append(header.joinToString(",") { escape(it) }).append('\n')
            purchases.forEach { purchase ->
                val purchaseDeadlines = deadlines[purchase.id].orEmpty()
                    .filter { it.status == com.receiptsense.domain.model.DeadlineStatus.ACTIVE }
                    .sortedBy { it.dueDate }
                val warrantyEnd = warranties[purchase.id].orEmpty()
                    .mapNotNull { it.endDate }
                    .maxOrNull()
                val openClaims = claims[purchase.id].orEmpty().count { !it.status.isClosed }
                val row = listOf(
                    purchase.id.toString(),
                    purchase.title,
                    purchase.merchantName,
                    Dates.format(purchase.purchaseDate),
                    Money.format(purchase.totalAmountMinor, purchase.currencyCode, java.util.Locale.US),
                    purchase.currencyCode,
                    purchase.serialNumber,
                    purchase.orderNumber,
                    if (purchase.isArchived) "yes" else "no",
                    purchaseDeadlines.firstOrNull()?.let { Dates.format(it.dueDate) }.orEmpty(),
                    purchaseDeadlines.firstOrNull()?.type?.label.orEmpty(),
                    warrantyEnd?.let { Dates.format(it) }.orEmpty(),
                    openClaims.toString(),
                    purchase.notes.replace("\n", " "),
                )
                builder.append(row.joinToString(",") { escape(it) }).append('\n')
            }

            val stream = context.contentResolver.openOutputStream(uri)
                ?: return@runCatching ExportResult.Failure("That location could not be written to.")
            stream.use { it.write(builder.toString().toByteArray()) }
            ExportResult.Success("Exported ${purchases.size} purchases as CSV.")
        }.getOrElse { error ->
            ExportResult.Failure(error.message ?: "The CSV could not be written.")
        }
    }

    suspend fun exportClaimReport(uri: Uri, purchaseId: Long): ExportResult = withContext(Dispatchers.IO) {
        runCatching {
            val purchase = purchaseDao.getById(purchaseId)
                ?: return@runCatching ExportResult.Failure("That purchase no longer exists.")
            val deadlines = deadlineDao.getForPurchase(purchaseId)
            val warranties = protectionDao.getWarranties(purchaseId)
            val claims = protectionDao.observeClaimsForPurchase(purchaseId).first()
            val repairs = protectionDao.observeRepairsForPurchase(purchaseId).first()
            val activity = protectionDao.observeActivity(purchaseId).first()

            val stream = context.contentResolver.openOutputStream(uri)
                ?: return@runCatching ExportResult.Failure("That location could not be written to.")
            stream.use { output ->
                renderPdf(output, purchase, deadlines, warranties, claims, repairs, activity)
            }
            ExportResult.Success("Claim report written for ${purchase.title}.")
        }.getOrElse { error ->
            ExportResult.Failure(error.message ?: "The report could not be written.")
        }
    }

    private fun renderPdf(
        output: OutputStream,
        purchase: PurchaseEntity,
        deadlines: List<DeadlineEntity>,
        warranties: List<WarrantyEntity>,
        claims: List<ClaimEntity>,
        repairs: List<RepairRecordEntity>,
        activity: List<com.receiptsense.data.db.entity.ActivityEventEntity>,
    ) {
        val document = PdfDocument()
        val titlePaint = Paint().apply {
            isAntiAlias = true
            textSize = 20f
            color = Color.BLACK
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val headingPaint = Paint().apply {
            isAntiAlias = true
            textSize = 13f
            color = Color.BLACK
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint().apply {
            isAntiAlias = true
            textSize = 11f
            color = Color.DKGRAY
        }

        var pageNumber = 1
        var page = document.startPage(
            PdfDocument.PageInfo.Builder(595, 842, pageNumber).create(),
        )
        var canvas = page.canvas
        var y = 64f

        fun newPage() {
            document.finishPage(page)
            pageNumber += 1
            page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber).create())
            canvas = page.canvas
            y = 64f
        }

        fun write(text: String, paint: Paint, leading: Float = 17f) {
            if (y > 792f) newPage()
            canvas.drawText(text, 48f, y, paint)
            y += leading
        }

        fun paragraph(text: String, paint: Paint) {
            val words = text.split(" ")
            var current = StringBuilder()
            words.forEach { word ->
                val candidate = if (current.isEmpty()) word else "$current $word"
                if (paint.measureText(candidate) > 500f && current.isNotEmpty()) {
                    write(current.toString(), paint)
                    current = StringBuilder(word)
                } else {
                    current = StringBuilder(candidate)
                }
            }
            if (current.isNotEmpty()) write(current.toString(), paint)
        }

        write("ReceiptSense claim report", titlePaint, leading = 30f)
        write("Generated ${Dates.format(Dates.toLocalDate(Instant.now(clock)))}", bodyPaint, leading = 26f)

        write("Purchase", headingPaint)
        write(purchase.title, bodyPaint)
        write("Store: ${purchase.merchantName.ifBlank { "Not recorded" }}", bodyPaint)
        write("Purchased: ${Dates.format(purchase.purchaseDate)}", bodyPaint)
        write(
            "Amount: ${Money.format(purchase.totalAmountMinor, purchase.currencyCode, java.util.Locale.US)}",
            bodyPaint,
        )
        if (purchase.serialNumber.isNotBlank()) write("Serial number: ${purchase.serialNumber}", bodyPaint)
        if (purchase.orderNumber.isNotBlank()) write("Order number: ${purchase.orderNumber}", bodyPaint)
        if (purchase.notes.isNotBlank()) {
            write("Notes", headingPaint)
            paragraph(purchase.notes, bodyPaint)
        }
        y += 8f

        if (warranties.isNotEmpty()) {
            write("Warranty coverage", headingPaint)
            warranties.forEach { warranty ->
                write(
                    "${warranty.type.label} — ${warranty.provider.ifBlank { "No provider" }} · " +
                        "${Dates.format(warranty.startDate)} to " +
                        (warranty.endDate?.let { Dates.format(it) } ?: "no end date"),
                    bodyPaint,
                )
                val coverage = buildList {
                    if (warranty.partsCovered) add("parts")
                    if (warranty.labourCovered) add("labour")
                }.joinToString(" and ").ifBlank { "no cover recorded" }
                write("Covered: $coverage", bodyPaint)
            }
            y += 8f
        }

        if (deadlines.isNotEmpty()) {
            write("Deadlines", headingPaint)
            deadlines.forEach { deadline ->
                write(
                    "${deadline.type.label} · ${Dates.format(deadline.dueDate)} · ${deadline.status.name.lowercase()}",
                    bodyPaint,
                )
            }
            y += 8f
        }

        if (claims.isNotEmpty()) {
            write("Claims", headingPaint)
            claims.forEach { claim ->
                write("${claim.type.label} · ${claim.status.label} · opened ${Dates.format(claim.openedDate)}", bodyPaint)
                if (claim.referenceNumber.isNotBlank()) write("Reference: ${claim.referenceNumber}", bodyPaint)
                if (claim.problem.isNotBlank()) paragraph(claim.problem, bodyPaint)
                if (claim.resolution.isNotBlank()) paragraph("Resolution: ${claim.resolution}", bodyPaint)
                y += 6f
            }
        }

        if (repairs.isNotEmpty()) {
            write("Repairs", headingPaint)
            repairs.forEach { repair ->
                write(
                    "${Dates.format(repair.serviceDate)} · ${repair.description} · " +
                        "${repair.provider.ifBlank { "No provider" }} · " +
                        Money.format(repair.costMinor, repair.currencyCode, java.util.Locale.US),
                    bodyPaint,
                )
            }
            y += 8f
        }

        if (activity.isNotEmpty()) {
            write("Timeline", headingPaint)
            activity.take(40).forEach { event ->
                write(
                    "${Dates.format(Dates.toLocalDate(event.occurredAt))} · ${event.title}" +
                        if (event.detail.isNotBlank()) " — ${event.detail}" else "",
                    bodyPaint,
                )
            }
        }

        write("", bodyPaint, leading = 10f)
        write(
            "Every record in this report was created and stored on the owner's device by ReceiptSense.",
            bodyPaint,
        )

        // The document is a native resource: it is closed even when writing the page fails,
        // so a failed export never holds a file handle until the process dies.
        try {
            document.finishPage(page)
            document.writeTo(output)
        } finally {
            document.close()
        }
    }

    private fun escape(value: String): String {
        val needsQuoting = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        val escaped = value.replace("\"", "\"\"")
        return if (needsQuoting) "\"$escaped\"" else escaped
    }
}
