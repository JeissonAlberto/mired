<?php
declare(strict_types=1);

require __DIR__ . '/../app/Wifi/SmartOltWifi.php';
use App\Wifi\SmartOltWifi;

if (PHP_SAPI !== 'cli') {
    http_response_code(404);
    exit(2);
}
if (count($argv) !== 3 || !function_exists('curl_init')) {
    fwrite(STDERR, "Uso: php tools/smartolt-audit.php <subdominio> <ID_ONU>\nRequiere PHP con cURL y un token de solo lectura en SMARTOLT_READ_TOKEN.\n");
    exit(2);
}
$token = getenv('SMARTOLT_READ_TOKEN');
if ($token === false || $token === '') {
    fwrite(STDERR, "Falta SMARTOLT_READ_TOKEN en el entorno seguro.\n");
    exit(2);
}
try {
    $result = (new SmartOltWifi($argv[1], $token, $argv[2]))->audit();
} catch (InvalidArgumentException) {
    $result = ['state' => 'invalid_configuration'];
} catch (RuntimeException) {
    $result = ['state' => 'no_confirmed_response'];
}
echo json_encode($result, JSON_UNESCAPED_SLASHES), PHP_EOL;
exit(($result['state'] ?? '') === 'read_ok' ? 0 : 1);
