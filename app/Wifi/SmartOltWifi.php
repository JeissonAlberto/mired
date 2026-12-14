<?php

declare(strict_types=1);

namespace App\Wifi;

use Closure;
use InvalidArgumentException;
use RuntimeException;

final class SmartOltWifi
{
    private readonly string $origin;
    private readonly Closure $transport;

    // $onu is resolved by the caller from the authenticated subscriber's service.
    public function __construct(string $tenant, private readonly string $token, private readonly string $onu, ?Closure $transport = null)
    {
        if (!preg_match('/\A[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\z/D', $tenant)
            || !preg_match('/\A[A-Za-z0-9_-]{1,128}\z/D', $onu)
            || !preg_match('/\A[\x21-\x7e]{1,512}\z/D', $token)
        ) {
            throw new InvalidArgumentException('Invalid SmartOLT configuration.');
        }
        $this->origin = 'https://' . $tenant . '.smartolt.com/api/onu/';
        $this->transport = $transport ?? $this->https(...);
    }

    public function submit(string $band, ?string $ssid, ?string $password): string
    {
        if (!in_array($band, ['2.4', '5'], true)
            || ($ssid === null && $password === null)
            || ($ssid !== null && (!preg_match('/\A[\x20-\x7e]{1,32}\z/D', $ssid) || trim($ssid) === ''))
            || ($password !== null && !preg_match('/\A[\x20-\x7e]{8,32}\z/D', $password))
        ) {
            throw new InvalidArgumentException('Invalid Wi-Fi change.');
        }
        $body = array_filter(['band' => $band, 'ssid' => $ssid, 'password' => $password], static fn ($v) => $v !== null);
        $payload = $this->request('POST', 'set_wifi_settings', null, $body);
        if (($payload['status'] ?? null) !== true || ($payload['response_code'] ?? null) !== 'success') {
            throw new RuntimeException('SmartOLT did not confirm acceptance.');
        }
        return 'ACCEPTED_NOT_VERIFIED';
    }

    public function readBands(): array
    {
        $payload = $this->request('GET', 'get_wifi_settings', null, null);
        if (($payload['status'] ?? null) !== true || !is_array($payload['wifi_settings'] ?? null)) {
            throw new RuntimeException('Invalid Wi-Fi settings.');
        }
        $result = [];
        $seen = [];
        foreach ($payload['wifi_settings'] as $row) {
            if (!is_array($row) || ($row['primary'] ?? null) !== true || ($row['status'] ?? null) !== 'enabled') {
                continue;
            }
            $band = match ($row['band'] ?? null) { '2.4GHz' => '2.4', '5GHz' => '5', default => null };
            if ($band === null) {
                continue;
            }
            if (isset($seen[$band])) {
                throw new RuntimeException('Ambiguous radio configuration.');
            }
            $seen[$band] = true;
            $reported = $row['reported_ssid'] ?? null;
            $result[] = ['band' => $band, 'reportedName' => is_string($reported) ? $reported : null];
        }
        return $result;
    }

    // The audit returns only band capabilities, never names, passwords or records.
    public function audit(): array
    {
        try {
            $payload = $this->request('GET', 'get_wifi_settings', null, null);
        } catch (SmartOltHttpFailure $error) {
            $state = match ($error->httpStatus) {
                400, 404 => 'check_ont_id',
                401, 403 => 'access_denied',
                409 => 'check_integrated_tr069',
                429 => 'rate_limited',
                default => 'temporarily_unavailable',
            };
            return ['state' => $state];
        }
        if (($payload['status'] ?? null) !== true || !is_array($payload['wifi_settings'] ?? null)) {
            return ['state' => 'unconfirmed_response'];
        }
        $bands = ['2.4GHz' => false, '5GHz' => false];
        foreach ($payload['wifi_settings'] as $row) {
            if (!is_array($row)) continue;
            $band = $row['band'] ?? null;
            if (is_string($band) && array_key_exists($band, $bands)
                && ($row['primary'] ?? null) === true && ($row['status'] ?? null) === 'enabled') {
                $bands[$band] = true;
            }
        }
        $source = ($payload['source'] ?? null) === 'cached' ? 'cached' : 'unspecified';
        return ['state' => 'read_ok', 'source' => $source,
            'primary_radio_2_4' => $bands['2.4GHz'], 'primary_radio_5' => $bands['5GHz']];
    }

    // SmartOLT never supplies the Wi-Fi password from the ONT. For a password
    // change, confirmation requires a client to reconnect with the new password.
    public function checkSsid(string $band, string $expected): string
    {
        $bands = ['2.4' => '2.4GHz', '5' => '5GHz'];
        if (!isset($bands[$band]) || $expected === '') {
            throw new InvalidArgumentException('Invalid SSID verification request.');
        }
        $payload = $this->request('GET', 'get_wifi_settings', 'live=1', null);
        if (($payload['status'] ?? null) !== true
            || ($payload['source'] ?? null) !== 'live'
            || ($payload['pending'] ?? null) !== false
            || isset($payload['warning'])
            || !is_array($payload['wifi_settings'] ?? null)) {
            return 'UNVERIFIED';
        }
        $matches = array_values(array_filter($payload['wifi_settings'], static fn ($row) =>
            is_array($row) && ($row['primary'] ?? null) === true && ($row['band'] ?? null) === $bands[$band]
        ));
        return count($matches) === 1 && ($matches[0]['reported_ssid'] ?? null) === $expected
            ? 'SSID_VERIFIED' : 'UNVERIFIED';
    }

    private function request(string $method, string $path, ?string $query, ?array $data): array
    {
        $url = $this->origin . $path . '/' . rawurlencode($this->onu) . ($query === null ? '' : '?' . $query);
        [$status, $json] = ($this->transport)($method, $url, $this->token, $data);
        if ($status !== 200) {
            throw new SmartOltHttpFailure(is_int($status) ? $status : 0);
        }
        if (!is_string($json) || strlen($json) > 131072) {
            throw new RuntimeException('SmartOLT request was not confirmed.');
        }
        $payload = json_decode($json, true, 32);
        if (!is_array($payload)) {
            throw new RuntimeException('Invalid SmartOLT response.');
        }
        return $payload;
    }

    private function https(string $method, string $url, string $token, ?array $data): array
    {
        $curl = curl_init($url);
        if ($curl === false) {
            throw new RuntimeException('Cannot initialize SmartOLT request.');
        }
        $body = '';
        try {
            $options = [
                CURLOPT_PROTOCOLS => CURLPROTO_HTTPS, CURLOPT_FOLLOWLOCATION => false,
                CURLOPT_SSL_VERIFYPEER => true, CURLOPT_SSL_VERIFYHOST => 2,
                CURLOPT_CONNECTTIMEOUT => 5, CURLOPT_TIMEOUT => 25, CURLOPT_PROXY => '',
                CURLOPT_HTTPHEADER => ['Accept: application/json', 'X-Token: ' . $token,
                    'Content-Type: application/x-www-form-urlencoded'],
                CURLOPT_WRITEFUNCTION => static function ($handle, string $chunk) use (&$body): int {
                    if (strlen($body) + strlen($chunk) > 131072) {
                        return 0;
                    }
                    $body .= $chunk;
                    return strlen($chunk);
                },
            ];
            if ($method === 'POST') {
                $options[CURLOPT_POST] = true;
                $options[CURLOPT_POSTFIELDS] = http_build_query($data ?? [], '', '&', PHP_QUERY_RFC3986);
            }
            if (!curl_setopt_array($curl, $options) || curl_exec($curl) === false) {
                throw new RuntimeException('SmartOLT transport did not confirm the outcome.');
            }
            return [curl_getinfo($curl, CURLINFO_RESPONSE_CODE), $body];
        } finally {
            curl_close($curl);
        }
    }

    public function __debugInfo(): array
    {
        return ['provider' => 'SmartOLT'];
    }
}

final class SmartOltHttpFailure extends RuntimeException
{
    public function __construct(public readonly int $httpStatus)
    {
        parent::__construct('SmartOLT did not return a successful read or write.');
    }
}
