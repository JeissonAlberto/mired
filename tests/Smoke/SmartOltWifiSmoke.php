<?php
declare(strict_types=1);

require __DIR__.'/../../app/Wifi/SmartOltWifi.php';
use App\Wifi\SmartOltWifi;

function expect(bool $ok, string $name): void {
    if (!$ok) { throw new RuntimeException($name); }
}
function refuses(Closure $action, string $type): void {
    try { $action(); } catch (Throwable $e) {
        expect($e instanceof $type, 'unexpected exception type');
        return;
    }
    throw new RuntimeException('expected rejection');
}

$calls = [];
$reply = ['status' => true, 'response_code' => 'success'];
$code = 200;
$mock = static function ($verb, $url, $token, $form) use (&$calls, &$reply, &$code): array {
    $calls[] = [$verb, $url, $token, $form];
    return [$code, json_encode($reply)];
};
$service = new SmartOltWifi('test-tenant', 'FICTITIOUS', 'ONT_TEST', $mock);
expect($service->submit('5', null, 'OnlyForTest!') === 'ACCEPTED_NOT_VERIFIED', 'password not proven');
expect($calls[0] === ['POST','https://test-tenant.smartolt.com/api/onu/set_wifi_settings/ONT_TEST','FICTITIOUS',['band'=>'5','password'=>'OnlyForTest!']], 'credential-only operation schema');
expect($service->submit('2.4', 'Casa nueva', null) === 'ACCEPTED_NOT_VERIFIED', 'ssid accepted');
expect($calls[1][3] === ['band'=>'2.4','ssid'=>'Casa nueva'], 'rename does not send a password');
refuses(fn() => $service->submit('6', 'Casa', null), InvalidArgumentException::class);
refuses(fn() => $service->submit('5', null, 'short'), InvalidArgumentException::class);
refuses(fn() => $service->submit('5', '', null), InvalidArgumentException::class);
refuses(fn() => $service->submit('5', null, null), InvalidArgumentException::class);
refuses(fn() => new SmartOltWifi('other.host', 'FICTITIOUS', 'ONT_TEST', $mock), InvalidArgumentException::class);
refuses(fn() => new SmartOltWifi('test','FICTITIOUS','../other', $mock), InvalidArgumentException::class);
expect(count($calls) === 2, 'invalid requests not transmitted');
$code = 302;
refuses(fn() => $service->submit('5', 'Casa', null), RuntimeException::class);
expect(count($calls) === 3, 'no retries for uncertain writes');
$code = 200;
$reply = ['status'=>true,'source'=>'cached','pending'=>false,'wifi_settings'=>[
    ['primary'=>true,'band'=>'5GHz','ssid'=>'Casa','reported_ssid'=>'Casa']
]];
expect($service->checkSsid('5','Casa') === 'UNVERIFIED','cached not trusted');
expect($calls[3][1] === 'https://test-tenant.smartolt.com/api/onu/get_wifi_settings/ONT_TEST?live=1','live query');
$reply['source'] = 'live';
$reply['pending'] = true;
expect($service->checkSsid('5','Casa') === 'UNVERIFIED','pending not trusted');
$reply['pending'] = false;
$reply['wifi_settings'][0]['reported_ssid'] = 'Anterior';
expect($service->checkSsid('5','Casa') === 'UNVERIFIED','stored not trusted');
$reply['wifi_settings'][0]['reported_ssid'] = 'Casa';
expect($service->checkSsid('5','Casa') === 'SSID_VERIFIED','live observed');
expect($service->checkSsid('2.4','Casa') === 'UNVERIFIED','wrong band');
$reply['wifi_settings'] = [
    ['primary'=>true,'band'=>'2.4GHz','status'=>'enabled','reported_ssid'=>'Casa24','password'=>'must-not-leave'],
    ['primary'=>true,'band'=>'5GHz','status'=>'enabled','reported_ssid'=>'Casa5'],
    ['primary'=>false,'band'=>'5GHz','status'=>'enabled','reported_ssid'=>'Guest'],
];
expect($service->readBands() === [
    ['band'=>'2.4','reportedName'=>'Casa24'], ['band'=>'5','reportedName'=>'Casa5'],
], 'two real bands; secondary and credentials not returned');
expect(str_ends_with(end($calls)[1], '/get_wifi_settings/ONT_TEST'), 'normal read does not request live read');
$reply['wifi_settings'][] = $reply['wifi_settings'][0];
refuses(fn() => $service->readBands(), RuntimeException::class);
$n = count($calls);
foreach ([' FirstPass', 'LastPass '] as $v) {
    refuses(fn() => $service->submit('5', null, $v), InvalidArgumentException::class);
}
foreach ([' Avidtel', 'Avidtel ', 'Casa & TV', 'Café'] as $v) {
    refuses(fn() => $service->submit('2.4', $v, null), InvalidArgumentException::class);
}
expect(count($calls) === $n, 'invalid input never sent');
expect(SmartOltWifi::validSsid('Casa 2.4!') && SmartOltWifi::validPassword('Mid dle!'), 'interior spaces accepted');
$reply = ['status' => true, 'response_code' => 'success', 'warning' => 'unexpected provider normalization'];
refuses(fn() => $service->submit('5', null, 'SafePass!'), RuntimeException::class);
echo "SmartOLT Wi-Fi adapter smoke: OK\n";
