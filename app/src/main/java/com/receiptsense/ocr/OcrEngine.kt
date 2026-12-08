package com.receiptsense.ocr

import android.content.Context
import android.graphics.Rect
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * On-device text recognition. Nothing leaves the phone: this is ML Kit's bundled Latin
 * text model, which is the script the app can honestly claim to read.
 *
 * Recognised text is returned as *lines in reading order*, not as ML Kit's raw block dump.
 * A receipt usually prints the label on the left and the price on the right, and the model
 * splits those into separate lines; the rows are measured back into one line here, so
 * "TOTAL" and "752.45" arrive together and the parser can find the total.
 */
@Singleton
class OcrEngine @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    /** Reads one page into lines, top to bottom, left to right. */
    suspend fun recognizeLines(uri: Uri): List<String> = toLines(scan(uri))

    suspend fun recognize(uri: Uri): String = recognizeLines(uri).joinToString("\n")

    suspend fun recognizeOrEmpty(uri: Uri): String =
        runCatching { recognize(uri) }.getOrDefault("")

    suspend fun recognizeLinesOrEmpty(uri: Uri): List<String> =
        runCatching { recognizeLines(uri) }.getOrDefault(emptyList())

    private suspend fun scan(uri: Uri): Text = withContext(Dispatchers.IO) {
        val image = InputImage.fromFilePath(context, uri)
        suspendCancellableCoroutine { continuation ->
            recognizer.process(image)
                .addOnSuccessListener { result -> continuation.resume(result) }
                .addOnFailureListener { error -> continuation.resumeWithException(error) }
        }
    }

    private fun toLines(result: Text): List<String> {
        val rows = result.textBlocks.flatMap { block ->
            block.lines.mapNotNull { line ->
                val box = line.boundingBox ?: return@mapNotNull null
                val text = line.text.trim()
                if (text.isEmpty()) null else Row(box, text)
            }
        }
        if (rows.isEmpty()) {
            return result.text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        }

        val heights = rows.map { it.box.height() }.filter { it > 0 }.sorted()
        val typical = if (heights.isEmpty()) 0 else heights[heights.size / 2]
        val tolerance = (typical * 0.6f).toInt().coerceAtLeast(1)

        // Rows that share a vertical band are one line of the receipt.
        val bands = mutableListOf<MutableList<Row>>()
        rows.sortedWith(compareBy({ it.box.centerY() }, { it.box.left })).forEach { row ->
            val band = bands.lastOrNull()
            if (band != null && abs(band.last().box.centerY() - row.box.centerY()) <= tolerance) {
                band += row
            } else {
                bands += mutableListOf(row)
            }
        }

        // A wide gap between two cells of one row is a column break, kept as two spaces so the
        // parser never fuses a quantity or code with the price beside it ("5  500" is not 5,500).
        return bands
            .map { band ->
                val cells = band.sortedBy { it.box.left }
                buildString {
                    cells.forEachIndexed { index, cell ->
                        if (index > 0) {
                            val gap = cell.box.left - cells[index - 1].box.right
                            append(if (gap > typical * 0.7f) "  " else " ")
                        }
                        append(cell.text)
                    }
                }.trim()
            }
            .filter { it.isNotEmpty() }
    }

    private data class Row(val box: Rect, val text: String)
}
