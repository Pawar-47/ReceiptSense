package com.receiptsense.scanner

import com.receiptsense.ocr.ReceiptParser
import org.junit.Assert.assertEquals
import org.junit.Test

class ScanSessionTest {

    @Test
    fun `multi item receipt title describes purchase rather than first product`() {
        val session = ScanSession()
        session.start(
            files = emptyList(),
            ocrText = "",
            parsed = ReceiptParser.Suggestion(
                merchant = "Electronics Shop",
                product = "Smart Watch",
                items = listOf(
                    ReceiptParser.Item(name = "Smart Watch", totalMinor = 25000L),
                    ReceiptParser.Item(name = "Leather Wallet", totalMinor = 8000L),
                    ReceiptParser.Item(name = "Running Shoes", totalMinor = 12000L),
                ),
            ),
        )

        assertEquals("Purchase at Electronics Shop", session.draft.value.title)
        assertEquals(
            listOf("Smart Watch", "Leather Wallet", "Running Shoes"),
            session.draft.value.items.map { it.name },
        )
    }
}
