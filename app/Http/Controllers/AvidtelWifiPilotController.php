<?php

declare(strict_types=1);

namespace App\Http\Controllers;

use App\Wifi\SmartOltWifi;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;

final class AvidtelWifiPilotController extends Controller
{
    private function service(Request $request): SmartOltWifi
    {
        abort_unless(config('avidtel_wifi.enabled') && config('avidtel_wifi.separate_radios_confirmed'), 404);
        $until = strtotime((string) config('avidtel_wifi.expires_at'));
        abort_unless($until !== false && $until > time(), 404);
        $hash = (string) config('avidtel_wifi.client_token_hash');
        $token = (string) $request->bearerToken();
        abort_unless(preg_match('/\A[a-f0-9]{64}\z/D', $hash)
            && preg_match('/\A[a-f0-9]{64}\z/D', $token)
            && hash_equals($hash, hash('sha256', $token)), 401);
        return new SmartOltWifi((string) config('avidtel_wifi.tenant'), (string) config('avidtel_wifi.provider_token'),
            (string) config('avidtel_wifi.onu'));
    }

    private function reply(array $body, int $code = 200): JsonResponse
    {
        return response()->json($body, $code, ['Cache-Control' => 'no-store']);
    }

    public function show(Request $request): JsonResponse
    {
        $service = $this->service($request);
        try {
            return $this->reply(['bands' => $service->readBands()]);
        } catch (\RuntimeException) {
            return $this->reply(['state' => 'unavailable'], 503);
        }
    }

    public function change(Request $request): JsonResponse
    {
        $service = $this->service($request);
        $uuid = strtolower((string) $request->header('Idempotency-Key'));
        $action = $request->input('action');
        $band = $request->input('band');
        $ssid = $request->input('avidtelPilotSsid');
        $password = $request->input('newPassphrase');
        if (!$request->isJson() || !preg_match('/\A[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}\z/D', $uuid)
            || !in_array($band, ['2.4','5'], true)
            || !in_array($action, ['rename','change_passphrase'], true)
            || ($action === 'rename' && (!is_string($ssid) || $password !== null || !$this->validSsid($ssid)))
            || ($action === 'change_passphrase' && (!is_string($password) || $ssid !== null
                || !preg_match('/\A[\x20-\x7e]{8,32}\z/D', $password) || trim($password) === ''))
        ) {
            return $this->reply(['state' => 'rejected'], 422);
        }

        // Reserve before transmitting. A duplicate/unknown outcome is never replayed.
        // MySQL, PostgreSQL and SQLite support unique indexes for this single-row insert.
        try {
            $reserved = DB::table('avidtel_wifi_pilot_requests')->insertOrIgnore(['request_id' => $uuid]) === 1;
        } catch (\RuntimeException) {
            return $this->reply(['state' => 'unavailable'], 503);
        }
        if (!$reserved) {
            return $this->reply(['state' => 'duplicate', 'requestId' => $uuid], 409);
        }

        try {
            $service->submit($band, $ssid, $password);
        } catch (\RuntimeException | \InvalidArgumentException) {
            return $this->reply(['state' => 'unknown', 'requestId' => $uuid], 503);
        }
        return $this->reply(['state' => 'accepted_not_verified', 'requestId' => $uuid], 202);
    }

    private function validSsid(string $ssid): bool
    {
        return trim($ssid) !== '' && preg_match('/\A[\x20-\x7e]{1,32}\z/D', $ssid) === 1;
    }
}
