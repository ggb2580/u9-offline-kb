package com.u9.kb.auth.service;

import org.springframework.stereotype.Component;

@Component
public class RolePolicy {

    public static final String SUPER_ADMIN = "SUPER_ADMIN";
    public static final String ADMIN = "ADMIN";
    public static final String EDITOR = "EDITOR";
    public static final String VIEWER = "VIEWER";

    public int level(String role) {
        if (role == null) {
            return 0;
        }
        return switch (role) {
            case SUPER_ADMIN -> 4;
            case ADMIN -> 3;
            case EDITOR -> 2;
            case VIEWER -> 1;
            default -> 0;
        };
    }

    public boolean can(String role, String path, String method) {
        int lv = level(role);
        if (lv == 0) {
            return false;
        }
        boolean write = !"GET".equalsIgnoreCase(method) && !"HEAD".equalsIgnoreCase(method) && !"OPTIONS".equalsIgnoreCase(method);
        if (!write) {
            return true;
        }
        if (path.startsWith("/api/admin/accounts")
                || path.startsWith("/api/admin/sessions")) {
            return lv >= level(SUPER_ADMIN);
        }
        if (path.startsWith("/api/security/settings")
                || path.startsWith("/api/ai/config")
                || path.startsWith("/api/rag/config")
                || path.startsWith("/api/access/grant")
                || path.startsWith("/api/access/revoke")
                || (path.startsWith("/api/access/users/") && path.endsWith("/tenant"))
                || path.startsWith("/api/tenants")
                || path.startsWith("/api/knowledge-bases")) {
            return lv >= level(ADMIN);
        }
        if (path.startsWith("/api/knowledge")
                || path.startsWith("/api/chat/files")
                || path.startsWith("/api/files/preview")) {
            return lv >= level(EDITOR);
        }
        return lv >= level(EDITOR);
    }
}
