<?php
declare(strict_types=1);
require_once __DIR__ . '/includes/bootstrap.php';

$user = require_login();
$pdo = get_pdo();
$isStaff = $user['role'] !== 'STUDENT';

$notifsStmt = $pdo->prepare(
    'SELECT * FROM notifications WHERE audience_scope = "PUBLIC_ANNOUNCEMENT" OR target_user_id = ? ORDER BY created_at DESC LIMIT 6'
);
$notifsStmt->execute([$user['id']]);
$notifications = $notifsStmt->fetchAll();

if ($isStaff) {
    $stats = $pdo->query(
        'SELECT COUNT(*) AS total,
                SUM(sentiment = "POSITIVE") AS pos,
                SUM(sentiment = "NEGATIVE") AS neg,
                SUM(sentiment = "NEUTRAL") AS neu,
                AVG(rating) AS avg_rating
         FROM feedback'
    )->fetch();
    $recentFeedback = $pdo->query('SELECT * FROM feedback ORDER BY created_at DESC LIMIT 8')->fetchAll();
} else {
    $stmt = $pdo->prepare('SELECT * FROM feedback_history WHERE owner_uid = ? ORDER BY created_at DESC LIMIT 8');
    $stmt->execute([$user['id']]);
    $recentHistory = $stmt->fetchAll();
    $stats = ['total' => count($recentHistory), 'pos' => 0, 'neg' => 0, 'neu' => 0, 'avg_rating' => 0];
}

$activePage = 'dashboard';
$pageTitle = t('Dashboard — UoG Student Feedback AI', 'ዳሽቦርድ — ጎንደር ዩኒቨርሲቲ AI');
require __DIR__ . '/includes/header.php';
?>
<div class="card" style="margin-bottom:20px;">
  <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;">
    <div>
      <span class="badge badge-gold"><?= h(role_label((string)$user['role'])) ?></span>
      <h1 style="margin:8px 0 4px;"><?= h(t('Welcome,', 'እንኳን ደህና መጡ፣')) ?> <?= h($user['full_name']) ?></h1>
      <p class="muted" style="margin:0;"><?= h($user['email']) ?></p>
    </div>
    <div style="display:flex;gap:10px;flex-wrap:wrap;">
      <a class="btn btn-primary" href="submit_feedback.php"><?= h(t('+ Submit Feedback', '+ አስተያየት ያስገቡ')) ?></a>
      <?php if ($isStaff): ?>
        <a class="btn btn-gold" href="decisions.php"><?= h(t('AI Decision Support', 'የAI ውሳኔ ድጋፍ')) ?></a>
        <a class="btn btn-outline" href="ai_insights.php"><?= h(t('ML & AI Assistant', 'ML እና AI አማካሪ')) ?></a>
      <?php endif; ?>
    </div>
  </div>
</div>

<?php if ($isStaff): ?>
  <div class="grid grid-4" style="margin-bottom:20px;">
    <div class="card">
      <div class="kpi-value"><?= (int)($stats['total'] ?? 0) ?></div>
      <div class="kpi-label"><?= h(t('Total Feedback', 'ጠቅላላ አስተያየቶች')) ?></div>
    </div>
    <div class="card">
      <div class="kpi-value" style="color:var(--pos-fg);"><?= (int)($stats['pos'] ?? 0) ?></div>
      <div class="kpi-label"><?= h(t('Positive', 'አዎንታዊ')) ?></div>
    </div>
    <div class="card">
      <div class="kpi-value" style="color:var(--neg-fg);"><?= (int)($stats['neg'] ?? 0) ?></div>
      <div class="kpi-label"><?= h(t('Negative', 'አሉታዊ')) ?></div>
    </div>
    <div class="card">
      <div class="kpi-value"><?= number_format((float)($stats['avg_rating'] ?? 0), 1) ?> / 5</div>
      <div class="kpi-label"><?= h(t('Average Rating', 'አማካይ ደረጃ')) ?></div>
    </div>
  </div>
<?php endif; ?>

<div class="grid grid-2">
  <section class="card">
    <h2><?= h($isStaff ? t('Latest Institutional Feedback', 'የቅርብ ጊዜ አስተያየቶች') : t('My Submitted Feedback', 'ያስገባኋቸው አስተያየቶች')) ?></h2>
    <?php $items = $isStaff ? ($recentFeedback ?? []) : ($recentHistory ?? []); ?>
    <?php if (empty($items)): ?>
      <p class="muted"><?= h(t('No feedback records found yet.', 'እስካሁን የተመዘገበ አስተያየት የለም።')) ?></p>
    <?php else: ?>
      <table>
        <thead>
          <tr>
            <th><?= h(t('Subject', 'ርዕስ')) ?></th>
            <th><?= h(t('Sentiment', 'ስሜት')) ?></th>
            <th><?= h(t('Status', 'ሁኔታ')) ?></th>
          </tr>
        </thead>
        <tbody>
          <?php foreach ($items as $item): ?>
            <?php
              $sent = (string)$item['sentiment'];
              $badgeClass = $sent === 'POSITIVE' ? 'badge-positive' : ($sent === 'NEGATIVE' ? 'badge-negative' : 'badge-neutral');
              $detailId = $isStaff ? $item['id'] : $item['feedback_id'];
            ?>
            <tr>
              <td>
                <a href="feedback_detail.php?id=<?= urlencode((string)$detailId) ?>" style="font-weight:600;color:var(--uog-navy);">
                  <?= h($item['subject']) ?>
                </a>
                <div class="muted"><?= h($item['department_name']) ?> • <?= (int)$item['rating'] ?>/5</div>
              </td>
              <td><span class="badge <?= $badgeClass ?>"><?= h($sent) ?></span></td>
              <td><span class="badge badge-gold"><?= h($item['status']) ?></span></td>
            </tr>
          <?php endforeach; ?>
        </tbody>
      </table>
    <?php endif; ?>
  </section>

  <section class="card">
    <h2><?= h(t('Notifications & Announcements', 'ማሳወቂያዎች እና ማስታወቂያዎች')) ?></h2>
    <?php if (empty($notifications)): ?>
      <p class="muted"><?= h(t('No announcements yet.', 'ምንም ማሳወቂያ የለም።')) ?></p>
    <?php else: ?>
      <?php foreach ($notifications as $n): ?>
        <div style="padding:10px 0;border-bottom:1px solid var(--border);">
          <strong><?= h(is_amharic() && $n['title_am'] !== '' ? $n['title_am'] : $n['title_en']) ?></strong>
          <div class="muted"><?= h(is_amharic() && !empty($n['message_am']) ? $n['message_am'] : $n['message_en']) ?></div>
        </div>
      <?php endforeach; ?>
    <?php endif; ?>
  </section>
</div>
<?php require __DIR__ . '/includes/footer.php'; ?>
