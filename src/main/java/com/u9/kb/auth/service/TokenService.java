package com.u9.kb.auth.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class TokenService {

    private final Map<String, Long> tokens = new ConcurrentHashMap<>();
    private final Map<String, String> owners = new ConcurrentHashMap<>();
    private final Map<String, String> roles = new ConcurrentHashMap<>();
    private final Map<String, Long> issuedAt = new ConcurrentHashMap<>();
    private final long ttlMillis;
    private final org.springframework.beans.factory.ObjectProvider<AdminAccountService> accountProvider;

    public TokenService(@Value("${auth.token-ttl-hours:12}") long ttlHours,
                        org.springframework.beans.factory.ObjectProvider<AdminAccountService> accountProvider) {
        this.ttlMillis = ttlHours * 60 * 60 * 1000;
        this.accountProvider = accountProvider;
    }

    public String issue(String username) {
        return issue(username, null);
    }

    public String issue(String username, String explicitRole) {
        String token = UUID.randomUUID().toString().replace("-", "");
        tokens.put(token, System.currentTimeMillis() + ttlMillis);
        owners.put(token, username == null ? "" : username);
        issuedAt.put(token, System.currentTimeMillis());
        String role = explicitRole;
        if (role == null) {
            AdminAccountService svc = accountProvider.getIfAvailable();
            role = svc == null ? null : svc.roleOf(username);
        }
        roles.put(token, role == null ? RolePolicy.SUPER_ADMIN : role);
        return token;
    }

    public String role(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        return roles.get(token);
    }

    public boolean isValid(String token) {
        if (token == null || token.isBlank()) {
            return false;
        }
        Long expireAt = tokens.get(token);
        if (expireAt == null) {
            return false;
        }
        if (expireAt < System.currentTimeMillis()) {
            tokens.remove(token);
            owners.remove(token);
            roles.remove(token);
            issuedAt.remove(token);
            return false;
        }
        return true;
    }

    public String owner(String token) {
        if (token == null || token.isBlank()) {
            return "";
        }
        return owners.getOrDefault(token, "");
    }

    public void revoke(String token) {
        if (token != null) {
            tokens.remove(token);
            owners.remove(token);
            roles.remove(token);
            issuedAt.remove(token);
        }
    }

    public void revokeByPrefix(String prefix) {
        if (prefix == null || prefix.isBlank()) {
            return;
        }
        for (String t : tokens.keySet()) {
            if (t.startsWith(prefix)) {
                revoke(t);
            }
        }
    }

    public void revokeAll() {
        tokens.clear();
        owners.clear();
        roles.clear();
        issuedAt.clear();
    }

    public java.util.List<java.util.Map<String, Object>> activeSessions() {
        long now = System.currentTimeMillis();
        java.util.List<java.util.Map<String, Object>> out = new java.util.ArrayList<>();
        for (java.util.Map.Entry<String, Long> e : tokens.entrySet()) {
            Long expire = e.getValue();
            if (expire == null || expire < now) {
                continue;
            }
            String token = e.getKey();
            java.util.Map<String, Object> item = new java.util.LinkedHashMap<>();
            item.put("tokenPrefix", token.substring(0, Math.min(8, token.length())));
            item.put("username", owners.getOrDefault(token, ""));
            item.put("role", roles.getOrDefault(token, ""));
            item.put("issuedAt", issuedAt.getOrDefault(token, 0L));
            item.put("expiresAt", expire);
            out.add(item);
        }
        out.sort((a, b) -> Long.compare((Long) b.get("issuedAt"), (Long) a.get("issuedAt")));
        return out;
    }

    public static String fromHeader(String header) {
        if (header == null || header.isBlank()) {
            return null;
        }
        return header.startsWith("Bearer ") ? header.substring(7).trim() : header.trim();
    }
}
