package com.u9.kb.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OutboundUrlGuardTest {

    @Test
    void defaultAllowListAllowsKnownDomains() {
        assertDoesNotThrow(() -> OutboundUrlGuard.validate("https://api.deepseek.com/chat/completions", null));
        assertDoesNotThrow(() -> OutboundUrlGuard.validate("https://open.bigmodel.cn/api/paas/v4/chat/completions", null));
        assertDoesNotThrow(() -> OutboundUrlGuard.validate("https://api.siliconflow.cn/v1/embeddings", null));
        assertDoesNotThrow(() -> OutboundUrlGuard.validate("https://localhost:8080/x", null));
        assertDoesNotThrow(() -> OutboundUrlGuard.validate("https://127.0.0.1:8080/x", null));
    }

    @Test
    void rejectsUnknownDomainByDefault() {
        assertThrows(IllegalArgumentException.class,
                () -> OutboundUrlGuard.validate("https://192.0.2.1/x", null));
    }

    @Test
    void allowsConfiguredDomain() {
        assertDoesNotThrow(() -> OutboundUrlGuard.validate("https://127.0.0.1:9999/x", "127.0.0.1"));
    }

    @Test
    void starAllowsAnyDomain() {
        assertDoesNotThrow(() -> OutboundUrlGuard.validate("https://127.0.0.1:9999/x", "*"));
    }

    @Test
    void rejectsInvalidScheme() {
        assertThrows(IllegalArgumentException.class,
                () -> OutboundUrlGuard.validate("ftp://api.deepseek.com/x", null));
    }

    @Test
    void httpOnlyAllowedOnLoopback() {
        assertDoesNotThrow(() -> OutboundUrlGuard.validate("http://localhost/x", null));
        assertDoesNotThrow(() -> OutboundUrlGuard.validate("http://127.0.0.1/x", null));
        assertThrows(IllegalArgumentException.class,
                () -> OutboundUrlGuard.validate("http://api.deepseek.com/x", null));
    }

    @Test
    void rejectsPrivateAddresses() {
        assertThrows(IllegalArgumentException.class,
                () -> OutboundUrlGuard.validate("https://192.168.1.1/x", null));
        assertThrows(IllegalArgumentException.class,
                () -> OutboundUrlGuard.validate("https://10.0.0.1/x", null));
        assertThrows(IllegalArgumentException.class,
                () -> OutboundUrlGuard.validate("https://172.16.0.1/x", null));
    }
}
