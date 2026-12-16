package com.example.ai

/**
 * Bilingual English & Amharic NLP preprocessing utilities.
 * Handles Ethiopic Unicode script detection (U+1200..U+137F),
 * Amharic homophone character normalization (ሀ/ሐ/ኀ, ሠ/ሰ, አ/ዐ, ጸ/ፀ),
 * and bilingual stop-word filtering for keyword and topic analysis.
 */
object BilingualNlpUtils {

    private val ETHIOPIC_CHAR_RANGE = '\u1200'..'\u137F'

    private val AMHARIC_HOMOPHONE_MAP = mapOf(
        // ha-family normalization -> ሀ series
        'ሐ' to 'ሀ', 'ሑ' to 'ሁ', 'ሒ' to 'ሂ', 'ሓ' to 'ሃ', 'ሔ' to 'ሄ', 'ሕ' to 'ህ', 'ሖ' to 'ሆ',
        'ኀ' to 'ሀ', 'ኁ' to 'ሁ', 'ኂ' to 'ሂ', 'ኃ' to 'ሃ', 'ኄ' to 'ሄ', 'ኅ' to 'ህ', 'ኆ' to 'ሆ',
        'ኻ' to 'ሀ',
        // se-family normalization -> ሰ series
        'ሠ' to 'ሰ', 'ሡ' to 'ሱ', 'ሢ' to 'ሲ', 'ሣ' to 'ሳ', 'ሤ' to 'ሴ', 'ሥ' to 'ስ', 'ሦ' to 'ሶ',
        // a-family normalization -> አ series
        'ዐ' to 'አ', 'ዑ' to 'ኡ', 'ዒ' to 'ኢ', 'ዓ' to 'ኣ', 'ዔ' to 'ኤ', 'ዕ' to 'እ', 'ዖ' to 'ኦ',
        // tse-family normalization -> ጸ series
        'ፀ' to 'ጸ', 'ፁ' to 'ጹ', 'ፂ' to 'ጺ', 'ፃ' to 'ጻ', 'ፄ' to 'ጼ', 'ፅ' to 'ጽ', 'ፆ' to 'ጾ'
    )

    private val STOP_WORDS = setOf(
        "the", "and", "is", "are", "was", "were", "in", "on", "at", "to", "for", "of", "with",
        "very", "this", "that", "it", "we", "our", "they", "have", "has", "not", "but", "be",
        "ነው", "ናቸው", "ውስጥ", "ላይ", "እና", "በጣም", "ግን", "ወደ", "ከ", "ለ", "የ", "በ", "ነበር"
    )

    fun detectLanguage(text: String): String {
        if (text.isBlank()) return "en"
        var ethiopicCount = 0
        var latinCount = 0
        for (ch in text) {
            when {
                ch in ETHIOPIC_CHAR_RANGE -> ethiopicCount++
                ch in 'a'..'z' || ch in 'A'..'Z' -> latinCount++
            }
        }
        return when {
            ethiopicCount > 0 && latinCount > ethiopicCount -> "mixed"
            ethiopicCount > 0 -> "am"
            else -> "en"
        }
    }

    fun normalizeAmharic(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            // Normalize Ethiopic punctuation (። ፣ ፤) to spaces for tokenization
            val mapped = AMHARIC_HOMOPHONE_MAP[ch] ?: when (ch) {
                '።', '፣', '፤', '፥', '፦', '፧', '፨' -> ' '
                else -> ch
            }
            sb.append(mapped)
        }
        return sb.toString().trim().replace(Regex("\\s+"), " ")
    }

    fun preprocessForNlp(text: String): String {
        val normalized = normalizeAmharic(text.lowercase())
        return normalized.replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun extractCandidateKeywords(text: String, maxKeywords: Int = 5): List<String> {
        val clean = preprocessForNlp(text)
        if (clean.isBlank()) return emptyList()
        return clean.split(" ")
            .filter { it.length >= 2 && it !in STOP_WORDS }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(maxKeywords)
            .map { it.key }
    }
}
