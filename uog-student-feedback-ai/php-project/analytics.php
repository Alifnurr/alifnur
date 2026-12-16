<?php
declare(strict_types=1);
require_once __DIR__ . '/includes/bootstrap.php';
require_once __DIR__ . '/includes/ml_engine.php';

$user = require_login();
require_staff($user);
$pdo = get_pdo();

$summary = $pdo->query(
    'SELECT COUNT(*) AS total,
            SUM(sentiment = "POSITIVE") AS pos,
            SUM(sentiment = "NEGATIVE") AS neg,
            SUM(sentiment = "NEUTRAL") AS neu,
            SUM(language = "en") AS en_cnt,
            SUM(language = "am") AS am_cnt,
            SUM(language = "mixed") AS mix_cnt,
            SUM(anonymous_submission = 1) AS anon_cnt,
            AVG(rating) AS avg_rating
     FROM feedback'
)->fetch();

$byDept = $pdo->query(
    'SELECT department_name, COUNT(*) AS cnt, AVG(rating) AS avg_rating, SUM(sentiment = "NEGATIVE") AS neg_cnt
     FROM feedback GROUP BY department_name ORDER BY cnt DESC LIMIT 12'
)->fetchAll();

$topIssues = $pdo->query(
    'SELECT COALESCE(NULLIF(topic, ""), category) AS issue_topic, COUNT(*) AS cnt
     FROM feedback WHERE sentiment = "NEGATIVE"
     GROUP BY issue_topic ORDER BY cnt DESC LIMIT 8'
)->fetchAll();

$allRows = $pdo->query('SELECT * FROM feedback ORDER BY created_at DESC LIMIT 400')->fetchAll();
$mlBundle = ml_analyze_bundle($allRows);

$activePage = 'analytics';
$pageTitle = t('Analytics — UoG Student Feedback AI', 'ትንታኔ — ጎንደር ዩኒቨርሲቲ AI');
require __DIR__ . '/includes/header.php';
?>
<h1><?= h(t('ML & Institutional Sentiment Analytics', 'የML እና የተቋም የስሜት ትንታኔ')) ?></h1>

<div class="grid grid-4" style="margin-bottom:20px;">
  <div class="card"><div class="kpi-value"><?= (int)($summary['total'] ?? 0) ?></div><div class="kpi-label"><?= h(t('Total Feedback', 'ጠቅላላ አስተያየቶች')) ?></div></div>
  <div class="card"><div class="kpi-value" style="color:var(--pos-fg);"><?= (int)($summary['pos'] ?? 0) ?></div><div class="kpi-label"><?= h(t('Positive', 'አዎንታዊ')) ?></div></div>
  <div class="card"><div class="kpi-value" style="color:var(--neg-fg);"><?= (int)($summary['neg'] ?? 0) ?></div><div class="kpi-label"><?= h(t('Negative', 'አሉታዊ')) ?></div></div>
  <div class="card"><div class="kpi-value"><?= number_format((float)($summary['avg_rating'] ?? 0), 2) ?></div><div class="kpi-label"><?= h(t('Average Rating', 'አማካይ ደረጃ')) ?></div></div>
</div>

<section class="card" style="margin-bottom:20px;">
  <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;">
    <div>
      <h2 style="margin:0 0 6px;"><?= h(t('Naive Bayes Bilingual ML Model Calibration', 'የNaive Bayes ML ሞዴል አፈጻጸም')) ?></h2>
      <p class="muted" style="margin:0;">
        <?= h(t('Trained Samples:', 'የሥልጠና ናሙናዎች:')) ?> <strong><?= (int)($mlBundle['stats']['seedSamples'] + $mlBundle['stats']['dbSamples']) ?></strong> |
        <?= h(t('Bilingual Token Vocabulary:', 'የቃላት ባህሪያት:')) ?> <strong><?= (int)$mlBundle['stats']['vocabSize'] ?></strong> |
        <?= h(t('Agreement with Gemini AI:', 'ከGemini AI ስምምነት:')) ?> <strong><?= (int)round(((float)$mlBundle['stats']['agreementWithAi']) * 100) ?>%</strong>
      </p>
    </div>
    <a class="btn btn-primary" href="ai_insights.php"><?= h(t('Open ML & AI Assistant', 'ML እና AI አማካሪን ክፈት')) ?></a>
  </div>
</section>

<div class="grid grid-2" style="margin-bottom:20px;">
  <section class="card">
    <h2><?= h(t('Department Risk & Forecast (ML Regression)', 'የትምህርት ክፍል ስጋት ትንበያ')) ?></h2>
    <?php if (empty($mlBundle['forecasts'])): ?>
      <p class="muted"><?= h(t('No forecast data yet.', 'ገና ምንም ትንበያ የለም።')) ?></p>
    <?php else: ?>
      <table>
        <thead><tr><th><?= h(t('Department', 'ትምህርት ክፍል')) ?></th><th><?= h(t('Trend', 'አዝማሚያ')) ?></th><th><?= h(t('Predicted', 'ትንበያ')) ?></th><th><?= h(t('Risk', 'ስጋት')) ?></th></tr></thead>
        <tbody>
          <?php foreach (array_slice($mlBundle['forecasts'], 0, 8) as $f): ?>
            <?php $badge = $f['trend'] === 'IMPROVING' ? 'badge-positive' : ($f['trend'] === 'DECLINING' ? 'badge-negative' : 'badge-neutral'); ?>
            <tr>
              <td><?= h($f['department']) ?><?= $f['spikeDetected'] ? ' <span class="badge badge-negative">SPIKE</span>' : '' ?></td>
              <td><span class="badge <?= $badge ?>"><?= h($f['trend']) ?></span></td>
              <td><?= number_format((float)$f['predictedNextRating'], 1) ?> / 5</td>
              <td><strong><?= (int)$f['riskScore'] ?>/100</strong></td>
            </tr>
          <?php endforeach; ?>
        </tbody>
      </table>
    <?php endif; ?>
  </section>

  <section class="card">
    <h2><?= h(t('TF-IDF Emerging Issue Clusters', 'የTF-IDF ተደጋጋሚ ጉዳዮች ክላስተር')) ?></h2>
    <?php if (empty($mlBundle['clusters'])): ?>
      <p class="muted"><?= h(t('No issue clusters yet.', 'ምንም ክላስተር የለም።')) ?></p>
    <?php else: ?>
      <?php foreach ($mlBundle['clusters'] as $c): ?>
        <div style="padding:10px 0;border-bottom:1px solid var(--border);">
          <div style="display:flex;justify-content:space-between;">
            <strong><?= h($c['label']) ?></strong>
            <span class="badge <?= $c['negativeRatio'] >= 0.5 ? 'badge-negative' : 'badge-neutral' ?>">
              <?= (int)$c['itemCount'] ?> <?= h(t('items', 'ጉዳዮች')) ?> (<?= (int)round($c['negativeRatio'] * 100) ?>% neg)
            </span>
          </div>
          <div class="muted"><?= h(t('Keywords:', 'ቁልፍ ቃላት:')) ?> <?= h(implode(', ', $c['topKeywords'])) ?></div>
        </div>
      <?php endforeach; ?>
    <?php endif; ?>
  </section>
</div>

<div class="grid grid-2">
  <section class="card">
    <h2><?= h(t('Department Breakdown', 'በትምህርት ክፍል')) ?></h2>
    <table>
      <thead><tr><th><?= h(t('Department', 'ትምህርት ክፍል')) ?></th><th><?= h(t('Count', 'ብዛት')) ?></th><th><?= h(t('Negative', 'አሉታዊ')) ?></th><th><?= h(t('Avg Rating', 'አማካይ')) ?></th></tr></thead>
      <tbody>
        <?php foreach ($byDept as $row): ?>
          <tr>
            <td><?= h($row['department_name']) ?></td>
            <td><?= (int)$row['cnt'] ?></td>
            <td><?= (int)$row['neg_cnt'] ?></td>
            <td><?= number_format((float)$row['avg_rating'], 1) ?></td>
          </tr>
        <?php endforeach; ?>
      </tbody>
    </table>
  </section>

  <section class="card">
    <h2><?= h(t('Top Negative Topics & Language Split', 'ዋና ችግሮች እና የቋንቋ ስርጭት')) ?></h2>
    <p class="muted">
      English: <strong><?= (int)($summary['en_cnt'] ?? 0) ?></strong> |
      Amharic: <strong><?= (int)($summary['am_cnt'] ?? 0) ?></strong> |
      Mixed: <strong><?= (int)($summary['mix_cnt'] ?? 0) ?></strong> |
      Anonymous: <strong><?= (int)($summary['anon_cnt'] ?? 0) ?></strong>
    </p>
    <?php if (empty($topIssues)): ?>
      <p class="muted"><?= h(t('No recurring negative issues yet.', 'እስካሁን የተለየ ተደጋጋሚ አሉታዊ ጉዳይ የለም።')) ?></p>
    <?php else: ?>
      <ul>
        <?php foreach ($topIssues as $issue): ?>
          <li><strong><?= h($issue['issue_topic']) ?></strong> — <?= (int)$issue['cnt'] ?> <?= h(t('reports', 'ሪፖርቶች')) ?></li>
        <?php endforeach; ?>
      </ul>
    <?php endif; ?>
  </section>
</div>
<?php require __DIR__ . '/includes/footer.php'; ?>
