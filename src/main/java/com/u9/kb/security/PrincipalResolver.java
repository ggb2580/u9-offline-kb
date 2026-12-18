package com.u9.kb.security;

import com.u9.kb.auth.service.TokenService;
import jakarta.servlet.http.HttpServletRequest;

/**
 * 服务端 principal 解析：从登录 token 派生，绝不信任客户端传入值。
 */
public final class PrincipalResolver {

    private PrincipalResolver() {
    }

    /**
     * 从请求的 Authorization 头派生后台 principal（admin:<role>）。
     * 未登录或角色为空返回 null。
     */
    public static String fromRequest(HttpServletRequest request, TokenService tokenService) {
        if (request == null || tokenService == null) return null;
        String token = TokenService.fromHeader(request.getHeader("Authorization"));
        if (!tokenService.isValid(token)) return null;
        String role = tokenService.role(token);
        if (role == null || role.isBlank()) return null;
        return PrincipalUtil.ADMIN_PREFIX + role;
    }

    /** 派生 operator（用于审计）：优先 username，其次 role。 */
    public static String operator(HttpServletRequest request, TokenService tokenService) {
        if (request == null || tokenService == null) return "anonymous";
        String token = TokenService.fromHeader(request.getHeader("Authorization"));
        if (!tokenService.isValid(token)) return "anonymous";
        String owner = tokenService.owner(token);
        if (owner != null && !owner.isBlank()) return owner;
        String role = tokenService.role(token);
        return role == null || role.isBlank() ? "anonymous" : role;
    }
}
