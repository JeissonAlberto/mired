package com.aldhix.loginapi;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import org.json.JSONObject;

/** Device-bound storage for the scoped Avidtel access code, never the ONT password. */
final class PilotAccessStore {
    private static final String ALIAS = "avidtel_wifi_pilot_aes_v1";
    private final SharedPreferences preferences;

    static final class Access {
        final String origin;
        final String code;
        Access(String origin, String code) { this.origin = origin; this.code = code; }
    }

    PilotAccessStore(Context context) {
        preferences = context.getSharedPreferences("avidtel_wifi_access", Context.MODE_PRIVATE);
    }

    private SecretKey key(boolean create) throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if (store.containsAlias(ALIAS)) return (SecretKey) store.getKey(ALIAS, null);
        if (!create) throw new IllegalStateException("Device key unavailable");
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
            .setKeySize(256)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .build());
        return generator.generateKey();
    }

    boolean save(Access access) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key(true));
        byte[] bytes = new JSONObject().put("origin", access.origin).put("code", access.code).toString()
            .getBytes(StandardCharsets.UTF_8);
        try {
            String blob = Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP) + "."
                + Base64.encodeToString(cipher.doFinal(bytes), Base64.NO_WRAP);
            return preferences.edit().putString("encrypted", blob).commit();
        } finally {
            Arrays.fill(bytes, (byte) 0);
        }
    }

    Access load() throws Exception {
        String raw = preferences.getString("encrypted", null);
        if (raw == null) return null;
        int dot = raw.indexOf('.');
        if (raw.length() > 4096 || dot < 0) throw new IllegalStateException("Invalid storage");
        byte[] iv = Base64.decode(raw.substring(0, dot), Base64.NO_WRAP);
        if (iv.length != 12) throw new IllegalStateException("Invalid IV");
        byte[] encrypted = Base64.decode(raw.substring(dot + 1), Base64.NO_WRAP);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, key(false), new GCMParameterSpec(128, iv));
        byte[] data = cipher.doFinal(encrypted);
        try {
            JSONObject parsed = new JSONObject(new String(data, StandardCharsets.UTF_8));
            return new Access(parsed.getString("origin"), parsed.getString("code"));
        } finally {
            Arrays.fill(data, (byte) 0);
        }
    }

    boolean clear() {
        return preferences.edit().remove("encrypted").commit();
    }
}
