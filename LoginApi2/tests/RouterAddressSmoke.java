package com.aldhix.loginapi;

public final class RouterAddressSmoke {
    public static void main(String[] args) {
        String[] accepted = {"192.168.0.1", "10.0.0.1", "172.16.0.1", "172.31.255.254"};
        String[] rejected = {null, "", "8.8.8.8", "127.0.0.1", "169.254.1.2", "172.15.0.1",
                "172.32.0.1", "192.168.001.1", "192.168.256.1", "192.168.0.1:443",
                "https://192.168.0.1", "router.local", "::1"};
        for (String input : accepted) {
            if (!RouterAddress.privateIpv4(input)) throw new AssertionError("Expected LAN address");
        }
        for (String input : rejected) {
            if (RouterAddress.privateIpv4(input)) throw new AssertionError("Expected rejection");
        }
        System.out.println("RouterAddress: 17 cases passed");
    }
}
