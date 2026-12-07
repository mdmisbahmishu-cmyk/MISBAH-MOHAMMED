package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeskAccountAccessScreen(
    schools: List<SchoolEntity>,
    activeSchoolId: Long,
    users: List<UserEntity>,
    activeDeskUser: UserEntity?,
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
    onFindUserForOtp: (query: String) -> UserEntity?,
    onResetPasswordAfterOtp: (UserEntity, String, (Boolean, String) -> Unit) -> Unit,
    onSignedInDone: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val tactile = LocalTactileFeedback.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Login, 1 = Register, 2 = Forgot OTP
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var isFeedbackError by remember { mutableStateOf(false) }

    // Tab 0: Username + Password Login state
    var loginUsername by remember { mutableStateOf(activeDeskUser?.username ?: "") }
    var loginPassword by remember { mutableStateOf("") }
    var showLoginPassword by remember { mutableStateOf(false) }

    // Tab 1: New User Registration state
    var regUsername by remember { mutableStateOf("") }
    var regFullName by remember { mutableStateOf("") }
    var regMobile by remember { mutableStateOf("") }
    var regDesignation by remember { mutableStateOf("") }
    var regPassword by remember { mutableStateOf("") }
    var regConfirmPassword by remember { mutableStateOf("") }
    var showRegPassword by remember { mutableStateOf(false) }
    var regRole by remember { mutableStateOf(UserRole.OPERATOR) }
    var regSchoolId by remember(schools, activeSchoolId) {
        mutableLongStateOf(schools.firstOrNull { it.id == activeSchoolId }?.id ?: schools.firstOrNull()?.id ?: 1L)
    }

    // Tab 2: Forgot Password via Mobile SMS OTP state
    var recoveryLookup by remember { mutableStateOf("") }
    var matchedRecoveryUser by remember { mutableStateOf<UserEntity?>(null) }
    var otpState by remember { mutableStateOf<OtpFlowState>(OtpFlowState.Idle) }
    var activeCodeSent by remember { mutableStateOf<OtpFlowState.CodeSent?>(null) }
    var activeAutoVerified by remember { mutableStateOf<OtpFlowState.AutoVerified?>(null) }
    var otpCode by remember { mutableStateOf("") }
    var resetNewPassword by remember { mutableStateOf("") }
    var resetConfirmPassword by remember { mutableStateOf("") }
    var showResetPassword by remember { mutableStateOf(false) }

    val existingUsernames = remember(users) { users.map { it.username.lowercase() }.toSet() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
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
                modifier = Modifier.testTag("desk_tab_login")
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
                modifier = Modifier.testTag("desk_tab_register")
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
                modifier = Modifier.testTag("desk_tab_forgot_otp")
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!feedbackMessage.isNullOrBlank()) {
                item {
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
            }

            when (selectedTab) {
                // =============================================================
                // TAB 0: USERNAME + PASSWORD LOGIN
                // =============================================================
                0 -> item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Desk Username & Password Login",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Sign in with your school/college username to switch directly to your institution desk.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            OutlinedTextField(
                                value = loginUsername,
                                onValueChange = { loginUsername = it.lowercase().replace(" ", "") },
                                label = { Text("Username") },
                                placeholder = { Text("e.g. admin or nzb_g1_deo") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("desk_login_username")
                            )

                            OutlinedTextField(
                                value = loginPassword,
                                onValueChange = { loginPassword = it },
                                label = { Text("Password") },
                                singleLine = true,
                                visualTransformation = if (showLoginPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { showLoginPassword = !showLoginPassword }) {
                                        Icon(
                                            imageVector = if (showLoginPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = "Toggle password visibility"
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().testTag("desk_login_password")
                            )

                            Button(
                                onClick = {
                                    tactile?.playTap()
                                    onLoginDesk(loginUsername, loginPassword) { ok, msg ->
                                        isFeedbackError = !ok
                                        feedbackMessage = msg
                                        if (ok) {
                                            tactile?.playSuccess()
                                            onSignedInDone()
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("desk_login_submit"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Login with Username")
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
                                    modifier = Modifier.testTag("goto_forgot_otp_button")
                                ) {
                                    Text("Forgot Password? Get Mobile OTP")
                                }
                                TextButton(
                                    onClick = {
                                        tactile?.playTap()
                                        selectedTab = 1
                                        feedbackMessage = null
                                    }
                                ) {
                                    Text("New User?")
                                }
                            }
                        }
                    }
                }

                // =============================================================
                // TAB 1: NEW USER REGISTRATION (USERNAME + PASSWORD + MOBILE)
                // =============================================================
                1 -> item {
                    val cleanRegUser = regUsername.trim().lowercase()
                    val isDuplicate = cleanRegUser.isNotEmpty() && cleanRegUser in existingUsernames
                    val phoneValid = PhoneOtpAuthHelper.normalizeIndianPhoneE164(regMobile) != null
                    val pwdMatch = regPassword.isNotEmpty() && regPassword == regConfirmPassword

                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "New User Registration",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Create a unique username, password, and mobile number (used for SMS OTP password recovery).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Text("Select School / College *", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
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
                                isError = isDuplicate,
                                supportingText = {
                                    if (isDuplicate) Text("Username already taken. Choose another.")
                                },
                                modifier = Modifier.fillMaxWidth().testTag("self_reg_username")
                            )

                            OutlinedTextField(
                                value = regFullName,
                                onValueChange = { regFullName = it },
                                label = { Text("Full Name *") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("self_reg_fullname")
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
                                        Text("Enter a valid 10-digit mobile number (e.g. 9876543210).")
                                    } else {
                                        Text("OTP will be sent to this mobile number if you forget your password.")
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().testTag("self_reg_mobile")
                            )

                            OutlinedTextField(
                                value = regDesignation,
                                onValueChange = { regDesignation = it },
                                label = { Text("Designation (Principal / DEO / Clerk)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Text("Desk Role *", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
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
                                modifier = Modifier.fillMaxWidth().testTag("self_reg_password")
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
                                modifier = Modifier.fillMaxWidth().testTag("self_reg_confirm_password")
                            )

                            Button(
                                enabled = !isDuplicate && cleanRegUser.length >= 3 && regFullName.isNotBlank() && phoneValid && regPassword.length >= 4 && pwdMatch,
                                onClick = {
                                    tactile?.playTap()
                                    onRegisterDesk(
                                        cleanRegUser,
                                        regFullName,
                                        regMobile,
                                        regDesignation,
                                        regRole,
                                        regPassword,
                                        regSchoolId
                                    ) { ok, msg ->
                                        isFeedbackError = !ok
                                        feedbackMessage = msg
                                        if (ok) {
                                            tactile?.playSuccess()
                                            onSignedInDone()
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("self_reg_submit"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Register Account")
                            }
                        }
                    }
                }

                // =============================================================
                // TAB 2: FORGOT PASSWORD → REAL MOBILE SMS OTP RESET
                // =============================================================
                2 -> item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Forgot Password — Mobile SMS OTP",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Enter your registered username or mobile number to receive a 6-digit Firebase SMS OTP and set a new password.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            OutlinedTextField(
                                value = recoveryLookup,
                                onValueChange = {
                                    recoveryLookup = it
                                    matchedRecoveryUser = null
                                    otpState = OtpFlowState.Idle
                                    activeCodeSent = null
                                    activeAutoVerified = null
                                },
                                label = { Text("Username or Registered Mobile Number") },
                                placeholder = { Text("e.g. balkonda_deo or 9876543210") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("otp_lookup_input")
                            )

                            OutlinedButton(
                                onClick = {
                                    tactile?.playTap()
                                    val found = onFindUserForOtp(recoveryLookup)
                                    matchedRecoveryUser = found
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
                                            feedbackMessage = "User '@${found.username}' does not have a 10-digit mobile number saved. Ask your Admin to add your mobile number in Settings → Users."
                                        } else {
                                            isFeedbackError = false
                                            feedbackMessage = "Account '@${found.username}' found. Registered mobile: ${PhoneOtpAuthHelper.maskPhone(phone)}"
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().testTag("otp_find_account_button"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Find My Account")
                            }

                            val target = matchedRecoveryUser
                            val targetPhone = target?.let { PhoneOtpAuthHelper.normalizeIndianPhoneE164(it.phoneOrEmail) }

                            if (target != null && targetPhone != null) {
                                Surface(
                                    color = PortalHeaderBlue.copy(alpha = 0.08f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = "${target.fullName} (@${target.username})",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Mobile: ${PhoneOtpAuthHelper.maskPhone(targetPhone)} • ${target.assignedSchoolName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = JetBrainsMono
                                        )
                                    }
                                }

                                val isSending = otpState is OtpFlowState.Sending || otpState is OtpFlowState.Verifying
                                val currentCodeSent = activeCodeSent
                                val autoVerified = activeAutoVerified

                                Button(
                                    enabled = !isSending,
                                    onClick = {
                                        tactile?.playTap()
                                        val activity = PhoneOtpAuthHelper.findActivity(context)
                                        if (activity == null) {
                                            otpState = OtpFlowState.Error("Unable to access host screen for SMS verification.")
                                        } else {
                                            feedbackMessage = null
                                            PhoneOtpAuthHelper.sendVerificationOtp(
                                                activity = activity,
                                                phoneE164 = targetPhone,
                                                resendToken = currentCodeSent?.resendToken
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
                                    modifier = Modifier.fillMaxWidth().testTag("otp_send_sms_button"),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    if (otpState is OtpFlowState.Sending) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Sending SMS OTP...")
                                    } else {
                                        Icon(Icons.Filled.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(if (currentCodeSent != null) "Resend SMS OTP" else "Send SMS OTP to Mobile")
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

                                if (currentCodeSent != null || autoVerified != null) {
                                    if (autoVerified != null) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = SuccessEmerald)
                                            Text(
                                                "Mobile OTP auto-verified on ${autoVerified.maskedPhone}! Set your new password below.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = SuccessEmerald,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    } else if (currentCodeSent != null) {
                                        OutlinedTextField(
                                            value = otpCode,
                                            onValueChange = { otpCode = it.filter(Char::isDigit).take(6) },
                                            label = { Text("Enter 6-Digit SMS OTP *") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth().testTag("otp_code_input")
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
                                        modifier = Modifier.fillMaxWidth().testTag("otp_new_password_input")
                                    )

                                    OutlinedTextField(
                                        value = resetConfirmPassword,
                                        onValueChange = { resetConfirmPassword = it },
                                        label = { Text("Confirm New Password *") },
                                        singleLine = true,
                                        visualTransformation = if (showResetPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                        isError = resetConfirmPassword.isNotBlank() && resetNewPassword != resetConfirmPassword,
                                        modifier = Modifier.fillMaxWidth().testTag("otp_confirm_password_input")
                                    )

                                    val canVerify = !isSending &&
                                        resetNewPassword.length >= 4 &&
                                        resetNewPassword == resetConfirmPassword &&
                                        (autoVerified != null || otpCode.length == 6)

                                    Button(
                                        enabled = canVerify,
                                        onClick = {
                                            tactile?.playTap()
                                            scope.launch {
                                                otpState = OtpFlowState.Verifying
                                                val credential = autoVerified?.credential
                                                    ?: PhoneAuthProvider.getCredential(currentCodeSent!!.verificationId, otpCode)
                                                val verified = PhoneOtpAuthHelper.verifyOtpCredential(credential)
                                                verified.fold(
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
                                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("otp_verify_reset_button"),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        if (otpState is OtpFlowState.Verifying) {
                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                                            Spacer(Modifier.width(8.dp))
                                            Text("Verifying OTP...")
                                        } else {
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
}
