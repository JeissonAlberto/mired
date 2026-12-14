package com.aldhix.loginapi;

import androidx.appcompat.app.AppCompatActivity;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.RouteInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import java.net.InetAddress;
import java.util.LinkedHashSet;
import java.util.Set;
import org.json.JSONException;
import org.json.JSONObject;

public class ServicesActivityModem extends AppCompatActivity {
    private TextView wifiStatus, wifiDetails, serviceStatus;
    private Button serviceRetry, updatePassword;
    private LocalStorage localStorage;
    private boolean loading;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_services_activitymodem);
        localStorage = new LocalStorage(this);
        wifiStatus = findViewById(R.id.wifiStatus);
        wifiDetails = findViewById(R.id.wifiDetails);
        serviceStatus = findViewById(R.id.serviceStatus);
        serviceRetry = findViewById(R.id.serviceRetry);
        updatePassword = findViewById(R.id.btnUpdate);
        findViewById(R.id.wifiRefresh).setOnClickListener(view -> refreshWifi());
        Button details = findViewById(R.id.wifiToggleDetails);
        details.setOnClickListener(view -> {
            boolean show = wifiDetails.getVisibility() != View.VISIBLE;
            wifiDetails.setVisibility(show ? View.VISIBLE : View.GONE);
            details.setText(show ? R.string.wifi_hide_details : R.string.wifi_show_details);
        });
        serviceRetry.setOnClickListener(view -> loadService());
        updatePassword.setOnClickListener(view -> {
            startActivity(new Intent(this, UpdatePasswordActivity.class));
            finish();
        });
        loadService();
    }

    @Override protected void onResume() {
        super.onResume();
        refreshWifi();
    }

    private void refreshWifi() {
        wifiDetails.setText(R.string.wifi_details_unavailable);
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            wifiStatus.setText(R.string.wifi_status_old_android);
            return;
        }
        ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        Network net = cm == null ? null : cm.getActiveNetwork();
        NetworkCapabilities caps = net == null ? null : cm.getNetworkCapabilities(net);
        if (caps == null) {
            wifiStatus.setText(R.string.wifi_status_no_network);
            return;
        }
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
            wifiStatus.setText(R.string.wifi_status_vpn);
            return;
        }
        if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
            wifiStatus.setText(R.string.wifi_status_not_wifi);
            return;
        }
        wifiStatus.setText(caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)
                ? R.string.wifi_status_portal
                : caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                    ? R.string.wifi_status_validated : R.string.wifi_status_unverified);

        LinkProperties props = cm.getLinkProperties(net);
        if (props == null || !net.equals(cm.getActiveNetwork())) return;
        Set<String> gateways = new LinkedHashSet<>();
        for (RouteInfo route : props.getRoutes()) {
            if (route.isDefaultRoute() && route.getGateway() != null && !route.getGateway().isAnyLocalAddress()) {
                gateways.add(route.getGateway().getHostAddress());
            }
        }
        Set<String> dns = new LinkedHashSet<>();
        for (InetAddress address : props.getDnsServers()) dns.add(address.getHostAddress());
        String unknown = getString(R.string.wifi_details_unknown);
        wifiDetails.setText(getString(R.string.wifi_details_format,
                gateways.isEmpty() ? unknown : TextUtils.join(", ", gateways),
                dns.isEmpty() ? unknown : TextUtils.join(", ", dns)));
    }

    private void loadService() {
        if (loading) return;
        String email = localStorage.getEmail();
        serviceRetry.setVisibility(View.GONE);
        updatePassword.setEnabled(false);
        if (TextUtils.isEmpty(email)) {
            serviceStatus.setText(R.string.wifi_service_signin);
            return;
        }
        loading = true;
        serviceStatus.setText(R.string.wifi_service_loading);
        String url = getString(R.string.api_server) + "/servicesByUserEmail/" + Uri.encode(email);
        new Thread(() -> {
            Http http = new Http(this, url);
            http.setMethod("GET");
            http.send();
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                loading = false;
                int code = http.getStatusCode();
                if (code != 200 || TextUtils.isEmpty(http.getResponse())) {
                    if (code == 401 || code == 403) serviceStatus.setText(R.string.wifi_service_signin);
                    else serviceUnavailable();
                    return;
                }
                try {
                    JSONObject result = new JSONObject(http.getResponse());
                    String ssid = result.optString("ssid", "");
                    String serviceId = result.optString("id", "");
                    setDetail(R.id.tvTecnologia, R.string.wifi_tech, result.optString("tipo_de_tecnologia", ""));
                    setDetail(R.id.tvPrecio, R.string.wifi_price, result.optString("precio", ""));
                    setDetail(R.id.tvVelocidad, R.string.wifi_speed, result.optString("velocidad", ""));
                    setDetail(R.id.tvSSID, R.string.wifi_ssid, ssid);
                    if (!TextUtils.isEmpty(ssid) && !TextUtils.isEmpty(serviceId)) {
                        localStorage.setSSID(ssid);
                        localStorage.setServiceId(serviceId);
                        updatePassword.setEnabled(true);
                    }
                    serviceStatus.setText(R.string.wifi_service_loaded);
                } catch (JSONException ignored) {
                    serviceUnavailable();
                }
            });
        }).start();
    }

    private void serviceUnavailable() {
        serviceStatus.setText(R.string.wifi_service_unavailable);
        serviceRetry.setVisibility(View.VISIBLE);
    }

    private void setDetail(int view, int format, String value) {
        TextView label = findViewById(view);
        label.setText(getString(format, TextUtils.isEmpty(value) ? getString(R.string.wifi_details_unknown) : value));
    }
}
