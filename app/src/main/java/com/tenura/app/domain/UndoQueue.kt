package com.tenura.app.domain

/**
 * The "Deleted · Undo" bar's bookkeeping, kept free of Android so it can be unit-tested.
 *
 * Only one change can be undone at a time (like Gmail): offering a new one finalises the previous one.
 * Each entry is either undone or finalised exactly once — never both, never twice.
 */
class UndoQueue<T> {
    data class Entry<T>(val id: Long, val message: String, val payload: T?)

    private var next = 0L

    /** What the bar is showing now, or null. */
    var current: Entry<T>? = null
        private set

    /**
     * Shows [message]. [payload] is what undoing needs; null makes it a plain message with no Undo button
     * (e.g. "Expense restored"). Returns the entry that was showing before, which the caller must now finalise.
     */
    fun offer(message: String, payload: T?): Pair<Entry<T>, Entry<T>?> {
        val previous = current
        val entry = Entry(++next, message, payload)
        current = entry
        return entry to previous
    }

    /** Takes the entry with [id] off the bar (for Undo or when it times out). Null if it was already taken. */
    fun take(id: Long): Entry<T>? {
        val entry = current ?: return null
        if (entry.id != id) return null
        current = null
        return entry
    }

    companion object {
        /** How long the Undo bar stays up (Material's long snackbar is 10 s). */
        const val SHOW_MS = 8_000L
    }
}
