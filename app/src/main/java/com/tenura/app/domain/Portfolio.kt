package com.tenura.app.domain

import java.time.LocalDate
import java.time.YearMonth

data class PropertyInfo(
    val id: Long,
    val name: String,
    val kind: PropertyKind,
    val address: String = "",
    val location: PropertyLocation? = null,
) {
    val addressLines: List<String>
        get() = address.split(',', '\n').map(String::trim).filter(String::isNotEmpty)

    /**
     * The property's address to share (WhatsApp-styled): the name in bold, the address one part per line, and a
     * Google Maps directions link when the property is pinned. Null when there's neither an address nor a pin.
     */
    fun directionsMessage(): String? {
        if (addressLines.isEmpty() && location == null) return null
        return WhatsAppText.paragraphs(
            listOf("📍 " + WhatsAppText.bold(name), addressLines.joinToString("\n")).filter { it.isNotBlank() }.joinToString("\n"),
            location?.let { "🧭 Directions: " + it.directionsUrl },
        )
    }
}

data class UnitInfo(val id: Long, val propertyId: Long, val label: String, val type: UnitType, val floor: String = "")

data class TenantInfo(val id: Long, val name: String, val phone: String, val idProof: String = "", val details: TenantDetails = TenantDetails())

data class LeaseInfo(
    val id: Long,
    val unitId: Long,
    val tenantId: Long,
    val startDate: LocalDate,
    /** Agreement end date (for renewal alerts only). */
    val endDate: LocalDate?,
    /** Move-out date. Null while the tenant lives there. */
    val endedOn: LocalDate?,
    val billingStart: YearMonth,
    val rent: Long,
    val maintenance: Long,
    val deposit: Long,
    val dueDay: Int,
    val openingBalance: Long,
    val escalation: Escalation? = null,
    val type: TenancyType = TenancyType.RENTAL,
    /** Parking charge per month (0 = none), billed from [parkingFrom]. */
    val parking: Long = 0,
    val parkingFrom: YearMonth? = null,
) {
    val isActive: Boolean get() = endedOn == null
    val isLease: Boolean get() = type == TenancyType.LEASE
    /** Everything billed each month: rent, maintenance and parking. 0 for a lease with nothing billed monthly. */
    val monthlyTotal: Long get() = rent + maintenance + parking

    fun terms() = LeaseTerms(id, startDate, billingStart, endedOn, rent, maintenance, dueDay, escalation)

    /** Rent billed in [period], after any automatic increases. */
    fun rentFor(period: YearMonth): Long = RentEscalation.rentFor(rent, escalation, period)
    fun openingDueDate(): LocalDate = billingStart.atDay(1)
}

data class LeaseView(
    val lease: LeaseInfo,
    val tenant: TenantInfo,
    val unit: UnitInfo,
    val property: PropertyInfo,
    val charges: List<ChargeLine>,
    val payments: List<PaymentLine>,
    val allocation: Allocation,
    val status: StatusResult,
    val extras: List<ExtraChargeLine> = emptyList(),
    val vehicles: List<Vehicle> = emptyList(),
) {
    val unitLabel: String get() = unit.label + " · " + unit.type.label + " · " + property.name

    fun statement(): List<LedgerEntry> =
        LedgerCalculator.statement(lease.openingBalance, lease.openingDueDate(), charges, payments, extras)

    /** Rent + maintenance + parking billed this month (after increases). */
    fun currentMonthly(today: java.time.LocalDate): Long = lease.rentFor(YearMonth.from(today)) + lease.maintenance + lease.parking

    /** Month the oldest unpaid amount belongs to, used as the default "for month" on payments and reminders. */
    val oldestUnpaidPeriod: YearMonth? get() = allocation.oldestUnpaid?.period

    /** Latest month with something unpaid, so a reminder for several months can name all of them. */
    val latestUnpaidPeriod: YearMonth? get() = allocation.buckets.filter { !it.isSettled }.mapNotNull { it.period }.maxOrNull()

    /**
     * The month a new payment most likely covers: the oldest unpaid month or, when nothing is owed, the next month
     * that hasn't been billed or already paid in advance.
     */
    fun nextPaymentPeriod(today: LocalDate): YearMonth {
        val now = YearMonth.from(today)
        if (allocation.outstanding > 0) return oldestUnpaidPeriod ?: now
        if (!lease.isActive || lease.monthlyTotal <= 0) return now
        val lastBilled = allocation.buckets.mapNotNull { it.period }.maxOrNull()
        val next = lastBilled?.plusMonths(1) ?: BillingEngine.firstBillableMonth(lease.terms())
        return next.plusMonths(allocation.credit / lease.monthlyTotal)
    }

    /**
     * First and last month a one-tap payment of [amount] settles, so its receipt can name them. Null when it isn't the
     * whole balance (or one month ahead), or when it includes an undated previous balance.
     */
    fun monthsSettledBy(amount: Long, today: LocalDate): Pair<YearMonth, YearMonth>? {
        if (allocation.outstanding == 0L) {
            return if (amount > 0 && amount == currentMonthly(today)) nextPaymentPeriod(today).let { it to it } else null
        }
        if (amount != allocation.outstanding) return null
        val months = allocation.buckets.filter { !it.isSettled }.map { it.period ?: return null }
        return months.min() to months.max()
    }

    /**
     * What the tenant still owed right after [paymentId], going by the date on its receipt: everything billed up to that
     * month, less this payment and those before it. Negative = paid in advance. Null when the payment is unknown or reversed.
     */
    fun balanceAfter(paymentId: Long): Long? {
        val payment = payments.firstOrNull { it.id == paymentId && !it.reversed } ?: return null
        val month = YearMonth.from(payment.paidOn)
        val billed = lease.openingBalance +
            charges.filter { !it.period.isAfter(month) }.sumOf { it.total } +
            extras.filter { !it.waived && it.amount > 0 && !it.chargedOn.isAfter(payment.paidOn) }.sumOf { it.amount }
        val paid = payments.filter { !it.reversed && (it.paidOn < payment.paidOn || (it.paidOn == payment.paidOn && it.id <= payment.id)) }.sumOf { it.amount }
        return billed - paid
    }
}

data class UnitView(val unit: UnitInfo, val property: PropertyInfo, val lease: LeaseView?) {
    val status: StatusResult get() = lease?.status ?: StatusResult.Vacant
}

data class Portfolio(
    val today: LocalDate,
    val properties: List<PropertyInfo>,
    val units: List<UnitView>,
    /** All leases, including ended ones, by id. */
    val leases: Map<Long, LeaseView>,
    val alerts: List<LeaseAlert>,
) {
    val activeLeases: List<LeaseView> get() = leases.values.filter { it.lease.isActive }
    val isEmpty: Boolean get() = properties.isEmpty()

    private val allocations: List<Allocation> get() = leases.values.map { it.allocation }

    fun summary(period: YearMonth): PeriodSummary = PeriodSummaries.forPeriod(period, allocations)

    fun trend(endPeriod: YearMonth, months: Int = 6): List<PeriodSummary> =
        PeriodSummaries.trend(endPeriod, months, allocations)

    fun counts(propertyId: Long? = null): StatusCounts =
        StatusCounts.of(units.filter { propertyId == null || it.property.id == propertyId }.map { it.status.status })

    /** Tenants who need follow-up, most urgent first. */
    fun needsAttention(): List<LeaseView> = activeLeases
        .filter { it.status.status in setOf(RentStatus.OVERDUE, RentStatus.PART_PAID, RentStatus.DUE_SOON) }
        .sortedWith(
            compareByDescending<LeaseView> { it.status.status.ordinal }
                .thenByDescending { it.status.daysLate }
                .thenBy { it.status.nextDue }
        )

    fun totalOutstanding(): Long = activeLeases.sumOf { it.status.outstanding }
}

object PortfolioBuilder {

    fun build(
        today: LocalDate,
        properties: List<PropertyInfo>,
        units: List<UnitInfo>,
        tenants: List<TenantInfo>,
        leases: List<LeaseInfo>,
        charges: List<Pair<Long, ChargeLine>>,
        payments: List<Pair<Long, PaymentLine>>,
        extras: List<Pair<Long, ExtraChargeLine>> = emptyList(),
        vehicles: List<Vehicle> = emptyList(),
    ): Portfolio {
        val vehiclesByLease = vehicles.groupBy { it.leaseId }
        val propertyById = properties.associateBy { it.id }
        val unitById = units.associateBy { it.id }
        val tenantById = tenants.associateBy { it.id }
        val chargesByLease = charges.groupBy({ it.first }, { it.second })
        val paymentsByLease = payments.groupBy({ it.first }, { it.second })
        val extrasByLease = extras.groupBy({ it.first }, { it.second })

        val leaseViews = leases.mapNotNull { lease ->
            val unit = unitById[lease.unitId] ?: return@mapNotNull null
            val property = propertyById[unit.propertyId] ?: return@mapNotNull null
            val tenant = tenantById[lease.tenantId] ?: return@mapNotNull null
            val leaseCharges = chargesByLease[lease.id].orEmpty().sortedBy { it.period }
                // Bills saved by older versions could be due before the tenant moved in.
                .map { if (it.dueDate < lease.startDate) it.copy(dueDate = lease.startDate) else it }
            val leasePayments = paymentsByLease[lease.id].orEmpty().sortedBy { it.paidOn }
            val leaseExtras = extrasByLease[lease.id].orEmpty().sortedBy { it.chargedOn }
                .map { if (it.kind == ExtraKind.PARKING && it.dueDate < lease.startDate) it.copy(dueDate = lease.startDate) else it }
            val allocation = LedgerCalculator.allocate(lease.openingBalance, lease.openingDueDate(), leaseCharges, leasePayments, leaseExtras)
            LeaseView(
                lease = lease, tenant = tenant, unit = unit, property = property,
                charges = leaseCharges, payments = leasePayments, allocation = allocation,
                status = StatusCalculator.status(lease.isActive, allocation, today),
                extras = leaseExtras,
                vehicles = vehiclesByLease[lease.id].orEmpty(),
            )
        }.associateBy { it.lease.id }

        val activeByUnit = leaseViews.values.filter { it.lease.isActive }.associateBy { it.unit.id }
        val unitViews = units.mapNotNull { unit ->
            val property = propertyById[unit.propertyId] ?: return@mapNotNull null
            UnitView(unit, property, activeByUnit[unit.id])
        }.sortedWith(compareBy<UnitView> { it.property.name }.thenBy { naturalKey(it.unit.label) })

        val alerts = LeaseAlerts.compute(
            leaseViews.values.filter { it.lease.isActive }.map { it.lease.id to it.lease.endDate }, today
        )
        return Portfolio(today, properties.sortedBy { it.name }, unitViews, leaseViews, alerts)
    }

    /** Sorts "A-2" before "A-10". */
    internal fun naturalKey(label: String): String =
        Regex("\\d+").replace(label.lowercase()) { it.value.padStart(6, '0') }
}
