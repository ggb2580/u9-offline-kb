package com.u9.kb.security;

public final class RequestPath {

    private RequestPath() {
    }

    public static boolean isReadOnlyApi(String path, String method) {
        if (path.equals("/api/auth/login") || path.equals("/api/health")) {
            return true;
        }
        if (path.equals("/api/access/landing")
                || path.equals("/api/access/visible-categories")
                || path.equals("/api/access/modules")
                || path.equals("/api/security/settings/display")
                || path.equals("/api/ai/public")
                || path.equals("/api/agui/run")) {
            return true;
        }
        if (path.equals("/api/feedback") && "POST".equalsIgnoreCase(method)) {
            return true;
        }
        if (path.startsWith("/api/chat/files") || path.startsWith("/api/files/preview")) {
            return true;
        }
        if ("GET".equalsIgnoreCase(method)) {
            return path.startsWith("/api/articles")
                    || path.startsWith("/api/categories")
                    || path.startsWith("/api/search");
        }
        return false;
    }

    public static boolean isAdminApi(String path) {
        return path.startsWith("/api/");
    }

    public static String clientIp(String forwarded, String realIp, String remoteAddr) {
        if (forwarded != null && !forwarded.isBlank()) {
            String first = forwarded.split(",")[0].trim();
            if (!first.isEmpty()) {
                return first;
            }
        }
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        return remoteAddr;
    }
}
