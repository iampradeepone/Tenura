package com.tenura.app.domain

/** One tenant's own "rent overdue" notification, with Mark paid and Remind buttons. */
data class DueNotice(val leaseId: Long, val title: String, val text: String, val amount: Long)

/**
 * What the daily overdue notifications say, and what the "Mark paid" button records.
 * Kept free of Android so it can be unit-tested.
 */
object DueNotices {
    /** Up to this many overdue tenants each get their own notification; more than that, only the summary. */
    const val MAX_SINGLE = 6

    data class Overdue(val leaseId: Long, val name: String, val unit: String, val outstanding: Long, val daysLate: Int)

    /** Most overdue first. Empty when there are too many to list one by one. */
    fun individual(overdue: List<Overdue>): List<DueNotice> {
        if (overdue.size > MAX_SINGLE) return emptyList()
        return overdue.filter { it.outstanding > 0 }.sortedByDescending { it.daysLate }.map {
            DueNotice(it.leaseId, title(it.name, it.unit), text(it.outstanding, it.daysLate), it.outstanding)
        }
    }

    fun title(name: String, unit: String) = "${name.trim()} · ${unit.trim()}"

    fun text(outstanding: Long, daysLate: Int) = "${Money.format(outstanding)} overdue · " + when (daysLate) {
        0 -> "due today"
        1 -> "1 day late"
        else -> "$daysLate days late"
    }

    /**
     * Amount "Mark paid" records: the whole balance at the moment the button is pressed (not when the
     * notification was posted). Null when nothing is owed any more, so a stale notification can't pay ahead.
     */
    fun markPaidAmount(isActive: Boolean, outstanding: Long): Long? = outstanding.takeIf { isActive && it > 0 }

    fun paidTitle(name: String, amount: Long) = "Recorded ${Money.format(amount)} from ${name.trim().substringBefore(' ')}"
    fun paidText(receiptNo: String, mode: PaymentMode) = "Receipt $receiptNo · ${mode.label}"
    fun undoneText(name: String, amount: Long) = "${name.trim().substringBefore(' ')}'s ${Money.format(amount)} is unpaid again."

    const val PAID_NOTE = "Marked paid from a notification"
    const val UNDO_REASON = "Undone from the notification"
}

/** Which screen a notification opens: "lease:12" → that tenant's page, "receipt:34" → that receipt. */
object OpenRequest {
    fun lease(id: Long) = "lease:$id"
    fun receipt(id: Long) = "receipt:$id"

    sealed interface Target
    data class Lease(val id: Long) : Target
    data class Receipt(val id: Long) : Target

    fun parse(request: String?): Target? {
        val parts = request?.split(':') ?: return null
        if (parts.size != 2) return null
        val id = parts[1].toLongOrNull()?.takeIf { it > 0 } ?: return null
        return when (parts[0]) {
            "lease" -> Lease(id)
            "receipt" -> Receipt(id)
            else -> null
        }
    }
}
