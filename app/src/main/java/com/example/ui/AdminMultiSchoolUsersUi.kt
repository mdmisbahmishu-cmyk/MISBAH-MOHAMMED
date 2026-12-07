package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.SchoolEntity
import com.example.data.db.UserEntity
import com.example.data.db.UserRole
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.SuccessEmerald

@Composable
fun MultiSchoolRegistryTab(
    schools: List<SchoolEntity>,
    activeSchoolId: Long,
    users: List<UserEntity>,
    canManage: Boolean,
    onSelectSchool: (Long) -> Unit,
    onRegisterSchool: (shortName: String, officialName: String, district: String, category: String, place: String, fy: String) -> Unit,
    onSaveSchool: (SchoolEntity) -> Unit,
    onDeleteSchool: (SchoolEntity) -> Unit
) {
    var showRegisterSchoolDialog by remember { mutableStateOf(false) }
    var editingSchool by remember { mutableStateOf<SchoolEntity?>(null) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "TGMREIS Schools & Colleges (${schools.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Register multiple institutions & switch active school/college anytime.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (canManage) {
                        Button(
                            onClick = { showRegisterSchoolDialog = true },
                            modifier = Modifier.fillMaxWidth().testTag("register_school_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Filled.AddBusiness, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Register New School / College")
                        }
                    }
                }
            }
        }

        items(schools, key = { it.id }) { sc ->
            val isActive = sc.id == activeSchoolId
            val assignedUsersCount = users.count { it.assignedSchoolId == sc.id }
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(
                    width = if (isActive) 2.dp else 1.dp,
                    color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            Icon(
                                imageVector = Icons.Filled.School,
                                contentDescription = null,
                                tint = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Column {
                                Text(
                                    text = sc.shortName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${sc.category} • ${sc.district} • FY ${sc.financialYear}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (isActive) {
                            Surface(
                                color = SuccessEmerald.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = SuccessEmerald, modifier = Modifier.size(14.dp))
                                    Text("Active", style = MaterialTheme.typography.labelSmall, color = SuccessEmerald, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    Text(
                        text = "$assignedUsersCount registered username(s) assigned to this institution",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMono,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!isActive) {
                            Button(
                                onClick = { onSelectSchool(sc.id) },
                                modifier = Modifier.weight(1f).testTag("select_school_${sc.id}")
                            ) {
                                Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Set Active")
                            }
                        }
                        OutlinedButton(
                            onClick = { editingSchool = sc },
                            modifier = Modifier.weight(1f).testTag("edit_school_${sc.id}")
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Edit GO / Header")
                        }
                        if (canManage && schools.size > 1) {
                            IconButton(
                                onClick = { onDeleteSchool(sc) },
                                modifier = Modifier.testTag("delete_school_${sc.id}")
                            ) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete School", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRegisterSchoolDialog) {
        RegisterSchoolDialog(
            onDismiss = { showRegisterSchoolDialog = false },
            onConfirm = { shortName, fullName, district, category, place, fy ->
                onRegisterSchool(shortName, fullName, district, category, place, fy)
                showRegisterSchoolDialog = false
            }
        )
    }

    editingSchool?.let { school ->
        EditSchoolHeaderDialog(
            school = school,
            onDismiss = { editingSchool = null },
            onSave = { updated ->
                onSaveSchool(updated)
                editingSchool = null
            }
        )
    }
}

@Composable
fun AdminUsersRegistrationTab(
    schools: List<SchoolEntity>,
    activeSchoolId: Long,
    users: List<UserEntity>,
    activeRole: UserRole,
    activeDeskUser: UserEntity?,
    signedInEmail: String,
    canManageUsers: Boolean,
    onSwitchDeskRole: (UserRole) -> Unit,
    onSwitchToDeskUser: (UserEntity) -> Unit,
    onRegisterUser: (username: String, fullName: String, role: UserRole, password: String, schoolId: Long, designation: String, phoneOrEmail: String) -> Unit,
    onUpdateUser: (user: UserEntity, fullName: String, role: UserRole, newPassword: String, schoolId: Long, designation: String, phoneOrEmail: String) -> Unit,
    onToggleActive: (UserEntity) -> Unit,
    onDeleteUser: (UserEntity) -> Unit,
    onQuickRegisterSchool: (shortName: String, officialName: String, district: String, category: String, place: String, fy: String) -> Unit
) {
    var filterSchoolId by remember { mutableLongStateOf(0L) } // 0 = All Schools
    var showRegisterUserDialog by remember { mutableStateOf(false) }
    var editingUser by remember { mutableStateOf<UserEntity?>(null) }
    var showQuickAddSchool by remember { mutableStateOf(false) }

    val filteredUsers = remember(users, filterSchoolId) {
        if (filterSchoolId == 0L) users else users.filter { it.assignedSchoolId == filterSchoolId }
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Signed-in Admin & Active Desk Role", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = buildString {
                            append(signedInEmail.ifBlank { "Google Account Connected" })
                            if (activeDeskUser != null) {
                                append("  •  Desk: @${activeDeskUser.username} (${activeDeskUser.assignedSchoolName})")
                            }
                        },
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

        // Admin New User Registration Action Card
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Admin New User Registration (${users.size} Usernames • ${schools.size} Institutions)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (canManageUsers) "Register unique usernames for multiple TGMREIS schools and junior colleges. Each username maps to its assigned institution and syncs to Firebase."
                        else "Switch to ADMIN role above to register new multi-school usernames.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = canManageUsers,
                            onClick = { showRegisterUserDialog = true },
                            modifier = Modifier.weight(1f).testTag("admin_register_new_user_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Register New User")
                        }
                        if (canManageUsers) {
                            OutlinedButton(
                                onClick = { showQuickAddSchool = true },
                                modifier = Modifier.testTag("quick_add_school_button"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Filled.AddBusiness, contentDescription = "Add School", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        // Filter by School / College
        if (schools.size > 1) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = filterSchoolId == 0L,
                        onClick = { filterSchoolId = 0L },
                        label = { Text("All Schools (${users.size})") }
                    )
                    schools.forEach { sc ->
                        val count = users.count { it.assignedSchoolId == sc.id }
                        FilterChip(
                            selected = filterSchoolId == sc.id,
                            onClick = { filterSchoolId = sc.id },
                            label = { Text("${sc.shortName} ($count)") }
                        )
                    }
                }
            }
        }

        items(filteredUsers, key = { it.id }) { u ->
            val isCurrentDesk = activeDeskUser?.id == u.id
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(
                    width = if (isCurrentDesk) 1.5.dp else 1.dp,
                    color = if (isCurrentDesk) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(u.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = "@${u.username}  •  ${u.role}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMono,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Switch(
                            checked = u.isActive,
                            enabled = canManageUsers,
                            onCheckedChange = { onToggleActive(u) }
                        )
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.AccountBalance, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "${u.assignedSchoolName} (${u.assignedDistrict})" +
                                    if (u.designation.isNotBlank()) " • ${u.designation}" else "",
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            enabled = u.isActive,
                            onClick = { onSwitchToDeskUser(u) },
                            modifier = Modifier.weight(1f).testTag("use_desk_${u.username}")
                        ) {
                            Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isCurrentDesk) "Active Desk" else "Switch to Desk")
                        }
                        if (canManageUsers) {
                            IconButton(
                                onClick = { editingUser = u },
                                modifier = Modifier.testTag("edit_user_${u.username}")
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit User")
                            }
                            IconButton(
                                onClick = { onDeleteUser(u) },
                                modifier = Modifier.testTag("delete_user_${u.username}")
                            ) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete User", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showRegisterUserDialog) {
        AdminRegisterOrEditUserDialog(
            schools = schools,
            defaultSchoolId = activeSchoolId,
            existingUsernames = users.map { it.username.lowercase() }.toSet(),
            editingUser = null,
            onDismiss = { showRegisterUserDialog = false },
            onSaveNew = { username, fullName, role, password, schoolId, designation, contact ->
                onRegisterUser(username, fullName, role, password, schoolId, designation, contact)
                showRegisterUserDialog = false
            },
            onSaveEdit = { _, _, _, _, _, _, _ -> }
        )
    }

    editingUser?.let { u ->
        AdminRegisterOrEditUserDialog(
            schools = schools,
            defaultSchoolId = u.assignedSchoolId,
            existingUsernames = users.filter { it.id != u.id }.map { it.username.lowercase() }.toSet(),
            editingUser = u,
            onDismiss = { editingUser = null },
            onSaveNew = { _, _, _, _, _, _, _ -> },
            onSaveEdit = { target, fullName, role, newPassword, schoolId, designation, contact ->
                onUpdateUser(target, fullName, role, newPassword, schoolId, designation, contact)
                editingUser = null
            }
        )
    }

    if (showQuickAddSchool) {
        RegisterSchoolDialog(
            onDismiss = { showQuickAddSchool = false },
            onConfirm = { shortName, fullName, district, category, place, fy ->
                onQuickRegisterSchool(shortName, fullName, district, category, place, fy)
                showQuickAddSchool = false
            }
        )
    }
}

@Composable
private fun AdminRegisterOrEditUserDialog(
    schools: List<SchoolEntity>,
    defaultSchoolId: Long,
    existingUsernames: Set<String>,
    editingUser: UserEntity?,
    onDismiss: () -> Unit,
    onSaveNew: (String, String, UserRole, String, Long, String, String) -> Unit,
    onSaveEdit: (UserEntity, String, UserRole, String, Long, String, String) -> Unit
) {
    val isEdit = editingUser != null
    var username by remember { mutableStateOf(editingUser?.username ?: "") }
    var fullName by remember { mutableStateOf(editingUser?.fullName ?: "") }
    var designation by remember { mutableStateOf(editingUser?.designation ?: "") }
    var phoneOrEmail by remember { mutableStateOf(editingUser?.phoneOrEmail ?: "") }
    var password by remember { mutableStateOf("") }
    var role by remember {
        mutableStateOf(
            UserRole.entries.firstOrNull { it.name == editingUser?.role } ?: UserRole.OPERATOR
        )
    }
    var selectedSchoolId by remember {
        mutableLongStateOf(
            schools.firstOrNull { it.id == defaultSchoolId }?.id ?: schools.firstOrNull()?.id ?: 1L
        )
    }

    val cleanUser = username.trim().lowercase()
    val duplicateUsername = !isEdit && cleanUser.isNotEmpty() && cleanUser in existingUsernames
    val invalidUsernameChars = !isEdit && cleanUser.isNotEmpty() && !cleanUser.matches(Regex("^[a-z0-9._-]+$"))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEdit) "Edit User @${editingUser!!.username}" else "Admin New User Registration") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Assign School / College *",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    schools.forEach { sc ->
                        FilterChip(
                            selected = selectedSchoolId == sc.id,
                            onClick = { selectedSchoolId = sc.id },
                            label = { Text("${sc.shortName} (${sc.district})") }
                        )
                    }
                }

                if (!isEdit) {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it.lowercase().replace(" ", "_") },
                        label = { Text("Unique Username * (e.g. nzb_g1_deo)") },
                        singleLine = true,
                        isError = duplicateUsername || invalidUsernameChars,
                        supportingText = {
                            when {
                                duplicateUsername -> Text("Username already exists. Enter a unique username.")
                                invalidUsernameChars -> Text("Use lowercase letters, numbers, _, ., or - only.")
                                else -> Text("Distinct username per school/college desk user.")
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("reg_username_input")
                    )
                }

                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Full Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("reg_fullname_input")
                )

                OutlinedTextField(
                    value = designation,
                    onValueChange = { designation = it },
                    label = { Text("Designation (e.g. Principal, DEO, Sr. Asst)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = phoneOrEmail,
                    onValueChange = { phoneOrEmail = it },
                    label = { Text("Mobile Number (+91 for OTP Reset)") },
                    placeholder = { Text("9876543210") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(if (isEdit) "New Password / PIN (leave blank to keep)" else "Password / Access PIN (min 4 chars) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("reg_password_input")
                )

                Text("Desk Role *", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    UserRole.entries.forEach { r ->
                        FilterChip(
                            selected = role == r,
                            onClick = { role = r },
                            label = { Text(r.name) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !duplicateUsername && !invalidUsernameChars &&
                    fullName.isNotBlank() &&
                    (isEdit || (cleanUser.length >= 3 && password.length >= 4)),
                onClick = {
                    if (isEdit && editingUser != null) {
                        onSaveEdit(editingUser, fullName, role, password, selectedSchoolId, designation, phoneOrEmail)
                    } else {
                        onSaveNew(cleanUser, fullName, role, password, selectedSchoolId, designation, phoneOrEmail)
                    }
                },
                modifier = Modifier.testTag("confirm_register_user_button")
            ) {
                Text(if (isEdit) "Save Changes" else "Register User")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun RegisterSchoolDialog(
    onDismiss: () -> Unit,
    onConfirm: (shortName: String, officialName: String, district: String, category: String, place: String, fy: String) -> Unit
) {
    var shortName by remember { mutableStateOf("") }
    var officialName by remember { mutableStateOf("") }
    var district by remember { mutableStateOf("NIZAMABAD") }
    var place by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Residential School & Junior College") }
    var fy by remember { mutableStateOf("2026-27") }

    val categories = listOf(
        "Residential School & Junior College",
        "Residential School",
        "Junior College"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Register New School / College") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = shortName,
                    onValueChange = { shortName = it.uppercase() },
                    label = { Text("Institution Short Name *") },
                    placeholder = { Text("e.g. TGMRSJC NIZAMABAD GIRLS-1") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("reg_school_short_name")
                )
                OutlinedTextField(
                    value = officialName,
                    onValueChange = { officialName = it },
                    label = { Text("Official Order Name (Optional)") },
                    placeholder = { Text("Auto-generated from short name if blank") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = district,
                        onValueChange = { district = it.uppercase() },
                        label = { Text("District *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("reg_school_district")
                    )
                    OutlinedTextField(
                        value = fy,
                        onValueChange = { fy = it },
                        label = { Text("Financial Year") },
                        singleLine = true,
                        modifier = Modifier.weight(0.75f)
                    )
                }
                OutlinedTextField(
                    value = place,
                    onValueChange = { place = it },
                    label = { Text("Mandal / Place") },
                    placeholder = { Text("e.g. Bodhan, Balkonda") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Institution Category", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = shortName.trim().length >= 3 && district.trim().isNotEmpty(),
                onClick = { onConfirm(shortName, officialName, district, category, place, fy) },
                modifier = Modifier.testTag("confirm_register_school_button")
            ) {
                Text("Register Institution")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun EditSchoolHeaderDialog(
    school: SchoolEntity,
    onDismiss: () -> Unit,
    onSave: (SchoolEntity) -> Unit
) {
    var shortName by remember(school) { mutableStateOf(school.shortName) }
    var fullName by remember(school) { mutableStateOf(school.name) }
    var district by remember(school) { mutableStateOf(school.district) }
    var fy by remember(school) { mutableStateOf(school.financialYear) }
    var read1 by remember(school) { mutableStateOf(school.readRef1) }
    var read2 by remember(school) { mutableStateOf(school.readRef2) }
    var read3 by remember(school) { mutableStateOf(school.readRef3) }
    var read4 by remember(school) { mutableStateOf(school.readRef4) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit ${school.shortName}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = shortName, onValueChange = { shortName = it }, label = { Text("Short Header Name") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Official Order School Name") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = district, onValueChange = { district = it.uppercase() }, label = { Text("District") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = fy, onValueChange = { fy = it }, label = { Text("Default FY") }, modifier = Modifier.weight(1f))
                }
                HorizontalDivider()
                OutlinedTextField(value = read1, onValueChange = { read1 = it }, label = { Text("Read Reference 1") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = read2, onValueChange = { read2 = it }, label = { Text("Read Reference 2") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = read3, onValueChange = { read3 = it }, label = { Text("Read Reference 3") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = read4, onValueChange = { read4 = it }, label = { Text("Read Reference 4") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        school.copy(
                            shortName = shortName.trim(),
                            name = fullName.trim(),
                            collegeHeaderName = shortName.trim(),
                            nonDrawlSchoolLine = shortName.trim(),
                            principalReceiptTitle = "Principal ${shortName.trim()}",
                            district = district.trim().uppercase(),
                            financialYear = fy.trim(),
                            readRef1 = read1,
                            readRef2 = read2,
                            readRef3 = read3,
                            readRef4 = read4
                        )
                    )
                }
            ) { Text("Save Master") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
