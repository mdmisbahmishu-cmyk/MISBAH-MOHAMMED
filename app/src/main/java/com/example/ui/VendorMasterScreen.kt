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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.db.PmuItemMasterEntity
import com.example.data.db.VendorEntity
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainerLight

@Composable
fun VendorMasterScreen(
    vendors: List<VendorEntity>,
    rateMaster: List<PmuItemMasterEntity>,
    canAuthorizeBankChanges: Boolean,
    onSaveVendor: (VendorEntity, String) -> Unit,
    onDeleteVendor: (VendorEntity) -> Unit,
    onSaveRateMasterItem: (PmuItemMasterEntity) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }
    var editingVendor by remember { mutableStateOf<VendorEntity?>(null) }
    var showVendorDialog by remember { mutableStateOf(false) }
    var editingRateItem by remember { mutableStateOf<PmuItemMasterEntity?>(null) }
    var showRateDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Vendors & Bank (${vendors.size})") }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("PMU Rate Master (${rateMaster.size})") }
            )
        }

        if (selectedTab == 0) {
            val filtered = remember(vendors, search) {
                if (search.isBlank()) vendors
                else vendors.filter {
                    it.vendorName.contains(search, ignoreCase = true) ||
                        it.accountNumber.contains(search) ||
                        it.ifscCode.contains(search, ignoreCase = true) ||
                        it.panNumber.contains(search, ignoreCase = true)
                }
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = search,
                            onValueChange = { search = it },
                            placeholder = { Text("Search vendor, A/C, IFSC, PAN...") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { editingVendor = null; showVendorDialog = true },
                            modifier = Modifier.testTag("add_vendor_master_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Add Vendor")
                        }
                    }
                }

                items(filtered, key = { it.id }) { v ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(v.vendorName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "Holder: ${v.bankAccountName} • ${v.vendorCategory}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row {
                                    IconButton(onClick = { editingVendor = v; showVendorDialog = true }) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Edit Vendor")
                                    }
                                    IconButton(onClick = { onDeleteVendor(v) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete Vendor", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("A/C (TEXT): ${v.accountNumber}", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold)
                                    Text("IFSC: ${v.ifscCode}  •  Bank: ${v.bankName} (${v.branchName})", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMono)
                                    Text("PAN: ${v.panNumber.ifBlank { "N/A" }}  •  Default IT: ${v.defaultItPercent.ifBlank { "Prompt" }}%", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMono)
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        } else {
            val filteredItems = remember(rateMaster, search) {
                if (search.isBlank()) rateMaster
                else rateMaster.filter {
                    it.itemName.contains(search, ignoreCase = true) ||
                        it.categoryLabel.contains(search, ignoreCase = true)
                }
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = search,
                            onValueChange = { search = it },
                            placeholder = { Text("Search Category A / B / C rates...") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = { editingRateItem = null; showRateDialog = true }) {
                            Icon(Icons.Filled.Add, contentDescription = "Add Rate Item")
                        }
                    }
                }
                items(filteredItems, key = { it.id }) { m ->
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${m.itemName} (${m.unit})", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${m.categoryLabel} • ${m.rateMonth}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "MRP ₹${m.mrpRate} • Disc ${m.discountPercent}% → Final ₹${m.finalRate}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMono
                                )
                            }
                            IconButton(onClick = { editingRateItem = m; showRateDialog = true }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit Rate")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showVendorDialog) {
        VendorEditorDialog(
            existing = editingVendor,
            canAuthorizeBankChanges = canAuthorizeBankChanges,
            onDismiss = { showVendorDialog = false },
            onSave = { v, authNote ->
                onSaveVendor(v, authNote)
                showVendorDialog = false
            }
        )
    }

    if (showRateDialog) {
        RateMasterEditorDialog(
            existing = editingRateItem,
            onDismiss = { showRateDialog = false },
            onSave = { item ->
                onSaveRateMasterItem(item)
                showRateDialog = false
            }
        )
    }
}

@Composable
private fun VendorEditorDialog(
    existing: VendorEntity?,
    canAuthorizeBankChanges: Boolean,
    onDismiss: () -> Unit,
    onSave: (VendorEntity, String) -> Unit
) {
    var vendorName by remember { mutableStateOf(existing?.vendorName ?: "") }
    var partyName by remember { mutableStateOf(existing?.consolidatedPartyName ?: "") }
    var accountHolder by remember { mutableStateOf(existing?.bankAccountName ?: "") }
    var accountNumber by remember { mutableStateOf(existing?.accountNumber ?: "") }
    var ifsc by remember { mutableStateOf(existing?.ifscCode ?: "") }
    var bankName by remember { mutableStateOf(existing?.bankName ?: "") }
    var branchName by remember { mutableStateOf(existing?.branchName ?: "") }
    var pan by remember { mutableStateOf(existing?.panNumber ?: "") }
    var defaultIt by remember { mutableStateOf(existing?.defaultItPercent ?: "") }
    var category by remember { mutableStateOf(existing?.vendorCategory ?: "Diet Vendor") }
    var isPrincipalAdvance by remember { mutableStateOf(existing?.isPrincipalAdvanceAccount ?: false) }

    val bankChanged = existing != null && (
        accountNumber.trim() != existing.accountNumber ||
            ifsc.trim().uppercase() != existing.ifscCode
        )
    var bankChangeConfirmed by remember { mutableStateOf(false) }
    var authNote by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Vendor & Bank Master" else "Edit Vendor Master") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = vendorName, onValueChange = { vendorName = it }, label = { Text("Vendor Name (POA Format) *") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = partyName, onValueChange = { partyName = it }, label = { Text("Consolidated Statement Party Name") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = accountHolder, onValueChange = { accountHolder = it }, label = { Text("Bank Account Holder Name *") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = accountNumber, onValueChange = { accountNumber = it }, label = { Text("Bank Account Number (Stored as Text) *") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = ifsc, onValueChange = { ifsc = it.uppercase() }, label = { Text("IFSC Code *") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = pan, onValueChange = { pan = it.uppercase() }, label = { Text("PAN No") }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = bankName, onValueChange = { bankName = it.uppercase() }, label = { Text("Bank Name") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = branchName, onValueChange = { branchName = it.uppercase() }, label = { Text("Branch") }, modifier = Modifier.weight(1f))
                }
                Text("Default IT % (Blank = Require Prompt)", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("" to "Prompt", "0" to "0%", "1" to "1%", "2" to "2%").forEach { (v, l) ->
                        FilterChip(selected = defaultIt == v, onClick = { defaultIt = v }, label = { Text(l) })
                    }
                }
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, modifier = Modifier.fillMaxWidth())
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Principal Advance Account", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = isPrincipalAdvance, onCheckedChange = { isPrincipalAdvance = it })
                }

                if (bankChanged) {
                    Surface(
                        color = WarningContainerLight,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.Security, contentDescription = null, tint = WarningAmber)
                                Text("Authorized Bank Change Protection", style = MaterialTheme.typography.labelMedium, color = WarningAmber, fontWeight = FontWeight.Bold)
                            }
                            if (!canAuthorizeBankChanges) {
                                Text(
                                    "Only Administrator or Officer/Reviewer can authorize bank account / IFSC modifications.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            } else {
                                OutlinedTextField(
                                    value = authNote,
                                    onValueChange = { authNote = it },
                                    label = { Text("Authorization Reference / Reason *") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = bankChangeConfirmed, onCheckedChange = { bankChangeConfirmed = it })
                                    Text("Confirm authorized bank detail update (logged in audit trail)", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            val allowed = vendorName.isNotBlank() && accountNumber.isNotBlank() && ifsc.isNotBlank() &&
                (!bankChanged || (canAuthorizeBankChanges && bankChangeConfirmed && authNote.isNotBlank()))
            Button(
                enabled = allowed,
                onClick = {
                    onSave(
                        VendorEntity(
                            id = existing?.id ?: 0L,
                            vendorName = vendorName,
                            consolidatedPartyName = partyName.ifBlank { vendorName },
                            bankAccountName = accountHolder.ifBlank { vendorName },
                            accountNumber = accountNumber,
                            ifscCode = ifsc,
                            bankName = bankName,
                            branchName = branchName,
                            panNumber = pan,
                            defaultItPercent = defaultIt,
                            vendorCategory = category,
                            isPrincipalAdvanceAccount = isPrincipalAdvance
                        ),
                        authNote
                    )
                }
            ) { Text("Save Vendor") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun RateMasterEditorDialog(
    existing: PmuItemMasterEntity?,
    onDismiss: () -> Unit,
    onSave: (PmuItemMasterEntity) -> Unit
) {
    var cat by remember { mutableStateOf(existing?.categoryCode ?: "A") }
    var itemName by remember { mutableStateOf(existing?.itemName ?: "") }
    var unit by remember { mutableStateOf(existing?.unit ?: "Kg") }
    var mrp by remember { mutableStateOf(existing?.mrpRate ?: "") }
    var disc by remember { mutableStateOf(existing?.discountPercent ?: "0") }
    var month by remember { mutableStateOf(existing?.rateMonth ?: "NOVEMBER-2026") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add PMU Rate Master Item" else "Edit Rate Item") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("A" to "Cat A", "B" to "Cat B", "C" to "Cat C").forEach { (c, lbl) ->
                        FilterChip(selected = cat == c, onClick = { cat = c }, label = { Text(lbl) })
                    }
                }
                OutlinedTextField(value = itemName, onValueChange = { itemName = it }, label = { Text("Item Name") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = mrp, onValueChange = { mrp = it }, label = { Text("MRP Rate") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = disc, onValueChange = { disc = it }, label = { Text("Discount %") }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Unit") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = month, onValueChange = { month = it }, label = { Text("Rate Month") }, modifier = Modifier.weight(1f))
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (itemName.isBlank()) return@Button
                val catLabel = when (cat) {
                    "A" -> "Category A (Branded)"
                    "B" -> "Category B (DCA-Indexed)"
                    else -> "Category C (Fixed Annual)"
                }
                onSave(
                    PmuItemMasterEntity(
                        id = existing?.id ?: 0L,
                        categoryCode = cat,
                        categoryLabel = catLabel,
                        itemType = existing?.itemType ?: "PROVISIONS",
                        itemName = itemName.trim(),
                        unit = unit.trim(),
                        mrpRate = mrp.ifBlank { "0.00" },
                        discountPercent = disc.ifBlank { "0" },
                        rateMonth = month.trim()
                    )
                )
            }) { Text("Save Item") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
