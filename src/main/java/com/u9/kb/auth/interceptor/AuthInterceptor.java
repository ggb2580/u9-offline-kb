package com.u9.kb.auth.interceptor;

import com.u9.kb.auth.service.TokenService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Component
public class AuthInterceptor implements HandlerInterceptor {

    private final TokenService tokenService;

    public AuthInterceptor(TokenService tokenService) {
        this.tokenService = tokenService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
        String method = request.getMethod();
        if ("OPTIONS".equalsIgnoreCase(method)) {
            return true;
        }
        String path = request.getRequestURI();
        if (isPublic(path, method)) {
            return true;
        }
        String token = TokenService.fromHeader(request.getHeader("Authorization"));
        if (tokenService.isValid(token)) {
            return true;
        }
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"code\":401,\"message\":\"未登录或登录已过期\",\"data\":null}");
        return false;
    }

    private boolean isPublic(String path, String method) {
        if (path.equals("/api/auth/login") || path.equals("/api/auth/admin-login") || path.equals("/api/health")) {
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
        if (path.startsWith("/api/chat/files/upload") && "POST".equalsIgnoreCase(method)) {
            return true;
        }
        if (path.startsWith("/api/chat/sessions")) {
            return true;
        }
        if ("GET".equalsIgnoreCase(method)) {
            return path.startsWith("/api/articles")
                    || path.startsWith("/api/categories")
                    || path.startsWith("/api/search");
        }
        return false;
    }
}
