package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.db.DocumentHistoryEntity
import com.example.data.db.MonthlyBillEntity
import com.example.documents.DocumentExportManager
import com.example.documents.GeneratedFileResult
import com.example.documents.OfficialDocumentType
import com.example.domain.CheckSeverity
import com.example.ui.theme.ErrorContainerLight
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.SuccessContainerLight
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainerLight
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DocumentsAndVerifyScreen(
    contextState: ActiveBillContext,
    lastGenerated: GeneratedFileResult?,
    onApproveVerification: (String) -> Unit,
    onGenerateDoc: (OfficialDocumentType, String, (GeneratedFileResult) -> Unit) -> Unit,
    onGenerateAllZip: ((File) -> Unit) -> Unit,
    onSaveToDevice: (File) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val bill = contextState.bill
    val report = contextState.verification
    var showApproveDialog by remember { mutableStateOf(false) }

    val canGenerate = report != null && (report.isCompletelyClean || bill?.discrepancyApproved == true)
    val billLabel = "${bill?.billMonth ?: ""} ${bill?.billYear ?: ""}"

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Compulsory Officer Verification Engine Panel
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("Compulsory Officer Verification", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = if (canGenerate) "Verified & ready for official PDF/Excel generation"
                                    else "Review discrepancies & approve before official export",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    report?.checks?.forEach { check ->
                        val (bg, fg, icon) = when (check.severity) {
                            CheckSeverity.PASS -> Triple(SuccessContainerLight, SuccessEmerald, Icons.Filled.CheckCircle)
                            CheckSeverity.WARNING -> Triple(WarningContainerLight, WarningAmber, Icons.Filled.Warning)
                            CheckSeverity.ERROR -> Triple(ErrorContainerLight, ErrorCrimson, Icons.Filled.Error)
                        }
                        Surface(
                            color = bg,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(icon, contentDescription = check.severity.name, tint = fg, modifier = Modifier.size(18.dp))
                                Column {
                                    Text(check.title, style = MaterialTheme.typography.labelLarge, color = fg)
                                    Text(check.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }

                    if (bill?.verifiedBy?.isNotBlank() == true) {
                        Text(
                            text = "Last Approved By: ${bill.verifiedBy}" +
                                if (bill.discrepancyNotes.isNotBlank()) " — Note: ${bill.discrepancyNotes}" else "",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMono,
                            color = SuccessEmerald
                        )
                    }

                    Button(
                        onClick = { showApproveDialog = true },
                        modifier = Modifier.fillMaxWidth().testTag("approve_verification_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (canGenerate) SuccessEmerald else MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null)
                        Spacer(Modifier.padding(4.dp))
                        Text(
                            if (report?.hasIssues == true) "Review & Approve Discrepancies (Audit Logged)"
                            else "Record Officer Verification Sign-Off"
                        )
                    }
                }
            }
        }

        // 2. Last Generated File Action Bar (Download, WhatsApp, Share, Email, Print)
        if (lastGenerated != null && lastGenerated.file.exists()) {
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Ready to Download, Share or Print", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text(lastGenerated.file.name, style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMono)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onSaveToDevice(lastGenerated.file) },
                                modifier = Modifier.weight(1f).testTag("download_last_file_button"),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = "Save", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.padding(2.dp))
                                Text("Save", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = { DocumentExportManager.shareFile(context, lastGenerated.file, targetWhatsApp = true) },
                                modifier = Modifier.weight(1f).testTag("whatsapp_last_file_button"),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = "WhatsApp", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.padding(2.dp))
                                Text("WhatsApp", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = { DocumentExportManager.emailFile(context, lastGenerated.file, billLabel) },
                                modifier = Modifier.weight(1f).testTag("email_last_file_button"),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Filled.Email, contentDescription = "Email", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.padding(2.dp))
                                Text("Email", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = { DocumentExportManager.shareFile(context, lastGenerated.file, targetWhatsApp = false) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.padding(2.dp))
                                Text("Android Share")
                            }
                            if (lastGenerated.format == "PDF") {
                                Button(
                                    onClick = { DocumentExportManager.printPdf(context, lastGenerated.file, lastGenerated.file.name) },
                                    modifier = Modifier.weight(1f).testTag("print_last_pdf_button")
                                ) {
                                    Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.padding(2.dp))
                                    Text("Print A4")
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Complete All-7 ZIP Package Export
        item {
            Button(
                enabled = canGenerate,
                onClick = { onGenerateAllZip { zip -> onSaveToDevice(zip) } },
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("generate_all_zip_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Filled.FolderZip, contentDescription = null)
                Spacer(Modifier.padding(4.dp))
                Text("Download All 7 Documents as ZIP (PDF + Excel)")
            }
        }

        item {
            Text(
                text = "Official Master Templates (Exact TGMREIS Formats)",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // 4. All 7 Official Government Document Cards
        items(OfficialDocumentType.entries) { docType ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().testTag("doc_card_${docType.code}")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(docType.displayName, style = MaterialTheme.typography.titleSmall)
                    Text(docType.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            enabled = canGenerate,
                            onClick = { onGenerateDoc(docType, "PDF") {} },
                            modifier = Modifier.weight(1f).testTag("gen_pdf_${docType.code}"),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.padding(3.dp))
                            Text("PDF (A4)")
                        }
                        OutlinedButton(
                            enabled = canGenerate,
                            onClick = { onGenerateDoc(docType, "XLSX") {} },
                            modifier = Modifier.weight(1f).testTag("gen_xlsx_${docType.code}"),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.padding(3.dp))
                            Text("Excel (.xlsx)")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TextButton(
                            enabled = canGenerate,
                            onClick = {
                                onGenerateDoc(docType, "PDF") { res ->
                                    DocumentExportManager.shareFile(context, res.file, targetWhatsApp = true)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("WhatsApp PDF") }
                        TextButton(
                            enabled = canGenerate,
                            onClick = {
                                onGenerateDoc(docType, "XLSX") { res ->
                                    DocumentExportManager.shareFile(context, res.file, targetWhatsApp = true)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("WhatsApp Excel") }
                        TextButton(
                            enabled = canGenerate,
                            onClick = {
                                onGenerateDoc(docType, "PDF") { res ->
                                    DocumentExportManager.printPdf(context, res.file, docType.displayName)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Print") }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showApproveDialog) {
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showApproveDialog = false },
            title = { Text("Officer / Operator Verification Sign-Off") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (report?.hasIssues == true) {
                            "Verification detected ${report.errorCount} error(s) and ${report.warningCount} warning(s). Source figures will NOT be auto-altered. Enter your officer review note to approve generation."
                        } else {
                            "All automated consistency checks passed. Record verification approval in the audit trail?"
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Verification / Discrepancy Approval Notes") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onApproveVerification(notes.ifBlank { "Verified & approved for official document export" })
                        showApproveDialog = false
                    },
                    modifier = Modifier.testTag("confirm_approve_verification_button")
                ) { Text("Approve & Unlock") }
            },
            dismissButton = { TextButton(onClick = { showApproveDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun PreviousBillsScreen(
    bills: List<MonthlyBillEntity>,
    activeBillId: Long,
    history: List<DocumentHistoryEntity>,
    onSelectBill: (Long) -> Unit,
    onOpenBillEntry: () -> Unit,
    onSaveFile: (File) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val dateFmt = remember { SimpleDateFormat("dd-MM-yyyy HH:mm", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Saved Monthly & Daily Bills (${bills.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        items(bills, key = { it.id }) { b ->
            val selected = b.id == activeBillId
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    else MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(
                    if (selected) 2.dp else 1.dp,
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onSelectBill(b.id)
                        onOpenBillEntry()
                    }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${b.billMonth} ${b.billYear} • ${b.billType}", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "FY ${b.financialYear} • Indent ${b.indentNumber} • Status: ${b.status}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (selected) "ACTIVE" else "OPEN",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        item {
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Text("Generated Document History (${history.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }

        if (history.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                ) {
                    Text(
                        "No documents exported yet. Open 'Verify & Generate Docs' to create official PDF, Excel, or ZIP packages.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(history, key = { it.id }) { h ->
                val file = File(h.filePath)
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${h.documentType} (${h.format})", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${h.billMonth} ${h.billYear} • By ${h.generatedBy} • ${dateFmt.format(Date(h.generatedAt))}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(h.fileName, style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMono)
                            }
                            if (file.exists()) {
                                Row {
                                    IconButton(onClick = { onSaveFile(file) }) {
                                        Icon(Icons.Filled.Download, contentDescription = "Save Document")
                                    }
                                    IconButton(onClick = { DocumentExportManager.shareFile(context, file) }) {
                                        Icon(Icons.Filled.Share, contentDescription = "Share Document")
                                    }
                                    if (h.format == "PDF") {
                                        IconButton(onClick = { DocumentExportManager.printPdf(context, file, h.documentType) }) {
                                            Icon(Icons.Filled.Print, contentDescription = "Print PDF")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
