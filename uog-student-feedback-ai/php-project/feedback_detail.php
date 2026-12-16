<?php
declare(strict_types=1);
require_once __DIR__ . '/includes/bootstrap.php';
require_once __DIR__ . '/includes/ml_engine.php';

$user = require_login();
$pdo = get_pdo();
$id = trim((string)($_GET['id'] ?? ''));
$isStaff = $user['role'] !== 'STUDENT';

if ($id === '') {
    http_response_code(400);
    exit('Missing feedback ID.');
}

// Verify ownership or staff privileges strictly on the server
if ($isStaff) {
    $stmt = $pdo->prepare('SELECT * FROM feedback WHERE id = ? LIMIT 1');
    $stmt->execute([$id]);
    $item = $stmt->fetch();
} else {
    $stmt = $pdo->prepare(
        'SELECT f.* FROM feedback f
         INNER JOIN feedback_history h ON h.feedback_id = f.id
         WHERE f.id = ? AND h.owner_uid = ? LIMIT 1'
    );
    $stmt->execute([$id, $user['id']]);
    $item = $stmt->fetch();
}

if (!$item) {
    http_response_code(404);
    exit('Feedback record not found or access denied.');
}

$msg = !empty($_GET['created']) ? t('Feedback analyzed with Gemini AI and submitted.', 'አስተያየቱ በAI ተተንትኖ ተልኳል።') : '';
$error = '';

if ($_SERVER['REQUEST_METHOD'] === 'POST' && $isStaff) {
    verify_csrf();
    $newStatus = (string)($_POST['status'] ?? 'UNDER_REVIEW');
    $responseNote = trim((string)($_POST['response_note'] ?? ''));
    if (!in_array($newStatus, ['SUBMITTED', 'UNDER_REVIEW', 'IN_PROGRESS', 'RESOLVED'], true)) {
        $error = 'Invalid status.';
    } else {
        $pdo->prepare('UPDATE feedback SET status = ?, response_note = ? WHERE id = ?')
            ->execute([$newStatus, substr($responseNote, 0, 1000), $id]);
        $pdo->prepare('UPDATE feedback_history SET status = ? WHERE feedback_id = ?')
            ->execute([$newStatus, $id]);

        if ((int)$item['anonymous_submission'] === 0 && $item['author_id'] !== 'ANONYMOUS' && $item['author_id'] !== '') {
            $pdo->prepare(
                'INSERT INTO notifications (id, title_en, title_am, message_en, message_am, target_role, target_user_id, audience_scope, created_by_uid)
                 VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)'
            )->execute([
                generate_id('ntf_'),
                'Feedback Status Updated',
                'የአስተያየት ሁኔታ ተዘምኗል',
                '"' . $item['subject'] . '" is now ' . $newStatus . '. ' . substr($responseNote, 0, 200),
                '"' . $item['subject'] . '" አሁን ' . $newStatus . ' ሁኔታ ላይ ነው።',
                'STUDENT',
                $item['author_id'],
                'USER_DIRECT',
                $user['id'],
            ]);
        }

        log_audit($pdo, $user, 'REVIEW_FEEDBACK', 'feedback', $id, "Changed status to $newStatus");
        header('Location: feedback_detail.php?id=' . urlencode($id) . '&updated=1');
        exit;
    }
}

if (!empty($_GET['updated'])) {
    $msg = t('Review status updated.', 'የግምገማ ሁኔታ ተዘምኗል።');
}

$sent = (string)$item['sentiment'];
$badgeClass = $sent === 'POSITIVE' ? 'badge-positive' : ($sent === 'NEGATIVE' ? 'badge-negative' : 'badge-neutral');

$trainingRows = $pdo->query('SELECT subject, description, keywords, topic, rating, sentiment FROM feedback ORDER BY created_at DESC LIMIT 200')->fetchAll();
$mlModel = new FeedbackNaiveBayes();
$mlModel->train($trainingRows);
$mlPred = $mlModel->predict((string)$item['subject'] . ' ' . (string)$item['description'], (int)$item['rating']);
$mlSent = (string)$mlPred['sentiment'];
$mlBadgeClass = $mlSent === 'POSITIVE' ? 'badge-positive' : ($mlSent === 'NEGATIVE' ? 'badge-negative' : 'badge-neutral');

$activePage = 'history';
$pageTitle = $item['subject'];
require __DIR__ . '/includes/header.php';
?>
<div class="grid grid-2" style="align-items:start;">
  <section class="card">
    <a class="muted" href="history.php">&larr; <?= h(t('Back to Feedback List', 'ወደ ዝርዝር ተመለስ')) ?></a>
    <h1 style="margin-top:8px;"><?= h($item['subject']) ?></h1>
    <?php if ($msg !== ''): ?><div class="alert alert-success"><?= h($msg) ?></div><?php endif; ?>
    <?php if ($error !== ''): ?><div class="alert alert-error"><?= h($error) ?></div><?php endif; ?>

    <p><?= nl2br(h($item['description'])) ?></p>
    <p class="muted">
      <strong><?= h(t('College:', 'ኮሌጅ:')) ?></strong> <?= h($item['college_name']) ?> |
      <strong><?= h(t('Department:', 'ክፍል:')) ?></strong> <?= h($item['department_name']) ?><br>
      <strong><?= h(t('Category:', 'ምድብ:')) ?></strong> <?= h($item['category']) ?> |
      <strong><?= h(t('Rating:', 'ደረጃ:')) ?></strong> <?= (int)$item['rating'] ?> / 5<br>
      <strong><?= h(t('Submitted by:', 'አቅራቢ:')) ?></strong> <?= (int)$item['anonymous_submission'] === 1 ? h(t('Anonymous Student', 'ስም-አልባ ተማሪ')) : h($item['author_label']) ?>
    </p>
    <?php if (!empty($item['response_note'])): ?>
      <div class="alert alert-info">
        <strong><?= h(t('Institutional Response:', 'የተቋም ምላሽ:')) ?></strong><br>
        <?= nl2br(h((string)$item['response_note'])) ?>
      </div>
    <?php endif; ?>
  </section>

  <section class="card">
    <h2><?= h(t('Gemini AI Sentiment Analysis', 'የGemini AI ስሜት ትንተና')) ?></h2>
    <p>
      <span class="badge <?= $badgeClass ?>"><?= h($sent) ?></span>
      <span class="badge badge-gold"><?= h(t('Urgency:', 'አስቸኳይነት:')) ?> <?= h($item['urgency_level']) ?></span>
      <span class="badge badge-neutral"><?= h($item['status']) ?></span>
    </p>
    <p><strong><?= h(t('Confidence:', 'እርግጠኝነት:')) ?></strong> <?= (int)round(((float)$item['sentiment_confidence']) * 100) ?>%</p>
    <p><strong><?= h(t('Detected Language:', 'ቋንቋ:')) ?></strong> <?= h($item['detected_language']) ?></p>
    <p><strong><?= h(t('Topic:', 'ርዕሰ ጉዳይ:')) ?></strong> <?= h($item['topic']) ?></p>
    <p><strong><?= h(t('Keywords:', 'ቁልፍ ቃላት:')) ?></strong> <?= h($item['keywords']) ?></p>
    <p><strong><?= h(t('AI Summary:', 'ማጠቃለያ:')) ?></strong> <?= h($item['ai_summary']) ?></p>
    <div class="alert alert-info" style="margin-top:12px;">
      <strong><?= h(t('Server ML Model (Naive Bayes):', 'የML ሞዴል ትንተና (Naive Bayes):')) ?></strong>
      <span class="badge <?= $mlBadgeClass ?>"><?= h($mlSent) ?> <?= (int)round(((float)$mlPred['confidence']) * 100) ?>%</span>
      <span class="muted">
        — <?= h($mlSent === $sent ? t('Matches Gemini AI', 'ከGemini AI ጋር ይስማማል') : t('Independent ML estimate', 'ገለልተኛ የML ግምት')) ?>
      </span>
    </div>

    <?php if ($isStaff): ?>
      <hr style="border:none;border-top:1px solid var(--border);margin:16px 0;">
      <h3><?= h(t('Update Institutional Review', 'ግምገማ አዘምን')) ?></h3>
      <form method="post" action="feedback_detail.php?id=<?= urlencode($id) ?>">
        <?= csrf_field() ?>
        <div class="form-group">
          <label for="status"><?= h(t('Status', 'ሁኔታ')) ?></label>
          <select id="status" name="status">
            <?php foreach (['SUBMITTED', 'UNDER_REVIEW', 'IN_PROGRESS', 'RESOLVED'] as $st): ?>
              <option value="<?= $st ?>" <?= $item['status'] === $st ? 'selected' : '' ?>><?= $st ?></option>
            <?php endforeach; ?>
          </select>
        </div>
        <div class="form-group">
          <label for="response_note"><?= h(t('Response Note', 'የምላሽ ማስታወሻ')) ?></label>
          <textarea id="response_note" name="response_note"><?= h((string)($item['response_note'] ?? '')) ?></textarea>
        </div>
        <button class="btn btn-primary" type="submit"><?= h(t('Save Review', 'ግምገማ አስቀምጥ')) ?></button>
      </form>
    <?php endif; ?>
  </section>
</div>
<?php require __DIR__ . '/includes/footer.php'; ?>
