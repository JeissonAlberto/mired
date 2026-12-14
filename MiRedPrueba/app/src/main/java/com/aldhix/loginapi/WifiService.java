package com.aldhix.loginapi;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Proxy;
import java.net.URI;
import java.util.UUID;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONException;
import org.json.JSONObject;

/** Transport for an approved Avidtel service. Call off the Android UI thread.
 * No router address, production origin, stored session or client-side ONU ID is provided.
 */
final class WifiService {
    private static final int MAX_BODY_BYTES = 16384;
    private static final String ROOT = "/api/v1/me/wifi";
    private final URI origin;

    enum Result {
        VERIFIED, PENDING, CONFLICT, SIGN_IN_REQUIRED, UNSUPPORTED, REJECTED, UNKNOWN
    }

    WifiService(URI approvedOrigin) {
        if (approvedOrigin == null || !"https".equalsIgnoreCase(approvedOrigin.getScheme())
            || approvedOrigin.getHost() == null || approvedOrigin.getUserInfo() != null
            || approvedOrigin.getQuery() != null || approvedOrigin.getFragment() != null
            || !("".equals(approvedOrigin.getRawPath()) || "/".equals(approvedOrigin.getRawPath()))
            || approvedOrigin.getPort() == 0 || approvedOrigin.getPort() > 65535) {
            throw new IllegalArgumentException("El origen aprobado debe ser HTTPS, sin ruta ni credenciales.");
        }
        origin = approvedOrigin;
    }

    JSONObject loadSettings(String shortLivedSession) throws IOException, JSONException {
        return request("GET", ROOT, shortLivedSession, null, null).body;
    }

    Result rename(String shortLivedSession, UUID requestId, String band, String name) throws IOException, JSONException {
        if (!isBand(band) || WifiRules.ssidError(name) != null || !name.matches("[ -~]+")) return Result.REJECTED;
        return update(shortLivedSession, requestId, new JSONObject().put("action", "rename").put("band", band).put("avidtelPilotSsid", name));
    }

    Result changePassphrase(String shortLivedSession, UUID requestId, String band, String passphrase)
            throws IOException, JSONException {
        if (!isBand(band) || WifiRules.passphraseError(passphrase) != null || passphrase.length() > 32) return Result.REJECTED;
        return update(shortLivedSession, requestId, new JSONObject().put("action", "change_passphrase").put("band", band)
                .put("newPassphrase", passphrase));
    }

    Result setBlocked(String shortLivedSession, UUID requestId, String mac, boolean block)
            throws IOException, JSONException {
        String normalized = WifiRules.blockableMac(mac);
        if (normalized == null) return Result.REJECTED;
        return update(shortLivedSession, requestId, new JSONObject().put("action", block ? "block" : "unblock")
                .put("mac", normalized));
    }

    private static boolean isBand(String band) { return "2.4".equals(band) || "5".equals(band); }

    private Result update(String session, UUID id, JSONObject payload) throws IOException, JSONException {
        if (id == null) throw new IllegalArgumentException("Falta el ID de la operación.");
        Response r = request("POST", ROOT + "/operations", session, payload, id);
        if (r.code == 401 || r.code == 403) return Result.SIGN_IN_REQUIRED;
        if (r.code == 409) return Result.CONFLICT;
        if (r.code == 501) return Result.UNSUPPORTED;
        if (r.code == 400 || r.code == 422) return Result.REJECTED;
        if (r.code == 200 && "verified".equals(r.body.optString("state"))
                && id.toString().equals(r.body.optString("requestId"))) return Result.VERIFIED;
        if (r.code == 202 && id.toString().equals(r.body.optString("requestId"))) return Result.PENDING;
        return Result.UNKNOWN;
    }

    private Response request(String method, String path, String session, JSONObject payload, UUID id)
            throws IOException, JSONException {
        if (session == null || !session.matches("[A-Za-z0-9._~+/-]{16,4096}={0,2}")) {
            throw new IllegalArgumentException("Se requiere una sesión válida.");
        }
        HttpsURLConnection conn = (HttpsURLConnection) origin.resolve(path).toURL().openConnection(Proxy.NO_PROXY);
        try {
            conn.setRequestMethod(method);
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(35000);
            conn.setUseCaches(false);
            conn.setInstanceFollowRedirects(false);
            conn.setRequestProperty("Authorization", "Bearer " + session);
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("Cache-Control", "no-store");
            if (payload != null) {
                byte[] data = payload.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
                try {
                    conn.setDoOutput(true);
                    conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                    conn.setRequestProperty("Idempotency-Key", id.toString());
                    conn.setFixedLengthStreamingMode(data.length);
                    try (OutputStream out = conn.getOutputStream()) { out.write(data); }
                } finally {
                    java.util.Arrays.fill(data, (byte) 0);
                }
            }
            int code = conn.getResponseCode();
            if (code != 200 && code != 202) {
                if (payload == null) throw new IOException("Estado HTTP inesperado: " + code);
                return new Response(code, new JSONObject());
            }
            String contentType = conn.getContentType();
            if (contentType == null || !contentType.toLowerCase(java.util.Locale.ROOT).startsWith("application/json")) {
                throw new IOException("Respuesta no JSON.");
            }
            try (InputStream in = conn.getInputStream(); ByteArrayOutputStream buffer = new ByteArrayOutputStream()) {
                byte[] chunk = new byte[2048];
                for (int size; (size = in.read(chunk)) != -1;) {
                    if (buffer.size() + size > MAX_BODY_BYTES) throw new IOException("Respuesta demasiado grande.");
                    buffer.write(chunk, 0, size);
                }
                return new Response(code, new JSONObject(buffer.toString("UTF-8")));
            }
        } finally {
            conn.disconnect();
        }
    }

    private static final class Response {
        final int code;
        final JSONObject body;
        Response(int code, JSONObject body) { this.code = code; this.body = body; }
    }
}
