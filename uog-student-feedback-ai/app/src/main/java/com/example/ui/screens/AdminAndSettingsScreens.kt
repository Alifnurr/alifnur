package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Dataset
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AppNotification
import com.example.model.AuditLog
import com.example.model.InstitutionalUnit
import com.example.model.SystemConfig
import com.example.model.UnitType
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.ui.components.DemoDataDisclaimerBanner
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    isAmharic: Boolean,
    canPublish: Boolean,
    publicNotifications: List<AppNotification>,
    directNotifications: List<AppNotification>,
    onPublishAnnouncement: (String, String, String, String, String) -> Unit,
    onBack: () -> Unit
) {
    val all = remember(publicNotifications, directNotifications) {
        (directNotifications + publicNotifications).sortedByDescending { it.createdAtEpochSeconds }
    }
    var showComposer by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isAmharic) "ማሳወቂያዎች" else "Notifications & Announcements") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            if (canPublish) {
                FloatingActionButton(onClick = { showComposer = true }) {
                    Icon(Icons.Filled.Add, contentDescription = "Publish Announcement")
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (all.isEmpty()) {
                item {
                    Spacer(Modifier.height(12.dp))
                    EmptyDashboardCard(
                        icon = Icons.Filled.Notifications,
                        message = if (isAmharic) "እስካሁን ምንም ማሳወቂያ የለም።" else "No announcements or notifications yet."
                    )
                }
            } else {
                items(all, key = { it.id }) { notif ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(text = notif.title(isAmharic), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Text(text = notif.message(isAmharic), style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "${notif.targetRole} • ${notif.audienceScope}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (showComposer) {
        var titleEn by remember { mutableStateOf("") }
        var titleAm by remember { mutableStateOf("") }
        var msgEn by remember { mutableStateOf("") }
        var msgAm by remember { mutableStateOf("") }
        var targetRole by remember { mutableStateOf("ALL") }

        AlertDialog(
            onDismissRequest = { showComposer = false },
            title = { Text(if (isAmharic) "ማስታወቂያ አውጣ" else "Publish Announcement") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = titleEn, onValueChange = { titleEn = it }, label = { Text("Title (English)") })
                    OutlinedTextField(value = titleAm, onValueChange = { titleAm = it }, label = { Text("ርዕስ (Amharic)") })
                    OutlinedTextField(value = msgEn, onValueChange = { msgEn = it }, label = { Text("Message (English)") }, maxLines = 3)
                    OutlinedTextField(value = msgAm, onValueChange = { msgAm = it }, label = { Text("መልዕክት (Amharic)") }, maxLines = 3)
                    SimpleDropdownSelector(
                        label = "Target Audience",
                        selectedText = targetRole,
                        options = listOf("ALL", "STUDENT", "LECTURER", "DEPARTMENT_HEAD", "COLLEGE_ADMIN").map { it to it },
                        onSelected = { targetRole = it }
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (titleEn.isNotBlank() && msgEn.isNotBlank()) {
                        onPublishAnnouncement(titleEn, titleAm, msgEn, msgAm, targetRole)
                        showComposer = false
                    }
                }) {
                    Text(if (isAmharic) "ላክ" else "Publish")
                }
            },
            dismissButton = {
                TextButton(onClick = { showComposer = false }) { Text(if (isAmharic) "ሰርዝ" else "Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserManagementScreen(
    isAmharic: Boolean,
    users: List<UserProfile>,
    units: List<InstitutionalUnit>,
    onUpdateUserRole: (UserProfile, UserRole, Boolean, String, String, String, String) -> Unit,
    onBack: () -> Unit
) {
    var editingUser by remember { mutableStateOf<UserProfile?>(null) }
    val colleges = remember(units) { units.filter { it.parsedType in listOf(UnitType.COLLEGE, UnitType.FACULTY) } }
    val depts = remember(units) { units.filter { it.parsedType == UnitType.DEPARTMENT } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isAmharic) "የተጠቃሚዎች አስተዳደር" else "User & Role Management") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(users, key = { it.userId }) { user ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(user.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(user.email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(50)) {
                                Text(
                                    text = user.parsedRole.label(isAmharic),
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text(
                            text = "${user.departmentName.ifBlank { "No department" }} • Active: ${user.activeStatus}",
                            style = MaterialTheme.typography.labelMedium
                        )
                        OutlinedButton(onClick = { editingUser = user }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (isAmharic) "ሚና እና ክፍል አስተካክል" else "Assign Role & Unit")
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(20.dp)) }
        }
    }

    if (editingUser != null) {
        val target = editingUser!!
        var role by remember { mutableStateOf(target.parsedRole) }
        var active by remember { mutableStateOf(target.activeStatus) }
        var colName by remember { mutableStateOf(target.collegeName) }
        var colId by remember { mutableStateOf(target.collegeId) }
        var deptName by remember { mutableStateOf(target.departmentName) }
        var deptId by remember { mutableStateOf(target.departmentId) }

        AlertDialog(
            onDismissRequest = { editingUser = null },
            title = { Text("Manage ${target.fullName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SimpleDropdownSelector(
                        label = "Role",
                        selectedText = role.label(isAmharic),
                        options = UserRole.entries.map { it.label(isAmharic) to it },
                        onSelected = { role = it }
                    )
                    if (colleges.isNotEmpty()) {
                        SimpleDropdownSelector(
                            label = "College",
                            selectedText = colName.ifBlank { "Select College" },
                            options = colleges.map { it.nameEn to it },
                            onSelected = {
                                colId = it.id
                                colName = it.nameEn
                            }
                        )
                    }
                    if (depts.isNotEmpty()) {
                        SimpleDropdownSelector(
                            label = "Department",
                            selectedText = deptName.ifBlank { "Select Department" },
                            options = depts.map { it.nameEn to it },
                            onSelected = {
                                deptId = it.id
                                deptName = it.nameEn
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Account Active")
                        Switch(checked = active, onCheckedChange = { active = it })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateUserRole(target, role, active, colId, colName, deptId, deptName)
                    editingUser = null
                }) {
                    Text(if (isAmharic) "አስቀምጥ" else "Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingUser = null }) { Text(if (isAmharic) "ሰርዝ" else "Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstitutionalStructureScreen(
    isAmharic: Boolean,
    units: List<InstitutionalUnit>,
    onSaveUnit: (String?, UnitType, String, String, String, String, String, Boolean) -> Unit,
    onToggleActive: (InstitutionalUnit) -> Unit,
    onLoadSampleDemo: () -> Unit,
    onBack: () -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isAmharic) "ተቋማዊ መዋቅር" else "UoG Institutional Structure") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Filled.Add, contentDescription = "Add Unit")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Spacer(Modifier.height(4.dp))
                DemoDataDisclaimerBanner(isAmharic = isAmharic)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onLoadSampleDemo,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Dataset, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (isAmharic) "የናሙና መዋቅር እና መረጃ ጫን" else "Load Sample UoG Structure & Demo Data"
                    )
                }
            }

            if (units.isEmpty()) {
                item {
                    EmptyDashboardCard(
                        icon = Icons.Filled.AccountBalance,
                        message = if (isAmharic) {
                            "ምንም ተቋማዊ ክፍል አልተመዘገበም። + በመጫን ይጨምሩ ወይም የናሙና መረጃ ይጫኑ።"
                        } else {
                            "No units configured yet. Tap + to add Colleges, Departments, Courses, or load the Sample Demo Dataset."
                        }
                    )
                }
            } else {
                items(units, key = { it.id }) { unit ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${unit.parsedType.label(isAmharic)} • ${unit.code}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(unit.nameEn, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(unit.nameAm, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (unit.demoData) {
                                    Text("Sample Demo Record", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                }
                            }
                            Switch(
                                checked = unit.activeStatus,
                                onCheckedChange = { onToggleActive(unit) }
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (showAddDialog) {
        var unitType by remember { mutableStateOf(UnitType.DEPARTMENT) }
        var code by remember { mutableStateOf("") }
        var nameEn by remember { mutableStateOf("") }
        var nameAm by remember { mutableStateOf("") }
        var campus by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(if (isAmharic) "አዲስ ክፍል ጨምር" else "Add Institutional Unit") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SimpleDropdownSelector(
                        label = "Unit Type",
                        selectedText = unitType.label(isAmharic),
                        options = UnitType.entries.map { it.label(isAmharic) to it },
                        onSelected = { unitType = it }
                    )
                    OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Code (e.g. CS101)") })
                    OutlinedTextField(value = nameEn, onValueChange = { nameEn = it }, label = { Text("Name (English)") })
                    OutlinedTextField(value = nameAm, onValueChange = { nameAm = it }, label = { Text("ስም (Amharic)") })
                    OutlinedTextField(value = campus, onValueChange = { campus = it }, label = { Text("Campus (Optional)") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (code.isNotBlank() && nameEn.length >= 2) {
                        onSaveUnit(null, unitType, code, nameEn, nameAm.ifBlank { nameEn }, "", campus, true)
                        showAddDialog = false
                    }
                }) {
                    Text(if (isAmharic) "አስቀምጥ" else "Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text(if (isAmharic) "ሰርዝ" else "Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuditLogsScreen(
    isAmharic: Boolean,
    logs: List<AuditLog>,
    onBack: () -> Unit
) {
    val formatter = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isAmharic) "የኦዲት መዝገቦች" else "Security & Audit Logs") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (logs.isEmpty()) {
                item {
                    Spacer(Modifier.height(12.dp))
                    EmptyDashboardCard(
                        icon = Icons.Filled.AdminPanelSettings,
                        message = if (isAmharic) "ምንም የኦዲት መዝገብ የለም።" else "No audit events recorded yet."
                    )
                }
            } else {
                items(logs, key = { it.id }) { log ->
                    Card(shape = RoundedCornerShape(14.dp)) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(log.action, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(log.details, style = MaterialTheme.typography.bodyMedium)
                            val ts = log.createdAtDate?.let { formatter.format(it) } ?: "Pending"
                            Text(
                                text = "${log.actorEmail.ifBlank { log.actorUid }} • ${log.targetCollection} • $ts",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(20.dp)) }
        }
    }
}

@Composable
fun ProfileAndSettingsScreen(
    profile: UserProfile,
    units: List<InstitutionalUnit>,
    systemConfig: SystemConfig,
    isAdminUser: Boolean,
    isAmharic: Boolean,
    darkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onSaveProfile: (String, String, String, String, String, String, String, String, String, String) -> Unit,
    onSaveSystemConfig: (SystemConfig) -> Unit,
    onNavigateUsers: () -> Unit,
    onNavigateStructure: () -> Unit,
    onNavigateAuditLogs: () -> Unit,
    onSignOut: () -> Unit
) {
    var fullName by remember(profile) { mutableStateOf(profile.fullName) }
    var studentId by remember(profile) { mutableStateOf(profile.studentIdNumber) }
    var collegeName by remember(profile) { mutableStateOf(profile.collegeName) }
    var deptName by remember(profile) { mutableStateOf(profile.departmentName) }
    var programId by remember(profile) { mutableStateOf(profile.programId) }
    var academicYear by remember(profile) { mutableStateOf(profile.academicYear) }
    var semester by remember(profile) { mutableStateOf(profile.semester) }

    var allowAnon by remember(systemConfig) { mutableStateOf(systemConfig.allowAnonymousFeedback) }
    var allowEdit by remember(systemConfig) { mutableStateOf(systemConfig.allowStudentEditPending) }

    val colleges = remember(units) { units.filter { it.parsedType in listOf(UnitType.COLLEGE, UnitType.FACULTY) } }
    val depts = remember(units) { units.filter { it.parsedType == UnitType.DEPARTMENT } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = if (isAmharic) "መገለጫ እና ቅንብሮች" else "Profile & Settings",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        // Language & Theme Card
        Card(shape = RoundedCornerShape(18.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isAmharic) "የቋንቋ እና የገጽታ ቅንብር" else "Language & Appearance",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = !isAmharic,
                        onClick = { onSelectLanguage("en") },
                        label = { Text("English") },
                        modifier = Modifier.testTag("settings_lang_en")
                    )
                    FilterChip(
                        selected = isAmharic,
                        onClick = { onSelectLanguage("am") },
                        label = { Text("አማርኛ") },
                        modifier = Modifier.testTag("settings_lang_am")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (isAmharic) "ጨለማ ገጽታ (Dark Mode)" else "Dark Mode")
                    Switch(checked = darkMode, onCheckedChange = onToggleDarkMode)
                }
            }
        }

        // Academic Registration / Profile Card
        Card(shape = RoundedCornerShape(18.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isAmharic) "የአካዳሚክ መገለጫ (${profile.parsedRole.label(isAmharic)})" else "Academic Profile (${profile.parsedRole.label(isAmharic)})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(profile.email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text(if (isAmharic) "ሙሉ ስም" else "Full Name") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = studentId,
                    onValueChange = { studentId = it },
                    label = { Text(if (isAmharic) "መታወቂያ ቁጥር" else "University ID Number") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                if (colleges.isNotEmpty()) {
                    SimpleDropdownSelector(
                        label = if (isAmharic) "ኮሌጅ" else "College",
                        selectedText = collegeName.ifBlank { "Select College" },
                        options = colleges.map { it.displayName(isAmharic) to it.nameEn },
                        onSelected = { collegeName = it }
                    )
                } else {
                    OutlinedTextField(
                        value = collegeName,
                        onValueChange = { collegeName = it },
                        label = { Text(if (isAmharic) "ኮሌጅ" else "College") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
                if (depts.isNotEmpty()) {
                    SimpleDropdownSelector(
                        label = if (isAmharic) "ትምህርት ክፍል" else "Department",
                        selectedText = deptName.ifBlank { "Select Department" },
                        options = depts.map { it.displayName(isAmharic) to it.nameEn },
                        onSelected = { deptName = it }
                    )
                } else {
                    OutlinedTextField(
                        value = deptName,
                        onValueChange = { deptName = it },
                        label = { Text(if (isAmharic) "ትምህርት ክፍል" else "Department") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
                OutlinedTextField(
                    value = programId,
                    onValueChange = { programId = it },
                    label = { Text(if (isAmharic) "ፕሮግራም" else "Academic Program") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = academicYear,
                        onValueChange = { academicYear = it },
                        label = { Text(if (isAmharic) "የትምህርት ዘመን" else "Academic Year") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = semester,
                        onValueChange = { semester = it },
                        label = { Text(if (isAmharic) "ሴሚስተር" else "Semester") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                Button(
                    onClick = {
                        onSaveProfile(
                            fullName,
                            studentId,
                            profile.collegeId,
                            collegeName,
                            profile.departmentId,
                            deptName,
                            programId,
                            academicYear,
                            semester,
                            if (isAmharic) "am" else "en"
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (isAmharic) "መገለጫ አስቀምጥ" else "Save Profile")
                }
            }
        }

        if (isAdminUser) {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isAmharic) "የAI እና የስርዓት አስተዳደር" else "Admin AI & System Settings",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Primary Model: ${systemConfig.primaryModel} | Failover: ${systemConfig.fallbackModel}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (isAmharic) "ማንነትን የማይገልጽ አስተያየት ፍቀድ" else "Allow Anonymous Feedback")
                        Switch(checked = allowAnon, onCheckedChange = { allowAnon = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (isAmharic) "ተማሪዎች አስተያየት እንዲያርሙ ፍቀድ" else "Allow Pending Edits")
                        Switch(checked = allowEdit, onCheckedChange = { allowEdit = it })
                    }
                    Button(
                        onClick = {
                            onSaveSystemConfig(
                                systemConfig.copy(
                                    allowAnonymousFeedback = allowAnon,
                                    allowStudentEditPending = allowEdit
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (isAmharic) "ቅንብሮችን አስቀምጥ" else "Save System Policy")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onNavigateUsers, modifier = Modifier.weight(1f)) {
                            Text(if (isAmharic) "ተጠቃሚዎች" else "Users")
                        }
                        OutlinedButton(onClick = onNavigateStructure, modifier = Modifier.weight(1f)) {
                            Text(if (isAmharic) "መዋቅር" else "Structure")
                        }
                        OutlinedButton(onClick = onNavigateAuditLogs, modifier = Modifier.weight(1f)) {
                            Text(if (isAmharic) "ኦዲት" else "Audits")
                        }
                    }
                }
            }
        }

        // Data Protection & Governance Notice
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = if (isAmharic) {
                        "የተማሪዎች ግላዊ መረጃ በኢትዮጵያ የመረጃ ጥበቃ መመሪያ እና በዩኒቨርሲቲው ደንብ መሰረት ይጠበቃል።"
                    } else {
                        "Student privacy is enforced via strict identity separation and role-based access aligned with university & Ethiopian data protection governance."
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        OutlinedButton(
            onClick = onSignOut,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("sign_out_button")
        ) {
            Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(if (isAmharic) "ውጣ (Sign Out)" else "Sign Out")
        }
        Spacer(Modifier.height(24.dp))
    }
}
