package com.aldhix.loginapi;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.RouteInfo;
import android.net.Uri;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.app.Activity;
import java.io.IOException;
import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.Proxy;
import java.net.SocketTimeoutException;
import java.net.URL;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLException;

public final class RouterPanelActivity extends Activity {
    private EditText address;
    private TextView status;
    private Button probe;
    private Button manage;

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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            address.setImportantForAutofill(android.view.View.IMPORTANT_FOR_AUTOFILL_NO);
        }
        address.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        address.setHint(R.string.router_panel_address);
        String gateway = privateGateway();
        if (gateway != null) address.setText(gateway);
        body.addView(address);
        probe = new Button(this);
        probe.setText(R.string.router_probe_button);
        probe.setOnClickListener(view -> probeHttps(false));
        body.addView(probe);
        manage = new Button(this);
        manage.setText(R.string.router_panel_manage);
        manage.setOnClickListener(view -> probeHttps(true));
        body.addView(manage);
        status = new TextView(this);
        status.setAccessibilityLiveRegion(android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE);
        body.addView(status);
        setContentView(scroll);
    }

    private Network wifiWithoutVpn() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return null;
        ConnectivityManager manager = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        Network net = manager == null ? null : manager.getActiveNetwork();
        NetworkCapabilities capabilities = net == null ? null : manager.getNetworkCapabilities(net);
        return capabilities != null && capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                && !capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) ? net : null;
    }

    private String privateGateway() {
        Network net = wifiWithoutVpn();
        if (net == null) return null;
        ConnectivityManager manager = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        LinkProperties links = manager == null ? null : manager.getLinkProperties(net);
        if (links == null) return null;
        for (RouteInfo route : links.getRoutes()) {
            if (!route.isDefaultRoute() || route.getGateway() == null) continue;
            String candidate = route.getGateway().getHostAddress();
            if (RouterAddress.privateIpv4(candidate)) return candidate;
        }
        return null;
    }

    // Probe only the selected local address. Do not send credentials or follow redirects.
    private void probeHttps(boolean openPanel) {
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
        manage.setEnabled(false);
        status.setText(R.string.router_probe_running);
        new Thread(() -> {
            HttpsURLConnection connection = null;
            String result;
            boolean verified = false;
            try {
                connection = (HttpsURLConnection) net.openConnection(
                        new URL("https", host, "/"), Proxy.NO_PROXY);
                connection.setConnectTimeout(3500);
                connection.setReadTimeout(3500);
                connection.setInstanceFollowRedirects(false);
                connection.setUseCaches(false);
                // Some router panels reject HEAD; request the same resource as a browser.
                // Inspect status/headers only. Never read the body, submit credentials or follow redirects.
                connection.setRequestMethod("GET");
                int code = connection.getResponseCode();
                if (code >= 200 && code < 300 || code == 401 || code == 405) {
                    verified = true;
                } else if (code >= 300 && code < 400) {
                    String next = connection.getHeaderField("Location");
                    if (next != null) {
                        URL target = new URL(connection.getURL(), next);
                        verified = "https".equals(target.getProtocol()) && host.equals(target.getHost())
                                && (target.getPort() == -1 || target.getPort() == 443)
                                && target.getUserInfo() == null;
                    }
                }
                result = code >= 100 && code <= 599
                        ? getString(R.string.router_probe_response, code)
                        : getString(R.string.router_probe_unavailable);
            } catch (SSLException ignored) {
                result = getString(R.string.router_probe_tls);
            } catch (SocketTimeoutException ignored) {
                result = getString(R.string.router_probe_timeout);
            } catch (NoRouteToHostException ignored) {
                result = getString(R.string.router_probe_unreachable);
            } catch (ConnectException ignored) {
                result = getString(R.string.router_probe_connect);
            } catch (SecurityException ignored) {
                result = getString(R.string.router_probe_permission);
            } catch (IOException ignored) {
                result = getString(R.string.router_probe_unavailable);
            } finally {
                if (connection != null) connection.disconnect();
            }
            final String message = result;
            final boolean canOpen = verified;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                probe.setEnabled(true);
                manage.setEnabled(true);
                if (!net.equals(wifiWithoutVpn()) || !host.equals(address.getText().toString().trim())) {
                    status.setText(R.string.router_probe_changed);
                    return;
                }
                status.setText(message);
                if (openPanel && canOpen) {
                    try {
                        Uri url = new Uri.Builder().scheme("https").authority(host).path("/").build();
                        startActivity(new Intent(Intent.ACTION_VIEW, url).addCategory(Intent.CATEGORY_BROWSABLE));
                    } catch (ActivityNotFoundException ignored) {
                        status.setText(R.string.router_panel_no_browser);
                    }
                }
            });
        }, "mired-router-check").start();
    }


}
