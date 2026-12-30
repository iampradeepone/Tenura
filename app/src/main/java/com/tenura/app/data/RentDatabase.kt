package com.tenura.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        PropertyEntity::class,
        UnitEntity::class,
        TenantEntity::class,
        LeaseEntity::class,
        ChargeEntity::class,
        PaymentEntity::class,
        SettingsEntity::class,
        ExtraChargeEntity::class,
        ExpenseEntity::class,
        SettlementEntity::class,
        DocumentEntity::class,
        ReminderEntity::class,
        VehicleEntity::class,
    ],
    version = RentDatabase.SCHEMA_VERSION,
    exportSchema = true,
)
abstract class RentDatabase : RoomDatabase() {
    abstract fun propertyDao(): PropertyDao
    abstract fun unitDao(): UnitDao
    abstract fun tenantDao(): TenantDao
    abstract fun leaseDao(): LeaseDao
    abstract fun chargeDao(): ChargeDao
    abstract fun paymentDao(): PaymentDao
    abstract fun settingsDao(): SettingsDao
    abstract fun extraChargeDao(): ExtraChargeDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun settlementDao(): SettlementDao
    abstract fun documentDao(): DocumentDao
    abstract fun reminderDao(): ReminderDao
    abstract fun sampleDao(): SampleDao
    abstract fun vehicleDao(): VehicleDao

    companion object {
        const val NAME = "tenura.db"

        /**
         * v1 (MVP) -> v2 (Phase 2): rent escalation on leases, late-fee and meter-rate settings,
         * and new tables for extra charges, expenses and deposit settlements. Existing data is kept as-is.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `leases` ADD COLUMN `escalationBp` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `leases` ADD COLUMN `escalationEveryMonths` INTEGER NOT NULL DEFAULT 12")
                db.execSQL("ALTER TABLE `leases` ADD COLUMN `escalationFromPeriod` INTEGER")

                db.execSQL("ALTER TABLE `settings` ADD COLUMN `lateFeeEnabled` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `settings` ADD COLUMN `lateFeeGraceDays` INTEGER NOT NULL DEFAULT 5")
                db.execSQL("ALTER TABLE `settings` ADD COLUMN `lateFeeType` TEXT NOT NULL DEFAULT 'FIXED'")
                db.execSQL("ALTER TABLE `settings` ADD COLUMN `lateFeeValue` INTEGER NOT NULL DEFAULT 50000")
                db.execSQL("ALTER TABLE `settings` ADD COLUMN `lateFeeFromPeriod` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `settings` ADD COLUMN `electricityRatePaise` INTEGER NOT NULL DEFAULT 800")
                db.execSQL("ALTER TABLE `settings` ADD COLUMN `waterRatePaise` INTEGER NOT NULL DEFAULT 0")

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `extra_charges` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`leaseId` INTEGER NOT NULL, `kind` TEXT NOT NULL, `period` INTEGER NOT NULL, `amountPaise` INTEGER NOT NULL, " +
                        "`chargedOnEpochDay` INTEGER NOT NULL, `dueEpochDay` INTEGER NOT NULL, `title` TEXT NOT NULL, `detail` TEXT NOT NULL, " +
                        "`meterPrevious` INTEGER, `meterCurrent` INTEGER, `ratePaise` INTEGER, `uniqueKey` TEXT, " +
                        "`waived` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`leaseId`) REFERENCES `leases`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_extra_charges_leaseId` ON `extra_charges` (`leaseId`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_extra_charges_leaseId_uniqueKey` ON `extra_charges` (`leaseId`, `uniqueKey`)")

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `expenses` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`propertyId` INTEGER, `category` TEXT NOT NULL, `amountPaise` INTEGER NOT NULL, `paidOnEpochDay` INTEGER NOT NULL, " +
                        "`mode` TEXT NOT NULL, `vendor` TEXT NOT NULL, `note` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`propertyId`) REFERENCES `properties`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_propertyId` ON `expenses` (`propertyId`)")

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `settlements` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`leaseId` INTEGER NOT NULL, `settledOnEpochDay` INTEGER NOT NULL, `depositPaise` INTEGER NOT NULL, " +
                        "`duesPaise` INTEGER NOT NULL, `advancePaise` INTEGER NOT NULL, `deductionsPaise` INTEGER NOT NULL, " +
                        "`adjustedPaise` INTEGER NOT NULL, `advanceReturnedPaise` INTEGER NOT NULL, `refundPaise` INTEGER NOT NULL, " +
                        "`stillOwedPaise` INTEGER NOT NULL, `refundMode` TEXT NOT NULL, `refundReference` TEXT NOT NULL, " +
                        "`note` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`leaseId`) REFERENCES `leases`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_settlements_leaseId` ON `settlements` (`leaseId`)")
            }
        }

        /** v2 -> v3 (Phase 3): lease documents and the reminder log. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `documents` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `leaseId` INTEGER NOT NULL, " +
                        "`kind` TEXT NOT NULL, `title` TEXT NOT NULL, `fileName` TEXT NOT NULL, `mimeType` TEXT NOT NULL, " +
                        "`sizeBytes` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`leaseId`) REFERENCES `leases`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_documents_leaseId` ON `documents` (`leaseId`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `reminders` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `leaseId` INTEGER NOT NULL, " +
                        "`sentOnEpochDay` INTEGER NOT NULL, `amountPaise` INTEGER NOT NULL, `channel` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`leaseId`) REFERENCES `leases`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reminders_leaseId` ON `reminders` (`leaseId`)")
            }
        }

        /**
         * v3 -> v4: rental vs lease tenancies, tenant contact/work/emergency details, parking charges and vehicles.
         * Every existing tenancy becomes a rental with no parking, exactly as before.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                listOf("email", "alternatePhone", "pan", "occupation", "occupationDetail", "permanentAddress",
                    "emergencyName", "emergencyRelation", "emergencyPhone").forEach { column ->
                    db.execSQL("ALTER TABLE `tenants` ADD COLUMN `$column` TEXT NOT NULL DEFAULT ''")
                }
                db.execSQL("ALTER TABLE `leases` ADD COLUMN `tenancyType` TEXT NOT NULL DEFAULT 'RENTAL'")
                db.execSQL("ALTER TABLE `leases` ADD COLUMN `parkingPaise` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `leases` ADD COLUMN `parkingFromPeriod` INTEGER")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `vehicles` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `leaseId` INTEGER NOT NULL, " +
                        "`type` TEXT NOT NULL, `number` TEXT NOT NULL, `slot` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`leaseId`) REFERENCES `leases`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_vehicles_leaseId` ON `vehicles` (`leaseId`)")
            }
        }

        /** v4 -> v5: business city, PIN code, email and owner PAN. The old one-line address stays as the street. */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                listOf("city", "pinCode", "email", "ownerPan").forEach { column ->
                    db.execSQL("ALTER TABLE `settings` ADD COLUMN `$column` TEXT NOT NULL DEFAULT ''")
                }
            }
        }

        /** v5 -> v6: optional map coordinates, separate from the address. */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `properties` ADD COLUMN `latitude` REAL")
                db.execSQL("ALTER TABLE `properties` ADD COLUMN `longitude` REAL")
            }
        }

        /** Every migration, oldest first. */
        val ALL_MIGRATIONS = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)

        const val SCHEMA_VERSION = 6

        fun create(context: Context, name: String = NAME): RentDatabase =
            Room.databaseBuilder(context.applicationContext, RentDatabase::class.java, name)
                // Never use destructive migration: this database holds the owner's financial records.
                .addMigrations(*ALL_MIGRATIONS)
                .build()

        fun inMemory(context: Context): RentDatabase =
            Room.inMemoryDatabaseBuilder(context.applicationContext, RentDatabase::class.java)
                .allowMainThreadQueries()
                .build()
    }
}
