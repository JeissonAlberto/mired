package com.aldhix.loginapi;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;

public final class RouterPanelActivity extends AppCompatActivity {
    private EditText address;
    private TextView status;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setTitle(R.string.router_panel_title);
        ScrollView scroll = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (24 * getResources().getDisplayMetrics().density);
        body.setPadding(pad, pad, pad, pad);
        scroll.addView(body);
        TextView guide = new TextView(this);
        guide.setText(R.string.router_panel_guide);
        body.addView(guide);
        address = new EditText(this);
        address.setSingleLine();
        address.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        address.setHint(R.string.router_panel_address);
        address.setText(readAddress());
        body.addView(address);
        Button open = new Button(this);
        open.setText(R.string.router_panel_open);
        open.setOnClickListener(view -> openRouter());
        body.addView(open);
        status = new TextView(this);
        status.setAccessibilityLiveRegion(android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE);
        body.addView(status);
        setContentView(scroll);
    }

    private File savedAddress() { return new File(getNoBackupFilesDir(), "router-address.txt"); }

    private String readAddress() {
        try (BufferedReader reader = new BufferedReader(new FileReader(savedAddress()))) {
            String saved = reader.readLine();
            return privateIpv4(saved) ? saved : "";
        } catch (IOException ignored) {
            return "";
        }
    }

    static boolean privateIpv4(String host) {
        if (host == null || host.length() > 15) return false;
        String[] parts = host.split("\\.", -1);
        if (parts.length != 4) return false;
        int[] bytes = new int[4];
        for (int i = 0; i < parts.length; i++) {
            if (!parts[i].matches("0|[1-9][0-9]{0,2}")) return false;
            bytes[i] = Integer.parseInt(parts[i]);
            if (bytes[i] > 255) return false;
        }
        return bytes[0] == 10 || (bytes[0] == 172 && bytes[1] >= 16 && bytes[1] <= 31)
                || (bytes[0] == 192 && bytes[1] == 168);
    }

    private boolean wifiWithoutVpn() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return false;
        ConnectivityManager manager = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        Network net = manager == null ? null : manager.getActiveNetwork();
        NetworkCapabilities capabilities = net == null ? null : manager.getNetworkCapabilities(net);
        return capabilities != null && capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                && !capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN);
    }

    private void openRouter() {
        String host = address.getText().toString().trim();
        if (!privateIpv4(host)) {
            address.setError(getString(R.string.router_panel_invalid));
            address.requestFocus();
            return;
        }
        if (!wifiWithoutVpn()) {
            status.setText(R.string.router_panel_wifi_needed);
            return;
        }
        Uri url = new Uri.Builder().scheme("https").authority(host).path("/").build();
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, url).addCategory(Intent.CATEGORY_BROWSABLE));
            try (FileWriter writer = new FileWriter(savedAddress())) { writer.write(host); }
            catch (IOException ignored) { /* Panel still works without history. */ }
            status.setText(R.string.router_panel_return);
        } catch (ActivityNotFoundException ignored) {
            status.setText(R.string.router_panel_no_browser);
        }
    }
}
