package com.u9.kb.security;

import java.util.HashSet;
import java.util.Set;

/**
 * 服务端派生 principal 的格式与解析工具。
 * principal 只能由服务端根据已认证身份生成，绝不信任客户端传入值。
 * 格式：
 *  - 匿名：null 或空串
 *  - 后台账号：{@code admin:<role>}
 *  - 终端用户：{@code tenant:<tenantId>} 可追加 {@code |kb:<kbId>}
 */
public final class PrincipalUtil {

    public static final String ADMIN_PREFIX = "admin:";

    private PrincipalUtil() {
    }

    public static boolean isAdmin(String principal) {
        return principal != null && principal.startsWith(ADMIN_PREFIX);
    }

    public static String tenantOf(String principal) {
        if (principal == null || principal.isBlank()) {
            return null;
        }
        for (String part : principal.split("\\|")) {
            if (part.startsWith("tenant:")) {
                String v = part.substring(7).trim();
                return v.isEmpty() ? null : v;
            }
        }
        return null;
    }

    public static Set<Long> kbScopeOf(String principal) {
        if (principal == null || principal.isBlank()) {
            return null;
        }
        Set<Long> set = null;
        for (String part : principal.split("\\|")) {
            if (part.startsWith("kb:")) {
                try {
                    if (set == null) {
                        set = new HashSet<>();
                    }
                    set.add(Long.parseLong(part.substring(3).trim()));
                } catch (NumberFormatException ignore) {
                    // 忽略非法 kb id
                }
            }
        }
        return set;
    }
}
