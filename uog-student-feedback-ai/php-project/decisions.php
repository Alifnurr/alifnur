<?php
declare(strict_types=1);
require_once __DIR__ . '/includes/bootstrap.php';
require_once __DIR__ . '/includes/gemini_service.php';

$user = require_login();
require_staff($user);
$pdo = get_pdo();
$msg = '';
$error = '';

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    verify_csrf();
    $action = (string)($_POST['action'] ?? '');

    if ($action === 'generate') {
        $rows = $pdo->query('SELECT * FROM feedback ORDER BY created_at DESC LIMIT 35')->fetchAll();
        if (empty($rows)) {
            $error = t('No feedback records available to analyze.', 'የሚተነተን አስተያየት የለም።');
        } else {
            try {
                $drafts = generate_recommendations_with_gemini($rows, 'University of Gondar', is_amharic() ? 'am' : 'en');
                $ins = $pdo->prepare(
                    'INSERT INTO recommendations (id, problem_summary, ai_findings, recommendation_text, priority, status, source_type, department_name, category, evidence_count, created_by_uid)
                     VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)'
                );
                foreach ($drafts as $d) {
                    $prio = in_array($d['priority'] ?? '', ['CRITICAL', 'HIGH', 'MEDIUM', 'LOW'], true) ? $d['priority'] : 'HIGH';
                    $ins->execute([
                        generate_id('rec_'),
                        substr((string)$d['problemSummary'], 0, 500),
                        substr((string)$d['aiFindings'], 0, 1500),
                        substr((string)$d['recommendationText'], 0, 1500),
                        $prio,
                        'AI_SUGGESTED',
                        'AI_GENERATED',
                        substr((string)($d['departmentName'] ?? 'University of Gondar'), 0, 150),
                        substr((string)($d['category'] ?? 'General'), 0, 100),
                        max(1, (int)($d['evidenceCount'] ?? 1)),
                        $user['id'],
                    ]);
                }
                log_audit($pdo, $user, 'GENERATE_AI_RECOMMENDATIONS', 'recommendations', 'batch', 'Generated ' . count($drafts) . ' recommendations');
                $msg = t('Generated AI recommendations successfully.', 'የAI ምክረ ሀሳቦች በተሳካ ሁኔታ ተዘጋጅተዋል።');
            } catch (Throwable $e) {
                $error = $e->getMessage();
            }
        }
    } elseif ($action === 'update_status') {
        $recId = (string)($_POST['rec_id'] ?? '');
        $newStatus = (string)($_POST['status'] ?? 'UNDER_REVIEW');
        $notes = trim((string)($_POST['management_notes'] ?? ''));
        if (in_array($newStatus, ['AI_SUGGESTED', 'UNDER_REVIEW', 'APPROVED', 'IN_PROGRESS', 'IMPLEMENTED', 'REJECTED'], true)) {
            $sourceType = in_array($newStatus, ['APPROVED', 'IN_PROGRESS', 'IMPLEMENTED', 'REJECTED'], true) ? 'MANAGEMENT_DECISION' : 'AI_GENERATED';
            $pdo->prepare(
                'UPDATE recommendations SET status = ?, source_type = ?, management_notes = ?, approved_by_uid = ?, approved_by_name = ? WHERE id = ?'
            )->execute([$newStatus, $sourceType, substr($notes, 0, 1000), $user['id'], $user['full_name'], $recId]);
            log_audit($pdo, $user, 'DECISION_SUPPORT_ACTION', 'recommendations', $recId, "Updated status=$newStatus");
            $msg = t('Decision recommendation updated.', 'የውሳኔ ሁኔታ ተዘምኗል።');
        }
    }
}

$recs = $pdo->query('SELECT * FROM recommendations ORDER BY created_at DESC')->fetchAll();

$activePage = 'decisions';
$pageTitle = t('AI Decision Support — UoG Student Feedback AI', 'የAI ውሳኔ ድጋፍ — ጎንደር ዩኒቨርሲቲ AI');
require __DIR__ . '/includes/header.php';
?>
<div class="card" style="margin-bottom:20px;">
  <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;">
    <div>
      <h1 style="margin:0;"><?= h(t('AI Decision Support Recommendations', 'የAI የውሳኔ ድጋፍ ምክረ ሀሳቦች')) ?></h1>
      <p class="muted" style="margin:4px 0 0;"><?= h(t('Generate evidence-based recommendations from institutional feedback and record management actions.', 'ከተማሪዎች አስተያየት ላይ የተመሰረቱ የውሳኔ ሀሳቦችን በAI ያመንጩ።')) ?></p>
    </div>
    <form method="post" action="decisions.php">
      <?= csrf_field() ?>
      <input type="hidden" name="action" value="generate">
      <button class="btn btn-gold" type="submit"><?= h(t('Analyze & Generate AI Recommendations', 'በAI ምክረ ሀሳብ አመንጭ')) ?></button>
    </form>
  </div>
</div>

<?php if ($msg !== ''): ?><div class="alert alert-success"><?= h($msg) ?></div><?php endif; ?>
<?php if ($error !== ''): ?><div class="alert alert-error"><?= h($error) ?></div><?php endif; ?>

<div class="grid">
  <?php if (empty($recs)): ?>
    <div class="card muted"><?= h(t('No recommendations yet. Click the button above to analyze feedback with Gemini AI.', 'እስካሁን ምንም ምክረ ሀሳብ የለም።')) ?></div>
  <?php else: ?>
    <?php foreach ($recs as $r): ?>
      <article class="card">
        <div style="display:flex;justify-content:space-between;flex-wrap:wrap;gap:8px;">
          <div>
            <span class="badge badge-negative"><?= h($r['priority']) ?></span>
            <span class="badge badge-gold"><?= h($r['status']) ?></span>
            <span class="badge badge-neutral"><?= h($r['source_type']) ?></span>
          </div>
          <span class="muted"><?= h($r['department_name']) ?> • <?= (int)$r['evidence_count'] ?> <?= h(t('evidence items', 'ማስረጃዎች')) ?></span>
        </div>
        <h3 style="margin-top:10px;"><?= h($r['problem_summary']) ?></h3>
        <p class="muted"><?= h($r['ai_findings']) ?></p>
        <p><strong><?= h(t('Recommended Action:', 'የተጠቆመ እርምጃ:')) ?></strong> <?= h($r['recommendation_text']) ?></p>

        <form method="post" action="decisions.php" style="display:flex;flex-wrap:wrap;gap:10px;align-items:center;margin-top:12px;">
          <?= csrf_field() ?>
          <input type="hidden" name="action" value="update_status">
          <input type="hidden" name="rec_id" value="<?= h($r['id']) ?>">
          <select name="status" style="width:auto;">
            <?php foreach (['AI_SUGGESTED', 'UNDER_REVIEW', 'APPROVED', 'IN_PROGRESS', 'IMPLEMENTED', 'REJECTED'] as $st): ?>
              <option value="<?= $st ?>" <?= $r['status'] === $st ? 'selected' : '' ?>><?= $st ?></option>
            <?php endforeach; ?>
          </select>
          <input type="text" name="management_notes" placeholder="<?= h(t('Management notes...', 'የአስተዳደር ማስታወሻ...')) ?>" value="<?= h((string)($r['management_notes'] ?? '')) ?>" style="flex:1;min-width:220px;">
          <button class="btn btn-primary" type="submit"><?= h(t('Update', 'አዘምን')) ?></button>
        </form>
      </article>
    <?php endforeach; ?>
  <?php endif; ?>
</div>
<?php require __DIR__ . '/includes/footer.php'; ?>
