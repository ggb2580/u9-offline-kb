package com.u9.kb.security;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class PrincipalUtilTest {

    @Test
    void adminPrefix() {
        assertTrue(PrincipalUtil.isAdmin("admin:SUPER_ADMIN"));
        assertFalse(PrincipalUtil.isAdmin("tenant:t1"));
        assertFalse(PrincipalUtil.isAdmin(null));
        assertFalse(PrincipalUtil.isAdmin(""));
    }

    @Test
    void tenantOf() {
        assertEquals("t1", PrincipalUtil.tenantOf("tenant:t1|kb:1"));
        assertNull(PrincipalUtil.tenantOf("admin:SUPER_ADMIN"));
        assertNull(PrincipalUtil.tenantOf(null));
    }

    @Test
    void kbScopeOf() {
        Set<Long> scope = PrincipalUtil.kbScopeOf("tenant:t1|kb:3|kb:7");
        assertNotNull(scope);
        assertEquals(2, scope.size());
        assertTrue(scope.contains(3L));
        assertTrue(scope.contains(7L));
        assertNull(PrincipalUtil.kbScopeOf("tenant:t1"));
    }
}
