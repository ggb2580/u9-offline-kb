package com.u9.kb.security;

import java.net.InetAddress;
import java.net.URI;
import java.util.Locale;

public final class OutboundUrlGuard {

    public static final String DEFAULT_ALLOW_LIST = String.join(",",
            "api.siliconflow.cn", "open.bigmodel.cn", "api.deepseek.com", "api.openai.com",
            "dashscope.aliyuncs.com", "api.moonshot.cn", "localhost", "127.0.0.1");

    private OutboundUrlGuard() {
    }

    public static void validate(String url, String allowList) {
        URI uri;
        try {
            uri = URI.create(url);
        } catch (Exception e) {
            throw new IllegalArgumentException("出站地址格式非法");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!"https".equals(scheme) && !"http".equals(scheme)) {
            throw new IllegalArgumentException("出站地址仅支持 http/https");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("出站地址缺少主机");
        }
        String lower = host.toLowerCase(Locale.ROOT);
        boolean allowed = false;
        for (String raw : (allowList == null || allowList.isBlank() ? DEFAULT_ALLOW_LIST : allowList).split(",")) {
            String candidate = raw.trim().toLowerCase(Locale.ROOT);
            if (!candidate.isEmpty() && (candidate.equals(lower) || candidate.equals("*"))) {
                allowed = true;
                break;
            }
        }
        if (!allowed) {
            throw new IllegalArgumentException("出站地址不在白名单: " + host);
        }
        if ("http".equals(scheme) && !isLoopback(lower)) {
            throw new IllegalArgumentException("非本机地址必须使用 https");
        }
        if (isPrivateAddress(lower)) {
            throw new IllegalArgumentException("出站地址不允许指向内网");
        }
    }

    private static boolean isLoopback(String host) {
        return "localhost".equals(host) || "127.0.0.1".equals(host);
    }

    private static boolean isPrivateAddress(String host) {
        if (isLoopback(host)) return false;
        if (host.endsWith(".localhost")) return true;
        try {
            InetAddress addr = InetAddress.getByName(host);
            byte[] b = addr.getAddress();
            if (b.length == 4) {
                int a = b[0] & 0xff;
                return a == 10 || a == 127 || a == 0
                        || (a == 172 && (b[1] & 0xff) >= 16 && (b[1] & 0xff) <= 31)
                        || (a == 192 && (b[1] & 0xff) == 168)
                        || (a == 169 && (b[1] & 0xff) == 254);
            }
            if (b.length == 16) {
                return (b[0] & 0xfe) == 0xfc || b[0] == 0xfe && (b[1] & 0xff) <= 0xbf;
            }
        } catch (Exception ignored) {
            return true;
        }
        return false;
    }
}
