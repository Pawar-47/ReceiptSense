package com.receiptsense.ui.navigation

/** Every destination in the app. Arguments are appended by the helpers at the bottom. */
object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val PURCHASES = "purchases"
    const val DEADLINES = "deadlines"
    const val CLAIMS = "claims"
    const val SEARCH = "search"

    const val ADD_PURCHASE_BASE = "add-purchase"
    const val ADD_PURCHASE = "add-purchase?purchaseId={purchaseId}"
    const val EDIT_PURCHASE = "edit-purchase/{purchaseId}"
    const val PURCHASE_DETAILS = "purchase/{purchaseId}"
    const val OCR_REVIEW = "ocr-review"
    const val CLAIM_DETAILS = "claim/{claimId}"
    const val WARRANTY_DETAILS = "warranty/{warrantyId}"
    const val SETTINGS = "settings"
    const val BACKUP = "backup"
    const val PRO = "pro"

    const val ARG_PURCHASE_ID = "purchaseId"
    const val ARG_CLAIM_ID = "claimId"
    const val ARG_WARRANTY_ID = "warrantyId"

    val topLevel = setOf(HOME, PURCHASES, DEADLINES, CLAIMS, SEARCH)

    fun addPurchase(purchaseId: Long = 0L) =
        if (purchaseId > 0L) "add-purchase?purchaseId=$purchaseId" else ADD_PURCHASE_BASE
    fun editPurchase(id: Long) = "edit-purchase/$id"
    fun purchase(id: Long) = "purchase/$id"
    fun claim(id: Long) = "claim/$id"
    fun warranty(id: Long) = "warranty/$id"
}
