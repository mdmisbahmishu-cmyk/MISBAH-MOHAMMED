package com.example.data.cloud

import android.content.Context
import com.example.R
import com.example.data.db.MonthlyBillEntity
import com.example.data.db.SchoolEntity
import com.example.data.db.UserEntity
import com.example.data.db.VendorEntity
import com.example.domain.BillFinancialSummary
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CloudSyncRepository(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    companion object {
        private val ALLOWED_ROLES = setOf("ADMIN", "OPERATOR", "OFFICER")
        private val ALLOWED_AUDIT_ROLES = setOf("ADMIN", "OPERATOR", "OFFICER", "SYSTEM")
        private val ALLOWED_BILL_TYPES = setOf("DIET", "PMU_KIRANA", "CONSOLIDATED")
        private val ALLOWED_BILL_STATUSES = setOf("DRAFT", "VERIFIED", "APPROVED")

        fun create(context: Context): CloudSyncRepository {
            val databaseId = context.getString(R.string.firestore_database_id)
            val firestore = FirebaseFirestore.getInstance(databaseId)
            return CloudSyncRepository(firestore = firestore)
        }
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Google Sign-In required for Cloud Firestore access.")

    private fun userDoc(uid: String) = firestore.collection("users").document(uid)
    private fun billsCol(uid: String) = userDoc(uid).collection("bills")
    private fun vendorsCol(uid: String) = userDoc(uid).collection("vendors")
    private fun backupsCol(uid: String) = userDoc(uid).collection("backups")
    private fun auditsCol(uid: String) = userDoc(uid).collection("audit_logs")
    private fun schoolsCol(uid: String) = userDoc(uid).collection("schools")
    private fun deskUsersCol(uid: String) = userDoc(uid).collection("desk_users")

    fun observeUserProfile(): Flow<CloudUserProfile?> {
        val uid = requireUserId()
        return userDoc(uid).snapshots().map { snapshot ->
            if (!snapshot.exists()) null
            else snapshot.toObject(CloudUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
    }

    fun observeCloudBills(): Flow<List<CloudBillRecord>> {
        val uid = requireUserId()
        return billsCol(uid)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { querySnapshot ->
                querySnapshot.documents.mapNotNull { doc ->
                    doc.toObject(CloudBillRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
            }
    }

    fun observeCloudVendors(): Flow<List<CloudVendorRecord>> {
        val uid = requireUserId()
        return vendorsCol(uid)
            .orderBy("vendorName", Query.Direction.ASCENDING)
            .snapshots()
            .map { querySnapshot ->
                querySnapshot.documents.mapNotNull { doc ->
                    doc.toObject(CloudVendorRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
            }
    }

    fun observeCloudBackups(): Flow<List<CloudBackupSnapshot>> {
        val uid = requireUserId()
        return backupsCol(uid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { querySnapshot ->
                querySnapshot.documents.mapNotNull { doc ->
                    doc.toObject(CloudBackupSnapshot::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
            }
    }

    suspend fun upsertUserProfile(
        email: String,
        displayName: String,
        deskRole: String,
        schoolName: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        val cleanRole = deskRole.uppercase().takeIf { it in ALLOWED_ROLES } ?: "ADMIN"
        val cleanName = displayName.trim().ifBlank { email.substringBefore("@").ifBlank { "TGMREIS Officer" } }.take(120)
        val cleanEmail = email.trim().take(254)
        val cleanSchool = schoolName.trim().take(180)

        return try {
            val ref = userDoc(uid)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val createMap = mapOf<String, Any>(
                    "uid" to uid,
                    "email" to cleanEmail,
                    "displayName" to cleanName,
                    "deskRole" to cleanRole,
                    "schoolName" to cleanSchool,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(createMap).await()
            } else {
                val updateMap = mapOf<String, Any>(
                    "email" to cleanEmail,
                    "displayName" to cleanName,
                    "deskRole" to cleanRole,
                    "schoolName" to cleanSchool,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(updateMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncBill(bill: MonthlyBillEntity, summary: BillFinancialSummary): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (bill.id < 1L) return Result.success(Unit)
        val docId = "bill_${bill.id}"
        val path = "users/$uid/bills/$docId"

        val safeType = bill.billType.takeIf { it in ALLOWED_BILL_TYPES } ?: "DIET"
        val safeStatus = bill.status.takeIf { it in ALLOWED_BILL_STATUSES } ?: "DRAFT"
        val safeYear = bill.billYear.coerceIn(2000, 2100)
        val safeFy = bill.financialYear.trim().ifBlank { "2026-27" }.take(20)
        val safeMonth = bill.billMonth.trim().ifBlank { "NOVEMBER" }.take(20)

        return try {
            val ref = billsCol(uid).document(docId)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val createMap = mapOf<String, Any>(
                    "userId" to uid,
                    "localBillId" to bill.id,
                    "billType" to safeType,
                    "financialYear" to safeFy,
                    "billMonth" to safeMonth,
                    "billYear" to safeYear,
                    "status" to safeStatus,
                    "grossTotal" to summary.totalGross.toPlainString().take(32),
                    "itTotal" to summary.totalItDeduction.toPlainString().take(32),
                    "netTotal" to summary.totalNetPayable.toPlainString().take(32),
                    "advanceTotal" to summary.totalAdvance.toPlainString().take(32),
                    "pmuTotal" to summary.pmuTotalAmount.toPlainString().take(32),
                    "entryCount" to summary.vendorCount.coerceIn(0, 5000),
                    "pmuItemCount" to summary.pmuItemCount.coerceIn(0, 5000),
                    "verifiedBy" to bill.verifiedBy.trim().take(120),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(createMap).await()
            } else {
                val updateMap = mapOf<String, Any>(
                    "billType" to safeType,
                    "financialYear" to safeFy,
                    "billMonth" to safeMonth,
                    "billYear" to safeYear,
                    "status" to safeStatus,
                    "grossTotal" to summary.totalGross.toPlainString().take(32),
                    "itTotal" to summary.totalItDeduction.toPlainString().take(32),
                    "netTotal" to summary.totalNetPayable.toPlainString().take(32),
                    "advanceTotal" to summary.totalAdvance.toPlainString().take(32),
                    "pmuTotal" to summary.pmuTotalAmount.toPlainString().take(32),
                    "entryCount" to summary.vendorCount.coerceIn(0, 5000),
                    "pmuItemCount" to summary.pmuItemCount.coerceIn(0, 5000),
                    "verifiedBy" to bill.verifiedBy.trim().take(120),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(updateMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncVendor(vendor: VendorEntity): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (vendor.id < 1L) return Result.success(Unit)
        val docId = "vendor_${vendor.id}"
        val path = "users/$uid/vendors/$docId"

        val safeName = vendor.vendorName.trim().ifBlank { "Vendor ${vendor.id}" }.take(160)
        val safeIt = vendor.defaultItPercent.trim().ifBlank { "1" }.take(10)

        return try {
            val ref = vendorsCol(uid).document(docId)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val createMap = mapOf<String, Any>(
                    "userId" to uid,
                    "localVendorId" to vendor.id,
                    "vendorName" to safeName,
                    "accountNumber" to vendor.accountNumber.trim().take(40),
                    "ifscCode" to vendor.ifscCode.trim().uppercase().take(20),
                    "bankName" to vendor.bankName.trim().uppercase().take(100),
                    "branchName" to vendor.branchName.trim().uppercase().take(100),
                    "panNumber" to vendor.panNumber.trim().uppercase().take(20),
                    "defaultItPercent" to safeIt,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(createMap).await()
            } else {
                val updateMap = mapOf<String, Any>(
                    "vendorName" to safeName,
                    "accountNumber" to vendor.accountNumber.trim().take(40),
                    "ifscCode" to vendor.ifscCode.trim().uppercase().take(20),
                    "bankName" to vendor.bankName.trim().uppercase().take(100),
                    "branchName" to vendor.branchName.trim().uppercase().take(100),
                    "panNumber" to vendor.panNumber.trim().uppercase().take(20),
                    "defaultItPercent" to safeIt,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(updateMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudVendor(localVendorId: Long): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (localVendorId < 1L) return Result.success(Unit)
        val docId = "vendor_$localVendorId"
        val path = "users/$uid/vendors/$docId"
        return try {
            vendorsCol(uid).document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveCloudBackupSnapshot(
        label: String,
        schoolName: String,
        billCount: Int,
        vendorCount: Int,
        payloadJson: String
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (payloadJson.length > 900_000) {
            return Result.failure(IllegalArgumentException("Backup exceeds 900 KB Firestore document size limit. Use local JSON export."))
        }
        val docId = "snap_${System.currentTimeMillis()}"
        val path = "users/$uid/backups/$docId"
        return try {
            val createMap = mapOf<String, Any>(
                "userId" to uid,
                "label" to label.trim().ifBlank { "TGMREIS Cloud Backup" }.take(120),
                "schoolName" to schoolName.trim().ifBlank { "TGMREIS Institution" }.take(180),
                "billCount" to billCount.coerceIn(0, 10000),
                "vendorCount" to vendorCount.coerceIn(0, 10000),
                "payloadJson" to payloadJson,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            backupsCol(uid).document(docId).set(createMap).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudBackupSnapshot(backupId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/backups/$backupId"
        return try {
            backupsCol(uid).document(backupId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun appendCloudAudit(
        actorEmail: String,
        deskRole: String,
        action: String,
        entityType: String,
        entityId: String,
        details: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = auditsCol(uid).document()
        val path = "users/$uid/audit_logs/${docRef.id}"
        val safeRole = deskRole.uppercase().takeIf { it in ALLOWED_AUDIT_ROLES } ?: "SYSTEM"
        return try {
            val createMap = mapOf<String, Any>(
                "userId" to uid,
                "actorEmail" to actorEmail.trim().take(254),
                "deskRole" to safeRole,
                "action" to action.trim().ifBlank { "ACTION" }.take(60),
                "entityType" to entityType.trim().ifBlank { "ENTITY" }.take(40),
                "entityId" to entityId.trim().ifBlank { "0" }.take(64),
                "details" to details.trim().ifBlank { "Recorded" }.take(600),
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(createMap).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun syncSchool(school: SchoolEntity): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (school.id < 1L) return Result.success(Unit)
        val docId = "school_${school.id}"
        val path = "users/$uid/schools/$docId"
        val safeName = school.name.trim().ifBlank { school.shortName.trim().ifBlank { "TGMREIS School" } }.take(220)
        val safeShort = school.shortName.trim().ifBlank { safeName }.take(160)
        val safeDist = school.district.trim().uppercase().ifBlank { "HYDERABAD" }.take(80)
        val safeCat = school.category.trim().ifBlank { "Residential School & Junior College" }.take(100)
        val safeFy = school.financialYear.trim().ifBlank { "2026-27" }.take(20)

        return try {
            val ref = schoolsCol(uid).document(docId)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val createMap = mapOf<String, Any>(
                    "userId" to uid,
                    "localSchoolId" to school.id,
                    "name" to safeName,
                    "shortName" to safeShort,
                    "district" to safeDist,
                    "category" to safeCat,
                    "financialYear" to safeFy,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(createMap).await()
            } else {
                val updateMap = mapOf<String, Any>(
                    "name" to safeName,
                    "shortName" to safeShort,
                    "district" to safeDist,
                    "category" to safeCat,
                    "financialYear" to safeFy,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(updateMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudSchool(localSchoolId: Long): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (localSchoolId < 1L) return Result.success(Unit)
        val docId = "school_$localSchoolId"
        val path = "users/$uid/schools/$docId"
        return try {
            schoolsCol(uid).document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun syncDeskUser(user: UserEntity): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (user.id < 1L) return Result.success(Unit)
        val docId = "desk_user_${user.id}"
        val path = "users/$uid/desk_users/$docId"
        val cleanUsername = user.username.trim().lowercase().replace(Regex("[^a-z0-9._-]"), "_")
            .let { if (it.length < 3) it.padEnd(3, '_') else it.take(40) }
        val cleanRole = user.role.uppercase().takeIf { it in ALLOWED_ROLES } ?: "OPERATOR"
        val cleanName = user.fullName.trim().ifBlank { cleanUsername }.take(120)
        val cleanSchoolName = user.assignedSchoolName.trim().ifBlank { "TGMRSJC BALKONDA BOYS-1" }.take(180)
        val cleanDistrict = user.assignedDistrict.trim().uppercase().ifBlank { "NIZAMABAD" }.take(80)

        return try {
            val ref = deskUsersCol(uid).document(docId)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val createMap = mapOf<String, Any>(
                    "userId" to uid,
                    "localUserId" to user.id,
                    "username" to cleanUsername,
                    "fullName" to cleanName,
                    "role" to cleanRole,
                    "assignedSchoolId" to user.assignedSchoolId.coerceAtLeast(1L),
                    "assignedSchoolName" to cleanSchoolName,
                    "assignedDistrict" to cleanDistrict,
                    "designation" to user.designation.trim().take(100),
                    "phoneOrEmail" to user.phoneOrEmail.trim().take(160),
                    "active" to user.isActive,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(createMap).await()
            } else {
                val updateMap = mapOf<String, Any>(
                    "fullName" to cleanName,
                    "role" to cleanRole,
                    "assignedSchoolId" to user.assignedSchoolId.coerceAtLeast(1L),
                    "assignedSchoolName" to cleanSchoolName,
                    "assignedDistrict" to cleanDistrict,
                    "designation" to user.designation.trim().take(100),
                    "phoneOrEmail" to user.phoneOrEmail.trim().take(160),
                    "active" to user.isActive,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(updateMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudDeskUser(localUserId: Long): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (localUserId < 1L) return Result.success(Unit)
        val docId = "desk_user_$localUserId"
        val path = "users/$uid/desk_users/$docId"
        return try {
            deskUsersCol(uid).document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
