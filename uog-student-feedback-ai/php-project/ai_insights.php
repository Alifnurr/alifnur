<?php
declare(strict_types=1);
require_once __DIR__ . '/includes/bootstrap.php';
require_once __DIR__ . '/includes/ml_engine.php';
require_once __DIR__ . '/includes/gemini_service.php';

$user = require_login();
require_staff($user);
$pdo = get_pdo();

$feedbackRows = $pdo->query('SELECT * FROM feedback ORDER BY created_at DESC LIMIT 400')->fetchAll();
$mlBundle = ml_analyze_bundle($feedbackRows);

$question = '';
$aiAnswer = null;
$error = '';

$starterPrompts = is_amharic()
    ? [
        'አስቸኳይ ትኩረት የሚፈልገው የትምህርት ክፍል የቱ ነው?',
        'ዋና ዋና የተማሪ ቅሬታዎችን እና ምክረ ሀሳቦችን ጠቅልል',
    ]
    : [
        'Which department needs urgent intervention based on ML forecasts?',
        'Summarize the main recurring student complaints and solutions',
    ];

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    verify_csrf();
    $question = trim((string)($_POST['question'] ?? ''));
    if (mb_strlen($question) < 3) {
        $error = t('Please enter a question of at least 3 characters.', 'እባክዎ ቢያንስ 3 ፊደላት ያለው ጥያቄ ያስገቡ።');
    } else {
        try {
            $aiAnswer = ask_feedback_ai($question, $feedbackRows, $mlBundle, is_amharic() ? 'am' : 'en');
            log_audit($pdo, $user, 'ASK_AI_ASSISTANT', 'feedback', 'ml_bundle', mb_substr($question, 0, 120));
        } catch (Throwable $e) {
            $error = $e->getMessage();
        }
    }
}

$activePage = 'ai_insights';
$pageTitle = t('ML & AI Assistant — UoG Student Feedback AI', 'ML እና AI አማካሪ — ጎንደር ዩኒቨርሲቲ AI');
require __DIR__ . '/includes/header.php';
?>
<h1><?= h(t('Machine Learning & Gemini AI Insights Assistant', 'የMachine Learning እና የGemini AI አማካሪ')) ?></h1>
<p class="muted">
  <?= h(t(
    'Combines server-side Naive Bayes sentiment calibration, TF-IDF issue clustering, Linear Regression forecasting, and interactive Gemini AI Q&A grounded in live database records.',
    'የNaive Bayes የስሜት ትንተና፣ የTF-IDF ክላስተር፣ የLinear Regression ትንበያ እና ከዳታቤዝ መረጃ ጋር የተገናኘ Gemini AI ጥያቄና መልስን ያጣምራል።'
  )) ?>
</p>

<div class="grid grid-2" style="align-items:start;">
  <section class="card">
    <h2><?= h(t('Ask Gemini AI Analyst (English / Amharic)', 'የGemini AI ተንታኝን ይጠይቁ')) ?></h2>
    <?php if ($error !== ''): ?><div class="alert alert-error"><?= h($error) ?></div><?php endif; ?>

    <form method="post" action="ai_insights.php">
      <?= csrf_field() ?>
      <div class="form-group">
        <label for="question"><?= h(t('Institutional Question', 'ጥያቄዎን ያስገቡ')) ?></label>
        <textarea id="question" name="question" required minlength="3" placeholder="<?= h(t('e.g., Which department has declining satisfaction?', 'ለምሳሌ፡ የትኛው ትምህርት ክፍል አፋጣኝ መፍትሄ ይፈልጋል?')) ?>"><?= h($question) ?></textarea>
      </div>
      <div style="display:flex;gap:8px;flex-wrap:wrap;margin-bottom:12px;">
        <?php foreach ($starterPrompts as $sp): ?>
          <button type="button" class="btn btn-outline" style="font-size:12px;padding:6px 10px;" onclick="document.getElementById('question').value=this.dataset.prompt;" data-prompt="<?= h($sp) ?>">
            <?= h($sp) ?>
          </button>
        <?php endforeach; ?>
      </div>
      <button class="btn btn-primary" type="submit" <?= empty($feedbackRows) ? 'disabled' : '' ?>>
        <?= h(t('Ask Gemini AI', 'Gemini AI ጠይቅ')) ?>
      </button>
    </form>

    <?php if (is_array($aiAnswer)): ?>
      <div class="alert alert-info" style="margin-top:16px;">
        <p style="margin-top:0;"><?= nl2br(h((string)$aiAnswer['answer'])) ?></p>
        <?php if (!empty($aiAnswer['citedTopics'])): ?>
          <p><strong><?= h(t('Cited Topics:', 'የተጠቀሱ ርዕሶች:')) ?></strong> <?= h(implode(' • ', $aiAnswer['citedTopics'])) ?></p>
        <?php endif; ?>
        <?php if ($aiAnswer['recommendedNextStep'] !== ''): ?>
          <p><strong><?= h(t('Recommended Next Step:', 'ቀጣይ እርምጃ:')) ?></strong> <?= h($aiAnswer['recommendedNextStep']) ?></p>
        <?php endif; ?>
        <div class="muted"><?= h($aiAnswer['model']) ?> • <?= (int)$aiAnswer['groundedCount'] ?> <?= h(t('records grounded', 'መዝገቦች')) ?></div>
      </div>
    <?php endif; ?>
  </section>

  <section class="card">
    <h2><?= h(t('ML Department Risk & Forecast Summary', 'የML የትምህርት ክፍል ስጋት ትንበያ')) ?></h2>
    <p class="muted">
      <?= h(t('Trained Samples:', 'የሥልጠና ናሙናዎች:')) ?> <strong><?= (int)($mlBundle['stats']['seedSamples'] + $mlBundle['stats']['dbSamples']) ?></strong> |
      <?= h(t('Gemini Agreement:', 'ከAI ስምምነት:')) ?> <strong><?= (int)round(((float)$mlBundle['stats']['agreementWithAi']) * 100) ?>%</strong>
    </p>
    <?php if (empty($mlBundle['forecasts'])): ?>
      <p class="muted"><?= h(t('No feedback data available yet for forecasting.', 'ለትንበያ የሚሆን መረጃ የለም።')) ?></p>
    <?php else: ?>
      <table>
        <thead>
          <tr>
            <th><?= h(t('Department', 'ትምህርት ክፍል')) ?></th>
            <th><?= h(t('Trend', 'አዝማሚያ')) ?></th>
            <th><?= h(t('Pred. Rating', 'ትንበያ')) ?></th>
            <th><?= h(t('Risk', 'ስጋት')) ?></th>
          </tr>
        </thead>
        <tbody>
          <?php foreach (array_slice($mlBundle['forecasts'], 0, 8) as $f): ?>
            <?php
              $badge = $f['trend'] === 'IMPROVING' ? 'badge-positive' : ($f['trend'] === 'DECLINING' ? 'badge-negative' : 'badge-neutral');
            ?>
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
</div>
<?php require __DIR__ . '/includes/footer.php'; ?>
