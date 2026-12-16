<?php
declare(strict_types=1);

function gemini_request(string $model, string $systemInstruction, string $prompt, array $responseSchema, int $maxTokens): array {
    $apiKey = env_val('GEMINI_API_KEY');
    if ($apiKey === '') {
        throw new RuntimeException('GEMINI_API_KEY is not configured in .env or server environment.');
    }

    $url = "https://generativelanguage.googleapis.com/v1beta/models/{$model}:generateContent";
    $payload = [
        'system_instruction' => [
            'parts' => [['text' => $systemInstruction]],
        ],
        'contents' => [[
            'role' => 'user',
            'parts' => [['text' => $prompt]],
        ]],
        'generationConfig' => [
            'responseMimeType' => 'application/json',
            'responseSchema' => $responseSchema,
            'maxOutputTokens' => $maxTokens,
            'temperature' => 0.2,
        ],
    ];

    $ch = curl_init($url);
    if ($ch === false) {
        throw new RuntimeException('Unable to initialize HTTP client for Gemini API.');
    }
    curl_setopt_array($ch, [
        CURLOPT_POST => true,
        CURLOPT_RETURNTRANSFER => true,
        CURLOPT_TIMEOUT => 30,
        CURLOPT_HTTPHEADER => [
            'Content-Type: application/json',
            'x-goog-api-key: ' . $apiKey,
        ],
        CURLOPT_POSTFIELDS => json_encode($payload, JSON_UNESCAPED_UNICODE),
    ]);

    $raw = curl_exec($ch);
    $status = (int)curl_getinfo($ch, CURLINFO_HTTP_CODE);
    $curlErr = curl_error($ch);
    curl_close($ch);

    if ($raw === false) {
        throw new RuntimeException('Gemini network request failed: ' . $curlErr, 503);
    }

    $decoded = json_decode($raw, true);
    if ($status < 200 || $status >= 300) {
        $errMsg = $decoded['error']['message'] ?? "Gemini API error (HTTP $status)";
        throw new RuntimeException($errMsg, $status);
    }

    $text = '';
    $parts = $decoded['candidates'][0]['content']['parts'] ?? [];
    foreach ($parts as $part) {
        $text .= (string)($part['text'] ?? '');
    }
    $parsed = json_decode(trim($text), true);
    if (!is_array($parsed)) {
        throw new RuntimeException('Gemini returned malformed JSON.');
    }
    return $parsed;
}

function gemini_call_with_fallback(string $prompt, array $schema, int $maxTokens): array {
    $systemPrompt = 'You are a bilingual English and Amharic (አማርኛ) NLP sentiment analysis and institutional '
        . 'decision-support engine for the University of Gondar, Ethiopia. '
        . 'Carefully interpret Amharic expressions and Ethiopian academic context. '
        . 'Base every finding strictly on the provided input text.';

    try {
        $res = gemini_request('gemini-2.5-flash', $systemPrompt, $prompt, $schema, $maxTokens);
        return ['data' => $res, 'model' => 'gemini-2.5-flash'];
    } catch (Throwable $e) {
        $code = (int)$e->getCode();
        if (in_array($code, [400, 401, 403], true) || str_contains($e->getMessage(), 'GEMINI_API_KEY')) {
            throw $e;
        }
        $res = gemini_request('gemini-2.5-flash-lite', $systemPrompt, $prompt, $schema, $maxTokens);
        return ['data' => $res, 'model' => 'gemini-2.5-flash-lite'];
    }
}

function analyze_feedback_with_gemini(string $subject, string $description, string $category, int $rating, string $uiLang): array {
    $hasEthiopic = preg_match('/[\x{1200}-\x{137F}]/u', "$subject $description") === 1;
    $hasLatin = preg_match('/[A-Za-z]/', "$subject $description") === 1;
    $hint = ($hasEthiopic && $hasLatin) ? 'mixed' : ($hasEthiopic ? 'am' : 'en');

    $schema = [
        'type' => 'OBJECT',
        'properties' => [
            'sentiment' => ['type' => 'STRING', 'enum' => ['POSITIVE', 'NEGATIVE', 'NEUTRAL']],
            'confidence' => ['type' => 'NUMBER'],
            'detectedLanguage' => ['type' => 'STRING', 'enum' => ['en', 'am', 'mixed']],
            'keywords' => ['type' => 'ARRAY', 'items' => ['type' => 'STRING']],
            'topic' => ['type' => 'STRING'],
            'urgency' => ['type' => 'STRING', 'enum' => ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL']],
            'summary' => ['type' => 'STRING'],
        ],
        'required' => ['sentiment', 'confidence', 'detectedLanguage', 'keywords', 'topic', 'urgency', 'summary'],
    ];

    $prompt = "Analyze this University of Gondar student feedback item:\n"
        . "Category: $category\nRating: $rating / 5\nDetected Script Hint: $hint\n"
        . "Preferred Output Language: $uiLang\nSubject: $subject\nDescription: $description";

    $outcome = gemini_call_with_fallback($prompt, $schema, 2048);
    $d = $outcome['data'];
    $keywords = is_array($d['keywords'] ?? null) ? implode(', ', array_slice($d['keywords'], 0, 5)) : '';

    return [
        'sentiment' => in_array($d['sentiment'] ?? '', ['POSITIVE', 'NEGATIVE', 'NEUTRAL'], true) ? $d['sentiment'] : 'NEUTRAL',
        'confidence' => max(0.0, min(1.0, (float)($d['confidence'] ?? 0.75))),
        'detectedLanguage' => (string)($d['detectedLanguage'] ?? $hint),
        'keywords' => substr($keywords, 0, 350),
        'topic' => substr((string)($d['topic'] ?? $category), 0, 150),
        'urgency' => in_array($d['urgency'] ?? '', ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'], true) ? $d['urgency'] : 'MEDIUM',
        'summary' => substr((string)($d['summary'] ?? $subject), 0, 650),
    ];
}

function generate_recommendations_with_gemini(array $feedbackRows, string $scopeLabel, string $uiLang): array {
    $schema = [
        'type' => 'OBJECT',
        'properties' => [
            'recommendations' => [
                'type' => 'ARRAY',
                'items' => [
                    'type' => 'OBJECT',
                    'properties' => [
                        'problemSummary' => ['type' => 'STRING'],
                        'aiFindings' => ['type' => 'STRING'],
                        'recommendationText' => ['type' => 'STRING'],
                        'priority' => ['type' => 'STRING', 'enum' => ['CRITICAL', 'HIGH', 'MEDIUM', 'LOW']],
                        'category' => ['type' => 'STRING'],
                        'departmentName' => ['type' => 'STRING'],
                        'evidenceCount' => ['type' => 'INTEGER'],
                    ],
                    'required' => ['problemSummary', 'aiFindings', 'recommendationText', 'priority', 'category', 'departmentName', 'evidenceCount'],
                ],
            ],
        ],
        'required' => ['recommendations'],
    ];

    $lines = [];
    foreach (array_slice($feedbackRows, 0, 35) as $idx => $row) {
        $num = $idx + 1;
        $lines[] = "$num. [Dept: {$row['department_name']}] [Cat: {$row['category']}] [Sentiment: {$row['sentiment']}] [Rating: {$row['rating']}/5] Subject: {$row['subject']} | Detail: " . substr((string)$row['description'], 0, 220);
    }

    $langLabel = $uiLang === 'am' ? 'Amharic (አማርኛ)' : 'English';
    $prompt = "Analyze the following University of Gondar student feedback entries for scope: $scopeLabel.\n"
        . "Generate 1 to 4 evidence-based management recommendations strictly grounded in these records.\n"
        . "Write problemSummary, aiFindings, and recommendationText in $langLabel.\n\n"
        . implode("\n", $lines);

    $outcome = gemini_call_with_fallback($prompt, $schema, 4096);
    return is_array($outcome['data']['recommendations'] ?? null) ? $outcome['data']['recommendations'] : [];
}

function ask_feedback_ai(string $question, array $feedbackRows, array $mlBundle, string $uiLang): array {
    $cleanQ = trim($question);
    if (mb_strlen($cleanQ) < 3) {
        throw new InvalidArgumentException('Question must be at least 3 characters.');
    }
    if (empty($feedbackRows)) {
        throw new RuntimeException('No feedback records available to ground the AI assistant.');
    }

    $schema = [
        'type' => 'OBJECT',
        'properties' => [
            'answer' => ['type' => 'STRING'],
            'citedTopics' => ['type' => 'ARRAY', 'items' => ['type' => 'STRING']],
            'recommendedNextStep' => ['type' => 'STRING'],
        ],
        'required' => ['answer', 'citedTopics', 'recommendedNextStep'],
    ];

    $mlLines = [];
    $agreementPct = (int)round(((float)($mlBundle['stats']['agreementWithAi'] ?? 1.0)) * 100);
    $mlLines[] = 'Records: ' . count($feedbackRows) . " | Naive Bayes Agreement: {$agreementPct}%";
    foreach (array_slice($mlBundle['forecasts'] ?? [], 0, 6) as $f) {
        $mlLines[] = "- {$f['department']}: avg " . number_format((float)$f['currentAvgRating'], 2)
            . '/5, predicted next ' . number_format((float)$f['predictedNextRating'], 2)
            . "/5, trend={$f['trend']}, risk={$f['riskScore']}/100";
    }
    foreach (array_slice($mlBundle['clusters'] ?? [], 0, 5) as $c) {
        $kws = implode(', ', $c['topKeywords'] ?? []);
        $mlLines[] = "- Cluster {$c['label']}: {$c['itemCount']} items ({$c['negativeCount']} negative; keywords: $kws)";
    }

    $fbLines = [];
    foreach (array_slice($feedbackRows, 0, 30) as $idx => $row) {
        $num = $idx + 1;
        $fbLines[] = "$num. [Dept: {$row['department_name']}] [Cat: {$row['category']}] [Sentiment: {$row['sentiment']}] [Rating: {$row['rating']}/5] Subject: {$row['subject']} | Detail: " . substr((string)$row['description'], 0, 180);
    }

    $langLabel = $uiLang === 'am' ? 'Amharic (አማርኛ)' : 'English';
    $prompt = "Answer this University of Gondar staff/leadership question in $langLabel.\n"
        . "Ground your answer strictly in the ML forecasts and feedback records below.\n\n"
        . "Question: $cleanQ\n\n"
        . "=== ML ANALYTICS SUMMARY ===\n" . implode("\n", $mlLines) . "\n\n"
        . "=== FEEDBACK RECORDS (SAMPLE) ===\n" . implode("\n", $fbLines);

    $outcome = gemini_call_with_fallback($prompt, $schema, 2048);
    $d = $outcome['data'];
    return [
        'answer' => (string)($d['answer'] ?? ''),
        'citedTopics' => is_array($d['citedTopics'] ?? null) ? $d['citedTopics'] : [],
        'recommendedNextStep' => (string)($d['recommendedNextStep'] ?? ''),
        'model' => $outcome['model'],
        'groundedCount' => min(30, count($feedbackRows)),
    ];
}
