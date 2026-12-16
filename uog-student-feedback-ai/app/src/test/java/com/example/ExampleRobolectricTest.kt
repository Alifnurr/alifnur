package com.example

import android.content.Context
import android.content.res.Configuration
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.ai.DepartmentTrend
import com.example.ai.FeedbackMlEngine
import com.example.core.AppwriteManager
import com.example.core.createLocalizedContext
import com.example.core.findActivity
import com.example.model.DecisionRecommendation
import com.example.model.FeedbackEntry
import com.example.model.SentimentLabel
import com.example.model.TimestampUtils
import com.example.reports.ReportFilterCriteria
import com.example.reports.ReportGenerator
import com.example.ui.components.SentimentBadge
import com.example.ui.screens.WelcomeAndLanguageScreen
import com.example.ui.theme.UoGFeedbackTheme
import com.example.viewmodel.UoGViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `read English and Amharic app strings from resources`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val enName = context.getString(R.string.app_name)
        assertEquals("UoG Student Feedback AI", enName)

        val amConfig = Configuration(context.resources.configuration).apply {
            setLocale(Locale.forLanguageTag("am"))
        }
        val amContext = context.createConfigurationContext(amConfig)
        val amRoleStudent = amContext.getString(R.string.role_student)
        assertEquals("ተማሪ", amRoleStudent)
    }

    @Test
    fun `export Excel CSV with UTF-8 BOM and PDF report successfully`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val entries = listOf(
            FeedbackEntry(
                id = "fb1",
                collegeName = "Informatics (Sample)",
                departmentName = "Computer Science (Sample)",
                courseName = "CS401",
                category = "Library Services",
                subject = "የቤተ መጻሕፍት አገልግሎት",
                description = "Helpful staff and quiet space",
                language = "am",
                rating = 5,
                sentiment = SentimentLabel.POSITIVE.name,
                sentimentConfidence = 0.94,
                topic = "Library Support",
                keywords = "library, ቤተ መጻሕፍት"
            )
        )
        val recs = listOf(
            DecisionRecommendation(
                id = "rec1",
                problemSummary = "Evening Wi-Fi bandwidth drops",
                recommendationText = "Upgrade access points in main reading hall",
                priority = "HIGH",
                status = "AI_SUGGESTED",
                sourceType = "AI_GENERATED",
                departmentName = "Computer Science (Sample)",
                category = "Internet and ICT Services",
                evidenceCount = 3
            )
        )
        val summary = UoGViewModel.computeAnalytics(entries)
        val criteria = ReportFilterCriteria(collegeName = "Informatics (Sample)")

        val csvResult = ReportGenerator.exportExcelCsvReport(context, criteria, summary, entries, recs)
        assertTrue(csvResult.isSuccess)
        val csvFile = csvResult.getOrThrow()
        assertTrue(csvFile.exists())
        val content = csvFile.readText(Charsets.UTF_8)
        assertTrue(content.startsWith("\uFEFF"))
        assertTrue(content.contains("University of Gondar"))
        assertTrue(content.contains("የቤተ መጻሕፍት አገልግሎት"))
        assertTrue(content.contains("AI RECOMMENDATIONS"))
        assertTrue(content.contains("Evening Wi-Fi bandwidth drops"))

        val pdfResult = ReportGenerator.exportPdfReport(context, criteria, summary, entries, recs)
        if (pdfResult.isSuccess) {
            val pdfFile = pdfResult.getOrThrow()
            assertTrue(pdfFile.exists() && pdfFile.name.endsWith(".pdf"))
        } else {
            // Robolectric JVM lacks native libandroid PdfDocument backing (nativeCreateDocument returns 0)
            assertTrue(pdfResult.exceptionOrNull() is IllegalStateException)
        }
    }

    @Test
    fun `welcome screen supports language selection and continue action`() {
        var selectedLang = "en"
        var continued = false

        composeTestRule.setContent {
            UoGFeedbackTheme {
                WelcomeAndLanguageScreen(
                    isAmharic = selectedLang == "am",
                    onSelectLanguage = { selectedLang = it },
                    onContinueToLogin = { continued = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("lang_am_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals("am", selectedLang)

        composeTestRule.onNodeWithTag("welcome_continue_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertTrue(continued)
    }

    @Test
    fun `sentiment badge displays confidence and Amharic label`() {
        composeTestRule.setContent {
            UoGFeedbackTheme {
                SentimentBadge(
                    sentiment = SentimentLabel.POSITIVE,
                    isAmharic = true,
                    confidence = 0.91
                )
            }
        }
        composeTestRule.onNodeWithText("አዎንታዊ 91%").assertIsDisplayed()
    }

    @Test
    fun `findActivity unwraps localized context wrapper back to MainActivity`() {
        val activity = Robolectric.buildActivity(MainActivity::class.java).get()
        val localized = activity.createLocalizedContext("am")
        assertEquals(activity, localized.findActivity())
        assertEquals("ተማሪ", localized.getString(R.string.role_student))
    }

    @Test
    fun `TimestampUtils parses Appwrite ISO timestamps and AppwriteManager initializes safely`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AppwriteManager.ensureInitialized(context)
        assertEquals("uog_feedback_db", AppwriteManager.databaseId)

        val epoch = TimestampUtils.toEpochSeconds("2026-12-15T02:20:05.123+00:00")
        assertTrue(epoch > 1_700_000_000L)
        val zuluEpoch = TimestampUtils.toEpochSeconds("2026-12-15T02:20:05.000Z")
        assertEquals(epoch, zuluEpoch)
    }

    @Test
    fun `bilingual Naive Bayes classifies English and Amharic feedback with calibrated probabilities`() {
        val enNeg = FeedbackMlEngine.baseModel.predict(
            "The internet wifi service is not available and keeps disconnecting in the campus",
            rating = 1
        )
        assertEquals(SentimentLabel.NEGATIVE, enNeg.sentiment)
        assertTrue(enNeg.confidence > 0.65)

        val amPos = FeedbackMlEngine.baseModel.predict(
            "የቤተ መጻሕፍት አገልግሎት በጣም ጥሩ እና ንጹህ ነው",
            rating = 5
        )
        assertEquals(SentimentLabel.POSITIVE, amPos.sentiment)
        assertEquals("am", amPos.detectedLanguage)
        val probSum = amPos.probabilities.values.sum()
        assertEquals(1.0, probSum, 0.01)
    }

    @Test
    fun `TF-IDF clustering and weighted regression forecast department trends accurately`() {
        val entries = listOf(
            FeedbackEntry(
                id = "1",
                departmentName = "Computer Science",
                category = "Internet and ICT Services",
                subject = "Campus Wi-Fi outage",
                description = "Internet keeps disconnecting in lab building",
                rating = 4,
                sentiment = SentimentLabel.POSITIVE.name,
                topic = "Campus Wi-Fi",
                createdAt = "2026-12-01T10:00:00Z"
            ),
            FeedbackEntry(
                id = "2",
                departmentName = "Computer Science",
                category = "Internet and ICT Services",
                subject = "Slow Wi-Fi in lab",
                description = "Campus internet is down again during lab exam",
                rating = 1,
                sentiment = SentimentLabel.NEGATIVE.name,
                topic = "Campus Wi-Fi",
                createdAt = "2026-12-05T10:00:00Z"
            ),
            FeedbackEntry(
                id = "3",
                departmentName = "Computer Science",
                category = "Internet and ICT Services",
                subject = "No internet in library",
                description = "Wi-Fi router offline in campus hall",
                rating = 1,
                sentiment = SentimentLabel.NEGATIVE.name,
                topic = "Campus Wi-Fi",
                createdAt = "2026-12-10T10:00:00Z"
            ),
            FeedbackEntry(
                id = "4",
                departmentName = "Library Services",
                category = "Library Services",
                subject = "Quiet reading hall",
                description = "Clean study desks and helpful staff",
                rating = 5,
                sentiment = SentimentLabel.POSITIVE.name,
                topic = "Library Space",
                createdAt = "2026-12-08T10:00:00Z"
            )
        )

        val bundle = FeedbackMlEngine.analyzeInstitutionalBundle(entries)
        assertEquals(4, bundle.stats.learnedDbSamples)
        assertTrue(bundle.clusters.any { it.label == "Campus Wi-Fi" && it.itemCount >= 2 })

        val csForecast = bundle.forecasts.first { it.departmentName == "Computer Science" }
        assertEquals(DepartmentTrend.DECLINING, csForecast.trend)
        assertTrue(csForecast.predictedNextRating < csForecast.currentAvgRating)
        assertTrue(csForecast.negativeSpikeDetected)
    }
}
