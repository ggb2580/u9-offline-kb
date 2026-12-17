package com.u9.kb.auth.interceptor;

import com.u9.kb.auth.service.RolePolicy;
import com.u9.kb.auth.service.TokenService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Component
public class AdminRoleInterceptor implements HandlerInterceptor {

    private final TokenService tokenService;
    private final RolePolicy rolePolicy;

    public AdminRoleInterceptor(TokenService tokenService, RolePolicy rolePolicy) {
        this.tokenService = tokenService;
        this.rolePolicy = rolePolicy;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
        String method = request.getMethod();
        if ("OPTIONS".equalsIgnoreCase(method) || "GET".equalsIgnoreCase(method) || "HEAD".equalsIgnoreCase(method)) {
            return true;
        }
        String path = request.getRequestURI();
        if (!isManagedWrite(path)) {
            return true;
        }
        String token = TokenService.fromHeader(request.getHeader("Authorization"));
        if (!tokenService.isValid(token)) {
            return true;
        }
        String role = tokenService.role(token);
        if (rolePolicy.can(role, path, method)) {
            return true;
        }
        response.setStatus(403);
        response.setContentType("application/json;charset=UTF-8");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"code\":403,\"message\":\"当前角色无权限执行此操作\",\"data\":null}");
        return false;
    }

    private boolean isManagedWrite(String path) {
        return path.startsWith("/api/admin/")
                || path.startsWith("/api/security/settings")
                || path.startsWith("/api/ai/config")
                || path.startsWith("/api/rag/config")
                || path.startsWith("/api/access/grant")
                || path.startsWith("/api/access/revoke")
                || path.startsWith("/api/tenants")
                || path.startsWith("/api/knowledge-bases")
                || path.startsWith("/api/knowledge")
                || path.startsWith("/api/articles")
                || path.startsWith("/api/categories")
                || path.startsWith("/api/feedback")
                || path.startsWith("/api/chat/files");
    }
}
