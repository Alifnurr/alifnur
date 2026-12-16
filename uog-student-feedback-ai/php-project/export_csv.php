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
    $rows = $stmt->fetchAll();
} else {
    $rows = $pdo->query('SELECT * FROM feedback ORDER BY created_at DESC')->fetchAll();
}

function csv_safe(string $val): string {
    $cleaned = str_replace(["\r", "\n"], ' ', $val);
    if ($cleaned !== '' && in_array($cleaned[0], ['=', '+', '-', '@', "\t"], true)) {
        $cleaned = "'" . $cleaned;
    }
    return $cleaned;
}

header('Content-Type: text/csv; charset=UTF-8');
header('Content-Disposition: attachment; filename="UoG_Feedback_Report_' . date('Ymd_His') . '.csv"');

$out = fopen('php://output', 'wb');
// UTF-8 BOM for proper Amharic Unicode rendering in Microsoft Excel
fwrite($out, "\xEF\xBB\xBF");
fputcsv($out, ['ID', 'Date', 'College', 'Department', 'Course', 'Category', 'Subject', 'Language', 'Rating', 'Sentiment', 'Confidence', 'Topic', 'Keywords', 'Status', 'Anonymous']);

foreach ($rows as $r) {
    fputcsv($out, [
        csv_safe((string)$r['id']),
        csv_safe(substr((string)$r['created_at'], 0, 10)),
        csv_safe((string)$r['college_name']),
        csv_safe((string)$r['department_name']),
        csv_safe((string)$r['course_name']),
        csv_safe((string)$r['category']),
        csv_safe((string)$r['subject']),
        csv_safe((string)$r['language']),
        (string)$r['rating'],
        csv_safe((string)$r['sentiment']),
        number_format((float)$r['sentiment_confidence'], 2),
        csv_safe((string)$r['topic']),
        csv_safe((string)$r['keywords']),
        csv_safe((string)$r['status']),
        ((int)$r['anonymous_submission'] === 1) ? 'true' : 'false',
    ]);
}
fclose($out);
exit;
