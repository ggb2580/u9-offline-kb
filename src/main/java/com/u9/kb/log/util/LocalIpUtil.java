package com.u9.kb.log.util;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Enumeration;

public final class LocalIpUtil {

    private static final String CACHED;

    static {
        String found = null;
        try {
            Enumeration<NetworkInterface> nics = NetworkInterface.getNetworkInterfaces();
            while (nics.hasMoreElements() && found == null) {
                NetworkInterface ni = nics.nextElement();
                if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()) {
                    continue;
                }
                String name = ni.getDisplayName() == null ? "" : ni.getDisplayName().toLowerCase();
                if (name.contains("vmware") || name.contains("virtual") || name.contains("vethernet")
                        || name.contains("wsl") || name.contains("docker") || name.contains("hyper-v")
                        || name.contains("teredo") || name.contains("6to4")) {
                    continue;
                }
                Enumeration<InetAddress> addresses = ni.getInetAddresses();
                while (addresses.hasMoreElements()) {
                    InetAddress addr = addresses.nextElement();
                    if (addr instanceof Inet4Address && addr.isSiteLocalAddress() && !addr.isLinkLocalAddress()) {
                        found = addr.getHostAddress();
                        break;
                    }
                }
            }
        } catch (Exception ignored) {
        }
        CACHED = found;
    }

    private LocalIpUtil() {
    }

    public static String getLocalIp() {
        return CACHED;
    }
}
