package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material3.Button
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
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.ai.AiExtractedBillData
import com.example.ai.AiExtractionUiState
import com.example.data.db.TaxSettingsEntity
import com.example.data.db.VendorEntity
import com.example.domain.FinancialCalculator
import com.example.domain.IndianNumberToWords
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.SuccessContainerLight
import com.example.ui.theme.SuccessEmerald
import java.io.File
import java.util.Locale

@Composable
fun AiAutoFillScreen(
    contextState: ActiveBillContext,
    vendors: List<VendorEntity>,
    aiUiState: AiExtractionUiState,
    onExtractFromVoice: (String) -> Unit,
    onExtractFromImage: (Bitmap, String) -> Unit,
    onApplyExtractedData: (AiExtractedBillData, Boolean) -> Unit,
    onClearAiState: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var spokenText by remember { mutableStateOf("") }
    var scanHint by remember { mutableStateOf("") }
    var localHintMessage by remember { mutableStateOf<String?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    // Voice Speech Recognizer Intent launcher (English / Indian English)
    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val heard = matches?.firstOrNull().orEmpty().trim()
            if (heard.isNotBlank()) {
                spokenText = if (spokenText.isBlank()) heard else "$spokenText. $heard"
                localHintMessage = null
                onExtractFromVoice(spokenText)
            }
        }
    }

    fun launchSpeechRecognizer() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale("en", "IN").toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak vendor name, amount, IT %, or Kirana items...")
        }
        try {
            voiceLauncher.launch(intent)
        } catch (_: Exception) {
            localHintMessage = "Voice recognizer not available on this device. Type or use keyboard mic in the box below, then tap Extract with AI."
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchSpeechRecognizer()
        } else {
            localHintMessage = "Microphone permission denied. You can still type bill details below and tap Extract with AI."
        }
    }

    // Camera TakePicture launcher using FileProvider (Zero storage permissions)
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            val bmp = decodeBitmapFromUri(context, uri)
            if (bmp != null) {
                localHintMessage = null
                onExtractFromImage(bmp, scanHint)
            } else {
                localHintMessage = "Could not read captured photo. Please try again."
            }
        }
        pendingCameraUri = null
    }

    fun startCameraCapture() {
        try {
            val dir = File(context.cacheDir, "shared").apply { mkdirs() }
            val photoFile = File(dir, "bill_scan_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        } catch (e: Exception) {
            localHintMessage = "Unable to launch camera: ${e.message}"
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startCameraCapture()
        } else {
            localHintMessage = "Camera permission denied. Use 'Pick Bill Photo' to select an image without camera access."
        }
    }

    // Zero-permission Android Photo Picker (Play Policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val bmp = decodeBitmapFromUri(context, uri)
            if (bmp != null) {
                localHintMessage = null
                onExtractFromImage(bmp, scanHint)
            } else {
                localHintMessage = "Unable to decode selected bill photo."
            }
        }
    }

    val tactile = LocalTactileFeedback.current
    val isLoading = aiUiState is AiExtractionUiState.Loading
    val successData = (aiUiState as? AiExtractionUiState.Success)?.data
    val editableDiet = remember(successData) {
        androidx.compose.runtime.mutableStateListOf<com.example.ai.ExtractedDietEntry>().apply {
            if (successData != null) addAll(successData.dietEntries)
        }
    }
    val editablePmu = remember(successData) {
        androidx.compose.runtime.mutableStateListOf<com.example.ai.ExtractedPmuLine>().apply {
            if (successData != null) addAll(successData.pmuItems)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Active Bill Target Info
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("AI Voice & Bill Scanner Auto-Fill", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Target: ${contextState.school?.shortName ?: "Active Institution"} • ${contextState.bill?.billMonth ?: "NOVEMBER"} ${contextState.bill?.billYear ?: 2026}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMono,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // 1. Voice Dictation to Auto-Fill Card
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Mic, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("1. Speak Bill Data (Voice Auto-Fill)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "Tap the mic and speak vendor names, amounts, IT %, or Kirana/PMU items (e.g. \"K Manjula Veg gross 14314 IT 1 percent, Sunflower Oil MRP 222 discount 12 percent quantity 272\").",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = spokenText,
                        onValueChange = { spokenText = it },
                        label = { Text("Spoken / Dictated Bill Details") },
                        placeholder = { Text("Tap Speak Bill Data or type details here...") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("ai_voice_transcript_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = !isLoading,
                            onClick = {
                                val hasPerm = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasPerm) launchSpeechRecognizer()
                                else audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            modifier = Modifier.weight(1f).testTag("ai_speak_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Speak Data")
                        }
                        OutlinedButton(
                            enabled = !isLoading && spokenText.isNotBlank(),
                            onClick = { onExtractFromVoice(spokenText) },
                            modifier = Modifier.weight(1f).testTag("ai_extract_voice_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Extract AI")
                        }
                    }
                }
            }
        }

        // 2. Scan Bill Photo / Invoice Card
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Text("2. Scan Paper Bill or Invoice Photo", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "Capture a Diet bill, Kirana/NACOF stock sheet, or handwritten receipt with your camera or pick a photo. Gemini AI reads every row and matches registered bank/IFSC details.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = scanHint,
                        onValueChange = { scanHint = it },
                        label = { Text("Optional Note (e.g. Diet Bill or NACOF Provisions)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = !isLoading,
                            onClick = {
                                val hasCam = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.CAMERA
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasCam) startCameraCapture()
                                else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            },
                            modifier = Modifier.weight(1f).testTag("ai_scan_camera_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Camera Scan")
                        }
                        OutlinedButton(
                            enabled = !isLoading,
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.weight(1f).testTag("ai_pick_photo_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pick Photo")
                        }
                    }
                }
            }
        }

        if (!localHintMessage.isNullOrBlank()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = localHintMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        // 3. AI Extraction State / Result Preview & One-Tap Auto-Fill
        when (aiUiState) {
            AiExtractionUiState.Idle -> Unit

            is AiExtractionUiState.Loading -> {
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                            Column {
                                Text(aiUiState.statusText, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "Extracting exact figures, IT %, MRP, and vendor details via Gemini AI...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            is AiExtractionUiState.Error -> {
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("AI Extraction Error", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                                Text(aiUiState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }
                    }
                }
            }

            is AiExtractionUiState.Success -> {
                val sourceData = aiUiState.data
                val totalRows = editableDiet.size + editablePmu.size

                fun buildEditedData(): AiExtractedBillData = sourceData.copy(
                    dietEntries = editableDiet.toList(),
                    pmuItems = editablePmu.toList()
                )

                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = SuccessContainerLight),
                        border = BorderStroke(1.dp, SuccessEmerald.copy(alpha = 0.45f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = SuccessEmerald)
                                Text(
                                    text = "Extracted $totalRows Editable Row(s) from ${aiUiState.sourceLabel}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = SuccessEmerald
                                )
                            }
                            Text(
                                text = "Review or edit any field below before auto-filling directly into your bill.",
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (sourceData.summaryNotes.isNotBlank()) {
                                Text(sourceData.summaryNotes, style = MaterialTheme.typography.bodySmall)
                            }
                            if (sourceData.billMonth.isNotBlank() || sourceData.indentNumber.isNotBlank()) {
                                Text(
                                    text = "Detected Header: ${sourceData.billMonth} ${if (sourceData.billYear > 0) sourceData.billYear else ""} ${if (sourceData.indentNumber.isNotBlank()) "• Indent ${sourceData.indentNumber}" else ""}".trim(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMono
                                )
                            }
                            if (totalRows > 0) {
                                Button(
                                    onClick = {
                                        tactile?.playSuccess()
                                        onApplyExtractedData(buildEditedData(), false)
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("ai_autofill_save_button"),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Filled.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Auto-Fill All $totalRows Edited Row(s) into Bill")
                                }
                                OutlinedButton(
                                    onClick = {
                                        tactile?.playSuccess()
                                        onApplyExtractedData(buildEditedData(), true)
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("ai_autofill_generate_button"),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Auto-Fill & Open Official PDF/Excel Docs")
                                }
                            } else {
                                Text(
                                    "No bill rows remain. Scan a bill or speak details again.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                OutlinedButton(
                                    onClick = {
                                        tactile?.playTap()
                                        onClearAiState()
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Try Again")
                                }
                            }
                        }
                    }
                }

                if (editableDiet.isNotEmpty()) {
                    item {
                        Text(
                            "Editable Diet Vendor Entries (${editableDiet.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(editableDiet.size) { idx ->
                        val entry = editableDiet[idx]
                        val matchedVendor = vendors.firstOrNull { v ->
                            v.vendorName.equals(entry.vendorName, ignoreCase = true) ||
                                v.vendorName.contains(entry.vendorName, ignoreCase = true) ||
                                entry.vendorName.contains(v.vendorName, ignoreCase = true)
                        }
                        val calc = FinancialCalculator.calculateBillEntry(
                            gross = FinancialCalculator.parseDecimal(entry.grossAmount),
                            itPercent = FinancialCalculator.parseDecimal(entry.itPercent),
                            gst = FinancialCalculator.parseDecimal(entry.gstAmount),
                            settings = contextState.taxSettings
                        )
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = entry.vendorName,
                                    onValueChange = { editableDiet[idx] = entry.copy(vendorName = it) },
                                    label = { Text("Vendor Name") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = entry.grossAmount,
                                        onValueChange = { editableDiet[idx] = entry.copy(grossAmount = it) },
                                        label = { Text("Gross ₹") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1.2f)
                                    )
                                    OutlinedTextField(
                                        value = entry.itPercent,
                                        onValueChange = { editableDiet[idx] = entry.copy(itPercent = it) },
                                        label = { Text("IT %") },
                                        singleLine = true,
                                        modifier = Modifier.weight(0.8f)
                                    )
                                    OutlinedTextField(
                                        value = entry.gstAmount,
                                        onValueChange = { editableDiet[idx] = entry.copy(gstAmount = it) },
                                        label = { Text("GST ₹") },
                                        singleLine = true,
                                        modifier = Modifier.weight(0.9f)
                                    )
                                }
                                Text(
                                    text = "Net Payable: ₹${IndianNumberToWords.formatIndianNumber(calc.netPayableAmount)} (IT ₹${calc.itAmount})",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMono,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                val acInfo = matchedVendor?.let { "Matched Master Bank: A/C ${it.accountNumber} (${it.ifscCode})" }
                                    ?: if (entry.accountNumber.isNotBlank()) "A/C ${entry.accountNumber} • IFSC ${entry.ifscCode}" else "Review bank details after auto-fill"
                                Text(acInfo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                if (editablePmu.isNotEmpty()) {
                    item {
                        HorizontalDivider()
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Editable PMU / Commodity Codes Items (${editablePmu.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(editablePmu.size) { idx ->
                        val item = editablePmu[idx]
                        val effRate = FinancialCalculator.parseDecimal(item.revisedRate.ifBlank { item.mrpRate })
                        val effQty = FinancialCalculator.parseDecimal(item.quantity)
                        val rowAmt = effRate.multiply(effQty).setScale(2, java.math.RoundingMode.HALF_UP)

                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = item.itemName,
                                    onValueChange = { editablePmu[idx] = item.copy(itemName = it) },
                                    label = { Text("Item / Commodity") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedTextField(
                                        value = item.mrpRate,
                                        onValueChange = { editablePmu[idx] = item.copy(mrpRate = it) },
                                        label = { Text("Schedule") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = item.revisedRate.ifBlank { item.mrpRate },
                                        onValueChange = { editablePmu[idx] = item.copy(revisedRate = it) },
                                        label = { Text("Revised") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = item.quantity,
                                        onValueChange = { editablePmu[idx] = item.copy(quantity = it) },
                                        label = { Text("Qty") },
                                        singleLine = true,
                                        modifier = Modifier.weight(0.9f)
                                    )
                                }
                                Text(
                                    text = "Amount: ₹${IndianNumberToWords.formatStandardDecimal(rowAmt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

private fun decodeBitmapFromUri(context: Context, uri: Uri): Bitmap? {
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = false
            }
        } else {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        }
    } catch (_: Exception) {
        null
    }
}
