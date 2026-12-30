package com.tenura.app.domain

/**
 * "Getting started" steps for a new owner, shown on Home until done (or dismissed). Ordered by what unlocks what:
 * receipts need the owner's details, tenants need units, and backup protects everything once there's data.
 */
object SetupChecklist {
    enum class Step(val title: String, val hint: String) {
        PROPERTY("Add a property and its units", "Buildings, houses and the flats or portions in them"),
        TENANT("Add your first tenant", "Their rent, deposit or lease amount and agreement dates"),
        DETAILS("Add your name and phone for receipts", "Shown on every receipt and statement you send"),
        UPI("Add your UPI ID", "Tenants can pay by scanning a QR code"),
        BACKUP("Turn on Google Drive backup", "So a lost or broken phone doesn't mean lost records"),
    }

    data class Input(
        val hasProperty: Boolean,
        val hasTenant: Boolean,
        /** Business name and phone are both filled in. */
        val hasDetails: Boolean,
        val hasUpi: Boolean,
        val backupOn: Boolean,
    )

    fun done(step: Step, i: Input): Boolean = when (step) {
        Step.PROPERTY -> i.hasProperty
        Step.TENANT -> i.hasTenant
        Step.DETAILS -> i.hasDetails
        Step.UPI -> i.hasUpi
        Step.BACKUP -> i.backupOn
    }

    fun pending(i: Input): List<Step> = Step.entries.filter { !done(it, i) }

    /** 0..1, for the progress bar. */
    fun progress(i: Input): Float = Step.entries.count { done(it, i) } / Step.entries.size.toFloat()
}
