package com.example

import com.example.ai.BilingualNlpUtils
import com.example.model.FeedbackEntry
import com.example.model.SentimentLabel
import com.example.model.UserRole
import com.example.viewmodel.UoGViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UoGNlpAndAnalyticsTest {

    @Test
    fun `detectLanguage distinguishes English, Amharic, and mixed text`() {
        assertEquals("en", BilingualNlpUtils.detectLanguage("The internet connection in the library is very slow."))
        assertEquals("am", BilingualNlpUtils.detectLanguage("የቤተ መጻሕፍት ኢንተርኔት አገልግሎት በጣም ዘገምተኛ ነው።"))
        assertEquals(
            "mixed",
            BilingualNlpUtils.detectLanguage("የላቦራቶሪ Wi-Fi connection in Building 3 is very unstable today")
        )
    }

    @Test
    fun `normalizeAmharic collapses homophone variants and Ethiopic punctuation`() {
        val raw = "ሐገር ሠላም ዓለም ፀሐይ።"
        val normalized = BilingualNlpUtils.normalizeAmharic(raw)
        assertEquals("ሀገር ሰላም ኣለም ጸሀይ", normalized)
    }

    @Test
    fun `extractCandidateKeywords filters bilingual stopwords and ranks frequency`() {
        val text = "Library Wi-Fi is very slow and library internet drops in the evening."
        val keywords = BilingualNlpUtils.extractCandidateKeywords(text, maxKeywords = 4)
        assertTrue(keywords.contains("library"))
        assertFalse(keywords.contains("the"))
        assertFalse(keywords.contains("very"))
    }

    @Test
    fun `UserRole safeValueOf defaults safely to STUDENT on unknown input`() {
        assertEquals(UserRole.SYSTEM_ADMIN, UserRole.safeValueOf("SYSTEM_ADMIN"))
        assertEquals(UserRole.STUDENT, UserRole.safeValueOf("UNKNOWN_ROLE"))
        assertEquals(UserRole.STUDENT, UserRole.safeValueOf(null))
    }

    @Test
    fun `computeAnalytics summarizes counts, ratings, languages, and recurring negative topics`() {
        val entries = listOf(
            FeedbackEntry(
                departmentName = "Computer Science",
                category = "Internet and ICT Services",
                language = "en",
                rating = 2,
                sentiment = SentimentLabel.NEGATIVE.name,
                topic = "Wi-Fi Speed",
                anonymousSubmission = true
            ),
            FeedbackEntry(
                departmentName = "Computer Science",
                category = "Internet and ICT Services",
                language = "am",
                rating = 1,
                sentiment = SentimentLabel.NEGATIVE.name,
                topic = "Wi-Fi Speed",
                anonymousSubmission = true
            ),
            FeedbackEntry(
                departmentName = "Information Systems",
                category = "Library Services",
                language = "am",
                rating = 5,
                sentiment = SentimentLabel.POSITIVE.name,
                topic = "Reading Room",
                anonymousSubmission = false
            )
        )

        val summary = UoGViewModel.computeAnalytics(entries)
        assertEquals(3, summary.totalCount)
        assertEquals(1, summary.positiveCount)
        assertEquals(2, summary.negativeCount)
        assertEquals(0, summary.neutralCount)
        assertEquals(1, summary.englishCount)
        assertEquals(2, summary.amharicCount)
        assertEquals(2, summary.anonymousCount)
        assertEquals(8.0 / 3.0, summary.averageRating, 0.001)
        assertEquals(2, summary.byDepartment["Computer Science"])
        assertEquals("Wi-Fi Speed" to 2, summary.topIssues.first())
    }
}
