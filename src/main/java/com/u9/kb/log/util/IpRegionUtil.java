package com.u9.kb.log.util;

import org.lionsoul.ip2region.service.Config;
import org.lionsoul.ip2region.service.Ip2Region;

import java.io.InputStream;

public final class IpRegionUtil {

    private static final Ip2Region SEARCHER;

    static {
        Ip2Region region = null;
        try (InputStream in = IpRegionUtil.class.getClassLoader().getResourceAsStream("ip2region/ip2region.xdb")) {
            if (in != null) {
                Config config = Config.custom()
                        .setCachePolicy(Config.BufferCache)
                        .setXdbInputStream(in)
                        .asV4();
                region = Ip2Region.create(config, null);
            }
        } catch (Throwable ignored) {
        }
        SEARCHER = region;
    }

    private IpRegionUtil() {
    }

    public static String resolve(String ip) {
        if (ip == null || ip.isBlank()) {
            return "未知";
        }
        String addr = ip.trim();
        if (isLoopback(addr)) {
            return "本机";
        }
        if (isPrivate(addr)) {
            return "内网IP";
        }
        if (SEARCHER == null) {
            return "未知";
        }
        try {
            String raw = SEARCHER.search(addr);
            return format(raw);
        } catch (Throwable e) {
            return "未知";
        }
    }

    private static String format(String raw) {
        if (raw == null || raw.isBlank()) {
            return "未知";
        }
        String[] parts = raw.split("\\|");
        if (parts.length < 3) {
            return "未知";
        }
        String country = parts[0];
        String province = parts[1];
        String city = parts[2];
        if ("Reserved".equals(country) || "0".equals(country) || country.isBlank()) {
            return "内网IP";
        }
        if ("中国".equals(country)) {
            String p = "0".equals(province) || province.isBlank() ? "" : province;
            String c = "0".equals(city) || city.isBlank() ? "" : city;
            if (!p.isEmpty() && !c.isEmpty() && !p.equals(c)) {
                return p + "·" + c;
            }
            if (!c.isEmpty()) {
                return c;
            }
            if (!p.isEmpty()) {
                return p;
            }
            return "中国";
        }
        if (!"0".equals(province) && !province.isBlank()) {
            return province;
        }
        return country;
    }

    private static boolean isLoopback(String ip) {
        return "::1".equals(ip) || "0:0:0:0:0:0:0:1".equals(ip)
                || ip.equals("127.0.0.1") || ip.startsWith("127.");
    }

    private static boolean isPrivate(String ip) {
        if (!ip.matches("\\d+\\.\\d+\\.\\d+\\.\\d+")) {
            return false;
        }
        String[] p = ip.split("\\.");
        int a = Integer.parseInt(p[0]);
        int b = Integer.parseInt(p[1]);
        if (a == 10 || a == 127 || a == 0) {
            return true;
        }
        if (a == 172 && b >= 16 && b <= 31) {
            return true;
        }
        if (a == 192 && b == 168) {
            return true;
        }
        if (a == 169 && b == 254) {
            return true;
        }
        return a == 100 && b >= 64 && b <= 127;
    }
}
