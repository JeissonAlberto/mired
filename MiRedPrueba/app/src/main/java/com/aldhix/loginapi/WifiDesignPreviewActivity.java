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
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

public final class WifiDesignPreviewActivity extends Activity {
    private static final int ORANGE = 0xffe36d2b;
    private static final int GOLD = 0xffefaf11;
    private static final int WARM = 0xffffeee3;
    private static final int INK = 0xff21160f;
    private static final int MUTED = 0xff5f4a3a;
    private static final int BG = 0xfffaf6f1;
    private String demoName = "AVIDTEL-Casa";
    private final Set<String> blocked = new LinkedHashSet<>();
    private TextView networkValue;
    private TextView macValue;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (state == null) {
            blocked.add("02:11:22:33:44:55");
        } else {
            demoName = state.getString("demoName", "AVIDTEL-Casa");
            java.util.ArrayList<String> list = state.getStringArrayList("demoBlocked");
            if (list != null) blocked.addAll(list);
        }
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
        addWithGap(page, label("Administra tu red desde un solo lugar.", 16, MUTED, false), 4);
        TextView demo = label("VISTA PREVIA · NO CONECTADA", 13, INK, true);
        demo.setPadding(dp(12), dp(8), dp(12), dp(8));
        demo.setBackground(chip(0xffffedbb, 10));
        addWithGap(page, demo, 16);
        networkValue = addCard(page, "Nombre de la red", demoName, "Editar nombre", false, this::changeName);
        addCard(page, "Clave Wi-Fi", "••••••••••", "Cambiar clave", true, this::changePassword);
        macValue = addCard(page, "Filtro MAC", macSummary(), "Gestionar dispositivos", false, this::manageFilter);
        addWithGap(page, label("Datos ficticios. Ninguna acción cambia tu router.", 14, MUTED, false), 20);
        setContentView(scroll);
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("demoName", demoName);
        state.putStringArrayList("demoBlocked", new java.util.ArrayList<>(blocked));
    }

    private TextView addCard(LinearLayout page, String title, String detail, String action, boolean primary, Runnable click) {
        LinearLayout card = stack(dp(16));
        card.setBackground(chip(Color.WHITE, 16));
        card.addView(label(title, 19, INK, true));
        TextView value = label(detail, 16, MUTED, false);
        addWithGap(card, value, 4);
        Button button = new Button(this);
        button.setText(action);
        button.setAllCaps(false);
        button.setTextColor(INK);
        button.setMinHeight(dp(48));
        button.setBackground(chip(primary ? ORANGE : WARM, 9));
        addWithGap(card, button, 12);
        button.setOnClickListener(v -> click.run());
        addWithGap(page, card, 14);
        return value;
    }

    private void changeName() {
        edit("Nombre de la red", "Nombre de ejemplo. En la app real, cambiarlo podría desconectar tus equipos.",
            demoName, InputType.TYPE_CLASS_TEXT, 32, value -> {
                if (value.trim().isEmpty() || value.getBytes(StandardCharsets.UTF_8).length > 32) return "Usa entre 1 y 32 bytes.";
                demoName = value;
                networkValue.setText(demoName);
                return null;
            });
    }

    private void changePassword() {
        edit("Cambiar clave Wi-Fi", "Escribe solo una clave ficticia. No se guardará ni enviará.",
            "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD, 63, value -> {
                if (value.length() < 8 || value.length() > 63 || !value.matches("[ -~]+"))
                    return "Para la prueba, usa de 8 a 63 caracteres ASCII.";
                return null;
            });
    }

    private void manageFilter() {
        String[] entries = blocked.toArray(new String[0]);
        AlertDialog.Builder dialog = new AlertDialog.Builder(this)
            .setTitle("Filtro MAC · lista de bloqueo")
            .setPositiveButton("Agregar MAC", (d, w) -> addMac())
            .setNegativeButton("Cerrar", null);
        if (entries.length == 0) dialog.setMessage("Sin MAC bloqueadas en esta simulación.");
        else dialog.setItems(entries, (d, i) -> new AlertDialog.Builder(this)
            .setTitle("Quitar bloqueo de ejemplo")
            .setMessage(entries[i])
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Quitar", (d2, w) -> { blocked.remove(entries[i]); macValue.setText(macSummary()); }).show());
        dialog.show();
    }

    private void addMac() {
        edit("Agregar MAC de ejemplo", "Formato: 02:AA:BB:CC:DD:EE", "", InputType.TYPE_CLASS_TEXT, 17, value -> {
            String m = value.trim().toUpperCase(Locale.ROOT);
            if (!m.matches("(?:[0-9A-F]{2}:){5}[0-9A-F]{2}")) return "Escribe seis pares hexadecimales.";
            if ((Integer.parseInt(m.substring(0, 2), 16) & 1) != 0 || m.equals("00:00:00:00:00:00"))
                return "Usa la dirección unicast de un dispositivo.";
            if (!blocked.add(m)) return "Esa dirección ya está en la lista.";
            macValue.setText(macSummary());
            return null;
        });
    }

    private String macSummary() {
        return blocked.size() + (blocked.size() == 1 ? " dispositivo bloqueado · ejemplo" : " dispositivos bloqueados · ejemplo");
    }

    private interface LocalEdit { String apply(String value); }

    private void edit(String title, String note, String current, int type, int max, LocalEdit change) {
        LinearLayout fields = stack(dp(20));
        fields.addView(label(note, 15, MUTED, false));
        EditText input = new EditText(this);
        input.setHint("Valor de ejemplo");
        input.setInputType(type);
        input.setSingleLine(true);
        input.setFilters(new InputFilter[] {new InputFilter.LengthFilter(max)});
        input.setText(current);
        input.setSaveEnabled(false);
        if (android.os.Build.VERSION.SDK_INT >= 26) input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        addWithGap(fields, input, 12);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(title).setView(fields)
            .setPositiveButton("Simular", null).setNegativeButton("Cancelar", null).create();
        dialog.setOnDismissListener(d -> input.getText().clear());
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String error = change.apply(input.getText().toString());
            if (error != null) { input.setError(error); return; }
            dialog.dismiss();
            android.widget.Toast.makeText(this, "Simulación completada. Router sin cambios.", android.widget.Toast.LENGTH_SHORT).show();
        });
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
