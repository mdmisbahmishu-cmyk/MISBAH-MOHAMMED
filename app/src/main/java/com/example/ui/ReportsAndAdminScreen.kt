package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.material3.IconButton
import com.example.data.cloud.CloudBackupSnapshot
import com.example.data.db.AuditLogEntity
import com.example.data.db.BillEntryEntity
import com.example.data.db.MonthlyBillEntity
import com.example.data.db.PmuBillLineEntity
import com.example.data.db.SchoolEntity
import com.example.data.db.TaxSettingsEntity
import com.example.data.db.UserEntity
import com.example.data.db.UserRole
import com.example.documents.DocumentExportManager
import com.example.domain.FinancialCalculator
import com.example.domain.IndianNumberToWords
import com.example.ui.theme.JetBrainsMono
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MonthlyReportsAndCalcScreen(
    bills: List<MonthlyBillEntity>,
    allEntries: List<BillEntryEntity>,
    allPmuLines: List<PmuBillLineEntity>,
    taxSettings: TaxSettingsEntity,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var calcAmount by remember { mutableStateOf("167790") }
    var calcItPct by remember { mutableStateOf("1") }
    var calcMrp by remember { mutableStateOf("553.33") }
    var calcDisc by remember { mutableStateOf("4") }
    var calcQty by remember { mutableStateOf("20") }

    val parsedAmt = FinancialCalculator.parseDecimal(calcAmount)
    val taxCalc = FinancialCalculator.calculateBillEntry(
        gross = parsedAmt,
        itPercent = FinancialCalculator.parseDecimal(calcItPct),
        settings = taxSettings
    )
    val pmuCalc = FinancialCalculator.calculatePmuLine(
        mrp = FinancialCalculator.parseDecimal(calcMrp),
        discountPercent = FinancialCalculator.parseDecimal(calcDisc),
        quantity = FinancialCalculator.parseDecimal(calcQty)
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Automatic Financial & Indian Number-to-Words Workbench
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Automatic Calculations & Indian Words Converter", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = calcAmount,
                            onValueChange = { calcAmount = it },
                            label = { Text("Amount (Rs.)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1.4f).testTag("calc_amount_input")
                        )
                        OutlinedTextField(
                            value = calcItPct,
                            onValueChange = { calcItPct = it },
                            label = { Text("IT %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(0.6f)
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "In Words: ${IndianNumberToWords.toRupeesWords(parsedAmt)}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Indian Format: Rs. ${IndianNumberToWords.formatIndianNumber(parsedAmt)}/-  •  IT (${calcItPct}%): Rs. ${taxCalc.itAmount}  •  Net: Rs. ${taxCalc.netPayableAmount}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMono
                            )
                        }
                    }

                    HorizontalDivider()
                    Text("PMU / Kirana Discount & Rate Simulator", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = calcMrp, onValueChange = { calcMrp = it }, label = { Text("MRP") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = calcDisc, onValueChange = { calcDisc = it }, label = { Text("Disc %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = calcQty, onValueChange = { calcQty = it }, label = { Text("Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    }
                    Text(
                        text = "Discount: ₹${pmuCalc.discountAmount}  •  Rate After Disc: ₹${pmuCalc.rateAfterDiscount}  •  Total: ₹${IndianNumberToWords.formatStandardDecimal(pmuCalc.amount)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMono,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        item {
            Text("Monthly Consolidated Financial Reports (${bills.size} Periods)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }

        items(bills, key = { it.id }) { b ->
            val billEntries = allEntries.filter { it.billId == b.id }
            val billPmu = allPmuLines.filter { it.billId == b.id }
            val sum = FinancialCalculator.summarizeBill(billEntries, billPmu)
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${b.billMonth} ${b.billYear} (FY ${b.financialYear})", style = MaterialTheme.typography.titleSmall)
                        Text(b.status, style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMono, color = MaterialTheme.colorScheme.primary)
                    }
                    Text(
                        text = "Diet Gross: ₹${IndianNumberToWords.formatIndianNumber(sum.totalGross)}  •  IT: ₹${IndianNumberToWords.formatIndianRupeesCompact(sum.totalItDeduction)}  •  Net: ₹${IndianNumberToWords.formatIndianRupeesCompact(sum.totalNetPayable)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMono
                    )
                    Text(
                        text = "Advance Receipt: ₹${IndianNumberToWords.formatIndianRupeesCompact(sum.totalAdvance)}  •  PMU/NACOF (${sum.pmuItemCount} items): ₹${IndianNumberToWords.formatStandardDecimal(sum.pmuTotalAmount)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMono,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = sum.grossInWords,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
fun BackupRestoreScreen(
    canRestore: Boolean,
    isGoogleConnected: Boolean,
    billCount: Int,
    vendorCount: Int,
    cloudBackups: List<CloudBackupSnapshot>,
    onConnectGoogleCloud: () -> Unit,
    onCreateCloudBackup: (String) -> Unit,
    onRestoreCloudBackup: (CloudBackupSnapshot) -> Unit,
    onDeleteCloudBackup: (CloudBackupSnapshot) -> Unit,
    onCreateBackup: ((File) -> Unit) -> Unit,
    onSaveBackupToDevice: (File) -> Unit,
    onPickRestoreFile: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var latestBackup by remember { mutableStateOf<File?>(null) }
    var snapshotLabel by remember { mutableStateOf("") }
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Firebase Cloud Snapshot Section
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.CloudDone, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Firebase Cloud Snapshots (${cloudBackups.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = if (isGoogleConnected) {
                            "Save an encrypted cloud copy of your entire TGMREIS central database to Firebase Firestore. Restore on any signed-in device."
                        } else {
                            "Optional: Connect a Google account to sync online cloud snapshots to Firebase Firestore, or use Local JSON Backup below without Google."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!isGoogleConnected) {
                        OutlinedButton(
                            onClick = onConnectGoogleCloud,
                            modifier = Modifier.fillMaxWidth().testTag("backup_connect_google_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Filled.CloudUpload, contentDescription = null)
                            Spacer(Modifier.padding(4.dp))
                            Text("Connect Optional Google Cloud Backup")
                        }
                    } else {
                        OutlinedTextField(
                            value = snapshotLabel,
                            onValueChange = { snapshotLabel = it },
                            label = { Text("Snapshot Label (Optional)") },
                            placeholder = { Text("e.g. Nov 2026 Final Verified") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("cloud_backup_label_input")
                        )
                        Button(
                            onClick = {
                                onCreateCloudBackup(snapshotLabel)
                                snapshotLabel = ""
                            },
                            modifier = Modifier.fillMaxWidth().testTag("save_cloud_backup_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Filled.CloudUpload, contentDescription = null)
                            Spacer(Modifier.padding(4.dp))
                            Text("Save Cloud Snapshot to Firebase")
                        }
                    }
                }
            }
        }

        if (cloudBackups.isNotEmpty()) {
            items(cloudBackups, key = { it.id }) { snap ->
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(snap.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                val timeStr = snap.createdAt?.toDate()?.let { dateFmt.format(it) } ?: "Syncing timestamp..."
                                Text(
                                    text = "${snap.billCount} Bills • ${snap.vendorCount} Vendors • $timeStr",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMono,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { onDeleteCloudBackup(snap) },
                                modifier = Modifier.testTag("delete_cloud_snap_${snap.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = "Delete Cloud Snapshot",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        OutlinedButton(
                            enabled = canRestore,
                            onClick = { onRestoreCloudBackup(snap) },
                            modifier = Modifier.fillMaxWidth().testTag("restore_cloud_snap_${snap.id}"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Filled.Restore, contentDescription = null)
                            Spacer(Modifier.padding(4.dp))
                            Text(if (canRestore) "Restore This Cloud Snapshot" else "Admin Role Required to Restore")
                        }
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Backup, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Central Database Backup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "Exports all schools, vendors, text-locked bank/IFSC/PAN records, monthly bills, PMU items, rate masters, and tax rules to a portable JSON archive. Currently tracking $billCount bill(s) and $vendorCount vendor(s).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            onCreateBackup { file ->
                                latestBackup = file
                                onSaveBackupToDevice(file)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("export_backup_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Filled.CloudDownload, contentDescription = null)
                        Spacer(Modifier.padding(4.dp))
                        Text("Create & Download JSON Backup")
                    }

                    if (latestBackup != null && latestBackup!!.exists()) {
                        OutlinedButton(
                            onClick = { DocumentExportManager.shareFile(context, latestBackup!!) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null)
                            Spacer(Modifier.padding(4.dp))
                            Text("Share Backup File (${latestBackup!!.name})")
                        }
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Restore, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Text("Database Recovery / Restore", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = if (canRestore) "Select a previously exported TGMREIS_FMS JSON backup file to restore the full relational database transactionally."
                        else "Administrator login required to restore the central database.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        enabled = canRestore,
                        onClick = onPickRestoreFile,
                        modifier = Modifier.fillMaxWidth().testTag("restore_backup_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Filled.Restore, contentDescription = null)
                        Spacer(Modifier.padding(4.dp))
                        Text("Restore from JSON Backup File")
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsAdminScreen(
    schools: List<SchoolEntity>,
    activeSchoolId: Long,
    taxSettings: TaxSettingsEntity,
    users: List<UserEntity>,
    auditLogs: List<AuditLogEntity>,
    activeRole: UserRole,
    activeDeskUser: UserEntity?,
    signedInEmail: String,
    canManageUsers: Boolean,
    onSwitchDeskRole: (UserRole) -> Unit,
    onSwitchToDeskUser: (UserEntity) -> Unit,
    onSelectSchool: (Long) -> Unit,
    onRegisterSchool: (String, String, String, String, String, String) -> Unit,
    onSaveSchool: (SchoolEntity) -> Unit,
    onDeleteSchool: (SchoolEntity) -> Unit,
    onSaveTaxSettings: (TaxSettingsEntity) -> Unit,
    onRegisterUser: (String, String, UserRole, String, Long, String, String) -> Unit,
    onUpdateUser: (UserEntity, String, UserRole, String, Long, String, String) -> Unit,
    onToggleUserActive: (UserEntity) -> Unit,
    onDeleteUser: (UserEntity) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var tabIndex by remember { mutableIntStateOf(2) } // Open directly to Admin User Registration tab for fast access

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tabIndex) {
            Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("Tax Rules") })
            Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("Schools") })
            Tab(selected = tabIndex == 2, onClick = { tabIndex = 2 }, text = { Text("Users") })
            Tab(selected = tabIndex == 3, onClick = { tabIndex = 3 }, text = { Text("Audit") })
        }

        when (tabIndex) {
            0 -> TaxSettingsTab(taxSettings, onSaveTaxSettings)
            1 -> MultiSchoolRegistryTab(
                schools = schools,
                activeSchoolId = activeSchoolId,
                users = users,
                canManage = canManageUsers,
                onSelectSchool = onSelectSchool,
                onRegisterSchool = onRegisterSchool,
                onSaveSchool = onSaveSchool,
                onDeleteSchool = onDeleteSchool
            )
            2 -> AdminUsersRegistrationTab(
                schools = schools,
                activeSchoolId = activeSchoolId,
                users = users,
                activeRole = activeRole,
                activeDeskUser = activeDeskUser,
                signedInEmail = signedInEmail,
                canManageUsers = canManageUsers,
                onSwitchDeskRole = onSwitchDeskRole,
                onSwitchToDeskUser = onSwitchToDeskUser,
                onRegisterUser = onRegisterUser,
                onUpdateUser = onUpdateUser,
                onToggleActive = onToggleUserActive,
                onDeleteUser = onDeleteUser,
                onQuickRegisterSchool = onRegisterSchool
            )
            3 -> AuditTrailTab(auditLogs)
        }
    }
}

@Composable
private fun TaxSettingsTab(settings: TaxSettingsEntity, onSave: (TaxSettingsEntity) -> Unit) {
    var indIt by remember(settings) { mutableStateOf(settings.defaultIndividualItPercent) }
    var firmIt by remember(settings) { mutableStateOf(settings.defaultFirmItPercent) }
    var requireConfirm by remember(settings) { mutableStateOf(settings.requireExplicitItConfirmation) }
    var roundIt by remember(settings) { mutableStateOf(settings.roundItToNearestRupee) }
    var deductGst by remember(settings) { mutableStateOf(settings.deductGstFromNet) }
    var addGst by remember(settings) { mutableStateOf(settings.addGstToNet) }
    var includeDdo by remember(settings) { mutableStateOf(settings.includeDdoRowInPoa) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Tax & Deduction Rules", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = indIt, onValueChange = { indIt = it }, label = { Text("Individual IT %") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = firmIt, onValueChange = { firmIt = it }, label = { Text("Firm / Agency IT %") }, modifier = Modifier.weight(1f))
                    }
                    SettingToggle("Require Explicit IT % Confirmation (Never silently assume 1% vs 2%)", requireConfirm) { requireConfirm = it }
                    SettingToggle("Round IT Deduction to Nearest Rupee (HALF_UP)", roundIt) { roundIt = it }
                    SettingToggle("Deduct GST from Net Payable (Default OFF - record separately)", deductGst) { deductGst = it; if (it) addGst = false }
                    SettingToggle("Add GST to Net Payable (Default OFF - record separately)", addGst) { addGst = it; if (it) deductGst = false }
                    SettingToggle("Include Row 7 Finance Officer DDO Summary in Proceedings", includeDdo) { includeDdo = it }
                    Button(
                        onClick = {
                            onSave(
                                settings.copy(
                                    defaultIndividualItPercent = indIt,
                                    defaultFirmItPercent = firmIt,
                                    requireExplicitItConfirmation = requireConfirm,
                                    roundItToNearestRupee = roundIt,
                                    deductGstFromNet = deductGst,
                                    addGstToNet = addGst,
                                    includeDdoRowInPoa = includeDdo
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Save Tax & Deduction Settings") }
                }
            }
        }
    }
}

@Composable
private fun SchoolMasterTab(school: SchoolEntity, onSave: (SchoolEntity) -> Unit) {
    var shortName by remember(school) { mutableStateOf(school.shortName) }
    var fullName by remember(school) { mutableStateOf(school.name) }
    var district by remember(school) { mutableStateOf(school.district) }
    var fy by remember(school) { mutableStateOf(school.financialYear) }
    var read1 by remember(school) { mutableStateOf(school.readRef1) }
    var read2 by remember(school) { mutableStateOf(school.readRef2) }
    var read3 by remember(school) { mutableStateOf(school.readRef3) }
    var read4 by remember(school) { mutableStateOf(school.readRef4) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("School / College Master & GO References", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = shortName, onValueChange = { shortName = it }, label = { Text("Short Header Name") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Official Order School Name") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = district, onValueChange = { district = it.uppercase() }, label = { Text("District") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = fy, onValueChange = { fy = it }, label = { Text("Default FY") }, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = read1, onValueChange = { read1 = it }, label = { Text("Read Reference 1") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = read2, onValueChange = { read2 = it }, label = { Text("Read Reference 2") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = read3, onValueChange = { read3 = it }, label = { Text("Read Reference 3") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = read4, onValueChange = { read4 = it }, label = { Text("Read Reference 4") }, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            onSave(
                                school.copy(
                                    shortName = shortName,
                                    name = fullName,
                                    district = district,
                                    financialYear = fy,
                                    readRef1 = read1,
                                    readRef2 = read2,
                                    readRef3 = read3,
                                    readRef4 = read4
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Save School Master") }
                }
            }
        }
    }
}

@Composable
private fun UsersTab(
    users: List<UserEntity>,
    activeRole: UserRole,
    signedInEmail: String,
    canManageUsers: Boolean,
    onSwitchDeskRole: (UserRole) -> Unit,
    onAddClick: () -> Unit,
    onToggleActive: (UserEntity) -> Unit
) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Signed-in Google Account & Active Desk Role", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = signedInEmail.ifBlank { "Google Account Connected" },
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMono
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        UserRole.entries.forEach { role ->
                            FilterChip(
                                selected = activeRole == role,
                                onClick = { onSwitchDeskRole(role) },
                                label = { Text(role.name) },
                                modifier = Modifier.weight(1f).testTag("switch_role_${role.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Institutional Desk Roster", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (canManageUsers) {
                    Button(onClick = onAddClick) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.padding(2.dp))
                        Text("Add User")
                    }
                }
            }
        }
        items(users, key = { it.id }) { u ->
            Card(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(u.fullName, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "@${u.username}  •  Role: ${u.role}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMono,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = u.isActive,
                        enabled = canManageUsers,
                        onCheckedChange = { onToggleActive(u) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AuditTrailTab(logs: List<AuditLogEntity>) {
    val fmt = remember { SimpleDateFormat("dd-MM HH:mm:ss", Locale.getDefault()) }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text("Complete Edit & Approval Audit Trail (${logs.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        items(logs, key = { it.id }) { log ->
            Card(shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${log.action} • ${log.entityType}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text(fmt.format(Date(log.timestamp)), style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMono)
                    }
                    Text(log.details, style = MaterialTheme.typography.bodySmall)
                    Text("User: ${log.username} (${log.role})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun SettingToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f).padding(end = 12.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
