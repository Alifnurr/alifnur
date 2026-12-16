<?php
declare(strict_types=1);
require_once __DIR__ . '/includes/bootstrap.php';

$user = require_login();
require_admin($user);
$pdo = get_pdo();
$msg = '';
$error = '';

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    verify_csrf();
    $action = (string)($_POST['action'] ?? '');

    if ($action === 'update_role') {
        $targetId = (string)($_POST['target_id'] ?? '');
        $role = (string)($_POST['role'] ?? 'STUDENT');
        $active = !empty($_POST['active_status']) ? 1 : 0;
        if (in_array($role, ['STUDENT', 'LECTURER', 'DEPARTMENT_HEAD', 'COLLEGE_ADMIN', 'SYSTEM_ADMIN'], true)) {
            $pdo->prepare('UPDATE users SET role = ?, active_status = ? WHERE id = ?')->execute([$role, $active, $targetId]);
            log_audit($pdo, $user, 'UPDATE_USER_ROLE', 'users', $targetId, "Updated role=$role, active=$active");
            $msg = t('User role updated.', 'የተጠቃሚ ሚና ተዘምኗል።');
        }
    } elseif ($action === 'add_unit') {
        $unitType = (string)($_POST['unit_type'] ?? 'DEPARTMENT');
        $code = trim((string)($_POST['code'] ?? ''));
        $nameEn = trim((string)($_POST['name_en'] ?? ''));
        $nameAm = trim((string)($_POST['name_am'] ?? ''));
        if ($code === '' || mb_strlen($nameEn) < 2) {
            $error = t('Code and English name are required.', 'ኮድ እና የእንግሊዝኛ ስም ያስፈልጋሉ።');
        } else {
            $unitId = generate_id('unit_');
            $pdo->prepare(
                'INSERT INTO institutional_units (id, unit_type, code, name_en, name_am, active_status, created_by_uid) VALUES (?, ?, ?, ?, ?, 1, ?)'
            )->execute([$unitId, $unitType, substr($code, 0, 50), substr($nameEn, 0, 180), substr($nameAm !== '' ? $nameAm : $nameEn, 0, 180), $user['id']]);
            log_audit($pdo, $user, 'CREATE_UNIT', 'institutional_units', $unitId, "Created $unitType: $nameEn");
            $msg = t('Institutional unit added.', 'ተቋማዊ ክፍል ታክሏል።');
        }
    } elseif ($action === 'publish_announcement') {
        $titleEn = trim((string)($_POST['title_en'] ?? ''));
        $titleAm = trim((string)($_POST['title_am'] ?? ''));
        $messageEn = trim((string)($_POST['message_en'] ?? ''));
        if (mb_strlen($titleEn) < 2 || mb_strlen($messageEn) < 2) {
            $error = t('Announcement title and message are required.', 'ርዕስ እና መልእክት ያስፈልጋሉ።');
        } else {
            $nid = generate_id('ntf_');
            $pdo->prepare(
                'INSERT INTO notifications (id, title_en, title_am, message_en, message_am, audience_scope, created_by_uid) VALUES (?, ?, ?, ?, ?, "PUBLIC_ANNOUNCEMENT", ?)'
            )->execute([$nid, $titleEn, $titleAm !== '' ? $titleAm : $titleEn, $messageEn, $messageEn, $user['id']]);
            log_audit($pdo, $user, 'PUBLISH_ANNOUNCEMENT', 'notifications', $nid, $titleEn);
            $msg = t('Announcement published.', 'ማስታወቂያ ታትሟል።');
        }
    } elseif ($action === 'seed_demo') {
        $units = [
            ['demo_col_inf', 'COLLEGE', 'COL_INFORMATICS', 'Informatics (Sample)', 'ኢንፎርማቲክስ ኮሌጅ (ናሙና)'],
            ['demo_dept_cs', 'DEPARTMENT', 'DEPT_CS', 'Computer Science (Sample)', 'ኮምፒውተር ሳይንስ (ናሙና)'],
            ['demo_dept_is', 'DEPARTMENT', 'DEPT_IS', 'Information Systems (Sample)', 'ኢንፎርሜሽን ሲስተምስ (ናሙና)'],
        ];
        $insUnit = $pdo->prepare(
            'INSERT IGNORE INTO institutional_units (id, unit_type, code, name_en, name_am, active_status, demo_data, created_by_uid) VALUES (?, ?, ?, ?, ?, 1, 1, ?)'
        );
        foreach ($units as [$id, $type, $code, $en, $am]) {
            $insUnit->execute([$id, $type, $code, $en, $am, $user['id']]);
        }
        $msg = t('Sample institutional units seeded.', 'የናሙና ተቋማዊ ክፍሎች ተጨምረዋል።');
    }
}

$users = $pdo->query('SELECT id, full_name, email, role, active_status FROM users ORDER BY full_name')->fetchAll();
$units = $pdo->query('SELECT * FROM institutional_units ORDER BY unit_type, name_en')->fetchAll();
$logs = $pdo->query('SELECT * FROM audit_logs ORDER BY created_at DESC LIMIT 20')->fetchAll();

$activePage = 'admin';
$pageTitle = t('Admin Console — UoG Student Feedback AI', 'የአስተዳዳሪ ክፍል — ጎንደር ዩኒቨርሲቲ AI');
require __DIR__ . '/includes/header.php';
?>
<h1><?= h(t('System Administration', 'የስርዓት አስተዳደር')) ?></h1>
<?php if ($msg !== ''): ?><div class="alert alert-success"><?= h($msg) ?></div><?php endif; ?>
<?php if ($error !== ''): ?><div class="alert alert-error"><?= h($error) ?></div><?php endif; ?>

<div class="grid grid-2" style="margin-bottom:20px;">
  <section class="card">
    <h2><?= h(t('Add Institutional Unit', 'ተቋማዊ ክፍል ጨምር')) ?></h2>
    <form method="post" action="admin.php">
      <?= csrf_field() ?>
      <input type="hidden" name="action" value="add_unit">
      <div class="form-group">
        <label><?= h(t('Unit Type', 'ዓይነት')) ?></label>
        <select name="unit_type">
          <?php foreach (['COLLEGE', 'FACULTY', 'SCHOOL', 'DEPARTMENT', 'PROGRAM', 'COURSE', 'STUDENT_SERVICE', 'ADMIN_SERVICE'] as $ut): ?>
            <option value="<?= $ut ?>"><?= $ut ?></option>
          <?php endforeach; ?>
        </select>
      </div>
      <div class="form-group"><label><?= h(t('Code', 'ኮድ')) ?></label><input name="code" type="text" required></div>
      <div class="form-group"><label><?= h(t('Name (English)', 'ስም (እንግሊዝኛ)')) ?></label><input name="name_en" type="text" required></div>
      <div class="form-group"><label><?= h(t('Name (Amharic)', 'ስም (አማርኛ)')) ?></label><input name="name_am" type="text"></div>
      <button class="btn btn-primary" type="submit"><?= h(t('Save Unit', 'አስቀምጥ')) ?></button>
    </form>
    <form method="post" action="admin.php" style="margin-top:12px;">
      <?= csrf_field() ?>
      <input type="hidden" name="action" value="seed_demo">
      <button class="btn btn-outline" type="submit"><?= h(t('Load Sample UoG Units', 'የናሙና ክፍሎችን ጫን')) ?></button>
    </form>
  </section>

  <section class="card">
    <h2><?= h(t('Publish Announcement', 'ማስታወቂያ አውጣ')) ?></h2>
    <form method="post" action="admin.php">
      <?= csrf_field() ?>
      <input type="hidden" name="action" value="publish_announcement">
      <div class="form-group"><label><?= h(t('Title (English)', 'ርዕስ (እንግሊዝኛ)')) ?></label><input name="title_en" type="text" required></div>
      <div class="form-group"><label><?= h(t('Title (Amharic)', 'ርዕስ (አማርኛ)')) ?></label><input name="title_am" type="text"></div>
      <div class="form-group"><label><?= h(t('Message', 'መልእክት')) ?></label><textarea name="message_en" required></textarea></div>
      <button class="btn btn-gold" type="submit"><?= h(t('Publish', 'አትም')) ?></button>
    </form>
  </section>
</div>

<section class="card" style="margin-bottom:20px;">
  <h2><?= h(t('User & Role Management', 'የተጠቃሚዎች እና ሚና አስተዳደር')) ?></h2>
  <table>
    <thead><tr><th><?= h(t('Name', 'ስም')) ?></th><th><?= h(t('Email', 'ኢሜይል')) ?></th><th><?= h(t('Role & Status', 'ሚና እና ሁኔታ')) ?></th></tr></thead>
    <tbody>
      <?php foreach ($users as $u): ?>
        <tr>
          <td><?= h($u['full_name']) ?></td>
          <td><?= h($u['email']) ?></td>
          <td>
            <form method="post" action="admin.php" style="display:flex;gap:8px;align-items:center;flex-wrap:wrap;">
              <?= csrf_field() ?>
              <input type="hidden" name="action" value="update_role">
              <input type="hidden" name="target_id" value="<?= h($u['id']) ?>">
              <select name="role" style="width:auto;">
                <?php foreach (['STUDENT', 'LECTURER', 'DEPARTMENT_HEAD', 'COLLEGE_ADMIN', 'SYSTEM_ADMIN'] as $rl): ?>
                  <option value="<?= $rl ?>" <?= $u['role'] === $rl ? 'selected' : '' ?>><?= $rl ?></option>
                <?php endforeach; ?>
              </select>
              <label style="margin:0;display:flex;align-items:center;gap:4px;">
                <input type="checkbox" name="active_status" value="1" <?= (int)$u['active_status'] === 1 ? 'checked' : '' ?> style="width:auto;"> Active
              </label>
              <button class="btn btn-outline" type="submit"><?= h(t('Save', 'አስቀምጥ')) ?></button>
            </form>
          </td>
        </tr>
      <?php endforeach; ?>
    </tbody>
  </table>
</section>

<section class="card">
  <h2><?= h(t('Recent Audit Logs', 'የኦዲት መዝገቦች')) ?></h2>
  <table>
    <thead><tr><th><?= h(t('Action', 'ድርጊት')) ?></th><th><?= h(t('Actor', 'ፈጻሚ')) ?></th><th><?= h(t('Details', 'ዝርዝር')) ?></th><th><?= h(t('Time', 'ጊዜ')) ?></th></tr></thead>
    <tbody>
      <?php foreach ($logs as $l): ?>
        <tr>
          <td><strong><?= h($l['action']) ?></strong></td>
          <td><?= h($l['actor_email']) ?></td>
          <td><?= h($l['details']) ?></td>
          <td class="muted"><?= h((string)$l['created_at']) ?></td>
        </tr>
      <?php endforeach; ?>
    </tbody>
  </table>
</section>
<?php require __DIR__ . '/includes/footer.php'; ?>
