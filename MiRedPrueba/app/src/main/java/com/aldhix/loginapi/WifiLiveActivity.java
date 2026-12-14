package com.aldhix.loginapi;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.text.InputFilter;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.net.URI;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONArray;
import org.json.JSONObject;

public final class WifiLiveActivity extends Activity {
    private static final int ORANGE = 0xffe36d2b;
    private static final int GOLD = 0xffefaf11;
    private static final int WARM = 0xffffeee3;
    private static final int INK = 0xff21160f;
    private static final int MUTED = 0xff5f4a3a;
    private static final int BG = 0xfffaf6f1;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private LinearLayout bands;
    private TextView status;
    private Button connect;
    private Button exit;
    private WifiService service;
    private String session;
    private JSONArray current;
    private PilotAccessStore store;
    private PilotAccessStore.Access pendingSave;
    private boolean busy;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = new PilotAccessStore(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);
        LinearLayout page = stack(dp(20));
        scroll.addView(page);
        View accent = new View(this);
        accent.setBackground(chip(GOLD, 2));
        page.addView(accent, new LinearLayout.LayoutParams(dp(36), dp(4)));
        addWithGap(page, label("AVIDTEL", 19, INK, true), 8);
        addWithGap(page, label("Mi Wi-Fi", 32, INK, true), 8);
        status = label("Conecta el servicio Avidtel para leer tu ONT.", 15, INK, true);
        addWithGap(page, status, 12);
        connect = button("Configurar acceso", true, () -> { if (service == null) configure(); else refresh(); });
        exit = button("Quitar acceso guardado", false, this::confirmDisconnect);
        exit.setVisibility(View.GONE);
        addWithGap(page, connect, 12);
        addWithGap(page, exit, 8);
        bands = stack(0);
        addWithGap(page, bands, 16);
        addWithGap(page, label("Piloto de gestión remota · el filtro MAC no está disponible.", 13, MUTED, false), 12);
        setContentView(scroll);
        openSavedAccess();
    }

    private void configure() {
        LinearLayout fields = stack(dp(20));
        EditText origin = input("https://servidor-piloto", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI, 250);
        EditText key = input("Código temporal del piloto", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD, 64);
        fields.addView(origin);
        addWithGap(fields, key, 8);
        AlertDialog d = new AlertDialog.Builder(this).setTitle("Servicio Avidtel")
            .setMessage("Usa únicamente la URL HTTPS y el código que te dio el administrador del piloto. No ingreses la clave de tu ONT.")
            .setView(fields).setNegativeButton("Cancelar", null).setPositiveButton("Conectar", null).create();
        d.setOnDismissListener(dialog -> key.getText().clear());
        d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String capability = key.getText().toString().trim();
            if (!capability.matches("[a-f0-9]{64}")) { key.setError("Código de piloto inválido."); return; }
            try {
                service = new WifiService(URI.create(origin.getText().toString().trim()));
            } catch (IllegalArgumentException e) {
                origin.setError("Ingresa un dominio HTTPS sin ruta ni credenciales.");
                return;
            }
            session = capability;
            pendingSave = new PilotAccessStore.Access(origin.getText().toString().trim(), capability);
            d.dismiss();
            exit.setVisibility(View.VISIBLE);
            connect.setText("Actualizar redes");
            refresh();
        });
    }

    private void openSavedAccess() {
        progress(true, "Abriendo Avidtel…");
        worker.execute(() -> {
            PilotAccessStore.Access saved = null;
            WifiService client = null;
            boolean failed = false;
            try {
                saved = store.load();
                if (saved != null) client = new WifiService(URI.create(saved.origin));
            } catch (Exception ignored) { failed = true; }
            PilotAccessStore.Access restored = saved;
            WifiService instance = client;
            boolean restoreError = failed;
            runOnUiThread(() -> {
                if (isDestroyed() || isFinishing()) return;
                busy = false;
                if (instance == null) {
                    if (restoreError) exit.setVisibility(View.VISIBLE);
                    progress(false, restoreError ? "No se pudo abrir el acceso guardado. Configura el acceso de nuevo."
                        : "El administrador configura el acceso una sola vez.");
                    return;
                }
                service = instance;
                session = restored.code;
                connect.setText("Actualizar redes");
                exit.setVisibility(View.VISIBLE);
                refresh();
            });
        });
    }

    private void confirmDisconnect() {
        if (busy) return;
        new AlertDialog.Builder(this).setTitle("¿Quitar el acceso?")
            .setMessage("El administrador tendrá que configurarlo de nuevo en este teléfono.")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Quitar acceso", (dialog, option) -> disconnect()).show();
    }

    private void disconnect() {
        if (busy) return;
        service = null;
        session = null;
        current = null;
        pendingSave = null;
        progress(true, "Quitando el acceso…");
        worker.execute(() -> {
            boolean removed = store.clear();
            runOnUiThread(() -> {
                if (isDestroyed() || isFinishing()) return;
                exit.setVisibility(removed ? View.GONE : View.VISIBLE);
                connect.setText("Configurar acceso");
                progress(false, removed ? "Acceso eliminado." : "No se pudo borrar el acceso. Intenta de nuevo.");
            });
        });
    }

    private void refresh() {
        if (busy || service == null) return;
        WifiService active = service;
        String key = session;
        PilotAccessStore.Access saveAfterRead = pendingSave;
        current = null;
        progress(true, "Leyendo nombres reportados por la ONT…");
        worker.execute(() -> {
            JSONArray data = null;
            try { data = active.loadSettings(key).optJSONArray("bands"); } catch (Exception ignored) {}
            boolean saved = false;
            if (data != null && saveAfterRead != null) {
                try { saved = store.save(saveAfterRead); } catch (Exception ignored) {}
            }
            JSONArray result = data;
            boolean savedNow = saved;
            runOnUiThread(() -> {
                if (isDestroyed() || isFinishing()) return;
                current = result;
                if (savedNow) pendingSave = null;
                progress(false, result == null ? "No se pudo conectar. Pide al administrador que revise el acceso."
                    : saveAfterRead != null && !savedNow ? "Conectado. No se pudo guardar el acceso en este teléfono."
                    : result.length() == 0 ? "No hay redes editables." : "Elige la red que quieres cambiar.");
            });
        });
    }

    private void render() {
        bands.removeAllViews();
        if (current == null || busy) return;
        for (int i = 0; i < current.length(); i++) {
            JSONObject row = current.optJSONObject(i);
            if (row == null) continue;
            String band = row.optString("band");
            if (!"2.4".equals(band) && !"5".equals(band)) continue;
            String name = row.isNull("reportedName") ? "" : row.optString("reportedName");
            LinearLayout card = stack(dp(16));
            card.setBackground(chip(Color.WHITE, 16));
            card.addView(label(band + " GHz", 20, INK, true));
            addWithGap(card, label(name.isEmpty() ? "Nombre aún no reportado" : name, 16, MUTED, false), 5);
            addWithGap(card, button("Cambiar nombre", false, () -> edit(band, name, false)), 10);
            addWithGap(card, button("Cambiar clave", true, () -> edit(band, "", true)), 8);
            addWithGap(bands, card, 14);
        }
    }

    private void edit(String band, String value, boolean password) {
        if (busy || service == null) return;
        LinearLayout fields = stack(dp(18));
        EditText input = input(password ? "Nueva clave Wi-Fi" : "Nuevo nombre Wi-Fi",
            InputType.TYPE_CLASS_TEXT | (password ? InputType.TYPE_TEXT_VARIATION_PASSWORD : 0), 32);
        input.setText(value);
        fields.addView(input);
        AlertDialog d = new AlertDialog.Builder(this).setTitle(band + " GHz · " + (password ? "Cambiar clave" : "Cambiar nombre"))
            .setMessage("Al aplicar el cambio, los equipos de esta banda podrían desconectarse. Ten a mano otra forma de acceso.")
            .setView(fields).setNegativeButton("Cancelar", null).setPositiveButton("Aplicar cambio", null).create();
        d.setOnDismissListener(dialog -> input.getText().clear());
        d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String next = input.getText().toString();
            String error = password ? WifiRules.passphraseError(next) : WifiRules.ssidError(next);
            if (error != null || !next.matches("[ -~]+") || next.length() > 32) {
                input.setError(password ? "Usa de 8 a 32 caracteres ASCII imprimibles." : "Usa de 1 a 32 caracteres ASCII imprimibles.");
                return;
            }
            d.dismiss();
            apply(band, next, password);
        });
    }

    private void apply(String band, String value, boolean password) {
        if (busy || service == null) return;
        WifiService active = service;
        String key = session;
        UUID requestId = UUID.randomUUID();
        current = null;
        progress(true, "Enviando el cambio de " + band + " GHz…");
        worker.execute(() -> {
            WifiService.Result answer = WifiService.Result.UNKNOWN;
            try {
                answer = password ? active.changePassphrase(key, requestId, band, value)
                    : active.rename(key, requestId, band, value);
            } catch (Exception ignored) {}
            WifiService.Result result = answer;
            runOnUiThread(() -> {
                if (isDestroyed() || isFinishing()) return;
                String message;
                switch (result) {
                    case PENDING:
                        message = password ? "Solicitud aceptada. Comprueba la clave al reconectar un dispositivo."
                            : "Solicitud aceptada. Verifica el nombre en un dispositivo conectado a esa banda.";
                        break;
                    case SIGN_IN_REQUIRED: message = "Sesión no válida. Cierra sesión y renueva el código de acceso."; break;
                    case REJECTED: message = "Solicitud rechazada. No se aplicó el cambio."; break;
                    default: message = "El resultado no se pudo confirmar. Comprueba en la ONT antes de volver a enviar."; break;
                }
                progress(false, message);
            });
        });
    }

    private void progress(boolean active, String message) {
        busy = active;
        status.setText(message);
        connect.setEnabled(!active);
        exit.setEnabled(!active);
        render();
    }

    private Button button(String title, boolean primary, Runnable action) {
        Button b = new Button(this);
        b.setText(title);
        b.setTextColor(INK);
        b.setAllCaps(false);
        b.setMinHeight(dp(56));
        b.setTextSize(17);
        b.setBackground(chip(primary ? ORANGE : WARM, 9));
        b.setOnClickListener(v -> action.run());
        return b;
    }

    private EditText input(String hint, int type, int length) {
        EditText field = new EditText(this);
        field.setHint(hint);
        field.setInputType(type);
        field.setSingleLine(true);
        field.setFilters(new InputFilter[] {new InputFilter.LengthFilter(length)});
        field.setSaveEnabled(false);
        if (android.os.Build.VERSION.SDK_INT >= 26) field.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        return field;
    }

    @Override protected void onDestroy() {
        session = null;
        worker.shutdownNow();
        super.onDestroy();
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private LinearLayout stack(int padding) {
        LinearLayout view = new LinearLayout(this);
        view.setOrientation(LinearLayout.VERTICAL);
        view.setPadding(padding, padding, padding, padding);
        return view;
    }
    private TextView label(String s, int sp, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(s);
        v.setTextSize(sp);
        v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return v;
    }
    private GradientDrawable chip(int color, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }
    private void addWithGap(LinearLayout to, View view, int gap) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(gap);
        to.addView(view, p);
    }
}
