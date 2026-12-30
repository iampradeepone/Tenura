package com.tenura.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface PropertyDao {
    @Query("SELECT * FROM properties ORDER BY name")
    fun observeAll(): Flow<List<PropertyEntity>>

    @Query("SELECT * FROM properties ORDER BY name")
    suspend fun getAll(): List<PropertyEntity>

    @Query("SELECT * FROM properties WHERE id = :id")
    suspend fun get(id: Long): PropertyEntity?

    @Insert
    suspend fun insert(property: PropertyEntity): Long

    @Update
    suspend fun update(property: PropertyEntity)

    @Query("DELETE FROM properties WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface UnitDao {
    @Query("SELECT * FROM units")
    fun observeAll(): Flow<List<UnitEntity>>

    @Query("SELECT * FROM units")
    suspend fun getAll(): List<UnitEntity>

    @Query("SELECT * FROM units WHERE id = :id")
    suspend fun get(id: Long): UnitEntity?

    @Query("SELECT COUNT(*) FROM units WHERE propertyId = :propertyId")
    suspend fun countForProperty(propertyId: Long): Int

    @Query("SELECT COUNT(*) FROM units WHERE propertyId = :propertyId AND label = :label COLLATE NOCASE AND id != :excludeId")
    suspend fun countWithLabel(propertyId: Long, label: String, excludeId: Long): Int

    @Insert
    suspend fun insert(unit: UnitEntity): Long

    @Update
    suspend fun update(unit: UnitEntity)

    @Query("DELETE FROM units WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface TenantDao {
    @Query("SELECT * FROM tenants")
    fun observeAll(): Flow<List<TenantEntity>>

    @Query("SELECT * FROM tenants")
    suspend fun getAll(): List<TenantEntity>

    @Query("SELECT * FROM tenants WHERE id = :id")
    suspend fun get(id: Long): TenantEntity?

    @Insert
    suspend fun insert(tenant: TenantEntity): Long

    @Update
    suspend fun update(tenant: TenantEntity)
}

@Dao
interface LeaseDao {
    @Query("SELECT * FROM leases")
    fun observeAll(): Flow<List<LeaseEntity>>

    @Query("SELECT * FROM leases")
    suspend fun getAll(): List<LeaseEntity>

    @Query("SELECT * FROM leases WHERE endedOnEpochDay IS NULL")
    suspend fun getActive(): List<LeaseEntity>

    @Query("SELECT COUNT(*) FROM leases WHERE endedOnEpochDay IS NULL")
    fun observeActiveCount(): Flow<Int>

    @Query("SELECT * FROM leases WHERE id = :id")
    suspend fun get(id: Long): LeaseEntity?

    @Query("SELECT COUNT(*) FROM leases WHERE unitId = :unitId AND endedOnEpochDay IS NULL")
    suspend fun countActiveForUnit(unitId: Long): Int

    @Query("SELECT COUNT(*) FROM leases WHERE unitId = :unitId")
    suspend fun countForUnit(unitId: Long): Int

    @Insert
    suspend fun insert(lease: LeaseEntity): Long

    @Update
    suspend fun update(lease: LeaseEntity)
}

data class ChargeKeyRow(val leaseId: Long, val period: Int)

@Dao
interface ChargeDao {
    @Query("SELECT * FROM charges")
    fun observeAll(): Flow<List<ChargeEntity>>

    @Query("SELECT * FROM charges")
    suspend fun getAll(): List<ChargeEntity>

    @Query("SELECT * FROM charges WHERE leaseId = :leaseId ORDER BY period")
    suspend fun forLease(leaseId: Long): List<ChargeEntity>

    @Query("SELECT leaseId, period FROM charges")
    suspend fun keys(): List<ChargeKeyRow>

    /** IGNORE keeps this safe if two workers race: the unique (leaseId, period) index wins. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(charges: List<ChargeEntity>): List<Long>

    /** Removes monthly charges after a tenant's move-out month (when move-out is recorded late). */
    @Query("DELETE FROM charges WHERE leaseId = :leaseId AND period > :period")
    suspend fun deleteAfter(leaseId: Long, period: Int): Int
}

data class ExtraKeyRow(val leaseId: Long, val uniqueKey: String)

@Dao
interface ExtraChargeDao {
    @Query("SELECT * FROM extra_charges")
    fun observeAll(): Flow<List<ExtraChargeEntity>>

    @Query("SELECT * FROM extra_charges")
    suspend fun getAll(): List<ExtraChargeEntity>

    @Query("SELECT * FROM extra_charges WHERE id = :id")
    suspend fun get(id: Long): ExtraChargeEntity?

    @Query("SELECT * FROM extra_charges WHERE leaseId = :leaseId ORDER BY chargedOnEpochDay")
    suspend fun forLease(leaseId: Long): List<ExtraChargeEntity>

    @Query("SELECT leaseId, uniqueKey FROM extra_charges WHERE uniqueKey IS NOT NULL")
    suspend fun keys(): List<ExtraKeyRow>

    /** Latest meter reading of this kind for a unit, across all its tenants. */
    @Query(
        "SELECT e.* FROM extra_charges e JOIN leases l ON e.leaseId = l.id " +
            "WHERE l.unitId = :unitId AND e.kind = :kind AND e.meterCurrent IS NOT NULL ORDER BY e.period DESC, e.id DESC LIMIT 1"
    )
    suspend fun lastReading(unitId: Long, kind: String): ExtraChargeEntity?

    @Insert
    suspend fun insert(charge: ExtraChargeEntity): Long

    /** IGNORE: an automatic charge that already exists (same lease + uniqueKey) is skipped. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(charges: List<ExtraChargeEntity>): List<Long>

    @Query("UPDATE extra_charges SET waived = :waived WHERE id = :id")
    suspend fun setWaived(id: Long, waived: Boolean): Int
}

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses ORDER BY paidOnEpochDay DESC, id DESC")
    fun observeAll(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses ORDER BY paidOnEpochDay DESC, id DESC")
    suspend fun getAll(): List<ExpenseEntity>

    @Query("SELECT * FROM expenses WHERE id = :id")
    suspend fun get(id: Long): ExpenseEntity?

    @Insert
    suspend fun insert(expense: ExpenseEntity): Long

    @Update
    suspend fun update(expense: ExpenseEntity)

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun delete(id: Long): Int

    @Query("SELECT id FROM expenses WHERE propertyId = :propertyId")
    suspend fun idsForProperty(propertyId: Long): List<Long>

    /** Re-links expenses to a property brought back by Undo (deleting the property had cleared the link). */
    @Query("UPDATE expenses SET propertyId = :propertyId WHERE id IN (:ids)")
    suspend fun relink(ids: List<Long>, propertyId: Long): Int
}

@Dao
interface SettlementDao {
    @Query("SELECT * FROM settlements")
    fun observeAll(): Flow<List<SettlementEntity>>

    @Query("SELECT * FROM settlements WHERE leaseId = :leaseId")
    suspend fun forLease(leaseId: Long): SettlementEntity?

    @Insert
    suspend fun insert(settlement: SettlementEntity): Long
}

@Dao
interface PaymentDao {
    @Query("""
        SELECT * FROM payments WHERE reversed = 0 AND mode IN ('UPI', 'BANK')
        AND TRIM(reference) = :reference COLLATE NOCASE ORDER BY id DESC LIMIT 1
    """)
    suspend fun latestMatchingTransfer(reference: String): PaymentEntity?

    @Query("SELECT * FROM payments")
    fun observeAll(): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments")
    suspend fun getAll(): List<PaymentEntity>

    @Query("SELECT * FROM payments WHERE id = :id")
    suspend fun get(id: Long): PaymentEntity?

    @Query("SELECT * FROM payments WHERE id = :id")
    fun observe(id: Long): Flow<PaymentEntity?>

    @Query("SELECT * FROM payments WHERE leaseId = :leaseId ORDER BY paidOnEpochDay")
    suspend fun forLease(leaseId: Long): List<PaymentEntity>

    @Insert
    suspend fun insert(payment: PaymentEntity): Long

    @Query("UPDATE payments SET reversed = 1, reversalReason = :reason WHERE id = :id AND reversed = 0")
    suspend fun reverse(id: Long, reason: String): Int

    /** Undo of a reversal made a moment ago: the payment counts again, with its original receipt number. */
    @Query("UPDATE payments SET reversed = 0, reversalReason = '' WHERE id = :id AND reversed = 1")
    suspend fun unreverse(id: Long): Int
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM settings WHERE id = 1")
    fun observe(): Flow<SettingsEntity?>

    @Query("SELECT * FROM settings WHERE id = 1")
    suspend fun get(): SettingsEntity?

    @Upsert
    suspend fun upsert(settings: SettingsEntity)
}

@Dao
interface DocumentDao {
    @Query("SELECT * FROM documents ORDER BY addedAt")
    fun observeAll(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents ORDER BY addedAt")
    suspend fun getAll(): List<DocumentEntity>

    @Query("SELECT * FROM documents WHERE id = :id")
    suspend fun get(id: Long): DocumentEntity?

    @Query("SELECT COUNT(*) FROM documents WHERE leaseId = :leaseId AND kind = :kind")
    suspend fun countOfKind(leaseId: Long, kind: String): Int

    @Insert
    suspend fun insert(document: DocumentEntity): Long

    @Query("UPDATE documents SET title = :title, kind = :kind WHERE id = :id")
    suspend fun rename(id: Long, title: String, kind: String): Int

    @Query("DELETE FROM documents WHERE id = :id")
    suspend fun delete(id: Long): Int
}

data class LastReminderRow(val leaseId: Long, val lastDay: Long)

@Dao
interface ReminderDao {
    @Query("SELECT leaseId, MAX(sentOnEpochDay) AS lastDay FROM reminders GROUP BY leaseId")
    fun observeLast(): Flow<List<LastReminderRow>>

    @Query("SELECT * FROM reminders WHERE leaseId = :leaseId ORDER BY sentOnEpochDay DESC, id DESC")
    suspend fun forLease(leaseId: Long): List<ReminderEntity>

    @Insert
    suspend fun insert(reminder: ReminderEntity): Long
}

/** Finds and removes everything that belongs to the sample data. Sample properties are named "… (sample)". */
@Dao
interface SampleDao {
    @Query("SELECT id FROM properties WHERE name LIKE '%(sample)'")
    suspend fun sampleProperties(): List<Long>

    @Query("SELECT COUNT(*) FROM properties WHERE name LIKE '%(sample)'")
    fun observeSampleCount(): Flow<Int>

    @Query("SELECT (SELECT COUNT(*) FROM properties) + (SELECT COUNT(*) FROM tenants)")
    suspend fun recordCount(): Int

    @Query("SELECT id FROM units WHERE propertyId IN (:propertyIds)")
    suspend fun unitIds(propertyIds: List<Long>): List<Long>

    @Query("SELECT id FROM leases WHERE unitId IN (:unitIds)")
    suspend fun leaseIds(unitIds: List<Long>): List<Long>

    @Query("SELECT DISTINCT tenantId FROM leases WHERE id IN (:leaseIds)")
    suspend fun tenantIds(leaseIds: List<Long>): List<Long>

    @Query("SELECT fileName FROM documents WHERE leaseId IN (:leaseIds)")
    suspend fun documentFiles(leaseIds: List<Long>): List<String>

    /** Charges, payments, extras, settlements, documents and reminders go with their lease (ON DELETE CASCADE). */
    @Query("DELETE FROM leases WHERE id IN (:ids)")
    suspend fun deleteLeases(ids: List<Long>): Int

    @Query("DELETE FROM expenses WHERE propertyId IN (:propertyIds) OR (propertyId IS NULL AND vendor LIKE '%(sample)')")
    suspend fun deleteExpenses(propertyIds: List<Long>): Int

    @Query("DELETE FROM units WHERE id IN (:ids)")
    suspend fun deleteUnits(ids: List<Long>): Int

    @Query("DELETE FROM properties WHERE id IN (:ids)")
    suspend fun deleteProperties(ids: List<Long>): Int

    /** Only tenants who no longer have any lease (a tenant who also rents a real unit is kept). */
    @Query("DELETE FROM tenants WHERE id IN (:ids) AND id NOT IN (SELECT tenantId FROM leases)")
    suspend fun deleteTenants(ids: List<Long>): Int
}

@Dao
interface VehicleDao {
    @Query("SELECT * FROM vehicles ORDER BY id")
    fun observeAll(): Flow<List<VehicleEntity>>

    @Query("SELECT * FROM vehicles ORDER BY id")
    suspend fun getAll(): List<VehicleEntity>

    @Query("SELECT * FROM vehicles WHERE leaseId = :leaseId ORDER BY id")
    suspend fun forLease(leaseId: Long): List<VehicleEntity>

    @Insert
    suspend fun insertAll(vehicles: List<VehicleEntity>): List<Long>

    @Query("DELETE FROM vehicles WHERE leaseId = :leaseId")
    suspend fun deleteForLease(leaseId: Long): Int
}
