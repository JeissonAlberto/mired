package com.aldhix.loginapi;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

final class WifiRules {
    private WifiRules() {}

    static String ssidError(String value) {
        if (value == null || value.trim().isEmpty() || value.getBytes(StandardCharsets.UTF_8).length > 32
                || hasControl(value)) {
            return "Usa de 1 a 32 bytes, sin caracteres de control.";
        }
        return null;
    }

    private static boolean hasControl(String value) {
        for (int i = 0; i < value.length(); i++) {
            if (Character.isISOControl(value.charAt(i))) return true;
        }
        return false;
    }

    static String passphraseError(String value) {
        return value != null && value.length() >= 8 && value.length() <= 63
                && value.matches("[ -~]+") && !value.trim().isEmpty()
                ? null : "Usa entre 8 y 63 caracteres imprimibles.";
    }

    private static final String SMARTOLT_SSID_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789 `~!@#$%^*()_+={}[];:'\"\\,<.>/?|-";

    static String smartOltSsidError(String value) {
        if (value == null || value.length() < 1 || value.length() > 32) return "Usa de 1 a 32 caracteres.";
        if (value.startsWith(" ") || value.endsWith(" ")) return "Quita los espacios al inicio y al final.";
        for (int i = 0; i < value.length(); i++) {
            if (SMARTOLT_SSID_CHARS.indexOf(value.charAt(i)) < 0) {
                return "El nombre contiene un carácter no admitido. Evita tildes, & y emojis.";
            }
        }
        return null;
    }

    static String smartOltPasswordError(String value) {
        if (value != null && (value.startsWith(" ") || value.endsWith(" "))) return "Quita los espacios al inicio y al final de la clave.";
        if (value == null || value.length() < 8 || value.length() > 32 || !value.matches("[ -~]+")) {
            return "Usa de 8 a 32 caracteres, sin tildes ni emojis.";
        }
        return null;
    }

    static String blockableMac(String value) {
        if (value == null) return null;
        String result = value.trim().toUpperCase(Locale.ROOT).replace('-', ':');
        if (!result.matches("(?:[0-9A-F]{2}:){5}[0-9A-F]{2}") || result.equals("00:00:00:00:00:00")) {
            return null;
        }
        return (Integer.parseInt(result.substring(0, 2), 16) & 1) != 0 ? null : result;
    }
}
