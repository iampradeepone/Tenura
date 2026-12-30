package com.tenura.app.data

import com.tenura.app.domain.TenancyType
import com.tenura.app.domain.VehicleType
import com.tenura.app.domain.Vehicle
import com.tenura.app.domain.OccupationType
import com.tenura.app.domain.TenantDetails
import com.tenura.app.domain.ValidTenancyEdit
import com.tenura.app.domain.VehicleDraft
import com.tenura.app.domain.ParkingBilling
import androidx.room.withTransaction
import com.tenura.app.domain.AmountInWords
import com.tenura.app.domain.BillingEngine
import com.tenura.app.domain.ChargeKey
import com.tenura.app.domain.ChargeLine
import com.tenura.app.domain.Deduction
import com.tenura.app.domain.SampleData
import com.tenura.app.domain.DocumentInfo
import com.tenura.app.domain.DocumentKind
import com.tenura.app.domain.DocumentRules
import com.tenura.app.domain.DueNotices
import com.tenura.app.domain.DepositSettlement
import com.tenura.app.domain.Escalation
import com.tenura.app.domain.ExpenseCategory
import com.tenura.app.domain.ExpenseLine
import com.tenura.app.domain.ExtraChargeLine
import com.tenura.app.domain.ExtraKeys
import com.tenura.app.domain.ExtraKind
import com.tenura.app.domain.LateFeePolicy
import com.tenura.app.domain.LateFeeType
import com.tenura.app.domain.LateFees
import com.tenura.app.domain.MeterBilling
import com.tenura.app.domain.SettlementResult
import com.tenura.app.domain.LeaseInfo
import com.tenura.app.domain.Money
import com.tenura.app.domain.PaymentLine
import com.tenura.app.domain.PaymentMode
import com.tenura.app.domain.Periods
import com.tenura.app.domain.Phone
import com.tenura.app.domain.Portfolio
import com.tenura.app.domain.PortfolioBuilder
import com.tenura.app.domain.PropertyInfo
import com.tenura.app.domain.ReceiptBreakdown
import com.tenura.app.domain.PropertyLocation
import com.tenura.app.domain.PropertyKind
import com.tenura.app.domain.ReceiptNumbers
import com.tenura.app.domain.RentEscalation
import com.tenura.app.domain.SmartSuggest
import com.tenura.app.domain.TenantInfo
import com.tenura.app.domain.UnitInfo
import com.tenura.app.domain.UnitType
import com.tenura.app.domain.ValidLease
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import java.time.LocalDate
import java.time.YearMonth

/** A problem the user can fix; the message is shown as-is in the UI. */
class RentException(message: String) : Exception(message)

class DuplicatePaymentReference(val payment: PaymentEntity, /** False: same tenant, amount and day instead. */ val sameReference: Boolean = true) : Exception()

data class BalancePayment(val payment: PaymentEntity, val tenantName: String, val mode: PaymentMode)

data class ReceiptData(
    val paymentId: Long,
    val receiptNo: String,
    val businessName: String,
    val businessAddress: String,
    val businessPhone: String,
    val date: LocalDate,
    val tenantName: String,
    val tenantPhone: String,
    val unitLabel: String,
    val unitType: String,
    val propertyName: String,
    val periodLabel: String,
    val amount: Long,
    val amountInWords: String,
    val mode: PaymentMode,
    val reference: String,
    val note: String,
    /** Rent / maintenance split, shown when the payment exactly covers that month's charge. */
    val rentPart: Long?,
    val maintenancePart: Long?,
    val reversed: Boolean,
    val businessEmail: String = "",
    val ownerPan: String = "",
    /** Still owed after this payment; 0 when nothing is. */
    val balanceDue: Long = 0,
)

/** Everything needed for the deposit settlement statement (screen and PDF). */
data class SettlementData(
    val businessName: String,
    val businessAddress: String,
    val businessPhone: String,
    val tenantName: String,
    val tenantPhone: String,
    val unitLabel: String,
    val unitType: String,
    val propertyName: String,
    val leaseStart: LocalDate,
    val movedOutOn: LocalDate,
    val settledOn: LocalDate,
    val result: SettlementResult,
    val deductions: List<Deduction>,
    val refundMode: PaymentMode,
    val refundReference: String,
    val note: String,
    /** "Security deposit" for a rental, "Lease amount" for a lease. */
    val depositLabel: String = TenancyType.RENTAL.depositLabel,
)

class RentRepository(
    private val db: RentDatabase,
    private val documentStore: DocumentStore? = null,
    private val today: () -> LocalDate = { LocalDate.now() },
) {
    private val propertyDao = db.propertyDao()
    private val unitDao = db.unitDao()
    private val tenantDao = db.tenantDao()
    private val leaseDao = db.leaseDao()
    private val chargeDao = db.chargeDao()
    private val paymentDao = db.paymentDao()
    private val settingsDao = db.settingsDao()
    private val extraDao = db.extraChargeDao()
    private val expenseDao = db.expenseDao()
    private val settlementDao = db.settlementDao()
    private val documentDao = db.documentDao()
    private val reminderDao = db.reminderDao()
    private val sampleDao = db.sampleDao()
    private val vehicleDao = db.vehicleDao()

    // ------------------------------------------------------------------ reading

    private data class Base(
        val properties: List<PropertyEntity>,
        val units: List<UnitEntity>,
        val tenants: List<TenantEntity>,
        val leases: List<LeaseEntity>,
    )

    /** Everything the screens need, recalculated whenever any table changes. */
    val portfolio: Flow<Portfolio> =
        combine(propertyDao.observeAll(), unitDao.observeAll(), tenantDao.observeAll(), leaseDao.observeAll()) { p, u, t, l ->
            Base(p, u, t, l)
        }.combine(chargeDao.observeAll()) { base, charges -> base to charges }
            .combine(paymentDao.observeAll()) { (base, charges), payments -> Triple(base, charges, payments) }
            .combine(extraDao.observeAll()) { (base, charges, payments), extras -> Triple(base, charges, payments) to extras }
            .combine(vehicleDao.observeAll()) { (t, extras), vehicles -> build(t.first, t.second, t.third, extras, vehicles) }
            .onEach { lastPortfolio = it }

    /**
     * The most recent portfolio any screen has seen. A tenant's page draws its header from this on its very first
     * frame, so the row → page animation has something to grow into instead of a loading placeholder.
     */
    @Volatile
    var lastPortfolio: Portfolio? = null
        private set

    val settings: Flow<SettingsEntity> = settingsDao.observe().map { it ?: SettingsEntity() }.onEach { lastSettings = it }

    @Volatile
    var lastSettings: SettingsEntity? = null
        private set

    val expenses: Flow<List<ExpenseLine>> = expenseDao.observeAll().map { list -> list.map { it.toLine() } }

    /** Lease ids that already have a deposit settlement. */
    val settledLeaseIds: Flow<Set<Long>> = settlementDao.observeAll().map { list -> list.map { it.leaseId }.toSet() }

    suspend fun currentPortfolio(): Portfolio = build(
        Base(propertyDao.getAll(), unitDao.getAll(), tenantDao.getAll(), leaseDao.getAll()),
        chargeDao.getAll(),
        paymentDao.getAll(),
        extraDao.getAll(),
        vehicleDao.getAll(),
    )

    suspend fun currentExpenses(): List<ExpenseLine> = expenseDao.getAll().map { it.toLine() }

    suspend fun currentSettings(): SettingsEntity = settingsDao.get() ?: SettingsEntity()

    private fun build(
        base: Base, charges: List<ChargeEntity>, payments: List<PaymentEntity>, extras: List<ExtraChargeEntity>, vehicles: List<VehicleEntity>,
    ): Portfolio =
        PortfolioBuilder.build(
            today = today(),
            properties = base.properties.map { it.toInfo() },
            units = base.units.map { it.toInfo() },
            tenants = base.tenants.map { it.toInfo() },
            leases = base.leases.map { it.toInfo() },
            charges = charges.map { it.leaseId to it.toLine() },
            payments = payments.map { it.leaseId to it.toLine() },
            extras = extras.map { it.leaseId to it.toLine() },
            vehicles = vehicles.map { it.toVehicle() },
        )

    // ------------------------------------------------------------------ billing

    /** Creates any missing monthly charges up to the current month. Safe to call any time. Returns how many were created. */
    suspend fun ensureChargesUpToDate(): Int = db.withTransaction {
        val active = leaseDao.getAll().map { it.toInfo().terms() }
        val existing = chargeDao.keys().map { ChargeKey(it.leaseId, Periods.fromInt(it.period)) }.toSet()
        val planned = BillingEngine.plan(active, existing, YearMonth.from(today()))
        if (planned.isEmpty()) return@withTransaction 0
        chargeDao.insertAll(planned.map {
            ChargeEntity(
                leaseId = it.leaseId,
                period = Periods.toInt(it.period),
                rentPaise = it.rent,
                maintenancePaise = it.maintenance,
                dueEpochDay = it.dueDate.toEpochDay(),
            )
        }).count { it != -1L }
    }

    /** Adds late fees for rent unpaid past the grace period, when the owner has turned them on. Returns how many were added. */
    suspend fun applyLateFees(): Int = db.withTransaction {
        val policy = lateFeePolicy(currentSettings())
        if (!policy.enabled) return@withTransaction 0
        val portfolio = currentPortfolio()
        val existing = extraDao.keys().map { it.leaseId to it.uniqueKey }.toSet()
        val planned = LateFees.plan(policy, portfolio.activeLeases.map { it.lease.id to it.allocation }, existing, today())
        if (planned.isEmpty()) return@withTransaction 0
        extraDao.insertAllIgnore(planned.map {
            ExtraChargeEntity(
                leaseId = it.leaseId, kind = it.kind.name, period = Periods.toInt(it.period), amountPaise = it.amount,
                chargedOnEpochDay = it.chargedOn.toEpochDay(), dueEpochDay = it.dueDate.toEpochDay(),
                title = it.title, detail = it.detail, uniqueKey = it.uniqueKey,
            )
        }).count { it != -1L }
    }

    /** Adds any missing monthly parking charges (one per month per tenancy with parking). Returns how many were added. */
    suspend fun applyParkingCharges(): Int = db.withTransaction {
        val leases = leaseDao.getAll().filter { it.parkingPaise > 0 }
        if (leases.isEmpty()) return@withTransaction 0
        val vehicles = vehicleDao.getAll().map { it.toVehicle() }.groupBy { it.leaseId }
        val existing = extraDao.keys().map { it.leaseId to it.uniqueKey }.toSet()
        val planned = ParkingBilling.plan(
            leases.map { l ->
                val info = l.toInfo()
                ParkingBilling.ParkingTerms(
                    l.id, info.terms(), l.parkingPaise,
                    l.parkingFromPeriod?.let { Periods.fromInt(it) } ?: BillingEngine.firstBillableMonth(info.terms()),
                    ParkingBilling.detail(vehicles[l.id].orEmpty()),
                )
            },
            existing, YearMonth.from(today()), today(),
        )
        if (planned.isEmpty()) return@withTransaction 0
        extraDao.insertAllIgnore(planned.map {
            ExtraChargeEntity(
                leaseId = it.leaseId, kind = it.kind.name, period = Periods.toInt(it.period), amountPaise = it.amount,
                chargedOnEpochDay = it.chargedOn.toEpochDay(), dueEpochDay = it.dueDate.toEpochDay(),
                title = it.title, detail = it.detail, uniqueKey = it.uniqueKey,
            )
        }).count { it != -1L }
    }

    /** What the daily job and app start run: this month's rent and parking, then late fees. */
    suspend fun runDailyBilling() {
        ensureChargesUpToDate()
        applyParkingCharges()
        applyLateFees()
    }

    // ------------------------------------------------------------------ properties & units

    suspend fun addProperty(name: String, kind: PropertyKind, address: String, location: PropertyLocation? = null): Long {
        val clean = name.trim()
        if (clean.isEmpty()) throw RentException("Enter a property name")
        return propertyDao.insert(
            PropertyEntity(name = clean, kind = kind.name, address = address.trim(), latitude = location?.latitude, longitude = location?.longitude),
        )
    }

    suspend fun updateProperty(id: Long, name: String, kind: PropertyKind, address: String, location: PropertyLocation?) = db.withTransaction {
        val existing = propertyDao.get(id) ?: throw RentException("Property not found")
        val clean = name.trim()
        if (clean.isEmpty()) throw RentException("Enter a property name")
        propertyDao.update(
            existing.copy(name = clean, kind = kind.name, address = address.trim(), latitude = location?.latitude, longitude = location?.longitude),
        )
    }

    /** What Undo needs to bring a deleted property back exactly as it was. */
    data class DeletedProperty(val property: PropertyEntity, val expenseIds: List<Long>)

    suspend fun deleteProperty(id: Long): DeletedProperty = db.withTransaction {
        if (unitDao.countForProperty(id) > 0) throw RentException("Remove this property's units first")
        val property = propertyDao.get(id) ?: throw RentException("Property not found")
        val expenses = expenseDao.idsForProperty(id)
        propertyDao.delete(id)
        DeletedProperty(property, expenses)
    }

    suspend fun restoreProperty(deleted: DeletedProperty) = db.withTransaction {
        propertyDao.insert(deleted.property)
        if (deleted.expenseIds.isNotEmpty()) expenseDao.relink(deleted.expenseIds, deleted.property.id)
    }

    suspend fun addUnit(propertyId: Long, label: String, type: UnitType, floor: String): Long {
        val clean = label.trim()
        if (clean.isEmpty()) throw RentException("Enter a unit number or name")
        propertyDao.get(propertyId) ?: throw RentException("Property not found")
        if (unitDao.countWithLabel(propertyId, clean, excludeId = 0) > 0) throw RentException("$clean already exists in this property")
        return unitDao.insert(UnitEntity(propertyId = propertyId, label = clean, type = type.name, floor = floor.trim()))
    }

    suspend fun updateUnit(id: Long, label: String, type: UnitType, floor: String) {
        val existing = unitDao.get(id) ?: throw RentException("Unit not found")
        val clean = label.trim()
        if (clean.isEmpty()) throw RentException("Enter a unit number or name")
        if (unitDao.countWithLabel(existing.propertyId, clean, excludeId = id) > 0) throw RentException("$clean already exists in this property")
        unitDao.update(existing.copy(label = clean, type = type.name, floor = floor.trim()))
    }

    suspend fun deleteUnit(id: Long): UnitEntity = db.withTransaction {
        if (leaseDao.countForUnit(id) > 0) throw RentException("This unit has tenant history and can't be deleted")
        val unit = unitDao.get(id) ?: throw RentException("Unit not found")
        unitDao.delete(id)
        unit
    }

    suspend fun restoreUnit(unit: UnitEntity) {
        propertyDao.get(unit.propertyId) ?: throw RentException("Its property has been deleted")
        if (unitDao.countWithLabel(unit.propertyId, unit.label, excludeId = 0) > 0) throw RentException("${unit.label} has been added again since")
        unitDao.insert(unit)
    }

    // ------------------------------------------------------------------ tenants & leases

    /** Saves a new tenant and their lease, then bills them up to this month. Returns the lease id. */
    suspend fun createLease(lease: ValidLease): Long {
        val leaseId = db.withTransaction {
            unitDao.get(lease.unitId) ?: throw RentException("Unit not found")
            if (leaseDao.countActiveForUnit(lease.unitId) > 0) throw RentException("This unit already has a tenant. Record their move-out first.")
            val tenantId = tenantDao.insert(
                TenantEntity(name = lease.tenantName, phone = lease.phone, idProof = lease.idProof).withDetails(lease.details)
            )
            leaseDao.insert(
                LeaseEntity(
                    unitId = lease.unitId,
                    tenantId = tenantId,
                    startEpochDay = lease.startDate.toEpochDay(),
                    endEpochDay = lease.endDate?.toEpochDay(),
                    rentPaise = lease.rent,
                    maintenancePaise = lease.maintenance,
                    depositPaise = lease.deposit,
                    dueDay = lease.dueDay,
                    billingStartPeriod = Periods.toInt(lease.billingStart),
                    openingBalancePaise = lease.openingBalance,
                    escalationBp = lease.escalationBp,
                    escalationEveryMonths = lease.escalationEveryMonths,
                    escalationFromPeriod = if (lease.escalationBp > 0) {
                        Periods.toInt(RentEscalation.nextAnniversary(lease.startDate, lease.escalationEveryMonths, YearMonth.from(today())))
                    } else null,
                    tenancyType = lease.type.name,
                    parkingPaise = lease.parking,
                    // Parking is billed from the first billed month, alongside the first rent.
                    parkingFromPeriod = if (lease.parking > 0) Periods.toInt(maxOf(YearMonth.from(lease.startDate), lease.billingStart)) else null,
                )
            ).also { id -> saveVehicles(id, lease.vehicles) }
        }
        ensureChargesUpToDate()
        applyParkingCharges()
        return leaseId
    }

    private suspend fun saveVehicles(leaseId: Long, vehicles: List<VehicleDraft>) {
        vehicleDao.deleteForLease(leaseId)
        if (vehicles.isNotEmpty()) {
            vehicleDao.insertAll(vehicles.map { VehicleEntity(leaseId = leaseId, type = it.type.name, number = it.number, slot = it.slot) })
        }
    }

    /**
     * Saves everything on the "Edit tenant" screen. Money changes apply from the next bill: months already billed keep
     * their amounts. A new parking charge starts next month (this month's rent is already billed).
     */
    suspend fun updateTenancy(leaseId: Long, edit: ValidTenancyEdit) = db.withTransaction {
        val lease = leaseDao.get(leaseId) ?: throw RentException("Tenant record not found")
        val tenant = tenantDao.get(lease.tenantId) ?: throw RentException("Tenant not found")
        val active = lease.endedOnEpochDay == null
        tenantDao.update(tenant.copy(name = edit.name, phone = edit.phone, idProof = edit.idProof).withDetails(edit.details))
        if (!active) { saveVehicles(leaseId, edit.vehicles); return@withTransaction }

        val thisMonth = YearMonth.from(today())
        val info = lease.toInfo()
        val billedRentNow = info.rentFor(thisMonth)
        val rentChanged = !info.isLease && edit.rent != billedRentNow
        // A changed rent becomes the new base; any yearly increase restarts one cycle after it takes effect.
        val restart = if (rentChanged && lease.escalationBp > 0) Periods.toInt(thisMonth.plusMonths(1L + lease.escalationEveryMonths)) else lease.escalationFromPeriod
        val parkingFrom = when {
            edit.parking <= 0 -> null
            lease.parkingPaise > 0 -> lease.parkingFromPeriod
            else -> Periods.toInt(thisMonth.plusMonths(1))
        }
        leaseDao.update(
            lease.copy(
                rentPaise = if (rentChanged) edit.rent else lease.rentPaise,
                escalationFromPeriod = restart,
                maintenancePaise = edit.maintenance,
                depositPaise = edit.deposit,
                dueDay = edit.dueDay,
                endEpochDay = edit.endDate?.toEpochDay(),
                parkingPaise = edit.parking,
                parkingFromPeriod = parkingFrom,
            )
        )
        saveVehicles(leaseId, edit.vehicles)
    }

    suspend fun updateTenantContact(tenantId: Long, name: String, phone: String, idProof: String) {
        val tenant = tenantDao.get(tenantId) ?: throw RentException("Tenant not found")
        val cleanName = name.trim()
        if (cleanName.length < 2) throw RentException("Enter the tenant's name")
        val cleanPhone = Phone.normalize(phone) ?: throw RentException("Enter a valid 10-digit mobile number")
        tenantDao.update(tenant.copy(name = cleanName, phone = cleanPhone, idProof = idProof.trim()))
    }

    /** Renews the agreement: new end date and (optionally) new rent from a given month onward. */
    suspend fun renewLease(leaseId: Long, newEndDate: LocalDate, newRent: Long, newMaintenance: Long) {
        val lease = leaseDao.get(leaseId) ?: throw RentException("Lease not found")
        if (lease.endedOnEpochDay != null) throw RentException("This tenant has moved out")
        if (!newEndDate.isAfter(LocalDate.ofEpochDay(lease.startEpochDay))) throw RentException("End date must be after the start date")
        if (newRent <= 0 && lease.tenancyType != TenancyType.LEASE.name) throw RentException("Enter the monthly rent")
        // Charges already created keep their old amount; new months use the new rent.
        // A yearly increase restarts from the new rent, one cycle after it takes effect.
        val restart = if (lease.escalationBp > 0) Periods.toInt(YearMonth.from(today()).plusMonths(1L + lease.escalationEveryMonths)) else lease.escalationFromPeriod
        leaseDao.update(
            lease.copy(endEpochDay = newEndDate.toEpochDay(), rentPaise = newRent, maintenancePaise = newMaintenance, escalationFromPeriod = restart)
        )
    }

    /**
     * Sets (or with [percentBp] = 0, removes) the automatic rent increase. The current billed rent becomes the new base,
     * so increases already billed are never applied twice.
     */
    suspend fun setEscalation(leaseId: Long, percentBp: Int, everyMonths: Int, firstPeriod: YearMonth?) {
        val lease = leaseDao.get(leaseId) ?: throw RentException("Lease not found")
        if (lease.endedOnEpochDay != null) throw RentException("This tenant has moved out")
        if (percentBp == 0) {
            val base = lease.toInfo().rentFor(YearMonth.from(today()))
            leaseDao.update(lease.copy(rentPaise = base, escalationBp = 0, escalationFromPeriod = null))
            return
        }
        if (percentBp !in 1..5_000) throw RentException("Enter an increase between 0.01% and 50%")
        if (everyMonths !in 1..60) throw RentException("Choose how often the rent goes up")
        val first = firstPeriod ?: throw RentException("Choose the month of the first increase")
        if (!first.isAfter(YearMonth.from(today()))) throw RentException("The first increase must be in a future month")
        val base = lease.toInfo().rentFor(YearMonth.from(today()))
        leaseDao.update(lease.copy(rentPaise = base, escalationBp = percentBp, escalationEveryMonths = everyMonths, escalationFromPeriod = Periods.toInt(first)))
    }

    suspend fun endLease(leaseId: Long, movedOutOn: LocalDate) {
        val lease = leaseDao.get(leaseId) ?: throw RentException("Lease not found")
        if (lease.endedOnEpochDay != null) throw RentException("Move-out was already recorded")
        if (movedOutOn.isBefore(LocalDate.ofEpochDay(lease.startEpochDay))) throw RentException("Move-out can't be before the lease started")
        db.withTransaction {
            leaseDao.update(lease.copy(endedOnEpochDay = movedOutOn.toEpochDay()))
            // If the move-out is recorded late, later months were billed by mistake.
            chargeDao.deleteAfter(leaseId, Periods.toInt(YearMonth.from(movedOutOn)))
        }
    }

    /**
     * Records the move-out and settles the security deposit in one step:
     * deductions are added to the account, dues are recovered from the deposit (with a receipt),
     * any advance is returned, and the settlement is saved for the statement.
     */
    suspend fun settleAndMoveOut(
        leaseId: Long,
        movedOutOn: LocalDate,
        deductions: List<Deduction>,
        refundMode: PaymentMode,
        refundReference: String,
        note: String,
    ): SettlementEntity = db.withTransaction {
        val lease = leaseDao.get(leaseId) ?: throw RentException("Lease not found")
        if (lease.endedOnEpochDay != null) throw RentException("Move-out was already recorded")
        if (movedOutOn.isAfter(today())) throw RentException("Move-out date can't be in the future")
        if (deductions.any { it.amount <= 0 || it.label.isBlank() }) throw RentException("Check the deductions")

        endLease(leaseId, movedOutOn)
        ensureChargesUpToDate()
        val period = YearMonth.from(movedOutOn)
        val balance = currentPortfolio().leases[leaseId]?.allocation?.outstanding ?: 0L
        val result = DepositSettlement.compute(lease.depositPaise, balance, deductions)

        deductions.forEach {
            extraDao.insert(
                ExtraChargeEntity(
                    leaseId = leaseId, kind = ExtraKind.DEDUCTION.name, period = Periods.toInt(period), amountPaise = it.amount,
                    chargedOnEpochDay = movedOutOn.toEpochDay(), dueEpochDay = movedOutOn.toEpochDay(),
                    title = it.label, detail = "Deducted from deposit",
                )
            )
        }
        if (result.adjusted > 0) {
            insertPayment(leaseId, result.adjusted, movedOutOn, PaymentMode.DEPOSIT, "", "Recovered from security deposit at move-out", period)
        }
        if (result.advanceReturned > 0) {
            extraDao.insert(
                ExtraChargeEntity(
                    leaseId = leaseId, kind = ExtraKind.ADVANCE_REFUND.name, period = Periods.toInt(period), amountPaise = result.advanceReturned,
                    chargedOnEpochDay = movedOutOn.toEpochDay(), dueEpochDay = movedOutOn.toEpochDay(),
                    title = "Advance refunded", detail = "Returned with the deposit",
                )
            )
        }
        val settlement = SettlementEntity(
            leaseId = leaseId, settledOnEpochDay = today().toEpochDay(), depositPaise = result.deposit, duesPaise = result.dues,
            advancePaise = result.advance, deductionsPaise = result.deductions, adjustedPaise = result.adjusted,
            advanceReturnedPaise = result.advanceReturned, refundPaise = result.refund, stillOwedPaise = result.stillOwed,
            refundMode = (if (result.refund > 0) refundMode else PaymentMode.CASH).name,
            refundReference = refundReference.trim(), note = note.trim(),
        )
        settlement.copy(id = settlementDao.insert(settlement))
    }

    suspend fun settlementData(leaseId: Long): SettlementData? {
        val s = settlementDao.forLease(leaseId) ?: return null
        val lease = leaseDao.get(leaseId) ?: return null
        val tenant = tenantDao.get(lease.tenantId) ?: return null
        val unit = unitDao.get(lease.unitId) ?: return null
        val property = propertyDao.get(unit.propertyId) ?: return null
        val settings = currentSettings()
        return SettlementData(
            businessName = settings.documentName, businessAddress = settings.letterheadAddress, businessPhone = settings.phone,
            tenantName = tenant.name, tenantPhone = tenant.phone, unitLabel = unit.label, unitType = UnitType.fromName(unit.type).label,
            propertyName = property.name, leaseStart = LocalDate.ofEpochDay(lease.startEpochDay),
            movedOutOn = LocalDate.ofEpochDay(lease.endedOnEpochDay ?: s.settledOnEpochDay),
            settledOn = LocalDate.ofEpochDay(s.settledOnEpochDay),
            result = SettlementResult(s.depositPaise, s.duesPaise, s.advancePaise, s.deductionsPaise, s.adjustedPaise, s.advanceReturnedPaise, s.stillOwedPaise),
            deductions = extraDao.forLease(leaseId).filter { it.kind == ExtraKind.DEDUCTION.name }.map { Deduction(it.title, it.amountPaise) },
            refundMode = PaymentMode.fromName(s.refundMode), refundReference = s.refundReference, note = s.note,
            depositLabel = TenancyType.fromName(lease.tenancyType).depositLabel,
        )
    }

    // ------------------------------------------------------------------ extra charges

    /** Last meter reading recorded for this unit (any tenant), to pre-fill the next bill. */
    suspend fun lastMeterReading(unitId: Long, kind: ExtraKind): Long? = extraDao.lastReading(unitId, kind.name)?.meterCurrent

    /** Adds an electricity or water bill from two meter readings. One bill per kind per month. */
    suspend fun addMeterBill(
        leaseId: Long,
        kind: ExtraKind,
        period: YearMonth,
        previousText: String,
        currentText: String,
        ratePaise: Long?,
        dueDays: Int = 10,
    ): ExtraChargeEntity = db.withTransaction {
        require(kind.isMeter) { "Not a meter charge" }
        val lease = leaseDao.get(leaseId) ?: throw RentException("Lease not found")
        if (lease.endedOnEpochDay != null && period.isAfter(YearMonth.from(LocalDate.ofEpochDay(lease.endedOnEpochDay)))) {
            throw RentException("That month is after the tenant moved out")
        }
        if (period.isAfter(YearMonth.from(today()))) throw RentException("You can't bill a future month")
        val bill = when (val r = MeterBilling.bill(previousText, currentText, ratePaise)) {
            is MeterBilling.Result.Error -> throw RentException(r.message)
            is MeterBilling.Result.Ok -> r
        }
        val key = ExtraKeys.key(kind, period)
        if (extraDao.forLease(leaseId).any { it.uniqueKey == key }) {
            throw RentException("${kind.label} for ${Periods.shortLabel(period)} is already billed")
        }
        val charge = ExtraChargeEntity(
            leaseId = leaseId, kind = kind.name, period = Periods.toInt(period), amountPaise = bill.amount,
            chargedOnEpochDay = today().toEpochDay(), dueEpochDay = today().plusDays(dueDays.toLong()).toEpochDay(),
            title = kind.label + " · " + Periods.shortLabel(period), detail = bill.detail,
            meterPrevious = MeterBilling.parseReading(previousText), meterCurrent = MeterBilling.parseReading(currentText),
            ratePaise = ratePaise, uniqueKey = key,
        )
        charge.copy(id = extraDao.insert(charge))
    }

    /** A one-off charge typed by the owner (e.g. "Gas cylinder", "Parking"). */
    suspend fun addOtherCharge(leaseId: Long, title: String, amount: Long, chargedOn: LocalDate): Long {
        val lease = leaseDao.get(leaseId) ?: throw RentException("Lease not found")
        if (title.isBlank()) throw RentException("Say what the charge is for")
        if (amount <= 0) throw RentException("Enter the amount")
        if (chargedOn.isAfter(today())) throw RentException("Date can't be in the future")
        if (chargedOn.isBefore(LocalDate.ofEpochDay(lease.startEpochDay))) throw RentException("Date is before the lease started")
        return extraDao.insert(
            ExtraChargeEntity(
                leaseId = leaseId, kind = ExtraKind.OTHER.name, period = Periods.toInt(YearMonth.from(chargedOn)), amountPaise = amount,
                chargedOnEpochDay = chargedOn.toEpochDay(), dueEpochDay = chargedOn.toEpochDay(), title = title.trim(),
            )
        )
    }

    /** Waives (or restores) a late fee, meter bill or other charge. Settlement entries can't be waived. */
    suspend fun setChargeWaived(extraId: Long, waived: Boolean) {
        val charge = extraDao.get(extraId) ?: throw RentException("Charge not found")
        if (!ExtraKind.fromName(charge.kind).waivable) throw RentException("Settlement entries can't be waived")
        extraDao.setWaived(extraId, waived)
    }

    // ------------------------------------------------------------------ documents

    val documents: Flow<List<DocumentInfo>> = documentDao.observeAll().map { list -> list.map { it.toInfo() } }.onEach { lastDocuments = it }

    /** Latest documents seen (for the tenant page's first frame: the photo is there from the start). */
    @Volatile
    var lastDocuments: List<DocumentInfo> = emptyList()
        private set

    suspend fun currentDocuments(): List<DocumentInfo> = documentDao.getAll().map { it.toInfo() }

    suspend fun documentCountOfKind(leaseId: Long, kind: DocumentKind): Int = documentDao.countOfKind(leaseId, kind.name)

    /** Records a file already saved by [DocumentStore]. */
    suspend fun addDocument(leaseId: Long, kind: DocumentKind, title: String, fileName: String, mimeType: String, sizeBytes: Long): Long {
        leaseDao.get(leaseId) ?: throw RentException("Lease not found")
        if (!DocumentRules.isSupported(mimeType)) throw RentException("Only photos and PDFs can be added")
        val clean = title.trim().ifEmpty { DocumentRules.defaultTitle(kind, documentDao.countOfKind(leaseId, kind.name)) }
        return documentDao.insert(DocumentEntity(leaseId = leaseId, kind = kind.name, title = clean.take(80), fileName = fileName, mimeType = mimeType, sizeBytes = sizeBytes))
    }

    suspend fun renameDocument(id: Long, title: String, kind: DocumentKind) {
        if (title.isBlank()) throw RentException("Enter a name")
        if (documentDao.rename(id, title.trim().take(80), kind.name) == 0) throw RentException("Document not found")
    }

    /** Removes the record and returns the file name so the caller can delete the file. */
    /** Removes the document's record and returns it. The file itself is erased by the caller (after the Undo chance). */
    suspend fun deleteDocument(id: Long): DocumentEntity {
        val doc = documentDao.get(id) ?: throw RentException("Document not found")
        documentDao.delete(id)
        return doc
    }

    suspend fun restoreDocument(doc: DocumentEntity) {
        leaseDao.get(doc.leaseId) ?: throw RentException("That tenant's records are gone")
        documentDao.insert(doc)
    }

    suspend fun document(id: Long): DocumentInfo? = documentDao.get(id)?.toInfo()

    // ------------------------------------------------------------------ reminders log

    /** Date each lease was last reminded. */
    val lastReminded: Flow<Map<Long, LocalDate>> = reminderDao.observeLast().map { rows -> rows.associate { it.leaseId to LocalDate.ofEpochDay(it.lastDay) } }

    suspend fun logReminder(leaseId: Long, amount: Long, channel: String = "WHATSAPP") {
        reminderDao.insert(ReminderEntity(leaseId = leaseId, sentOnEpochDay = today().toEpochDay(), amountPaise = amount, channel = channel))
    }

    suspend fun remindersFor(leaseId: Long): List<ReminderEntity> = reminderDao.forLease(leaseId)

    // ------------------------------------------------------------------ sample data

    /** True while sample properties are in the app (drives the "You're viewing sample data" banner). */
    /** True while anyone lives in one of the units: until then there's nobody to record a payment from. */
    val hasActiveTenants: Flow<Boolean> = leaseDao.observeActiveCount().map { it > 0 }.distinctUntilChanged()

    val hasSampleData: Flow<Boolean> = sampleDao.observeSampleCount().map { it > 0 }

    /** Sample data is only offered on an empty app, so it never mixes with real records. */
    suspend fun canLoadSampleData(): Boolean = sampleDao.recordCount() == 0

    /**
     * Writes the sample records in one transaction. DEMO receipts do not use the real counter.
     * File cleanup must finish alongside the transaction if the loading screen closes.
     */
    suspend fun loadSampleData(plan: SampleData.Plan = SampleData.build(today())) = withContext(NonCancellable) {
        val sampleFiles = mutableListOf<String>()
        try {
            insertSampleData(plan, sampleFiles)
        } catch (failure: Exception) {
            sampleFiles.forEach { documentStore?.delete(it) }
            throw failure
        }
    }

    private suspend fun insertSampleData(plan: SampleData.Plan, sampleFiles: MutableList<String>) = db.withTransaction {
        if (!canLoadSampleData()) throw RentException("Sample data can only be added when the app has no properties or tenants yet")
        val propertyId = plan.properties.associate {
            it.key to propertyDao.insert(PropertyEntity(
                name = it.name, kind = it.kind.name, address = it.address,
                latitude = it.location?.latitude, longitude = it.location?.longitude,
            ))
        }
        val unitId = plan.units.associate {
            it.key to unitDao.insert(UnitEntity(propertyId = propertyId.getValue(it.propertyKey), label = it.label, type = it.type.name, floor = it.floor))
        }
        val tenantId = plan.tenants.associate {
            it.key to tenantDao.insert(TenantEntity(name = it.name, phone = it.phone, idProof = it.idProof).withDetails(plan.details[it.key] ?: TenantDetails()))
        }
        val leaseId = plan.leases.associate { l ->
            l.key to leaseDao.insert(
                LeaseEntity(
                    unitId = unitId.getValue(l.unitKey), tenantId = tenantId.getValue(l.tenantKey),
                    startEpochDay = l.start.toEpochDay(), endEpochDay = l.end?.toEpochDay(),
                    rentPaise = l.rent, maintenancePaise = l.maintenance, depositPaise = l.deposit, dueDay = l.dueDay,
                    billingStartPeriod = Periods.toInt(l.billingStart), openingBalancePaise = l.openingBalance,
                    endedOnEpochDay = l.movedOutOn?.toEpochDay(),
                    escalationBp = l.escalationBp, escalationFromPeriod = l.escalationFrom?.let { Periods.toInt(it) },
                    tenancyType = l.type.name, parkingPaise = l.parking,
                    parkingFromPeriod = if (l.parking > 0) Periods.toInt(l.billingStart) else null,
                )
            )
        }
        plan.vehicles.forEach { v ->
            vehicleDao.insertAll(listOf(VehicleEntity(leaseId = leaseId.getValue(v.leaseKey), type = v.type.name, number = v.number, slot = v.slot)))
        }
        ensureChargesUpToDate()
        plan.payments.forEach { p ->
            paymentDao.insert(
                PaymentEntity(
                    leaseId = leaseId.getValue(p.leaseKey), amountPaise = p.amount, paidOnEpochDay = p.date.toEpochDay(), mode = p.mode.name,
                    reference = p.reference, note = p.note, forPeriod = Periods.toInt(p.forPeriod), receiptNo = p.receiptNo,
                    reversed = p.reversalReason.isNotEmpty(), reversalReason = p.reversalReason,
                )
            )
        }
        plan.extras.forEach { e ->
            extraDao.insert(
                ExtraChargeEntity(
                    leaseId = leaseId.getValue(e.leaseKey), kind = e.kind.name, period = Periods.toInt(e.period), amountPaise = e.amount,
                    chargedOnEpochDay = e.chargedOn.toEpochDay(), dueEpochDay = e.dueDate.toEpochDay(), title = e.title, detail = e.detail,
                    meterPrevious = e.meterPrevious, meterCurrent = e.meterCurrent, ratePaise = e.ratePaise, waived = e.waived,
                    uniqueKey = if (e.kind == ExtraKind.LATE_FEE || e.kind == ExtraKind.PARKING || e.kind.isMeter) ExtraKeys.key(e.kind, e.period) else null,
                )
            )
        }
        plan.expenses.forEach { x ->
            expenseDao.insert(
                ExpenseEntity(
                    propertyId = x.propertyKey?.let { propertyId.getValue(it) }, category = x.category.name, amountPaise = x.amount,
                    paidOnEpochDay = x.date.toEpochDay(), mode = x.mode.name, vendor = x.vendor, note = x.note,
                )
            )
        }
        plan.reminders.forEach { r ->
            reminderDao.insert(ReminderEntity(leaseId = leaseId.getValue(r.leaseKey), sentOnEpochDay = r.date.toEpochDay(), amountPaise = r.amount, channel = "WHATSAPP"))
        }
        plan.settlements.forEach { s ->
            val r = s.result
            settlementDao.insert(
                SettlementEntity(
                    leaseId = leaseId.getValue(s.leaseKey), settledOnEpochDay = s.movedOutOn.toEpochDay(), depositPaise = r.deposit, duesPaise = r.dues,
                    advancePaise = r.advance, deductionsPaise = r.deductions, adjustedPaise = r.adjusted, advanceReturnedPaise = r.advanceReturned,
                    refundPaise = r.refund, stillOwedPaise = r.stillOwed, refundMode = s.refundMode.name, note = "Sample settlement",
                )
            )
        }
        documentStore?.let { store ->
            plan.papers.forEach { paper ->
                val id = leaseId.getValue(paper.leaseKey)
                val file = store.writeSamplePaper(id, paper)
                sampleFiles += file.fileName
                addDocument(id, paper.kind, paper.title, file.fileName, file.mimeType, file.sizeBytes)
            }
        }
    }

    /**
     * Removes the sample properties and everything in them (units, tenants, leases, payments, documents …) plus sample expenses.
     * Real records elsewhere are untouched. Returns document files to delete from storage.
     */
    suspend fun eraseSampleData(): List<String> = db.withTransaction {
        val properties = sampleDao.sampleProperties()
        val units = sampleDao.unitIds(properties)
        val leases = sampleDao.leaseIds(units)
        val tenants = sampleDao.tenantIds(leases)
        val files = sampleDao.documentFiles(leases)
        sampleDao.deleteLeases(leases)
        sampleDao.deleteExpenses(properties)
        sampleDao.deleteUnits(units)
        sampleDao.deleteProperties(properties)
        sampleDao.deleteTenants(tenants)
        files
    }

    // ------------------------------------------------------------------ expenses

    suspend fun saveExpense(expense: ExpenseLine): Long {
        if (expense.amount <= 0) throw RentException("Enter the amount spent")
        if (expense.date.isAfter(today())) throw RentException("Date can't be in the future")
        expense.propertyId?.let { propertyDao.get(it) ?: throw RentException("Property not found") }
        val entity = ExpenseEntity(
            id = expense.id, propertyId = expense.propertyId, category = expense.category.name, amountPaise = expense.amount,
            paidOnEpochDay = expense.date.toEpochDay(), mode = expense.mode.name, vendor = expense.vendor.trim(), note = expense.note.trim(),
        )
        return if (expense.id == 0L) {
            expenseDao.insert(entity)
        } else {
            val existing = expenseDao.get(expense.id) ?: throw RentException("Expense not found")
            expenseDao.update(entity.copy(createdAt = existing.createdAt))
            expense.id
        }
    }

    suspend fun deleteExpense(id: Long): ExpenseEntity = db.withTransaction {
        val expense = expenseDao.get(id) ?: throw RentException("Expense not found")
        expenseDao.delete(id)
        expense
    }

    suspend fun restoreExpense(expense: ExpenseEntity) {
        val linked = expense.propertyId?.let { propertyDao.get(it) } != null
        expenseDao.insert(if (linked) expense else expense.copy(propertyId = null))
    }

    // ------------------------------------------------------------------ payments

    /** Read the balance and record its payment in a single transaction, even across simultaneous taps. */
    suspend fun markBalancePaid(leaseId: Long): BalancePayment? = db.withTransaction {
        ensureChargesUpToDate()
        val lease = currentPortfolio().leases[leaseId] ?: throw RentException("Tenant not found")
        val amount = DueNotices.markPaidAmount(lease.lease.isActive, lease.status.outstanding) ?: return@withTransaction null
        val mode = SmartSuggest.usualMode(lease.payments)
        val month = lease.monthsSettledBy(amount, today())?.takeIf { it.first == it.second }?.first
        val payment = recordPayment(leaseId, amount, today(), mode, "", DueNotices.PAID_NOTE, month)
        BalancePayment(payment, lease.tenant.name, mode)
    }

    /** Records a payment with the next receipt number. Both happen in one transaction, so numbers never repeat. */
    suspend fun recordPayment(
        leaseId: Long,
        amount: Long,
        paidOn: LocalDate,
        mode: PaymentMode,
        reference: String,
        note: String,
        forPeriod: YearMonth?,
        confirmedDuplicateId: Long? = null,
        /** Someone is at the screen to answer "is this the same payment again?" */
        askIfRepeated: Boolean = false,
    ): PaymentEntity = db.withTransaction {
        if (mode == PaymentMode.DEPOSIT) throw RentException("Deposit adjustments are made from the move-out screen")
        val trimmedReference = reference.trim()
        if (trimmedReference.isNotEmpty() && (mode == PaymentMode.UPI || mode == PaymentMode.BANK)) {
            val matching = paymentDao.latestMatchingTransfer(trimmedReference)
            if (matching != null && matching.id != confirmedDuplicateId) throw DuplicatePaymentReference(matching)
        }
        if (askIfRepeated && confirmedDuplicateId == null) {
            paymentDao.forLease(leaseId).lastOrNull { !it.reversed && it.amountPaise == amount && it.paidOnEpochDay == paidOn.toEpochDay() }
                ?.let { throw DuplicatePaymentReference(it, sameReference = false) }
        }
        insertPayment(leaseId, amount, paidOn, mode, trimmedReference, note, forPeriod)
    }

    private suspend fun insertPayment(
        leaseId: Long,
        amount: Long,
        paidOn: LocalDate,
        mode: PaymentMode,
        reference: String,
        note: String,
        forPeriod: YearMonth?,
    ): PaymentEntity = db.withTransaction {
        if (amount <= 0) throw RentException("Amount must be more than ₹0")
        if (paidOn.isAfter(today())) throw RentException("Date received cannot be in the future")
        leaseDao.get(leaseId) ?: throw RentException("Lease not found")

        val settings = settingsDao.get() ?: SettingsEntity()
        val (year, sequence) = ReceiptNumbers.next(settings.receiptYear, settings.receiptSequence, paidOn.year.coerceAtLeast(today().year))
        settingsDao.upsert(settings.copy(receiptYear = year, receiptSequence = sequence))

        val payment = PaymentEntity(
            leaseId = leaseId,
            amountPaise = amount,
            paidOnEpochDay = paidOn.toEpochDay(),
            mode = mode.name,
            reference = reference.trim(),
            note = note.trim(),
            forPeriod = forPeriod?.let { Periods.toInt(it) },
            receiptNo = ReceiptNumbers.format(settings.receiptPrefix, year, sequence),
        )
        payment.copy(id = paymentDao.insert(payment))
    }

    /** Payments are never deleted; a reversal keeps the record (and receipt number) but stops it counting. */
    suspend fun reversePayment(paymentId: Long, reason: String) {
        if (reason.isBlank()) throw RentException("Say why this payment is being reversed")
        if (paymentDao.reverse(paymentId, reason.trim()) == 0) throw RentException("Payment not found or already reversed")
    }

    suspend fun undoReversal(paymentId: Long) {
        if (paymentDao.unreverse(paymentId) == 0) throw RentException("This payment isn't reversed")
    }

    fun observePayment(paymentId: Long): Flow<PaymentEntity?> = paymentDao.observe(paymentId)

    suspend fun receiptData(paymentId: Long): ReceiptData? {
        val payment = paymentDao.get(paymentId) ?: return null
        val lease = leaseDao.get(payment.leaseId) ?: return null
        val tenant = tenantDao.get(lease.tenantId) ?: return null
        val unit = unitDao.get(lease.unitId) ?: return null
        val property = propertyDao.get(unit.propertyId) ?: return null
        val settings = currentSettings()
        val period = payment.forPeriod?.let { Periods.fromInt(it) }
        val periodCharge = period?.let { p -> chargeDao.forLease(lease.id).firstOrNull { it.period == Periods.toInt(p) } }
        val exactMatch = periodCharge != null && periodCharge.rentPaise + periodCharge.maintenancePaise == payment.amountPaise
        return ReceiptData(
            paymentId = payment.id,
            receiptNo = payment.receiptNo,
            businessName = settings.documentName,
            businessAddress = settings.letterheadAddress,
            businessPhone = settings.phone,
            businessEmail = settings.email,
            ownerPan = settings.ownerPan,
            date = LocalDate.ofEpochDay(payment.paidOnEpochDay),
            tenantName = tenant.name,
            tenantPhone = tenant.phone,
            unitLabel = unit.label,
            unitType = UnitType.fromName(unit.type).label,
            propertyName = property.name,
            periodLabel = period?.let { Periods.label(it) } ?: ReceiptBreakdown.GENERAL_PERIOD,
            amount = payment.amountPaise,
            amountInWords = AmountInWords.rupees(payment.amountPaise),
            mode = PaymentMode.fromName(payment.mode),
            reference = payment.reference,
            note = payment.note,
            rentPart = if (exactMatch) periodCharge!!.rentPaise else null,
            maintenancePart = if (exactMatch && periodCharge!!.maintenancePaise > 0) periodCharge.maintenancePaise else null,
            reversed = payment.reversed,
            balanceDue = currentPortfolio().leases[lease.id]?.balanceAfter(payment.id)?.coerceAtLeast(0) ?: 0,
        )
    }

    // ------------------------------------------------------------------ settings

    suspend fun saveSettings(update: (SettingsEntity) -> SettingsEntity) = db.withTransaction {
        val current = settingsDao.get() ?: SettingsEntity()
        // The receipt counter is never changed from the settings screen.
        val updated = update(current).copy(receiptYear = current.receiptYear, receiptSequence = current.receiptSequence)
        // A fresh install starts without a name; once one is set it can be changed but not cleared.
        if (updated.businessName.isBlank() && current.businessName.isNotBlank()) throw RentException("Enter your business name")
        settingsDao.upsert(updated)
    }

    /** Late-fee rule from settings. */
    fun lateFeePolicy(settings: SettingsEntity): LateFeePolicy = LateFeePolicy(
        enabled = settings.lateFeeEnabled,
        graceDays = settings.lateFeeGraceDays,
        type = LateFeeType.entries.firstOrNull { it.name == settings.lateFeeType } ?: LateFeeType.FIXED,
        value = settings.lateFeeValue,
        appliesFrom = if (settings.lateFeeFromPeriod > 0) Periods.fromInt(settings.lateFeeFromPeriod) else YearMonth.from(today()),
    )

    /** Turning late fees on starts from the current month, so old dues are never fined retroactively. */
    suspend fun saveLateFeeRule(enabled: Boolean, graceDays: Int, type: LateFeeType, value: Long) {
        if (enabled && value <= 0) throw RentException("Enter the late fee")
        if (graceDays !in 0..31) throw RentException("Grace period must be 0–31 days")
        if (type == LateFeeType.PERCENT && value > 2_500) throw RentException("A late fee above 25% isn't allowed")
        saveSettings {
            val switchingOn = enabled && !it.lateFeeEnabled
            it.copy(
                lateFeeEnabled = enabled, lateFeeGraceDays = graceDays, lateFeeType = type.name, lateFeeValue = value,
                lateFeeFromPeriod = if (switchingOn || it.lateFeeFromPeriod == 0) Periods.toInt(YearMonth.from(today())) else it.lateFeeFromPeriod,
            )
        }
        if (enabled) applyLateFees()
    }

    suspend fun saveMeterRates(electricityPaise: Long, waterPaise: Long) {
        if (electricityPaise < 0 || waterPaise < 0) throw RentException("Rates can't be negative")
        saveSettings { it.copy(electricityRatePaise = electricityPaise, waterRatePaise = waterPaise) }
    }

    /** For reminders: formatted amount text etc. */
    fun formatMoney(paise: Long): String = Money.format(paise)
}

// ---------------------------------------------------------------------- mappers

internal fun PropertyEntity.toInfo() = PropertyInfo(
    id, name, PropertyKind.entries.firstOrNull { it.name == kind } ?: PropertyKind.BUILDING,
    address, PropertyLocation.fromCoordinates(latitude, longitude),
)

internal fun UnitEntity.toInfo() = UnitInfo(id, propertyId, label, UnitType.fromName(type), floor)

internal fun TenantEntity.toInfo() = TenantInfo(
    id, name, phone, idProof,
    TenantDetails(
        email = email, alternatePhone = alternatePhone, pan = pan, occupation = OccupationType.fromName(occupation),
        occupationDetail = occupationDetail, permanentAddress = permanentAddress,
        emergencyName = emergencyName, emergencyRelation = emergencyRelation, emergencyPhone = emergencyPhone,
    ),
)

internal fun TenantEntity.withDetails(d: TenantDetails) = copy(
    email = d.email, alternatePhone = d.alternatePhone, pan = d.pan, occupation = d.occupation?.name.orEmpty(),
    occupationDetail = d.occupationDetail, permanentAddress = d.permanentAddress,
    emergencyName = d.emergencyName, emergencyRelation = d.emergencyRelation, emergencyPhone = d.emergencyPhone,
)

internal fun VehicleEntity.toVehicle() = Vehicle(id, leaseId, VehicleType.fromName(type), number, slot)

internal fun LeaseEntity.toInfo() = LeaseInfo(
    id = id,
    unitId = unitId,
    tenantId = tenantId,
    startDate = LocalDate.ofEpochDay(startEpochDay),
    endDate = endEpochDay?.let { LocalDate.ofEpochDay(it) },
    endedOn = endedOnEpochDay?.let { LocalDate.ofEpochDay(it) },
    billingStart = Periods.fromInt(billingStartPeriod),
    rent = rentPaise,
    maintenance = maintenancePaise,
    deposit = depositPaise,
    dueDay = dueDay,
    openingBalance = openingBalancePaise,
    escalation = if (escalationBp > 0 && escalationFromPeriod != null) {
        Escalation(escalationBp, escalationEveryMonths.coerceIn(1, 60), Periods.fromInt(escalationFromPeriod))
    } else null,
    type = TenancyType.fromName(tenancyType),
    parking = parkingPaise,
    parkingFrom = parkingFromPeriod?.let { Periods.fromInt(it) },
)

internal fun ExtraChargeEntity.toLine() = ExtraChargeLine(
    id = id,
    kind = ExtraKind.fromName(kind),
    period = Periods.fromInt(period),
    amount = amountPaise,
    chargedOn = LocalDate.ofEpochDay(chargedOnEpochDay),
    dueDate = LocalDate.ofEpochDay(dueEpochDay),
    title = title,
    detail = detail,
    waived = waived,
)

internal fun DocumentEntity.toInfo() = DocumentInfo(
    id = id,
    leaseId = leaseId,
    kind = DocumentKind.fromName(kind),
    title = title,
    fileName = fileName,
    mimeType = mimeType,
    sizeBytes = sizeBytes,
    addedOn = java.time.Instant.ofEpochMilli(addedAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate(),
)

internal fun ExpenseEntity.toLine() = ExpenseLine(
    id = id,
    propertyId = propertyId,
    category = ExpenseCategory.fromName(category),
    amount = amountPaise,
    date = LocalDate.ofEpochDay(paidOnEpochDay),
    mode = PaymentMode.fromName(mode),
    vendor = vendor,
    note = note,
)

internal fun ChargeEntity.toLine() = ChargeLine(id, Periods.fromInt(period), rentPaise, maintenancePaise, LocalDate.ofEpochDay(dueEpochDay))

internal fun PaymentEntity.toLine() = PaymentLine(
    id = id,
    amount = amountPaise,
    paidOn = LocalDate.ofEpochDay(paidOnEpochDay),
    mode = PaymentMode.fromName(mode),
    reference = reference,
    receiptNo = receiptNo,
    reversed = reversed,
)
