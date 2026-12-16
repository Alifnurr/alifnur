package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.ModelTraining
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingFlat
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai.DepartmentTrend
import com.example.ai.FeedbackMlEngine
import com.example.ai.MlAnalyticsBundle
import com.example.model.DecisionRecommendation
import com.example.model.FeedbackCategory
import com.example.model.FeedbackEntry
import com.example.model.RecommendationStatus
import com.example.model.UrgencyLevel
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.reports.ReportFilterCriteria
import com.example.reports.ReportGenerator
import com.example.ui.components.HorizontalBarBreakdownCard
import com.example.ui.components.MetricStatCard
import com.example.ui.components.SentimentDonutChart
import com.example.ui.components.UrgencyChip
import com.example.ui.theme.NegativeContainer
import com.example.ui.theme.NegativeCrimson
import com.example.ui.theme.NeutralAmber
import com.example.ui.theme.NeutralContainer
import com.example.ui.theme.PositiveContainer
import com.example.ui.theme.PositiveGreen
import com.example.ui.theme.UoGGold
import com.example.viewmodel.ActionState
import com.example.viewmodel.AiAssistantUiState
import com.example.viewmodel.UoGViewModel

@Composable
fun DecisionSupportScreen(
    profile: UserProfile,
    effectiveRole: UserRole,
    isAmharic: Boolean,
    feedbackEntries: List<FeedbackEntry>,
    recommendations: List<DecisionRecommendation>,
    actionState: ActionState,
    aiAssistantState: AiAssistantUiState = AiAssistantUiState.Idle,
    onAskAi: (String) -> Unit = {},
    onClearAiAnswer: () -> Unit = {},
    onGenerateRecommendations: (List<FeedbackEntry>, String) -> Unit,
    onUpdateDecision: (DecisionRecommendation, RecommendationStatus, UrgencyLevel, String, String) -> Unit
) {
    val canManageDecisions = effectiveRole in listOf(
        UserRole.DEPARTMENT_HEAD,
        UserRole.COLLEGE_ADMIN,
        UserRole.SYSTEM_ADMIN
    )
    var activeRec by remember { mutableStateOf<DecisionRecommendation?>(null) }
    var aiQuestion by rememberSaveable { mutableStateOf("") }
    val isWorking = actionState is ActionState.Working

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (isAmharic) "የAI ውሳኔ ድጋፍ እና ምክረ ሀሳቦች" else "AI Decision Support & Assistant",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (isAmharic) {
                    "በAI የተጠቆሙ ምክረ ሀሳቦች ከዩኒቨርሲቲው አመራር ውሳኔ በግልጽ ይለያሉ።"
                } else {
                    "Evidence-based AI suggestions are clearly separated from University Management approved decisions."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Interactive Grounded Gemini AI Q&A Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                )
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Psychology, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isAmharic) "የGemini AI አማካሪን ይጠይቁ (EN / አማ)" else "Ask Gemini AI Feedback Analyst",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val starterPrompts = if (isAmharic) {
                            listOf(
                                "አስቸኳይ ትኩረት የሚፈልገው የትምህርት ክፍል የቱ ነው?",
                                "ዋና ዋና የተማሪ ቅሬታዎችን ጠቅልል"
                            )
                        } else {
                            listOf(
                                "Which department needs urgent intervention?",
                                "Summarize top student complaints"
                            )
                        }
                        starterPrompts.forEach { promptText ->
                            AssistChip(
                                onClick = {
                                    aiQuestion = promptText
                                    onAskAi(promptText)
                                },
                                label = { Text(promptText) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = aiQuestion,
                        onValueChange = {
                            aiQuestion = it
                            if (aiAssistantState !is AiAssistantUiState.Idle) onClearAiAnswer()
                        },
                        label = {
                            Text(
                                if (isAmharic) {
                                    "በተማሪ አስተያየቶች ላይ የተመሰረተ ጥያቄ ይጠይቁ..."
                                } else {
                                    "Ask a question grounded in student feedback & ML forecasts..."
                                }
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_assistant_question_input"),
                        maxLines = 3
                    )
                    Button(
                        onClick = { onAskAi(aiQuestion) },
                        enabled = aiAssistantState !is AiAssistantUiState.Loading &&
                            aiQuestion.trim().length >= 3 &&
                            feedbackEntries.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("ask_ai_assistant_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (aiAssistantState is AiAssistantUiState.Loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(if (isAmharic) "AI እያሰበ ነው..." else "Analyzing records...")
                        } else {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (isAmharic) "Gemini AI ጠይቅ" else "Ask Gemini AI")
                        }
                    }

                    when (val state = aiAssistantState) {
                        is AiAssistantUiState.Error -> {
                            Surface(
                                color = NegativeContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = state.message,
                                    color = NegativeCrimson,
                                    modifier = Modifier.padding(12.dp),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                        is AiAssistantUiState.Success -> {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = state.response.answer,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    if (state.response.citedTopics.isNotEmpty()) {
                                        Text(
                                            text = "${if (isAmharic) "የተጠቀሱ ርዕሶች" else "Cited Topics"}: ${state.response.citedTopics.joinToString(" • ")}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    if (state.response.recommendedNextStep.isNotBlank()) {
                                        Surface(
                                            color = PositiveContainer,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "${if (isAmharic) "ቀጣይ እርምጃ" else "Recommended Next Step"}: ${state.response.recommendedNextStep}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = PositiveGreen,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(10.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${state.response.modelUsed} • ${state.response.groundedRecordsCount} ${if (isAmharic) "መዝገቦች" else "records grounded"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        else -> Unit
                    }
                }
            }
        }

        if (canManageDecisions) {
            item {
                Button(
                    onClick = {
                        onGenerateRecommendations(
                            feedbackEntries,
                            profile.departmentName.ifBlank { "University of Gondar" }
                        )
                    },
                    enabled = !isWorking && feedbackEntries.isNotEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("generate_ai_recommendations_btn"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (isWorking) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(if (isAmharic) "AI በመተንተን ላይ..." else "Generating AI Recommendations...")
                    } else {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (isAmharic) "ተንትን እና የAI ምክረ ሀሳቦችን አመንጭ" else "Analyze & Generate AI Recommendations"
                        )
                    }
                }
            }
        }

        if (recommendations.isEmpty()) {
            item {
                EmptyDashboardCard(
                    icon = Icons.Filled.Lightbulb,
                    message = if (isAmharic) {
                        "እስካሁን የውሳኔ ምክረ ሀሳቦች አልተመነጩም። የተማሪ አስተያየቶች ሲኖሩ AI እንዲተነትን ይጫኑ።"
                    } else {
                        "No decision recommendations yet. Submit or load feedback and tap Generate AI Recommendations."
                    }
                )
            }
        } else {
            items(recommendations, key = { it.id }) { rec ->
                val isManagementApproved = rec.sourceType == "MANAGEMENT_DECISION"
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
                            Surface(
                                color = if (isManagementApproved) PositiveContainer else MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(50)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (isManagementApproved) Icons.Filled.Verified else Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        tint = if (isManagementApproved) PositiveGreen else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (isManagementApproved) {
                                            if (isAmharic) "የአመራር ውሳኔ" else "Management Decision"
                                        } else {
                                            if (isAmharic) "በAI የተጠቆመ" else "AI-Suggested"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            UrgencyChip(rec.parsedPriority, isAmharic)
                        }

                        Text(
                            text = rec.problemSummary,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${if (isAmharic) "የAI ግኝት" else "AI Findings"}: ${rec.aiFindings}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${if (isAmharic) "ምክረ ሀሳብ" else "Recommendation"}: ${rec.recommendationText}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "${rec.departmentName} • ${rec.category} • ${rec.evidenceCount} ${if (isAmharic) "ማስረጃዎች" else "evidence items"} • ${rec.parsedStatus.label(isAmharic)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )

                        if (rec.managementNotes.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "${if (isAmharic) "የአመራር ማስታወሻ" else "Management Note"} (${rec.approvedByName}): ${rec.managementNotes}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        if (canManageDecisions) {
                            OutlinedButton(
                                onClick = { activeRec = rec },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (isAmharic) "ውሳኔ ወይም እርምጃ ይመዝግቡ" else "Record Management Decision")
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(18.dp)) }
    }

    if (activeRec != null) {
        val current = activeRec!!
        var status by remember { mutableStateOf(current.parsedStatus) }
        var priority by remember { mutableStateOf(current.parsedPriority) }
        var notes by remember { mutableStateOf(current.managementNotes) }

        AlertDialog(
            onDismissRequest = { activeRec = null },
            title = { Text(if (isAmharic) "የአመራር ውሳኔ መዝግብ" else "Management Action & Approval") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(current.problemSummary, fontWeight = FontWeight.SemiBold)
                    SimpleDropdownSelector(
                        label = if (isAmharic) "ሁኔታ" else "Decision Status",
                        selectedText = status.label(isAmharic),
                        options = RecommendationStatus.entries.map { it.label(isAmharic) to it },
                        onSelected = { status = it }
                    )
                    SimpleDropdownSelector(
                        label = if (isAmharic) "ቅድሚያ" else "Priority",
                        selectedText = priority.label(isAmharic),
                        options = UrgencyLevel.entries.map { it.label(isAmharic) to it },
                        onSelected = { priority = it }
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text(if (isAmharic) "የትግበራ ማስታወሻ" else "Management Action Notes") },
                        maxLines = 3
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateDecision(current, status, priority, notes, profile.fullName)
                    activeRec = null
                }) {
                    Text(if (isAmharic) "አስቀምጥ" else "Save Decision")
                }
            },
            dismissButton = {
                TextButton(onClick = { activeRec = null }) {
                    Text(if (isAmharic) "ሰርዝ" else "Cancel")
                }
            }
        )
    }
}

@Composable
fun AnalyticsScreen(
    isAmharic: Boolean,
    feedbackEntries: List<FeedbackEntry>,
    mlBundle: MlAnalyticsBundle = remember(feedbackEntries) {
        FeedbackMlEngine.analyzeInstitutionalBundle(feedbackEntries)
    }
) {
    val summary = remember(feedbackEntries) { UoGViewModel.computeAnalytics(feedbackEntries) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (isAmharic) "የML እና የAI ትንታኔ ዳሽቦርድ" else "ML & Bilingual Sentiment Analytics",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricStatCard(
                    label = if (isAmharic) "እንግሊዝኛ አስተያየት" else "English Feedback",
                    value = "${summary.englishCount}",
                    icon = Icons.Filled.AutoAwesome,
                    modifier = Modifier.weight(1f)
                )
                MetricStatCard(
                    label = if (isAmharic) "አማርኛ አስተያየት" else "Amharic Feedback",
                    value = "${summary.amharicCount}",
                    icon = Icons.Filled.AutoAwesome,
                    accentColor = UoGGold,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // On-Device Naive Bayes ML Model Performance Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                ),
                modifier = Modifier.testTag("ml_model_stats_card")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.ModelTraining, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isAmharic) "የOn-Device ML ሞዴል (Naive Bayes)" else "On-Device ML Model (Naive Bayes)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "${mlBundle.stats.seedSamples + mlBundle.stats.learnedDbSamples}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isAmharic) "የሥልጠና ናሙናዎች" else "Trained Samples",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column {
                            Text(
                                text = "${mlBundle.stats.vocabularySize}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isAmharic) "የቃላት ባህሪያት" else "Bilingual Tokens",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column {
                            Text(
                                text = "${(mlBundle.stats.agreementWithAi * 100).toInt()}%",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = PositiveGreen
                            )
                            Text(
                                text = if (isAmharic) "ከGemini AI ስምምነት" else "Gemini Agreement",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = if (isAmharic) "አጠቃላይ ስሜት ስርጭት" else "Sentiment Breakdown",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(12.dp))
                    SentimentDonutChart(
                        positive = summary.positiveCount,
                        negative = summary.negativeCount,
                        neutral = summary.neutralCount,
                        isAmharic = isAmharic
                    )
                }
            }
        }

        // Linear Regression Department Satisfaction Risk Forecasts
        if (mlBundle.forecasts.isNotEmpty()) {
            item {
                Text(
                    text = if (isAmharic) "የትምህርት ክፍል ስጋት እና ትንበያ (Linear Regression)" else "Department Satisfaction Forecasts (ML Regression)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            items(mlBundle.forecasts.take(6), key = { it.departmentName }) { forecast ->
                val (trendIcon, trendBg, trendFg) = when (forecast.trend) {
                    DepartmentTrend.IMPROVING -> Triple(Icons.Filled.TrendingUp, PositiveContainer, PositiveGreen)
                    DepartmentTrend.DECLINING -> Triple(Icons.Filled.TrendingDown, NegativeContainer, NegativeCrimson)
                    DepartmentTrend.STABLE -> Triple(Icons.Filled.TrendingFlat, NeutralContainer, NeutralAmber)
                }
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
                            Text(
                                text = forecast.departmentName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(color = trendBg, shape = RoundedCornerShape(50)) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(trendIcon, contentDescription = null, tint = trendFg, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = forecast.trend.label(isAmharic),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = trendFg,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Text(
                            text = if (isAmharic) {
                                "አሁን: ${"%.1f".format(forecast.currentAvgRating)}/5 • ትንበያ: ${"%.1f".format(forecast.predictedNextRating)}/5 • የስጋት ነጥብ: ${forecast.riskScore}/100"
                            } else {
                                "Avg: ${"%.1f".format(forecast.currentAvgRating)}/5 • Predicted Next: ${"%.1f".format(forecast.predictedNextRating)}/5 • Risk: ${forecast.riskScore}/100"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (forecast.negativeSpikeDetected) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Warning, contentDescription = null, tint = NegativeCrimson, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isAmharic) "የአሉታዊ አስተያየት ጭማሪ ማንቂያ ተገኝቷል" else "Anomaly alert: recent negative feedback spike detected",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NegativeCrimson,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }

        // TF-IDF Cosine Similarity Topic Clusters
        if (mlBundle.clusters.isNotEmpty()) {
            item {
                Text(
                    text = if (isAmharic) "ተመሳሳይ ጉዳዮች ክላስተር (TF-IDF ML)" else "TF-IDF Emerging Topic Clusters",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            items(mlBundle.clusters, key = { it.clusterId }) { cluster ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = cluster.label,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${cluster.itemCount} ${if (isAmharic) "ጉዳዮች" else "items"} (${(cluster.negativeRatio * 100).toInt()}% neg)",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (cluster.negativeRatio >= 0.5) NegativeCrimson else MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (cluster.topKeywords.isNotEmpty()) {
                            Text(
                                text = "${if (isAmharic) "ቁልፍ ቃላት" else "Keywords"}: ${cluster.topKeywords.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (cluster.departments.isNotEmpty()) {
                            Text(
                                text = cluster.departments.joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        item {
            HorizontalBarBreakdownCard(
                title = if (isAmharic) "በትምህርት ክፍል ስርጭት" else "Department Volume",
                items = summary.byDepartment,
                emptyText = if (isAmharic) "ውሂብ የለም።" else "No department data available."
            )
        }

        item {
            HorizontalBarBreakdownCard(
                title = if (isAmharic) "በአገልግሎት ምድብ ስርጭት" else "Category Volume",
                items = summary.byCategory,
                barColor = UoGGold,
                emptyText = if (isAmharic) "ውሂብ የለም።" else "No category data available."
            )
        }

        item {
            HorizontalBarBreakdownCard(
                title = if (isAmharic) "ተደጋጋሚ አሉታዊ ጉዳዮች" else "Top Negative Problem Clusters",
                items = summary.topIssues.toMap(),
                barColor = MaterialTheme.colorScheme.error,
                emptyText = if (isAmharic) "ምንም አሉታዊ ችግር አልተመዘገበም።" else "No negative problem clusters yet."
            )
        }

        item { Spacer(Modifier.height(18.dp)) }
    }
}

@Composable
fun ReportsScreen(
    isAmharic: Boolean,
    feedbackEntries: List<FeedbackEntry>,
    recommendations: List<DecisionRecommendation>
) {
    val context = LocalContext.current
    val colleges = remember(feedbackEntries) {
        listOf("All Colleges") + feedbackEntries.map { it.collegeName }.filter { it.isNotBlank() }.distinct()
    }
    val departments = remember(feedbackEntries) {
        listOf("All Departments") + feedbackEntries.map { it.departmentName }.filter { it.isNotBlank() }.distinct()
    }
    val categories = remember {
        listOf("All Categories") + FeedbackCategory.entries.map { it.enLabel }
    }

    var selectedCollege by remember { mutableStateOf("All Colleges") }
    var selectedDept by remember { mutableStateOf("All Departments") }
    var selectedCategory by remember { mutableStateOf("All Categories") }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val filteredEntries = remember(feedbackEntries, selectedCollege, selectedDept, selectedCategory) {
        feedbackEntries.filter { entry ->
            (selectedCollege == "All Colleges" || entry.collegeName == selectedCollege) &&
                (selectedDept == "All Departments" || entry.departmentName == selectedDept) &&
                (selectedCategory == "All Categories" || entry.category == selectedCategory)
        }
    }
    val summary = remember(filteredEntries) { UoGViewModel.computeAnalytics(filteredEntries) }
    val criteria = ReportFilterCriteria(
        collegeName = selectedCollege,
        departmentName = selectedDept,
        category = selectedCategory
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (isAmharic) "ሪፖርቶች እና ማውጫ (PDF / Excel)" else "Institutional Reports & Export",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = if (isAmharic) {
                "ሪፖርቶችን በኮሌጅ፣ በትምህርት ክፍል እና በምድብ አጣርተው በPDF ወይም በExcel (CSV) ያውጡ።"
            } else {
                "Filter institutional feedback by college, department, and category, then export official PDF or Excel-compatible CSV spreadsheets."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        SimpleDropdownSelector(
            label = if (isAmharic) "ኮሌጅ" else "Filter by College",
            selectedText = selectedCollege,
            options = colleges.map { it to it },
            onSelected = { selectedCollege = it }
        )
        SimpleDropdownSelector(
            label = if (isAmharic) "ትምህርት ክፍል" else "Filter by Department",
            selectedText = selectedDept,
            options = departments.map { it to it },
            onSelected = { selectedDept = it }
        )
        SimpleDropdownSelector(
            label = if (isAmharic) "ምድብ" else "Filter by Category",
            selectedText = selectedCategory,
            options = categories.map { it to it },
            onSelected = { selectedCategory = it }
        )

        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (isAmharic) "የሪፖርት ቅድመ-እይታ" else "Report Preview (${filteredEntries.size} records)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text("Positive: ${summary.positiveCount} | Negative: ${summary.negativeCount} | Neutral: ${summary.neutralCount}")
                Text("Average Rating: ${"%.2f".format(summary.averageRating)} / 5.0")
                Text("Linked Recommendations: ${recommendations.size}")
            }
        }

        if (statusMessage != null) {
            Surface(
                color = PositiveContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = statusMessage!!,
                    color = PositiveGreen,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        Button(
            onClick = {
                val res = ReportGenerator.exportPdfReport(context, criteria, summary, filteredEntries, recommendations)
                res.fold(
                    onSuccess = { file ->
                        statusMessage = "PDF saved: ${file.name}"
                        ReportGenerator.shareExportedFile(context, file, "application/pdf")
                    },
                    onFailure = { statusMessage = it.localizedMessage ?: "PDF export failed" }
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("export_pdf_button"),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(if (isAmharic) "PDF ሪፖርት አውጣ" else "Export PDF Report")
        }

        OutlinedButton(
            onClick = {
                val res = ReportGenerator.exportExcelCsvReport(context, criteria, summary, filteredEntries, recommendations)
                res.fold(
                    onSuccess = { file ->
                        statusMessage = "Spreadsheet saved: ${file.name}"
                        ReportGenerator.shareExportedFile(context, file, "text/csv")
                    },
                    onFailure = { statusMessage = it.localizedMessage ?: "CSV export failed" }
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("export_csv_button"),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Filled.TableChart, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(if (isAmharic) "Excel (CSV) አውጣ" else "Export Excel (CSV)")
        }
        Spacer(Modifier.height(18.dp))
    }
}
