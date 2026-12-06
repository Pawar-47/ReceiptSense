package com.receiptsense.scanner

import android.app.Activity
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.receiptsense.core.util.findActivity

/**
 * Lazily-bound launcher for ML Kit's document scanner. If Google Play services cannot start
 * the scanner, [onUnavailable] lets the caller fall back to importing from the gallery.
 */
@Composable
fun rememberDocumentScanner(
    onPages: (List<Uri>) -> Unit,
    onUnavailable: (String) -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    val resultLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK || result.data == null) {
            return@rememberLauncherForActivityResult
        }
        val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(result.data)
        val pages = scanResult?.pages?.mapNotNull { it.imageUri } ?: emptyList()
        if (pages.isEmpty()) {
            onUnavailable("The scan came back empty. Try again or import from the gallery.")
        } else {
            onPages(pages)
        }
    }

    return remember(activity) {
        {
            val host = activity
            if (host == null) {
                onUnavailable("The document scanner needs a visible screen.")
            } else {
                val options = GmsDocumentScannerOptions.Builder()
                    .setGalleryImportAllowed(true)
                    .setPageLimit(10)
                    .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
                    .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
                    .build()
                GmsDocumentScanning.getClient(options)
                    .getStartScanIntent(host)
                    .addOnSuccessListener { intentSender ->
                        resultLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
                    }
                    .addOnFailureListener {
                        onUnavailable(
                            "The document scanner could not start. Import from the gallery instead.",
                        )
                    }
            }
        }
    }
}
