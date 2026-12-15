package com.aldhix.loginapi;
public final class SmartOltWifiRulesSmoke {
    public static void main(String[] args) {
        check(WifiRules.smartOltPasswordError(" FirstPass") != null);
        check(WifiRules.smartOltPasswordError("LastPass ") != null);
        check(WifiRules.smartOltPasswordError("Mid dle!") == null);
        check(WifiRules.smartOltSsidError("Avidtel & casa") != null);
        check(WifiRules.smartOltSsidError(" Avidtel") != null);
        check(WifiRules.smartOltSsidError("Casa 2.4!") == null);
    }
    private static void check(boolean condition) {
        if (!condition) throw new AssertionError();
    }
}
