package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.data.db.PmuBillLineEntity
import com.example.data.db.PmuItemMasterEntity
import com.example.domain.FinancialCalculator
import com.example.domain.IndianNumberToWords
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.PortalAddGreen
import com.example.ui.theme.PortalDeleteRed
import com.example.ui.theme.PortalHeaderBlue
import com.example.ui.theme.PortalSaveBlue
import com.example.ui.theme.PortalTableBorder
import java.io.File
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

@Composable
fun PmuKiranaScreen(
    contextState: ActiveBillContext,
    rateMaster: List<PmuItemMasterEntity>,
    scanLoadingText: String?,
    onScanPaperBill: (Bitmap, (List<PmuBillLineEntity>, String, String) -> Unit) -> Unit,
    onDictateVoice: (String, (List<PmuBillLineEntity>, String, String) -> Unit) -> Unit,
    onSaveAllRows: (billId: Long, indentNo: String, indentDate: String, rows: List<PmuBillLineEntity>) -> Unit,
    onOpenOfficialDocs: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val tactile = LocalTactileFeedback.current
    val bill = contextState.bill
    val persistedLines = contextState.pmuLines

    var nextKey by remember { mutableLongStateOf(1L) }
    val draftRows = remember { mutableStateListOf<EditableCommodityRow>() }
    var selectedRowKey by remember { mutableStateOf<Long?>(null) }
    var pickerRowKey by remember { mutableStateOf<Long?>(null) }
    var hasUnsavedChanges by remember { mutableStateOf(false) }
    var indentNumber by remember(bill?.id) { mutableStateOf(bill?.indentNumber.orEmpty()) }
    var indentDate by remember(bill?.id) { mutableStateOf(bill?.indentDate.orEmpty()) }
    var localNotice by remember { mutableStateOf<String?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    // Synchronize draft table rows whenever active bill or saved lines change (unless user is mid-edit)
    LaunchedEffect(bill?.id, persistedLines) {
        if (!hasUnsavedChanges) {
            draftRows.clear()
            if (persistedLines.isEmpty()) {
                val k = nextKey++
                draftRows.add(EditableCommodityRow(localKey = k))
                selectedRowKey = k
            } else {
                persistedLines.forEach { entity ->
                    draftRows.add(EditableCommodityRow.fromEntity(entity, nextKey++))
                }
            }
            indentNumber = bill?.indentNumber.orEmpty()
            indentDate = bill?.indentDate.orEmpty()
        }
    }

    fun appendScannedRows(scanned: List<PmuBillLineEntity>, detectedIndent: String, detectedDate: String) {
        if (detectedIndent.isNotBlank()) indentNumber = detectedIndent
        if (detectedDate.isNotBlank()) indentDate = detectedDate
        // Drop single empty placeholder row before inserting scanned items
        if (draftRows.size == 1 && draftRows.first().itemName.isBlank()) {
            draftRows.clear()
        }
        scanned.forEach { entity ->
            val k = nextKey++
            draftRows.add(EditableCommodityRow.fromEntity(entity, k))
            selectedRowKey = k
        }
        hasUnsavedChanges = true
        tactile?.playSuccess()
    }

    // Camera capture for Paper Bill Scan (zero storage permissions)
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            val bmp = decodeBillBitmapFromUri(context, uri)
            if (bmp != null) {
                localNotice = null
                onScanPaperBill(bmp, ::appendScannedRows)
            } else {
                localNotice = "Could not read captured photo. Please try again."
            }
        }
        pendingCameraUri = null
    }

    fun launchCameraScan() {
        try {
            val dir = File(context.cacheDir, "shared").apply { mkdirs() }
            val photoFile = File(dir, "pmu_paper_scan_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        } catch (e: Exception) {
            localNotice = "Unable to open camera: ${e.message}"
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchCameraScan()
        else localNotice = "Camera permission denied. Tap 'Pick Photo' to scan a bill from gallery."
    }

    // Zero-permission Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val bmp = decodeBillBitmapFromUri(context, uri)
            if (bmp != null) {
                localNotice = null
                onScanPaperBill(bmp, ::appendScannedRows)
            } else {
                localNotice = "Unable to decode selected bill photo."
            }
        }
    }

    // Voice Speech Recognizer directly inside PMU Bill Entry
    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val heard = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull().orEmpty().trim()
            if (heard.isNotBlank()) {
                localNotice = null
                onDictateVoice(heard, ::appendScannedRows)
            }
        }
    }

    fun launchVoiceDictation() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale("en", "IN").toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak item name, rate, and quantity...")
        }
        try {
            voiceLauncher.launch(intent)
        } catch (_: Exception) {
            localNotice = "Voice recognizer unavailable on this device."
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchVoiceDictation()
        else localNotice = "Microphone permission denied."
    }

    // Compute live Grand Total from all editable rows
    val grandTotal: BigDecimal = draftRows.fold(BigDecimal.ZERO) { acc, row ->
        acc.add(FinancialCalculator.parseDecimal(row.amount))
    }.setScale(2, RoundingMode.HALF_UP)

    val horizontalScrollState = rememberScrollState()
    val isScanning = !scanLoadingText.isNullOrBlank()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Exact Portal-Style "Bill Entry" Header Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PortalHeaderBlue)
                    .padding(vertical = 10.dp, horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Bill Entry",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // 2. One-Tap Paper Bill Scan & Voice Auto-Fill Strip
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, PortalHeaderBlue.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Scan Paper Bill or Speak → Auto-Fill Editable Table",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = PortalHeaderBlue
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                enabled = !isScanning,
                                onClick = {
                                    tactile?.playTap()
                                    val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                                    if (ok) launchCameraScan() else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = PortalHeaderBlue),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier.weight(1f).testTag("pmu_scan_paper_button")
                            ) {
                                Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Scan Paper", fontSize = 12.sp, maxLines = 1)
                            }
                            OutlinedButton(
                                enabled = !isScanning,
                                onClick = {
                                    tactile?.playTap()
                                    photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier.weight(1f).testTag("pmu_pick_photo_button")
                            ) {
                                Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Pick Photo", fontSize = 12.sp, maxLines = 1)
                            }
                            OutlinedButton(
                                enabled = !isScanning,
                                onClick = {
                                    tactile?.playTap()
                                    val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                    if (ok) launchVoiceDictation() else audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                },
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier.weight(1f).testTag("pmu_speak_data_button")
                            ) {
                                Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Speak", fontSize = 12.sp, maxLines = 1)
                            }
                        }

                        if (isScanning) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp)
                                Text(
                                    text = scanLoadingText.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PortalHeaderBlue,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        if (!localNotice.isNullOrBlank()) {
                            Text(
                                text = localNotice!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                // Editable Indent IR & Date strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = indentNumber,
                        onValueChange = {
                            indentNumber = it
                            hasUnsavedChanges = true
                        },
                        label = { Text("Indent IR No") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f).testTag("pmu_indent_input")
                    )
                    OutlinedTextField(
                        value = indentDate,
                        onValueChange = {
                            indentDate = it
                            hasUnsavedChanges = true
                        },
                        label = { Text("Date") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("pmu_date_input")
                    )
                }
            }
        }

        // 3. Centered "Commodity Codes" Heading (Exact Image 1 Layout)
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Commodity Codes",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF111827)
                )
                Text(
                    text = "${draftRows.size} row(s) • Tap any cell to edit directly",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 4. Exact 5-Column Portal Table (Item | Schedule Rate | Revised Rate | Quantity | Amount)
        item {
            val colItemWidth = 210.dp
            val colNumWidth = 104.dp
            val tableBorder = PortalTableBorder

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .border(1.dp, tableBorder)
                    .background(Color.White)
            ) {
                // Horizontally scrollable grid for crisp portal alignment on any screen width
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(horizontalScrollState)
                ) {
                    // Blue Header Row
                    Row(
                        modifier = Modifier.background(PortalHeaderBlue),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PortalHeaderCell("Item", colItemWidth)
                        PortalHeaderCell("Schedule Rate", colNumWidth)
                        PortalHeaderCell("Revised Rate", colNumWidth)
                        PortalHeaderCell("Quantity", colNumWidth)
                        PortalHeaderCell("Amount", colNumWidth, showRightDivider = false)
                    }

                    // Editable Data Rows
                    draftRows.forEachIndexed { index, row ->
                        val isSelected = row.localKey == selectedRowKey
                        val rowBg = if (isSelected) PortalHeaderBlue.copy(alpha = 0.06f) else Color.White

                        Row(
                            modifier = Modifier
                                .background(rowBg)
                                .clickable {
                                    tactile?.playTap()
                                    selectedRowKey = row.localKey
                                }
                                .testTag("pmu_row_${index + 1}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Column 1: Item Dropdown + Inline Editable Box
                            Box(
                                modifier = Modifier
                                    .width(colItemWidth)
                                    .border(0.5.dp, tableBorder)
                                    .padding(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(38.dp)
                                        .border(1.dp, Color(0xFF94A3B8), RoundedCornerShape(3.dp))
                                        .background(Color(0xFFF8FAFC), RoundedCornerShape(3.dp)),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    BasicTextField(
                                        value = row.itemName,
                                        onValueChange = { newVal ->
                                            draftRows[index] = row.copy(itemName = newVal)
                                            selectedRowKey = row.localKey
                                            hasUnsavedChanges = true
                                        },
                                        singleLine = true,
                                        textStyle = TextStyle(
                                            color = Color(0xFF0F172A),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        cursorBrush = SolidColor(PortalHeaderBlue),
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(horizontal = 8.dp)
                                            .testTag("pmu_item_cell_${index + 1}"),
                                        decorationBox = { inner ->
                                            if (row.itemName.isEmpty()) {
                                                Text("Select / type item", fontSize = 12.sp, color = Color(0xFF94A3B8))
                                            }
                                            inner()
                                        }
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(32.dp)
                                            .height(38.dp)
                                            .background(Color(0xFFE2E8F0))
                                            .clickable {
                                                tactile?.playTap()
                                                selectedRowKey = row.localKey
                                                pickerRowKey = row.localKey
                                            }
                                            .testTag("pmu_item_dropdown_${index + 1}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.ArrowDropDown,
                                            contentDescription = "Pick Commodity Item",
                                            tint = Color(0xFF334155),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            // Column 2: Schedule Rate (MRP)
                            PortalEditableNumberCell(
                                value = row.scheduleRate,
                                width = colNumWidth,
                                borderColor = tableBorder,
                                testTag = "pmu_schedule_cell_${index + 1}",
                                onValueChange = { newVal ->
                                    selectedRowKey = row.localKey
                                    val updated = row.copy(
                                        scheduleRate = newVal,
                                        revisedRate = if (row.revisedRate.isBlank() || row.revisedRate == row.scheduleRate) newVal else row.revisedRate
                                    ).recomputeAmount()
                                    draftRows[index] = updated
                                    hasUnsavedChanges = true
                                }
                            )

                            // Column 3: Revised Rate (Rate After Discount)
                            PortalEditableNumberCell(
                                value = row.revisedRate,
                                width = colNumWidth,
                                borderColor = tableBorder,
                                testTag = "pmu_revised_cell_${index + 1}",
                                onValueChange = { newVal ->
                                    selectedRowKey = row.localKey
                                    draftRows[index] = row.copy(revisedRate = newVal).recomputeAmount()
                                    hasUnsavedChanges = true
                                }
                            )

                            // Column 4: Quantity
                            PortalEditableNumberCell(
                                value = row.quantity,
                                width = colNumWidth,
                                borderColor = tableBorder,
                                testTag = "pmu_qty_cell_${index + 1}",
                                onValueChange = { newVal ->
                                    selectedRowKey = row.localKey
                                    draftRows[index] = row.copy(quantity = newVal).recomputeAmount()
                                    hasUnsavedChanges = true
                                }
                            )

                            // Column 5: Amount (auto-calculated & directly editable)
                            PortalEditableNumberCell(
                                value = row.amount,
                                width = colNumWidth,
                                borderColor = tableBorder,
                                testTag = "pmu_amount_cell_${index + 1}",
                                boldText = true,
                                onValueChange = { newVal ->
                                    selectedRowKey = row.localKey
                                    draftRows[index] = row.copy(amount = newVal)
                                    hasUnsavedChanges = true
                                }
                            )
                        }
                    }

                    // Total Row matching Image 1
                    Row(
                        modifier = Modifier
                            .background(Color.White)
                            .border(0.5.dp, tableBorder),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(colItemWidth + colNumWidth * 3)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            contentAlignment = Alignment.CenterEnd
                        ) {
                            Text(
                                text = "Total",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF111827)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(colNumWidth)
                                .padding(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(36.dp)
                                    .border(1.dp, Color(0xFF94A3B8), RoundedCornerShape(3.dp))
                                    .background(Color(0xFFF8FAFC), RoundedCornerShape(3.dp))
                                    .padding(horizontal = 8.dp),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                Text(
                                    text = IndianNumberToWords.formatStandardDecimal(grandTotal),
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = Color(0xFF0F172A),
                                    modifier = Modifier.testTag("pmu_total_amount_box")
                                )
                            }
                        }
                    }
                }

                // Bottom Bar inside Table Border: Green "Add" & Red "Delete" buttons (Exact Image 1)
                HorizontalDivider(color = tableBorder)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            tactile?.playAddRow()
                            val k = nextKey++
                            draftRows.add(EditableCommodityRow(localKey = k))
                            selectedRowKey = k
                            hasUnsavedChanges = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PortalAddGreen, contentColor = Color.White),
                        shape = RoundedCornerShape(5.dp),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("pmu_add_row_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        enabled = draftRows.isNotEmpty(),
                        onClick = {
                            tactile?.playDeleteRow()
                            val targetIdx = draftRows.indexOfFirst { it.localKey == selectedRowKey }
                                .takeIf { it >= 0 } ?: (draftRows.size - 1)
                            if (targetIdx in draftRows.indices) {
                                draftRows.removeAt(targetIdx)
                                selectedRowKey = draftRows.lastOrNull()?.localKey
                                hasUnsavedChanges = true
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PortalDeleteRed, contentColor = Color.White),
                        shape = RoundedCornerShape(5.dp),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("pmu_delete_selected_button")
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Delete", fontWeight = FontWeight.Bold)
                    }

                    Spacer(Modifier.weight(1f))

                    if (hasUnsavedChanges) {
                        Surface(
                            color = Color(0xFFFEF3C7),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "Unsaved edits",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF92400E),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        // 5. Rupees in Words + Centered Blue "Save" Button (Exact Image 1) + Official Docs shortcut
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = IndianNumberToWords.toRupeesWords(grandTotal),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        enabled = bill != null,
                        onClick = {
                            val b = bill ?: return@Button
                            tactile?.playSuccess()
                            val entities = draftRows
                                .filter { it.itemName.isNotBlank() }
                                .mapIndexed { idx, row -> row.toEntity(b.id, idx + 1) }
                            hasUnsavedChanges = false
                            onSaveAllRows(b.id, indentNumber, indentDate, entities)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PortalSaveBlue, contentColor = Color.White),
                        shape = RoundedCornerShape(6.dp),
                        contentPadding = PaddingValues(horizontal = 28.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("pmu_save_bill_button")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            tactile?.playTap()
                            onOpenOfficialDocs()
                        },
                        shape = RoundedCornerShape(6.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("pmu_open_docs_button")
                    ) {
                        Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("PDF / Excel")
                    }
                }
            }
        }
    }

    // Commodity Master Picker Dialog when clicking dropdown arrow on any row
    val activePickerKey = pickerRowKey
    if (activePickerKey != null) {
        CommodityMasterPickerDialog(
            items = rateMaster,
            onDismiss = { pickerRowKey = null },
            onSelect = { master ->
                val idx = draftRows.indexOfFirst { it.localKey == activePickerKey }
                if (idx >= 0) {
                    val cur = draftRows[idx]
                    val qty = cur.quantity.ifBlank { "1.00" }
                    draftRows[idx] = cur.copy(
                        itemMasterId = master.id,
                        itemName = master.itemName,
                        unit = master.unit,
                        scheduleRate = master.mrpRate,
                        revisedRate = master.finalRate,
                        quantity = qty
                    ).recomputeAmount()
                    hasUnsavedChanges = true
                }
                pickerRowKey = null
            }
        )
    }
}

@Composable
private fun PortalHeaderCell(
    label: String,
    width: Dp,
    showRightDivider: Boolean = true
) {
    Box(
        modifier = Modifier
            .width(width)
            .height(40.dp)
            .then(
                if (showRightDivider) Modifier.border(0.5.dp, Color.White.copy(alpha = 0.35f))
                else Modifier
            )
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun PortalEditableNumberCell(
    value: String,
    width: Dp,
    borderColor: Color,
    testTag: String,
    boldText: Boolean = false,
    onValueChange: (String) -> Unit
) {
    Box(
        modifier = Modifier
            .width(width)
            .border(0.5.dp, borderColor)
            .padding(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .border(1.dp, Color(0xFF94A3B8), RoundedCornerShape(3.dp))
                .background(Color.White, RoundedCornerShape(3.dp))
                .padding(horizontal = 6.dp),
            contentAlignment = Alignment.CenterEnd
        ) {
            BasicTextField(
                value = value,
                onValueChange = { input ->
                    var seenDot = false
                    val filtered = buildString {
                        for (ch in input) {
                            if (ch.isDigit()) {
                                append(ch)
                            } else if (ch == '.' && !seenDot) {
                                seenDot = true
                                append(ch)
                            }
                        }
                    }
                    onValueChange(filtered)
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                textStyle = TextStyle(
                    color = Color(0xFF0F172A),
                    fontFamily = JetBrainsMono,
                    fontSize = 13.sp,
                    fontWeight = if (boldText) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.End
                ),
                cursorBrush = SolidColor(PortalHeaderBlue),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(testTag),
                decorationBox = { inner ->
                    if (value.isEmpty()) {
                        Text(
                            text = "0.00",
                            fontFamily = JetBrainsMono,
                            fontSize = 12.sp,
                            color = Color(0xFF94A3B8),
                            textAlign = TextAlign.End,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    inner()
                }
            )
        }
    }
}
