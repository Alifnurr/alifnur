package com.example.reports

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.model.DecisionRecommendation
import com.example.model.FeedbackEntry
import com.example.viewmodel.FeedbackAnalyticsSummary
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ReportFilterCriteria(
    val collegeName: String = "All Colleges",
    val departmentName: String = "All Departments",
    val courseName: String = "All Courses",
    val category: String = "All Categories",
    val academicYear: String = "All Years",
    val semester: String = "All Semesters"
)

object ReportGenerator {

    private fun reportsDir(context: Context): File =
        File(context.cacheDir, "reports").apply { mkdirs() }

    private fun currentDateStr(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())

    fun exportPdfReport(
        context: Context,
        criteria: ReportFilterCriteria,
        summary: FeedbackAnalyticsSummary,
        entries: List<FeedbackEntry>,
        recommendations: List<DecisionRecommendation>
    ): Result<File> {
        return try {
            val doc = PdfDocument()
            try {
                val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
                var page = doc.startPage(pageInfo)
                var canvas: Canvas = page.canvas

                val headerPaint = Paint().apply {
                    color = Color.rgb(13, 33, 73)
                    textSize = 18f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val subHeaderPaint = Paint().apply {
                    color = Color.rgb(200, 150, 46)
                    textSize = 12f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val sectionPaint = Paint().apply {
                    color = Color.rgb(13, 33, 73)
                    textSize = 13f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val bodyPaint = Paint().apply {
                    color = Color.rgb(30, 41, 59)
                    textSize = 10.5f
                }
                val mutedPaint = Paint().apply {
                    color = Color.rgb(100, 116, 139)
                    textSize = 9.5f
                }

                var y = 48f
                val left = 40f

                fun newPageIfNeeded(requiredHeight: Float = 40f) {
                    if (y + requiredHeight > 800f) {
                        doc.finishPage(page)
                        page = doc.startPage(
                            PdfDocument.PageInfo.Builder(595, 842, doc.pages.size + 1).create()
                        )
                        canvas = page.canvas
                        y = 48f
                    }
                }

                canvas.drawText("UNIVERSITY OF GONDAR", left, y, headerPaint)
                y += 18f
                canvas.drawText("AI-Powered Student Feedback & Decision Support Report", left, y, subHeaderPaint)
                y += 16f
                canvas.drawText("Reporting Date: ${currentDateStr()}", left, y, mutedPaint)
                y += 22f

                // Filter Metadata
                canvas.drawText("Report Scope & Filters", left, y, sectionPaint)
                y += 15f
                val metaLines = listOf(
                    "College: ${criteria.collegeName}   |   Department: ${criteria.departmentName}",
                    "Course: ${criteria.courseName}   |   Category: ${criteria.category}",
                    "Academic Year: ${criteria.academicYear}   |   Semester: ${criteria.semester}"
                )
                metaLines.forEach { line ->
                    canvas.drawText(line, left, y, bodyPaint)
                    y += 14f
                }
                y += 10f

                // Sentiment Summary
                canvas.drawText("Sentiment Distribution Summary", left, y, sectionPaint)
                y += 16f
                val total = summary.totalCount.coerceAtLeast(1)
                val posPct = (summary.positiveCount * 100) / total
                val negPct = (summary.negativeCount * 100) / total
                val neuPct = (summary.neutralCount * 100) / total
                canvas.drawText(
                    "Total Feedback: ${summary.totalCount}   |   Average Rating: ${"%.2f".format(summary.averageRating)} / 5.0",
                    left,
                    y,
                    bodyPaint
                )
                y += 14f
                canvas.drawText(
                    "Positive: ${summary.positiveCount} ($posPct%)   |   Negative: ${summary.negativeCount} ($negPct%)   |   Neutral: ${summary.neutralCount} ($neuPct%)",
                    left,
                    y,
                    bodyPaint
                )
                y += 14f
                canvas.drawText(
                    "Languages -> English: ${summary.englishCount} | Amharic: ${summary.amharicCount} | Mixed: ${summary.mixedCount} | Anonymous: ${summary.anonymousCount}",
                    left,
                    y,
                    bodyPaint
                )
                y += 20f

                // Common Concerns
                canvas.drawText("Top Recurring Concerns (Negative Sentiment Clusters)", left, y, sectionPaint)
                y += 15f
                if (summary.topIssues.isEmpty()) {
                    canvas.drawText("No recurring negative concerns recorded in selected scope.", left, y, bodyPaint)
                    y += 15f
                } else {
                    summary.topIssues.forEachIndexed { idx, (topic, count) ->
                        newPageIfNeeded(20f)
                        canvas.drawText("${idx + 1}. $topic ($count reports)", left, y, bodyPaint)
                        y += 14f
                    }
                }
                y += 12f

                // AI Recommendations
                newPageIfNeeded(35f)
                canvas.drawText("AI Decision Support Recommendations & Management Status", left, y, sectionPaint)
                y += 16f
                if (recommendations.isEmpty()) {
                    canvas.drawText("No recommendations generated yet for this dataset.", left, y, bodyPaint)
                    y += 15f
                } else {
                    recommendations.take(10).forEachIndexed { idx, rec ->
                        newPageIfNeeded(48f)
                        canvas.drawText(
                            "${idx + 1}. [${rec.priority}] [${rec.status}] ${rec.problemSummary.take(78)}",
                            left,
                            y,
                            bodyPaint
                        )
                        y += 13f
                        canvas.drawText(
                            "   Action: ${rec.recommendationText.take(86)}",
                            left,
                            y,
                            mutedPaint
                        )
                        y += 16f
                    }
                }

                // Recent Sample Feedback
                y += 10f
                newPageIfNeeded(35f)
                canvas.drawText("Analyzed Feedback Records (${entries.size} total, showing up to 15)", left, y, sectionPaint)
                y += 16f
                entries.take(15).forEachIndexed { idx, fb ->
                    newPageIfNeeded(28f)
                    canvas.drawText(
                        "${idx + 1}. [${fb.sentiment}] [${fb.language.uppercase()}] ${fb.subject.take(55)} (${fb.rating}/5)",
                        left,
                        y,
                        bodyPaint
                    )
                    y += 13f
                }

                doc.finishPage(page)
                val file = File(reportsDir(context), "UoG_Feedback_Report_${System.currentTimeMillis()}.pdf")
                FileOutputStream(file).use { out ->
                    doc.writeTo(out)
                }
                Result.success(file)
            } finally {
                runCatching { doc.close() }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Generates an Excel-compatible UTF-8 BOM CSV spreadsheet file containing summary metadata,
     * sentiment analytics, recommendations, and individual feedback rows.
     */
    fun exportExcelCsvReport(
        context: Context,
        criteria: ReportFilterCriteria,
        summary: FeedbackAnalyticsSummary,
        entries: List<FeedbackEntry>,
        recommendations: List<DecisionRecommendation>
    ): Result<File> {
        return try {
            val file = File(reportsDir(context), "UoG_Feedback_Spreadsheet_${System.currentTimeMillis()}.csv")
            val csv = buildString {
                // UTF-8 BOM for proper Amharic Unicode rendering in Microsoft Excel
                append('\uFEFF')
                appendLine("University of Gondar - Student Feedback Sentiment & Decision Support Report")
                appendLine("Reporting Date,${escapeCsv(currentDateStr())}")
                appendLine("College,${escapeCsv(criteria.collegeName)}")
                appendLine("Department,${escapeCsv(criteria.departmentName)}")
                appendLine("Course,${escapeCsv(criteria.courseName)}")
                appendLine("Category,${escapeCsv(criteria.category)}")
                appendLine("Academic Year,${escapeCsv(criteria.academicYear)}")
                appendLine("Semester,${escapeCsv(criteria.semester)}")
                appendLine("Total Feedback,${summary.totalCount}")
                appendLine("Positive,${summary.positiveCount}")
                appendLine("Negative,${summary.negativeCount}")
                appendLine("Neutral,${summary.neutralCount}")
                appendLine("Average Rating,${"%.2f".format(summary.averageRating)}")
                appendLine()
                appendLine("FEEDBACK RECORDS")
                appendLine("ID,Date,College,Department,Course,Category,Subject,Language,Rating,Sentiment,Confidence,Topic,Keywords,Status,Anonymous,DemoData")
                entries.forEach { fb ->
                    val dateStr = fb.createdAtDate?.let {
                        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(it)
                    } ?: ""
                    appendLine(
                        listOf(
                            fb.id,
                            dateStr,
                            fb.collegeName,
                            fb.departmentName,
                            fb.courseName,
                            fb.category,
                            fb.subject,
                            fb.language,
                            fb.rating.toString(),
                            fb.sentiment,
                            "%.2f".format(fb.sentimentConfidence),
                            fb.topic,
                            fb.keywords,
                            fb.status,
                            fb.anonymousSubmission.toString(),
                            fb.demoData.toString()
                        ).joinToString(",") { escapeCsv(it) }
                    )
                }
                appendLine()
                appendLine("AI RECOMMENDATIONS")
                appendLine("ID,Priority,Status,SourceType,Department,Category,EvidenceCount,ProblemSummary,Recommendation")
                recommendations.forEach { rec ->
                    appendLine(
                        listOf(
                            rec.id,
                            rec.priority,
                            rec.status,
                            rec.sourceType,
                            rec.departmentName,
                            rec.category,
                            rec.evidenceCount.toString(),
                            rec.problemSummary,
                            rec.recommendationText
                        ).joinToString(",") { escapeCsv(it) }
                    )
                }
            }
            file.writeText(csv, Charsets.UTF_8)
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun escapeCsv(value: String): String {
        val cleaned = value.replace("\r", " ").replace("\n", " ")
        return if (cleaned.contains(",") || cleaned.contains("\"")) {
            "\"${cleaned.replace("\"", "\"\"")}\""
        } else {
            cleaned
        }
    }

    fun shareExportedFile(context: Context, file: File, mimeType: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share UoG Report"))
    }
}
