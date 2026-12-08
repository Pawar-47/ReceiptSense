package com.receiptsense.domain.model

/** The kind of deadline a purchase carries. */
enum class DeadlineType {
    RETURN,
    EXCHANGE,
    WARRANTY,
    EXTENDED_WARRANTY,
    REPAIR,
    REPLACEMENT,
    SUBSCRIPTION_RENEWAL,
    MAINTENANCE,
    CUSTOM,
    ;

    val label: String
        get() = when (this) {
            RETURN -> "Return"
            EXCHANGE -> "Exchange"
            WARRANTY -> "Warranty"
            EXTENDED_WARRANTY -> "Extended warranty"
            REPAIR -> "Repair"
            REPLACEMENT -> "Replacement"
            SUBSCRIPTION_RENEWAL -> "Subscription renewal"
            MAINTENANCE -> "Maintenance"
            CUSTOM -> "Custom"
        }
}

/** Lifecycle of a deadline. Overdue and soon are computed from the due date, never stored. */
enum class DeadlineStatus {
    ACTIVE,
    HANDLED,
    CANCELLED,
}

enum class ReminderState {
    SCHEDULED,
    FIRED,
    SNOOZED,
    CANCELLED,
}

enum class WarrantyType {
    MANUFACTURER,
    SELLER,
    EXTENDED,
    ;

    val label: String
        get() = when (this) {
            MANUFACTURER -> "Manufacturer"
            SELLER -> "Seller"
            EXTENDED -> "Extended"
        }
}

enum class ClaimType {
    REPAIR,
    REPLACEMENT,
    REFUND,
    OTHER,
    ;

    val label: String
        get() = when (this) {
            REPAIR -> "Repair"
            REPLACEMENT -> "Replacement"
            REFUND -> "Refund"
            OTHER -> "Other"
        }
}

enum class ClaimStatus {
    OPEN,
    AWAITING_RESPONSE,
    IN_PROGRESS,
    RESOLVED,
    REJECTED,
    ;

    val label: String
        get() = when (this) {
            OPEN -> "Open"
            AWAITING_RESPONSE -> "Awaiting response"
            IN_PROGRESS -> "In progress"
            RESOLVED -> "Resolved"
            REJECTED -> "Rejected"
        }

    val isClosed: Boolean
        get() = this == RESOLVED || this == REJECTED
}

enum class RepairStatus {
    PLANNED,
    IN_PROGRESS,
    COMPLETED,
    FAILED,
    ;

    val label: String
        get() = when (this) {
            PLANNED -> "Planned"
            IN_PROGRESS -> "In progress"
            COMPLETED -> "Completed"
            FAILED -> "Failed"
        }
}

enum class AttachmentKind {
    WARRANTY_DOCUMENT,
    CLAIM_EVIDENCE,
    PRODUCT_PHOTO,
    MANUAL,
    INVOICE,
    OTHER,
    ;

    val label: String
        get() = when (this) {
            WARRANTY_DOCUMENT -> "Warranty document"
            CLAIM_EVIDENCE -> "Claim evidence"
            PRODUCT_PHOTO -> "Product photo"
            MANUAL -> "Manual"
            INVOICE -> "Invoice"
            OTHER -> "Other"
        }
}

enum class ActivityType {
    PURCHASE_CREATED,
    PURCHASE_UPDATED,
    DOCUMENT_ADDED,
    DEADLINE_ADDED,
    DEADLINE_HANDLED,
    WARRANTY_ADDED,
    CLAIM_OPENED,
    CLAIM_UPDATED,
    CLAIM_RESOLVED,
    REPAIR_LOGGED,
    NOTE,
}
