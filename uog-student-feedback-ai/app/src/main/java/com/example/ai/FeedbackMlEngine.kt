package com.example.ai

import com.example.model.FeedbackEntry
import com.example.model.SentimentLabel
import com.example.model.UrgencyLevel
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt

data class MlPredictionResult(
    val sentiment: SentimentLabel,
    val confidence: Double,
    val probabilities: Map<SentimentLabel, Double>,
    val urgencyHint: UrgencyLevel,
    val topSignals: List<String>,
    val detectedLanguage: String
)

data class MlTopicCluster(
    val clusterId: String,
    val label: String,
    val topKeywords: List<String>,
    val itemCount: Int,
    val negativeCount: Int,
    val averageRating: Double,
    val departments: List<String>,
    val sampleSubjects: List<String>
) {
    val negativeRatio: Double
        get() = if (itemCount == 0) 0.0 else negativeCount.toDouble() / itemCount.toDouble()
}

enum class DepartmentTrend(val enLabel: String, val amLabel: String) {
    IMPROVING("Improving", "በመሻሻል ላይ"),
    STABLE("Stable", "የተረጋጋ"),
    DECLINING("At Risk / Declining", "ስጋት / በመቀነስ ላይ");

    fun label(isAmharic: Boolean): String = if (isAmharic) amLabel else enLabel
}

data class MlDepartmentForecast(
    val departmentName: String,
    val sampleCount: Int,
    val currentAvgRating: Double,
    val predictedNextRating: Double,
    val slope: Double,
    val negativeRate: Double,
    val trend: DepartmentTrend,
    val negativeSpikeDetected: Boolean,
    val riskScore: Int
)

data class MlModelStats(
    val seedSamples: Int,
    val learnedDbSamples: Int,
    val vocabularySize: Int,
    val agreementWithAi: Double
)

data class MlAnalyticsBundle(
    val model: FeedbackNaiveBayesModel,
    val stats: MlModelStats,
    val clusters: List<MlTopicCluster>,
    val forecasts: List<MlDepartmentForecast>
)

private data class SeedExample(
    val text: String,
    val rating: Int,
    val label: SentimentLabel
)

class FeedbackNaiveBayesModel internal constructor(
    private val classDocCounts: Map<SentimentLabel, Int>,
    private val classTokenTotals: Map<SentimentLabel, Int>,
    private val tokenCounts: Map<SentimentLabel, Map<String, Int>>,
    private val vocabulary: Set<String>
) {
    val vocabularySize: Int get() = vocabulary.size

    fun predict(text: String, rating: Int? = null): MlPredictionResult {
        val detectedLang = BilingualNlpUtils.detectLanguage(text)
        val tokens = FeedbackMlEngine.extractMlTokens(text, rating)
        val totalDocs = classDocCounts.values.sum().coerceAtLeast(1).toDouble()
        val vocabSize = vocabulary.size.coerceAtLeast(1).toDouble()
        val alpha = 1.0

        val logScores = LinkedHashMap<SentimentLabel, Double>()
        val tokenEvidence = LinkedHashMap<SentimentLabel, MutableList<Pair<String, Double>>>()

        SentimentLabel.entries.forEach { label ->
            val docCount = (classDocCounts[label] ?: 0).coerceAtLeast(1).toDouble()
            var logProb = ln(docCount / totalDocs)
            val totalTok = (classTokenTotals[label] ?: 0).toDouble()
            val classMap = tokenCounts[label].orEmpty()
            val evidenceList = mutableListOf<Pair<String, Double>>()

            for (tok in tokens) {
                val count = (classMap[tok] ?: 0).toDouble()
                val condLogProb = ln((count + alpha) / (totalTok + alpha * vocabSize))
                logProb += condLogProb
                if (!tok.startsWith("__") && count > 0.0) {
                    evidenceList.add(tok to condLogProb)
                }
            }
            logScores[label] = logProb
            tokenEvidence[label] = evidenceList
        }

        val maxLog = logScores.values.maxOrNull() ?: 0.0
        val expScores = logScores.mapValues { (_, v) -> exp((v - maxLog).coerceIn(-50.0, 0.0)) }
        val sumExp = expScores.values.sum().coerceAtLeast(1e-12)
        val probs = expScores.mapValues { (_, v) -> (v / sumExp).coerceIn(0.0, 1.0) }

        val bestEntry = probs.maxByOrNull { it.value }
        val predictedSentiment = bestEntry?.key ?: SentimentLabel.NEUTRAL
        val confidence = bestEntry?.value ?: 0.34

        val urgency = estimateUrgency(text, predictedSentiment, confidence, rating)
        val topSignals = tokenEvidence[predictedSentiment]
            .orEmpty()
            .distinctBy { it.first }
            .sortedByDescending { it.second }
            .take(4)
            .map { it.first }
            .ifEmpty { BilingualNlpUtils.extractCandidateKeywords(text, 4) }

        return MlPredictionResult(
            sentiment = predictedSentiment,
            confidence = confidence,
            probabilities = probs,
            urgencyHint = urgency,
            topSignals = topSignals,
            detectedLanguage = detectedLang
        )
    }

    private fun estimateUrgency(
        text: String,
        sentiment: SentimentLabel,
        confidence: Double,
        rating: Int?
    ): UrgencyLevel {
        val norm = BilingualNlpUtils.preprocessForNlp(text)
        val hasCriticalTerm = CRITICAL_KEYWORDS.any { norm.contains(it) }
        if (hasCriticalTerm && sentiment == SentimentLabel.NEGATIVE) return UrgencyLevel.CRITICAL
        if ((rating != null && rating <= 1) || (sentiment == SentimentLabel.NEGATIVE && confidence >= 0.80)) {
            return UrgencyLevel.HIGH
        }
        if (sentiment == SentimentLabel.NEGATIVE || (rating != null && rating <= 2)) {
            return UrgencyLevel.MEDIUM
        }
        return UrgencyLevel.LOW
    }

    companion object {
        private val CRITICAL_KEYWORDS = setOf(
            "outage", "broken", "unsafe", "emergency", "harassment", "no water", "no power",
            "crash", "unreachable", "failed", "corrupt", "threat", "food poisoning",
            "ተቋርጧል", "ተበላሽቷል", "አደጋ", "ውሃ የለም", "መብራት የለም"
        )
    }
}

object FeedbackMlEngine {

    private val ML_STOP_WORDS = setOf(
        "the", "and", "is", "are", "was", "were", "in", "on", "at", "to", "for", "of", "with",
        "very", "this", "that", "it", "we", "our", "they", "have", "has", "be", "my", "a", "an",
        "ነው", "ናቸው", "ውስጥ", "ላይ", "እና", "በጣም", "ግን", "ወደ", "ከ", "ለ", "የ", "በ", "ነበር"
    )

    // Curated bilingual English + Amharic seed examples for University of Gondar academic domains
    private val SEED_CORPUS = listOf(
        SeedExample("excellent teaching supportive lecturer clear explanation helpful materials", 5, SentimentLabel.POSITIVE),
        SeedExample("library quiet clean fast wifi internet works great helpful staff", 5, SentimentLabel.POSITIVE),
        SeedExample("modern laboratory equipment working well practical session very useful", 5, SentimentLabel.POSITIVE),
        SeedExample("registrar service fast efficient polite advising supportive", 4, SentimentLabel.POSITIVE),
        SeedExample("መምህሩ በጣም ጥሩ እና ግልጽ ማብራሪያ ይሰጣሉ በጣም እናመሰግናለን", 5, SentimentLabel.POSITIVE),
        SeedExample("የቤተ መጻሕፍት አገልግሎት ንጹህ እና ጸጥ ያለ ነው ኢንተርኔቱም በጥሩ ሁኔታ ይሰራል", 5, SentimentLabel.POSITIVE),
        SeedExample("ላቦራቶሪ መሳሪያዎች በደንብ ይሰራሉ የተግባር ትምህርቱ ጠቃሚ ነው", 4, SentimentLabel.POSITIVE),
        SeedExample("ካፊቴሪያ ምግብ ንጹህ እና አገልግሎቱ ፈጣን ነው", 4, SentimentLabel.POSITIVE),

        SeedExample("internet wifi not available slow connection keeps disconnecting outage", 1, SentimentLabel.NEGATIVE),
        SeedExample("laboratory computers broken damaged outdated lack equipment", 1, SentimentLabel.NEGATIVE),
        SeedExample("dormitory water outage electricity problem dirty crowded poor sanitation", 1, SentimentLabel.NEGATIVE),
        SeedExample("cafeteria poor hygiene delay long queue cold food complaint", 2, SentimentLabel.NEGATIVE),
        SeedExample("unfair grading late feedback absent lecturer disorganized exam schedule", 1, SentimentLabel.NEGATIVE),
        SeedExample("registrar delay missing grades unhelpful rude service frustrating", 2, SentimentLabel.NEGATIVE),
        SeedExample("ኢንተርኔት እና ዋይፋይ አይሰራም በጣም ቀርፋፋ ነው ተቋርጧል", 1, SentimentLabel.NEGATIVE),
        SeedExample("በዶርም ውስጥ ውሃ እና መብራት የለም ንጽህናውም በጣም ዝቅተኛ ነው", 1, SentimentLabel.NEGATIVE),
        SeedExample("የላቦራቶሪ ኮምፒውተሮች ተበላሽተዋል በቂ መሳሪያ የለም", 2, SentimentLabel.NEGATIVE),
        SeedExample("የፈተና ውጤት ዘግይቷል እና ግልጽ አይደለም ቅሬታ አለን", 2, SentimentLabel.NEGATIVE),

        SeedExample("schedule update posted on notice board standard classroom session", 3, SentimentLabel.NEUTRAL),
        SeedExample("requesting additional textbook copies for next semester course", 3, SentimentLabel.NEUTRAL),
        SeedExample("ordinary registration process completed as announced average experience", 3, SentimentLabel.NEUTRAL),
        SeedExample("መደበኛ የክፍል መርሃ ግብር ማስታወቂያ ተለጥፏል ተጨማሪ መጽሐፍ ይጠየቃል", 3, SentimentLabel.NEUTRAL),
        SeedExample("የሴሚስተር ምዝገባ በተለመደው ሰዓት ተካሂዷል መካከለኛ አገልግሎት", 3, SentimentLabel.NEUTRAL)
    )

    val baseModel: FeedbackNaiveBayesModel by lazy { trainNaiveBayes(emptyList()) }

    internal fun extractMlTokens(text: String, rating: Int? = null): List<String> {
        val clean = BilingualNlpUtils.preprocessForNlp(text)
        val unigrams = if (clean.isBlank()) {
            emptyList()
        } else {
            clean.split(" ")
                .filter { it.length >= 2 && it !in ML_STOP_WORDS }
        }

        val tokens = mutableListOf<String>()
        tokens.addAll(unigrams)
        for (i in 0 until (unigrams.size - 1)) {
            tokens.add("${unigrams[i]}_${unigrams[i + 1]}")
        }
        if (rating != null) {
            when {
                rating <= 2 -> tokens.add("__rating_low__")
                rating == 3 -> tokens.add("__rating_mid__")
                rating >= 4 -> tokens.add("__rating_high__")
            }
        }
        return tokens
    }

    fun trainNaiveBayes(entries: List<FeedbackEntry>): FeedbackNaiveBayesModel {
        val classDocs = SentimentLabel.entries.associateWith { 0 }.toMutableMap()
        val classTokenTotals = SentimentLabel.entries.associateWith { 0 }.toMutableMap()
        val tokenCounts = SentimentLabel.entries.associateWith { mutableMapOf<String, Int>() }.toMutableMap()
        val vocab = mutableSetOf<String>()

        fun addSample(text: String, rating: Int?, label: SentimentLabel, weight: Int) {
            classDocs[label] = (classDocs[label] ?: 0) + weight
            val tokMap = tokenCounts.getValue(label)
            val tokens = extractMlTokens(text, rating)
            for (tok in tokens) {
                vocab.add(tok)
                tokMap[tok] = (tokMap[tok] ?: 0) + weight
                classTokenTotals[label] = (classTokenTotals[label] ?: 0) + weight
            }
        }

        SEED_CORPUS.forEach { seed ->
            addSample(seed.text, seed.rating, seed.label, weight = 1)
        }

        entries.forEach { entry ->
            val combined = "${entry.subject} ${entry.description} ${entry.keywords} ${entry.topic}".trim()
            if (combined.isNotBlank()) {
                addSample(combined, entry.rating, entry.parsedSentiment, weight = 2)
            }
        }

        return FeedbackNaiveBayesModel(
            classDocCounts = classDocs,
            classTokenTotals = classTokenTotals,
            tokenCounts = tokenCounts,
            vocabulary = vocab
        )
    }

    fun analyzeInstitutionalBundle(entries: List<FeedbackEntry>): MlAnalyticsBundle {
        val model = trainNaiveBayes(entries)
        val agreement = if (entries.isEmpty()) {
            1.0
        } else {
            val matches = entries.count { entry ->
                val pred = model.predict("${entry.subject} ${entry.description}", entry.rating)
                pred.sentiment == entry.parsedSentiment
            }
            matches.toDouble() / entries.size.toDouble()
        }

        val clusters = clusterFeedbackTopics(entries)
        val forecasts = forecastDepartments(entries)
        val stats = MlModelStats(
            seedSamples = SEED_CORPUS.size,
            learnedDbSamples = entries.size,
            vocabularySize = model.vocabularySize,
            agreementWithAi = agreement
        )
        return MlAnalyticsBundle(
            model = model,
            stats = stats,
            clusters = clusters,
            forecasts = forecasts
        )
    }

    fun clusterFeedbackTopics(
        entries: List<FeedbackEntry>,
        similarityThreshold: Double = 0.18,
        maxClusters: Int = 6
    ): List<MlTopicCluster> {
        if (entries.isEmpty()) return emptyList()

        val tokenized = entries.map { entry ->
            val raw = "${entry.subject} ${entry.description} ${entry.topic} ${entry.category}"
            val clean = BilingualNlpUtils.preprocessForNlp(raw)
            val terms = if (clean.isBlank()) {
                emptyList()
            } else {
                clean.split(" ").filter { it.length >= 2 && it !in ML_STOP_WORDS }
            }
            entry to terms
        }

        val docFreq = mutableMapOf<String, Int>()
        tokenized.forEach { (_, terms) ->
            terms.toSet().forEach { term ->
                docFreq[term] = (docFreq[term] ?: 0) + 1
            }
        }

        val nDocs = tokenized.size.toDouble()
        val vectors = tokenized.map { (entry, terms) ->
            val tf = terms.groupingBy { it }.eachCount()
            val vec = mutableMapOf<String, Double>()
            var normSq = 0.0
            tf.forEach { (term, count) ->
                val idf = ln((nDocs + 1.0) / ((docFreq[term] ?: 0) + 1.0)) + 1.0
                val weight = count.toDouble() * idf
                vec[term] = weight
                normSq += weight * weight
            }
            val norm = sqrt(normSq).coerceAtLeast(1e-9)
            vec.keys.forEach { k -> vec[k] = vec.getValue(k) / norm }
            entry to vec
        }

        data class MutableCluster(
            val centroid: MutableMap<String, Double>,
            val members: MutableList<FeedbackEntry>,
            val termWeights: MutableMap<String, Double>
        )

        val clusters = mutableListOf<MutableCluster>()

        // Prioritize negative & recent items as seeds so critical recurring issues surface cleanly
        val ordered = vectors.sortedByDescending { (entry, _) ->
            (if (entry.parsedSentiment == SentimentLabel.NEGATIVE) 10 else 0) + (6 - entry.rating)
        }

        for ((entry, vec) in ordered) {
            var bestCluster: MutableCluster? = null
            var bestSim = -1.0

            for (c in clusters) {
                val sim = cosineSimilarity(vec, c.centroid)
                if (sim > bestSim) {
                    bestSim = sim
                    bestCluster = c
                }
            }

            if (bestCluster != null && bestSim >= similarityThreshold) {
                bestCluster.members.add(entry)
                vec.forEach { (k, w) ->
                    bestCluster.termWeights[k] = (bestCluster.termWeights[k] ?: 0.0) + w
                }
                // Re-normalize centroid
                val count = bestCluster.members.size.toDouble()
                val newCentroid = mutableMapOf<String, Double>()
                var normSq = 0.0
                bestCluster.termWeights.forEach { (k, sumW) ->
                    val avg = sumW / count
                    newCentroid[k] = avg
                    normSq += avg * avg
                }
                val norm = sqrt(normSq).coerceAtLeast(1e-9)
                bestCluster.centroid.clear()
                newCentroid.forEach { (k, v) -> bestCluster.centroid[k] = v / norm }
            } else {
                clusters.add(
                    MutableCluster(
                        centroid = vec.toMutableMap(),
                        members = mutableListOf(entry),
                        termWeights = vec.toMutableMap()
                    )
                )
            }
        }

        return clusters
            .sortedWith(
                compareByDescending<MutableCluster> { c ->
                    c.members.count { it.parsedSentiment == SentimentLabel.NEGATIVE } * 2 + c.members.size
                }
            )
            .take(maxClusters)
            .mapIndexed { idx, c ->
                val topKeys = c.termWeights.entries
                    .sortedByDescending { it.value }
                    .take(4)
                    .map { it.key }
                val dominantTopic = c.members
                    .mapNotNull { it.topic.takeIf(String::isNotBlank) ?: it.category.takeIf(String::isNotBlank) }
                    .groupingBy { it }
                    .eachCount()
                    .maxByOrNull { it.value }
                    ?.key
                    ?: topKeys.firstOrNull()?.replaceFirstChar(Char::uppercase)
                    ?: "Campus Feedback"
                val negCount = c.members.count { it.parsedSentiment == SentimentLabel.NEGATIVE }
                val avgRating = c.members.map { it.rating }.average()
                val depts = c.members.mapNotNull { it.departmentName.takeIf(String::isNotBlank) }.distinct().take(3)
                val subjects = c.members.mapNotNull { it.subject.takeIf(String::isNotBlank) }.distinct().take(3)

                MlTopicCluster(
                    clusterId = "cluster_${idx + 1}",
                    label = dominantTopic,
                    topKeywords = topKeys,
                    itemCount = c.members.size,
                    negativeCount = negCount,
                    averageRating = avgRating,
                    departments = depts,
                    sampleSubjects = subjects
                )
            }
    }

    fun forecastDepartments(entries: List<FeedbackEntry>): List<MlDepartmentForecast> {
        if (entries.isEmpty()) return emptyList()

        return entries
            .groupBy { it.departmentName.ifBlank { "General Academic Unit" } }
            .map { (dept, deptEntries) ->
                val ordered = deptEntries.sortedBy { it.createdAtEpochSeconds }
                val n = ordered.size
                val avgRating = ordered.map { it.rating }.average()
                val negRate = ordered.count { it.parsedSentiment == SentimentLabel.NEGATIVE }.toDouble() / n.toDouble()

                // Weighted linear regression over chronological observations
                val slope: Double
                val predictedNext: Double
                if (n < 2) {
                    slope = 0.0
                    predictedNext = avgRating
                } else {
                    var sumW = 0.0
                    var sumWX = 0.0
                    var sumWY = 0.0
                    var sumWXX = 0.0
                    var sumWXY = 0.0

                    ordered.forEachIndexed { idx, item ->
                        val x = idx.toDouble()
                        val y = item.rating.toDouble()
                        val w = 1.0 + (idx.toDouble() / n.toDouble()) // Higher weight on more recent feedback
                        sumW += w
                        sumWX += w * x
                        sumWY += w * y
                        sumWXX += w * x * x
                        sumWXY += w * x * y
                    }

                    val denom = (sumW * sumWXX) - (sumWX * sumWX)
                    slope = if (abs(denom) < 1e-9) 0.0 else ((sumW * sumWXY) - (sumWX * sumWY)) / denom
                    val intercept = (sumWY - slope * sumWX) / sumW.coerceAtLeast(1e-9)
                    predictedNext = (slope * n.toDouble() + intercept).coerceIn(1.0, 5.0)
                }

                // Anomaly / negative spike check on recent half vs overall
                val recentSlice = if (n >= 4) ordered.takeLast((n / 2).coerceAtLeast(2)) else ordered
                val recentNegRate = recentSlice.count { it.parsedSentiment == SentimentLabel.NEGATIVE }.toDouble() / recentSlice.size.toDouble()
                val spike = (recentNegRate >= 0.65 && recentSlice.size >= 2) || (slope <= -0.35 && n >= 3)

                val trend = when {
                    slope >= 0.15 -> DepartmentTrend.IMPROVING
                    slope <= -0.15 || (predictedNext < 2.75 && negRate >= 0.5) -> DepartmentTrend.DECLINING
                    else -> DepartmentTrend.STABLE
                }

                val riskScore = (
                    (negRate * 45.0) +
                        (((5.0 - predictedNext) / 4.0) * 35.0) +
                        (if (slope < 0) (-slope * 15.0).coerceAtMost(20.0) else 0.0) +
                        (if (spike) 10.0 else 0.0)
                    ).toInt().coerceIn(0, 100)

                MlDepartmentForecast(
                    departmentName = dept,
                    sampleCount = n,
                    currentAvgRating = avgRating,
                    predictedNextRating = predictedNext,
                    slope = slope,
                    negativeRate = negRate,
                    trend = trend,
                    negativeSpikeDetected = spike,
                    riskScore = riskScore
                )
            }
            .sortedByDescending { it.riskScore }
    }

    private fun cosineSimilarity(a: Map<String, Double>, b: Map<String, Double>): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val (smaller, larger) = if (a.size <= b.size) a to b else b to a
        var dot = 0.0
        for ((key, weight) in smaller) {
            val other = larger[key]
            if (other != null) {
                dot += weight * other
            }
        }
        return dot
    }
}
