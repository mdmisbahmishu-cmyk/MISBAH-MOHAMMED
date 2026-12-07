package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiBillExtractionService
import com.example.ai.AiExtractedBillData
import com.example.ai.AiExtractionUiState
import com.example.data.cloud.CloudBackupSnapshot
import com.example.data.cloud.CloudBillRecord
import com.example.data.cloud.CloudSyncRepository
import com.example.data.cloud.CloudSyncState
import com.example.data.cloud.CloudVendorRecord
import com.example.data.cloud.FirestoreErrorHandler
import com.example.data.cloud.OperationType
import com.example.data.db.AuditLogEntity
import com.example.data.db.BackupRestoreManager
import com.example.data.db.BillEntryEntity
import com.example.data.db.BillStatus
import com.example.data.db.BillType
import com.example.data.db.DocumentHistoryEntity
import com.example.data.db.MonthlyBillEntity
import com.example.data.db.PmuBillLineEntity
import com.example.data.db.PmuItemMasterEntity
import com.example.data.db.SchoolEntity
import com.example.data.db.TaxSettingsEntity
import com.example.data.db.TgmreisDatabase
import com.example.data.db.UserEntity
import com.example.data.db.UserRole
import com.example.data.db.VendorEntity
import com.example.documents.BillDocumentPackage
import com.example.documents.DocumentExportManager
import com.example.documents.GeneratedFileResult
import com.example.documents.OfficialDocumentType
import com.example.domain.BillFinancialSummary
import com.example.domain.FinancialCalculator
import com.example.domain.PasswordHasher
import com.example.domain.VerificationEngine
import com.example.domain.VerificationReport
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed class FmsDestination(val routeId: String, val title: String) {
    data object Dashboard : FmsDestination("dashboard", "TGMREIS FMS")
    data object FinancialEntry : FmsDestination("financial_entry", "Financial & Diet Entry")
    data object PmuKirana : FmsDestination("pmu_kirana", "PMU / Kirana & NACOF")
    data object Vendors : FmsDestination("vendors", "Vendor & Bank Master")
    data object Documents : FmsDestination("documents", "Verify & Generate Docs")
    data object PreviousBills : FmsDestination("previous_bills", "Previous Bills & History")
    data object Reports : FmsDestination("reports", "Monthly Reports & Calc")
    data object BackupRestore : FmsDestination("backup_restore", "Cloud & Local Backup")
    data object Settings : FmsDestination("settings", "Schools, Users & Settings")
    data object AiAutoFill : FmsDestination("ai_autofill", "AI Voice & Bill Scanner")
    data object DeskAccess : FmsDestination("desk_access", "User Login, Register & OTP")
}

data class ActiveBillContext(
    val school: SchoolEntity?,
    val bill: MonthlyBillEntity?,
    val entries: List<BillEntryEntity>,
    val pmuLines: List<PmuBillLineEntity>,
    val taxSettings: TaxSettingsEntity,
    val summary: BillFinancialSummary,
    val verification: VerificationReport?
)

@OptIn(ExperimentalCoroutinesApi::class)
class FmsViewModel(
    private val appContext: Application
) : ViewModel() {

    private val db = TgmreisDatabase.getInstance(appContext)
    private val cloudRepo = CloudSyncRepository.create(appContext)
    private val aiService = AiBillExtractionService()

    private val _aiUiState = MutableStateFlow<AiExtractionUiState>(AiExtractionUiState.Idle)
    val aiUiState: StateFlow<AiExtractionUiState> = _aiUiState.asStateFlow()

    private val _pmuScanLoading = MutableStateFlow<String?>(null)
    val pmuScanLoading: StateFlow<String?> = _pmuScanLoading.asStateFlow()

    private val _isSeeded = MutableStateFlow(false)
    val isSeeded: StateFlow<Boolean> = _isSeeded.asStateFlow()

    private val _activeRole = MutableStateFlow(UserRole.ADMIN)
    val activeRole: StateFlow<UserRole> = _activeRole.asStateFlow()

    private val _selectedSchoolId = MutableStateFlow<Long>(1L)
    val selectedSchoolId: StateFlow<Long> = _selectedSchoolId.asStateFlow()

    private val _activeDeskUser = MutableStateFlow<UserEntity?>(null)
    val activeDeskUser: StateFlow<UserEntity?> = _activeDeskUser.asStateFlow()

    // Optional Google Sign-In session for Cloud Firestore backup & sync only
    private val _googleUser = MutableStateFlow<FirebaseUser?>(null)
    val googleUser: StateFlow<FirebaseUser?> = _googleUser.asStateFlow()

    private fun isGoogleConnected(): Boolean = _googleUser.value != null

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _activeBillId = MutableStateFlow<Long>(1L)
    val activeBillId: StateFlow<Long> = _activeBillId.asStateFlow()

    private val _lastGeneratedFile = MutableStateFlow<GeneratedFileResult?>(null)
    val lastGeneratedFile: StateFlow<GeneratedFileResult?> = _lastGeneratedFile.asStateFlow()

    private val _cloudSyncState = MutableStateFlow<CloudSyncState>(CloudSyncState.Idle)
    val cloudSyncState: StateFlow<CloudSyncState> = _cloudSyncState.asStateFlow()

    // Live Cloud Firestore streams — active ONLY when user optionally connects Google Cloud Sync
    val cloudBackups: StateFlow<List<CloudBackupSnapshot>> = _googleUser
        .flatMapLatest { gUser ->
            if (gUser == null) {
                flowOf(emptyList())
            } else {
                cloudRepo.observeCloudBackups().catch { throwable ->
                    val unwrapped = FirestoreErrorHandler.unwrapFirestoreException(throwable)
                    val msg = FirestoreErrorHandler.handleFirestoreError(
                        unwrapped,
                        OperationType.LIST,
                        "users/${gUser.uid}/backups"
                    )
                    _cloudSyncState.value = CloudSyncState.Error(msg)
                    emit(emptyList())
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cloudBills: StateFlow<List<CloudBillRecord>> = _googleUser
        .flatMapLatest { gUser ->
            if (gUser == null) {
                flowOf(emptyList())
            } else {
                cloudRepo.observeCloudBills().catch { throwable ->
                    val unwrapped = FirestoreErrorHandler.unwrapFirestoreException(throwable)
                    val msg = FirestoreErrorHandler.handleFirestoreError(
                        unwrapped,
                        OperationType.LIST,
                        "users/${gUser.uid}/bills"
                    )
                    _cloudSyncState.value = CloudSyncState.Error(msg)
                    emit(emptyList())
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cloudVendors: StateFlow<List<CloudVendorRecord>> = _googleUser
        .flatMapLatest { gUser ->
            if (gUser == null) {
                flowOf(emptyList())
            } else {
                cloudRepo.observeCloudVendors().catch { throwable ->
                    val unwrapped = FirestoreErrorHandler.unwrapFirestoreException(throwable)
                    val msg = FirestoreErrorHandler.handleFirestoreError(
                        unwrapped,
                        OperationType.LIST,
                        "users/${gUser.uid}/vendors"
                    )
                    _cloudSyncState.value = CloudSyncState.Error(msg)
                    emit(emptyList())
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Local relational Room streams (offline-first engine for exact PDF/Excel generation)
    val schools: StateFlow<List<SchoolEntity>> = db.schoolDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vendors: StateFlow<List<VendorEntity>> = db.vendorDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val monthlyBills: StateFlow<List<MonthlyBillEntity>> = db.monthlyBillDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allBillEntries: StateFlow<List<BillEntryEntity>> = db.billEntryDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allPmuLines: StateFlow<List<PmuBillLineEntity>> = db.pmuBillLineDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pmuRateMaster: StateFlow<List<PmuItemMasterEntity>> = db.pmuItemMasterDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val taxSettings: StateFlow<TaxSettingsEntity> = combine(
        db.taxSettingsDao().observe(),
        flowOf(Unit)
    ) { settings, _ -> settings ?: TaxSettingsEntity() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TaxSettingsEntity())

    val documentHistory: StateFlow<List<DocumentHistoryEntity>> = db.documentHistoryDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val users: StateFlow<List<UserEntity>> = db.userDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val auditLogs: StateFlow<List<AuditLogEntity>> = db.auditLogDao().observeRecent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val activeEntriesFlow = _activeBillId.flatMapLatest { id ->
        db.billEntryDao().observeByBillId(id)
    }

    private val activePmuLinesFlow = _activeBillId.flatMapLatest { id ->
        db.pmuBillLineDao().observeByBillId(id)
    }

    val activeContext: StateFlow<ActiveBillContext> = combine(
        combine(schools, monthlyBills, _activeBillId, _selectedSchoolId) { sc, bills, billId, schoolId ->
            val selectedSchool = sc.firstOrNull { it.id == schoolId } ?: sc.firstOrNull()
            val schoolBills = if (selectedSchool != null) bills.filter { it.schoolId == selectedSchool.id } else bills
            val bill = schoolBills.firstOrNull { it.id == billId }
                ?: bills.firstOrNull { it.id == billId && selectedSchool == null }
                ?: schoolBills.firstOrNull()
                ?: bills.firstOrNull()
            val resolvedSchool = selectedSchool ?: sc.firstOrNull { it.id == bill?.schoolId } ?: sc.firstOrNull()
            Triple(resolvedSchool, bill, billId)
        },
        combine(activeEntriesFlow, activePmuLinesFlow, vendors, taxSettings) { e, p, v, t ->
            listOf(e, p, v, t)
        }
    ) { (school, bill, _), second ->
        @Suppress("UNCHECKED_CAST")
        val entries = second[0] as List<BillEntryEntity>
        @Suppress("UNCHECKED_CAST")
        val pmuLines = second[1] as List<PmuBillLineEntity>
        @Suppress("UNCHECKED_CAST")
        val vendorList = second[2] as List<VendorEntity>
        val settings = second[3] as TaxSettingsEntity
        val summary = FinancialCalculator.summarizeBill(entries, pmuLines)
        val report = if (school != null && bill != null) {
            VerificationEngine.verify(school, bill, entries, pmuLines, vendorList, settings)
        } else null
        ActiveBillContext(
            school = school,
            bill = bill,
            entries = entries,
            pmuLines = pmuLines,
            taxSettings = settings,
            summary = summary,
            verification = report
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        ActiveBillContext(
            school = null,
            bill = null,
            entries = emptyList(),
            pmuLines = emptyList(),
            taxSettings = TaxSettingsEntity(),
            summary = FinancialCalculator.summarizeBill(emptyList(), emptyList()),
            verification = null
        )
    )

    init {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                TgmreisDatabase.ensureSeeded(db)
                val firstSchool = db.schoolDao().getAll().firstOrNull()
                if (firstSchool != null) {
                    _selectedSchoolId.value = firstSchool.id
                }
                val firstBill = db.monthlyBillDao().getAll().firstOrNull()
                if (firstBill != null) {
                    _activeBillId.value = firstBill.id
                }
            }
            _isSeeded.value = true
            if (isGoogleConnected()) {
                bootstrapCloudProfileAndSync()
            }
        }

        // Track optional Google Sign-In state strictly for Cloud Firestore sync (ignoring transient Phone OTP checks)
        viewModelScope.launch {
            GoogleAuthHelper.authStateFlow().collect { rawUser ->
                val verifiedGoogleUser = rawUser?.takeIf { u ->
                    u.providerData.any { it.providerId == GoogleAuthProvider.PROVIDER_ID }
                }
                val previousUid = _googleUser.value?.uid
                _googleUser.value = verifiedGoogleUser
                if (verifiedGoogleUser != null && verifiedGoogleUser.uid != previousUid && _isSeeded.value) {
                    bootstrapCloudProfileAndSync()
                } else if (verifiedGoogleUser == null) {
                    _cloudSyncState.value = CloudSyncState.Idle
                }
            }
        }

        // Keep synced counts fresh whenever live cloud streams update
        viewModelScope.launch {
            combine(cloudBills, cloudVendors, cloudBackups) { cb, cv, csnap ->
                Triple(cb.size, cv.size, csnap.size)
            }.collect { (bCount, vCount, snapCount) ->
                if (isGoogleConnected() && _cloudSyncState.value !is CloudSyncState.Error && _cloudSyncState.value !is CloudSyncState.Syncing) {
                    if (bCount > 0 || vCount > 0 || snapCount > 0) {
                        _cloudSyncState.value = CloudSyncState.Synced(bCount, vCount, snapCount)
                    }
                }
            }
        }
    }

    private fun actorLabel(): String =
        _activeDeskUser.value?.username?.ifBlank { null }
            ?: _googleUser.value?.email?.ifBlank { null }
            ?: _googleUser.value?.displayName?.ifBlank { null }
            ?: "desk_user"

    private fun actorDisplayName(): String =
        _activeDeskUser.value?.fullName?.ifBlank { null }
            ?: _googleUser.value?.displayName?.ifBlank { null }
            ?: _googleUser.value?.email?.substringBefore("@")
            ?: "TGMREIS Officer"

    fun logoutDeskSession() {
        _activeDeskUser.value = null
        _statusBanner.value = "Signed out of desk account."
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun clearAiState() {
        _aiUiState.value = AiExtractionUiState.Idle
    }

    fun extractBillFromVoice(transcript: String) {
        if (transcript.isBlank()) {
            _aiUiState.value = AiExtractionUiState.Error("Please speak or enter bill details first.")
            return
        }
        viewModelScope.launch {
            _aiUiState.value = AiExtractionUiState.Loading("Reading voice dictation with Gemini AI...")
            try {
                val vendorNames = vendors.value.map { it.vendorName }
                val pmuNames = pmuRateMaster.value.map { it.itemName }
                val extracted = aiService.extractFromVoiceOrText(transcript, vendorNames, pmuNames)
                _aiUiState.value = AiExtractionUiState.Success(extracted, "Voice Dictation")
            } catch (e: TimeoutCancellationException) {
                Log.e("FmsViewModel", "AI voice extraction timed out", e)
                _aiUiState.value = AiExtractionUiState.Error("AI request timed out. Please check your internet connection and try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("FmsViewModel", "AI voice extraction failed", e)
                _aiUiState.value = AiExtractionUiState.Error(e.localizedMessage ?: "AI extraction failed. Please try again.")
            }
        }
    }

    fun extractBillFromImage(bitmap: Bitmap, extraHint: String) {
        viewModelScope.launch {
            _aiUiState.value = AiExtractionUiState.Loading("Scanning bill image with Gemini AI...")
            try {
                val vendorNames = vendors.value.map { it.vendorName }
                val pmuNames = pmuRateMaster.value.map { it.itemName }
                val extracted = aiService.extractFromBillImage(bitmap, extraHint, vendorNames, pmuNames)
                _aiUiState.value = AiExtractionUiState.Success(extracted, "Scanned Bill Photo")
            } catch (e: TimeoutCancellationException) {
                Log.e("FmsViewModel", "AI image bill scan timed out", e)
                _aiUiState.value = AiExtractionUiState.Error("Bill scan timed out. Try a clearer or closer photo.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("FmsViewModel", "AI image bill scan failed", e)
                _aiUiState.value = AiExtractionUiState.Error(e.localizedMessage ?: "Bill scan failed. Please try again.")
            }
        }
    }

    fun applyExtractedAiData(data: AiExtractedBillData, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            val activeBill = activeContext.value.bill
            if (activeBill == null) {
                _statusBanner.value = "No active bill selected. Create a bill first."
                return@launch
            }
            val billId = activeBill.id
            val settings = taxSettings.value
            val knownVendors = vendors.value
            val knownItems = pmuRateMaster.value

            var dietSaved = 0
            var pmuSaved = 0

            withContext(Dispatchers.IO) {
                // 1. Optional header update if AI detected Month/Indent/Proceedings
                val updatedBill = activeBill.copy(
                    billMonth = data.billMonth.ifBlank { activeBill.billMonth },
                    billYear = if (data.billYear in 2020..2100) data.billYear else activeBill.billYear,
                    indentNumber = data.indentNumber.ifBlank { activeBill.indentNumber },
                    indentDate = data.indentDate.ifBlank { activeBill.indentDate },
                    procNumber = data.procNumber.ifBlank { activeBill.procNumber },
                    procDate = data.procDate.ifBlank { activeBill.procDate },
                    status = BillStatus.DRAFT.name,
                    discrepancyApproved = false,
                    updatedAt = System.currentTimeMillis()
                )
                db.monthlyBillDao().update(updatedBill)

                // 2. Insert Diet vendor entries (auto-matching registered text-locked bank details!)
                var nextSerial = db.billEntryDao().getByBillId(billId).size + 1
                for (item in data.dietEntries) {
                    val matched = knownVendors.firstOrNull { v ->
                        v.vendorName.equals(item.vendorName, ignoreCase = true) ||
                            v.vendorName.contains(item.vendorName, ignoreCase = true) ||
                            item.vendorName.contains(v.vendorName, ignoreCase = true)
                    }
                    val effectiveItPct = item.itPercent.ifBlank {
                        matched?.defaultItPercent?.ifBlank { "1" } ?: "1"
                    }
                    val calc = FinancialCalculator.calculateBillEntry(
                        gross = FinancialCalculator.parseDecimal(item.grossAmount),
                        itPercent = FinancialCalculator.parseDecimal(effectiveItPct),
                        gst = FinancialCalculator.parseDecimal(item.gstAmount),
                        settings = settings
                    )
                    val isAdv = item.isAdvance || matched?.isPrincipalAdvanceAccount == true
                    db.billEntryDao().insert(
                        BillEntryEntity(
                            billId = billId,
                            serialNo = nextSerial++,
                            vendorId = matched?.id,
                            vendorName = matched?.vendorName ?: item.vendorName,
                            consolidatedPartyName = matched?.consolidatedPartyName ?: item.vendorName,
                            bankAccountName = matched?.bankAccountName ?: item.vendorName,
                            accountNumber = matched?.accountNumber ?: item.accountNumber,
                            ifscCode = matched?.ifscCode ?: item.ifscCode,
                            bankName = matched?.bankName ?: item.bankName,
                            branchName = matched?.branchName ?: item.branchName,
                            panNumber = matched?.panNumber ?: item.panNumber,
                            invoiceNumber = item.invoiceNumber,
                            billDate = item.billDate,
                            grossAmount = calc.grossAmount.toPlainString(),
                            itPercent = effectiveItPct,
                            itConfirmed = true,
                            itAmount = calc.itAmount.toPlainString(),
                            gstAmount = calc.gstAmount.toPlainString(),
                            netPayableAmount = calc.netPayableAmount.toPlainString(),
                            advanceAmount = if (isAdv) calc.netPayableAmount.toPlainString() else item.advanceAmount,
                            isAdvanceEntry = isAdv,
                            remarks = item.remarks.ifBlank { "Auto-filled via Gemini AI" }
                        )
                    )
                    dietSaved++
                }

                // 3. Insert PMU / Kirana lines (auto-matching Schedule Rate & Revised Rate!)
                var nextSlNo = db.pmuBillLineDao().getByBillId(billId).size + 1
                for (line in data.pmuItems) {
                    val matchedMaster = knownItems.firstOrNull { m ->
                        m.itemName.equals(line.itemName, ignoreCase = true) ||
                            m.itemName.contains(line.itemName, ignoreCase = true) ||
                            line.itemName.contains(m.itemName, ignoreCase = true)
                    }
                    val parsedMrp = FinancialCalculator.parseDecimal(line.mrpRate)
                    val effectiveMrp = if (parsedMrp > BigDecimal.ZERO) parsedMrp
                        else FinancialCalculator.parseDecimal(matchedMaster?.mrpRate ?: "0")
                    val parsedRevised = if (line.revisedRate.isNotBlank()) FinancialCalculator.parseDecimal(line.revisedRate) else BigDecimal.ZERO
                    val effectiveQty = FinancialCalculator.parseDecimal(line.quantity).let {
                        if (it > BigDecimal.ZERO) it else BigDecimal.ONE
                    }

                    val (finalMrp, finalDisc, finalRevised, finalAmount) = if (parsedRevised > BigDecimal.ZERO) {
                        val discPct = if (effectiveMrp > BigDecimal.ZERO && effectiveMrp >= parsedRevised) {
                            effectiveMrp.subtract(parsedRevised)
                                .multiply(BigDecimal("100"))
                                .divide(effectiveMrp, 2, java.math.RoundingMode.HALF_UP)
                        } else BigDecimal.ZERO
                        val amt = parsedRevised.multiply(effectiveQty).setScale(2, java.math.RoundingMode.HALF_UP)
                        Quad(
                            if (effectiveMrp > BigDecimal.ZERO) effectiveMrp.setScale(2, java.math.RoundingMode.HALF_UP) else parsedRevised.setScale(2, java.math.RoundingMode.HALF_UP),
                            discPct,
                            parsedRevised.setScale(2, java.math.RoundingMode.HALF_UP),
                            amt
                        )
                    } else {
                        val effectiveDisc = FinancialCalculator.parseDecimal(
                            line.discountPercent.ifBlank { matchedMaster?.discountPercent ?: "0" }
                        )
                        val calc = FinancialCalculator.calculatePmuLine(
                            mrp = effectiveMrp,
                            discountPercent = effectiveDisc,
                            quantity = effectiveQty
                        )
                        Quad(calc.mrp, calc.discountPercent, calc.rateAfterDiscount, calc.amount)
                    }

                    db.pmuBillLineDao().insert(
                        PmuBillLineEntity(
                            billId = billId,
                            slNo = nextSlNo++,
                            itemMasterId = matchedMaster?.id,
                            itemName = matchedMaster?.itemName ?: line.itemName,
                            unit = line.unit.ifBlank { matchedMaster?.unit ?: "Kg" },
                            mrpRate = finalMrp.toPlainString(),
                            discountPercent = finalDisc.stripTrailingZeros().toPlainString(),
                            rateAfterDiscount = finalRevised.toPlainString(),
                            quantity = effectiveQty.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString(),
                            amount = finalAmount.toPlainString(),
                            remarks = line.remarks.ifBlank { "Auto-filled via Gemini AI" }
                        )
                    )
                    pmuSaved++
                }
            }

            syncSingleBillAsync(billId)
            logAudit("AI_AUTOFILL", "BILL", billId.toString(), "AI auto-filled $dietSaved Diet entries and $pmuSaved PMU items")
            _aiUiState.value = AiExtractionUiState.Idle
            _statusBanner.value = "Auto-filled $dietSaved Diet & $pmuSaved PMU rows into bill! Ready for editing & official docs."
            onComplete()
        }
    }

    /**
     * Directly scans a paper bill photo from the PMU Commodity Codes Bill Entry screen
     * and returns live editable PmuBillLineEntity rows (without forcing navigation away).
     */
    fun scanPaperBillDirectToPmu(
        bitmap: Bitmap,
        onExtracted: (rows: List<PmuBillLineEntity>, indentNumber: String, indentDate: String) -> Unit
    ) {
        val activeBillId = activeContext.value.bill?.id ?: _activeBillId.value
        viewModelScope.launch {
            _pmuScanLoading.value = "Scanning paper bill with Gemini AI..."
            try {
                val vendorNames = vendors.value.map { it.vendorName }
                val knownItems = pmuRateMaster.value
                val extracted = aiService.extractFromBillImage(
                    bitmap = bitmap,
                    extraHint = "Extract every commodity/grocery/Kirana/PMU bill item with Schedule Rate (MRP), Revised Rate, Quantity, and Amount into pmuItems.",
                    knownVendorNames = vendorNames,
                    knownPmuItemNames = knownItems.map { it.itemName }
                )
                val rows = mapExtractedToEditablePmuRows(activeBillId, extracted, knownItems)
                _pmuScanLoading.value = null
                if (rows.isEmpty()) {
                    _statusBanner.value = "No bill items detected in photo. Try a clearer, well-lit photo of the bill."
                } else {
                    _statusBanner.value = "Auto-filled ${rows.size} item(s) from paper bill! You can edit any cell and tap Save."
                    onExtracted(rows, extracted.indentNumber, extracted.indentDate)
                }
            } catch (e: TimeoutCancellationException) {
                _pmuScanLoading.value = null
                _statusBanner.value = "Paper bill scan timed out. Please try again with a closer photo."
            } catch (e: CancellationException) {
                _pmuScanLoading.value = null
                throw e
            } catch (e: Exception) {
                _pmuScanLoading.value = null
                _statusBanner.value = e.localizedMessage ?: "Unable to scan paper bill. Please try again."
            }
        }
    }

    /**
     * Directly converts spoken dictation from the PMU Commodity Codes screen into live editable rows.
     */
    fun dictateVoiceDirectToPmu(
        transcript: String,
        onExtracted: (rows: List<PmuBillLineEntity>, indentNumber: String, indentDate: String) -> Unit
    ) {
        if (transcript.isBlank()) return
        val activeBillId = activeContext.value.bill?.id ?: _activeBillId.value
        viewModelScope.launch {
            _pmuScanLoading.value = "Converting voice dictation into Commodity rows..."
            try {
                val vendorNames = vendors.value.map { it.vendorName }
                val knownItems = pmuRateMaster.value
                val extracted = aiService.extractFromVoiceOrText(
                    transcript = transcript,
                    knownVendorNames = vendorNames,
                    knownPmuItemNames = knownItems.map { it.itemName }
                )
                val rows = mapExtractedToEditablePmuRows(activeBillId, extracted, knownItems)
                _pmuScanLoading.value = null
                if (rows.isEmpty()) {
                    _statusBanner.value = "No commodity items recognized from voice. Say item name, rate, and quantity."
                } else {
                    _statusBanner.value = "Auto-filled ${rows.size} item(s) from voice! Edit any field and tap Save."
                    onExtracted(rows, extracted.indentNumber, extracted.indentDate)
                }
            } catch (e: TimeoutCancellationException) {
                _pmuScanLoading.value = null
                _statusBanner.value = "Voice AI request timed out. Please try again."
            } catch (e: CancellationException) {
                _pmuScanLoading.value = null
                throw e
            } catch (e: Exception) {
                _pmuScanLoading.value = null
                _statusBanner.value = e.localizedMessage ?: "Voice auto-fill failed. Please try again."
            }
        }
    }

    private fun mapExtractedToEditablePmuRows(
        billId: Long,
        extracted: AiExtractedBillData,
        knownItems: List<PmuItemMasterEntity>
    ): List<PmuBillLineEntity> {
        val result = mutableListOf<PmuBillLineEntity>()
        extracted.pmuItems.forEachIndexed { idx, line ->
            val matchedMaster = knownItems.firstOrNull { m ->
                m.itemName.equals(line.itemName, ignoreCase = true) ||
                    m.itemName.contains(line.itemName, ignoreCase = true) ||
                    line.itemName.contains(m.itemName, ignoreCase = true)
            }
            val parsedMrp = FinancialCalculator.parseDecimal(line.mrpRate)
            val effectiveMrp = if (parsedMrp > BigDecimal.ZERO) parsedMrp
                else FinancialCalculator.parseDecimal(matchedMaster?.mrpRate ?: "0")
            val parsedRevised = if (line.revisedRate.isNotBlank()) FinancialCalculator.parseDecimal(line.revisedRate) else BigDecimal.ZERO
            val effectiveQty = FinancialCalculator.parseDecimal(line.quantity).let {
                if (it > BigDecimal.ZERO) it else BigDecimal.ONE
            }

            val finalMrp: BigDecimal
            val finalDisc: BigDecimal
            val finalRevised: BigDecimal
            val finalAmount: BigDecimal
            if (parsedRevised > BigDecimal.ZERO) {
                finalMrp = if (effectiveMrp > BigDecimal.ZERO) effectiveMrp.setScale(2, java.math.RoundingMode.HALF_UP)
                    else parsedRevised.setScale(2, java.math.RoundingMode.HALF_UP)
                finalRevised = parsedRevised.setScale(2, java.math.RoundingMode.HALF_UP)
                finalDisc = if (finalMrp > BigDecimal.ZERO && finalMrp >= finalRevised) {
                    finalMrp.subtract(finalRevised).multiply(BigDecimal("100"))
                        .divide(finalMrp, 2, java.math.RoundingMode.HALF_UP)
                } else BigDecimal.ZERO
                finalAmount = finalRevised.multiply(effectiveQty).setScale(2, java.math.RoundingMode.HALF_UP)
            } else {
                val effectiveDisc = FinancialCalculator.parseDecimal(
                    line.discountPercent.ifBlank { matchedMaster?.discountPercent ?: "0" }
                )
                val calc = FinancialCalculator.calculatePmuLine(effectiveMrp, effectiveDisc, effectiveQty)
                finalMrp = calc.mrp
                finalDisc = calc.discountPercent
                finalRevised = calc.rateAfterDiscount
                finalAmount = calc.amount
            }

            result.add(
                PmuBillLineEntity(
                    id = 0L,
                    billId = billId,
                    slNo = idx + 1,
                    itemMasterId = matchedMaster?.id,
                    itemName = matchedMaster?.itemName ?: line.itemName,
                    unit = line.unit.ifBlank { matchedMaster?.unit ?: "Kg" },
                    mrpRate = finalMrp.toPlainString(),
                    discountPercent = finalDisc.stripTrailingZeros().toPlainString(),
                    rateAfterDiscount = finalRevised.toPlainString(),
                    quantity = effectiveQty.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString(),
                    amount = finalAmount.toPlainString(),
                    remarks = line.remarks.ifBlank { "Auto-filled via AI Scan" }
                )
            )
        }
        // Fallback: if paper bill items landed in dietEntries when user scanned from PMU screen, convert them too
        if (result.isEmpty() && extracted.dietEntries.isNotEmpty()) {
            extracted.dietEntries.forEachIndexed { idx, entry ->
                val gross = FinancialCalculator.parseDecimal(entry.grossAmount).setScale(2, java.math.RoundingMode.HALF_UP)
                result.add(
                    PmuBillLineEntity(
                        id = 0L,
                        billId = billId,
                        slNo = idx + 1,
                        itemName = entry.vendorName,
                        unit = "Unit",
                        mrpRate = gross.toPlainString(),
                        discountPercent = "0",
                        rateAfterDiscount = gross.toPlainString(),
                        quantity = "1.00",
                        amount = gross.toPlainString(),
                        remarks = entry.remarks.ifBlank { "Auto-filled via AI Scan" }
                    )
                )
            }
        }
        return result
    }

    /**
     * Atomically saves all edited Commodity Codes rows for the active PMU bill.
     */
    fun savePmuBillRowsBatch(
        billId: Long,
        indentNumber: String,
        indentDate: String,
        rows: List<PmuBillLineEntity>,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val validRows = rows.filter { it.itemName.isNotBlank() }
            withContext(Dispatchers.IO) {
                db.pmuBillLineDao().deleteByBillId(billId)
                val normalized = validRows.mapIndexed { idx, row ->
                    val sched = FinancialCalculator.parseDecimal(row.mrpRate).max(BigDecimal.ZERO)
                        .setScale(2, java.math.RoundingMode.HALF_UP)
                    val rev = FinancialCalculator.parseDecimal(row.rateAfterDiscount).let {
                        if (it > BigDecimal.ZERO) it else sched
                    }.setScale(2, java.math.RoundingMode.HALF_UP)
                    val qty = FinancialCalculator.parseDecimal(row.quantity).max(BigDecimal.ZERO)
                        .setScale(2, java.math.RoundingMode.HALF_UP)
                    val disc = if (sched > BigDecimal.ZERO && sched >= rev) {
                        sched.subtract(rev).multiply(BigDecimal("100"))
                            .divide(sched, 2, java.math.RoundingMode.HALF_UP)
                    } else BigDecimal.ZERO
                    val parsedAmt = FinancialCalculator.parseDecimal(row.amount)
                    val computedAmt = rev.multiply(qty).setScale(2, java.math.RoundingMode.HALF_UP)
                    val finalAmt = if (parsedAmt > BigDecimal.ZERO && computedAmt == BigDecimal.ZERO.setScale(2, java.math.RoundingMode.HALF_UP)) {
                        parsedAmt.setScale(2, java.math.RoundingMode.HALF_UP)
                    } else {
                        computedAmt
                    }
                    row.copy(
                        id = 0L,
                        billId = billId,
                        slNo = idx + 1,
                        itemName = row.itemName.trim(),
                        unit = row.unit.ifBlank { "Kg" },
                        mrpRate = sched.toPlainString(),
                        discountPercent = disc.stripTrailingZeros().toPlainString(),
                        rateAfterDiscount = rev.toPlainString(),
                        quantity = qty.toPlainString(),
                        amount = finalAmt.toPlainString()
                    )
                }
                if (normalized.isNotEmpty()) {
                    db.pmuBillLineDao().insertAll(normalized)
                }
                db.monthlyBillDao().getById(billId)?.let { b ->
                    db.monthlyBillDao().update(
                        b.copy(
                            indentNumber = indentNumber.trim().ifBlank { b.indentNumber },
                            indentDate = indentDate.trim().ifBlank { b.indentDate },
                            status = BillStatus.DRAFT.name,
                            discrepancyApproved = false,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
            }
            syncSingleBillAsync(billId)
            logAudit("SAVE_PMU_BILL", "PMU_BILL", billId.toString(), "Saved ${validRows.size} Commodity Codes PMU bill rows")
            _statusBanner.value = if (isGoogleConnected()) {
                "Saved ${validRows.size} PMU bill item(s) & synced to cloud!"
            } else {
                "Saved ${validRows.size} PMU bill item(s)!"
            }
            onSaved()
        }
    }

    fun selectBill(billId: Long) {
        _activeBillId.value = billId
        val bill = monthlyBills.value.firstOrNull { it.id == billId }
        if (bill != null) {
            _selectedSchoolId.value = bill.schoolId
        }
    }

    fun selectSchool(schoolId: Long) {
        _selectedSchoolId.value = schoolId
        val schoolBill = monthlyBills.value.firstOrNull { it.schoolId == schoolId }
        if (schoolBill != null) {
            _activeBillId.value = schoolBill.id
        }
        val school = schools.value.firstOrNull { it.id == schoolId }
        if (school != null) {
            _statusBanner.value = "Active institution switched to ${school.shortName} (${school.district})."
        }
    }

    fun switchToDeskUser(user: UserEntity) {
        if (!user.isActive) {
            _statusBanner.value = "User '@${user.username}' is inactive. Activate account first."
            return
        }
        _activeDeskUser.value = user
        val role = UserRole.entries.firstOrNull { it.name == user.role } ?: UserRole.OPERATOR
        _activeRole.value = role
        _selectedSchoolId.value = user.assignedSchoolId
        val schoolBill = monthlyBills.value.firstOrNull { it.schoolId == user.assignedSchoolId }
        if (schoolBill != null) {
            _activeBillId.value = schoolBill.id
        }
        logAudit("SWITCH_DESK_USER", "USER", user.id.toString(), "Switched desk to @${user.username} (${user.role}) for ${user.assignedSchoolName}")
        _statusBanner.value = "Operating as @${user.username} • ${user.assignedSchoolName} (${role.displayName})."
    }

    /**
     * Authenticates a desk user with Username + Password (PBKDF2-HMAC-SHA256 verified)
     * and switches the active school/college context automatically.
     */
    fun loginWithDeskCredentials(
        usernameInput: String,
        passwordInput: String,
        onResult: (success: Boolean, message: String) -> Unit
    ) {
        viewModelScope.launch {
            val cleanUser = usernameInput.trim().lowercase()
            if (cleanUser.isBlank() || passwordInput.isBlank()) {
                onResult(false, "Please enter both username and password.")
                return@launch
            }
            val found = withContext(Dispatchers.IO) { db.userDao().findByUsername(cleanUser) }
            if (found == null) {
                onResult(false, "Username '@$cleanUser' not found. Register a new account first.")
                return@launch
            }
            if (!found.isActive) {
                onResult(false, "Account '@$cleanUser' is currently deactivated by Admin.")
                return@launch
            }
            val valid = PasswordHasher.verifyPassword(passwordInput, found.passwordSalt, found.passwordHash)
            if (!valid) {
                onResult(false, "Incorrect password for '@$cleanUser'. Tap Forgot Password to reset via Mobile OTP.")
                return@launch
            }
            switchToDeskUser(found)
            onResult(true, "Welcome ${found.fullName} (@${found.username}) • ${found.assignedSchoolName}")
        }
    }

    /**
     * Registers a new Username + Password + Mobile Number account linked to a School/College.
     */
    fun registerSelfDeskAccount(
        username: String,
        fullName: String,
        mobileNumber: String,
        designation: String,
        role: UserRole,
        password: String,
        schoolId: Long,
        onResult: (success: Boolean, message: String) -> Unit
    ) {
        viewModelScope.launch {
            val cleanUsername = username.trim().lowercase()
            val cleanName = fullName.trim()
            val e164Phone = PhoneOtpAuthHelper.normalizeIndianPhoneE164(mobileNumber)
            when {
                cleanUsername.length < 3 || !cleanUsername.matches(Regex("^[a-z0-9._-]+$")) -> {
                    onResult(false, "Username must be at least 3 chars (letters, numbers, _, ., -).")
                    return@launch
                }
                cleanName.isBlank() -> {
                    onResult(false, "Full name is required.")
                    return@launch
                }
                e164Phone == null -> {
                    onResult(false, "Enter a valid 10-digit Indian mobile number (for OTP password reset).")
                    return@launch
                }
                password.length < 4 -> {
                    onResult(false, "Password must be at least 4 characters.")
                    return@launch
                }
            }

            val existing = withContext(Dispatchers.IO) { db.userDao().findByUsername(cleanUsername) }
            if (existing != null) {
                onResult(false, "Username '@$cleanUsername' is already registered. Choose another username.")
                return@launch
            }

            val targetSchool = schools.value.firstOrNull { it.id == schoolId } ?: schools.value.firstOrNull()
            val salt = PasswordHasher.generateSalt()
            val hash = PasswordHasher.hashPassword(password, salt)
            val newUser = UserEntity(
                username = cleanUsername,
                fullName = cleanName,
                role = role.name,
                passwordHash = hash,
                passwordSalt = salt,
                assignedSchoolId = targetSchool?.id ?: 1L,
                assignedSchoolName = targetSchool?.shortName ?: "TGMRSJC BALKONDA BOYS-1",
                assignedDistrict = targetSchool?.district ?: "NIZAMABAD",
                designation = designation.trim(),
                phoneOrEmail = e164Phone!!,
                isActive = true
            )
            val insertedId = withContext(Dispatchers.IO) { db.userDao().insert(newUser) }
            val persisted = newUser.copy(id = insertedId)
            if (isGoogleConnected()) {
                cloudRepo.syncDeskUser(persisted)
            }
            switchToDeskUser(persisted)
            logAudit("REGISTER_USER", "USER", insertedId.toString(), "Registered @$cleanUsername (${e164Phone}) for ${persisted.assignedSchoolName}")
            onResult(true, "Account '@$cleanUsername' registered & signed in for ${persisted.assignedSchoolName}!")
        }
    }

    /**
     * Looks up a registered user by username or mobile number for Mobile OTP password recovery.
     */
    fun findUserForOtpRecovery(query: String): UserEntity? {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return null
        val lower = trimmed.lowercase()
        val normalizedPhone = PhoneOtpAuthHelper.normalizeIndianPhoneE164(trimmed)
        return users.value.firstOrNull { u ->
            u.username.equals(lower, ignoreCase = true) ||
                (normalizedPhone != null && PhoneOtpAuthHelper.normalizeIndianPhoneE164(u.phoneOrEmail) == normalizedPhone)
        }
    }

    /**
     * Resets a desk user's password after verified Mobile SMS OTP authentication.
     */
    fun resetDeskPasswordAfterOtp(
        targetUser: UserEntity,
        newPassword: String,
        onResult: (success: Boolean, message: String) -> Unit
    ) {
        viewModelScope.launch {
            if (newPassword.length < 4) {
                onResult(false, "New password must be at least 4 characters.")
                return@launch
            }
            val newSalt = PasswordHasher.generateSalt()
            val newHash = PasswordHasher.hashPassword(newPassword, newSalt)
            val updated = targetUser.copy(passwordSalt = newSalt, passwordHash = newHash)
            withContext(Dispatchers.IO) { db.userDao().update(updated) }
            if (isGoogleConnected()) {
                cloudRepo.syncDeskUser(updated)
            }
            logAudit("PASSWORD_RESET_OTP", "USER", targetUser.id.toString(), "Password reset via Mobile OTP for @${targetUser.username}")
            _statusBanner.value = "Password updated for @${targetUser.username}. You can now sign in."
            onResult(true, "Password successfully reset for @${targetUser.username}!")
        }
    }

    fun currentRole(): UserRole = _activeRole.value

    fun switchDeskRole(role: UserRole) {
        _activeRole.value = role
        viewModelScope.launch {
            val gUser = _googleUser.value
            if (gUser != null) {
                val schoolName = withContext(Dispatchers.IO) { db.schoolDao().getAll().firstOrNull()?.shortName ?: "TGMRSJC BALKONDA BOYS-1" }
                cloudRepo.upsertUserProfile(
                    email = gUser.email.orEmpty(),
                    displayName = actorDisplayName(),
                    deskRole = role.name,
                    schoolName = schoolName
                )
            }
            val actorId = _activeDeskUser.value?.id?.toString() ?: gUser?.uid ?: "local"
            logAudit("SWITCH_ROLE", "USER", actorId, "Active desk role set to ${role.displayName}")
            _statusBanner.value = "Desk role updated to ${role.displayName}."
        }
    }

    fun canEditMasters(): Boolean = currentRole() == UserRole.ADMIN || currentRole() == UserRole.OPERATOR
    fun canAuthorizeBankChanges(): Boolean = currentRole() == UserRole.ADMIN || currentRole() == UserRole.OFFICER
    fun canApproveVerification(): Boolean = currentRole() == UserRole.ADMIN || currentRole() == UserRole.OFFICER
    fun canManageUsersAndRestore(): Boolean = currentRole() == UserRole.ADMIN

    // -------------------------------------------------------------------------
    // Optional Cloud Firestore Sync & Cloud Backup / Restore (Requires Google Sign-In)
    // -------------------------------------------------------------------------
    private fun bootstrapCloudProfileAndSync() {
        val gUser = _googleUser.value ?: return
        viewModelScope.launch {
            _cloudSyncState.value = CloudSyncState.Syncing
            val schoolName = withContext(Dispatchers.IO) {
                db.schoolDao().getAll().firstOrNull()?.shortName ?: "TGMRSJC BALKONDA BOYS-1"
            }
            val profileRes = cloudRepo.upsertUserProfile(
                email = gUser.email.orEmpty(),
                displayName = actorDisplayName(),
                deskRole = _activeRole.value.name,
                schoolName = schoolName
            )
            if (profileRes.isFailure) {
                _cloudSyncState.value = CloudSyncState.Error(
                    profileRes.exceptionOrNull()?.message ?: "Unable to connect to Cloud Firestore."
                )
                return@launch
            }
            syncAllToCloud(showBanner = false)
        }
    }

    fun syncAllToCloud(showBanner: Boolean = true) {
        if (!isGoogleConnected()) {
            _cloudSyncState.value = CloudSyncState.Idle
            if (showBanner) {
                _statusBanner.value = "Data is saved locally. Tap Connect Google Cloud Backup to sync online."
            }
            return
        }
        viewModelScope.launch {
            _cloudSyncState.value = CloudSyncState.Syncing
            var hadError: String? = null

            val localBills = withContext(Dispatchers.IO) { db.monthlyBillDao().getAll() }
            val localVendors = withContext(Dispatchers.IO) { db.vendorDao().getAll() }
            val localSchools = withContext(Dispatchers.IO) { db.schoolDao().getAll() }
            val localUsers = withContext(Dispatchers.IO) { db.userDao().getAll() }

            for (school in localSchools) {
                val res = cloudRepo.syncSchool(school)
                if (res.isFailure) hadError = res.exceptionOrNull()?.message
            }

            for (deskUser in localUsers) {
                val res = cloudRepo.syncDeskUser(deskUser)
                if (res.isFailure) hadError = res.exceptionOrNull()?.message
            }

            for (bill in localBills) {
                val entries = withContext(Dispatchers.IO) { db.billEntryDao().getByBillId(bill.id) }
                val pmuLines = withContext(Dispatchers.IO) { db.pmuBillLineDao().getByBillId(bill.id) }
                val summary = FinancialCalculator.summarizeBill(entries, pmuLines)
                val res = cloudRepo.syncBill(bill, summary)
                if (res.isFailure) hadError = res.exceptionOrNull()?.message
            }

            for (vendor in localVendors) {
                val res = cloudRepo.syncVendor(vendor)
                if (res.isFailure) hadError = res.exceptionOrNull()?.message
            }

            if (hadError != null) {
                _cloudSyncState.value = CloudSyncState.Error(hadError)
                if (showBanner) _statusBanner.value = "Cloud sync error: $hadError"
            } else {
                _cloudSyncState.value = CloudSyncState.Synced(
                    syncedBillCount = localBills.size,
                    syncedVendorCount = localVendors.size,
                    backupCount = cloudBackups.value.size
                )
                if (showBanner) {
                    _statusBanner.value = "Synced ${localSchools.size} school(s), ${localUsers.size} user(s), ${localBills.size} bill(s) & ${localVendors.size} vendor(s) to Firebase."
                }
            }
        }
    }

    fun createCloudBackupSnapshot(customLabel: String = "") {
        if (!isGoogleConnected()) {
            _statusBanner.value = "Connect Google Cloud Backup on the Dashboard to save online snapshots, or use Local JSON Backup below."
            return
        }
        viewModelScope.launch {
            _cloudSyncState.value = CloudSyncState.Syncing
            val (json, schoolName, billCount, vendorCount) = withContext(Dispatchers.IO) {
                val exported = BackupRestoreManager.exportToJson(db)
                val sc = db.schoolDao().getAll().firstOrNull()?.shortName ?: "TGMRSJC BALKONDA BOYS-1"
                val bc = db.monthlyBillDao().getAll().size
                val vc = db.vendorDao().getAll().size
                Quad(exported, sc, bc, vc)
            }
            val stamp = SimpleDateFormat("dd MMM yyyy HH:mm", Locale.getDefault()).format(Date())
            val label = customLabel.trim().ifBlank { "$schoolName • $stamp" }
            val res = cloudRepo.saveCloudBackupSnapshot(
                label = label,
                schoolName = schoolName,
                billCount = billCount,
                vendorCount = vendorCount,
                payloadJson = json
            )
            res.fold(
                onSuccess = { docId ->
                    logAudit("CLOUD_BACKUP", "DATABASE", docId, "Saved full cloud snapshot '$label' ($billCount bills, $vendorCount vendors)")
                    _cloudSyncState.value = CloudSyncState.Synced(billCount, vendorCount, cloudBackups.value.size + 1)
                    _statusBanner.value = "Cloud backup saved to Firebase Firestore."
                },
                onFailure = { err ->
                    _cloudSyncState.value = CloudSyncState.Error(err.message ?: "Cloud backup failed")
                    _statusBanner.value = "Cloud backup failed: ${err.message}"
                }
            )
        }
    }

    fun restoreFromCloudBackup(snapshot: CloudBackupSnapshot) {
        if (!canManageUsersAndRestore()) {
            _statusBanner.value = "Only Administrator role can restore cloud backups."
            return
        }
        restoreFromBackupJson(snapshot.payloadJson)
    }

    fun deleteCloudBackup(snapshot: CloudBackupSnapshot) {
        if (!isGoogleConnected()) return
        viewModelScope.launch {
            val res = cloudRepo.deleteCloudBackupSnapshot(snapshot.id)
            res.fold(
                onSuccess = { _statusBanner.value = "Deleted cloud snapshot '${snapshot.label}'." },
                onFailure = { err -> _statusBanner.value = "Could not delete cloud snapshot: ${err.message}" }
            )
        }
    }

    private fun syncSingleBillAsync(billId: Long) {
        if (!isGoogleConnected()) return
        viewModelScope.launch {
            val bill = withContext(Dispatchers.IO) { db.monthlyBillDao().getById(billId) } ?: return@launch
            val entries = withContext(Dispatchers.IO) { db.billEntryDao().getByBillId(billId) }
            val pmuLines = withContext(Dispatchers.IO) { db.pmuBillLineDao().getByBillId(billId) }
            val summary = FinancialCalculator.summarizeBill(entries, pmuLines)
            cloudRepo.syncBill(bill, summary)
        }
    }

    // -------------------------------------------------------------------------
    // Bills & Diet Entries
    // -------------------------------------------------------------------------
    fun createNewMonthlyBill(
        billType: BillType,
        month: String,
        year: Int,
        financialYear: String,
        procNumber: String,
        procDate: String,
        indentNumber: String,
        indentDate: String,
        advancePurpose: String
    ) {
        viewModelScope.launch {
            val schoolId = _selectedSchoolId.value.takeIf { id -> schools.value.any { it.id == id } }
                ?: schools.value.firstOrNull()?.id ?: 1L
            val newId = withContext(Dispatchers.IO) {
                db.monthlyBillDao().insert(
                    MonthlyBillEntity(
                        schoolId = schoolId,
                        billType = billType.name,
                        financialYear = financialYear.ifBlank { "2026-27" },
                        billMonth = month.uppercase(),
                        billYear = year,
                        procNumber = procNumber.trim(),
                        procDate = procDate.trim(),
                        indentNumber = indentNumber.trim(),
                        indentDate = indentDate.trim(),
                        advancePurpose = advancePurpose.ifBlank { "LPG-RICE& MUTTON" },
                        status = BillStatus.DRAFT.name
                    )
                )
            }
            _activeBillId.value = newId
            syncSingleBillAsync(newId)
            logAudit("CREATE_BILL", "BILL", newId.toString(), "Created ${billType.label} for $month $year (FY $financialYear)")
            _statusBanner.value = "Created new bill for $month $year."
        }
    }

    fun updateBillMetadata(bill: MonthlyBillEntity) {
        viewModelScope.launch {
            val updated = bill.copy(
                status = BillStatus.DRAFT.name,
                discrepancyApproved = false,
                updatedAt = System.currentTimeMillis()
            )
            withContext(Dispatchers.IO) { db.monthlyBillDao().update(updated) }
            syncSingleBillAsync(bill.id)
            logAudit("UPDATE_BILL", "BILL", bill.id.toString(), "Updated bill header (${bill.billMonth} ${bill.billYear}, Indent ${bill.indentNumber})")
            _statusBanner.value = "Bill details updated. Re-verification required before official export."
        }
    }

    fun saveBillEntry(entry: BillEntryEntity) {
        viewModelScope.launch {
            val settings = taxSettings.value
            val grossFromExpr = FinancialCalculator.evaluateAdditionExpression(entry.grossBreakdownExpression)
            val effectiveGross = grossFromExpr ?: FinancialCalculator.parseDecimal(entry.grossAmount)
            val calc = FinancialCalculator.calculateBillEntry(
                gross = effectiveGross,
                itPercent = FinancialCalculator.parseDecimal(entry.itPercent),
                gst = FinancialCalculator.parseDecimal(entry.gstAmount),
                otherDeductions = FinancialCalculator.parseDecimal(entry.otherDeductions),
                adjustment = FinancialCalculator.parseDecimal(entry.adjustmentAmount),
                settings = settings
            )
            val normalized = entry.copy(
                accountNumber = entry.accountNumber.trim(),
                ifscCode = entry.ifscCode.trim().uppercase(),
                panNumber = entry.panNumber.trim().uppercase(),
                invoiceNumber = entry.invoiceNumber.trim(),
                grossAmount = calc.grossAmount.toPlainString(),
                itAmount = calc.itAmount.toPlainString(),
                gstAmount = calc.gstAmount.toPlainString(),
                otherDeductions = calc.otherDeductions.toPlainString(),
                adjustmentAmount = calc.adjustmentAmount.toPlainString(),
                netPayableAmount = calc.netPayableAmount.toPlainString(),
                advanceAmount = if (entry.isAdvanceEntry) calc.netPayableAmount.toPlainString() else entry.advanceAmount
            )
            withContext(Dispatchers.IO) {
                if (normalized.id == 0L) {
                    val existing = db.billEntryDao().getByBillId(normalized.billId)
                    db.billEntryDao().insert(normalized.copy(serialNo = existing.size + 1))
                } else {
                    db.billEntryDao().update(normalized)
                }
                db.monthlyBillDao().getById(normalized.billId)?.let { b ->
                    db.monthlyBillDao().update(b.copy(status = BillStatus.DRAFT.name, discrepancyApproved = false, updatedAt = System.currentTimeMillis()))
                }
            }
            syncSingleBillAsync(normalized.billId)
            logAudit("SAVE_ENTRY", "BILL_ENTRY", normalized.billId.toString(), "Saved ${normalized.vendorName}: Gross Rs.${normalized.grossAmount}, IT ${normalized.itPercent}% (Rs.${normalized.itAmount}), Net Rs.${normalized.netPayableAmount}")
            _statusBanner.value = "Saved vendor bill for ${normalized.vendorName}."
        }
    }

    fun deleteBillEntry(entry: BillEntryEntity) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                db.billEntryDao().delete(entry)
                val remaining = db.billEntryDao().getByBillId(entry.billId)
                remaining.forEachIndexed { idx, e ->
                    if (e.serialNo != idx + 1) db.billEntryDao().update(e.copy(serialNo = idx + 1))
                }
            }
            syncSingleBillAsync(entry.billId)
            logAudit("DELETE_ENTRY", "BILL_ENTRY", entry.id.toString(), "Deleted entry ${entry.vendorName} (Rs.${entry.grossAmount})")
            _statusBanner.value = "Removed ${entry.vendorName} from bill."
        }
    }

    // -------------------------------------------------------------------------
    // PMU / Kirana / NACOF Bill Lines (Add Row / Delete Selected Row)
    // -------------------------------------------------------------------------
    fun savePmuLine(line: PmuBillLineEntity) {
        viewModelScope.launch {
            val calc = FinancialCalculator.calculatePmuLine(
                mrp = FinancialCalculator.parseDecimal(line.mrpRate),
                discountPercent = FinancialCalculator.parseDecimal(line.discountPercent),
                quantity = FinancialCalculator.parseDecimal(line.quantity)
            )
            val normalized = line.copy(
                mrpRate = calc.mrp.toPlainString(),
                discountPercent = calc.discountPercent.stripTrailingZeros().toPlainString(),
                rateAfterDiscount = calc.rateAfterDiscount.toPlainString(),
                quantity = calc.quantity.toPlainString(),
                amount = calc.amount.toPlainString()
            )
            withContext(Dispatchers.IO) {
                if (normalized.id == 0L) {
                    val existing = db.pmuBillLineDao().getByBillId(normalized.billId)
                    db.pmuBillLineDao().insert(normalized.copy(slNo = existing.size + 1))
                } else {
                    db.pmuBillLineDao().update(normalized)
                }
                db.monthlyBillDao().getById(normalized.billId)?.let { b ->
                    db.monthlyBillDao().update(b.copy(status = BillStatus.DRAFT.name, discrepancyApproved = false, updatedAt = System.currentTimeMillis()))
                }
            }
            syncSingleBillAsync(normalized.billId)
            logAudit("SAVE_PMU_LINE", "PMU_LINE", normalized.billId.toString(), "Saved PMU item '${normalized.itemName}' Qty ${normalized.quantity} = Rs.${normalized.amount}")
            _statusBanner.value = "Saved PMU item: ${normalized.itemName}"
        }
    }

    fun deletePmuLine(line: PmuBillLineEntity) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                db.pmuBillLineDao().delete(line)
                val remaining = db.pmuBillLineDao().getByBillId(line.billId)
                remaining.forEachIndexed { idx, l ->
                    if (l.slNo != idx + 1) db.pmuBillLineDao().update(l.copy(slNo = idx + 1))
                }
            }
            syncSingleBillAsync(line.billId)
            logAudit("DELETE_PMU_LINE", "PMU_LINE", line.id.toString(), "Deleted PMU item '${line.itemName}'")
            _statusBanner.value = "Deleted PMU row: ${line.itemName}"
        }
    }

    // -------------------------------------------------------------------------
    // Vendor, Bank, School, Rate Master & Tax Settings
    // -------------------------------------------------------------------------
    fun saveVendor(vendor: VendorEntity, bankChangeAuthorizedNote: String = "") {
        viewModelScope.launch {
            val clean = vendor.copy(
                vendorName = vendor.vendorName.trim(),
                consolidatedPartyName = vendor.consolidatedPartyName.ifBlank { vendor.vendorName.trim() },
                bankAccountName = vendor.bankAccountName.trim(),
                accountNumber = vendor.accountNumber.trim(),
                ifscCode = vendor.ifscCode.trim().uppercase(),
                bankName = vendor.bankName.trim().uppercase(),
                branchName = vendor.branchName.trim().uppercase(),
                panNumber = vendor.panNumber.trim().uppercase(),
                updatedAt = System.currentTimeMillis()
            )
            val savedId = withContext(Dispatchers.IO) {
                if (clean.id == 0L) db.vendorDao().insert(clean) else {
                    db.vendorDao().update(clean)
                    clean.id
                }
            }
            if (isGoogleConnected()) {
                cloudRepo.syncVendor(clean.copy(id = savedId))
            }
            val detail = if (bankChangeAuthorizedNote.isNotBlank()) {
                "Authorized bank update for ${clean.vendorName} (A/C ${clean.accountNumber}, IFSC ${clean.ifscCode}): $bankChangeAuthorizedNote"
            } else {
                "Saved vendor ${clean.vendorName} (A/C ${clean.accountNumber}, IFSC ${clean.ifscCode})"
            }
            logAudit("SAVE_VENDOR", "VENDOR", savedId.toString(), detail)
            _statusBanner.value = "Saved vendor: ${clean.vendorName}"
        }
    }

    fun deleteVendor(vendor: VendorEntity) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { db.vendorDao().delete(vendor) }
            if (isGoogleConnected()) {
                cloudRepo.deleteCloudVendor(vendor.id)
            }
            logAudit("DELETE_VENDOR", "VENDOR", vendor.id.toString(), "Deleted vendor ${vendor.vendorName}")
            _statusBanner.value = "Deleted vendor ${vendor.vendorName}."
        }
    }

    fun saveSchool(school: SchoolEntity) {
        viewModelScope.launch {
            val savedId = withContext(Dispatchers.IO) {
                if (school.id == 0L) db.schoolDao().insert(school) else {
                    db.schoolDao().update(school)
                    school.id
                }
            }
            val savedSchool = school.copy(id = savedId)
            val gUser = _googleUser.value
            if (gUser != null) {
                cloudRepo.syncSchool(savedSchool)
                cloudRepo.upsertUserProfile(
                    email = gUser.email.orEmpty(),
                    displayName = actorDisplayName(),
                    deskRole = _activeRole.value.name,
                    schoolName = savedSchool.shortName
                )
            }
            logAudit("SAVE_SCHOOL", "SCHOOL", savedId.toString(), "Updated school master: ${savedSchool.shortName} (${savedSchool.district})")
            _statusBanner.value = "School/College master saved."
        }
    }

    fun registerSchoolOrCollege(
        shortName: String,
        officialName: String,
        district: String,
        category: String,
        place: String,
        financialYear: String,
        setAsActive: Boolean = true,
        allowDuringRegistration: Boolean = false
    ) {
        viewModelScope.launch {
            if (!allowDuringRegistration && !canManageUsersAndRestore()) {
                _statusBanner.value = "Only Administrator can register new schools or colleges."
                return@launch
            }
            val cleanShort = shortName.trim().uppercase()
            val cleanDistrict = district.trim().uppercase()
            if (cleanShort.length < 3 || cleanDistrict.isBlank()) {
                _statusBanner.value = "Institution name and district are required."
                return@launch
            }
            val cleanPlace = place.trim().ifBlank { cleanDistrict }
            val cleanFull = officialName.trim().ifBlank { "$cleanShort, $cleanDistrict District" }
            val cleanCategory = category.trim().ifBlank { "Residential School & Junior College" }
            val cleanFy = financialYear.trim().ifBlank { "2026-27" }

            val newSchool = SchoolEntity(
                name = cleanFull,
                shortName = cleanShort,
                collegeHeaderName = cleanShort,
                nonDrawlSchoolLine = cleanShort,
                nonDrawlPlaceLine = "$cleanPlace, $cleanDistrict Dist",
                principalReceiptTitle = "Principal $cleanShort",
                principalShortPlace = "$cleanDistrict :Dist",
                district = cleanDistrict,
                category = cleanCategory,
                financialYear = cleanFy
            )
            val savedId = withContext(Dispatchers.IO) { db.schoolDao().insert(newSchool) }
            val persisted = newSchool.copy(id = savedId)
            if (isGoogleConnected()) {
                cloudRepo.syncSchool(persisted)
            }
            if (setAsActive) {
                _selectedSchoolId.value = savedId
            }
            logAudit("REGISTER_SCHOOL", "SCHOOL", savedId.toString(), "Registered new institution '$cleanShort' ($cleanCategory, $cleanDistrict)")
            _statusBanner.value = "Registered institution '$cleanShort' ($cleanDistrict)."
        }
    }

    fun deleteSchool(school: SchoolEntity) {
        viewModelScope.launch {
            if (!canManageUsersAndRestore()) {
                _statusBanner.value = "Only Administrator can delete institutions."
                return@launch
            }
            if (schools.value.size <= 1) {
                _statusBanner.value = "At least one School/College must remain registered."
                return@launch
            }
            val hasBills = withContext(Dispatchers.IO) {
                db.monthlyBillDao().getAll().any { it.schoolId == school.id }
            }
            if (hasBills) {
                _statusBanner.value = "Cannot delete '${school.shortName}' while bills exist for this institution."
                return@launch
            }
            withContext(Dispatchers.IO) { db.schoolDao().delete(school) }
            if (isGoogleConnected()) {
                cloudRepo.deleteCloudSchool(school.id)
            }
            if (_selectedSchoolId.value == school.id) {
                schools.value.firstOrNull { it.id != school.id }?.let { _selectedSchoolId.value = it.id }
            }
            logAudit("DELETE_SCHOOL", "SCHOOL", school.id.toString(), "Deleted institution ${school.shortName}")
            _statusBanner.value = "Removed '${school.shortName}'."
        }
    }

    fun saveTaxSettings(settings: TaxSettingsEntity) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { db.taxSettingsDao().upsert(settings) }
            logAudit("SAVE_TAX_SETTINGS", "SETTINGS", "1", "Updated Tax settings (Ind IT ${settings.defaultIndividualItPercent}%, Firm IT ${settings.defaultFirmItPercent}%, Confirm=${settings.requireExplicitItConfirmation})")
            _statusBanner.value = "Tax & deduction rules updated."
        }
    }

    fun savePmuMasterItem(item: PmuItemMasterEntity) {
        viewModelScope.launch {
            val calc = FinancialCalculator.calculatePmuLine(
                mrp = FinancialCalculator.parseDecimal(item.mrpRate),
                discountPercent = FinancialCalculator.parseDecimal(item.discountPercent),
                quantity = BigDecimal.ONE
            )
            val clean = item.copy(
                mrpRate = calc.mrp.toPlainString(),
                finalRate = calc.rateAfterDiscount.toPlainString()
            )
            withContext(Dispatchers.IO) {
                if (clean.id == 0L) db.pmuItemMasterDao().insert(clean) else db.pmuItemMasterDao().update(clean)
            }
            logAudit("SAVE_ITEM_MASTER", "PMU_MASTER", clean.id.toString(), "Saved rate master item ${clean.itemName} @ Rs.${clean.finalRate}")
            _statusBanner.value = "Saved rate master item: ${clean.itemName}"
        }
    }

    // -------------------------------------------------------------------------
    // Compulsory Officer Verification & Document Generation
    // -------------------------------------------------------------------------
    fun approveBillVerification(notes: String) {
        viewModelScope.launch {
            val ctx = activeContext.value
            val bill = ctx.bill ?: return@launch
            val report = ctx.verification ?: return@launch
            val roleName = _activeRole.value.name

            val updated = bill.copy(
                status = if (report.isCompletelyClean) BillStatus.VERIFIED.name else BillStatus.APPROVED.name,
                verifiedBy = "${actorDisplayName()} ($roleName)",
                verifiedAt = System.currentTimeMillis(),
                discrepancyApproved = true,
                discrepancyNotes = notes.trim(),
                updatedAt = System.currentTimeMillis()
            )
            withContext(Dispatchers.IO) { db.monthlyBillDao().update(updated) }
            syncSingleBillAsync(bill.id)
            logAudit(
                "VERIFY_APPROVE",
                "BILL",
                bill.id.toString(),
                "Verification approved by ${actorLabel()}: ${report.passCount} pass, ${report.warningCount} warnings, ${report.errorCount} errors. Notes: $notes"
            )
            _statusBanner.value = "Officer verification recorded. Official PDF & Excel generation unlocked."
        }
    }

    fun generateOfficialDocument(
        docType: OfficialDocumentType,
        format: String,
        onGenerated: (GeneratedFileResult) -> Unit = {}
    ) {
        viewModelScope.launch {
            val ctx = activeContext.value
            val school = ctx.school ?: return@launch
            val bill = ctx.bill ?: return@launch
            val report = ctx.verification
            if (report != null && report.hasIssues && !bill.discrepancyApproved) {
                _statusBanner.value = "Verification found ${report.errorCount} error(s) / ${report.warningCount} warning(s). Review & approve discrepancies first."
                return@launch
            }
            val pkg = BillDocumentPackage(
                school = school,
                bill = bill,
                entries = ctx.entries,
                pmuLines = ctx.pmuLines,
                taxSettings = ctx.taxSettings,
                summary = ctx.summary
            )
            val result = withContext(Dispatchers.IO) {
                val res = DocumentExportManager.generateSingle(appContext, docType, format, pkg)
                db.documentHistoryDao().insert(
                    DocumentHistoryEntity(
                        billId = bill.id,
                        documentType = docType.displayName,
                        format = res.format,
                        fileName = res.file.name,
                        filePath = res.file.absolutePath,
                        billMonth = bill.billMonth,
                        billYear = bill.billYear,
                        grossTotal = if (docType == OfficialDocumentType.NACOF_STOCK_RECEIVED || docType == OfficialDocumentType.KIRANA_PMU_BILL) {
                            ctx.summary.pmuTotalAmount.toPlainString()
                        } else {
                            ctx.summary.totalGross.toPlainString()
                        },
                        netTotal = ctx.summary.totalNetPayable.toPlainString(),
                        generatedBy = actorLabel()
                    )
                )
                res
            }
            _lastGeneratedFile.value = result
            logAudit("GENERATE_DOC", "DOCUMENT", bill.id.toString(), "Generated ${result.format}: ${result.file.name}")
            _statusBanner.value = "Generated ${result.file.name}"
            onGenerated(result)
        }
    }

    fun generateAllDocumentsZip(onGenerated: (File) -> Unit = {}) {
        viewModelScope.launch {
            val ctx = activeContext.value
            val school = ctx.school ?: return@launch
            val bill = ctx.bill ?: return@launch
            val report = ctx.verification
            if (report != null && report.hasIssues && !bill.discrepancyApproved) {
                _statusBanner.value = "Resolve or approve verification discrepancies before exporting full ZIP package."
                return@launch
            }
            val pkg = BillDocumentPackage(
                school = school,
                bill = bill,
                entries = ctx.entries,
                pmuLines = ctx.pmuLines,
                taxSettings = ctx.taxSettings,
                summary = ctx.summary
            )
            val zipFile = withContext(Dispatchers.IO) {
                val (zip, _) = DocumentExportManager.generateAllAsZip(appContext, pkg)
                db.documentHistoryDao().insert(
                    DocumentHistoryEntity(
                        billId = bill.id,
                        documentType = "All 7 Official Documents (PDF + Excel ZIP)",
                        format = "ZIP",
                        fileName = zip.name,
                        filePath = zip.absolutePath,
                        billMonth = bill.billMonth,
                        billYear = bill.billYear,
                        grossTotal = ctx.summary.totalGross.toPlainString(),
                        netTotal = ctx.summary.totalNetPayable.toPlainString(),
                        generatedBy = actorLabel()
                    )
                )
                zip
            }
            _lastGeneratedFile.value = GeneratedFileResult(null, "ZIP", zipFile)
            logAudit("GENERATE_ZIP", "DOCUMENT", bill.id.toString(), "Generated complete ZIP bundle: ${zipFile.name}")
            _statusBanner.value = "Generated ZIP archive with all 14 PDF & Excel files."
            onGenerated(zipFile)
        }
    }

    // -------------------------------------------------------------------------
    // Admin Multi-School New User Registration & Local JSON Backup / Restore
    // -------------------------------------------------------------------------
    fun registerDeskUser(
        username: String,
        fullName: String,
        role: UserRole,
        password: String,
        schoolId: Long,
        designation: String,
        phoneOrEmail: String
    ) {
        viewModelScope.launch {
            if (!canManageUsersAndRestore()) {
                _statusBanner.value = "Only Administrator can register new school/college users."
                return@launch
            }
            val normalizedUsername = username.trim().lowercase()
            if (normalizedUsername.length < 3 || normalizedUsername.length > 40 || !normalizedUsername.matches(Regex("^[a-z0-9._-]+$"))) {
                _statusBanner.value = "Username must be 3–40 characters (letters, numbers, _, ., - only)."
                return@launch
            }
            if (fullName.trim().isEmpty()) {
                _statusBanner.value = "Full name is required."
                return@launch
            }
            if (password.length < 4) {
                _statusBanner.value = "Password / Access PIN must be at least 4 characters."
                return@launch
            }
            val existing = withContext(Dispatchers.IO) { db.userDao().findByUsername(normalizedUsername) }
            if (existing != null) {
                _statusBanner.value = "Username '@$normalizedUsername' is already registered. Choose a unique username."
                return@launch
            }
            val targetSchool = withContext(Dispatchers.IO) {
                db.schoolDao().getById(schoolId) ?: db.schoolDao().getAll().firstOrNull()
            }
            val salt = PasswordHasher.generateSalt()
            val hash = withContext(Dispatchers.Default) { PasswordHasher.hashPassword(password, salt) }
            val entity = UserEntity(
                username = normalizedUsername,
                fullName = fullName.trim(),
                role = role.name,
                passwordHash = hash,
                passwordSalt = salt,
                assignedSchoolId = targetSchool?.id ?: 1L,
                assignedSchoolName = targetSchool?.shortName ?: "TGMRSJC BALKONDA BOYS-1",
                assignedDistrict = targetSchool?.district ?: "NIZAMABAD",
                designation = designation.trim(),
                phoneOrEmail = phoneOrEmail.trim(),
                isActive = true
            )
            try {
                val savedId = withContext(Dispatchers.IO) { db.userDao().insert(entity) }
                val persisted = entity.copy(id = savedId)
                if (isGoogleConnected()) {
                    cloudRepo.syncDeskUser(persisted)
                }
                logAudit(
                    "REGISTER_USER",
                    "USER",
                    savedId.toString(),
                    "Registered @$normalizedUsername (${role.displayName}) for ${persisted.assignedSchoolName} (${persisted.assignedDistrict})"
                )
                _statusBanner.value = "Registered @$normalizedUsername for ${persisted.assignedSchoolName}."
            } catch (_: Exception) {
                _statusBanner.value = "Could not register '@$normalizedUsername': username already exists."
            }
        }
    }

    fun updateDeskUser(
        user: UserEntity,
        fullName: String,
        role: UserRole,
        newPassword: String,
        schoolId: Long,
        designation: String,
        phoneOrEmail: String
    ) {
        viewModelScope.launch {
            if (!canManageUsersAndRestore()) {
                _statusBanner.value = "Only Administrator can update registered users."
                return@launch
            }
            val targetSchool = withContext(Dispatchers.IO) {
                db.schoolDao().getById(schoolId) ?: db.schoolDao().getAll().firstOrNull()
            }
            val (hash, salt) = if (newPassword.length >= 4) {
                val s = PasswordHasher.generateSalt()
                val h = withContext(Dispatchers.Default) { PasswordHasher.hashPassword(newPassword, s) }
                h to s
            } else {
                user.passwordHash to user.passwordSalt
            }
            val updated = user.copy(
                fullName = fullName.trim().ifBlank { user.fullName },
                role = role.name,
                passwordHash = hash,
                passwordSalt = salt,
                assignedSchoolId = targetSchool?.id ?: user.assignedSchoolId,
                assignedSchoolName = targetSchool?.shortName ?: user.assignedSchoolName,
                assignedDistrict = targetSchool?.district ?: user.assignedDistrict,
                designation = designation.trim(),
                phoneOrEmail = phoneOrEmail.trim()
            )
            withContext(Dispatchers.IO) { db.userDao().update(updated) }
            if (isGoogleConnected()) {
                cloudRepo.syncDeskUser(updated)
            }
            if (_activeDeskUser.value?.id == updated.id) {
                _activeDeskUser.value = updated
            }
            logAudit(
                "UPDATE_USER",
                "USER",
                updated.id.toString(),
                "Updated @${updated.username}: ${updated.role} at ${updated.assignedSchoolName}"
            )
            _statusBanner.value = "Updated @${updated.username} (${updated.assignedSchoolName})."
        }
    }

    fun deleteDeskUser(user: UserEntity) {
        viewModelScope.launch {
            if (!canManageUsersAndRestore()) {
                _statusBanner.value = "Only Administrator can remove users."
                return@launch
            }
            withContext(Dispatchers.IO) { db.userDao().delete(user) }
            if (isGoogleConnected()) {
                cloudRepo.deleteCloudDeskUser(user.id)
            }
            if (_activeDeskUser.value?.id == user.id) {
                _activeDeskUser.value = null
            }
            logAudit("DELETE_USER", "USER", user.id.toString(), "Deleted @${user.username} (${user.assignedSchoolName})")
            _statusBanner.value = "Removed user @${user.username}."
        }
    }

    fun toggleUserActive(user: UserEntity) {
        viewModelScope.launch {
            if (!canManageUsersAndRestore()) return@launch
            val updated = user.copy(isActive = !user.isActive)
            withContext(Dispatchers.IO) { db.userDao().update(updated) }
            if (isGoogleConnected()) {
                cloudRepo.syncDeskUser(updated)
            }
            logAudit("TOGGLE_USER", "USER", user.id.toString(), "Set @${user.username} active=${updated.isActive}")
        }
    }

    fun createBackupFile(onReady: (File) -> Unit) {
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                val json = BackupRestoreManager.exportToJson(db)
                val out = File(DocumentExportManager.exportsDir(appContext), "TGMREIS_FMS_Backup_${System.currentTimeMillis()}.json")
                out.writeText(json)
                out
            }
            logAudit("BACKUP_DB", "DATABASE", "ALL", "Exported complete JSON database backup (${file.name})")
            _statusBanner.value = "Local backup created: ${file.name}"
            onReady(file)
        }
    }

    fun restoreFromBackupJson(json: String) {
        viewModelScope.launch {
            if (!canManageUsersAndRestore()) {
                _statusBanner.value = "Only Administrator role can restore database backups."
                return@launch
            }
            val res = withContext(Dispatchers.IO) { BackupRestoreManager.importFromJson(db, json) }
            res.fold(
                onSuccess = { msg ->
                    val firstBill = withContext(Dispatchers.IO) { db.monthlyBillDao().getAll().firstOrNull() }
                    if (firstBill != null) _activeBillId.value = firstBill.id
                    syncAllToCloud(showBanner = false)
                    logAudit("RESTORE_DB", "DATABASE", "ALL", msg)
                    _statusBanner.value = if (isGoogleConnected()) "$msg (Synced to Firebase)" else msg
                },
                onFailure = { err ->
                    _statusBanner.value = "Restore failed: ${err.message}"
                }
            )
        }
    }

    private fun logAudit(action: String, entityType: String, entityId: String, details: String) {
        viewModelScope.launch {
            val actor = actorLabel()
            val role = _activeRole.value.name
            withContext(Dispatchers.IO) {
                db.auditLogDao().insert(
                    AuditLogEntity(
                        username = actor,
                        role = role,
                        action = action,
                        entityType = entityType,
                        entityId = entityId,
                        details = details
                    )
                )
            }
            val gUser = _googleUser.value
            if (gUser != null) {
                cloudRepo.appendCloudAudit(
                    actorEmail = gUser.email.orEmpty(),
                    deskRole = role,
                    action = action,
                    entityType = entityType,
                    entityId = entityId,
                    details = details
                )
            }
        }
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
