package com.u9.kb.security;

import com.u9.kb.auth.service.TokenService;
import com.u9.kb.setting.service.SecuritySettingService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class RateLimitInterceptor implements HandlerInterceptor {

    private final SecuritySettingService settingService;
    private final TokenService tokenService;

    private final Map<String, Deque<Long>> windows = new ConcurrentHashMap<>();
    private volatile long lastSweep = 0;

    public RateLimitInterceptor(SecuritySettingService settingService, TokenService tokenService) {
        this.settingService = settingService;
        this.tokenService = tokenService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String path = request.getRequestURI();
        if (!path.startsWith("/api/")) {
            return true;
        }
        String authHeader = request.getHeader("Authorization");
        if (tokenService.isValid(TokenService.fromHeader(authHeader))) {
            return true;
        }
        int limit = settingService.getInt("ratePerMinute", 120);
        if (limit <= 0) {
            return true;
        }
        String ip = resolveIp(request);
        if (!allow(ip, limit)) {
            response.setStatus(429);
            response.setContentType("application/json;charset=UTF-8");
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.getWriter().write("{\"code\":429,\"message\":\"请求过于频繁，请稍后再试\",\"data\":null}");
            return false;
        }
        return true;
    }

    private String resolveIp(HttpServletRequest request) {
        if (!settingService.getBool("trustProxy", false)) {
            return request.getRemoteAddr();
        }
        return RequestPath.clientIp(
                request.getHeader("X-Forwarded-For"),
                request.getHeader("X-Real-IP"),
                request.getRemoteAddr());
    }

    private boolean allow(String ip, int limit) {
        long now = System.currentTimeMillis();
        long cutoff = now - 60_000L;
        if (now - lastSweep > 60_000L) {
            lastSweep = now;
            windows.entrySet().removeIf(entry -> {
                Deque<Long> q = entry.getValue();
                synchronized (q) {
                    while (!q.isEmpty() && q.peekFirst() < cutoff) {
                        q.pollFirst();
                    }
                    return q.isEmpty();
                }
            });
        }
        Deque<Long> queue = windows.computeIfAbsent(ip, k -> new ArrayDeque<>());
        synchronized (queue) {
            while (!queue.isEmpty() && queue.peekFirst() < cutoff) {
                queue.pollFirst();
            }
            if (queue.size() >= limit) {
                return false;
            }
            queue.addLast(now);
        }
        return true;
    }
}
