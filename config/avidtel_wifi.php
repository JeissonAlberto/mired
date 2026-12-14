<?php
return [
    'enabled' => env('AVIDTEL_WIFI_PILOT', false) === true,
    'separate_radios_confirmed' => env('AVIDTEL_WIFI_SEPARATE_RADIOS', false) === true,
    'expires_at' => env('AVIDTEL_WIFI_EXPIRES_AT'),
    'client_token_hash' => env('AVIDTEL_WIFI_CLIENT_TOKEN_SHA256'),
    'tenant' => env('AVIDTEL_WIFI_SMARTOLT_TENANT'),
    'provider_token' => env('AVIDTEL_WIFI_SMARTOLT_TOKEN'),
    'onu' => env('AVIDTEL_WIFI_TEST_ONU'),
];