package com.tenura.app.data

import com.tenura.app.domain.BusinessProfile
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/*
 * Storage conventions
 *  - Money: Long paise (₹1 = 100).
 *  - Dates: Long epoch day (LocalDate.toEpochDay()).
 *  - Months: Int yyyymm (202611 = November 2026).
 *  - Enums: stored by name.
 */

@Entity(tableName = "properties")
data class PropertyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: String,
    val address: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val latitude: Double? = null,
    val longitude: Double? = null,
)

@Entity(
    tableName = "units",
    foreignKeys = [
        ForeignKey(entity = PropertyEntity::class, parentColumns = ["id"], childColumns = ["propertyId"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index("propertyId"), Index(value = ["propertyId", "label"], unique = true)],
)
data class UnitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val propertyId: Long,
    val label: String,
    val type: String,
    val floor: String = "",
)

@Entity(tableName = "tenants")
data class TenantEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String,
    val idProof: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    // ---- added in schema v4: contact, work and emergency details (all optional)
    val email: String = "",
    val alternatePhone: String = "",
    val pan: String = "",
    /** OccupationType name, or "" when not given. */
    val occupation: String = "",
    val occupationDetail: String = "",
    val permanentAddress: String = "",
    val emergencyName: String = "",
    val emergencyRelation: String = "",
    val emergencyPhone: String = "",
)

@Entity(
    tableName = "leases",
    foreignKeys = [
        ForeignKey(entity = UnitEntity::class, parentColumns = ["id"], childColumns = ["unitId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = TenantEntity::class, parentColumns = ["id"], childColumns = ["tenantId"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index("unitId"), Index("tenantId")],
)
data class LeaseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val unitId: Long,
    val tenantId: Long,
    val startEpochDay: Long,
    val endEpochDay: Long?,
    val rentPaise: Long,
    val maintenancePaise: Long,
    val depositPaise: Long,
    val dueDay: Int,
    val billingStartPeriod: Int,
    val openingBalancePaise: Long,
    val endedOnEpochDay: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    /** Automatic rent increase in basis points (500 = 5%); 0 = none. Added in schema v2. */
    val escalationBp: Int = 0,
    val escalationEveryMonths: Int = 12,
    /** First month (yyyymm) the increased rent is billed. */
    val escalationFromPeriod: Int? = null,
    /** TenancyType name: RENTAL (monthly rent) or LEASE (one-time lease amount, stored as the deposit). Added in v4. */
    val tenancyType: String = "RENTAL",
    /** Parking charge per month, billed from [parkingFromPeriod] (yyyymm). Added in v4. */
    val parkingPaise: Long = 0,
    val parkingFromPeriod: Int? = null,
)

/** A tenant's vehicle and where it's parked. Added in schema v4. */
@Entity(
    tableName = "vehicles",
    foreignKeys = [
        ForeignKey(entity = LeaseEntity::class, parentColumns = ["id"], childColumns = ["leaseId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("leaseId")],
)
data class VehicleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val leaseId: Long,
    /** VehicleType name. */
    val type: String,
    val number: String,
    val slot: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "charges",
    foreignKeys = [
        ForeignKey(entity = LeaseEntity::class, parentColumns = ["id"], childColumns = ["leaseId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index(value = ["leaseId", "period"], unique = true)],
)
data class ChargeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val leaseId: Long,
    val period: Int,
    val rentPaise: Long,
    val maintenancePaise: Long,
    val dueEpochDay: Long,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "payments",
    foreignKeys = [
        ForeignKey(entity = LeaseEntity::class, parentColumns = ["id"], childColumns = ["leaseId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("leaseId"), Index(value = ["receiptNo"], unique = true)],
)
data class PaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val leaseId: Long,
    val amountPaise: Long,
    val paidOnEpochDay: Long,
    val mode: String,
    val reference: String = "",
    val note: String = "",
    /** Month this payment was mainly for (yyyymm), shown on the receipt. */
    val forPeriod: Int?,
    val receiptNo: String,
    val reversed: Boolean = false,
    val reversalReason: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

/** Single-row table (id = 1) for app settings and the receipt counter. */
@Entity(tableName = "settings")
data class SettingsEntity(
    @PrimaryKey val id: Int = 1,
    /** Blank on a fresh install: the owner adds their own name, which receipts and statements print. */
    val businessName: String = "",
    val address: String = "",
    val phone: String = "",
    val upiId: String = "",
    val receiptPrefix: String = BusinessProfile.DEFAULT_RECEIPT_PREFIX,
    val receiptYear: Int = 0,
    val receiptSequence: Int = 0,
    val biometricLock: Boolean = false,
    // ---- schema v2
    val lateFeeEnabled: Boolean = false,
    val lateFeeGraceDays: Int = 5,
    /** LateFeeType name. */
    val lateFeeType: String = "FIXED",
    /** Paise for FIXED, basis points for PERCENT. */
    val lateFeeValue: Long = 50_000,
    /** Month (yyyymm) late fees started; earlier months are never fined. */
    val lateFeeFromPeriod: Int = 0,
    val electricityRatePaise: Long = 800,
    val waterRatePaise: Long = 0,
    // ---- schema v5: address split into street ([address]), city and PIN; optional email and owner PAN on receipts
    val city: String = "",
    val pinCode: String = "",
    val email: String = "",
    val ownerPan: String = "",
)

/** "Street, City PIN" as printed on receipts and statements. */
val SettingsEntity.fullAddress: String get() = com.tenura.app.domain.BusinessProfile.fullAddress(address, city, pinCode)

/** The address as receipts and statements print it, with the PIN labelled. */
val SettingsEntity.letterheadAddress: String get() = com.tenura.app.domain.BusinessProfile.letterheadAddress(address, city, pinCode)

/** The name printed on receipts, statements and reports; a clear placeholder until the owner adds theirs. */
val SettingsEntity.documentName: String get() = com.tenura.app.domain.BusinessProfile.documentName(businessName)

/**
 * One-off amounts on a tenant's account: meter bills, late fees, deposit deductions, other charges.
 * [uniqueKey] (e.g. "LATE_FEE:202611") stops automatic charges being added twice; null for free-form charges.
 */
@Entity(
    tableName = "extra_charges",
    foreignKeys = [
        ForeignKey(entity = LeaseEntity::class, parentColumns = ["id"], childColumns = ["leaseId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("leaseId"), Index(value = ["leaseId", "uniqueKey"], unique = true)],
)
data class ExtraChargeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val leaseId: Long,
    val kind: String,
    val period: Int,
    val amountPaise: Long,
    val chargedOnEpochDay: Long,
    val dueEpochDay: Long,
    val title: String,
    val detail: String = "",
    val meterPrevious: Long? = null,
    val meterCurrent: Long? = null,
    val ratePaise: Long? = null,
    val uniqueKey: String? = null,
    val waived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "expenses",
    foreignKeys = [
        ForeignKey(entity = PropertyEntity::class, parentColumns = ["id"], childColumns = ["propertyId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("propertyId")],
)
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Null = general expense, not tied to one property. */
    val propertyId: Long?,
    val category: String,
    val amountPaise: Long,
    val paidOnEpochDay: Long,
    val mode: String,
    val vendor: String = "",
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

/** Security-deposit settlement made at move-out (one per lease). */
@Entity(
    tableName = "settlements",
    foreignKeys = [
        ForeignKey(entity = LeaseEntity::class, parentColumns = ["id"], childColumns = ["leaseId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index(value = ["leaseId"], unique = true)],
)
data class SettlementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val leaseId: Long,
    val settledOnEpochDay: Long,
    val depositPaise: Long,
    val duesPaise: Long,
    val advancePaise: Long,
    val deductionsPaise: Long,
    val adjustedPaise: Long,
    val advanceReturnedPaise: Long,
    val refundPaise: Long,
    val stillOwedPaise: Long,
    val refundMode: String,
    val refundReference: String = "",
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

/** A scanned/photographed paper kept against a lease. The file lives in the app's private "documents" folder. */
@Entity(
    tableName = "documents",
    foreignKeys = [
        ForeignKey(entity = LeaseEntity::class, parentColumns = ["id"], childColumns = ["leaseId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("leaseId")],
)
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val leaseId: Long,
    /** DocumentKind name. */
    val kind: String,
    val title: String,
    /** Relative to the documents folder, e.g. "lease_12/7f3a….jpg". */
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val addedAt: Long = System.currentTimeMillis(),
)

/** Log of reminders sent, so the same tenant isn't nagged every day. */
@Entity(
    tableName = "reminders",
    foreignKeys = [
        ForeignKey(entity = LeaseEntity::class, parentColumns = ["id"], childColumns = ["leaseId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("leaseId")],
)
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val leaseId: Long,
    val sentOnEpochDay: Long,
    val amountPaise: Long,
    /** "WHATSAPP" */
    val channel: String,
    val createdAt: Long = System.currentTimeMillis(),
)
