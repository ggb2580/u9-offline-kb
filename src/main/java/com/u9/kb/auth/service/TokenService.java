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
    private final long ttlMillis;

    public TokenService(@Value("${auth.token-ttl-hours:12}") long ttlHours) {
        this.ttlMillis = ttlHours * 60 * 60 * 1000;
    }

    public String issue(String username) {
        String token = UUID.randomUUID().toString().replace("-", "");
        tokens.put(token, System.currentTimeMillis() + ttlMillis);
        owners.put(token, username == null ? "" : username);
        return token;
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
        }
    }

    public void revokeAll() {
        tokens.clear();
        owners.clear();
    }

    public static String fromHeader(String header) {
        if (header == null || header.isBlank()) {
            return null;
        }
        return header.startsWith("Bearer ") ? header.substring(7).trim() : header.trim();
    }
}
