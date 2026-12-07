package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.db.SchoolEntity
import com.example.data.db.UserEntity
import com.example.data.db.UserRole
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.PortalHeaderBlue
import com.example.ui.theme.SuccessContainerLight
import com.example.ui.theme.SuccessEmerald
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.launch

/**
 * Pure-white launch screen with direct Username & Password Login,
 * New User Registration (with School/College & Mobile Number),
 * and Forgot Password via Real Mobile SMS OTP (no forced Google Sign-In).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    schools: List<SchoolEntity>,
    users: List<UserEntity>,
    onLoginDesk: (username: String, password: String, onResult: (Boolean, String) -> Unit) -> Unit,
    onRegisterDesk: (
        username: String,
        fullName: String,
        mobile: String,
        designation: String,
        role: UserRole,
        password: String,
        schoolId: Long,
        onResult: (Boolean, String) -> Unit
    ) -> Unit,
    onQuickAddSchool: (shortName: String, officialName: String, district: String, category: String, place: String, fy: String) -> Unit,
    onFindUserForOtp: (query: String) -> UserEntity?,
    onResetPasswordAfterOtp: (UserEntity, String, (Boolean, String) -> Unit) -> Unit
) {
    val context = LocalContext.current
    val tactile = LocalTactileFeedback.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Login, 1 = Register, 2 = Forgot OTP
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var isFeedbackError by remember { mutableStateOf(false) }
    var showAddSchoolDialog by remember { mutableStateOf(false) }

    // Tab 0: Username + Password Login
    var loginUsername by remember { mutableStateOf("") }
    var loginPassword by remember { mutableStateOf("") }
    var showLoginPassword by remember { mutableStateOf(false) }

    // Tab 1: New User Registration
    var regUsername by remember { mutableStateOf("") }
    var regFullName by remember { mutableStateOf("") }
    var regMobile by remember { mutableStateOf("") }
    var regDesignation by remember { mutableStateOf("") }
    var regPassword by remember { mutableStateOf("") }
    var regConfirmPassword by remember { mutableStateOf("") }
    var showRegPassword by remember { mutableStateOf(false) }
    var regRole by remember { mutableStateOf(UserRole.ADMIN) }
    var regSchoolId by remember { mutableLongStateOf(schools.firstOrNull()?.id ?: 1L) }
    var prevSchoolCount by remember { mutableIntStateOf(schools.size) }
    LaunchedEffect(schools) {
        if (schools.size > prevSchoolCount && schools.isNotEmpty()) {
            regSchoolId = schools.last().id
        } else if (schools.none { it.id == regSchoolId } && schools.isNotEmpty()) {
            regSchoolId = schools.first().id
        }
        prevSchoolCount = schools.size
    }

    // Tab 2: Forgot Password -> Mobile SMS OTP
    var recoveryLookup by remember { mutableStateOf("") }
    var matchedUser by remember { mutableStateOf<UserEntity?>(null) }
    var otpState by remember { mutableStateOf<OtpFlowState>(OtpFlowState.Idle) }
    var activeCodeSent by remember { mutableStateOf<OtpFlowState.CodeSent?>(null) }
    var activeAutoVerified by remember { mutableStateOf<OtpFlowState.AutoVerified?>(null) }
    var otpCode by remember { mutableStateOf("") }
    var resetNewPassword by remember { mutableStateOf("") }
    var resetConfirmPassword by remember { mutableStateOf("") }
    var showResetPassword by remember { mutableStateOf(false) }

    val existingUsernames = remember(users) { users.map { it.username.lowercase() }.toSet() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 500.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = PortalHeaderBlue.copy(alpha = 0.12f),
                modifier = Modifier.size(60.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.AccountBalance,
                        contentDescription = "TGMREIS Official Seal",
                        tint = PortalHeaderBlue,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "TGMREIS FMS",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = PortalHeaderBlue,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Telangana Minorities Residential Educational Institutions Society",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(16.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    PrimaryTabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = Color.White,
                        contentColor = PortalHeaderBlue
                    ) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = {
                                tactile?.playTap()
                                selectedTab = 0
                                feedbackMessage = null
                            },
                            text = { Text("Login") },
                            icon = { Icon(Icons.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            modifier = Modifier.testTag("auth_tab_login")
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = {
                                tactile?.playTap()
                                selectedTab = 1
                                feedbackMessage = null
                            },
                            text = { Text("Register") },
                            icon = { Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            modifier = Modifier.testTag("auth_tab_register")
                        )
                        Tab(
                            selected = selectedTab == 2,
                            onClick = {
                                tactile?.playTap()
                                selectedTab = 2
                                feedbackMessage = null
                            },
                            text = { Text("Forgot OTP") },
                            icon = { Icon(Icons.Filled.LockReset, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            modifier = Modifier.testTag("auth_tab_forgot_otp")
                        )
                    }

                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (!feedbackMessage.isNullOrBlank()) {
                            Surface(
                                color = if (isFeedbackError) MaterialTheme.colorScheme.errorContainer else SuccessContainerLight,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (isFeedbackError) MaterialTheme.colorScheme.error.copy(alpha = 0.4f) else SuccessEmerald.copy(alpha = 0.4f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = feedbackMessage!!,
                                    color = if (isFeedbackError) MaterialTheme.colorScheme.error else SuccessEmerald,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        when (selectedTab) {
                            // =================================================
                            // TAB 0: USERNAME & PASSWORD LOGIN
                            // =================================================
                            0 -> {
                                Text(
                                    text = "Username & Password Login",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                OutlinedTextField(
                                    value = loginUsername,
                                    onValueChange = { loginUsername = it.lowercase().replace(" ", "") },
                                    label = { Text("Username") },
                                    placeholder = { Text("Enter username (e.g. admin)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("login_username_input")
                                )
                                OutlinedTextField(
                                    value = loginPassword,
                                    onValueChange = { loginPassword = it },
                                    label = { Text("Password") },
                                    placeholder = { Text("Enter password") },
                                    singleLine = true,
                                    visualTransformation = if (showLoginPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        IconButton(onClick = { showLoginPassword = !showLoginPassword }) {
                                            Icon(
                                                imageVector = if (showLoginPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                contentDescription = "Show or hide password"
                                            )
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("login_password_input")
                                )

                                Button(
                                    onClick = {
                                        tactile?.playTap()
                                        onLoginDesk(loginUsername, loginPassword) { ok, msg ->
                                            isFeedbackError = !ok
                                            feedbackMessage = msg
                                            if (ok) tactile?.playSuccess()
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("login_submit_button"),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Login")
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    TextButton(
                                        onClick = {
                                            tactile?.playTap()
                                            recoveryLookup = loginUsername
                                            selectedTab = 2
                                            feedbackMessage = null
                                        },
                                        modifier = Modifier.testTag("login_forgot_otp_link")
                                    ) {
                                        Text("Forgot Password? OTP")
                                    }
                                    TextButton(
                                        onClick = {
                                            tactile?.playTap()
                                            selectedTab = 1
                                            feedbackMessage = null
                                        },
                                        modifier = Modifier.testTag("login_new_register_link")
                                    ) {
                                        Text("New Registration")
                                    }
                                }

                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "Default Admin Login (or tap Register for new account):",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "admin / admin123  •  operator / oper123  •  officer / off123",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = JetBrainsMono,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }

                            // =================================================
                            // TAB 1: NEW USER REGISTRATION (USERNAME + PASSWORD + MOBILE)
                            // =================================================
                            1 -> {
                                val cleanUser = regUsername.trim().lowercase()
                                val isDup = cleanUser.isNotEmpty() && cleanUser in existingUsernames
                                val phoneValid = PhoneOtpAuthHelper.normalizeIndianPhoneE164(regMobile) != null
                                val pwdMatch = regPassword.isNotEmpty() && regPassword == regConfirmPassword

                                Text(
                                    text = "New User Registration",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Select School / College *", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                    TextButton(
                                        onClick = {
                                            tactile?.playTap()
                                            showAddSchoolDialog = true
                                        },
                                        modifier = Modifier.testTag("reg_add_school_btn")
                                    ) {
                                        Icon(Icons.Filled.AddBusiness, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("+ Add School")
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    schools.forEach { sc ->
                                        FilterChip(
                                            selected = regSchoolId == sc.id,
                                            onClick = {
                                                tactile?.playTap()
                                                regSchoolId = sc.id
                                            },
                                            label = { Text("${sc.shortName} (${sc.district})") }
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = regUsername,
                                    onValueChange = { regUsername = it.lowercase().replace(" ", "_") },
                                    label = { Text("Unique Username * (e.g. balkonda_deo)") },
                                    singleLine = true,
                                    isError = isDup,
                                    supportingText = {
                                        if (isDup) Text("Username already exists. Pick another.")
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("launch_reg_username")
                                )

                                OutlinedTextField(
                                    value = regFullName,
                                    onValueChange = { regFullName = it },
                                    label = { Text("Full Name *") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("launch_reg_fullname")
                                )

                                OutlinedTextField(
                                    value = regMobile,
                                    onValueChange = { regMobile = it.filter { ch -> ch.isDigit() || ch == '+' } },
                                    label = { Text("Mobile Number * (+91 10-digit for OTP)") },
                                    placeholder = { Text("9876543210") },
                                    leadingIcon = { Icon(Icons.Filled.PhoneAndroid, contentDescription = null) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    singleLine = true,
                                    isError = regMobile.isNotBlank() && !phoneValid,
                                    supportingText = {
                                        if (regMobile.isNotBlank() && !phoneValid) {
                                            Text("Enter a valid 10-digit mobile number.")
                                        } else {
                                            Text("Used to send SMS OTP if you forget your password.")
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("launch_reg_mobile")
                                )

                                OutlinedTextField(
                                    value = regDesignation,
                                    onValueChange = { regDesignation = it },
                                    label = { Text("Designation (Principal / DEO / Sr. Asst)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Text("Account Role *", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    UserRole.entries.forEach { r ->
                                        FilterChip(
                                            selected = regRole == r,
                                            onClick = {
                                                tactile?.playTap()
                                                regRole = r
                                            },
                                            label = { Text(r.name) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = regPassword,
                                    onValueChange = { regPassword = it },
                                    label = { Text("Password * (min 4 chars)") },
                                    singleLine = true,
                                    visualTransformation = if (showRegPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        IconButton(onClick = { showRegPassword = !showRegPassword }) {
                                            Icon(
                                                imageVector = if (showRegPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                contentDescription = "Toggle password"
                                            )
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("launch_reg_password")
                                )

                                OutlinedTextField(
                                    value = regConfirmPassword,
                                    onValueChange = { regConfirmPassword = it },
                                    label = { Text("Confirm Password *") },
                                    singleLine = true,
                                    visualTransformation = if (showRegPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    isError = regConfirmPassword.isNotBlank() && !pwdMatch,
                                    supportingText = {
                                        if (regConfirmPassword.isNotBlank() && !pwdMatch) Text("Passwords do not match.")
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("launch_reg_confirm")
                                )

                                Button(
                                    enabled = !isDup && cleanUser.length >= 3 && regFullName.isNotBlank() && phoneValid && regPassword.length >= 4 && pwdMatch,
                                    onClick = {
                                        tactile?.playTap()
                                        onRegisterDesk(
                                            cleanUser,
                                            regFullName,
                                            regMobile,
                                            regDesignation,
                                            regRole,
                                            regPassword,
                                            regSchoolId
                                        ) { ok, msg ->
                                            isFeedbackError = !ok
                                            feedbackMessage = msg
                                            if (ok) tactile?.playSuccess()
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("launch_reg_submit"),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Register & Login")
                                }
                            }

                            // =================================================
                            // TAB 2: FORGOT PASSWORD -> MOBILE SMS OTP
                            // =================================================
                            2 -> {
                                Text(
                                    text = "Forgot Password — Mobile OTP",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Enter your registered username or mobile number to get a 6-digit SMS OTP and reset your password.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                OutlinedTextField(
                                    value = recoveryLookup,
                                    onValueChange = {
                                        recoveryLookup = it
                                        matchedUser = null
                                        otpState = OtpFlowState.Idle
                                        activeCodeSent = null
                                        activeAutoVerified = null
                                    },
                                    label = { Text("Username or Registered Mobile Number") },
                                    placeholder = { Text("e.g. balkonda_deo or 9876543210") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("launch_otp_lookup")
                                )

                                OutlinedButton(
                                    onClick = {
                                        tactile?.playTap()
                                        val found = onFindUserForOtp(recoveryLookup)
                                        matchedUser = found
                                        otpState = OtpFlowState.Idle
                                        activeCodeSent = null
                                        activeAutoVerified = null
                                        if (found == null) {
                                            isFeedbackError = true
                                            feedbackMessage = "No registered user matched '$recoveryLookup'."
                                        } else {
                                            val phone = PhoneOtpAuthHelper.normalizeIndianPhoneE164(found.phoneOrEmail)
                                            if (phone == null) {
                                                isFeedbackError = true
                                                feedbackMessage = "No mobile number saved for '@${found.username}'. Register with a mobile number or ask Admin to add one."
                                            } else {
                                                isFeedbackError = false
                                                feedbackMessage = "Found '@${found.username}' • Mobile: ${PhoneOtpAuthHelper.maskPhone(phone)}"
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("launch_otp_find_btn"),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Find Account")
                                }

                                val target = matchedUser
                                val targetPhone = target?.let { PhoneOtpAuthHelper.normalizeIndianPhoneE164(it.phoneOrEmail) }

                                if (target != null && targetPhone != null) {
                                    val isSending = otpState is OtpFlowState.Sending || otpState is OtpFlowState.Verifying
                                    val codeSent = activeCodeSent
                                    val autoVerified = activeAutoVerified

                                    Button(
                                        enabled = !isSending,
                                        onClick = {
                                            tactile?.playTap()
                                            val activity = PhoneOtpAuthHelper.findActivity(context)
                                            if (activity == null) {
                                                otpState = OtpFlowState.Error("Unable to access host screen for SMS OTP.")
                                            } else {
                                                feedbackMessage = null
                                                PhoneOtpAuthHelper.sendVerificationOtp(
                                                    activity = activity,
                                                    phoneE164 = targetPhone,
                                                    resendToken = codeSent?.resendToken
                                                ) { newState ->
                                                    otpState = newState
                                                    when (newState) {
                                                        is OtpFlowState.CodeSent -> {
                                                            activeCodeSent = newState
                                                            tactile?.playSuccess()
                                                        }
                                                        is OtpFlowState.AutoVerified -> {
                                                            activeAutoVerified = newState
                                                            tactile?.playSuccess()
                                                        }
                                                        else -> Unit
                                                    }
                                                }
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth().testTag("launch_otp_send_btn"),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        if (otpState is OtpFlowState.Sending) {
                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                                            Spacer(Modifier.width(8.dp))
                                            Text("Sending SMS OTP...")
                                        } else {
                                            Icon(Icons.Filled.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text(if (codeSent != null) "Resend SMS OTP" else "Send SMS OTP to ${PhoneOtpAuthHelper.maskPhone(targetPhone)}")
                                        }
                                    }

                                    if (otpState is OtpFlowState.Error) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.errorContainer,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = (otpState as OtpFlowState.Error).message,
                                                color = MaterialTheme.colorScheme.error,
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.padding(12.dp)
                                            )
                                        }
                                    }

                                    if (codeSent != null || autoVerified != null) {
                                        if (autoVerified != null) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = SuccessEmerald)
                                                Text(
                                                    "OTP verified automatically! Enter your new password.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = SuccessEmerald,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        } else {
                                            OutlinedTextField(
                                                value = otpCode,
                                                onValueChange = { otpCode = it.filter(Char::isDigit).take(6) },
                                                label = { Text("Enter 6-Digit SMS OTP *") },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                singleLine = true,
                                                modifier = Modifier.fillMaxWidth().testTag("launch_otp_code")
                                            )
                                        }

                                        OutlinedTextField(
                                            value = resetNewPassword,
                                            onValueChange = { resetNewPassword = it },
                                            label = { Text("New Password * (min 4 chars)") },
                                            singleLine = true,
                                            visualTransformation = if (showResetPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                            trailingIcon = {
                                                IconButton(onClick = { showResetPassword = !showResetPassword }) {
                                                    Icon(
                                                        imageVector = if (showResetPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                        contentDescription = "Toggle password"
                                                    )
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth().testTag("launch_otp_new_pwd")
                                        )

                                        OutlinedTextField(
                                            value = resetConfirmPassword,
                                            onValueChange = { resetConfirmPassword = it },
                                            label = { Text("Confirm New Password *") },
                                            singleLine = true,
                                            visualTransformation = if (showResetPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                            isError = resetConfirmPassword.isNotBlank() && resetNewPassword != resetConfirmPassword,
                                            modifier = Modifier.fillMaxWidth().testTag("launch_otp_confirm_pwd")
                                        )

                                        val canReset = !isSending &&
                                            resetNewPassword.length >= 4 &&
                                            resetNewPassword == resetConfirmPassword &&
                                            (autoVerified != null || otpCode.length == 6)

                                        Button(
                                            enabled = canReset,
                                            onClick = {
                                                tactile?.playTap()
                                                scope.launch {
                                                    otpState = OtpFlowState.Verifying
                                                    val cred = autoVerified?.credential
                                                        ?: PhoneAuthProvider.getCredential(codeSent!!.verificationId, otpCode)
                                                    val res = PhoneOtpAuthHelper.verifyOtpCredential(cred)
                                                    res.fold(
                                                        onSuccess = {
                                                            onResetPasswordAfterOtp(target, resetNewPassword) { ok, msg ->
                                                                isFeedbackError = !ok
                                                                feedbackMessage = msg
                                                                otpState = OtpFlowState.Idle
                                                                if (ok) {
                                                                    tactile?.playSuccess()
                                                                    loginUsername = target.username
                                                                    loginPassword = ""
                                                                    otpCode = ""
                                                                    resetNewPassword = ""
                                                                    resetConfirmPassword = ""
                                                                    activeCodeSent = null
                                                                    activeAutoVerified = null
                                                                    selectedTab = 0
                                                                }
                                                            }
                                                        },
                                                        onFailure = { err ->
                                                            otpState = OtpFlowState.Error(err.message ?: "OTP verification failed.")
                                                        }
                                                    )
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("launch_otp_verify_btn"),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text("Verify OTP & Reset Password")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddSchoolDialog) {
        RegisterSchoolDialog(
            onDismiss = { showAddSchoolDialog = false },
            onConfirm = { shortName, fullName, district, category, place, fy ->
                onQuickAddSchool(shortName, fullName, district, category, place, fy)
                showAddSchoolDialog = false
            }
        )
    }
}
