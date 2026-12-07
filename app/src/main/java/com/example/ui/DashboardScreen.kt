package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.unit.dp
import com.example.data.cloud.CloudSyncState
import com.example.data.db.MonthlyBillEntity
import com.example.data.db.SchoolEntity
import com.example.domain.IndianNumberToWords
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.SuccessContainerLight
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainerLight

private data class DashboardModuleTile(
    val number: Int,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tag: String,
    val destination: FmsDestination
)

@Composable
fun DashboardScreen(
    contextState: ActiveBillContext,
    schools: List<SchoolEntity>,
    activeSchoolId: Long,
    allBills: List<MonthlyBillEntity>,
    vendorCount: Int,
    userCount: Int,
    docHistoryCount: Int,
    activeDeskUserName: String,
    userEmail: String,
    cloudSyncState: CloudSyncState,
    onSyncNow: () -> Unit,
    onConnectGoogleCloud: () -> Unit,
    onSelectSchool: (Long) -> Unit,
    onNavigate: (FmsDestination) -> Unit,
    onSelectBill: (Long) -> Unit
) {
    val tactile = LocalTactileFeedback.current
    val bill = contextState.bill
    val school = contextState.school
    val summary = contextState.summary
    val report = contextState.verification

    fun navigateWithSound(dest: FmsDestination) {
        tactile?.playTap()
        onNavigate(dest)
    }

    val modules = listOf(
        DashboardModuleTile(1, "New Financial Entry", "Single entry for Diet & Bills", Icons.Filled.AddCircle, "tile_new_entry", FmsDestination.FinancialEntry),
        DashboardModuleTile(2, "PMU Bill Management", "Add/Delete rows & auto discounts", Icons.Filled.Inventory2, "tile_pmu_bill", FmsDestination.PmuKirana),
        DashboardModuleTile(3, "Kirana Bill Entry", "NACOF stock & rate master", Icons.Filled.ReceiptLong, "tile_kirana_entry", FmsDestination.PmuKirana),
        DashboardModuleTile(4, "Diet Bill Management", "Monthly vendors, IT & GST", Icons.Filled.Restaurant, "tile_diet_bill", FmsDestination.FinancialEntry),
        DashboardModuleTile(5, "Vendor Management", "$vendorCount registered vendors", Icons.Filled.Storefront, "tile_vendors", FmsDestination.Vendors),
        DashboardModuleTile(6, "Bank Details Master", "Text-locked A/C, IFSC & PAN", Icons.Filled.AccountBalance, "tile_bank_details", FmsDestination.Vendors),
        DashboardModuleTile(7, "Automatic Calculations", "Indian words, IT 1%/2% & MRP", Icons.Filled.Calculate, "tile_calculations", FmsDestination.Reports),
        DashboardModuleTile(8, "Generate Govt Docs", "All 7 exact official templates", Icons.Filled.Description, "tile_generate_docs", FmsDestination.Documents),
        DashboardModuleTile(9, "PDF Export", "Black & white selectable A4", Icons.Filled.PictureAsPdf, "tile_pdf_export", FmsDestination.Documents),
        DashboardModuleTile(10, "Excel Export", "Formulas, protection & A4 print", Icons.Filled.TableChart, "tile_excel_export", FmsDestination.Documents),
        DashboardModuleTile(11, "Share Documents", "WhatsApp, Email, ZIP & Print", Icons.Filled.Share, "tile_share_docs", FmsDestination.Documents),
        DashboardModuleTile(12, "Previous Bills", "${allBills.size} bills • $docHistoryCount exports", Icons.Filled.History, "tile_prev_bills", FmsDestination.PreviousBills),
        DashboardModuleTile(13, "Monthly Reports", "Consolidated financial overview", Icons.Filled.Assessment, "tile_reports", FmsDestination.Reports),
        DashboardModuleTile(14, "Backup and Restore", "Firebase Cloud & local JSON", Icons.Filled.Backup, "tile_backup", FmsDestination.BackupRestore),
        DashboardModuleTile(15, "Schools, Users & Admin", "${schools.size} school(s) • $userCount username(s)", Icons.Filled.Settings, "tile_settings", FmsDestination.Settings)
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Executive Official Header Banner (Pure White Theme)
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = school?.shortName ?: "TGMREIS INSTITUTION",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "District: ${school?.district ?: "NIZAMABAD"} • FY ${bill?.financialYear ?: "2026-27"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier
                                    .clickable { navigateWithSound(FmsDestination.PreviousBills) }
                                    .testTag("active_month_badge")
                            ) {
                                Text(
                                    text = "${bill?.billMonth ?: "NOVEMBER"} ${bill?.billYear ?: 2026}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }

                        if (schools.size > 1) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                schools.forEach { sc ->
                                    val selected = sc.id == activeSchoolId
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier
                                            .clickable {
                                                tactile?.playTap()
                                                onSelectSchool(sc.id)
                                            }
                                            .testTag("dash_school_${sc.id}")
                                    ) {
                                        Text(
                                            text = sc.shortName,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Primary KPI Strip
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HeroKpiBox(
                                label = "Diet Gross",
                                value = "₹${IndianNumberToWords.formatIndianRupeesCompact(summary.totalGross)}",
                                modifier = Modifier.weight(1f)
                            )
                            HeroKpiBox(
                                label = "IT Deducted",
                                value = "₹${IndianNumberToWords.formatIndianRupeesCompact(summary.totalItDeduction)}",
                                modifier = Modifier.weight(1f)
                            )
                            HeroKpiBox(
                                label = "Net Payable",
                                value = "₹${IndianNumberToWords.formatIndianRupeesCompact(summary.totalNetPayable)}",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HeroKpiBox(
                                label = "Advance Receipt",
                                value = "₹${IndianNumberToWords.formatIndianRupeesCompact(summary.totalAdvance)}",
                                modifier = Modifier.weight(1f)
                            )
                            HeroKpiBox(
                                label = "PMU / NACOF (${summary.pmuItemCount})",
                                value = "₹${IndianNumberToWords.formatStandardDecimal(summary.pmuTotalAmount)}",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Gross in Words: ${summary.grossInWords}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }

        // Compulsory Verification Status Strip
        if (report != null) {
            item {
                val isOk = report.isCompletelyClean || bill?.discrepancyApproved == true
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { navigateWithSound(FmsDestination.Documents) }
                        .testTag("verification_status_card"),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isOk) SuccessContainerLight else WarningContainerLight
                    ),
                    border = BorderStroke(1.dp, if (isOk) SuccessEmerald.copy(alpha = 0.4f) else WarningAmber.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = if (isOk) Icons.Filled.Verified else Icons.Filled.Warning,
                            contentDescription = "Verification Status",
                            tint = if (isOk) SuccessEmerald else WarningAmber,
                            modifier = Modifier.size(26.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isOk) "Officer Verification Ready (${report.passCount}/${report.checks.size} Passed)"
                                else "Verification Attention: ${report.errorCount} Error(s), ${report.warningCount} Warning(s)",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isOk) SuccessEmerald else WarningAmber
                            )
                            Text(
                                text = "Tap to inspect compulsory checks and generate all 7 official PDF & Excel documents.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Icon(
                            imageVector = Icons.Filled.FolderCopy,
                            contentDescription = "Open Documents",
                            tint = if (isOk) SuccessEmerald else WarningAmber
                        )
                    }
                }
            }
        }

        // Local Desk Database & Optional Google Cloud Backup Card
        item {
            val isCloudConnected = userEmail.isNotBlank()
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("cloud_sync_card"),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!isCloudConnected) {
                        Icon(
                            imageVector = Icons.Filled.CloudSync,
                            contentDescription = "Local Database Active",
                            tint = SuccessEmerald,
                            modifier = Modifier.size(26.dp)
                        )
                    } else {
                        when (cloudSyncState) {
                            is CloudSyncState.Syncing -> CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.5.dp
                            )
                            is CloudSyncState.Error -> Icon(
                                imageVector = Icons.Filled.CloudOff,
                                contentDescription = "Cloud sync issue",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(26.dp)
                            )
                            is CloudSyncState.Synced -> Icon(
                                imageVector = Icons.Filled.CloudDone,
                                contentDescription = "Firebase Cloud Synced",
                                tint = SuccessEmerald,
                                modifier = Modifier.size(26.dp)
                            )
                            CloudSyncState.Idle -> Icon(
                                imageVector = Icons.Filled.CloudSync,
                                contentDescription = "Firebase Cloud Ready",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (!isCloudConnected) {
                                "Desk Active: @$activeDeskUserName"
                            } else {
                                when (cloudSyncState) {
                                    is CloudSyncState.Syncing -> "Syncing with Firebase Firestore..."
                                    is CloudSyncState.Synced -> "Cloud Synced (${cloudSyncState.syncedBillCount} Bills • ${cloudSyncState.syncedVendorCount} Vendors)"
                                    is CloudSyncState.Error -> "Cloud Sync Attention"
                                    CloudSyncState.Idle -> "Firebase Cloud Connected"
                                }
                            },
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (!isCloudConnected) {
                                "Local SQLite & AI Scanner ready. Optional: tap Sync to link Google Cloud Backup."
                            } else {
                                when (cloudSyncState) {
                                    is CloudSyncState.Error -> cloudSyncState.message
                                    else -> "Desk: @$activeDeskUserName • Cloud: $userEmail"
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            tactile?.playTap()
                            if (isCloudConnected) onSyncNow() else onConnectGoogleCloud()
                        },
                        enabled = !isCloudConnected || cloudSyncState !is CloudSyncState.Syncing,
                        modifier = Modifier.testTag("sync_now_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Sync,
                            contentDescription = if (isCloudConnected) "Sync Now" else "Connect Optional Cloud Sync",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // AI Voice Dictation & Bill Photo Scanner Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { navigateWithSound(FmsDestination.AiAutoFill) }
                    .testTag("ai_scanner_dashboard_card"),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = "AI Auto-Fill",
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "AI Voice & Paper Bill Auto-Fill",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Scan any paper bill or speak items to auto-fill directly into editable Commodity Codes & Diet bills.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { navigateWithSound(FmsDestination.AiAutoFill) },
                            modifier = Modifier.weight(1f).testTag("dash_ai_voice_btn")
                        ) {
                            Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Speak Data")
                        }
                        OutlinedButton(
                            onClick = { navigateWithSound(FmsDestination.PmuKirana) },
                            modifier = Modifier.weight(1f).testTag("dash_ai_scan_btn")
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Scan Paper")
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "FMS Modules (15 Integrated Operations)",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        // 2-column responsive grid of all 15 modules
        val rows = modules.chunked(2)
        items(rows.size) { rowIndex ->
            val pair = rows[rowIndex]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { tile ->
                    ModuleCard(
                        tile = tile,
                        onClick = { navigateWithSound(tile.destination) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun HeroKpiBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ModuleCard(
    tile: DashboardModuleTile,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag(tile.tag),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = tile.icon,
                            contentDescription = tile.title,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Text(
                    text = tile.number.toString().padStart(2, '0'),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMono,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = tile.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = tile.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
