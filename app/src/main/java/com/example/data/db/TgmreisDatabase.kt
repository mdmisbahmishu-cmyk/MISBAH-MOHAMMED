package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SchoolEntity::class,
        VendorEntity::class,
        MonthlyBillEntity::class,
        BillEntryEntity::class,
        PmuItemMasterEntity::class,
        PmuBillLineEntity::class,
        TaxSettingsEntity::class,
        DocumentHistoryEntity::class,
        UserEntity::class,
        AuditLogEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class TgmreisDatabase : RoomDatabase() {
    abstract fun schoolDao(): SchoolDao
    abstract fun vendorDao(): VendorDao
    abstract fun monthlyBillDao(): MonthlyBillDao
    abstract fun billEntryDao(): BillEntryDao
    abstract fun pmuItemMasterDao(): PmuItemMasterDao
    abstract fun pmuBillLineDao(): PmuBillLineDao
    abstract fun taxSettingsDao(): TaxSettingsDao
    abstract fun documentHistoryDao(): DocumentHistoryDao
    abstract fun userDao(): UserDao
    abstract fun auditLogDao(): AuditLogDao

    companion object {
        @Volatile
        private var INSTANCE: TgmreisDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE users ADD COLUMN assignedSchoolId INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE users ADD COLUMN assignedSchoolName TEXT NOT NULL DEFAULT 'TGMRSJC BALKONDA BOYS-1'")
                db.execSQL("ALTER TABLE users ADD COLUMN assignedDistrict TEXT NOT NULL DEFAULT 'NIZAMABAD'")
                db.execSQL("ALTER TABLE users ADD COLUMN designation TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE users ADD COLUMN phoneOrEmail TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_users_assignedSchoolId ON users(assignedSchoolId)")
            }
        }

        fun getInstance(context: Context): TgmreisDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TgmreisDatabase::class.java,
                    "tgmreis_fms_central.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build().also { INSTANCE = it }
            }
        }

        suspend fun ensureSeeded(db: TgmreisDatabase) {
            if (db.schoolDao().getAll().isEmpty()) {
                db.schoolDao().insert(SeedData.defaultSchool())
            }
            if (db.taxSettingsDao().get() == null) {
                db.taxSettingsDao().upsert(TaxSettingsEntity())
            }
            if (db.vendorDao().getAll().isEmpty()) {
                db.vendorDao().insertAll(SeedData.defaultVendors())
            }
            if (db.pmuItemMasterDao().getAll().isEmpty()) {
                db.pmuItemMasterDao().insertAll(SeedData.defaultPmuRateMaster())
            }
            if (db.monthlyBillDao().getAll().isEmpty()) {
                db.monthlyBillDao().insert(SeedData.defaultNovemberBill())
                db.billEntryDao().insertAll(SeedData.defaultNovemberDietEntries())
                db.pmuBillLineDao().insertAll(SeedData.defaultNovemberNacofLines())
            }
            if (db.userDao().getAll().isEmpty()) {
                db.userDao().insertAll(SeedData.defaultUsers())
            }
        }
    }
}
