<?php
declare(strict_types=1);

function ml_detect_language(string $text): string {
    if (trim($text) === '') {
        return 'en';
    }
    preg_match_all('/[\x{1200}-\x{137F}]/u', $text, $ethMatches);
    preg_match_all('/[A-Za-z]/', $text, $latMatches);
    $eth = count($ethMatches[0]);
    $lat = count($latMatches[0]);
    if ($eth > 0 && $lat > $eth) {
        return 'mixed';
    }
    if ($eth > 0) {
        return 'am';
    }
    return 'en';
}

function ml_normalize_amharic(string $text): string {
    static $map = [
        'ሐ' => 'ሀ', 'ሑ' => 'ሁ', 'ሒ' => 'ሂ', 'ሓ' => 'ሃ', 'ሔ' => 'ሄ', 'ሕ' => 'ህ', 'ሖ' => 'ሆ',
        'ኀ' => 'ሀ', 'ኁ' => 'ሁ', 'ኂ' => 'ሂ', 'ኃ' => 'ሃ', 'ኄ' => 'ሄ', 'ኅ' => 'ህ', 'ኆ' => 'ሆ',
        'ኻ' => 'ሀ',
        'ሠ' => 'ሰ', 'ሡ' => 'ሱ', 'ሢ' => 'ሲ', 'ሣ' => 'ሳ', 'ሤ' => 'ሴ', 'ሥ' => 'ስ', 'ሦ' => 'ሶ',
        'ዐ' => 'አ', 'ዑ' => 'ኡ', 'ዒ' => 'ኢ', 'ዓ' => 'ኣ', 'ዔ' => 'ኤ', 'ዕ' => 'እ', 'ዖ' => 'ኦ',
        'ፀ' => 'ጸ', 'ፁ' => 'ጹ', 'ፂ' => 'ጺ', 'ፃ' => 'ጻ', 'ፄ' => 'ጼ', 'ፅ' => 'ጽ', 'ፆ' => 'ጾ',
        '።' => ' ', '፣' => ' ', '፤' => ' ', '፥' => ' ', '፦' => ' ', '፧' => ' ', '፨' => ' ',
    ];
    return trim(preg_replace('/\s+/u', ' ', strtr($text, $map)) ?? $text);
}

function ml_extract_tokens(string $text, ?int $rating = null, bool $includeBigrams = true): array {
    static $stopWords = [
        'the' => true, 'and' => true, 'is' => true, 'are' => true, 'was' => true, 'were' => true,
        'in' => true, 'on' => true, 'at' => true, 'to' => true, 'for' => true, 'of' => true,
        'with' => true, 'very' => true, 'this' => true, 'that' => true, 'it' => true, 'we' => true,
        'our' => true, 'they' => true, 'have' => true, 'has' => true, 'be' => true, 'my' => true,
        'ነው' => true, 'ናቸው' => true, 'ውስጥ' => true, 'ላይ' => true, 'እና' => true, 'በጣም' => true,
        'ግን' => true, 'ወደ' => true, 'ከ' => true, 'ለ' => true, 'የ' => true, 'በ' => true, 'ነበር' => true,
    ];

    $clean = ml_normalize_amharic(mb_strtolower($text, 'UTF-8'));
    $clean = preg_replace('/[^\p{L}\p{N}\s]/u', ' ', $clean) ?? $clean;
    $clean = trim(preg_replace('/\s+/u', ' ', $clean) ?? $clean);

    $unigrams = [];
    if ($clean !== '') {
        foreach (explode(' ', $clean) as $w) {
            if (mb_strlen($w, 'UTF-8') >= 2 && !isset($stopWords[$w])) {
                $unigrams[] = $w;
            }
        }
    }

    $tokens = $unigrams;
    if ($includeBigrams) {
        $n = count($unigrams);
        for ($i = 0; $i < $n - 1; $i++) {
            $tokens[] = $unigrams[$i] . '_' . $unigrams[$i + 1];
        }
    }
    if ($rating !== null) {
        if ($rating <= 2) {
            $tokens[] = '__rating_low__';
        } elseif ($rating === 3) {
            $tokens[] = '__rating_mid__';
        } else {
            $tokens[] = '__rating_high__';
        }
    }
    return $tokens;
}

class FeedbackNaiveBayes {
    /** @var array<string, int> */
    private array $classDocs = ['POSITIVE' => 0, 'NEGATIVE' => 0, 'NEUTRAL' => 0];
    /** @var array<string, int> */
    private array $classTokenTotals = ['POSITIVE' => 0, 'NEGATIVE' => 0, 'NEUTRAL' => 0];
    /** @var array<string, array<string, int>> */
    private array $tokenCounts = ['POSITIVE' => [], 'NEGATIVE' => [], 'NEUTRAL' => []];
    /** @var array<string, bool> */
    private array $vocab = [];
    private int $seedCount = 0;
    private int $dbCount = 0;

    public static function seedCorpus(): array {
        return [
            ['excellent teaching supportive lecturer clear explanation helpful materials', 5, 'POSITIVE'],
            ['library quiet clean fast wifi internet works great helpful staff', 5, 'POSITIVE'],
            ['modern laboratory equipment working well practical session very useful', 5, 'POSITIVE'],
            ['registrar service fast efficient polite advising supportive', 4, 'POSITIVE'],
            ['መምህሩ በጣም ጥሩ እና ግልጽ ማብራሪያ ይሰጣሉ በጣም እናመሰግናለን', 5, 'POSITIVE'],
            ['የቤተ መጻሕፍት አገልግሎት ንጹህ እና ጸጥ ያለ ነው ኢንተርኔቱም በጥሩ ሁኔታ ይሰራል', 5, 'POSITIVE'],
            ['ላቦራቶሪ መሳሪያዎች በደንብ ይሰራሉ የተግባር ትምህርቱ ጠቃሚ ነው', 4, 'POSITIVE'],
            ['ካፊቴሪያ ምግብ ንጹህ እና አገልግሎቱ ፈጣን ነው', 4, 'POSITIVE'],

            ['internet wifi not available slow connection keeps disconnecting outage', 1, 'NEGATIVE'],
            ['laboratory computers broken damaged outdated lack equipment', 1, 'NEGATIVE'],
            ['dormitory water outage electricity problem dirty crowded poor sanitation', 1, 'NEGATIVE'],
            ['cafeteria poor hygiene delay long queue cold food complaint', 2, 'NEGATIVE'],
            ['unfair grading late feedback absent lecturer disorganized exam schedule', 1, 'NEGATIVE'],
            ['registrar delay missing grades unhelpful rude service frustrating', 2, 'NEGATIVE'],
            ['ኢንተርኔት እና ዋይፋይ አይሰራም በጣም ቀርፋፋ ነው ተቋርጧል', 1, 'NEGATIVE'],
            ['በዶርም ውስጥ ውሃ እና መብራት የለም ንጽህናውም በጣም ዝቅተኛ ነው', 1, 'NEGATIVE'],
            ['የላቦራቶሪ ኮምፒውተሮች ተበላሽተዋል በቂ መሳሪያ የለም', 2, 'NEGATIVE'],
            ['የፈተና ውጤት ዘግይቷል እና ግልጽ አይደለም ቅሬታ አለን', 2, 'NEGATIVE'],

            ['schedule update posted on notice board standard classroom session', 3, 'NEUTRAL'],
            ['requesting additional textbook copies for next semester course', 3, 'NEUTRAL'],
            ['ordinary registration process completed as announced average experience', 3, 'NEUTRAL'],
            ['መደበኛ የክፍል መርሃ ግብር ማስታወቂያ ተለጥፏል ተጨማሪ መጽሐፍ ይጠየቃል', 3, 'NEUTRAL'],
            ['የሴሚስተር ምዝገባ በተለመደው ሰዓት ተካሂዷል መካከለኛ አገልግሎት', 3, 'NEUTRAL'],
        ];
    }

    public function train(array $feedbackRows): void {
        foreach (self::seedCorpus() as [$text, $rating, $label]) {
            $this->addSample($text, $rating, $label, 1);
            $this->seedCount++;
        }
        foreach ($feedbackRows as $row) {
            $label = strtoupper((string)($row['sentiment'] ?? 'NEUTRAL'));
            if (!isset($this->classDocs[$label])) {
                continue;
            }
            $text = trim(
                (string)($row['subject'] ?? '') . ' ' .
                (string)($row['description'] ?? '') . ' ' .
                (string)($row['keywords'] ?? '') . ' ' .
                (string)($row['topic'] ?? '')
            );
            if ($text !== '') {
                $rating = isset($row['rating']) ? (int)$row['rating'] : null;
                $this->addSample($text, $rating, $label, 2);
                $this->dbCount++;
            }
        }
    }

    private function addSample(string $text, ?int $rating, string $label, int $weight): void {
        $this->classDocs[$label] += $weight;
        foreach (ml_extract_tokens($text, $rating, true) as $tok) {
            $this->vocab[$tok] = true;
            $this->tokenCounts[$label][$tok] = ($this->tokenCounts[$label][$tok] ?? 0) + $weight;
            $this->classTokenTotals[$label] += $weight;
        }
    }

    public function predict(string $text, ?int $rating = null): array {
        $tokens = ml_extract_tokens($text, $rating, true);
        $totalDocs = max(1, array_sum($this->classDocs));
        $vocabSize = max(1, count($this->vocab));
        $alpha = 1.0;

        $logScores = [];
        $evidence = [];

        foreach (['POSITIVE', 'NEGATIVE', 'NEUTRAL'] as $label) {
            $docCount = max(1, $this->classDocs[$label]);
            $logProb = log($docCount / $totalDocs);
            $totalTok = (float)$this->classTokenTotals[$label];
            $evidence[$label] = [];

            foreach ($tokens as $tok) {
                $cnt = (float)($this->tokenCounts[$label][$tok] ?? 0);
                $cond = log(($cnt + $alpha) / ($totalTok + $alpha * $vocabSize));
                $logProb += $cond;
                if (!str_starts_with($tok, '__') && $cnt > 0.0) {
                    $evidence[$label][$tok] = $cond;
                }
            }
            $logScores[$label] = $logProb;
        }

        $maxLog = max($logScores);
        $expScores = [];
        foreach ($logScores as $label => $score) {
            $expScores[$label] = exp(max(-50.0, min(0.0, $score - $maxLog)));
        }
        $sumExp = max(1e-12, array_sum($expScores));
        $probs = [];
        foreach ($expScores as $label => $val) {
            $probs[$label] = $val / $sumExp;
        }
        arsort($probs);
        $bestLabel = (string)array_key_first($probs);
        $confidence = (float)$probs[$bestLabel];

        arsort($evidence[$bestLabel]);
        $topSignals = array_slice(array_keys($evidence[$bestLabel]), 0, 4);

        return [
            'sentiment' => $bestLabel,
            'confidence' => $confidence,
            'probabilities' => $probs,
            'topSignals' => $topSignals,
            'detectedLanguage' => ml_detect_language($text),
            'urgencyHint' => $this->estimateUrgency($text, $bestLabel, $confidence, $rating),
        ];
    }

    private function estimateUrgency(string $text, string $sentiment, float $confidence, ?int $rating): string {
        $norm = ml_normalize_amharic(mb_strtolower($text, 'UTF-8'));
        $criticalTerms = ['outage', 'broken', 'unsafe', 'emergency', 'harassment', 'no water', 'no power', 'ተቋርጧል', 'ተበላሽቷል', 'ውሃ የለም', 'መብራት የለም'];
        foreach ($criticalTerms as $kw) {
            if ($sentiment === 'NEGATIVE' && str_contains($norm, $kw)) {
                return 'CRITICAL';
            }
        }
        if (($rating !== null && $rating <= 1) || ($sentiment === 'NEGATIVE' && $confidence >= 0.80)) {
            return 'HIGH';
        }
        if ($sentiment === 'NEGATIVE' || ($rating !== null && $rating <= 2)) {
            return 'MEDIUM';
        }
        return 'LOW';
    }

    public function getSeedCount(): int { return $this->seedCount; }
    public function getDbCount(): int { return $this->dbCount; }
    public function getVocabSize(): int { return count($this->vocab); }
}

function ml_cluster_feedback(array $rows, float $threshold = 0.18, int $maxClusters = 6): array {
    if (empty($rows)) {
        return [];
    }
    $docs = [];
    $docFreq = [];
    foreach ($rows as $row) {
        $raw = trim((string)($row['subject'] ?? '') . ' ' . (string)($row['description'] ?? '') . ' ' . (string)($row['topic'] ?? '') . ' ' . (string)($row['category'] ?? ''));
        $terms = ml_extract_tokens($raw, null, false);
        $docs[] = ['row' => $row, 'terms' => $terms];
        foreach (array_unique($terms) as $t) {
            $docFreq[$t] = ($docFreq[$t] ?? 0) + 1;
        }
    }

    $nDocs = (float)count($docs);
    $vectors = [];
    foreach ($docs as $d) {
        $tf = array_count_values($d['terms']);
        $vec = [];
        $normSq = 0.0;
        foreach ($tf as $term => $cnt) {
            $idf = log(($nDocs + 1.0) / (($docFreq[$term] ?? 0) + 1.0)) + 1.0;
            $w = (float)$cnt * $idf;
            $vec[$term] = $w;
            $normSq += $w * $w;
        }
        $norm = max(1e-9, sqrt($normSq));
        foreach ($vec as $k => $v) {
            $vec[$k] = $v / $norm;
        }
        $vectors[] = ['row' => $d['row'], 'vec' => $vec];
    }

    usort($vectors, function ($a, $b) {
        $sa = (($a['row']['sentiment'] ?? '') === 'NEGATIVE' ? 10 : 0) + (6 - (int)($a['row']['rating'] ?? 3));
        $sb = (($b['row']['sentiment'] ?? '') === 'NEGATIVE' ? 10 : 0) + (6 - (int)($b['row']['rating'] ?? 3));
        return $sb <=> $sa;
    });

    $clusters = [];
    foreach ($vectors as $item) {
        $bestIdx = -1;
        $bestSim = -1.0;
        foreach ($clusters as $idx => $c) {
            $dot = 0.0;
            foreach ($item['vec'] as $k => $w) {
                if (isset($c['centroid'][$k])) {
                    $dot += $w * $c['centroid'][$k];
                }
            }
            if ($dot > $bestSim) {
                $bestSim = $dot;
                $bestIdx = $idx;
            }
        }
        if ($bestIdx >= 0 && $bestSim >= $threshold) {
            $clusters[$bestIdx]['members'][] = $item['row'];
            foreach ($item['vec'] as $k => $w) {
                $clusters[$bestIdx]['termWeights'][$k] = ($clusters[$bestIdx]['termWeights'][$k] ?? 0.0) + $w;
            }
            $cnt = (float)count($clusters[$bestIdx]['members']);
            $newC = [];
            $normSq = 0.0;
            foreach ($clusters[$bestIdx]['termWeights'] as $k => $sumW) {
                $avg = $sumW / $cnt;
                $newC[$k] = $avg;
                $normSq += $avg * $avg;
            }
            $norm = max(1e-9, sqrt($normSq));
            foreach ($newC as $k => $v) {
                $newC[$k] = $v / $norm;
            }
            $clusters[$bestIdx]['centroid'] = $newC;
        } else {
            $clusters[] = [
                'centroid' => $item['vec'],
                'members' => [$item['row']],
                'termWeights' => $item['vec'],
            ];
        }
    }

    usort($clusters, function ($a, $b) {
        $negA = count(array_filter($a['members'], fn($r) => ($r['sentiment'] ?? '') === 'NEGATIVE'));
        $negB = count(array_filter($b['members'], fn($r) => ($r['sentiment'] ?? '') === 'NEGATIVE'));
        return ($negB * 2 + count($b['members'])) <=> ($negA * 2 + count($a['members']));
    });

    $result = [];
    foreach (array_slice($clusters, 0, $maxClusters) as $c) {
        $tw = $c['termWeights'];
        arsort($tw);
        $topKeys = array_slice(array_keys($tw), 0, 4);
        $topics = [];
        $depts = [];
        $negCount = 0;
        $ratingSum = 0;
        foreach ($c['members'] as $m) {
            $t = trim((string)($m['topic'] ?? '')) !== '' ? (string)$m['topic'] : (string)($m['category'] ?? 'Campus Feedback');
            $topics[$t] = ($topics[$t] ?? 0) + 1;
            $dept = trim((string)($m['department_name'] ?? ''));
            if ($dept !== '') {
                $depts[$dept] = true;
            }
            if (($m['sentiment'] ?? '') === 'NEGATIVE') {
                $negCount++;
            }
            $ratingSum += (int)($m['rating'] ?? 3);
        }
        arsort($topics);
        $cnt = count($c['members']);
        $result[] = [
            'label' => (string)array_key_first($topics),
            'topKeywords' => $topKeys,
            'itemCount' => $cnt,
            'negativeCount' => $negCount,
            'negativeRatio' => $cnt > 0 ? $negCount / $cnt : 0.0,
            'avgRating' => $cnt > 0 ? $ratingSum / $cnt : 0.0,
            'departments' => array_slice(array_keys($depts), 0, 3),
        ];
    }
    return $result;
}

function ml_forecast_departments(array $rows): array {
    if (empty($rows)) {
        return [];
    }
    $byDept = [];
    foreach ($rows as $r) {
        $dept = trim((string)($r['department_name'] ?? '')) ?: 'General Academic Unit';
        $byDept[$dept][] = $r;
    }

    $forecasts = [];
    foreach ($byDept as $dept => $items) {
        usort($items, fn($a, $b) => strcmp((string)($a['created_at'] ?? ''), (string)($b['created_at'] ?? '')));
        $n = count($items);
        $ratingSum = 0.0;
        $negCnt = 0;
        foreach ($items as $it) {
            $ratingSum += (float)($it['rating'] ?? 3);
            if (($it['sentiment'] ?? '') === 'NEGATIVE') {
                $negCnt++;
            }
        }
        $avgRating = $ratingSum / $n;
        $negRate = $negCnt / $n;

        if ($n < 2) {
            $slope = 0.0;
            $predictedNext = $avgRating;
        } else {
            $sumW = 0.0; $sumWX = 0.0; $sumWY = 0.0; $sumWXX = 0.0; $sumWXY = 0.0;
            foreach ($items as $idx => $it) {
                $x = (float)$idx;
                $y = (float)($it['rating'] ?? 3);
                $w = 1.0 + ($idx / $n);
                $sumW += $w;
                $sumWX += $w * $x;
                $sumWY += $w * $y;
                $sumWXX += $w * $x * $x;
                $sumWXY += $w * $x * $y;
            }
            $denom = ($sumW * $sumWXX) - ($sumWX * $sumWX);
            $slope = abs($denom) < 1e-9 ? 0.0 : (($sumW * $sumWXY) - ($sumWX * $sumWY)) / $denom;
            $intercept = ($sumWY - $slope * $sumWX) / max(1e-9, $sumW);
            $predictedNext = max(1.0, min(5.0, $slope * $n + $intercept));
        }

        $recent = $n >= 4 ? array_slice($items, -(int)max(2, intdiv($n, 2))) : $items;
        $recentNeg = count(array_filter($recent, fn($it) => ($it['sentiment'] ?? '') === 'NEGATIVE'));
        $recentNegRate = $recentNeg / max(1, count($recent));
        $spike = ($recentNegRate >= 0.65 && count($recent) >= 2) || ($slope <= -0.35 && $n >= 3);

        $trend = 'STABLE';
        if ($slope >= 0.15) {
            $trend = 'IMPROVING';
        } elseif ($slope <= -0.15 || ($predictedNext < 2.75 && $negRate >= 0.5)) {
            $trend = 'DECLINING';
        }

        $riskScore = (int)max(0, min(100, round(
            ($negRate * 45.0)
            + (((5.0 - $predictedNext) / 4.0) * 35.0)
            + ($slope < 0 ? min(20.0, -$slope * 15.0) : 0.0)
            + ($spike ? 10.0 : 0.0)
        )));

        $forecasts[] = [
            'department' => $dept,
            'sampleCount' => $n,
            'currentAvgRating' => $avgRating,
            'predictedNextRating' => $predictedNext,
            'slope' => $slope,
            'negativeRate' => $negRate,
            'trend' => $trend,
            'spikeDetected' => $spike,
            'riskScore' => $riskScore,
        ];
    }

    usort($forecasts, fn($a, $b) => $b['riskScore'] <=> $a['riskScore']);
    return $forecasts;
}

function ml_analyze_bundle(array $rows): array {
    $nb = new FeedbackNaiveBayes();
    $nb->train($rows);

    $matches = 0;
    foreach ($rows as $r) {
        $pred = $nb->predict((string)$r['subject'] . ' ' . (string)$r['description'], (int)$r['rating']);
        if ($pred['sentiment'] === ($r['sentiment'] ?? '')) {
            $matches++;
        }
    }
    $agreement = count($rows) > 0 ? $matches / count($rows) : 1.0;

    return [
        'model' => $nb,
        'stats' => [
            'seedSamples' => $nb->getSeedCount(),
            'dbSamples' => $nb->getDbCount(),
            'vocabSize' => $nb->getVocabSize(),
            'agreementWithAi' => $agreement,
        ],
        'clusters' => ml_cluster_feedback($rows),
        'forecasts' => ml_forecast_departments($rows),
    ];
}
