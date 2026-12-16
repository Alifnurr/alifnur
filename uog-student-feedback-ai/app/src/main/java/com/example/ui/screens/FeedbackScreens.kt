package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.ai.BilingualNlpUtils
import com.example.ai.FeedbackMlEngine
import com.example.ai.FeedbackNaiveBayesModel
import kotlinx.coroutines.launch
import com.example.model.FeedbackCategory
import com.example.model.FeedbackEntry
import com.example.model.FeedbackStatus
import com.example.model.InstitutionalUnit
import com.example.model.SentimentLabel
import com.example.model.StudentFeedbackHistoryRef
import com.example.model.UnitType
import com.example.model.UrgencyLevel
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.ui.components.AnonymousPrivacyNotice
import com.example.ui.components.SentimentBadge
import com.example.ui.components.UrgencyChip
import com.example.ui.theme.NegativeCrimson
import com.example.ui.theme.NeutralAmber
import com.example.ui.theme.PositiveGreen
import com.example.ui.theme.UoGGold
import com.example.viewmodel.ActionState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubmitFeedbackScreen(
    profile: UserProfile,
    units: List<InstitutionalUnit>,
    isAmharic: Boolean,
    initialTechnicalIssue: Boolean,
    actionState: ActionState,
    onSubmit: (
        anonymous: Boolean,
        collegeId: String,
        collegeName: String,
        departmentId: String,
        departmentName: String,
        programName: String,
        academicYear: String,
        semester: String,
        courseCode: String,
        courseName: String,
        category: String,
        subject: String,
        description: String,
        language: String,
        rating: Int
    ) -> Unit,
    onClearAction: () -> Unit,
    onBack: () -> Unit
) {
    val colleges = remember(units) {
        units.filter { it.parsedType in listOf(UnitType.COLLEGE, UnitType.FACULTY, UnitType.SCHOOL) }
    }
    val departments = remember(units) {
        units.filter { it.parsedType == UnitType.DEPARTMENT }
    }
    val programs = remember(units) {
        units.filter { it.parsedType == UnitType.PROGRAM }
    }
    val courses = remember(units) {
        units.filter { it.parsedType == UnitType.COURSE }
    }
    val years = remember(units) {
        units.filter { it.parsedType == UnitType.ACADEMIC_YEAR }
    }
    val semesters = remember(units) {
        units.filter { it.parsedType == UnitType.SEMESTER }
    }

    var selectedCollege by remember(colleges) {
        mutableStateOf(
            colleges.firstOrNull { it.id == profile.collegeId } ?: colleges.firstOrNull()
        )
    }
    var customCollegeName by rememberSaveable { mutableStateOf(profile.collegeName) }

    var selectedDept by remember(departments) {
        mutableStateOf(
            departments.firstOrNull { it.id == profile.departmentId } ?: departments.firstOrNull()
        )
    }
    var customDeptName by rememberSaveable { mutableStateOf(profile.departmentName) }

    var programName by rememberSaveable {
        mutableStateOf(programs.firstOrNull()?.nameEn ?: profile.programId.ifBlank { "Undergraduate Program" })
    }
    var academicYear by rememberSaveable {
        mutableStateOf(years.firstOrNull()?.nameEn ?: profile.academicYear.ifBlank { "2025/2026" })
    }
    var semester by rememberSaveable {
        mutableStateOf(semesters.firstOrNull()?.nameEn ?: profile.semester.ifBlank { "Semester I" })
    }

    LaunchedEffect(profile, units) {
        if (customCollegeName.isBlank() && profile.collegeName.isNotBlank()) {
            customCollegeName = profile.collegeName
        }
        if (customDeptName.isBlank() && profile.departmentName.isNotBlank()) {
            customDeptName = profile.departmentName
        }
    }

    var selectedCourse by remember(courses) { mutableStateOf(courses.firstOrNull()) }
    var customCourseName by rememberSaveable { mutableStateOf("") }

    var selectedCategory by remember(initialTechnicalIssue) {
        mutableStateOf(
            if (initialTechnicalIssue) FeedbackCategory.INTERNET_ICT else FeedbackCategory.TEACHING_LEARNING
        )
    }
    var subject by rememberSaveable { mutableStateOf(if (initialTechnicalIssue) "Technical Issue Report" else "") }
    var description by rememberSaveable { mutableStateOf("") }
    var feedbackLang by rememberSaveable { mutableStateOf(if (isAmharic) "am" else "en") }
    var rating by rememberSaveable { mutableIntStateOf(4) }
    var anonymous by rememberSaveable { mutableStateOf(true) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var subjectError by remember { mutableStateOf(false) }
    var descriptionError by remember { mutableStateOf(false) }

    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val subjectFocusRequester = remember { FocusRequester() }
    val descriptionFocusRequester = remember { FocusRequester() }
    var subjectOffsetY by remember { mutableIntStateOf(0) }
    var descriptionOffsetY by remember { mutableIntStateOf(0) }

    val isSubmitting = actionState is ActionState.Working

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isAmharic) "አስተያየት ያስገቡ" else "Submit Feedback") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AnonymousPrivacyNotice(isAmharic = isAmharic)

            if (actionState is ActionState.Error) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = actionState.message,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (validationError != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = validationError!!,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Category Dropdown (15 categories)
            SimpleDropdownSelector(
                label = if (isAmharic) "የአስተያየት ምድብ" else "Feedback Category",
                selectedText = selectedCategory.label(isAmharic),
                options = FeedbackCategory.entries.map { it.label(isAmharic) to it },
                onSelected = { selectedCategory = it }
            )

            // College Selector or custom configurable input
            if (colleges.isNotEmpty()) {
                SimpleDropdownSelector(
                    label = if (isAmharic) "ኮሌጅ / ፋኩልቲ" else "College / Faculty",
                    selectedText = selectedCollege?.displayName(isAmharic) ?: "",
                    options = colleges.map { it.displayName(isAmharic) to it },
                    onSelected = { selectedCollege = it }
                )
            } else {
                OutlinedTextField(
                    value = customCollegeName,
                    onValueChange = { customCollegeName = it },
                    label = { Text(if (isAmharic) "ኮሌጅ / ፋኩልቲ" else "College / Faculty") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) })
                )
            }

            if (departments.isNotEmpty()) {
                SimpleDropdownSelector(
                    label = if (isAmharic) "ትምህርት ክፍል" else "Department / School",
                    selectedText = selectedDept?.displayName(isAmharic) ?: "",
                    options = departments.map { it.displayName(isAmharic) to it },
                    onSelected = { selectedDept = it }
                )
            } else {
                OutlinedTextField(
                    value = customDeptName,
                    onValueChange = { customDeptName = it },
                    label = { Text(if (isAmharic) "ትምህርት ክፍል" else "Department / School") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) })
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = academicYear,
                    onValueChange = { academicYear = it },
                    label = { Text(if (isAmharic) "የትምህርት ዘመን" else "Academic Year") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Right) })
                )
                OutlinedTextField(
                    value = semester,
                    onValueChange = { semester = it },
                    label = { Text(if (isAmharic) "ሴሚስተር" else "Semester") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) })
                )
            }

            OutlinedTextField(
                value = programName,
                onValueChange = { programName = it },
                label = { Text(if (isAmharic) "የትምህርት ፕሮግራም" else "Academic Program") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) })
            )

            if (courses.isNotEmpty()) {
                SimpleDropdownSelector(
                    label = if (isAmharic) "ኮርስ (አማራጭ)" else "Course / Service (Optional)",
                    selectedText = selectedCourse?.displayName(isAmharic) ?: (if (isAmharic) "አጠቃላይ አገልግሎት" else "General Service"),
                    options = listOf((if (isAmharic) "አጠቃላይ አገልግሎት" else "General Service") to null) +
                        courses.map { it.displayName(isAmharic) to it },
                    onSelected = { selectedCourse = it }
                )
            } else {
                OutlinedTextField(
                    value = customCourseName,
                    onValueChange = { customCourseName = it },
                    label = { Text(if (isAmharic) "ኮርስ ወይም አገልግሎት" else "Course or Service Name") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) })
                )
            }

            // Feedback Language Choice
            Text(
                text = if (isAmharic) "የአስተያየት ቋንቋ" else "Feedback Language",
                style = MaterialTheme.typography.labelLarge
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("en" to "English", "am" to "አማርኛ", "mixed" to "Mixed").forEach { (code, label) ->
                    FilterChip(
                        selected = feedbackLang == code,
                        onClick = { feedbackLang = code },
                        label = { Text(label) }
                    )
                }
            }

            OutlinedTextField(
                value = subject,
                onValueChange = {
                    subject = it
                    subjectError = false
                    validationError = null
                    onClearAction()
                },
                isError = subjectError,
                supportingText = if (subjectError) {
                    { Text(if (isAmharic) "እባክዎ ቢያንስ 2 ፊደላት ያለው ርዕሰ ጉዳይ ያስገቡ።" else "Required: at least 2 characters.") }
                } else null,
                label = { Text(if (isAmharic) "ርዕሰ ጉዳይ *" else "Subject *") },
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { subjectOffsetY = it.positionInParent().y.toInt() }
                    .focusRequester(subjectFocusRequester)
                    .testTag("feedback_subject_input"),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { descriptionFocusRequester.requestFocus() })
            )

            OutlinedTextField(
                value = description,
                onValueChange = {
                    description = it
                    descriptionError = false
                    validationError = null
                    onClearAction()
                },
                isError = descriptionError,
                supportingText = if (descriptionError) {
                    { Text(if (isAmharic) "እባክዎ ቢያንስ 5 ፊደላት ያለው ዝርዝር አስተያየት ያስገቡ።" else "Required: at least 5 characters.") }
                } else null,
                label = {
                    Text(
                        if (isAmharic) "አስተያየትዎን በአማርኛ ወይም በእንግሊዝኛ ይጻፉ... *" else "Describe your experience or challenge... *"
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .onGloballyPositioned { descriptionOffsetY = it.positionInParent().y.toInt() }
                    .focusRequester(descriptionFocusRequester)
                    .testTag("feedback_description_input"),
                maxLines = 6
            )

            // Live Bilingual Script Detector & On-Device Naive Bayes ML Preview
            if (description.isNotBlank() || subject.isNotBlank()) {
                val mlPreview = remember(subject, description, rating) {
                    FeedbackMlEngine.baseModel.predict("$subject $description", rating)
                }
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("live_ml_preview_card")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isAmharic) {
                                    "የቀጥታ ML ትንበያ (Naive Bayes • ቋንቋ: ${mlPreview.detectedLanguage})"
                                } else {
                                    "Live On-Device ML Preview (${mlPreview.detectedLanguage.uppercase()})"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            SentimentBadge(
                                sentiment = mlPreview.sentiment,
                                isAmharic = isAmharic,
                                confidence = mlPreview.confidence
                            )
                        }
                        val posP = ((mlPreview.probabilities[SentimentLabel.POSITIVE] ?: 0.0) * 100).toInt()
                        val neuP = ((mlPreview.probabilities[SentimentLabel.NEUTRAL] ?: 0.0) * 100).toInt()
                        val negP = ((mlPreview.probabilities[SentimentLabel.NEGATIVE] ?: 0.0) * 100).toInt()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isAmharic) "አዎንታዊ $posP%" else "Pos $posP%",
                                style = MaterialTheme.typography.labelSmall,
                                color = PositiveGreen,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (isAmharic) "ገለልተኛ $neuP%" else "Neu $neuP%",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeutralAmber,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (isAmharic) "አሉታዊ $negP%" else "Neg $negP%",
                                style = MaterialTheme.typography.labelSmall,
                                color = NegativeCrimson,
                                fontWeight = FontWeight.SemiBold
                            )
                            UrgencyChip(mlPreview.urgencyHint, isAmharic)
                        }
                        if (mlPreview.topSignals.isNotEmpty()) {
                            Text(
                                text = "${if (isAmharic) "ቁልፍ ምልክቶች" else "ML Signals"}: ${mlPreview.topSignals.joinToString(", ")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Rating 1..5
            Column {
                Text(
                    text = if (isAmharic) "የአገልግሎት ደረጃ ($rating / 5)" else "Service Rating ($rating / 5)",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    (1..5).forEach { star ->
                        IconButton(onClick = { rating = star }) {
                            Icon(
                                imageVector = if (star <= rating) Icons.Filled.Star else Icons.Filled.StarBorder,
                                contentDescription = "Rate $star",
                                tint = UoGGold,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                }
            }

            // Anonymous Toggle
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isAmharic) "ማንነትን ሳይገልጹ ያስገቡ" else "Submit Anonymously",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (isAmharic) {
                                "ማንነትዎ ከተቋሙ መረጃ ሙሉ በሙሉ ይለያል።"
                            } else {
                                "Your UID and name are omitted from institutional records."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = anonymous,
                        onCheckedChange = { anonymous = it },
                        modifier = Modifier.testTag("anonymous_switch")
                    )
                }
            }

            if (validationError != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = validationError!!,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (actionState is ActionState.Error) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = actionState.message,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Button(
                onClick = {
                    if (subject.trim().length < 2) {
                        subjectError = true
                        validationError = if (isAmharic) "እባክዎ ርዕሰ ጉዳይ ያስገቡ።" else "Subject must be at least 2 characters."
                        coroutineScope.launch {
                            scrollState.animateScrollTo((subjectOffsetY - 40).coerceAtLeast(0))
                            subjectFocusRequester.requestFocus()
                        }
                        return@Button
                    }
                    if (description.trim().length < 5) {
                        descriptionError = true
                        validationError = if (isAmharic) "እባክዎ ዝርዝር አስተያየት ያስገቡ።" else "Description must be at least 5 characters."
                        coroutineScope.launch {
                            scrollState.animateScrollTo((descriptionOffsetY - 40).coerceAtLeast(0))
                            descriptionFocusRequester.requestFocus()
                        }
                        return@Button
                    }
                    val colId = selectedCollege?.id ?: "CUSTOM_COLLEGE"
                    val colName = selectedCollege?.displayName(isAmharic) ?: customCollegeName.ifBlank { "University of Gondar" }
                    val depId = selectedDept?.id ?: "CUSTOM_DEPT"
                    val depName = selectedDept?.displayName(isAmharic) ?: customDeptName.ifBlank { "General Unit" }
                    val crsCode = selectedCourse?.code ?: ""
                    val crsName = selectedCourse?.displayName(isAmharic) ?: customCourseName

                    onSubmit(
                        anonymous,
                        colId,
                        colName,
                        depId,
                        depName,
                        programName,
                        academicYear,
                        semester,
                        crsCode,
                        crsName,
                        selectedCategory.enLabel,
                        subject.trim(),
                        description.trim(),
                        feedbackLang,
                        rating
                    )
                },
                enabled = !isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("submit_feedback_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(if (isAmharic) "በAI በመተንተን ላይ..." else "Analyzing with Gemini AI...")
                } else {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isAmharic) "በAI ተንትን እና ላክ" else "Analyze & Submit Feedback")
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> SimpleDropdownSelector(
    label: String,
    selectedText: String,
    options: List<Pair<String, T>>,
    onSelected: (T) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded }
    ) {
        OutlinedTextField(
            value = selectedText,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                .fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { (title, value) ->
                DropdownMenuItem(
                    text = { Text(title) },
                    onClick = {
                        onSelected(value)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
fun FeedbackHistoryScreen(
    isAmharic: Boolean,
    isStaffOrAdmin: Boolean,
    studentHistory: List<StudentFeedbackHistoryRef>,
    institutionalFeedback: List<FeedbackEntry>,
    onOpenDetail: (String) -> Unit,
    onEditPending: (StudentFeedbackHistoryRef, String, String, Int, String) -> Unit
) {
    var editingItem by remember { mutableStateOf<StudentFeedbackHistoryRef?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (isStaffOrAdmin) {
                    if (isAmharic) "የተቋሙ አስተያየቶች" else "Institutional Feedback Queue"
                } else {
                    if (isAmharic) "የአስተያየት ታሪክ" else "My Feedback History"
                },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }

        if (isStaffOrAdmin) {
            if (institutionalFeedback.isEmpty()) {
                item {
                    EmptyDashboardCard(
                        icon = Icons.Filled.Psychology,
                        message = if (isAmharic) "ምንም የተመዘገበ አስተያየት የለም።" else "No feedback items available in your scope."
                    )
                }
            } else {
                items(institutionalFeedback, key = { it.id }) { fb ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenDetail(fb.id) }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = fb.subject,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                SentimentBadge(fb.parsedSentiment, isAmharic, fb.sentimentConfidence)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = fb.description,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${fb.departmentName} • ${fb.authorLabel}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                UrgencyChip(fb.parsedUrgency, isAmharic)
                            }
                        }
                    }
                }
            }
        } else {
            if (studentHistory.isEmpty()) {
                item {
                    EmptyDashboardCard(
                        icon = Icons.Filled.Psychology,
                        message = if (isAmharic) "እስካሁን አስተያየት አልላኩም።" else "You have not submitted any feedback yet."
                    )
                }
            } else {
                items(studentHistory, key = { it.feedbackId }) { item ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenDetail(item.feedbackId) }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.subject,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                SentimentBadge(item.parsedSentiment, isAmharic, item.sentimentConfidence)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(text = item.description, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${item.parsedStatus.label(isAmharic)} • ${if (item.anonymousSubmission) "Anonymous" else "Identified"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (!item.anonymousSubmission && item.status == FeedbackStatus.SUBMITTED.name) {
                                    TextButton(onClick = { editingItem = item }) {
                                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isAmharic) "አርትዕ" else "Edit")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(18.dp)) }
    }

    if (editingItem != null) {
        val current = editingItem!!
        var editSubj by remember { mutableStateOf(current.subject) }
        var editDesc by remember { mutableStateOf(current.description) }
        var editRating by remember { mutableIntStateOf(current.rating) }

        AlertDialog(
            onDismissRequest = { editingItem = null },
            title = { Text(if (isAmharic) "አስተያየት አርትዕ" else "Edit Pending Feedback") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editSubj,
                        onValueChange = { editSubj = it },
                        label = { Text(if (isAmharic) "ርዕሰ ጉዳይ" else "Subject") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = editDesc,
                        onValueChange = { editDesc = it },
                        label = { Text(if (isAmharic) "ዝርዝር" else "Description") },
                        maxLines = 4
                    )
                    Row {
                        (1..5).forEach { star ->
                            IconButton(onClick = { editRating = star }) {
                                Icon(
                                    if (star <= editRating) Icons.Filled.Star else Icons.Filled.StarBorder,
                                    contentDescription = "Star $star",
                                    tint = UoGGold
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onEditPending(current, editSubj, editDesc, editRating, current.language)
                    editingItem = null
                }) {
                    Text(if (isAmharic) "አስቀምጥ" else "Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingItem = null }) {
                    Text(if (isAmharic) "ሰርዝ" else "Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedbackDetailAndSentimentScreen(
    feedbackId: String,
    isAmharic: Boolean,
    effectiveRole: UserRole,
    institutionalFeedback: List<FeedbackEntry>,
    studentHistory: List<StudentFeedbackHistoryRef>,
    mlModel: FeedbackNaiveBayesModel = FeedbackMlEngine.baseModel,
    onUpdateReview: (FeedbackEntry, FeedbackStatus, String) -> Unit,
    onBack: () -> Unit
) {
    val instItem = institutionalFeedback.firstOrNull { it.id == feedbackId }
    val histItem = studentHistory.firstOrNull { it.feedbackId == feedbackId }

    val subject = instItem?.subject ?: histItem?.subject ?: "Feedback"
    val description = instItem?.description ?: histItem?.description ?: ""
    val category = instItem?.category ?: histItem?.category ?: ""
    val sentiment = instItem?.parsedSentiment ?: histItem?.parsedSentiment ?: SentimentLabel.NEUTRAL
    val confidence = instItem?.sentimentConfidence ?: histItem?.sentimentConfidence ?: 0.0
    val keywords = instItem?.keywords ?: histItem?.keywords ?: ""
    val topic = instItem?.topic ?: histItem?.topic ?: ""
    val aiSummary = instItem?.aiSummary ?: histItem?.aiSummary ?: ""
    val lang = instItem?.detectedLanguage ?: histItem?.language ?: "en"
    val status = instItem?.parsedStatus ?: histItem?.parsedStatus ?: FeedbackStatus.SUBMITTED
    val rating = instItem?.rating ?: histItem?.rating ?: 0
    val localMlPrediction = remember(subject, description, rating, mlModel) {
        mlModel.predict("$subject $description", rating.takeIf { it in 1..5 })
    }

    var selectedStatus by remember(status) { mutableStateOf(status) }
    var responseNote by remember(instItem) { mutableStateOf(instItem?.responseNote ?: "") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isAmharic) "የአስተያየት እና የAI ትንተና ውጤት" else "Feedback & Sentiment Results") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = subject, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        SentimentBadge(sentiment, isAmharic, confidence)
                    }
                    Text(
                        text = "$category • ${status.label(isAmharic)} • Rating $rating/5",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (instItem != null) {
                        Text(
                            text = "${instItem.collegeName} • ${instItem.departmentName} • ${instItem.authorLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(text = description, style = MaterialTheme.typography.bodyLarge)
                }
            }

            // AI Sentiment Breakdown Card
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Psychology, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isAmharic) "የAI ስሜት እና NLP ትንተና" else "AI Sentiment & NLP Breakdown",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "${if (isAmharic) "እርግጠኝነት" else "Confidence"}: ${(confidence * 100).toInt()}%",
                        style = MaterialTheme.typography.labelLarge
                    )
                    LinearProgressIndicator(
                        progress = { confidence.toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                    )
                    Text(
                        text = "${if (isAmharic) "የተለየ ቋንቋ" else "Detected Language"}: $lang",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (topic.isNotBlank()) {
                        Text(
                            text = "${if (isAmharic) "ርዕስ" else "Topic"}: $topic",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (keywords.isNotBlank()) {
                        Text(
                            text = "${if (isAmharic) "ቁልፍ ቃላት" else "Key Terms"}: $keywords",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    if (aiSummary.isNotBlank()) {
                        Text(
                            text = "${if (isAmharic) "AI ማጠቃለያ" else "AI Summary"}: $aiSummary",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    if (lang != "en") {
                        Text(
                            text = "Ethiopic Normalized: ${BilingualNlpUtils.normalizeAmharic(description).take(140)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isAmharic) "የML (Naive Bayes) ንጽጽር" else "On-Device ML (Naive Bayes)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (localMlPrediction.sentiment == sentiment) {
                                        if (isAmharic) "ከGemini AI ውጤት ጋር ይስማማል" else "Agrees with Gemini AI classification"
                                    } else {
                                        if (isAmharic) "ሁለተኛ ML ምልከታ" else "Independent statistical ML view"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            SentimentBadge(
                                sentiment = localMlPrediction.sentiment,
                                isAmharic = isAmharic,
                                confidence = localMlPrediction.confidence
                            )
                        }
                    }
                }
            }

            if (instItem != null && effectiveRole != UserRole.STUDENT) {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (isAmharic) "የግምገማ ሁኔታ እና ምላሽ" else "Staff Review & Action Status",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FeedbackStatus.entries.forEach { st ->
                                FilterChip(
                                    selected = selectedStatus == st,
                                    onClick = { selectedStatus = st },
                                    label = { Text(st.label(isAmharic)) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = responseNote,
                            onValueChange = { responseNote = it },
                            label = { Text(if (isAmharic) "የአስተዳደር / መምህር ማስታወሻ" else "Management / Lecturer Response Note") },
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 3
                        )
                        Button(
                            onClick = { onUpdateReview(instItem, selectedStatus, responseNote) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (isAmharic) "ሁኔታ አዘምን" else "Update Status")
                        }
                    }
                }
            }
        }
    }
}
