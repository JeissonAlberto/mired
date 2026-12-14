package com.aldhix.loginapi;

public final class WifiRulesSmoke {
    private static int tested;
    private static void check(boolean ok) { if (!ok) throw new AssertionError("Caso " + tested); tested++; }
    public static void main(String[] args) {
        check(WifiRules.ssidError("Avidtel-Casa") == null);
        check(WifiRules.ssidError("é".repeat(16)) == null);
        check(WifiRules.ssidError("é".repeat(17)) != null);
        check(WifiRules.ssidError("a\nb") != null);
        check(WifiRules.ssidError("   ") != null);
        check(WifiRules.ssidError(null) != null);
        check(WifiRules.passphraseError("Demo-1234") == null);
        check(WifiRules.passphraseError("1234567") != null);
        check(WifiRules.passphraseError("a".repeat(63)) == null);
        check(WifiRules.passphraseError("a".repeat(64)) != null);
        check(WifiRules.passphraseError("        ") != null);
        check(WifiRules.passphraseError("Demo-🙂123") != null);
        check("02:AA:BB:CC:DD:EE".equals(WifiRules.blockableMac("02-aa-bb-cc-dd-ee")));
        check(WifiRules.blockableMac("00:00:00:00:00:00") == null);
        check(WifiRules.blockableMac("FF:FF:FF:FF:FF:FF") == null);
        check(WifiRules.blockableMac("01:22:33:44:55:66") == null);
        check(WifiRules.blockableMac("22:33:44:55:66") == null);
        check(WifiRules.blockableMac(null) == null);
        System.out.println("WifiRules: " + tested + " cases passed");
    }
}
