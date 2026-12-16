<?php
declare(strict_types=1);

// Load .env from php-project directory if present (never execute shell commands)
$envPath = dirname(__DIR__) . DIRECTORY_SEPARATOR . '.env';
if (is_file($envPath) && is_readable($envPath)) {
    $lines = file($envPath, FILE_IGNORE_NEW_LINES | FILE_SKIP_EMPTY_LINES);
    if ($lines !== false) {
        foreach ($lines as $line) {
            $trimmed = trim($line);
            if ($trimmed === '' || str_starts_with($trimmed, '#') || !str_contains($trimmed, '=')) {
                continue;
            }
            [$k, $v] = explode('=', $trimmed, 2);
            $key = trim($k);
            $val = trim($v, " \t\n\r\0\x0B\"'");
            if ($key !== '' && getenv($key) === false) {
                putenv("$key=$val");
                $_ENV[$key] = $val;
            }
        }
    }
}

$isHttps = (!empty($_SERVER['HTTPS']) && $_SERVER['HTTPS'] !== 'off')
    || (($_SERVER['SERVER_PORT'] ?? '') === '443');

session_set_cookie_params([
    'lifetime' => 0,
    'path' => '/',
    'domain' => '',
    'secure' => $isHttps,
    'httponly' => true,
    'samesite' => 'Lax',
]);
ini_set('session.use_strict_mode', '1');
if (session_status() === PHP_SESSION_NONE) {
    session_start();
}

if (empty($_SESSION['csrf_token'])) {
    $_SESSION['csrf_token'] = bin2hex(random_bytes(32));
}

if (isset($_GET['lang']) && in_array($_GET['lang'], ['en', 'am'], true)) {
    $_SESSION['lang'] = $_GET['lang'];
}

function env_val(string $key, string $default = ''): string {
    $v = getenv($key);
    return ($v !== false && $v !== '') ? (string)$v : $default;
}

function h(?string $value): string {
    return htmlspecialchars($value ?? '', ENT_QUOTES | ENT_SUBSTITUTE, 'UTF-8');
}

function is_amharic(): bool {
    return ($_SESSION['lang'] ?? 'en') === 'am';
}

function t(string $en, string $am): string {
    return is_amharic() ? $am : $en;
}

function csrf_token(): string {
    return (string)($_SESSION['csrf_token'] ?? '');
}

function csrf_field(): string {
    return '<input type="hidden" name="csrf_token" value="' . h(csrf_token()) . '">';
}

function verify_csrf(): void {
    $submitted = (string)($_POST['csrf_token'] ?? '');
    $expected = csrf_token();
    if ($expected === '' || !hash_equals($expected, $submitted)) {
        http_response_code(403);
        exit('Invalid security token (CSRF check failed).');
    }
}

function generate_id(string $prefix = ''): string {
    return $prefix . bin2hex(random_bytes(12));
}

function get_pdo(): PDO {
    static $pdo = null;
    if ($pdo instanceof PDO) {
        return $pdo;
    }
    $host = env_val('DB_HOST', '127.0.0.1');
    $port = env_val('DB_PORT', '3306');
    $db   = env_val('DB_NAME', 'uog_feedback_db');
    $user = env_val('DB_USER', 'root');
    $pass = env_val('DB_PASS', '');

    $dsn = "mysql:host=$host;port=$port;dbname=$db;charset=utf8mb4";
    $pdo = new PDO($dsn, $user, $pass, [
        PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION,
        PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
        PDO::ATTR_EMULATE_PREPARES => false,
    ]);
    return $pdo;
}

function current_user(): ?array {
    if (empty($_SESSION['user_id'])) {
        return null;
    }
    static $cached = null;
    if ($cached !== null) {
        return $cached;
    }
    $pdo = get_pdo();
    $stmt = $pdo->prepare('SELECT * FROM users WHERE id = ? AND active_status = 1 LIMIT 1');
    $stmt->execute([$_SESSION['user_id']]);
    $row = $stmt->fetch();
    if (!$row) {
        $_SESSION = [];
        return null;
    }
    $cached = $row;
    return $cached;
}

function require_login(): array {
    $user = current_user();
    if ($user === null) {
        header('Location: index.php');
        exit;
    }
    return $user;
}

function require_staff(array $user): void {
    if (($user['role'] ?? 'STUDENT') === 'STUDENT') {
        http_response_code(403);
        exit('Access denied: Staff or Administrator privileges required.');
    }
}

function require_admin(array $user): void {
    if (($user['role'] ?? '') !== 'SYSTEM_ADMIN') {
        http_response_code(403);
        exit('Access denied: System Administrator privileges required.');
    }
}

function log_audit(PDO $pdo, array $actor, string $action, string $collection, string $targetId, string $details): void {
    $stmt = $pdo->prepare(
        'INSERT INTO audit_logs (id, actor_uid, actor_email, action, target_collection, target_id, details) VALUES (?, ?, ?, ?, ?, ?, ?)'
    );
    $stmt->execute([
        generate_id('aud_'),
        $actor['id'],
        $actor['email'],
        substr($action, 0, 120),
        substr($collection, 0, 80),
        substr($targetId, 0, 128),
        substr($details, 0, 600),
    ]);
}

function feedback_categories(): array {
    return [
        ['Teaching and Learning', 'መማር እና ማስተማር'],
        ['Lecturer Performance', 'የመምህር አፈጻጸም'],
        ['Course Content', 'የኮርስ ይዘት'],
        ['Assessment and Examination', 'ግምገማ እና ፈተና'],
        ['Library Services', 'የቤተ መጻሕፍት አገልግሎት'],
        ['Internet and ICT Services', 'ኢንተርኔት እና ICT አገልግሎት'],
        ['Classroom Facilities', 'የመማሪያ ክፍል ሁኔታ'],
        ['Laboratory Facilities', 'የላቦራቶሪ መሳሪያዎች'],
        ['Student Accommodation', 'የተማሪዎች መኖሪያ'],
        ['Cafeteria Services', 'የካፊቴሪያ አገልግሎት'],
        ['Academic Advising', 'የአካዳሚክ ምክር አገልግሎት'],
        ['Registrar Services', 'የሬጅስትራር አገልግሎት'],
        ['Student Affairs', 'የተማሪዎች ጉዳይ'],
        ['Campus Facilities', 'የግቢ መሰረተ ልማት'],
        ['Other University Services', 'ሌሎች የዩኒቨርሲቲ አገልግሎቶች'],
    ];
}

function role_label(string $role): string {
    $map = [
        'STUDENT' => ['Student', 'ተማሪ'],
        'LECTURER' => ['Lecturer', 'መምህር'],
        'DEPARTMENT_HEAD' => ['Department Head', 'የትምህርት ክፍል ኃላፊ'],
        'COLLEGE_ADMIN' => ['College Administrator', 'የኮሌጅ/ፋኩልቲ አስተዳዳሪ'],
        'SYSTEM_ADMIN' => ['System Administrator', 'የስርዓት አስተዳዳሪ'],
    ];
    $pair = $map[$role] ?? ['Student', 'ተማሪ'];
    return t($pair[0], $pair[1]);
}
