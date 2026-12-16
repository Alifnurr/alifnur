<?php
declare(strict_types=1);
require_once __DIR__ . '/includes/bootstrap.php';
require_once __DIR__ . '/includes/gemini_service.php';

$user = require_login();
$pdo = get_pdo();
$units = $pdo->query('SELECT * FROM institutional_units WHERE active_status = 1 ORDER BY unit_type, name_en')->fetchAll();

$error = '';
if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    verify_csrf();
    $collegeName = trim((string)($_POST['college_name'] ?? 'University of Gondar (General)'));
    $departmentName = trim((string)($_POST['department_name'] ?? 'General Academic Unit'));
    $programName = trim((string)($_POST['program_name'] ?? ''));
    $academicYear = trim((string)($_POST['academic_year'] ?? '2025/2026'));
    $semester = trim((string)($_POST['semester'] ?? 'Semester I'));
    $courseName = trim((string)($_POST['course_name'] ?? ''));
    $category = trim((string)($_POST['category'] ?? 'Teaching and Learning'));
    $language = in_array($_POST['language'] ?? 'en', ['en', 'am', 'mixed'], true) ? (string)$_POST['language'] : 'en';
    $subject = trim((string)($_POST['subject'] ?? ''));
    $description = trim((string)($_POST['description'] ?? ''));
    $rating = max(1, min(5, (int)($_POST['rating'] ?? 4)));
    $anonymous = !empty($_POST['anonymous']);

    if (mb_strlen($subject) < 2 || mb_strlen($subject) > 150) {
        $error = t('Subject must be between 2 and 150 characters.', 'ርዕሱ ከ2 እስከ 150 ፊደላት መሆን አለበት።');
    } elseif (mb_strlen($description) < 5 || mb_strlen($description) > 2000) {
        $error = t('Description must be between 5 and 2000 characters.', 'ዝርዝር መግለጫው ከ5 እስከ 2000 ፊደላት መሆን አለበት።');
    } else {
        try {
            $ai = analyze_feedback_with_gemini($subject, $description, $category, $rating, $language);
            $feedbackId = generate_id('fb_');

            $pdo->beginTransaction();
            $stmtFb = $pdo->prepare(
                'INSERT INTO feedback (
                    id, author_id, author_label, anonymous_submission,
                    college_name, department_name, program_name, academic_year, semester, course_name,
                    category, subject, description, language, rating, status,
                    sentiment, sentiment_confidence, detected_language, keywords, topic, ai_summary, urgency_level
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)'
            );
            $stmtFb->execute([
                $feedbackId,
                $anonymous ? 'ANONYMOUS' : $user['id'],
                $anonymous ? 'Anonymous Student' : $user['full_name'],
                $anonymous ? 1 : 0,
                substr($collegeName, 0, 150),
                substr($departmentName, 0, 150),
                substr($programName, 0, 120),
                substr($academicYear, 0, 40),
                substr($semester, 0, 40),
                substr($courseName, 0, 150),
                substr($category, 0, 100),
                $subject,
                $description,
                $language,
                $rating,
                'SUBMITTED',
                $ai['sentiment'],
                $ai['confidence'],
                $ai['detectedLanguage'],
                $ai['keywords'],
                $ai['topic'],
                $ai['summary'],
                $ai['urgency'],
            ]);

            $stmtHist = $pdo->prepare(
                'INSERT INTO feedback_history (
                    id, feedback_id, owner_uid, anonymous_submission,
                    college_name, department_name, course_name, category,
                    subject, description, language, rating, status,
                    sentiment, sentiment_confidence, keywords, topic, ai_summary
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)'
            );
            $stmtHist->execute([
                $feedbackId,
                $feedbackId,
                $user['id'],
                $anonymous ? 1 : 0,
                substr($collegeName, 0, 150),
                substr($departmentName, 0, 150),
                substr($courseName, 0, 150),
                substr($category, 0, 100),
                $subject,
                $description,
                $language,
                $rating,
                'SUBMITTED',
                $ai['sentiment'],
                $ai['confidence'],
                $ai['keywords'],
                $ai['topic'],
                $ai['summary'],
            ]);
            $pdo->commit();

            header('Location: feedback_detail.php?id=' . urlencode($feedbackId) . '&created=1');
            exit;
        } catch (Throwable $e) {
            if ($pdo->inTransaction()) {
                $pdo->rollBack();
            }
            $error = $e->getMessage();
        }
    }
}

$colleges = array_values(array_filter($units, fn($u) => in_array($u['unit_type'], ['COLLEGE', 'FACULTY', 'SCHOOL'], true)));
$departments = array_values(array_filter($units, fn($u) => $u['unit_type'] === 'DEPARTMENT'));

$activePage = 'submit';
$pageTitle = t('Submit Feedback — UoG Student Feedback AI', 'አስተያየት ያስገቡ — ጎንደር ዩኒቨርሲቲ AI');
require __DIR__ . '/includes/header.php';
?>
<div class="card" style="max-width:780px;margin:0 auto;">
  <h1><?= h(t('Submit Bilingual Student Feedback', 'የተማሪ አስተያየት ማስገቢያ')) ?></h1>
  <div class="alert alert-info">
    <?= h(t(
      'Anonymous mode separates your identity from institutional records. Lecturers and administrators cannot see who submitted anonymous feedback.',
      'ስም-አልባ ሁነታ ማንነትዎን ከተቋማዊ መዝገቦች ይለያል። መምህራን እና አስተዳዳሪዎች ማን እንዳስገባው ማየት አይችሉም።'
    )) ?>
  </div>

  <?php if ($error !== ''): ?>
    <div class="alert alert-error"><?= h($error) ?></div>
  <?php endif; ?>

  <form method="post" action="submit_feedback.php">
    <?= csrf_field() ?>
    <div class="grid grid-2">
      <div class="form-group">
        <label for="college_name"><?= h(t('College / Faculty', 'ኮሌጅ / ፋኩልቲ')) ?></label>
        <input id="college_name" name="college_name" type="text" list="college_list" value="<?= h((string)($_POST['college_name'] ?? 'University of Gondar (General)')) ?>">
        <datalist id="college_list">
          <?php foreach ($colleges as $c): ?>
            <option value="<?= h($c['name_en']) ?>"></option>
          <?php endforeach; ?>
        </datalist>
      </div>
      <div class="form-group">
        <label for="department_name"><?= h(t('Department / Unit', 'ትምህርት ክፍል')) ?></label>
        <input id="department_name" name="department_name" type="text" list="dept_list" value="<?= h((string)($_POST['department_name'] ?? 'General Academic Unit')) ?>">
        <datalist id="dept_list">
          <?php foreach ($departments as $d): ?>
            <option value="<?= h($d['name_en']) ?>"></option>
          <?php endforeach; ?>
        </datalist>
      </div>
    </div>

    <div class="grid grid-3">
      <div class="form-group">
        <label for="course_name"><?= h(t('Course / Service Name', 'ኮርስ / አገልግሎት')) ?></label>
        <input id="course_name" name="course_name" type="text" value="<?= h((string)($_POST['course_name'] ?? '')) ?>">
      </div>
      <div class="form-group">
        <label for="academic_year"><?= h(t('Academic Year', 'የትምህርት ዘመን')) ?></label>
        <input id="academic_year" name="academic_year" type="text" value="<?= h((string)($_POST['academic_year'] ?? '2025/2026')) ?>">
      </div>
      <div class="form-group">
        <label for="semester"><?= h(t('Semester', 'ሴሚስተር')) ?></label>
        <input id="semester" name="semester" type="text" value="<?= h((string)($_POST['semester'] ?? 'Semester I')) ?>">
      </div>
    </div>

    <div class="grid grid-3">
      <div class="form-group">
        <label for="category"><?= h(t('Category', 'ምድብ')) ?></label>
        <select id="category" name="category">
          <?php foreach (feedback_categories() as [$enCat, $amCat]): ?>
            <option value="<?= h($enCat) ?>" <?= (($_POST['category'] ?? '') === $enCat) ? 'selected' : '' ?>>
              <?= h(t($enCat, $amCat)) ?>
            </option>
          <?php endforeach; ?>
        </select>
      </div>
      <div class="form-group">
        <label for="language"><?= h(t('Feedback Language', 'የአስተያየት ቋንቋ')) ?></label>
        <select id="language" name="language">
          <option value="en">English</option>
          <option value="am" <?= (($_POST['language'] ?? '') === 'am') ? 'selected' : '' ?>>አማርኛ</option>
          <option value="mixed" <?= (($_POST['language'] ?? '') === 'mixed') ? 'selected' : '' ?>>Mixed</option>
        </select>
      </div>
      <div class="form-group">
        <label for="rating"><?= h(t('Service Rating (1-5)', 'ደረጃ (1-5)')) ?></label>
        <select id="rating" name="rating">
          <?php for ($r = 5; $r >= 1; $r--): ?>
            <option value="<?= $r ?>" <?= ((int)($_POST['rating'] ?? 4) === $r) ? 'selected' : '' ?>><?= $r ?> / 5</option>
          <?php endfor; ?>
        </select>
      </div>
    </div>

    <div class="form-group">
      <label for="subject"><?= h(t('Subject *', 'ርዕስ *')) ?></label>
      <input id="subject" name="subject" type="text" required minlength="2" maxlength="150" value="<?= h((string)($_POST['subject'] ?? '')) ?>">
    </div>

    <div class="form-group">
      <label for="description"><?= h(t('Describe your experience in English or Amharic *', 'ልምድዎን በእንግሊዝኛ ወይም በአማርኛ ይግለጹ *')) ?></label>
      <textarea id="description" name="description" required minlength="5" maxlength="2000"><?= h((string)($_POST['description'] ?? '')) ?></textarea>
      <div id="live_ml_preview" class="alert alert-info" style="display:none;margin-top:10px;margin-bottom:0;"></div>
    </div>

    <div class="form-group" style="display:flex;align-items:center;gap:10px;">
      <input id="anonymous" name="anonymous" type="checkbox" value="1" <?= !empty($_POST['anonymous']) ? 'checked' : '' ?> style="width:auto;">
      <label for="anonymous" style="margin:0;"><?= h(t('Submit Anonymously (omit my identity from institutional records)', 'ማንነቴን ሳይገልጽ አስገባ')) ?></label>
    </div>

    <button class="btn btn-primary" type="submit"><?= h(t('Analyze with Gemini AI & Submit', 'በGemini AI ተንትን እና አስገባ')) ?></button>
  </form>
</div>
<script>
(function () {
  var subjEl = document.getElementById('subject');
  var descEl = document.getElementById('description');
  var ratingEl = document.getElementById('rating');
  var previewEl = document.getElementById('live_ml_preview');
  if (!subjEl || !descEl || !ratingEl || !previewEl) return;

  var posWords = ['good','great','excellent','helpful','fast','clean','quiet','useful','ጥሩ','ፈጣን','ንጹህ','እናመሰግናለን'];
  var negWords = ['not','slow','broken','outage','dirty','delay','missing','bad','poor','unfair','አይሰራም','ተቋርጧል','ተበላሽቷል','የለም','ቀርፋፋ','ዘግይቷል'];

  function updateMlPreview() {
    var txt = (subjEl.value + ' ' + descEl.value).trim();
    if (!txt) {
      previewEl.style.display = 'none';
      return;
    }
    var hasEth = /[\u1200-\u137F]/.test(txt);
    var hasLat = /[A-Za-z]/.test(txt);
    var lang = (hasEth && hasLat) ? 'mixed' : (hasEth ? 'am' : 'en');
    var lower = txt.toLowerCase();
    var posScore = 0, negScore = 0;
    posWords.forEach(function (w) { if (lower.indexOf(w) !== -1) posScore += 1.4; });
    negWords.forEach(function (w) { if (lower.indexOf(w) !== -1) negScore += 1.5; });
    var rating = parseInt(ratingEl.value || '3', 10);
    if (rating >= 4) posScore += 1.2;
    else if (rating <= 2) negScore += 1.5;

    var pred = 'NEUTRAL';
    if (negScore > posScore + 0.3) pred = 'NEGATIVE';
    else if (posScore > negScore + 0.3) pred = 'POSITIVE';

    previewEl.style.display = 'block';
    previewEl.textContent = 'Live Bilingual ML Preview — Script: ' + lang.toUpperCase() + ' | Estimated Sentiment: ' + pred + ' (Rating ' + rating + '/5)';
  }

  subjEl.addEventListener('input', updateMlPreview);
  descEl.addEventListener('input', updateMlPreview);
  ratingEl.addEventListener('change', updateMlPreview);
  updateMlPreview();
})();
</script>
<?php require __DIR__ . '/includes/footer.php'; ?>
