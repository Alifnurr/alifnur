<?php
declare(strict_types=1);
require_once __DIR__ . '/includes/bootstrap.php';

if (current_user() !== null) {
    header('Location: dashboard.php');
    exit;
}

$error = '';
$mode = ($_GET['mode'] ?? $_POST['mode'] ?? 'login') === 'register' ? 'register' : 'login';

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    verify_csrf();
    $pdo = get_pdo();
    $email = strtolower(trim((string)($_POST['email'] ?? '')));
    $password = (string)($_POST['password'] ?? '');

    if ($mode === 'register') {
        $fullName = trim((string)($_POST['full_name'] ?? ''));
        if (mb_strlen($fullName) < 2 || mb_strlen($fullName) > 100) {
            $error = t('Full name must be 2 to 100 characters.', 'ሙሉ ስም ከ2 እስከ 100 ፊደላት መሆን አለበት።');
        } elseif (!filter_var($email, FILTER_VALIDATE_EMAIL)) {
            $error = t('Please enter a valid email address.', 'እባክዎ ትክክለኛ ኢሜይል ያስገቡ።');
        } elseif (strlen($password) < 8) {
            $error = t('Password must be at least 8 characters.', 'የይለፍ ቃል ቢያንስ 8 ቁምፊዎች መሆን አለበት።');
        } else {
            $check = $pdo->prepare('SELECT id FROM users WHERE email = ? LIMIT 1');
            $check->execute([$email]);
            if ($check->fetch()) {
                $error = t('An account with this email already exists.', 'በዚህ ኢሜይል የተመዘገበ መለያ አለ።');
            } else {
                $bootstrapEmail = strtolower(env_val('ADMIN_BOOTSTRAP_EMAIL', 'amantoper6@gmail.com'));
                $role = ($bootstrapEmail !== '' && hash_equals($bootstrapEmail, $email)) ? 'SYSTEM_ADMIN' : 'STUDENT';
                $uid = generate_id('usr_');
                $hash = password_hash($password, PASSWORD_DEFAULT);
                $stmt = $pdo->prepare(
                    'INSERT INTO users (id, full_name, email, password_hash, role, preferred_language) VALUES (?, ?, ?, ?, ?, ?)'
                );
                $stmt->execute([$uid, $fullName, $email, $hash, $role, is_amharic() ? 'am' : 'en']);
                session_regenerate_id(true);
                $_SESSION['user_id'] = $uid;
                header('Location: dashboard.php');
                exit;
            }
        }
    } else {
        if (!filter_var($email, FILTER_VALIDATE_EMAIL) || $password === '') {
            $error = t('Email and password are required.', 'ኢሜይል እና የይለፍ ቃል ያስፈልጋሉ።');
        } else {
            $stmt = $pdo->prepare('SELECT * FROM users WHERE email = ? LIMIT 1');
            $stmt->execute([$email]);
            $user = $stmt->fetch();
            if (!$user || !password_verify($password, (string)$user['password_hash'])) {
                $error = t('Invalid email or password.', 'የተሳሳተ ኢሜይል ወይም የይለፍ ቃል');
            } elseif ((int)$user['active_status'] !== 1) {
                $error = t('This account has been deactivated.', 'ይህ መለያ ታግዷል።');
            } else {
                session_regenerate_id(true);
                $_SESSION['user_id'] = $user['id'];
                $_SESSION['lang'] = $user['preferred_language'] === 'am' ? 'am' : 'en';
                header('Location: dashboard.php');
                exit;
            }
        }
    }
}

$pageTitle = t('Login & Registration — UoG Student Feedback AI', 'መግቢያ እና ምዝገባ — ጎንደር ዩኒቨርሲቲ AI');
require __DIR__ . '/includes/header.php';
?>
<div class="grid grid-2" style="align-items:start;">
  <section class="card">
    <span class="badge badge-gold"><?= h(t('University of Gondar • Bilingual AI', 'ጎንደር ዩኒቨርሲቲ • ሁለት ቋንቋ AI')) ?></span>
    <h1 style="margin-top:10px;"><?= h(t('AI-Powered Student Feedback & Decision Support', 'በAI የተደገፈ የተማሪዎች አስተያየት እና የውሳኔ ድጋፍ')) ?></h1>
    <p class="muted">
      <?= h(t(
        'Submit constructive feedback in English or Amharic, optionally anonymously, and help departments act faster with Gemini sentiment analysis.',
        'በእንግሊዝኛ ወይም በአማርኛ አስተያየትዎን (በሚስጥርም ጭምር) ያቅርቡ። በGemini AI ትንተና ክፍሎች ፈጣን ውሳኔ እንዲወስዱ ያግዛሉ።'
      )) ?>
    </p>
    <ul>
      <li><?= h(t('Bilingual English & Amharic sentiment + urgency classification', 'በእንግሊዝኛ እና በአማርኛ የስሜት እና የአስቸኳይነት ትንተና')) ?></li>
      <li><?= h(t('Privacy-separated anonymous student feedback records', 'ማንነትን የሚጠብቅ ሚስጥራዊ አስተያየት አሰጣጥ')) ?></li>
      <li><?= h(t('5-role institutional workflow & CSV/printable reporting', 'ባለ 5 የስራ ሚና አሰራር እና የExcel/PDF ሪፖርት')) ?></li>
    </ul>
  </section>

  <section class="card">
    <div style="display:flex;gap:8px;margin-bottom:16px;">
      <a class="btn <?= $mode === 'login' ? 'btn-primary' : 'btn-outline' ?>" href="index.php?mode=login">
        <?= h(t('Sign In', 'ግባ')) ?>
      </a>
      <a class="btn <?= $mode === 'register' ? 'btn-primary' : 'btn-outline' ?>" href="index.php?mode=register">
        <?= h(t('Create Account', 'አዲስ መለያ')) ?>
      </a>
    </div>

    <?php if ($error !== ''): ?>
      <div class="alert alert-error"><?= h($error) ?></div>
    <?php endif; ?>

    <form method="post" action="index.php?mode=<?= h($mode) ?>">
      <?= csrf_field() ?>
      <input type="hidden" name="mode" value="<?= h($mode) ?>">

      <?php if ($mode === 'register'): ?>
        <div class="form-group">
          <label for="full_name"><?= h(t('Full Name', 'ሙሉ ስም')) ?></label>
          <input id="full_name" name="full_name" type="text" required minlength="2" maxlength="100" value="<?= h((string)($_POST['full_name'] ?? '')) ?>">
        </div>
      <?php endif; ?>

      <div class="form-group">
        <label for="email"><?= h(t('Email Address', 'ኢሜይል')) ?></label>
        <input id="email" name="email" type="email" required value="<?= h((string)($_POST['email'] ?? '')) ?>">
      </div>

      <div class="form-group">
        <label for="password"><?= h(t('Password', 'የይለፍ ቃል')) ?></label>
        <input id="password" name="password" type="password" required minlength="8">
      </div>

      <button class="btn btn-primary" type="submit" style="width:100%;">
        <?= h($mode === 'register' ? t('Create Account', 'ይመዝገቡ') : t('Sign In', 'ይግቡ')) ?>
      </button>
    </form>
  </section>
</div>
<?php require __DIR__ . '/includes/footer.php'; ?>
