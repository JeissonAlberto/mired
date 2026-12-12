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
import java.net.Proxy;
import java.net.SocketTimeoutException;
import java.net.URL;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLException;

public final class RouterPanelActivity extends AppCompatActivity {
    private EditText address;
    private TextView status;
    private Button probe;
    private Button open;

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
        probe = new Button(this);
        probe.setText(R.string.router_probe_button);
        probe.setOnClickListener(view -> probeHttps());
        body.addView(probe);
        open = new Button(this);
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
            return RouterAddress.privateIpv4(saved) ? saved : "";
        } catch (IOException ignored) {
            return "";
        }
    }

    private Network wifiWithoutVpn() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return null;
        ConnectivityManager manager = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        Network net = manager == null ? null : manager.getActiveNetwork();
        NetworkCapabilities capabilities = net == null ? null : manager.getNetworkCapabilities(net);
        return capabilities != null && capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                && !capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) ? net : null;
    }

    // Single read-only check of a user-entered LAN destination. No login or redirects.
    private void probeHttps() {
        String host = address.getText().toString().trim();
        if (!RouterAddress.privateIpv4(host)) {
            address.setError(getString(R.string.router_panel_invalid));
            address.requestFocus();
            return;
        }
        final Network net = wifiWithoutVpn();
        if (net == null) {
            status.setText(R.string.router_panel_wifi_needed);
            return;
        }
        probe.setEnabled(false);
        open.setEnabled(false);
        status.setText(R.string.router_probe_running);
        new Thread(() -> {
            HttpsURLConnection connection = null;
            String result;
            try {
                connection = (HttpsURLConnection) net.openConnection(
                        new URL("https", host, "/"), Proxy.NO_PROXY);
                connection.setConnectTimeout(3500);
                connection.setReadTimeout(3500);
                connection.setInstanceFollowRedirects(false);
                connection.setUseCaches(false);
                connection.setRequestMethod("HEAD");
                int code = connection.getResponseCode();
                result = code >= 100 && code <= 599
                        ? getString(R.string.router_probe_response, code)
                        : getString(R.string.router_probe_unavailable);
            } catch (SSLException ignored) {
                result = getString(R.string.router_probe_tls);
            } catch (SocketTimeoutException ignored) {
                result = getString(R.string.router_probe_timeout);
            } catch (IOException | SecurityException ignored) {
                result = getString(R.string.router_probe_unavailable);
            } finally {
                if (connection != null) connection.disconnect();
            }
            final String message = result;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                probe.setEnabled(true);
                open.setEnabled(true);
                if (!net.equals(wifiWithoutVpn()) || !host.equals(address.getText().toString().trim())) {
                    status.setText(R.string.router_probe_changed);
                    return;
                }
                status.setText(message);
            });
        }, "mired-router-check").start();
    }

    private void openRouter() {
        String host = address.getText().toString().trim();
        if (!RouterAddress.privateIpv4(host)) {
            address.setError(getString(R.string.router_panel_invalid));
            address.requestFocus();
            return;
        }
        if (wifiWithoutVpn() == null) {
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
