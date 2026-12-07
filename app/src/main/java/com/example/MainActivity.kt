package com.example

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.MenuOpen
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.configureAppCheck
import com.example.data.db.UserEntity
import com.example.documents.DocumentExportManager
import com.example.ui.AiAutoFillScreen
import com.example.ui.AnimatedFmsRail
import com.example.ui.BackupRestoreScreen
import com.example.ui.DashboardScreen
import com.example.ui.DeskAccountAccessScreen
import com.example.ui.DocumentsAndVerifyScreen
import com.example.ui.FinancialEntryScreen
import com.example.ui.FmsDestination
import com.example.ui.FmsViewModel
import com.example.ui.GoogleAuthHelper
import com.example.ui.LocalTactileFeedback
import com.example.ui.LoginScreen
import com.example.ui.MonthlyReportsAndCalcScreen
import com.example.ui.PmuKiranaScreen
import com.example.ui.PreviousBillsScreen
import com.example.ui.ProvideTactileFeedback
import com.example.ui.SettingsAdminScreen
import com.example.ui.VendorMasterScreen
import com.example.ui.theme.TgmreisFmsTheme
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure Firebase App Check with launch intent BEFORE UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            TgmreisFmsTheme {
                ProvideTactileFeedback {
                    TgmreisAuthGate()
                }
            }
        }
    }
}

private data class NavTab(
    val dest: FmsDestination,
    val label: String,
    val icon: ImageVector,
    val tag: String
)

@Composable
fun TgmreisAuthGate() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val application = context.applicationContext as Application
    val fmsViewModel: FmsViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                FmsViewModel(appContext = application)
            }
        }
    )

    val isSeeded by fmsViewModel.isSeeded.collectAsStateWithLifecycle()
    val activeDeskUser by fmsViewModel.activeDeskUser.collectAsStateWithLifecycle()
    val schools by fmsViewModel.schools.collectAsStateWithLifecycle()
    val users by fmsViewModel.users.collectAsStateWithLifecycle()
    val googleUser by fmsViewModel.googleUser.collectAsStateWithLifecycle()

    if (!isSeeded) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val deskUser = activeDeskUser
    if (deskUser == null) {
        LoginScreen(
            schools = schools,
            users = users,
            onLoginDesk = { u, p, cb -> fmsViewModel.loginWithDeskCredentials(u, p, cb) },
            onRegisterDesk = { u, full, mob, desig, role, pwd, scId, cb ->
                fmsViewModel.registerSelfDeskAccount(u, full, mob, desig, role, pwd, scId, cb)
            },
            onQuickAddSchool = { short, full, dist, cat, place, fy ->
                fmsViewModel.registerSchoolOrCollege(
                    shortName = short,
                    officialName = full,
                    district = dist,
                    category = cat,
                    place = place,
                    financialYear = fy,
                    setAsActive = true,
                    allowDuringRegistration = true
                )
            },
            onFindUserForOtp = { fmsViewModel.findUserForOtpRecovery(it) },
            onResetPasswordAfterOtp = { target, newPwd, cb ->
                fmsViewModel.resetDeskPasswordAfterOtp(target, newPwd, cb)
            }
        )
    } else {
        TgmreisFmsShell(
            viewModel = fmsViewModel,
            activeDeskUser = deskUser,
            googleUser = googleUser,
            onConnectGoogleCloud = {
                scope.launch {
                    GoogleAuthHelper.signInWithGoogle(context)
                }
            },
            onSignOut = {
                fmsViewModel.logoutDeskSession()
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TgmreisFmsShell(
    viewModel: FmsViewModel,
    activeDeskUser: UserEntity,
    googleUser: FirebaseUser?,
    onConnectGoogleCloud: () -> Unit,
    onSignOut: () -> Unit
) {
    val activeRole by viewModel.activeRole.collectAsStateWithLifecycle()
    val schools by viewModel.schools.collectAsStateWithLifecycle()
    val selectedSchoolId by viewModel.selectedSchoolId.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val activeContext by viewModel.activeContext.collectAsStateWithLifecycle()
    val bills by viewModel.monthlyBills.collectAsStateWithLifecycle()
    val allEntries by viewModel.allBillEntries.collectAsStateWithLifecycle()
    val allPmuLines by viewModel.allPmuLines.collectAsStateWithLifecycle()
    val vendors by viewModel.vendors.collectAsStateWithLifecycle()
    val rateMaster by viewModel.pmuRateMaster.collectAsStateWithLifecycle()
    val docHistory by viewModel.documentHistory.collectAsStateWithLifecycle()
    val users by viewModel.users.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val lastGenerated by viewModel.lastGeneratedFile.collectAsStateWithLifecycle()
    val activeBillId by viewModel.activeBillId.collectAsStateWithLifecycle()
    val cloudSyncState by viewModel.cloudSyncState.collectAsStateWithLifecycle()
    val cloudBackups by viewModel.cloudBackups.collectAsStateWithLifecycle()
    val aiUiState by viewModel.aiUiState.collectAsStateWithLifecycle()
    val pmuScanLoading by viewModel.pmuScanLoading.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val tactile = LocalTactileFeedback.current
    var currentDest by remember { mutableStateOf<FmsDestination>(FmsDestination.Dashboard) }
    var isRailExpanded by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    // SAF Save-to-Device launcher (Zero storage permissions needed)
    var pendingSaveFile by remember { mutableStateOf<File?>(null) }
    val saveDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val src = pendingSaveFile
        if (uri != null && src != null && src.exists()) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    src.inputStream().use { input -> input.copyTo(out) }
                }
            } catch (_: Exception) {
            }
        }
        pendingSaveFile = null
    }

    // SAF Restore JSON launcher
    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (!json.isNullOrBlank()) {
                    viewModel.restoreFromBackupJson(json)
                }
            } catch (_: Exception) {
            }
        }
    }

    fun launchSaveFile(file: File) {
        pendingSaveFile = file
        saveDocLauncher.launch(file.name)
    }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    val primaryTabs = listOf(
        NavTab(FmsDestination.Dashboard, "Home", Icons.Filled.Dashboard, "nav_home"),
        NavTab(FmsDestination.FinancialEntry, "Diet Entry", Icons.Filled.EditNote, "nav_entry"),
        NavTab(FmsDestination.PmuKirana, "PMU/Kirana", Icons.Filled.Inventory2, "nav_pmu"),
        NavTab(FmsDestination.Documents, "Docs", Icons.Filled.Description, "nav_docs"),
        NavTab(FmsDestination.Vendors, "Vendors", Icons.Filled.Storefront, "nav_vendors")
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 760.dp

        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = currentDest.title,
                            style = MaterialTheme.typography.titleMedium
                        )
                    },
                    navigationIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    tactile?.playRailToggle()
                                    isRailExpanded = !isRailExpanded
                                },
                                modifier = Modifier.testTag("toggle_rail_button")
                            ) {
                                Icon(
                                    imageVector = if (isRailExpanded) Icons.AutoMirrored.Filled.MenuOpen else Icons.Filled.Menu,
                                    contentDescription = if (isRailExpanded) "Collapse Navigation Rail" else "Expand Navigation Rail"
                                )
                            }
                            if (currentDest != FmsDestination.Dashboard) {
                                IconButton(
                                    onClick = {
                                        tactile?.playTap()
                                        currentDest = FmsDestination.Dashboard
                                    },
                                    modifier = Modifier.testTag("top_back_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Dashboard")
                                }
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                tactile?.playTap()
                                currentDest = FmsDestination.DeskAccess
                            },
                            modifier = Modifier.testTag("top_desk_access_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ManageAccounts,
                                contentDescription = "User Login, Register & OTP Reset",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { tactile?.toggleSound() },
                            modifier = Modifier.testTag("toggle_sound_button")
                        ) {
                            val soundOn = tactile?.soundEnabled != false
                            Icon(
                                imageVector = if (soundOn) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                contentDescription = if (soundOn) "Tap Sound On" else "Tap Sound Off",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = "@${activeDeskUser.username}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                        IconButton(
                            onClick = {
                                tactile?.playTap()
                                onSignOut()
                            },
                            modifier = Modifier.testTag("logout_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Sign Out",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.primary,
                        navigationIconContentColor = MaterialTheme.colorScheme.primary
                    )
                )
            },
            bottomBar = {
                if (!isWideScreen) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        primaryTabs.forEach { tab ->
                            NavigationBarItem(
                                selected = currentDest == tab.dest,
                                onClick = {
                                    tactile?.playTap()
                                    isRailExpanded = false
                                    currentDest = tab.dest
                                },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            },
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                AnimatedFmsRail(
                    expanded = isRailExpanded,
                    isWideScreen = isWideScreen,
                    currentDest = currentDest,
                    schoolName = activeContext.school?.shortName.orEmpty(),
                    onSelectDestination = { dest ->
                        currentDest = dest
                        if (!isWideScreen) isRailExpanded = false
                    }
                )

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (currentDest) {
                        FmsDestination.Dashboard -> DashboardScreen(
                            contextState = activeContext,
                            schools = schools,
                            activeSchoolId = selectedSchoolId,
                            allBills = bills,
                            vendorCount = vendors.size,
                            userCount = users.size,
                            docHistoryCount = docHistory.size,
                            activeDeskUserName = activeDeskUser.username,
                            userEmail = googleUser?.email.orEmpty(),
                            cloudSyncState = cloudSyncState,
                            onSyncNow = { viewModel.syncAllToCloud(showBanner = true) },
                            onConnectGoogleCloud = onConnectGoogleCloud,
                            onSelectSchool = { viewModel.selectSchool(it) },
                            onNavigate = { currentDest = it },
                            onSelectBill = { viewModel.selectBill(it) }
                        )

                        FmsDestination.FinancialEntry -> FinancialEntryScreen(
                            contextState = activeContext,
                            vendors = vendors,
                            canAuthorizeBankOverride = viewModel.canAuthorizeBankChanges(),
                            onSaveEntry = { viewModel.saveBillEntry(it) },
                            onDeleteEntry = { viewModel.deleteBillEntry(it) },
                            onUpdateBillHeader = { viewModel.updateBillMetadata(it) },
                            onCreateNewBill = { type, month, year, fy, procNo, procDate, indentNo, indentDate, advPurpose ->
                                viewModel.createNewMonthlyBill(type, month, year, fy, procNo, procDate, indentNo, indentDate, advPurpose)
                            },
                            onBack = { currentDest = FmsDestination.Dashboard }
                        )

                        FmsDestination.PmuKirana -> PmuKiranaScreen(
                            contextState = activeContext,
                            rateMaster = rateMaster,
                            scanLoadingText = pmuScanLoading,
                            onScanPaperBill = { bmp, onDone -> viewModel.scanPaperBillDirectToPmu(bmp, onDone) },
                            onDictateVoice = { text, onDone -> viewModel.dictateVoiceDirectToPmu(text, onDone) },
                            onSaveAllRows = { billId, indentNo, indentDate, rows ->
                                viewModel.savePmuBillRowsBatch(billId, indentNo, indentDate, rows)
                            },
                            onOpenOfficialDocs = { currentDest = FmsDestination.Documents },
                            onBack = { currentDest = FmsDestination.Dashboard }
                        )

                        FmsDestination.Vendors -> VendorMasterScreen(
                            vendors = vendors,
                            rateMaster = rateMaster,
                            canAuthorizeBankChanges = viewModel.canAuthorizeBankChanges(),
                            onSaveVendor = { v, note -> viewModel.saveVendor(v, note) },
                            onDeleteVendor = { viewModel.deleteVendor(it) },
                            onSaveRateMasterItem = { viewModel.savePmuMasterItem(it) },
                            onBack = { currentDest = FmsDestination.Dashboard }
                        )

                        FmsDestination.Documents -> DocumentsAndVerifyScreen(
                            contextState = activeContext,
                            lastGenerated = lastGenerated,
                            onApproveVerification = { viewModel.approveBillVerification(it) },
                            onGenerateDoc = { type, fmt, cb -> viewModel.generateOfficialDocument(type, fmt, cb) },
                            onGenerateAllZip = { cb -> viewModel.generateAllDocumentsZip(cb) },
                            onSaveToDevice = { file -> launchSaveFile(file) },
                            onBack = { currentDest = FmsDestination.Dashboard }
                        )

                        FmsDestination.PreviousBills -> PreviousBillsScreen(
                            bills = bills,
                            activeBillId = activeBillId,
                            history = docHistory,
                            onSelectBill = { viewModel.selectBill(it) },
                            onOpenBillEntry = { currentDest = FmsDestination.FinancialEntry },
                            onSaveFile = { launchSaveFile(it) },
                            onBack = { currentDest = FmsDestination.Dashboard }
                        )

                        FmsDestination.Reports -> MonthlyReportsAndCalcScreen(
                            bills = bills,
                            allEntries = allEntries,
                            allPmuLines = allPmuLines,
                            taxSettings = activeContext.taxSettings,
                            onBack = { currentDest = FmsDestination.Dashboard }
                        )

                        FmsDestination.BackupRestore -> BackupRestoreScreen(
                            canRestore = viewModel.canManageUsersAndRestore(),
                            isGoogleConnected = googleUser != null,
                            billCount = bills.size,
                            vendorCount = vendors.size,
                            cloudBackups = cloudBackups,
                            onConnectGoogleCloud = onConnectGoogleCloud,
                            onCreateCloudBackup = { label -> viewModel.createCloudBackupSnapshot(label) },
                            onRestoreCloudBackup = { snap -> viewModel.restoreFromCloudBackup(snap) },
                            onDeleteCloudBackup = { snap -> viewModel.deleteCloudBackup(snap) },
                            onCreateBackup = { cb -> viewModel.createBackupFile(cb) },
                            onSaveBackupToDevice = { file -> launchSaveFile(file) },
                            onPickRestoreFile = { restoreBackupLauncher.launch(arrayOf(DocumentExportManager.MIME_JSON, "*/*")) },
                            onBack = { currentDest = FmsDestination.Dashboard }
                        )

                        FmsDestination.Settings -> SettingsAdminScreen(
                            schools = schools,
                            activeSchoolId = selectedSchoolId,
                            taxSettings = activeContext.taxSettings,
                            users = users,
                            auditLogs = auditLogs,
                            activeRole = activeRole,
                            activeDeskUser = activeDeskUser,
                            signedInEmail = googleUser?.email?.ifBlank { null } ?: "@${activeDeskUser.username} (Desk Login)",
                            canManageUsers = viewModel.canManageUsersAndRestore(),
                            onSwitchDeskRole = { viewModel.switchDeskRole(it) },
                            onSwitchToDeskUser = { viewModel.switchToDeskUser(it) },
                            onSelectSchool = { viewModel.selectSchool(it) },
                            onRegisterSchool = { shortName, official, dist, cat, place, fy ->
                                viewModel.registerSchoolOrCollege(shortName, official, dist, cat, place, fy)
                            },
                            onSaveSchool = { viewModel.saveSchool(it) },
                            onDeleteSchool = { viewModel.deleteSchool(it) },
                            onSaveTaxSettings = { viewModel.saveTaxSettings(it) },
                            onRegisterUser = { u, f, r, p, scId, desig, contact ->
                                viewModel.registerDeskUser(u, f, r, p, scId, desig, contact)
                            },
                            onUpdateUser = { target, f, r, p, scId, desig, contact ->
                                viewModel.updateDeskUser(target, f, r, p, scId, desig, contact)
                            },
                            onToggleUserActive = { viewModel.toggleUserActive(it) },
                            onDeleteUser = { viewModel.deleteDeskUser(it) },
                            onBack = { currentDest = FmsDestination.Dashboard }
                        )

                        FmsDestination.AiAutoFill -> AiAutoFillScreen(
                            contextState = activeContext,
                            vendors = vendors,
                            aiUiState = aiUiState,
                            onExtractFromVoice = { viewModel.extractBillFromVoice(it) },
                            onExtractFromImage = { bmp, hint -> viewModel.extractBillFromImage(bmp, hint) },
                            onApplyExtractedData = { data, openDocs ->
                                viewModel.applyExtractedAiData(data) {
                                    currentDest = when {
                                        openDocs -> FmsDestination.Documents
                                        data.pmuItems.isNotEmpty() && data.dietEntries.isEmpty() -> FmsDestination.PmuKirana
                                        else -> FmsDestination.FinancialEntry
                                    }
                                }
                            },
                            onClearAiState = { viewModel.clearAiState() },
                            onBack = { currentDest = FmsDestination.Dashboard }
                        )

                        FmsDestination.DeskAccess -> DeskAccountAccessScreen(
                            schools = schools,
                            activeSchoolId = selectedSchoolId,
                            users = users,
                            activeDeskUser = activeDeskUser,
                            onLoginDesk = { u, p, cb -> viewModel.loginWithDeskCredentials(u, p, cb) },
                            onRegisterDesk = { u, full, mob, desig, role, pwd, scId, cb ->
                                viewModel.registerSelfDeskAccount(u, full, mob, desig, role, pwd, scId, cb)
                            },
                            onFindUserForOtp = { viewModel.findUserForOtpRecovery(it) },
                            onResetPasswordAfterOtp = { target, newPwd, cb ->
                                viewModel.resetDeskPasswordAfterOtp(target, newPwd, cb)
                            },
                            onSignedInDone = { currentDest = FmsDestination.Dashboard },
                            onBack = { currentDest = FmsDestination.Dashboard }
                        )
                    }
                }
            }
        }
    }
}
