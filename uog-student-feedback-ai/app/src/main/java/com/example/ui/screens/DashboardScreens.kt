package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SentimentSatisfiedAlt
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai.DepartmentTrend
import com.example.ai.FeedbackMlEngine
import com.example.model.AppNotification
import com.example.model.DecisionRecommendation
import com.example.model.FeedbackEntry
import com.example.model.StudentFeedbackHistoryRef
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.ui.components.DemoDataDisclaimerBanner
import com.example.ui.components.HorizontalBarBreakdownCard
import com.example.ui.components.MetricStatCard
import com.example.ui.components.SentimentBadge
import com.example.ui.components.SentimentDonutChart
import com.example.ui.components.UoGHeroBannerCard
import com.example.ui.theme.NegativeCrimson
import com.example.ui.theme.PositiveGreen
import com.example.ui.theme.UoGGold
import com.example.viewmodel.FeedbackAnalyticsSummary
import com.example.viewmodel.UoGViewModel

@Composable
fun RoleDashboardScreen(
    profile: UserProfile,
    effectiveRole: UserRole,
    isAdminUser: Boolean,
    previewRole: UserRole?,
    onSelectPreviewRole: (UserRole?) -> Unit,
    isAmharic: Boolean,
    studentHistory: List<StudentFeedbackHistoryRef>,
    institutionalFeedback: List<FeedbackEntry>,
    recommendations: List<DecisionRecommendation>,
    notifications: List<AppNotification>,
    totalUsersCount: Int,
    onNavigateSubmitFeedback: (Boolean) -> Unit,
    onNavigateHistory: () -> Unit,
    onNavigateFeedbackDetail: (String) -> Unit,
    onNavigateDecisionSupport: () -> Unit,
    onNavigateAnalytics: () -> Unit,
    onNavigateReports: () -> Unit,
    onNavigateNotifications: () -> Unit,
    onNavigateProfile: () -> Unit,
    onNavigateUsers: () -> Unit,
    onNavigateStructure: () -> Unit,
    onNavigateAuditLogs: () -> Unit
) {
    val summary = remember(institutionalFeedback) { UoGViewModel.computeAnalytics(institutionalFeedback) }
    val topForecast = remember(institutionalFeedback) {
        FeedbackMlEngine.forecastDepartments(institutionalFeedback).firstOrNull()
    }
    val hasDemoItems = remember(institutionalFeedback) { institutionalFeedback.any { it.demoData } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        item {
            UoGHeroBannerCard(
                badgeText = effectiveRole.label(isAmharic),
                title = if (isAmharic) {
                    "ሰላም፣ ${profile.fullName.ifBlank { "ተጠቃሚ" }}"
                } else {
                    "Welcome, ${profile.fullName.ifBlank { "Member" }}"
                },
                subtitle = buildString {
                    append(if (isAmharic) "ጎንደር ዩኒቨርሲቲ • " else "University of Gondar • ")
                    append(profile.departmentName.ifBlank {
                        if (isAmharic) "ተቋማዊ የአስተያየት መድረክ" else "Institutional Feedback Portal"
                    })
                }
            )
        }

        if (isAdminUser) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = if (isAmharic) "የአስተዳዳሪ ሚና ቅድመ-እይታ (Preview)" else "Admin Role View Switcher",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            UserRole.entries.forEach { roleOption ->
                                val selected = (previewRole ?: profile.parsedRole) == roleOption
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        onSelectPreviewRole(if (roleOption == profile.parsedRole) null else roleOption)
                                    },
                                    label = { Text(roleOption.label(isAmharic)) }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (hasDemoItems) {
            item { DemoDataDisclaimerBanner(isAmharic = isAmharic) }
        }

        when (effectiveRole) {
            UserRole.STUDENT -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MetricStatCard(
                            label = if (isAmharic) "የተላኩ አስተያየቶች" else "My Submissions",
                            value = "${studentHistory.size}",
                            icon = Icons.Filled.History,
                            modifier = Modifier.weight(1f)
                        )
                        MetricStatCard(
                            label = if (isAmharic) "ማሳወቂያዎች" else "Announcements",
                            value = "${notifications.size}",
                            icon = Icons.Filled.Notifications,
                            accentColor = UoGGold,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = if (isAmharic) "ፈጣን እርምጃዎች" else "Quick Actions",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Button(
                                onClick = { onNavigateSubmitFeedback(false) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("dashboard_submit_feedback_btn"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(if (isAmharic) "አስተያየት ያስገቡ (EN / አማ)" else "Submit Feedback (EN / አማ)")
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onNavigateSubmitFeedback(true) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.Filled.BugReport, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isAmharic) "ቴክኒክ ችግር" else "Tech Issue")
                                }
                                OutlinedButton(
                                    onClick = onNavigateHistory,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isAmharic) "ታሪክ" else "History")
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onNavigateNotifications,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.Filled.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isAmharic) "ማሳወቂያ" else "Alerts")
                                }
                                OutlinedButton(
                                    onClick = onNavigateProfile,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isAmharic) "መገለጫ" else "Profile")
                                }
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = if (isAmharic) "የቅርብ ጊዜ የአስተያየት ታሪክ" else "Recent Feedback History",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (studentHistory.isEmpty()) {
                    item {
                        EmptyDashboardCard(
                            icon = Icons.Filled.School,
                            message = if (isAmharic) {
                                "እስካሁን ምንም አስተያየት አልላኩም። አስተያየት በማስገባት አገልግሎቶችን ያሻሽሉ።"
                            } else {
                                "No feedback submitted yet. Tap Submit Feedback to share your voice."
                            }
                        )
                    }
                } else {
                    items(studentHistory.take(4), key = { it.feedbackId }) { item ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNavigateFeedbackDetail(item.feedbackId) }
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
                                    SentimentBadge(
                                        sentiment = item.parsedSentiment,
                                        isAmharic = isAmharic,
                                        confidence = item.sentimentConfidence
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${item.category} • ${item.parsedStatus.label(isAmharic)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            UserRole.LECTURER,
            UserRole.DEPARTMENT_HEAD,
            UserRole.COLLEGE_ADMIN -> {
                item {
                    ManagementSummarySection(
                        role = effectiveRole,
                        summary = summary,
                        recommendationsCount = recommendations.size,
                        isAmharic = isAmharic
                    )
                }

                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = if (isAmharic) "የስሜት ትንተና ስርጭት" else "Sentiment Distribution",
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

                item {
                    HorizontalBarBreakdownCard(
                        title = if (effectiveRole == UserRole.COLLEGE_ADMIN) {
                            if (isAmharic) "የትምህርት ክፍሎች ንጽጽር" else "Department Feedback Comparison"
                        } else {
                            if (isAmharic) "ተደጋጋሚ ችግሮች" else "Top Reported Issues"
                        },
                        items = if (effectiveRole == UserRole.COLLEGE_ADMIN) summary.byDepartment else summary.topIssues.toMap(),
                        emptyText = if (isAmharic) "ምንም ውሂብ የለም።" else "No feedback data available yet."
                    )
                }

                if (topForecast != null) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onNavigateAnalytics)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = if (isAmharic) "የML ትንበያ ትኩረት" else "ML Risk Forecast Spotlight",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${topForecast.departmentName} • ${topForecast.trend.label(isAmharic)} (${topForecast.riskScore}/100)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (topForecast.trend == DepartmentTrend.DECLINING) NegativeCrimson else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (isAmharic) {
                                        "ዝርዝር የML ክላስተሮችን እና የAI አማካሪን ለማየት ይንኩ"
                                    } else {
                                        "Predicted rating ${"%.1f".format(topForecast.predictedNextRating)}/5 — Tap to inspect ML clusters & forecasts"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onNavigateDecisionSupport,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Filled.Lightbulb, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isAmharic) "ምክረ ሀሳቦች" else "AI Decisions")
                        }
                        OutlinedButton(
                            onClick = onNavigateReports,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Filled.Assessment, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isAmharic) "ሪፖርቶች" else "Reports")
                        }
                    }
                }

                items(institutionalFeedback.take(5), key = { it.id }) { fb ->
                    InstitutionalFeedbackPreviewCard(
                        fb = fb,
                        isAmharic = isAmharic,
                        onClick = { onNavigateFeedbackDetail(fb.id) }
                    )
                }
            }

            UserRole.SYSTEM_ADMIN -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MetricStatCard(
                            label = if (isAmharic) "የተመዘገቡ ተጠቃሚዎች" else "Registered Users",
                            value = "$totalUsersCount",
                            icon = Icons.Filled.ManageAccounts,
                            modifier = Modifier.weight(1f)
                        )
                        MetricStatCard(
                            label = if (isAmharic) "ጠቅላላ አስተያየቶች" else "Total Feedback",
                            value = "${summary.totalCount}",
                            icon = Icons.Filled.Psychology,
                            accentColor = UoGGold,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = if (isAmharic) "የስሜት ትንተና ማጠቃለያ" else "Institutional Sentiment Overview",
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

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (isAmharic) "የአስተዳደር መሳሪያዎች" else "Administration Console",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AdminConsoleTile(
                                icon = Icons.Filled.ManageAccounts,
                                title = if (isAmharic) "ተጠቃሚዎች" else "Users & Roles",
                                onClick = onNavigateUsers,
                                modifier = Modifier.weight(1f)
                            )
                            AdminConsoleTile(
                                icon = Icons.Filled.AccountBalance,
                                title = if (isAmharic) "ተቋማዊ መዋቅር" else "UoG Structure",
                                onClick = onNavigateStructure,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AdminConsoleTile(
                                icon = Icons.Filled.Analytics,
                                title = if (isAmharic) "ትንታኔ" else "Analytics",
                                onClick = onNavigateAnalytics,
                                modifier = Modifier.weight(1f)
                            )
                            AdminConsoleTile(
                                icon = Icons.Filled.AdminPanelSettings,
                                title = if (isAmharic) "የኦዲት መዝገብ" else "Audit Logs",
                                onClick = onNavigateAuditLogs,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                item {
                    HorizontalBarBreakdownCard(
                        title = if (isAmharic) "አስተያየት በምድብ" else "Feedback by Category",
                        items = summary.byCategory,
                        emptyText = if (isAmharic) "ውሂብ የለም።" else "No feedback submitted yet."
                    )
                }
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun ManagementSummarySection(
    role: UserRole,
    summary: FeedbackAnalyticsSummary,
    recommendationsCount: Int,
    isAmharic: Boolean
) {
    val total = summary.totalCount.coerceAtLeast(1)
    val posPct = if (summary.totalCount == 0) 0 else (summary.positiveCount * 100) / total
    val negPct = if (summary.totalCount == 0) 0 else (summary.negativeCount * 100) / total

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricStatCard(
                label = if (isAmharic) "ጠቅላላ አስተያየት" else "Total Feedback",
                value = "${summary.totalCount}",
                icon = Icons.Filled.Psychology,
                modifier = Modifier.weight(1f)
            )
            MetricStatCard(
                label = if (isAmharic) "አዎንታዊ %" else "Positive %",
                value = "$posPct%",
                icon = Icons.Filled.SentimentSatisfiedAlt,
                accentColor = PositiveGreen,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricStatCard(
                label = if (isAmharic) "አሉታዊ %" else "Negative %",
                value = "$negPct%",
                icon = Icons.Filled.Warning,
                accentColor = NegativeCrimson,
                modifier = Modifier.weight(1f)
            )
            MetricStatCard(
                label = if (role == UserRole.LECTURER) {
                    if (isAmharic) "አማካይ ደረጃ" else "Avg Rating"
                } else {
                    if (isAmharic) "AI ምክረ ሀሳቦች" else "AI Recommendations"
                },
                value = if (role == UserRole.LECTURER) "${"%.1f".format(summary.averageRating)}/5" else "$recommendationsCount",
                icon = Icons.Filled.Lightbulb,
                accentColor = UoGGold,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun AdminConsoleTile(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
            Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun InstitutionalFeedbackPreviewCard(
    fb: FeedbackEntry,
    isAmharic: Boolean,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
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
                text = "${fb.departmentName} • ${fb.category} • ${fb.authorLabel}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun EmptyDashboardCard(icon: ImageVector, message: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(36.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
