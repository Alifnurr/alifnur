<?php
declare(strict_types=1);
require_once __DIR__ . '/includes/bootstrap.php';

$user = require_login();
require_staff($user);
$pdo = get_pdo();

$deptFilter = trim((string)($_GET['department'] ?? ''));
if ($deptFilter !== '') {
    $stmt = $pdo->prepare('SELECT * FROM feedback WHERE department_name = ? ORDER BY created_at DESC');
    $stmt->execute([$deptFilter]);
    $entries = $stmt->fetchAll();
} else {
    $entries = $pdo->query('SELECT * FROM feedback ORDER BY created_at DESC')->fetchAll();
}

$departments = $pdo->query('SELECT DISTINCT department_name FROM feedback WHERE department_name <> "" ORDER BY department_name')->fetchAll(PDO::FETCH_COLUMN);

$activePage = 'reports';
$pageTitle = t('Reports — UoG Student Feedback AI', 'ሪፖርቶች — ጎንደር ዩኒቨርሲቲ AI');
require __DIR__ . '/includes/header.php';
?>
<div class="card no-print" style="margin-bottom:20px;">
  <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;">
    <h1 style="margin:0;"><?= h(t('Institutional Reports & Export', 'ተቋማዊ ሪፖርቶች')) ?></h1>
    <div style="display:flex;gap:10px;flex-wrap:wrap;">
      <a class="btn btn-primary" href="export_csv.php?department=<?= urlencode($deptFilter) ?>"><?= h(t('Export Excel (CSV)', 'Excel (CSV) አውርድ')) ?></a>
      <button class="btn btn-gold" type="button" onclick="window.print()"><?= h(t('Print / Save as PDF', 'አትም / PDF አስቀምጥ')) ?></button>
    </div>
  </div>
  <form method="get" action="reports.php" style="margin-top:14px;display:flex;gap:10px;flex-wrap:wrap;align-items:center;">
    <select name="department" style="max-width:320px;">
      <option value=""><?= h(t('All Departments', 'ሁሉም ትምህርት ክፍሎች')) ?></option>
      <?php foreach ($departments as $d): ?>
        <option value="<?= h((string)$d) ?>" <?= $deptFilter === $d ? 'selected' : '' ?>><?= h((string)$d) ?></option>
      <?php endforeach; ?>
    </select>
    <button class="btn btn-outline" type="submit"><?= h(t('Filter', 'አጣራ')) ?></button>
  </form>
</div>

<div class="card">
  <h2><?= h(t('University of Gondar — Feedback Report', 'ጎንደር ዩኒቨርሲቲ — የአስተያየት ሪፖርት')) ?></h2>
  <p class="muted"><?= h(t('Scope:', 'ወሰን:')) ?> <?= h($deptFilter !== '' ? $deptFilter : t('All Departments', 'ሁሉም ክፍሎች')) ?> | <?= h(t('Records:', 'መዝገቦች:')) ?> <?= count($entries) ?></p>
  <table>
    <thead>
      <tr>
        <th><?= h(t('Date', 'ቀን')) ?></th>
        <th><?= h(t('Department', 'ክፍል')) ?></th>
        <th><?= h(t('Subject', 'ርዕስ')) ?></th>
        <th><?= h(t('Sentiment', 'ስሜት')) ?></th>
        <th><?= h(t('Rating', 'ደረጃ')) ?></th>
        <th><?= h(t('Status', 'ሁኔታ')) ?></th>
      </tr>
    </thead>
    <tbody>
      <?php foreach ($entries as $e): ?>
        <tr>
          <td><?= h(substr((string)$e['created_at'], 0, 10)) ?></td>
          <td><?= h($e['department_name']) ?></td>
          <td><?= h($e['subject']) ?></td>
          <td><?= h($e['sentiment']) ?></td>
          <td><?= (int)$e['rating'] ?>/5</td>
          <td><?= h($e['status']) ?></td>
        </tr>
      <?php endforeach; ?>
    </tbody>
  </table>
</div>
<?php require __DIR__ . '/includes/footer.php'; ?>
