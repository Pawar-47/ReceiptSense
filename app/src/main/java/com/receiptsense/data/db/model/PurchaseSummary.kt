package com.receiptsense.data.db.model

import androidx.room.Embedded
import com.receiptsense.data.db.entity.PurchaseEntity
import java.time.LocalDate

/**
 * One row of the purchases list: the purchase plus the two dates people actually scan for
 * (the next return window and the latest warranty end), whether a claim is open, and the
 * products on the receipt so a four-product purchase never reads as one product.
 */
data class PurchaseSummary(
    @Embedded val purchase: PurchaseEntity,
    val nextReturnDue: LocalDate? = null,
    val warrantyEnd: LocalDate? = null,
    val openClaims: Int = 0,
    val itemCount: Int = 0,
    /** "PlayStation 5, Xbox, …", as printed on the receipt. Null when it carried none. */
    val itemNames: String? = null,
)
