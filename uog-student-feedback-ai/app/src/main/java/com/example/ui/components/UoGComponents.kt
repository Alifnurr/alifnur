package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.SentimentDissatisfied
import androidx.compose.material.icons.filled.SentimentNeutral
import androidx.compose.material.icons.filled.SentimentSatisfiedAlt
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.SentimentLabel
import com.example.model.UrgencyLevel
import com.example.ui.theme.NegativeContainer
import com.example.ui.theme.NegativeCrimson
import com.example.ui.theme.NeutralAmber
import com.example.ui.theme.NeutralContainer
import com.example.ui.theme.PositiveContainer
import com.example.ui.theme.PositiveGreen
import com.example.ui.theme.UoGGold
import com.example.ui.theme.UoGGoldLight
import com.example.ui.theme.UoGNavy
import com.example.ui.theme.UoGNavyDark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

private val sampledBitmapCache = ConcurrentHashMap<Pair<Int, Int>, ImageBitmap>()

@Composable
fun SampledDrawableImage(
    @DrawableRes resId: Int,
    contentDescription: String?,
    maxDimensionPx: Int,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
    placeholderColor: Color = UoGNavyDark
) {
    val context = LocalContext.current
    val cacheKey = resId to maxDimensionPx
    val imageBitmap by produceState<ImageBitmap?>(
        initialValue = sampledBitmapCache[cacheKey],
        key1 = resId,
        key2 = maxDimensionPx
    ) {
        if (value == null) {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val res = context.resources
                    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    res.openRawResource(resId).use { stream ->
                        BitmapFactory.decodeStream(stream, null, boundsOpts)
                    }
                    var sampleSize = 1
                    val outW = boundsOpts.outWidth
                    val outH = boundsOpts.outHeight
                    if (outW > 0 && outH > 0) {
                        while ((outW / sampleSize) > maxDimensionPx || (outH / sampleSize) > maxDimensionPx) {
                            sampleSize *= 2
                        }
                    }
                    val decodeOpts = BitmapFactory.Options().apply {
                        inSampleSize = sampleSize
                        inPreferredConfig = Bitmap.Config.RGB_565
                    }
                    res.openRawResource(resId).use { stream ->
                        BitmapFactory.decodeStream(stream, null, decodeOpts)?.asImageBitmap()
                    }
                }.getOrNull()
            }
            if (loaded != null) {
                sampledBitmapCache[cacheKey] = loaded
                value = loaded
            }
        }
    }

    val bitmap = imageBitmap
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    } else {
        Box(modifier = modifier.background(placeholderColor))
    }
}

@Composable
fun UoGHeroBannerCard(
    title: String,
    subtitle: String,
    badgeText: String,
    modifier: Modifier = Modifier,
    trailingContent: (@Composable () -> Unit)? = null
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(UoGNavy, UoGNavyDark, Color(0xFF15346D))
                )
            )
            .padding(20.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = UoGGold.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.border(1.dp, UoGGold.copy(alpha = 0.55f), RoundedCornerShape(50))
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelMedium,
                        color = UoGGoldLight,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
                if (trailingContent != null) {
                    trailingContent()
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
fun MetricStatCard(
    label: String,
    value: String,
    icon: ImageVector,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SentimentBadge(
    sentiment: SentimentLabel,
    isAmharic: Boolean,
    confidence: Double? = null
) {
    val (bg, fg, icon) = when (sentiment) {
        SentimentLabel.POSITIVE -> Triple(PositiveContainer, PositiveGreen, Icons.Filled.SentimentSatisfiedAlt)
        SentimentLabel.NEGATIVE -> Triple(NegativeContainer, NegativeCrimson, Icons.Filled.SentimentDissatisfied)
        SentimentLabel.NEUTRAL -> Triple(NeutralContainer, NeutralAmber, Icons.Filled.SentimentNeutral)
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(50)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(5.dp))
            val label = sentiment.label(isAmharic)
            val suffix = if (confidence != null && confidence > 0.0) " ${(confidence * 100).toInt()}%" else ""
            Text(
                text = "$label$suffix",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = fg
            )
        }
    }
}

@Composable
fun UrgencyChip(urgency: UrgencyLevel, isAmharic: Boolean) {
    val (bg, fg) = when (urgency) {
        UrgencyLevel.CRITICAL -> NegativeContainer to NegativeCrimson
        UrgencyLevel.HIGH -> Color(0xFFFFEDD5) to Color(0xFFC2410C)
        UrgencyLevel.MEDIUM -> NeutralContainer to NeutralAmber
        UrgencyLevel.LOW -> PositiveContainer to PositiveGreen
    }
    Surface(color = bg, shape = RoundedCornerShape(8.dp)) {
        Text(
            text = urgency.label(isAmharic),
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun SentimentDonutChart(
    positive: Int,
    negative: Int,
    neutral: Int,
    isAmharic: Boolean,
    modifier: Modifier = Modifier
) {
    val total = (positive + negative + neutral).coerceAtLeast(1)
    val hasData = (positive + negative + neutral) > 0

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Box(
            modifier = Modifier.size(132.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(120.dp)) {
                val stroke = Stroke(width = 22.dp.toPx(), cap = StrokeCap.Butt)
                val diameter = size.minDimension
                val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                val arcSize = Size(diameter, diameter)

                if (!hasData) {
                    drawArc(
                        color = Color(0xFFE2E8F0),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = stroke
                    )
                } else {
                    var startAngle = -90f
                    val slices = listOf(
                        positive to PositiveGreen,
                        neutral to NeutralAmber,
                        negative to NegativeCrimson
                    )
                    slices.forEach { (count, color) ->
                        if (count > 0) {
                            val sweep = (count.toFloat() / total.toFloat()) * 360f
                            drawArc(
                                color = color,
                                startAngle = startAngle,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = stroke
                            )
                            startAngle += sweep
                        }
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (hasData) "${positive + negative + neutral}" else "0",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isAmharic) "ጠቅላላ" else "Total",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ChartLegendItem(
                color = PositiveGreen,
                label = SentimentLabel.POSITIVE.label(isAmharic),
                count = positive,
                pct = if (hasData) (positive * 100) / total else 0
            )
            ChartLegendItem(
                color = NeutralAmber,
                label = SentimentLabel.NEUTRAL.label(isAmharic),
                count = neutral,
                pct = if (hasData) (neutral * 100) / total else 0
            )
            ChartLegendItem(
                color = NegativeCrimson,
                label = SentimentLabel.NEGATIVE.label(isAmharic),
                count = negative,
                pct = if (hasData) (negative * 100) / total else 0
            )
        }
    }
}

@Composable
private fun ChartLegendItem(color: Color, label: String, count: Int, pct: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "$label: $count ($pct%)",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun HorizontalBarBreakdownCard(
    title: String,
    items: Map<String, Int>,
    barColor: Color = MaterialTheme.colorScheme.primary,
    emptyText: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(12.dp))
            if (items.isEmpty()) {
                Text(
                    text = emptyText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val maxCount = (items.values.maxOrNull() ?: 1).coerceAtLeast(1)
                items.entries.sortedByDescending { it.value }.take(6).forEach { (label, count) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(0.45f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Box(
                            modifier = Modifier
                                .weight(0.42f)
                                .height(10.dp)
                                .clip(RoundedCornerShape(50))
                                .background(barColor.copy(alpha = 0.14f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction = (count.toFloat() / maxCount.toFloat()).coerceIn(0.08f, 1f))
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(barColor)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "$count",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(28.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DemoDataDisclaimerBanner(isAmharic: Boolean) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = if (isAmharic) {
                    "የናሙና መዋቅር እና መረጃ (Demo) ለማሳያ ብቻ የተዘጋጀ ነው። አስተዳዳሪዎች የዩኒቨርሲቲውን ትክክለኛ መዋቅር ማስተካከል ይችላሉ።"
                } else {
                    "Items tagged (Sample)/(Demo) are demonstration records. Administrators can configure real University of Gondar structures anytime."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

@Composable
fun AnonymousPrivacyNotice(isAmharic: Boolean) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = if (isAmharic) {
                    "ማንነትን ሳይገልጹ ሲያስገቡ የተማሪው ማንነት ከተቋሙ መረጃ ሙሉ በሙሉ ይለያል። መምህራንና አስተዳዳሪዎች ማን እንደላከው ማየት አይችሉም።"
                } else {
                    "Anonymous feedback permanently separates your identity from institutional records. Lecturers and administrators cannot view who submitted it."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}
