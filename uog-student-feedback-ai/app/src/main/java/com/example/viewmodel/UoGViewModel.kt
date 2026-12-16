package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiAssistantResponse
import com.example.ai.FeedbackMlEngine
import com.example.ai.MlAnalyticsBundle
import com.example.ai.SentimentAiService
import com.example.core.PreferencesManager
import com.example.data.UoGRepository
import com.example.model.AppNotification
import com.example.model.AuditLog
import com.example.model.DecisionRecommendation
import com.example.model.FeedbackEntry
import com.example.model.FeedbackStatus
import com.example.model.InstitutionalUnit
import com.example.model.RecommendationStatus
import com.example.model.SentimentLabel
import com.example.model.StudentFeedbackHistoryRef
import com.example.model.SystemConfig
import com.example.model.UnitType
import com.example.model.UrgencyLevel
import com.example.model.UserProfile
import com.example.model.UserRole
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

sealed interface ActionState {
    data object Idle : ActionState
    data object Working : ActionState
    data class Success(val message: String) : ActionState
    data class Error(val message: String) : ActionState
}

sealed interface AiAssistantUiState {
    data object Idle : AiAssistantUiState
    data object Loading : AiAssistantUiState
    data class Success(val response: AiAssistantResponse) : AiAssistantUiState
    data class Error(val message: String) : AiAssistantUiState
}

data class FeedbackAnalyticsSummary(
    val totalCount: Int = 0,
    val positiveCount: Int = 0,
    val negativeCount: Int = 0,
    val neutralCount: Int = 0,
    val averageRating: Double = 0.0,
    val englishCount: Int = 0,
    val amharicCount: Int = 0,
    val mixedCount: Int = 0,
    val anonymousCount: Int = 0,
    val byDepartment: Map<String, Int> = emptyMap(),
    val byCategory: Map<String, Int> = emptyMap(),
    val topIssues: List<Pair<String, Int>> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
class UoGViewModel(
    private val repository: UoGRepository,
    private val aiService: SentimentAiService,
    private val prefsManager: PreferencesManager,
    private val currentUserId: String
) : ViewModel() {

    val isBootstrappedAdmin: Boolean = repository.isBootstrappedAdmin()
    private val resumeRetryTrigger = MutableStateFlow(0)

    private fun <T> Flow<T>.toSafeUiState(tag: String): StateFlow<DataUiState<T>> =
        resumeRetryTrigger
            .flatMapLatest {
                this@toSafeUiState
                    .map<T, DataUiState<T>> { DataUiState.Success(it) }
                    .retryWhen { cause, attempt ->
                        if (cause is CancellationException) {
                            false
                        } else if (attempt < 3) {
                            Log.w("UoGViewModel", "Retrying $tag stream after transient error (attempt ${attempt + 1})", cause)
                            delay(500L * (attempt + 1))
                            true
                        } else {
                            false
                        }
                    }
                    .catch { error ->
                        if (error is CancellationException) throw error
                        Log.w("UoGViewModel", "Error observing $tag", error)
                        emit(DataUiState.Error(error.localizedMessage ?: "Failed to load $tag"))
                    }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = DataUiState.Loading
            )

    val userProfileState: StateFlow<DataUiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).toSafeUiState("userProfile")

    val studentHistoryState: StateFlow<DataUiState<List<StudentFeedbackHistoryRef>>> =
        repository.observeStudentHistory(currentUserId).toSafeUiState("studentHistory")

    val institutionalFeedbackState: StateFlow<DataUiState<List<FeedbackEntry>>> =
        userProfileState.flatMapLatest { profileUi ->
            val profile = (profileUi as? DataUiState.Success)?.data
            val role = profile?.parsedRole ?: UserRole.STUDENT
            if (isBootstrappedAdmin || role != UserRole.STUDENT) {
                repository.observeInstitutionalFeedback(currentUserId, isBootstrappedAdmin || role == UserRole.SYSTEM_ADMIN)
            } else {
                flowOf(emptyList())
            }
        }.toSafeUiState("institutionalFeedback")

    val institutionalUnitsState: StateFlow<DataUiState<List<InstitutionalUnit>>> =
        userProfileState.flatMapLatest { profileUi ->
            val profile = (profileUi as? DataUiState.Success)?.data
            val includeInactive = isBootstrappedAdmin || profile?.parsedRole == UserRole.SYSTEM_ADMIN
            repository.observeInstitutionalUnits(includeInactive)
        }.toSafeUiState("institutionalUnits")

    val recommendationsState: StateFlow<DataUiState<List<DecisionRecommendation>>> =
        userProfileState.flatMapLatest { profileUi ->
            val profile = (profileUi as? DataUiState.Success)?.data
            val role = profile?.parsedRole ?: UserRole.STUDENT
            if (isBootstrappedAdmin || role != UserRole.STUDENT) {
                repository.observeRecommendations(currentUserId, isBootstrappedAdmin || role == UserRole.SYSTEM_ADMIN)
            } else {
                flowOf(emptyList())
            }
        }.toSafeUiState("recommendations")

    val publicNotificationsState: StateFlow<DataUiState<List<AppNotification>>> =
        repository.observePublicNotifications().toSafeUiState("publicNotifications")

    val directNotificationsState: StateFlow<DataUiState<List<AppNotification>>> =
        repository.observeDirectNotifications(currentUserId).toSafeUiState("directNotifications")

    val allUsersState: StateFlow<DataUiState<List<UserProfile>>> =
        userProfileState.flatMapLatest { profileUi ->
            val profile = (profileUi as? DataUiState.Success)?.data
            if (isBootstrappedAdmin || profile?.parsedRole == UserRole.SYSTEM_ADMIN) {
                repository.observeAllUsers()
            } else {
                flowOf(emptyList())
            }
        }.toSafeUiState("allUsers")

    val auditLogsState: StateFlow<DataUiState<List<AuditLog>>> =
        userProfileState.flatMapLatest { profileUi ->
            val profile = (profileUi as? DataUiState.Success)?.data
            val isAdmin = isBootstrappedAdmin || profile?.parsedRole == UserRole.SYSTEM_ADMIN
            repository.observeAuditLogs(currentUserId, isAdmin)
        }.toSafeUiState("auditLogs")

    val systemConfigState: StateFlow<DataUiState<SystemConfig>> =
        repository.observeSystemConfig().toSafeUiState("systemConfig")

    val mlAnalyticsState: StateFlow<MlAnalyticsBundle> =
        institutionalFeedbackState
            .map { uiState ->
                val entries = (uiState as? DataUiState.Success)?.data.orEmpty()
                FeedbackMlEngine.analyzeInstitutionalBundle(entries)
            }
            .flowOn(Dispatchers.Default)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = FeedbackMlEngine.analyzeInstitutionalBundle(emptyList())
            )

    private val _previewRole = MutableStateFlow<UserRole?>(null)
    val previewRole: StateFlow<UserRole?> = _previewRole.asStateFlow()

    private val _actionState = MutableStateFlow<ActionState>(ActionState.Idle)
    val actionState: StateFlow<ActionState> = _actionState.asStateFlow()

    private val _aiAssistantState = MutableStateFlow<AiAssistantUiState>(AiAssistantUiState.Idle)
    val aiAssistantState: StateFlow<AiAssistantUiState> = _aiAssistantState.asStateFlow()

    init {
        viewModelScope.launch {
            val savedLang = runCatching { prefsManager.prefsFlow.first().languageCode }.getOrDefault("en")
            repository.ensureUserProfile(preferredLanguage = savedLang)
        }
    }

    fun syncOnResume() {
        viewModelScope.launch {
            val currentProfile = (userProfileState.value as? DataUiState.Success)?.data
            val hasErroredStream = listOf(
                userProfileState.value,
                studentHistoryState.value,
                institutionalUnitsState.value,
                institutionalFeedbackState.value,
                recommendationsState.value,
                publicNotificationsState.value,
                directNotificationsState.value,
                allUsersState.value,
                auditLogsState.value,
                systemConfigState.value
            ).any { it is DataUiState.Error }
            if (currentProfile == null) {
                val savedLang = runCatching { prefsManager.prefsFlow.first().languageCode }.getOrDefault("en")
                repository.ensureUserProfile(preferredLanguage = savedLang)
                resumeRetryTrigger.value += 1
            } else if (hasErroredStream) {
                resumeRetryTrigger.value += 1
            }
        }
    }

    fun setPreviewRole(role: UserRole?) {
        _previewRole.value = role
    }

    fun clearActionState() {
        _actionState.value = ActionState.Idle
    }

    fun clearAiAssistant() {
        _aiAssistantState.value = AiAssistantUiState.Idle
    }

    fun askInstitutionalAi(question: String, isAmharic: Boolean) {
        val entries = (institutionalFeedbackState.value as? DataUiState.Success)?.data.orEmpty()
        val mlBundle = mlAnalyticsState.value
        viewModelScope.launch {
            _aiAssistantState.value = AiAssistantUiState.Loading
            val res = aiService.askInstitutionalAi(
                question = question,
                feedbackEntries = entries,
                mlBundle = mlBundle,
                outputLanguage = if (isAmharic) "am" else "en"
            )
            _aiAssistantState.value = res.fold(
                onSuccess = { AiAssistantUiState.Success(it) },
                onFailure = { AiAssistantUiState.Error(it.localizedMessage ?: "AI assistant request failed.") }
            )
        }
    }

    fun setLanguage(languageCode: String, currentProfile: UserProfile?) {
        viewModelScope.launch {
            prefsManager.setLanguage(languageCode)
            if (currentProfile != null) {
                repository.updateUserProfile(
                    userId = currentProfile.userId,
                    fullName = currentProfile.fullName,
                    studentIdNumber = currentProfile.studentIdNumber,
                    collegeId = currentProfile.collegeId,
                    collegeName = currentProfile.collegeName,
                    departmentId = currentProfile.departmentId,
                    departmentName = currentProfile.departmentName,
                    programId = currentProfile.programId,
                    academicYear = currentProfile.academicYear,
                    semester = currentProfile.semester,
                    preferredLanguage = languageCode
                )
            }
        }
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch { prefsManager.setDarkMode(enabled) }
    }

    fun saveProfile(
        fullName: String,
        studentIdNumber: String,
        collegeId: String,
        collegeName: String,
        departmentId: String,
        departmentName: String,
        programId: String,
        academicYear: String,
        semester: String,
        preferredLanguage: String
    ) {
        viewModelScope.launch {
            _actionState.value = ActionState.Working
            val res = repository.updateUserProfile(
                userId = currentUserId,
                fullName = fullName,
                studentIdNumber = studentIdNumber,
                collegeId = collegeId,
                collegeName = collegeName,
                departmentId = departmentId,
                departmentName = departmentName,
                programId = programId,
                academicYear = academicYear,
                semester = semester,
                preferredLanguage = preferredLanguage
            )
            _actionState.value = res.fold(
                onSuccess = { ActionState.Success("Profile saved successfully.") },
                onFailure = { ActionState.Error(it.localizedMessage ?: "Failed to save profile.") }
            )
        }
    }

    fun submitFeedbackWithAi(
        userProfile: UserProfile,
        anonymousSubmission: Boolean,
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
        rating: Int,
        onComplete: (String) -> Unit
    ) {
        viewModelScope.launch {
            _actionState.value = ActionState.Working
            val aiOutcome = aiService.analyzeFeedback(
                subject = subject,
                description = description,
                category = category,
                rating = rating,
                uiLanguage = language
            )
            val analysis = aiOutcome.getOrElse { err ->
                _actionState.value = ActionState.Error(
                    err.localizedMessage ?: "AI sentiment analysis failed. Please verify connectivity and retry."
                )
                return@launch
            }

            val submitRes = repository.submitFeedback(
                userProfile = userProfile,
                anonymousSubmission = anonymousSubmission,
                collegeId = collegeId,
                collegeName = collegeName,
                departmentId = departmentId,
                departmentName = departmentName,
                programName = programName,
                academicYear = academicYear,
                semester = semester,
                courseCode = courseCode,
                courseName = courseName,
                category = category,
                subject = subject,
                description = description,
                language = language,
                rating = rating,
                aiResult = analysis
            )
            submitRes.fold(
                onSuccess = { feedbackId ->
                    _actionState.value = ActionState.Success(
                        "Submitted & analyzed (${analysis.sentiment.name}, ${(analysis.confidence * 100).toInt()}% confidence)"
                    )
                    onComplete(feedbackId)
                },
                onFailure = { err ->
                    _actionState.value = ActionState.Error(err.localizedMessage ?: "Submission failed.")
                }
            )
        }
    }

    fun editPendingFeedbackWithAi(
        historyItem: StudentFeedbackHistoryRef,
        subject: String,
        description: String,
        rating: Int,
        language: String
    ) {
        viewModelScope.launch {
            _actionState.value = ActionState.Working
            val aiOutcome = aiService.analyzeFeedback(
                subject = subject,
                description = description,
                category = historyItem.category,
                rating = rating,
                uiLanguage = language
            )
            val analysis = aiOutcome.getOrElse { err ->
                _actionState.value = ActionState.Error(err.localizedMessage ?: "AI re-analysis failed.")
                return@launch
            }
            val res = repository.updateStudentPendingFeedback(
                historyItem = historyItem,
                subject = subject,
                description = description,
                rating = rating,
                language = language,
                aiResult = analysis
            )
            _actionState.value = res.fold(
                onSuccess = { ActionState.Success("Feedback updated and re-analyzed.") },
                onFailure = { ActionState.Error(it.localizedMessage ?: "Update failed.") }
            )
        }
    }

    fun updateFeedbackReview(
        feedback: FeedbackEntry,
        newStatus: FeedbackStatus,
        responseNote: String
    ) {
        viewModelScope.launch {
            _actionState.value = ActionState.Working
            val res = repository.updateFeedbackReviewStatus(feedback, newStatus, responseNote)
            _actionState.value = res.fold(
                onSuccess = { ActionState.Success("Review status updated.") },
                onFailure = { ActionState.Error(it.localizedMessage ?: "Update failed.") }
            )
        }
    }

    fun generateDecisionSupportRecommendations(
        feedbackEntries: List<FeedbackEntry>,
        scopeLabel: String,
        language: String
    ) {
        viewModelScope.launch {
            _actionState.value = ActionState.Working
            val draftsRes = aiService.generateDecisionRecommendations(feedbackEntries, scopeLabel, language)
            val drafts = draftsRes.getOrElse { err ->
                _actionState.value = ActionState.Error(err.localizedMessage ?: "AI recommendation generation failed.")
                return@launch
            }
            val saveRes = repository.saveGeneratedRecommendations(drafts)
            _actionState.value = saveRes.fold(
                onSuccess = { ActionState.Success("Generated ${drafts.size} AI decision recommendations.") },
                onFailure = { ActionState.Error(it.localizedMessage ?: "Failed to save recommendations.") }
            )
        }
    }

    fun updateRecommendationDecision(
        rec: DecisionRecommendation,
        status: RecommendationStatus,
        priority: UrgencyLevel,
        notes: String,
        approverName: String
    ) {
        viewModelScope.launch {
            _actionState.value = ActionState.Working
            val res = repository.updateRecommendationDecision(rec, status, priority, notes, approverName)
            _actionState.value = res.fold(
                onSuccess = { ActionState.Success("Decision status updated to ${status.name}.") },
                onFailure = { ActionState.Error(it.localizedMessage ?: "Failed to update decision.") }
            )
        }
    }

    fun saveInstitutionalUnit(
        unitId: String?,
        unitType: UnitType,
        code: String,
        nameEn: String,
        nameAm: String,
        parentId: String,
        campus: String,
        activeStatus: Boolean
    ) {
        viewModelScope.launch {
            _actionState.value = ActionState.Working
            val res = repository.saveInstitutionalUnit(
                unitId = unitId,
                unitType = unitType,
                code = code,
                nameEn = nameEn,
                nameAm = nameAm,
                parentId = parentId,
                campus = campus,
                activeStatus = activeStatus,
                demoData = false
            )
            _actionState.value = res.fold(
                onSuccess = { ActionState.Success("Institutional unit saved.") },
                onFailure = { ActionState.Error(it.localizedMessage ?: "Failed to save unit.") }
            )
        }
    }

    fun toggleUnitActive(unit: InstitutionalUnit) {
        viewModelScope.launch {
            repository.toggleUnitActive(unit)
        }
    }

    fun updateUserRole(
        target: UserProfile,
        role: UserRole,
        active: Boolean,
        collegeId: String,
        collegeName: String,
        departmentId: String,
        departmentName: String
    ) {
        viewModelScope.launch {
            _actionState.value = ActionState.Working
            val res = repository.updateUserRoleAndStatus(
                target, role, active, collegeId, collegeName, departmentId, departmentName
            )
            _actionState.value = res.fold(
                onSuccess = { ActionState.Success("Updated ${target.fullName} to ${role.name}.") },
                onFailure = { ActionState.Error(it.localizedMessage ?: "Failed to update role.") }
            )
        }
    }

    fun publishAnnouncement(
        titleEn: String,
        titleAm: String,
        messageEn: String,
        messageAm: String,
        targetRole: String
    ) {
        viewModelScope.launch {
            _actionState.value = ActionState.Working
            val res = repository.publishAnnouncement(titleEn, titleAm, messageEn, messageAm, targetRole)
            _actionState.value = res.fold(
                onSuccess = { ActionState.Success("Announcement published.") },
                onFailure = { ActionState.Error(it.localizedMessage ?: "Failed to publish announcement.") }
            )
        }
    }

    fun saveSystemConfig(config: SystemConfig) {
        viewModelScope.launch {
            _actionState.value = ActionState.Working
            val res = repository.saveSystemConfig(config)
            _actionState.value = res.fold(
                onSuccess = { ActionState.Success("System settings saved.") },
                onFailure = { ActionState.Error(it.localizedMessage ?: "Failed to save settings.") }
            )
        }
    }

    fun loadSampleDemoDataset() {
        viewModelScope.launch {
            _actionState.value = ActionState.Working
            val res = repository.seedSampleDemoDataset()
            _actionState.value = res.fold(
                onSuccess = { ActionState.Success("Sample demonstration dataset loaded.") },
                onFailure = { ActionState.Error(it.localizedMessage ?: "Failed to load demo data.") }
            )
        }
    }

    companion object {
        fun computeAnalytics(entries: List<FeedbackEntry>): FeedbackAnalyticsSummary {
            if (entries.isEmpty()) return FeedbackAnalyticsSummary()
            val pos = entries.count { it.parsedSentiment == SentimentLabel.POSITIVE }
            val neg = entries.count { it.parsedSentiment == SentimentLabel.NEGATIVE }
            val neu = entries.count { it.parsedSentiment == SentimentLabel.NEUTRAL }
            val avgRating = entries.map { it.rating }.average()
            val en = entries.count { it.language == "en" }
            val am = entries.count { it.language == "am" }
            val mixed = entries.count { it.language == "mixed" }
            val anon = entries.count { it.anonymousSubmission }
            val byDept = entries.groupingBy { it.departmentName.ifBlank { "General" } }.eachCount()
            val byCat = entries.groupingBy { it.category }.eachCount()
            val topIssues = entries.filter { it.parsedSentiment == SentimentLabel.NEGATIVE }
                .groupingBy { it.topic.ifBlank { it.category } }
                .eachCount()
                .entries
                .sortedByDescending { it.value }
                .take(5)
                .map { it.key to it.value }

            return FeedbackAnalyticsSummary(
                totalCount = entries.size,
                positiveCount = pos,
                negativeCount = neg,
                neutralCount = neu,
                averageRating = avgRating,
                englishCount = en,
                amharicCount = am,
                mixedCount = mixed,
                anonymousCount = anon,
                byDepartment = byDept,
                byCategory = byCat,
                topIssues = topIssues
            )
        }
    }
}
