package com.example.data

import android.content.Context
import android.util.Log
import com.example.core.AppwriteAuthUser
import com.example.core.AppwriteManager
import com.example.model.AppNotification
import com.example.model.AuditLog
import com.example.model.DecisionRecommendation
import com.example.model.FeedbackCategory
import com.example.model.FeedbackEntry
import com.example.model.FeedbackStatus
import com.example.model.GeneratedRecommendationDraft
import com.example.model.InstitutionalUnit
import com.example.model.RecommendationStatus
import com.example.model.SentimentAnalysisResult
import com.example.model.SentimentLabel
import com.example.model.StaffDirectoryEntry
import com.example.model.StudentFeedbackHistoryRef
import com.example.model.SystemConfig
import com.example.model.UnitType
import com.example.model.UrgencyLevel
import com.example.model.UserProfile
import com.example.model.UserRole
import io.appwrite.ID
import io.appwrite.Permission
import io.appwrite.Query
import io.appwrite.Role
import io.appwrite.exceptions.AppwriteException
import io.appwrite.models.Document
import io.appwrite.services.Databases
import io.appwrite.services.Realtime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "UoGRepository"
private const val BOOTSTRAPPED_ADMIN_EMAIL = "amantoper6@gmail.com"
private const val QUERY_LIMIT = 100

object AppwriteCollections {
    const val USERS = "users"
    const val FEEDBACK_HISTORY = "feedback_history"
    const val INSTITUTIONAL_UNITS = "institutional_units"
    const val STAFF_DIRECTORY = "staff_directory"
    const val FEEDBACK = "feedback"
    const val RECOMMENDATIONS = "recommendations"
    const val NOTIFICATIONS = "notifications"
    const val AUDIT_LOGS = "audit_logs"
    const val SYSTEM_CONFIG = "system_config"
}

class UoGRepository(
    private val context: Context,
    private val databases: Databases = AppwriteManager.databases(context),
    private val realtime: Realtime = AppwriteManager.realtime(context),
    private val databaseId: String = AppwriteManager.databaseId
) {
    private val currentUser: AppwriteAuthUser?
        get() = AppwriteManager.authState.value

    private fun requireUserId(): String =
        currentUser?.id
            ?: throw IllegalStateException("User must be signed in before accessing Appwrite.")

    fun isBootstrappedAdmin(): Boolean {
        val user = currentUser ?: return false
        return user.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
    }

    private fun Document<Map<String, Any>>.str(key: String, default: String = ""): String =
        (data[key] as? String) ?: data[key]?.toString() ?: default

    private fun Document<Map<String, Any>>.bool(key: String, default: Boolean = false): Boolean =
        when (val v = data[key]) {
            is Boolean -> v
            is String -> v.equals("true", ignoreCase = true)
            else -> default
        }

    private fun Document<Map<String, Any>>.intVal(key: String, default: Int = 0): Int =
        when (val v = data[key]) {
            is Number -> v.toInt()
            is String -> v.toIntOrNull() ?: default
            else -> default
        }

    private fun Document<Map<String, Any>>.doubleVal(key: String, default: Double = 0.0): Double =
        when (val v = data[key]) {
            is Number -> v.toDouble()
            is String -> v.toDoubleOrNull() ?: default
            else -> default
        }

    private fun Document<Map<String, Any>>.strList(key: String): List<String> =
        when (val v = data[key]) {
            is List<*> -> v.mapNotNull { it?.toString()?.takeIf { s -> s.isNotBlank() } }
            else -> emptyList()
        }

    private fun Document<Map<String, Any>>.toUserProfile(): UserProfile = UserProfile(
        id = id,
        userId = str("userId", id),
        fullName = str("fullName"),
        email = str("email"),
        role = str("role", UserRole.STUDENT.name),
        studentIdNumber = str("studentIdNumber"),
        collegeId = str("collegeId"),
        collegeName = str("collegeName"),
        departmentId = str("departmentId"),
        departmentName = str("departmentName"),
        programId = str("programId"),
        academicYear = str("academicYear"),
        semester = str("semester"),
        preferredLanguage = str("preferredLanguage", "en"),
        activeStatus = bool("activeStatus", true),
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    private fun Document<Map<String, Any>>.toInstitutionalUnit(): InstitutionalUnit = InstitutionalUnit(
        id = id,
        unitType = str("unitType", UnitType.DEPARTMENT.name),
        code = str("code"),
        nameEn = str("nameEn"),
        nameAm = str("nameAm"),
        parentId = str("parentId"),
        campus = str("campus"),
        activeStatus = bool("activeStatus", true),
        demoData = bool("demoData", false),
        createdByUid = str("createdByUid"),
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    private fun Document<Map<String, Any>>.toFeedbackEntry(): FeedbackEntry = FeedbackEntry(
        id = id,
        authorId = str("authorId"),
        authorLabel = str("authorLabel"),
        anonymousSubmission = bool("anonymousSubmission", false),
        collegeId = str("collegeId"),
        collegeName = str("collegeName"),
        departmentId = str("departmentId"),
        departmentName = str("departmentName"),
        programName = str("programName"),
        academicYear = str("academicYear"),
        semester = str("semester"),
        courseCode = str("courseCode"),
        courseName = str("courseName"),
        category = str("category", FeedbackCategory.TEACHING_LEARNING.enLabel),
        subject = str("subject"),
        description = str("description"),
        language = str("language", "en"),
        rating = intVal("rating", 3),
        status = str("status", FeedbackStatus.SUBMITTED.name),
        sentiment = str("sentiment", SentimentLabel.NEUTRAL.name),
        sentimentConfidence = doubleVal("sentimentConfidence", 0.0),
        detectedLanguage = str("detectedLanguage", "en"),
        keywords = str("keywords"),
        topic = str("topic"),
        aiSummary = str("aiSummary"),
        urgencyLevel = str("urgencyLevel", UrgencyLevel.MEDIUM.name),
        responseNote = str("responseNote"),
        authorizedViewerUids = strList("authorizedViewerUids"),
        institutionalScope = str("institutionalScope", "UOG"),
        demoData = bool("demoData", false),
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    private fun Document<Map<String, Any>>.toHistoryRef(): StudentFeedbackHistoryRef = StudentFeedbackHistoryRef(
        id = id,
        feedbackId = str("feedbackId", id),
        ownerUid = str("ownerUid"),
        anonymousSubmission = bool("anonymousSubmission", false),
        collegeName = str("collegeName"),
        departmentName = str("departmentName"),
        courseName = str("courseName"),
        category = str("category"),
        subject = str("subject"),
        description = str("description"),
        language = str("language", "en"),
        rating = intVal("rating", 3),
        status = str("status", FeedbackStatus.SUBMITTED.name),
        sentiment = str("sentiment", SentimentLabel.NEUTRAL.name),
        sentimentConfidence = doubleVal("sentimentConfidence", 0.0),
        keywords = str("keywords"),
        topic = str("topic"),
        aiSummary = str("aiSummary"),
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    private fun Document<Map<String, Any>>.toRecommendation(): DecisionRecommendation = DecisionRecommendation(
        id = id,
        problemSummary = str("problemSummary"),
        aiFindings = str("aiFindings"),
        recommendationText = str("recommendationText"),
        priority = str("priority", UrgencyLevel.HIGH.name),
        status = str("status", RecommendationStatus.AI_SUGGESTED.name),
        sourceType = str("sourceType", "AI_GENERATED"),
        collegeId = str("collegeId"),
        collegeName = str("collegeName"),
        departmentId = str("departmentId"),
        departmentName = str("departmentName"),
        category = str("category"),
        evidenceCount = intVal("evidenceCount", 0),
        managementNotes = str("managementNotes"),
        createdByUid = str("createdByUid"),
        approvedByUid = str("approvedByUid"),
        approvedByName = str("approvedByName"),
        authorizedViewerUids = strList("authorizedViewerUids"),
        institutionalScope = str("institutionalScope", "UOG"),
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    private fun Document<Map<String, Any>>.toNotification(): AppNotification = AppNotification(
        id = id,
        titleEn = str("titleEn"),
        titleAm = str("titleAm"),
        messageEn = str("messageEn"),
        messageAm = str("messageAm"),
        targetRole = str("targetRole", "ALL"),
        targetUserId = str("targetUserId"),
        audienceScope = str("audienceScope", "PUBLIC_ANNOUNCEMENT"),
        createdByUid = str("createdByUid"),
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    private fun Document<Map<String, Any>>.toAuditLog(): AuditLog = AuditLog(
        id = id,
        actorUid = str("actorUid"),
        actorEmail = str("actorEmail"),
        action = str("action"),
        targetCollection = str("targetCollection"),
        targetId = str("targetId"),
        details = str("details"),
        institutionalScope = str("institutionalScope", "UOG"),
        createdAt = createdAt
    )

    private fun Document<Map<String, Any>>.toSystemConfig(): SystemConfig = SystemConfig(
        id = id,
        primaryModel = str("primaryModel", "gemini-2.5-flash"),
        fallbackModel = str("fallbackModel", "gemini-2.5-flash-lite"),
        bilingualDetectionEnabled = bool("bilingualDetectionEnabled", true),
        allowAnonymousFeedback = bool("allowAnonymousFeedback", true),
        allowStudentEditPending = bool("allowStudentEditPending", true),
        minConfidenceThreshold = doubleVal("minConfidenceThreshold", 0.65),
        configScope = str("configScope", "UOG"),
        updatedByUid = str("updatedByUid"),
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    private fun <T> observeCollection(
        collectionId: String,
        queries: List<String> = emptyList(),
        mapper: (List<Document<Map<String, Any>>>) -> T
    ): Flow<T> = callbackFlow {
        val refreshSignal = Channel<Unit>(Channel.CONFLATED)

        suspend fun fetchAndEmit() {
            val docs = withContext(Dispatchers.IO) {
                databases.listDocuments(
                    databaseId = databaseId,
                    collectionId = collectionId,
                    queries = queries + Query.limit(QUERY_LIMIT)
                ).documents
            }
            trySend(mapper(docs))
        }

        val worker = launch {
            try {
                fetchAndEmit()
                for (signal in refreshSignal) {
                    fetchAndEmit()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                close(Exception(AppwriteManager.formatError(e), e))
            }
        }

        val channel = "databases.$databaseId.collections.$collectionId.documents"
        val subscription = runCatching {
            realtime.subscribe(channel) {
                refreshSignal.trySend(Unit)
            }
        }.onFailure {
            Log.w(TAG, "Realtime subscription warning for $collectionId: ${it.message}")
        }.getOrNull()

        awaitClose {
            runCatching { subscription?.close() }
            refreshSignal.close()
            worker.cancel()
        }
    }

    private fun <T> observeDocumentOrNull(
        collectionId: String,
        documentId: String,
        defaultValue: T,
        mapper: (Document<Map<String, Any>>) -> T
    ): Flow<T> = callbackFlow {
        val refreshSignal = Channel<Unit>(Channel.CONFLATED)

        suspend fun fetchAndEmit() {
            val result = withContext(Dispatchers.IO) {
                try {
                    val doc = databases.getDocument(
                        databaseId = databaseId,
                        collectionId = collectionId,
                        documentId = documentId
                    )
                    mapper(doc)
                } catch (e: AppwriteException) {
                    if (e.code == 404) {
                        defaultValue
                    } else {
                        throw e
                    }
                }
            }
            trySend(result)
        }

        val worker = launch {
            try {
                fetchAndEmit()
                for (signal in refreshSignal) {
                    fetchAndEmit()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                close(Exception(AppwriteManager.formatError(e), e))
            }
        }

        val channel = "databases.$databaseId.collections.$collectionId.documents.$documentId"
        val subscription = runCatching {
            realtime.subscribe(channel) {
                refreshSignal.trySend(Unit)
            }
        }.onFailure {
            Log.w(TAG, "Realtime doc subscription warning for $collectionId/$documentId: ${it.message}")
        }.getOrNull()

        awaitClose {
            runCatching { subscription?.close() }
            refreshSignal.close()
            worker.cancel()
        }
    }

    private suspend fun getDocumentOrNull(collectionId: String, documentId: String): Document<Map<String, Any>>? =
        withContext(Dispatchers.IO) {
            try {
                databases.getDocument(databaseId = databaseId, collectionId = collectionId, documentId = documentId)
            } catch (e: AppwriteException) {
                if (e.code == 404) null else throw e
            }
        }

    // --- USER PROFILE & RBAC ---
    fun observeUserProfile(userId: String): Flow<UserProfile?> =
        observeDocumentOrNull(AppwriteCollections.USERS, userId, null) { it.toUserProfile() }

    suspend fun ensureUserProfile(preferredLanguage: String): Result<UserProfile> {
        val user = currentUser ?: return Result.failure(IllegalStateException("Not authenticated"))
        return try {
            val existing = getDocumentOrNull(AppwriteCollections.USERS, user.id)
            if (existing != null) {
                var profile = existing.toUserProfile()
                if (isBootstrappedAdmin() && (profile.role != UserRole.SYSTEM_ADMIN.name || !profile.activeStatus)) {
                    withContext(Dispatchers.IO) {
                        databases.updateDocument(
                            databaseId = databaseId,
                            collectionId = AppwriteCollections.USERS,
                            documentId = user.id,
                            data = mapOf(
                                "role" to UserRole.SYSTEM_ADMIN.name,
                                "activeStatus" to true
                            )
                        )
                    }
                    upsertStaffDirectory(
                        targetUid = user.id,
                        fullName = profile.fullName.ifBlank { "UoG Administrator" },
                        role = UserRole.SYSTEM_ADMIN.name,
                        collegeId = profile.collegeId,
                        departmentId = profile.departmentId,
                        activeStatus = true
                    )
                    profile = profile.copy(role = UserRole.SYSTEM_ADMIN.name, activeStatus = true)
                } else if (isBootstrappedAdmin()) {
                    val staffDoc = getDocumentOrNull(AppwriteCollections.STAFF_DIRECTORY, user.id)
                    if (staffDoc == null) {
                        upsertStaffDirectory(
                            targetUid = user.id,
                            fullName = profile.fullName.ifBlank { "UoG Administrator" },
                            role = UserRole.SYSTEM_ADMIN.name,
                            collegeId = profile.collegeId,
                            departmentId = profile.departmentId,
                            activeStatus = true
                        )
                    }
                }
                Result.success(profile)
            } else {
                val initialRole = if (isBootstrappedAdmin()) UserRole.SYSTEM_ADMIN.name else UserRole.STUDENT.name
                val displayName = user.name.takeIf { it.length >= 2 } ?: "UoG Member"
                val email = user.email.ifBlank { "member@uog.edu.et" }
                val payload = mapOf(
                    "userId" to user.id,
                    "fullName" to displayName.take(100),
                    "email" to email.take(120),
                    "role" to initialRole,
                    "preferredLanguage" to (if (preferredLanguage == "am") "am" else "en"),
                    "activeStatus" to true
                )
                val createdDoc = withContext(Dispatchers.IO) {
                    databases.createDocument(
                        databaseId = databaseId,
                        collectionId = AppwriteCollections.USERS,
                        documentId = user.id,
                        data = payload,
                        permissions = listOf(
                            Permission.read(Role.users()),
                            Permission.update(Role.users())
                        )
                    )
                }
                if (initialRole == UserRole.SYSTEM_ADMIN.name) {
                    upsertStaffDirectory(user.id, displayName, initialRole, "", "", true)
                }
                Result.success(createdDoc.toUserProfile())
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "ensureUserProfile failed", e)
            Result.failure(Exception(AppwriteManager.formatError(e), e))
        }
    }

    suspend fun updateUserProfile(
        userId: String,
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
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cannot update another user's profile directly." }
            require(fullName.trim().length in 2..100) { "Full name must be 2 to 100 characters." }

            val updates = mapOf(
                "fullName" to fullName.trim().take(100),
                "studentIdNumber" to studentIdNumber.trim().take(40),
                "collegeId" to collegeId.trim().take(128),
                "collegeName" to collegeName.trim().take(120),
                "departmentId" to departmentId.trim().take(128),
                "departmentName" to departmentName.trim().take(120),
                "programId" to programId.trim().take(128),
                "academicYear" to academicYear.trim().take(40),
                "semester" to semester.trim().take(40),
                "preferredLanguage" to (if (preferredLanguage == "am") "am" else "en")
            )
            withContext(Dispatchers.IO) {
                databases.updateDocument(
                    databaseId = databaseId,
                    collectionId = AppwriteCollections.USERS,
                    documentId = userId,
                    data = updates
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(AppwriteManager.formatError(e), e))
        }
    }

    fun observeAllUsers(): Flow<List<UserProfile>> =
        observeCollection(AppwriteCollections.USERS) { docs ->
            docs.map { it.toUserProfile() }.sortedBy { it.fullName.lowercase() }
        }

    suspend fun updateUserRoleAndStatus(
        targetUser: UserProfile,
        newRole: UserRole,
        activeStatus: Boolean,
        collegeId: String,
        collegeName: String,
        departmentId: String,
        departmentName: String
    ): Result<Unit> {
        return try {
            requireUserId()
            val updates = mapOf(
                "role" to newRole.name,
                "activeStatus" to activeStatus,
                "collegeId" to collegeId.take(128),
                "collegeName" to collegeName.take(120),
                "departmentId" to departmentId.take(128),
                "departmentName" to departmentName.take(120)
            )
            withContext(Dispatchers.IO) {
                databases.updateDocument(
                    databaseId = databaseId,
                    collectionId = AppwriteCollections.USERS,
                    documentId = targetUser.userId,
                    data = updates
                )
            }

            if (newRole != UserRole.STUDENT) {
                upsertStaffDirectory(
                    targetUid = targetUser.userId,
                    fullName = targetUser.fullName,
                    role = newRole.name,
                    collegeId = collegeId,
                    departmentId = departmentId,
                    activeStatus = activeStatus
                )
            } else {
                val staffDoc = getDocumentOrNull(AppwriteCollections.STAFF_DIRECTORY, targetUser.userId)
                if (staffDoc != null) {
                    withContext(Dispatchers.IO) {
                        databases.updateDocument(
                            databaseId = databaseId,
                            collectionId = AppwriteCollections.STAFF_DIRECTORY,
                            documentId = targetUser.userId,
                            data = mapOf("activeStatus" to false)
                        )
                    }
                }
            }

            logAuditAction(
                action = "UPDATE_USER_ROLE",
                targetCollection = AppwriteCollections.USERS,
                targetId = targetUser.userId,
                details = "Updated ${targetUser.fullName} role to ${newRole.name} (active=$activeStatus)"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(AppwriteManager.formatError(e), e))
        }
    }

    private suspend fun upsertStaffDirectory(
        targetUid: String,
        fullName: String,
        role: String,
        collegeId: String,
        departmentId: String,
        activeStatus: Boolean
    ) {
        val existing = getDocumentOrNull(AppwriteCollections.STAFF_DIRECTORY, targetUid)
        withContext(Dispatchers.IO) {
            if (existing != null) {
                databases.updateDocument(
                    databaseId = databaseId,
                    collectionId = AppwriteCollections.STAFF_DIRECTORY,
                    documentId = targetUid,
                    data = mapOf(
                        "fullName" to fullName.take(100),
                        "role" to role,
                        "collegeId" to collegeId.take(128),
                        "departmentId" to departmentId.take(128),
                        "activeStatus" to activeStatus
                    )
                )
            } else {
                databases.createDocument(
                    databaseId = databaseId,
                    collectionId = AppwriteCollections.STAFF_DIRECTORY,
                    documentId = targetUid,
                    data = mapOf(
                        "userId" to targetUid,
                        "fullName" to fullName.take(100),
                        "role" to role,
                        "collegeId" to collegeId.take(128),
                        "departmentId" to departmentId.take(128),
                        "activeStatus" to activeStatus
                    ),
                    permissions = listOf(
                        Permission.read(Role.users()),
                        Permission.update(Role.users())
                    )
                )
            }
        }
    }

    // --- INSTITUTIONAL STRUCTURE ---
    fun observeInstitutionalUnits(includeInactive: Boolean): Flow<List<InstitutionalUnit>> {
        val queries = if (includeInactive) {
            emptyList()
        } else {
            listOf(Query.equal("activeStatus", true))
        }
        return observeCollection(AppwriteCollections.INSTITUTIONAL_UNITS, queries) { docs ->
            docs.map { it.toInstitutionalUnit() }
                .sortedWith(compareBy({ it.unitType }, { it.nameEn }))
        }
    }

    suspend fun saveInstitutionalUnit(
        unitId: String?,
        unitType: UnitType,
        code: String,
        nameEn: String,
        nameAm: String,
        parentId: String,
        campus: String,
        activeStatus: Boolean,
        demoData: Boolean
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            require(code.trim().isNotEmpty() && code.trim().length <= 40) { "Code must be 1 to 40 chars." }
            require(nameEn.trim().length in 2..150) { "English name must be 2 to 150 chars." }
            require(nameAm.trim().length in 2..150) { "Amharic name must be 2 to 150 chars." }

            if (unitId.isNullOrBlank()) {
                val docId = ID.unique()
                val payload = mapOf(
                    "unitType" to unitType.name,
                    "code" to code.trim().take(40),
                    "nameEn" to nameEn.trim().take(150),
                    "nameAm" to nameAm.trim().take(150),
                    "parentId" to parentId.trim().take(128),
                    "campus" to campus.trim().take(100),
                    "activeStatus" to activeStatus,
                    "demoData" to demoData,
                    "createdByUid" to uid
                )
                val created = withContext(Dispatchers.IO) {
                    databases.createDocument(
                        databaseId = databaseId,
                        collectionId = AppwriteCollections.INSTITUTIONAL_UNITS,
                        documentId = docId,
                        data = payload,
                        permissions = listOf(
                            Permission.read(Role.users()),
                            Permission.update(Role.users()),
                            Permission.delete(Role.users())
                        )
                    )
                }
                logAuditAction("CREATE_UNIT", AppwriteCollections.INSTITUTIONAL_UNITS, created.id, "Created ${unitType.name}: $nameEn")
            } else {
                val updates = mapOf(
                    "unitType" to unitType.name,
                    "code" to code.trim().take(40),
                    "nameEn" to nameEn.trim().take(150),
                    "nameAm" to nameAm.trim().take(150),
                    "parentId" to parentId.trim().take(128),
                    "campus" to campus.trim().take(100),
                    "activeStatus" to activeStatus,
                    "demoData" to demoData
                )
                withContext(Dispatchers.IO) {
                    databases.updateDocument(
                        databaseId = databaseId,
                        collectionId = AppwriteCollections.INSTITUTIONAL_UNITS,
                        documentId = unitId,
                        data = updates
                    )
                }
                logAuditAction("UPDATE_UNIT", AppwriteCollections.INSTITUTIONAL_UNITS, unitId, "Updated ${unitType.name}: $nameEn")
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(AppwriteManager.formatError(e), e))
        }
    }

    suspend fun toggleUnitActive(unit: InstitutionalUnit): Result<Unit> {
        return try {
            requireUserId()
            val nextStatus = !unit.activeStatus
            withContext(Dispatchers.IO) {
                databases.updateDocument(
                    databaseId = databaseId,
                    collectionId = AppwriteCollections.INSTITUTIONAL_UNITS,
                    documentId = unit.id,
                    data = mapOf("activeStatus" to nextStatus)
                )
            }
            logAuditAction("TOGGLE_UNIT", AppwriteCollections.INSTITUTIONAL_UNITS, unit.id, "${unit.nameEn} active=$nextStatus")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(AppwriteManager.formatError(e), e))
        }
    }

    // --- FEEDBACK SUBMISSION & PRIVACY ISOLATION ---
    fun observeStudentHistory(userId: String): Flow<List<StudentFeedbackHistoryRef>> =
        observeCollection(
            collectionId = AppwriteCollections.FEEDBACK_HISTORY,
            queries = listOf(Query.equal("ownerUid", userId))
        ) { docs ->
            docs.map { it.toHistoryRef() }
                .sortedByDescending { it.createdAtEpochSeconds }
        }

    fun observeInstitutionalFeedback(userId: String, asBootstrappedAdmin: Boolean): Flow<List<FeedbackEntry>> {
        val queries = listOf(Query.equal("institutionalScope", "UOG"))
        return observeCollection(AppwriteCollections.FEEDBACK, queries) { docs ->
            docs.map { it.toFeedbackEntry() }
                .filter { entry ->
                    asBootstrappedAdmin ||
                        entry.authorizedViewerUids.isEmpty() ||
                        userId in entry.authorizedViewerUids
                }
                .sortedByDescending { it.createdAtEpochSeconds }
        }
    }

    private suspend fun fetchAuthorizedViewerUids(): List<String> {
        return try {
            val staffDocs = withContext(Dispatchers.IO) {
                databases.listDocuments(
                    databaseId = databaseId,
                    collectionId = AppwriteCollections.STAFF_DIRECTORY,
                    queries = listOf(Query.equal("activeStatus", true), Query.limit(50))
                ).documents
            }
            staffDocs.mapNotNull { it.str("userId").takeIf { uid -> uid.isNotBlank() } }.distinct()
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun submitFeedback(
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
        aiResult: SentimentAnalysisResult
    ): Result<String> {
        return try {
            val uid = requireUserId()
            require(subject.trim().length in 2..150) { "Subject must be 2 to 150 characters." }
            require(description.trim().length in 5..2000) { "Description must be 5 to 2000 characters." }
            require(rating in 1..5) { "Rating must be between 1 and 5." }

            val viewers = fetchAuthorizedViewerUids()
            val keywordsStr = aiResult.keywords.joinToString(", ").take(300)
            val feedbackId = ID.unique()

            // CRITICAL PRIVACY CONTROL:
            // When anonymousSubmission == true, authorId is "ANONYMOUS" and authorLabel is "Anonymous Student".
            // Zero student UID or PII is stored in the institutional feedback document.
            val institutionalPayload = mapOf(
                "authorId" to if (anonymousSubmission) "ANONYMOUS" else uid,
                "authorLabel" to if (anonymousSubmission) "Anonymous Student" else userProfile.fullName.ifBlank { "Student" },
                "anonymousSubmission" to anonymousSubmission,
                "collegeId" to collegeId.ifBlank { "CONFIG_GENERAL" }.take(128),
                "collegeName" to collegeName.ifBlank { "University of Gondar (General)" }.take(150),
                "departmentId" to departmentId.ifBlank { "CONFIG_DEPT" }.take(128),
                "departmentName" to departmentName.ifBlank { "General Academic Unit" }.take(150),
                "programName" to programName.take(120),
                "academicYear" to academicYear.take(40),
                "semester" to semester.take(40),
                "courseCode" to courseCode.take(40),
                "courseName" to courseName.take(150),
                "category" to category.take(100),
                "subject" to subject.trim().take(150),
                "description" to description.trim().take(2000),
                "language" to (if (language in listOf("en", "am", "mixed")) language else "en"),
                "rating" to rating,
                "status" to FeedbackStatus.SUBMITTED.name,
                "sentiment" to aiResult.sentiment.name,
                "sentimentConfidence" to aiResult.confidence.coerceIn(0.0, 1.0),
                "detectedLanguage" to aiResult.detectedLanguage.take(30),
                "keywords" to keywordsStr,
                "topic" to aiResult.topic.take(150),
                "aiSummary" to aiResult.summary.take(600),
                "urgencyLevel" to aiResult.urgency.name,
                "responseNote" to "",
                "authorizedViewerUids" to viewers,
                "institutionalScope" to "UOG",
                "demoData" to false
            )

            val privateHistoryPayload = mapOf(
                "feedbackId" to feedbackId,
                "ownerUid" to uid,
                "anonymousSubmission" to anonymousSubmission,
                "collegeName" to collegeName.ifBlank { "University of Gondar (General)" }.take(120),
                "departmentName" to departmentName.ifBlank { "General Academic Unit" }.take(120),
                "courseName" to courseName.take(120),
                "category" to category.take(100),
                "subject" to subject.trim().take(150),
                "description" to description.trim().take(2000),
                "language" to (if (language in listOf("en", "am", "mixed")) language else "en"),
                "rating" to rating,
                "status" to FeedbackStatus.SUBMITTED.name,
                "sentiment" to aiResult.sentiment.name,
                "sentimentConfidence" to aiResult.confidence.coerceIn(0.0, 1.0),
                "keywords" to keywordsStr,
                "topic" to aiResult.topic.take(150),
                "aiSummary" to aiResult.summary.take(600)
            )

            val feedbackPermissions = if (viewers.isNotEmpty()) {
                val staffPerms = viewers.flatMap { staffUid ->
                    listOf(Permission.read(Role.user(staffUid)), Permission.update(Role.user(staffUid)))
                }
                if (anonymousSubmission) {
                    staffPerms
                } else {
                    staffPerms + Permission.read(Role.user(uid)) + Permission.update(Role.user(uid))
                }
            } else {
                listOf(Permission.read(Role.users()), Permission.update(Role.users()))
            }

            withContext(Dispatchers.IO) {
                databases.createDocument(
                    databaseId = databaseId,
                    collectionId = AppwriteCollections.FEEDBACK,
                    documentId = feedbackId,
                    data = institutionalPayload,
                    permissions = feedbackPermissions
                )
                databases.createDocument(
                    databaseId = databaseId,
                    collectionId = AppwriteCollections.FEEDBACK_HISTORY,
                    documentId = feedbackId,
                    data = privateHistoryPayload,
                    permissions = listOf(
                        Permission.read(Role.user(uid)),
                        Permission.update(Role.user(uid)),
                        Permission.delete(Role.user(uid))
                    )
                )
            }

            Result.success(feedbackId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(AppwriteManager.formatError(e), e))
        }
    }

    suspend fun updateStudentPendingFeedback(
        historyItem: StudentFeedbackHistoryRef,
        subject: String,
        description: String,
        rating: Int,
        language: String,
        aiResult: SentimentAnalysisResult
    ): Result<Unit> {
        return try {
            requireUserId()
            require(historyItem.status == FeedbackStatus.SUBMITTED.name) {
                "Only feedback in SUBMITTED status can be edited."
            }
            require(!historyItem.anonymousSubmission) {
                "Anonymous feedback cannot be edited after submission to protect identity separation."
            }

            val keywordsStr = aiResult.keywords.joinToString(", ").take(300)
            val historyDocId = historyItem.id.ifBlank { historyItem.feedbackId }

            withContext(Dispatchers.IO) {
                databases.updateDocument(
                    databaseId = databaseId,
                    collectionId = AppwriteCollections.FEEDBACK_HISTORY,
                    documentId = historyDocId,
                    data = mapOf(
                        "subject" to subject.trim().take(150),
                        "description" to description.trim().take(2000),
                        "rating" to rating,
                        "language" to language,
                        "sentiment" to aiResult.sentiment.name,
                        "sentimentConfidence" to aiResult.confidence.coerceIn(0.0, 1.0),
                        "keywords" to keywordsStr,
                        "topic" to aiResult.topic.take(150),
                        "aiSummary" to aiResult.summary.take(600)
                    )
                )

                databases.updateDocument(
                    databaseId = databaseId,
                    collectionId = AppwriteCollections.FEEDBACK,
                    documentId = historyItem.feedbackId,
                    data = mapOf(
                        "subject" to subject.trim().take(150),
                        "description" to description.trim().take(2000),
                        "rating" to rating,
                        "language" to language,
                        "sentiment" to aiResult.sentiment.name,
                        "sentimentConfidence" to aiResult.confidence.coerceIn(0.0, 1.0),
                        "detectedLanguage" to aiResult.detectedLanguage.take(30),
                        "keywords" to keywordsStr,
                        "topic" to aiResult.topic.take(150),
                        "aiSummary" to aiResult.summary.take(600),
                        "urgencyLevel" to aiResult.urgency.name
                    )
                )
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(AppwriteManager.formatError(e), e))
        }
    }

    suspend fun updateFeedbackReviewStatus(
        feedback: FeedbackEntry,
        newStatus: FeedbackStatus,
        responseNote: String
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            withContext(Dispatchers.IO) {
                databases.updateDocument(
                    databaseId = databaseId,
                    collectionId = AppwriteCollections.FEEDBACK,
                    documentId = feedback.id,
                    data = mapOf(
                        "status" to newStatus.name,
                        "responseNote" to responseNote.trim().take(1000)
                    )
                )

                // Sync status to the student's private history item if non-anonymous
                if (!feedback.anonymousSubmission && feedback.authorId.isNotBlank() && feedback.authorId != "ANONYMOUS") {
                    runCatching {
                        databases.updateDocument(
                            databaseId = databaseId,
                            collectionId = AppwriteCollections.FEEDBACK_HISTORY,
                            documentId = feedback.id,
                            data = mapOf("status" to newStatus.name)
                        )
                    }
                    databases.createDocument(
                        databaseId = databaseId,
                        collectionId = AppwriteCollections.NOTIFICATIONS,
                        documentId = ID.unique(),
                        data = mapOf(
                            "titleEn" to "Feedback Status Updated",
                            "titleAm" to "የአስተያየት ሁኔታ ተዘምኗል",
                            "messageEn" to "\"${feedback.subject}\" is now ${newStatus.enLabel}. ${responseNote.take(200)}",
                            "messageAm" to "\"${feedback.subject}\" አሁን ${newStatus.amLabel} ሁኔታ ላይ ነው። ${responseNote.take(200)}",
                            "targetRole" to "STUDENT",
                            "targetUserId" to feedback.authorId,
                            "audienceScope" to "USER_DIRECT",
                            "createdByUid" to uid
                        ),
                        permissions = listOf(
                            Permission.read(Role.user(feedback.authorId)),
                            Permission.read(Role.user(uid))
                        )
                    )
                }
            }

            logAuditAction(
                action = "REVIEW_FEEDBACK",
                targetCollection = AppwriteCollections.FEEDBACK,
                targetId = feedback.id,
                details = "Changed feedback status to ${newStatus.name}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(AppwriteManager.formatError(e), e))
        }
    }

    // --- AI DECISION SUPPORT RECOMMENDATIONS ---
    fun observeRecommendations(userId: String, asBootstrappedAdmin: Boolean): Flow<List<DecisionRecommendation>> =
        observeCollection(
            collectionId = AppwriteCollections.RECOMMENDATIONS,
            queries = listOf(Query.equal("institutionalScope", "UOG"))
        ) { docs ->
            docs.map { it.toRecommendation() }
                .filter { rec ->
                    asBootstrappedAdmin ||
                        rec.authorizedViewerUids.isEmpty() ||
                        userId in rec.authorizedViewerUids
                }
                .sortedByDescending { it.createdAtEpochSeconds }
        }

    suspend fun saveGeneratedRecommendations(
        drafts: List<GeneratedRecommendationDraft>
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            val viewers = (fetchAuthorizedViewerUids() + uid).distinct().take(50)
            val perms = viewers.flatMap { viewerUid ->
                listOf(Permission.read(Role.user(viewerUid)), Permission.update(Role.user(viewerUid)))
            }
            withContext(Dispatchers.IO) {
                for (draft in drafts) {
                    val payload = mapOf(
                        "problemSummary" to draft.problemSummary.take(500),
                        "aiFindings" to draft.aiFindings.take(1500),
                        "recommendationText" to draft.recommendationText.take(1500),
                        "priority" to draft.priority.name,
                        "status" to RecommendationStatus.AI_SUGGESTED.name,
                        "sourceType" to "AI_GENERATED",
                        "departmentName" to draft.departmentName.take(150),
                        "category" to draft.category.take(100),
                        "evidenceCount" to draft.evidenceCount,
                        "createdByUid" to uid,
                        "authorizedViewerUids" to viewers,
                        "institutionalScope" to "UOG"
                    )
                    databases.createDocument(
                        databaseId = databaseId,
                        collectionId = AppwriteCollections.RECOMMENDATIONS,
                        documentId = ID.unique(),
                        data = payload,
                        permissions = perms
                    )
                }
            }
            logAuditAction(
                action = "GENERATE_AI_RECOMMENDATIONS",
                targetCollection = AppwriteCollections.RECOMMENDATIONS,
                targetId = "batch_${drafts.size}",
                details = "Saved ${drafts.size} AI-generated decision support recommendations"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(AppwriteManager.formatError(e), e))
        }
    }

    suspend fun updateRecommendationDecision(
        recommendation: DecisionRecommendation,
        newStatus: RecommendationStatus,
        newPriority: UrgencyLevel,
        managementNotes: String,
        approverName: String
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            val isManagementAction = newStatus in listOf(
                RecommendationStatus.APPROVED,
                RecommendationStatus.IN_PROGRESS,
                RecommendationStatus.IMPLEMENTED,
                RecommendationStatus.REJECTED
            )
            val updates = mapOf(
                "status" to newStatus.name,
                "priority" to newPriority.name,
                "managementNotes" to managementNotes.trim().take(1000),
                "approvedByUid" to uid,
                "approvedByName" to approverName.take(100),
                "sourceType" to if (isManagementAction) "MANAGEMENT_DECISION" else "AI_GENERATED"
            )
            withContext(Dispatchers.IO) {
                databases.updateDocument(
                    databaseId = databaseId,
                    collectionId = AppwriteCollections.RECOMMENDATIONS,
                    documentId = recommendation.id,
                    data = updates
                )
            }
            logAuditAction(
                action = "DECISION_SUPPORT_ACTION",
                targetCollection = AppwriteCollections.RECOMMENDATIONS,
                targetId = recommendation.id,
                details = "Set status=${newStatus.name}, priority=${newPriority.name}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(AppwriteManager.formatError(e), e))
        }
    }

    // --- NOTIFICATIONS ---
    fun observePublicNotifications(): Flow<List<AppNotification>> =
        observeCollection(
            collectionId = AppwriteCollections.NOTIFICATIONS,
            queries = listOf(Query.equal("audienceScope", "PUBLIC_ANNOUNCEMENT"))
        ) { docs ->
            docs.map { it.toNotification() }.sortedByDescending { it.createdAtEpochSeconds }
        }

    fun observeDirectNotifications(userId: String): Flow<List<AppNotification>> =
        observeCollection(
            collectionId = AppwriteCollections.NOTIFICATIONS,
            queries = listOf(Query.equal("targetUserId", userId))
        ) { docs ->
            docs.map { it.toNotification() }.sortedByDescending { it.createdAtEpochSeconds }
        }

    suspend fun publishAnnouncement(
        titleEn: String,
        titleAm: String,
        messageEn: String,
        messageAm: String,
        targetRole: String
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            require(titleEn.trim().length >= 2 && messageEn.trim().length >= 2) {
                "Announcement title and message are required."
            }
            val created = withContext(Dispatchers.IO) {
                databases.createDocument(
                    databaseId = databaseId,
                    collectionId = AppwriteCollections.NOTIFICATIONS,
                    documentId = ID.unique(),
                    data = mapOf(
                        "titleEn" to titleEn.trim().take(150),
                        "titleAm" to titleAm.ifBlank { titleEn }.trim().take(150),
                        "messageEn" to messageEn.trim().take(1000),
                        "messageAm" to messageAm.ifBlank { messageEn }.trim().take(1000),
                        "targetRole" to targetRole,
                        "targetUserId" to "",
                        "audienceScope" to "PUBLIC_ANNOUNCEMENT",
                        "createdByUid" to uid
                    ),
                    permissions = listOf(
                        Permission.read(Role.users()),
                        Permission.update(Role.user(uid))
                    )
                )
            }
            logAuditAction("PUBLISH_ANNOUNCEMENT", AppwriteCollections.NOTIFICATIONS, created.id, "Target=$targetRole: $titleEn")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(AppwriteManager.formatError(e), e))
        }
    }

    // --- AUDIT LOGS & SYSTEM CONFIG ---
    fun observeAuditLogs(userId: String, asBootstrappedAdmin: Boolean): Flow<List<AuditLog>> {
        val queries = if (asBootstrappedAdmin) {
            listOf(Query.equal("institutionalScope", "UOG"))
        } else {
            listOf(Query.equal("actorUid", userId))
        }
        return observeCollection(AppwriteCollections.AUDIT_LOGS, queries) { docs ->
            docs.map { it.toAuditLog() }.sortedByDescending { it.createdAtEpochSeconds }
        }
    }

    private suspend fun logAuditAction(
        action: String,
        targetCollection: String,
        targetId: String,
        details: String
    ) {
        try {
            val user = currentUser ?: return
            withContext(Dispatchers.IO) {
                databases.createDocument(
                    databaseId = databaseId,
                    collectionId = AppwriteCollections.AUDIT_LOGS,
                    documentId = ID.unique(),
                    data = mapOf(
                        "actorUid" to user.id,
                        "actorEmail" to user.email.take(120),
                        "action" to action.take(100),
                        "targetCollection" to targetCollection.take(80),
                        "targetId" to targetId.take(128),
                        "details" to details.take(500),
                        "institutionalScope" to "UOG"
                    ),
                    permissions = listOf(Permission.read(Role.users()))
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Audit log write failed: ${e.message}")
        }
    }

    fun observeSystemConfig(): Flow<SystemConfig> =
        observeDocumentOrNull(AppwriteCollections.SYSTEM_CONFIG, "ai_settings", SystemConfig()) {
            it.toSystemConfig()
        }

    suspend fun saveSystemConfig(config: SystemConfig): Result<Unit> {
        return try {
            val uid = requireUserId()
            val existing = getDocumentOrNull(AppwriteCollections.SYSTEM_CONFIG, "ai_settings")
            val payload = mapOf(
                "primaryModel" to config.primaryModel,
                "fallbackModel" to config.fallbackModel,
                "bilingualDetectionEnabled" to config.bilingualDetectionEnabled,
                "allowAnonymousFeedback" to config.allowAnonymousFeedback,
                "allowStudentEditPending" to config.allowStudentEditPending,
                "minConfidenceThreshold" to config.minConfidenceThreshold.coerceIn(0.0, 1.0),
                "configScope" to "UOG",
                "updatedByUid" to uid
            )
            withContext(Dispatchers.IO) {
                if (existing != null) {
                    databases.updateDocument(
                        databaseId = databaseId,
                        collectionId = AppwriteCollections.SYSTEM_CONFIG,
                        documentId = "ai_settings",
                        data = payload
                    )
                } else {
                    databases.createDocument(
                        databaseId = databaseId,
                        collectionId = AppwriteCollections.SYSTEM_CONFIG,
                        documentId = "ai_settings",
                        data = payload,
                        permissions = listOf(
                            Permission.read(Role.users()),
                            Permission.update(Role.users())
                        )
                    )
                }
            }
            logAuditAction("UPDATE_SYSTEM_CONFIG", AppwriteCollections.SYSTEM_CONFIG, "ai_settings", "Updated AI & system policy")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(AppwriteManager.formatError(e), e))
        }
    }

    // --- EXPLICITLY LABELED SAMPLE DEMONSTRATION DATASET (CONFIGURABLE) ---
    suspend fun seedSampleDemoDataset(): Result<Unit> {
        return try {
            val uid = requireUserId()
            val sampleUnits = listOf(
                Triple("COL_INFORMATICS", UnitType.COLLEGE, "Informatics (Sample)" to "ኢንፎርማቲክስ ኮሌጅ (ናሙና)"),
                Triple("COL_CNS", UnitType.COLLEGE, "Natural & Computational Sciences (Sample)" to "የተፈጥሮ ሳይንስ ኮሌጅ (ናሙና)"),
                Triple("DEPT_CS", UnitType.DEPARTMENT, "Computer Science (Sample)" to "ኮምፒውተር ሳይንስ (ናሙና)"),
                Triple("DEPT_IS", UnitType.DEPARTMENT, "Information Systems (Sample)" to "ኢንፎርሜሽን ሲስተምስ (ናሙና)"),
                Triple("PROG_BSC_CS", UnitType.PROGRAM, "B.Sc. in Computer Science (Sample)" to "ቢ.ኤስ.ሲ ኮምፒውተር ሳይንስ (ናሙና)"),
                Triple("CRS_CS401", UnitType.COURSE, "CS401 - Natural Language Processing (Sample)" to "CS401 - የተፈጥሮ ቋንቋ ማቀነባበሪያ (ናሙና)"),
                Triple("CRS_CS302", UnitType.COURSE, "CS302 - Software Engineering (Sample)" to "CS302 - ሶፍትዌር ምህንድስና (ናሙና)"),
                Triple("AY_2018EC", UnitType.ACADEMIC_YEAR, "2025/2026 (2018 E.C.)" to "2018 ዓ.ም (2025/2026)"),
                Triple("SEM_I", UnitType.SEMESTER, "Semester I" to "መጀመሪያ ሴሚስተር"),
                Triple("SEM_II", UnitType.SEMESTER, "Semester II" to "ሁለተኛ ሴሚስተር"),
                Triple("SVC_LIB", UnitType.STUDENT_SERVICE, "Main Library & Digital Access (Sample)" to "ዋና ቤተ መጻሕፍት አገልግሎት (ናሙና)"),
                Triple("ADM_REG", UnitType.ADMIN_SERVICE, "University Registrar Office (Sample)" to "የሬጅስትራር ጽ/ቤት (ናሙና)")
            )

            for ((id, type, names) in sampleUnits) {
                val docId = "demo_$id"
                if (getDocumentOrNull(AppwriteCollections.INSTITUTIONAL_UNITS, docId) == null) {
                    withContext(Dispatchers.IO) {
                        databases.createDocument(
                            databaseId = databaseId,
                            collectionId = AppwriteCollections.INSTITUTIONAL_UNITS,
                            documentId = docId,
                            data = mapOf(
                                "unitType" to type.name,
                                "code" to id,
                                "nameEn" to names.first,
                                "nameAm" to names.second,
                                "parentId" to if (type == UnitType.DEPARTMENT) "demo_COL_INFORMATICS" else "",
                                "campus" to "Configurable Campus (Demo)",
                                "activeStatus" to true,
                                "demoData" to true,
                                "createdByUid" to uid
                            ),
                            permissions = listOf(
                                Permission.read(Role.users()),
                                Permission.update(Role.users())
                            )
                        )
                    }
                }
            }

            val viewers = (fetchAuthorizedViewerUids() + uid).distinct().take(50)
            val perms = viewers.flatMap { viewerUid ->
                listOf(Permission.read(Role.user(viewerUid)), Permission.update(Role.user(viewerUid)))
            }
            val demoFeedback = listOf(
                mapOf(
                    "id" to "demo_fb_1",
                    "subject" to "Library Wi-Fi drops in evening study hours (Demo)",
                    "description" to "The digital library internet speed drops severely after 6 PM when students prepare thesis work.",
                    "category" to FeedbackCategory.INTERNET_ICT.enLabel,
                    "language" to "en",
                    "rating" to 2,
                    "sentiment" to SentimentLabel.NEGATIVE.name,
                    "confidence" to 0.92,
                    "keywords" to "library, wi-fi, internet, slow, evening",
                    "topic" to "Library Internet Connectivity",
                    "urgency" to UrgencyLevel.HIGH.name,
                    "summary" to "Student reports recurring evening Wi-Fi instability in the main library."
                ),
                mapOf(
                    "id" to "demo_fb_2",
                    "subject" to "በቤተ መጻሕፍት የመጻሕፍት አገልግሎት ጥሩ ነው (ናሙና)",
                    "description" to "የቤተ መጻሕፍት ሰራተኞች ትብብር እና የንባብ ክፍል ጸጥታ በጣም አስደሳች ነው።",
                    "category" to FeedbackCategory.LIBRARY_SERVICES.enLabel,
                    "language" to "am",
                    "rating" to 5,
                    "sentiment" to SentimentLabel.POSITIVE.name,
                    "confidence" to 0.95,
                    "keywords" to "ቤተ መጻሕፍት, ትብብር, ጸጥታ",
                    "topic" to "Library Staff & Study Space",
                    "urgency" to UrgencyLevel.LOW.name,
                    "summary" to "Amharic praise for helpful library staff and quiet reading environment."
                ),
                mapOf(
                    "id" to "demo_fb_3",
                    "subject" to "የላቦራቶሪ ኮምፒውተሮች ማዘመን ያስፈልጋቸዋል (ናሙና)",
                    "description" to "በኮምፒውተር ላብ ውስጥ አንዳንድ ኮምፒውተሮች አይሰሩም እና የኔትወርክ ገመዶች ተበላሽተዋል።",
                    "category" to FeedbackCategory.LABORATORY_FACILITIES.enLabel,
                    "language" to "am",
                    "rating" to 2,
                    "sentiment" to SentimentLabel.NEGATIVE.name,
                    "confidence" to 0.89,
                    "keywords" to "ላቦራቶሪ, ኮምፒውተር, ኔትወርክ",
                    "topic" to "Laboratory Equipment Maintenance",
                    "urgency" to UrgencyLevel.HIGH.name,
                    "summary" to "Amharic report noting non-functional lab computers and damaged network cables."
                ),
                mapOf(
                    "id" to "demo_fb_4",
                    "subject" to "Course lecture slides uploaded consistently (Demo)",
                    "description" to "Course materials are shared on schedule, though more practical lab exercises would improve understanding.",
                    "category" to FeedbackCategory.TEACHING_LEARNING.enLabel,
                    "language" to "en",
                    "rating" to 4,
                    "sentiment" to SentimentLabel.NEUTRAL.name,
                    "confidence" to 0.81,
                    "keywords" to "slides, schedule, practical, exercises",
                    "topic" to "Teaching & Practical Labs",
                    "urgency" to UrgencyLevel.MEDIUM.name,
                    "summary" to "Balanced feedback appreciating timely lecture notes while requesting more lab practice."
                )
            )

            for (item in demoFeedback) {
                val docId = item["id"] as String
                if (getDocumentOrNull(AppwriteCollections.FEEDBACK, docId) == null) {
                    withContext(Dispatchers.IO) {
                        databases.createDocument(
                            databaseId = databaseId,
                            collectionId = AppwriteCollections.FEEDBACK,
                            documentId = docId,
                            data = mapOf(
                                "authorId" to "ANONYMOUS",
                                "authorLabel" to "Anonymous Student",
                                "anonymousSubmission" to true,
                                "collegeId" to "demo_COL_INFORMATICS",
                                "collegeName" to "Informatics (Sample)",
                                "departmentId" to "demo_DEPT_CS",
                                "departmentName" to "Computer Science (Sample)",
                                "programName" to "B.Sc. in Computer Science (Sample)",
                                "academicYear" to "2025/2026 (2018 E.C.)",
                                "semester" to "Semester I",
                                "courseCode" to "CS401",
                                "courseName" to "CS401 - Natural Language Processing (Sample)",
                                "category" to item["category"]!!,
                                "subject" to item["subject"]!!,
                                "description" to item["description"]!!,
                                "language" to item["language"]!!,
                                "rating" to item["rating"]!!,
                                "status" to FeedbackStatus.SUBMITTED.name,
                                "sentiment" to item["sentiment"]!!,
                                "sentimentConfidence" to item["confidence"]!!,
                                "detectedLanguage" to item["language"]!!,
                                "keywords" to item["keywords"]!!,
                                "topic" to item["topic"]!!,
                                "aiSummary" to item["summary"]!!,
                                "urgencyLevel" to item["urgency"]!!,
                                "responseNote" to "",
                                "authorizedViewerUids" to viewers,
                                "institutionalScope" to "UOG",
                                "demoData" to true
                            ),
                            permissions = perms
                        )
                    }
                }
            }

            logAuditAction(
                action = "SEED_DEMO_DATASET",
                targetCollection = AppwriteCollections.INSTITUTIONAL_UNITS,
                targetId = "demo_bundle",
                details = "Loaded clearly labeled sample demonstration structures and bilingual feedback"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(AppwriteManager.formatError(e), e))
        }
    }
}
