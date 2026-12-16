<?php
declare(strict_types=1);
require_once __DIR__ . '/includes/bootstrap.php';

$user = require_login();
$pdo = get_pdo();
$isStaff = $user['role'] !== 'STUDENT';
$sentimentFilter = trim((string)($_GET['sentiment'] ?? 'ALL'));

if ($isStaff) {
    if (in_array($sentimentFilter, ['POSITIVE', 'NEGATIVE', 'NEUTRAL'], true)) {
        $stmt = $pdo->prepare('SELECT * FROM feedback WHERE sentiment = ? ORDER BY created_at DESC');
        $stmt->execute([$sentimentFilter]);
    } else {
        $stmt = $pdo->query('SELECT * FROM feedback ORDER BY created_at DESC');
    }
    $rows = $stmt->fetchAll();
} else {
    if (in_array($sentimentFilter, ['POSITIVE', 'NEGATIVE', 'NEUTRAL'], true)) {
        $stmt = $pdo->prepare('SELECT * FROM feedback_history WHERE owner_uid = ? AND sentiment = ? ORDER BY created_at DESC');
        $stmt->execute([$user['id'], $sentimentFilter]);
    } else {
        $stmt = $pdo->prepare('SELECT * FROM feedback_history WHERE owner_uid = ? ORDER BY created_at DESC');
        $stmt->execute([$user['id']]);
    }
    $rows = $stmt->fetchAll();
}

$activePage = 'history';
$pageTitle = t('Feedback Records — UoG Student Feedback AI', 'የአስተያየት መዝገቦች — ጎንደር ዩኒቨርሲቲ AI');
require __DIR__ . '/includes/header.php';
?>
<div class="card">
  <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;margin-bottom:16px;">
    <h1 style="margin:0;"><?= h($isStaff ? t('Institutional Feedback Queue', 'የተቋማዊ አስተያየቶች ዝርዝር') : t('My Feedback History', 'የእኔ አስተያየት ታሪክ')) ?></h1>
    <div style="display:flex;gap:8px;flex-wrap:wrap;">
      <?php foreach (['ALL', 'POSITIVE', 'NEGATIVE', 'NEUTRAL'] as $opt): ?>
        <a class="btn <?= $sentimentFilter === $opt ? 'btn-primary' : 'btn-outline' ?>" href="history.php?sentiment=<?= h($opt) ?>"><?= h($opt) ?></a>
      <?php endforeach; ?>
    </div>
  </div>

  <?php if (empty($rows)): ?>
    <p class="muted"><?= h(t('No feedback records match the current filter.', 'ምንም አስተያየት አልተገኘም።')) ?></p>
  <?php else: ?>
    <table>
      <thead>
        <tr>
          <th><?= h(t('Subject & Unit', 'ርዕስ እና ክፍል')) ?></th>
          <th><?= h(t('Sentiment', 'ስሜት')) ?></th>
          <th><?= h(t('Topic', 'ርዕሰ ጉዳይ')) ?></th>
          <th><?= h(t('Status', 'ሁኔታ')) ?></th>
          <th><?= h(t('Date', 'ቀን')) ?></th>
        </tr>
      </thead>
      <tbody>
        <?php foreach ($rows as $row): ?>
          <?php
            $id = $isStaff ? $row['id'] : $row['feedback_id'];
            $sent = (string)$row['sentiment'];
            $badgeClass = $sent === 'POSITIVE' ? 'badge-positive' : ($sent === 'NEGATIVE' ? 'badge-negative' : 'badge-neutral');
          ?>
          <tr>
            <td>
              <a href="feedback_detail.php?id=<?= urlencode((string)$id) ?>" style="font-weight:600;color:var(--uog-navy);">
                <?= h($row['subject']) ?>
              </a>
              <div class="muted"><?= h($row['department_name']) ?> • <?= h($row['category']) ?> • <?= (int)$row['rating'] ?>/5</div>
            </td>
            <td><span class="badge <?= $badgeClass ?>"><?= h($sent) ?> <?= (int)round(((float)$row['sentiment_confidence']) * 100) ?>%</span></td>
            <td><?= h($row['topic']) ?></td>
            <td><span class="badge badge-gold"><?= h($row['status']) ?></span></td>
            <td class="muted"><?= h(substr((string)$row['created_at'], 0, 10)) ?></td>
          </tr>
        <?php endforeach; ?>
      </tbody>
    </table>
  <?php endif; ?>
</div>
<?php require __DIR__ . '/includes/footer.php'; ?>
