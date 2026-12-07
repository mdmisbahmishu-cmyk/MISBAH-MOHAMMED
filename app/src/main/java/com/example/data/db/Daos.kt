package com.example.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SchoolDao {
    @Query("SELECT * FROM schools ORDER BY id ASC")
    fun observeAll(): Flow<List<SchoolEntity>>

    @Query("SELECT * FROM schools ORDER BY id ASC")
    suspend fun getAll(): List<SchoolEntity>

    @Query("SELECT * FROM schools WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SchoolEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(school: SchoolEntity): Long

    @Update
    suspend fun update(school: SchoolEntity)

    @Delete
    suspend fun delete(school: SchoolEntity)

    @Query("DELETE FROM schools")
    suspend fun deleteAll()
}

@Dao
interface VendorDao {
    @Query("SELECT * FROM vendors ORDER BY isPrincipalAdvanceAccount ASC, vendorName ASC")
    fun observeAll(): Flow<List<VendorEntity>>

    @Query("SELECT * FROM vendors ORDER BY id ASC")
    suspend fun getAll(): List<VendorEntity>

    @Query("SELECT * FROM vendors WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): VendorEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(vendor: VendorEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(vendors: List<VendorEntity>)

    @Update
    suspend fun update(vendor: VendorEntity)

    @Delete
    suspend fun delete(vendor: VendorEntity)

    @Query("DELETE FROM vendors")
    suspend fun deleteAll()
}

@Dao
interface MonthlyBillDao {
    @Query("SELECT * FROM monthly_bills ORDER BY billYear DESC, id DESC")
    fun observeAll(): Flow<List<MonthlyBillEntity>>

    @Query("SELECT * FROM monthly_bills ORDER BY id ASC")
    suspend fun getAll(): List<MonthlyBillEntity>

    @Query("SELECT * FROM monthly_bills WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): MonthlyBillEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(bill: MonthlyBillEntity): Long

    @Update
    suspend fun update(bill: MonthlyBillEntity)

    @Delete
    suspend fun delete(bill: MonthlyBillEntity)

    @Query("DELETE FROM monthly_bills")
    suspend fun deleteAll()
}

@Dao
interface BillEntryDao {
    @Query("SELECT * FROM bill_entries WHERE billId = :billId ORDER BY serialNo ASC, id ASC")
    fun observeByBillId(billId: Long): Flow<List<BillEntryEntity>>

    @Query("SELECT * FROM bill_entries ORDER BY billId ASC, serialNo ASC, id ASC")
    fun observeAll(): Flow<List<BillEntryEntity>>

    @Query("SELECT * FROM bill_entries WHERE billId = :billId ORDER BY serialNo ASC, id ASC")
    suspend fun getByBillId(billId: Long): List<BillEntryEntity>

    @Query("SELECT * FROM bill_entries ORDER BY id ASC")
    suspend fun getAll(): List<BillEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: BillEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<BillEntryEntity>)

    @Update
    suspend fun update(entry: BillEntryEntity)

    @Delete
    suspend fun delete(entry: BillEntryEntity)

    @Query("DELETE FROM bill_entries WHERE billId = :billId")
    suspend fun deleteByBillId(billId: Long)

    @Query("DELETE FROM bill_entries")
    suspend fun deleteAll()
}

@Dao
interface PmuItemMasterDao {
    @Query("SELECT * FROM pmu_item_master ORDER BY categoryCode ASC, id ASC")
    fun observeAll(): Flow<List<PmuItemMasterEntity>>

    @Query("SELECT * FROM pmu_item_master ORDER BY id ASC")
    suspend fun getAll(): List<PmuItemMasterEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: PmuItemMasterEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<PmuItemMasterEntity>)

    @Update
    suspend fun update(item: PmuItemMasterEntity)

    @Delete
    suspend fun delete(item: PmuItemMasterEntity)

    @Query("DELETE FROM pmu_item_master")
    suspend fun deleteAll()
}

@Dao
interface PmuBillLineDao {
    @Query("SELECT * FROM pmu_bill_lines WHERE billId = :billId ORDER BY slNo ASC, id ASC")
    fun observeByBillId(billId: Long): Flow<List<PmuBillLineEntity>>

    @Query("SELECT * FROM pmu_bill_lines ORDER BY billId ASC, slNo ASC, id ASC")
    fun observeAll(): Flow<List<PmuBillLineEntity>>

    @Query("SELECT * FROM pmu_bill_lines WHERE billId = :billId ORDER BY slNo ASC, id ASC")
    suspend fun getByBillId(billId: Long): List<PmuBillLineEntity>

    @Query("SELECT * FROM pmu_bill_lines ORDER BY id ASC")
    suspend fun getAll(): List<PmuBillLineEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(line: PmuBillLineEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(lines: List<PmuBillLineEntity>)

    @Update
    suspend fun update(line: PmuBillLineEntity)

    @Delete
    suspend fun delete(line: PmuBillLineEntity)

    @Query("DELETE FROM pmu_bill_lines WHERE billId = :billId")
    suspend fun deleteByBillId(billId: Long)

    @Query("DELETE FROM pmu_bill_lines")
    suspend fun deleteAll()
}

@Dao
interface TaxSettingsDao {
    @Query("SELECT * FROM tax_settings WHERE id = 1 LIMIT 1")
    fun observe(): Flow<TaxSettingsEntity?>

    @Query("SELECT * FROM tax_settings WHERE id = 1 LIMIT 1")
    suspend fun get(): TaxSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(settings: TaxSettingsEntity)
}

@Dao
interface DocumentHistoryDao {
    @Query("SELECT * FROM document_history ORDER BY generatedAt DESC")
    fun observeAll(): Flow<List<DocumentHistoryEntity>>

    @Query("SELECT * FROM document_history ORDER BY id ASC")
    suspend fun getAll(): List<DocumentHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(history: DocumentHistoryEntity): Long

    @Delete
    suspend fun delete(history: DocumentHistoryEntity)

    @Query("DELETE FROM document_history")
    suspend fun deleteAll()
}

@Dao
interface UserDao {
    @Query("SELECT * FROM users ORDER BY id ASC")
    fun observeAll(): Flow<List<UserEntity>>

    @Query("SELECT * FROM users ORDER BY id ASC")
    suspend fun getAll(): List<UserEntity>

    @Query("SELECT * FROM users WHERE assignedSchoolId = :schoolId ORDER BY id ASC")
    fun observeBySchool(schoolId: Long): Flow<List<UserEntity>>

    @Query("SELECT * FROM users WHERE LOWER(username) = LOWER(:username) LIMIT 1")
    suspend fun findByUsername(username: String): UserEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(user: UserEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(users: List<UserEntity>)

    @Update
    suspend fun update(user: UserEntity)

    @Delete
    suspend fun delete(user: UserEntity)

    @Query("DELETE FROM users")
    suspend fun deleteAll()
}

@Dao
interface AuditLogDao {
    @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC LIMIT 500")
    fun observeRecent(): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audit_logs ORDER BY id ASC")
    suspend fun getAll(): List<AuditLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: AuditLogEntity): Long

    @Query("DELETE FROM audit_logs")
    suspend fun deleteAll()
}
