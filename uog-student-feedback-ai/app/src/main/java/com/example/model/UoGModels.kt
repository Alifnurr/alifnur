package com.example.model

import androidx.annotation.Keep
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object TimestampUtils {
    private val formats = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd HH:mm:ss"
    )

    fun parseIsoDate(raw: String?): Date? {
        if (raw.isNullOrBlank()) return null
        val normalized = raw.trim()
        for (pattern in formats) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = sdf.parse(normalized)
                if (parsed != null) return parsed
            } catch (_: Exception) {
                // Try next format
            }
        }
        return null
    }

    fun toEpochSeconds(raw: String?): Long =
        (parseIsoDate(raw)?.time ?: 0L) / 1000L
}

enum class UserRole(val enLabel: String, val amLabel: String) {
    STUDENT("Student", "ተማሪ"),
    LECTURER("Lecturer", "መምህር"),
    DEPARTMENT_HEAD("Department Head", "የትምህርት ክፍል ኃላፊ"),
    COLLEGE_ADMIN("College Administrator", "የኮሌጅ/ፋኩልቲ አስተዳዳሪ"),
    SYSTEM_ADMIN("System Administrator", "የስርዓት አስተዳዳሪ");

    fun label(isAmharic: Boolean): String = if (isAmharic) amLabel else enLabel

    companion object {
        fun safeValueOf(raw: String?): UserRole =
            entries.firstOrNull { it.name == raw } ?: STUDENT
    }
}

enum class UnitType(val enLabel: String, val amLabel: String) {
    COLLEGE("College", "ኮሌጅ"),
    FACULTY("Faculty", "ፋኩልቲ"),
    SCHOOL("School", "ትምህርት ቤት"),
    DEPARTMENT("Department", "ትምህርት ክፍል"),
    PROGRAM("Academic Program", "የትምህርት ፕሮግራም"),
    COURSE("Course", "ኮርስ"),
    ACADEMIC_YEAR("Academic Year", "የትምህርት ዘመን"),
    SEMESTER("Semester", "ሴሚስተር"),
    STUDENT_SERVICE("Student Service", "የተማሪዎች አገልግሎት"),
    ADMIN_SERVICE("Administrative Service", "አስተዳደራዊ አገልግሎት");

    fun label(isAmharic: Boolean): String = if (isAmharic) amLabel else enLabel

    companion object {
        fun safeValueOf(raw: String?): UnitType =
            entries.firstOrNull { it.name == raw } ?: DEPARTMENT
    }
}

enum class FeedbackCategory(val enLabel: String, val amLabel: String) {
    TEACHING_LEARNING("Teaching and Learning", "መማር እና ማስተማር"),
    LECTURER_PERFORMANCE("Lecturer Performance", "የመምህር አፈጻጸም"),
    COURSE_CONTENT("Course Content", "የኮርስ ይዘት"),
    ASSESSMENT_EXAM("Assessment and Examination", "ግምገማ እና ፈተና"),
    LIBRARY_SERVICES("Library Services", "የቤተ መጻሕፍት አገልግሎት"),
    INTERNET_ICT("Internet and ICT Services", "ኢንተርኔት እና ICT አገልግሎት"),
    CLASSROOM_FACILITIES("Classroom Facilities", "የመማሪያ ክፍል ሁኔታ"),
    LABORATORY_FACILITIES("Laboratory Facilities", "የላቦራቶሪ መሳሪያዎች"),
    STUDENT_ACCOMMODATION("Student Accommodation", "የተማሪዎች መኖሪያ"),
    CAFETERIA_SERVICES("Cafeteria Services", "የካፊቴሪያ አገልግሎት"),
    ACADEMIC_ADVISING("Academic Advising", "የአካዳሚክ ምክር አገልግሎት"),
    REGISTRAR_SERVICES("Registrar Services", "የሬጅስትራር አገልግሎት"),
    STUDENT_AFFAIRS("Student Affairs", "የተማሪዎች ጉዳይ"),
    CAMPUS_FACILITIES("Campus Facilities", "የግቢ መሰረተ ልማት"),
    OTHER_SERVICES("Other University Services", "ሌሎች የዩኒቨርሲቲ አገልግሎቶች");

    fun label(isAmharic: Boolean): String = if (isAmharic) amLabel else enLabel
}

enum class SentimentLabel(val enLabel: String, val amLabel: String) {
    POSITIVE("Positive", "አዎንታዊ"),
    NEGATIVE("Negative", "አሉታዊ"),
    NEUTRAL("Neutral", "ገለልተኛ");

    fun label(isAmharic: Boolean): String = if (isAmharic) amLabel else enLabel

    companion object {
        fun safeValueOf(raw: String?): SentimentLabel =
            entries.firstOrNull { it.name == raw } ?: NEUTRAL
    }
}

enum class FeedbackStatus(val enLabel: String, val amLabel: String) {
    SUBMITTED("Submitted", "ገብቷል"),
    UNDER_REVIEW("Under Review", "በግምገማ ላይ"),
    IN_PROGRESS("In Progress", "በሂደት ላይ"),
    RESOLVED("Resolved", "ተፈቷል");

    fun label(isAmharic: Boolean): String = if (isAmharic) amLabel else enLabel

    companion object {
        fun safeValueOf(raw: String?): FeedbackStatus =
            entries.firstOrNull { it.name == raw } ?: SUBMITTED
    }
}

enum class UrgencyLevel(val enLabel: String, val amLabel: String) {
    LOW("Low", "ዝቅተኛ"),
    MEDIUM("Medium", "መካከለኛ"),
    HIGH("High", "ከፍተኛ"),
    CRITICAL("Critical", "አስቸኳይ");

    fun label(isAmharic: Boolean): String = if (isAmharic) amLabel else enLabel

    companion object {
        fun safeValueOf(raw: String?): UrgencyLevel =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class RecommendationStatus(val enLabel: String, val amLabel: String) {
    AI_SUGGESTED("AI Suggested", "በAI የተጠቆመ"),
    UNDER_REVIEW("Under Review", "በግምገማ ላይ"),
    APPROVED("Approved", "ጸድቋል"),
    IN_PROGRESS("In Progress", "በትግበራ ላይ"),
    IMPLEMENTED("Implemented", "ተተግብሯል"),
    REJECTED("Rejected", "ውድቅ ተደርጓል");

    fun label(isAmharic: Boolean): String = if (isAmharic) amLabel else enLabel

    companion object {
        fun safeValueOf(raw: String?): RecommendationStatus =
            entries.firstOrNull { it.name == raw } ?: AI_SUGGESTED
    }
}

@Keep
data class UserProfile(
    val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val role: String = UserRole.STUDENT.name,
    val studentIdNumber: String = "",
    val collegeId: String = "",
    val collegeName: String = "",
    val departmentId: String = "",
    val departmentName: String = "",
    val programId: String = "",
    val academicYear: String = "",
    val semester: String = "",
    val preferredLanguage: String = "en",
    val activeStatus: Boolean = true,
    val createdAt: String = "",
    val updatedAt: String = ""
) {
    val parsedRole: UserRole get() = UserRole.safeValueOf(role)
}

@Keep
data class InstitutionalUnit(
    val id: String = "",
    val unitType: String = UnitType.DEPARTMENT.name,
    val code: String = "",
    val nameEn: String = "",
    val nameAm: String = "",
    val parentId: String = "",
    val campus: String = "",
    val activeStatus: Boolean = true,
    val demoData: Boolean = false,
    val createdByUid: String = "",
    val createdAt: String = "",
    val updatedAt: String = ""
) {
    val parsedType: UnitType get() = UnitType.safeValueOf(unitType)
    fun displayName(isAmharic: Boolean): String = if (isAmharic && nameAm.isNotBlank()) nameAm else nameEn
}

@Keep
data class FeedbackEntry(
    val id: String = "",
    val authorId: String = "",
    val authorLabel: String = "",
    val anonymousSubmission: Boolean = false,
    val collegeId: String = "",
    val collegeName: String = "",
    val departmentId: String = "",
    val departmentName: String = "",
    val programName: String = "",
    val academicYear: String = "",
    val semester: String = "",
    val courseCode: String = "",
    val courseName: String = "",
    val category: String = FeedbackCategory.TEACHING_LEARNING.enLabel,
    val subject: String = "",
    val description: String = "",
    val language: String = "en",
    val rating: Int = 3,
    val status: String = FeedbackStatus.SUBMITTED.name,
    val sentiment: String = SentimentLabel.NEUTRAL.name,
    val sentimentConfidence: Double = 0.0,
    val detectedLanguage: String = "en",
    val keywords: String = "",
    val topic: String = "",
    val aiSummary: String = "",
    val urgencyLevel: String = UrgencyLevel.MEDIUM.name,
    val responseNote: String = "",
    val authorizedViewerUids: List<String> = emptyList(),
    val institutionalScope: String = "UOG",
    val demoData: Boolean = false,
    val createdAt: String = "",
    val updatedAt: String = ""
) {
    val parsedSentiment: SentimentLabel get() = SentimentLabel.safeValueOf(sentiment)
    val parsedStatus: FeedbackStatus get() = FeedbackStatus.safeValueOf(status)
    val parsedUrgency: UrgencyLevel get() = UrgencyLevel.safeValueOf(urgencyLevel)
    val createdAtEpochSeconds: Long get() = TimestampUtils.toEpochSeconds(createdAt)
    val createdAtDate: Date? get() = TimestampUtils.parseIsoDate(createdAt)
}

@Keep
data class StudentFeedbackHistoryRef(
    val id: String = "",
    val feedbackId: String = "",
    val ownerUid: String = "",
    val anonymousSubmission: Boolean = false,
    val collegeName: String = "",
    val departmentName: String = "",
    val courseName: String = "",
    val category: String = "",
    val subject: String = "",
    val description: String = "",
    val language: String = "en",
    val rating: Int = 3,
    val status: String = FeedbackStatus.SUBMITTED.name,
    val sentiment: String = SentimentLabel.NEUTRAL.name,
    val sentimentConfidence: Double = 0.0,
    val keywords: String = "",
    val topic: String = "",
    val aiSummary: String = "",
    val createdAt: String = "",
    val updatedAt: String = ""
) {
    val parsedSentiment: SentimentLabel get() = SentimentLabel.safeValueOf(sentiment)
    val parsedStatus: FeedbackStatus get() = FeedbackStatus.safeValueOf(status)
    val createdAtEpochSeconds: Long get() = TimestampUtils.toEpochSeconds(createdAt)
}

@Keep
data class DecisionRecommendation(
    val id: String = "",
    val problemSummary: String = "",
    val aiFindings: String = "",
    val recommendationText: String = "",
    val priority: String = UrgencyLevel.HIGH.name,
    val status: String = RecommendationStatus.AI_SUGGESTED.name,
    val sourceType: String = "AI_GENERATED",
    val collegeId: String = "",
    val collegeName: String = "",
    val departmentId: String = "",
    val departmentName: String = "",
    val category: String = "",
    val evidenceCount: Int = 0,
    val managementNotes: String = "",
    val createdByUid: String = "",
    val approvedByUid: String = "",
    val approvedByName: String = "",
    val authorizedViewerUids: List<String> = emptyList(),
    val institutionalScope: String = "UOG",
    val createdAt: String = "",
    val updatedAt: String = ""
) {
    val parsedPriority: UrgencyLevel get() = UrgencyLevel.safeValueOf(priority)
    val parsedStatus: RecommendationStatus get() = RecommendationStatus.safeValueOf(status)
    val createdAtEpochSeconds: Long get() = TimestampUtils.toEpochSeconds(createdAt)
}

@Keep
data class AppNotification(
    val id: String = "",
    val titleEn: String = "",
    val titleAm: String = "",
    val messageEn: String = "",
    val messageAm: String = "",
    val targetRole: String = "ALL",
    val targetUserId: String = "",
    val audienceScope: String = "PUBLIC_ANNOUNCEMENT",
    val createdByUid: String = "",
    val createdAt: String = "",
    val updatedAt: String = ""
) {
    fun title(isAmharic: Boolean): String = if (isAmharic && titleAm.isNotBlank()) titleAm else titleEn
    fun message(isAmharic: Boolean): String = if (isAmharic && messageAm.isNotBlank()) messageAm else messageEn
    val createdAtEpochSeconds: Long get() = TimestampUtils.toEpochSeconds(createdAt)
}

@Keep
data class AuditLog(
    val id: String = "",
    val actorUid: String = "",
    val actorEmail: String = "",
    val action: String = "",
    val targetCollection: String = "",
    val targetId: String = "",
    val details: String = "",
    val institutionalScope: String = "UOG",
    val createdAt: String = ""
) {
    val createdAtEpochSeconds: Long get() = TimestampUtils.toEpochSeconds(createdAt)
    val createdAtDate: Date? get() = TimestampUtils.parseIsoDate(createdAt)
}

@Keep
data class SystemConfig(
    val id: String = "",
    val primaryModel: String = "gemini-2.5-flash",
    val fallbackModel: String = "gemini-2.5-flash-lite",
    val bilingualDetectionEnabled: Boolean = true,
    val allowAnonymousFeedback: Boolean = true,
    val allowStudentEditPending: Boolean = true,
    val minConfidenceThreshold: Double = 0.65,
    val configScope: String = "UOG",
    val updatedByUid: String = "",
    val createdAt: String = "",
    val updatedAt: String = ""
)

@Keep
data class StaffDirectoryEntry(
    val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val role: String = UserRole.LECTURER.name,
    val collegeId: String = "",
    val departmentId: String = "",
    val activeStatus: Boolean = true,
    val createdAt: String = "",
    val updatedAt: String = ""
)

data class SentimentAnalysisResult(
    val sentiment: SentimentLabel,
    val confidence: Double,
    val detectedLanguage: String,
    val keywords: List<String>,
    val topic: String,
    val summary: String,
    val urgency: UrgencyLevel,
    val modelUsed: String
)

data class GeneratedRecommendationDraft(
    val problemSummary: String,
    val aiFindings: String,
    val recommendationText: String,
    val priority: UrgencyLevel,
    val category: String,
    val departmentName: String,
    val evidenceCount: Int
)
