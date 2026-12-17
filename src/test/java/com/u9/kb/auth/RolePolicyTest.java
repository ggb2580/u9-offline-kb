package com.u9.kb.auth;

import com.u9.kb.auth.service.RolePolicy;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RolePolicyTest {

    private final RolePolicy policy = new RolePolicy();

    @Test
    void levelOrdering() {
        assertEquals(0, policy.level(null));
        assertEquals(0, policy.level("UNKNOWN"));
        assertEquals(1, policy.level(RolePolicy.VIEWER));
        assertEquals(2, policy.level(RolePolicy.EDITOR));
        assertEquals(3, policy.level(RolePolicy.ADMIN));
        assertEquals(4, policy.level(RolePolicy.SUPER_ADMIN));
    }

    @Test
    void superAdminCanEverything() {
        assertTrue(policy.can(RolePolicy.SUPER_ADMIN, "/api/admin/accounts", "DELETE"));
        assertTrue(policy.can(RolePolicy.SUPER_ADMIN, "/api/admin/sessions", "DELETE"));
        assertTrue(policy.can(RolePolicy.SUPER_ADMIN, "/api/tenants", "POST"));
        assertTrue(policy.can(RolePolicy.SUPER_ADMIN, "/api/knowledge-bases", "PUT"));
    }

    @Test
    void adminCannotManageAccountsOrSessions() {
        // /api/admin/accounts 和 /api/admin/sessions 的所有操作（含 GET）都需要 SUPER_ADMIN
        assertFalse(policy.can(RolePolicy.ADMIN, "/api/admin/accounts", "POST"));
        assertFalse(policy.can(RolePolicy.ADMIN, "/api/admin/accounts", "GET"));
        assertFalse(policy.can(RolePolicy.ADMIN, "/api/admin/sessions", "DELETE"));
        assertFalse(policy.can(RolePolicy.ADMIN, "/api/admin/sessions", "GET"));
        assertTrue(policy.can(RolePolicy.SUPER_ADMIN, "/api/admin/accounts", "GET"));
        assertTrue(policy.can(RolePolicy.SUPER_ADMIN, "/api/admin/accounts", "DELETE"));
        assertTrue(policy.can(RolePolicy.ADMIN, "/api/security/settings", "PUT"));
        assertTrue(policy.can(RolePolicy.ADMIN, "/api/ai/config", "PUT"));
    }

    @Test
    void viewerCanOnlyRead() {
        // VIEWER 对高权限路径连读都不行
        assertFalse(policy.can(RolePolicy.VIEWER, "/api/admin/accounts", "GET"));
        assertFalse(policy.can(RolePolicy.VIEWER, "/api/security/settings", "GET"));
        assertFalse(policy.can(RolePolicy.VIEWER, "/api/security/settings", "PUT"));
        assertFalse(policy.can(RolePolicy.VIEWER, "/api/tenants", "POST"));
        // VIEWER 不能读/写知识库管理接口
        assertFalse(policy.can(RolePolicy.VIEWER, "/api/knowledge", "GET"));
        assertFalse(policy.can(RolePolicy.VIEWER, "/api/knowledge/upload", "POST"));
        // EDITOR 可以读知识库
        assertTrue(policy.can(RolePolicy.EDITOR, "/api/knowledge", "GET"));
    }

    @Test
    void nullRoleCannotAnything() {
        assertFalse(policy.can(null, "/api/security/settings", "GET"));
    }
}
