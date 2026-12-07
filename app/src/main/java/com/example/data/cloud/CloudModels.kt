package com.example.data.cloud

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val deskRole: String = "ADMIN",
    val schoolName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudBillRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val localBillId: Long = 0L,
    val billType: String = "DIET",
    val financialYear: String = "",
    val billMonth: String = "",
    val billYear: Int = 2026,
    val status: String = "DRAFT",
    val grossTotal: String = "0",
    val itTotal: String = "0",
    val netTotal: String = "0",
    val advanceTotal: String = "0",
    val pmuTotal: String = "0",
    val entryCount: Int = 0,
    val pmuItemCount: Int = 0,
    val verifiedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudVendorRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val localVendorId: Long = 0L,
    val vendorName: String = "",
    val accountNumber: String = "",
    val ifscCode: String = "",
    val bankName: String = "",
    val branchName: String = "",
    val panNumber: String = "",
    val defaultItPercent: String = "1",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudBackupSnapshot(
    @DocumentId val id: String = "",
    val userId: String = "",
    val label: String = "",
    val schoolName: String = "",
    val billCount: Int = 0,
    val vendorCount: Int = 0,
    val payloadJson: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudAuditEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val actorEmail: String = "",
    val deskRole: String = "ADMIN",
    val action: String = "",
    val entityType: String = "",
    val entityId: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudSchoolRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val localSchoolId: Long = 0L,
    val name: String = "",
    val shortName: String = "",
    val district: String = "",
    val category: String = "",
    val financialYear: String = "2026-27",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudDeskUserRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val localUserId: Long = 0L,
    val username: String = "",
    val fullName: String = "",
    val role: String = "OPERATOR",
    val assignedSchoolId: Long = 1L,
    val assignedSchoolName: String = "",
    val assignedDistrict: String = "",
    val designation: String = "",
    val phoneOrEmail: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface CloudSyncState {
    data object Idle : CloudSyncState
    data object Syncing : CloudSyncState
    data class Synced(
        val syncedBillCount: Int,
        val syncedVendorCount: Int,
        val backupCount: Int
    ) : CloudSyncState
    data class Error(val message: String) : CloudSyncState
}
