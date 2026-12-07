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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.db.BillEntryEntity
import com.example.data.db.BillType
import com.example.data.db.MonthlyBillEntity
import com.example.data.db.TaxSettingsEntity
import com.example.data.db.VendorEntity
import com.example.domain.FinancialCalculator
import com.example.domain.IndianNumberToWords
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.WarningAmber

@Composable
fun FinancialEntryScreen(
    contextState: ActiveBillContext,
    vendors: List<VendorEntity>,
    canAuthorizeBankOverride: Boolean,
    onSaveEntry: (BillEntryEntity) -> Unit,
    onDeleteEntry: (BillEntryEntity) -> Unit,
    onUpdateBillHeader: (MonthlyBillEntity) -> Unit,
    onCreateNewBill: (BillType, String, Int, String, String, String, String, String, String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val bill = contextState.bill
    val school = contextState.school
    val summary = contextState.summary
    var editingEntry by remember { mutableStateOf<BillEntryEntity?>(null) }
    var showAddEntryDialog by remember { mutableStateOf(false) }
    var showNewBillDialog by remember { mutableStateOf(false) }
    var showEditHeaderDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Active Bill Header & Metadata Card
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${bill?.billMonth ?: "NOVEMBER"} ${bill?.billYear ?: 2026} — ${bill?.billType ?: "DIET"}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${school?.shortName ?: ""} • District: ${school?.district ?: ""} • FY ${bill?.financialYear ?: ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { showEditHeaderDialog = true },
                            modifier = Modifier.testTag("edit_bill_header_button")
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit Bill Header")
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Proc Date: ${bill?.procDate ?: "-"}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMono
                        )
                        Text(
                            text = "Indent IR: ${bill?.indentNumber ?: "-"}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMono
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                editingEntry = null
                                showAddEntryDialog = true
                            },
                            modifier = Modifier.weight(1f).testTag("add_vendor_bill_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Spacer(Modifier.padding(3.dp))
                            Text("Add Vendor Bill")
                        }
                        OutlinedButton(
                            onClick = { showNewBillDialog = true },
                            modifier = Modifier.weight(1f).testTag("new_monthly_bill_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Filled.NoteAdd, contentDescription = null)
                            Spacer(Modifier.padding(3.dp))
                            Text("New Month Bill")
                        }
                    }
                }
            }
        }

        // Totals & Automatic Words Summary
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        MetricColumn("Gross Total", "₹${IndianNumberToWords.formatIndianNumber(summary.totalGross)}")
                        MetricColumn("IT Deduction", "₹${IndianNumberToWords.formatIndianRupeesCompact(summary.totalItDeduction)}")
                        MetricColumn("GST", "₹${IndianNumberToWords.formatIndianRupeesCompact(summary.totalGst)}")
                        MetricColumn("Net Payable", "₹${IndianNumberToWords.formatIndianRupeesCompact(summary.totalNetPayable)}")
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = "Gross Words: ${summary.grossInWords}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Net Words: ${summary.netInWords}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Text(
                text = "Vendor Bills (${contextState.entries.size} Beneficiaries)",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (contextState.entries.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = "No vendor bill entries recorded for this bill yet. Tap 'Add Vendor Bill' to enter a vendor invoice with automatic bank lookup.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            items(contextState.entries, key = { it.id }) { entry ->
                BillEntryCard(
                    entry = entry,
                    onEdit = {
                        editingEntry = entry
                        showAddEntryDialog = true
                    },
                    onDelete = { onDeleteEntry(entry) }
                )
            }
        }
    }

    if (showAddEntryDialog && bill != null) {
        SingleEntryFormDialog(
            bill = bill,
            existingEntry = editingEntry,
            vendors = vendors,
            taxSettings = contextState.taxSettings,
            canAuthorizeBankOverride = canAuthorizeBankOverride,
            onDismiss = { showAddEntryDialog = false },
            onSave = { entry ->
                onSaveEntry(entry)
                showAddEntryDialog = false
            }
        )
    }

    if (showNewBillDialog) {
        NewBillDialog(
            onDismiss = { showNewBillDialog = false },
            onCreate = { type, month, year, fy, procNo, procDate, indentNo, indentDate, advPurpose ->
                onCreateNewBill(type, month, year, fy, procNo, procDate, indentNo, indentDate, advPurpose)
                showNewBillDialog = false
            }
        )
    }

    if (showEditHeaderDialog && bill != null) {
        EditBillHeaderDialog(
            bill = bill,
            onDismiss = { showEditHeaderDialog = false },
            onSave = { updated ->
                onUpdateBillHeader(updated)
                showEditHeaderDialog = false
            }
        )
    }
}

@Composable
private fun MetricColumn(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun BillEntryCard(
    entry: BillEntryEntity,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("bill_entry_card_${entry.serialNo}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "#${entry.serialNo}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMono,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                    Column {
                        Text(entry.vendorName, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Inv: ${entry.invoiceNumber.ifBlank { "N/A" }} • Date: ${entry.billDate.ifBlank { "-" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_entry_${entry.serialNo}")) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit Entry")
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_entry_${entry.serialNo}")) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete Entry", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "A/C: ${entry.accountNumber}  •  IFSC: ${entry.ifscCode}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMono
                    )
                    Text(
                        text = "${entry.bankName} (${entry.branchName})  •  PAN: ${entry.panNumber.ifBlank { "NIL" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val grossText = if (entry.grossBreakdownExpression.isNotBlank()) {
                    "Gross: ₹${entry.grossAmount} (${entry.grossBreakdownExpression})"
                } else {
                    "Gross: ₹${entry.grossAmount}"
                }
                Column {
                    Text(grossText, style = MaterialTheme.typography.labelMedium, fontFamily = JetBrainsMono)
                    Text(
                        text = "IT (${entry.itPercent}%): ₹${entry.itAmount} • GST: ₹${entry.gstAmount}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Net ₹${IndianNumberToWords.formatIndianRupeesCompact(FinancialCalculator.parseDecimal(entry.netPayableAmount))}",
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = JetBrainsMono,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            imageVector = if (entry.itConfirmed) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                            contentDescription = null,
                            tint = if (entry.itConfirmed) SuccessEmerald else WarningAmber,
                            modifier = Modifier.height(14.dp)
                        )
                        Text(
                            text = if (entry.itConfirmed) "IT Confirmed" else "Confirm IT %",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (entry.itConfirmed) SuccessEmerald else WarningAmber
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SingleEntryFormDialog(
    bill: MonthlyBillEntity,
    existingEntry: BillEntryEntity?,
    vendors: List<VendorEntity>,
    taxSettings: TaxSettingsEntity,
    canAuthorizeBankOverride: Boolean,
    onDismiss: () -> Unit,
    onSave: (BillEntryEntity) -> Unit
) {
    var vendorMenuExpanded by remember { mutableStateOf(false) }
    var selectedVendorId by remember { mutableStateOf(existingEntry?.vendorId) }
    var vendorName by remember { mutableStateOf(existingEntry?.vendorName ?: "") }
    var consolidatedPartyName by remember { mutableStateOf(existingEntry?.consolidatedPartyName ?: "") }
    var bankAccountName by remember { mutableStateOf(existingEntry?.bankAccountName ?: "") }
    var accountNumber by remember { mutableStateOf(existingEntry?.accountNumber ?: "") }
    var ifscCode by remember { mutableStateOf(existingEntry?.ifscCode ?: "") }
    var bankName by remember { mutableStateOf(existingEntry?.bankName ?: "") }
    var branchName by remember { mutableStateOf(existingEntry?.branchName ?: "") }
    var panNumber by remember { mutableStateOf(existingEntry?.panNumber ?: "") }
    var unlockBankEdit by remember { mutableStateOf(existingEntry == null && selectedVendorId == null) }

    var invoiceNumber by remember { mutableStateOf(existingEntry?.invoiceNumber ?: "") }
    var billDate by remember { mutableStateOf(existingEntry?.billDate ?: bill.procDate) }
    var grossAmount by remember { mutableStateOf(existingEntry?.grossAmount ?: "") }
    var grossBreakdown by remember { mutableStateOf(existingEntry?.grossBreakdownExpression ?: "") }
    var itPercent by remember { mutableStateOf(existingEntry?.itPercent ?: "") }
    var itConfirmed by remember { mutableStateOf(existingEntry?.itConfirmed ?: false) }
    var gstAmount by remember { mutableStateOf(existingEntry?.gstAmount ?: "0.00") }
    var otherDeductions by remember { mutableStateOf(existingEntry?.otherDeductions ?: "0.00") }
    var adjustment by remember { mutableStateOf(existingEntry?.adjustmentAmount ?: "0.00") }
    var isAdvanceEntry by remember { mutableStateOf(existingEntry?.isAdvanceEntry ?: false) }
    var remarks by remember { mutableStateOf(existingEntry?.remarks ?: "") }

    val evalGross = FinancialCalculator.evaluateAdditionExpression(grossBreakdown)
        ?: FinancialCalculator.parseDecimal(grossAmount)
    val liveCalc = FinancialCalculator.calculateBillEntry(
        gross = evalGross,
        itPercent = FinancialCalculator.parseDecimal(itPercent),
        gst = FinancialCalculator.parseDecimal(gstAmount),
        otherDeductions = FinancialCalculator.parseDecimal(otherDeductions),
        adjustment = FinancialCalculator.parseDecimal(adjustment),
        settings = taxSettings
    )
    val liveWords = IndianNumberToWords.toRupeesWords(liveCalc.netPayableAmount)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existingEntry == null) "Single Financial Data Entry" else "Edit Vendor Bill Entry") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Vendor Dropdown Auto-Fill
                ExposedDropdownMenuBox(
                    expanded = vendorMenuExpanded,
                    onExpandedChange = { vendorMenuExpanded = it }
                ) {
                    OutlinedTextField(
                        value = vendorName,
                        onValueChange = { vendorName = it },
                        label = { Text("Select or Enter Vendor *") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = vendorMenuExpanded) },
                        modifier = Modifier.fillMaxWidth().menuAnchor().testTag("entry_vendor_field")
                    )
                    ExposedDropdownMenu(
                        expanded = vendorMenuExpanded,
                        onDismissRequest = { vendorMenuExpanded = false }
                    ) {
                        vendors.forEach { v ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(v.vendorName, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "A/C ${v.accountNumber} • ${v.ifscCode} • IT ${v.defaultItPercent.ifBlank { "?" }}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = JetBrainsMono
                                        )
                                    }
                                },
                                onClick = {
                                    selectedVendorId = v.id
                                    vendorName = v.vendorName
                                    consolidatedPartyName = v.consolidatedPartyName
                                    bankAccountName = v.bankAccountName
                                    accountNumber = v.accountNumber
                                    ifscCode = v.ifscCode
                                    bankName = v.bankName
                                    branchName = v.branchName
                                    panNumber = v.panNumber
                                    isAdvanceEntry = v.isPrincipalAdvanceAccount
                                    if (v.defaultItPercent.isNotBlank()) {
                                        itPercent = v.defaultItPercent
                                        itConfirmed = false // Always require explicit confirmation on entry
                                    }
                                    unlockBankEdit = false
                                    vendorMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                // Auto-filled Text-Protected Bank Details
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.height(16.dp))
                        Text("Bank Details (Text-Locked)", style = MaterialTheme.typography.labelMedium)
                    }
                    if (canAuthorizeBankOverride) {
                        TextButton(onClick = { unlockBankEdit = !unlockBankEdit }) {
                            Text(if (unlockBankEdit) "Lock Bank" else "Authorized Edit")
                        }
                    }
                }

                OutlinedTextField(
                    value = accountNumber,
                    onValueChange = { if (unlockBankEdit) accountNumber = it },
                    enabled = unlockBankEdit,
                    label = { Text("Bank Account Number (Text)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = ifscCode,
                        onValueChange = { if (unlockBankEdit) ifscCode = it.uppercase() },
                        enabled = unlockBankEdit,
                        label = { Text("IFSC Code") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = panNumber,
                        onValueChange = { if (unlockBankEdit) panNumber = it.uppercase() },
                        enabled = unlockBankEdit,
                        label = { Text("PAN Number") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = bankName,
                        onValueChange = { if (unlockBankEdit) bankName = it },
                        enabled = unlockBankEdit,
                        label = { Text("Bank Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = branchName,
                        onValueChange = { if (unlockBankEdit) branchName = it },
                        enabled = unlockBankEdit,
                        label = { Text("Branch Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = bankAccountName,
                    onValueChange = { if (unlockBankEdit) bankAccountName = it },
                    enabled = unlockBankEdit,
                    label = { Text("Account Holder Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider()

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = invoiceNumber,
                        onValueChange = { invoiceNumber = it },
                        label = { Text("Invoice No (Text)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = billDate,
                        onValueChange = { billDate = it },
                        label = { Text("Bill Date") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = grossAmount,
                    onValueChange = { grossAmount = it },
                    label = { Text("Gross Amount (Rs.) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("entry_gross_input")
                )

                OutlinedTextField(
                    value = grossBreakdown,
                    onValueChange = {
                        grossBreakdown = it
                        FinancialCalculator.evaluateAdditionExpression(it)?.let { sum ->
                            grossAmount = sum.toPlainString()
                        }
                    },
                    label = { Text("Optional Breakdown (e.g. 24420+1800+13400)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Explicit IT % Confirmation (Never silently assume 1% vs 2%)
                Text("Applicable IT Deduction % (Explicit Selection Required)", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("0", "1", "2").forEach { pct ->
                        FilterChip(
                            selected = itPercent == pct,
                            onClick = { itPercent = pct; itConfirmed = true },
                            label = { Text("$pct%") },
                            modifier = Modifier.testTag("it_chip_$pct")
                        )
                    }
                    OutlinedTextField(
                        value = itPercent,
                        onValueChange = { itPercent = it; itConfirmed = false },
                        label = { Text("Custom %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = itConfirmed, onCheckedChange = { itConfirmed = it }, modifier = Modifier.testTag("it_confirm_checkbox"))
                    Text(
                        text = "I confirm ${itPercent.ifBlank { "0" }}% IT deduction applies to this vendor.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = gstAmount,
                        onValueChange = { gstAmount = it },
                        label = { Text("GST (Separate)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = otherDeductions,
                        onValueChange = { otherDeductions = it },
                        label = { Text("Other Ded.") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Principal Advance Entry (LPG/Rice/Mutton)", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = isAdvanceEntry, onCheckedChange = { isAdvanceEntry = it })
                }

                OutlinedTextField(
                    value = remarks,
                    onValueChange = { remarks = it },
                    label = { Text("Remarks") },
                    modifier = Modifier.fillMaxWidth()
                )

                // Real-time Calculation & Words Preview
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Live Auto-Calculation",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Gross: ₹${liveCalc.grossAmount}  |  IT: ₹${liveCalc.itAmount}  |  Net: ₹${liveCalc.netPayableAmount}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMono
                        )
                        Text(
                            text = liveWords,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (vendorName.isBlank()) return@Button
                    onSave(
                        BillEntryEntity(
                            id = existingEntry?.id ?: 0L,
                            billId = bill.id,
                            serialNo = existingEntry?.serialNo ?: 0,
                            vendorId = selectedVendorId,
                            vendorName = vendorName.trim(),
                            consolidatedPartyName = consolidatedPartyName.ifBlank { vendorName.trim() },
                            bankAccountName = bankAccountName.ifBlank { vendorName.trim() },
                            accountNumber = accountNumber.trim(),
                            ifscCode = ifscCode.trim().uppercase(),
                            bankName = bankName.trim(),
                            branchName = branchName.trim(),
                            panNumber = panNumber.trim().uppercase(),
                            invoiceNumber = invoiceNumber.trim(),
                            billDate = billDate.trim(),
                            grossAmount = liveCalc.grossAmount.toPlainString(),
                            grossBreakdownExpression = grossBreakdown.trim(),
                            itPercent = itPercent.ifBlank { "0" },
                            itConfirmed = itConfirmed,
                            itAmount = liveCalc.itAmount.toPlainString(),
                            gstAmount = liveCalc.gstAmount.toPlainString(),
                            otherDeductions = liveCalc.otherDeductions.toPlainString(),
                            adjustmentAmount = liveCalc.adjustmentAmount.toPlainString(),
                            netPayableAmount = liveCalc.netPayableAmount.toPlainString(),
                            advanceAmount = if (isAdvanceEntry) liveCalc.netPayableAmount.toPlainString() else "0.00",
                            isAdvanceEntry = isAdvanceEntry,
                            remarks = remarks.trim()
                        )
                    )
                },
                modifier = Modifier.testTag("save_bill_entry_button")
            ) {
                Text("Save Entry")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun NewBillDialog(
    onDismiss: () -> Unit,
    onCreate: (BillType, String, Int, String, String, String, String, String, String) -> Unit
) {
    var billType by remember { mutableStateOf(BillType.DIET) }
    var month by remember { mutableStateOf("DECEMBER") }
    var year by remember { mutableStateOf("2026") }
    var fy by remember { mutableStateOf("2026-27") }
    var procNo by remember { mutableStateOf("") }
    var procDate by remember { mutableStateOf("05-01-2027") }
    var indentNo by remember { mutableStateOf("IR202600013001") }
    var indentDate by remember { mutableStateOf("20-12-2026") }
    var advPurpose by remember { mutableStateOf("LPG-RICE& MUTTON") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create New Monthly / Daily Bill") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BillType.entries.forEach { t ->
                        FilterChip(
                            selected = billType == t,
                            onClick = { billType = t },
                            label = { Text(t.label) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = month, onValueChange = { month = it.uppercase() }, label = { Text("Bill Month") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = year, onValueChange = { year = it }, label = { Text("Year") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = fy, onValueChange = { fy = it }, label = { Text("Financial Year") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = procNo, onValueChange = { procNo = it }, label = { Text("Proc. No") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = procDate, onValueChange = { procDate = it }, label = { Text("Proc. Date") }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = indentNo, onValueChange = { indentNo = it }, label = { Text("NACOF Indent IR") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = indentDate, onValueChange = { indentDate = it }, label = { Text("Indent Date") }, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = advPurpose, onValueChange = { advPurpose = it }, label = { Text("Advance Receipt Purpose") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = {
                onCreate(billType, month.ifBlank { "DECEMBER" }, year.toIntOrNull() ?: 2026, fy, procNo, procDate, indentNo, indentDate, advPurpose)
            }) { Text("Create Bill") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun EditBillHeaderDialog(
    bill: MonthlyBillEntity,
    onDismiss: () -> Unit,
    onSave: (MonthlyBillEntity) -> Unit
) {
    var month by remember { mutableStateOf(bill.billMonth) }
    var year by remember { mutableStateOf(bill.billYear.toString()) }
    var fy by remember { mutableStateOf(bill.financialYear) }
    var procNo by remember { mutableStateOf(bill.procNumber) }
    var procDate by remember { mutableStateOf(bill.procDate) }
    var indentNo by remember { mutableStateOf(bill.indentNumber) }
    var indentDate by remember { mutableStateOf(bill.indentDate) }
    var advPurpose by remember { mutableStateOf(bill.advancePurpose) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Active Bill Header") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = month, onValueChange = { month = it.uppercase() }, label = { Text("Month") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = year, onValueChange = { year = it }, label = { Text("Year") }, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = fy, onValueChange = { fy = it }, label = { Text("Financial Year") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = procNo, onValueChange = { procNo = it }, label = { Text("Proc. No") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = procDate, onValueChange = { procDate = it }, label = { Text("Dated") }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = indentNo, onValueChange = { indentNo = it }, label = { Text("Indent IR") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = indentDate, onValueChange = { indentDate = it }, label = { Text("Indent Date") }, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = advPurpose, onValueChange = { advPurpose = it }, label = { Text("Advance Purpose") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    bill.copy(
                        billMonth = month.uppercase(),
                        billYear = year.toIntOrNull() ?: bill.billYear,
                        financialYear = fy,
                        procNumber = procNo,
                        procDate = procDate,
                        indentNumber = indentNo,
                        indentDate = indentDate,
                        advancePurpose = advPurpose
                    )
                )
            }) { Text("Save Header") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
