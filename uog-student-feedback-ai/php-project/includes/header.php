<?php
declare(strict_types=1);
$user = current_user();
$activePage = $activePage ?? '';
$pageTitle = $pageTitle ?? 'UoG Student Feedback AI';
$langNext = is_amharic() ? 'en' : 'am';
$langLabel = is_amharic() ? 'English' : 'አማርኛ';
?>
<!doctype html>
<html lang="<?= is_amharic() ? 'am' : 'en' ?>">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title><?= h($pageTitle) ?></title>
  <link rel="stylesheet" href="assets/style.css">
</head>
<body>
<header class="topbar">
  <a class="brand" href="<?= $user ? 'dashboard.php' : 'index.php' ?>">
    <span class="brand-badge">UoG AI</span>
    <span><?= h(t('University of Gondar Feedback AI', 'የጎንደር ዩኒቨርሲቲ አስተያየት AI')) ?></span>
  </a>
  <nav class="nav-links">
    <?php if ($user): ?>
      <a href="dashboard.php" class="<?= $activePage === 'dashboard' ? 'active' : '' ?>"><?= h(t('Dashboard', 'ዳሽቦርድ')) ?></a>
      <a href="submit_feedback.php" class="<?= $activePage === 'submit' ? 'active' : '' ?>"><?= h(t('Submit Feedback', 'አስተያየት ስጥ')) ?></a>
      <a href="history.php" class="<?= $activePage === 'history' ? 'active' : '' ?>"><?= h(t('Feedback', 'አስተያየቶች')) ?></a>
      <?php if ($user['role'] !== 'STUDENT'): ?>
        <a href="analytics.php" class="<?= $activePage === 'analytics' ? 'active' : '' ?>"><?= h(t('Analytics', 'ትንታኔ')) ?></a>
        <a href="ai_insights.php" class="<?= $activePage === 'ai_insights' ? 'active' : '' ?>"><?= h(t('ML & AI Assistant', 'ML እና AI')) ?></a>
        <a href="decisions.php" class="<?= $activePage === 'decisions' ? 'active' : '' ?>"><?= h(t('Decisions', 'ውሳኔዎች')) ?></a>
        <a href="reports.php" class="<?= $activePage === 'reports' ? 'active' : '' ?>"><?= h(t('Reports', 'ሪፖርቶች')) ?></a>
      <?php endif; ?>
      <?php if ($user['role'] === 'SYSTEM_ADMIN'): ?>
        <a href="admin.php" class="<?= $activePage === 'admin' ? 'active' : '' ?>"><?= h(t('Admin', 'አስተዳዳሪ')) ?></a>
      <?php endif; ?>
      <a href="?lang=<?= h($langNext) ?>"><?= h($langLabel) ?></a>
      <form method="post" action="logout.php" style="display:inline;margin:0;">
        <?= csrf_field() ?>
        <button type="submit"><?= h(t('Sign Out', 'ውጣ')) ?></button>
      </form>
    <?php else: ?>
      <a href="?lang=<?= h($langNext) ?>"><?= h($langLabel) ?></a>
    <?php endif; ?>
  </nav>
</header>
<main class="container">
