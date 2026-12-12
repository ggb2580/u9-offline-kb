package com.u9.kb.security;

import com.u9.kb.setting.service.SecuritySettingService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class IpAllowInterceptor implements HandlerInterceptor {

    private final SecuritySettingService settingService;

    public IpAllowInterceptor(SecuritySettingService settingService) {
        this.settingService = settingService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
        List<String> allow = parseAllowList();
        if (allow.isEmpty()) {
            return true;
        }
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String path = request.getRequestURI();
        if (!RequestPath.isAdminApi(path) || RequestPath.isReadOnlyApi(path, request.getMethod())) {
            return true;
        }
        String ip = normalize(resolveIp(request));
        if (allow.stream().anyMatch(item -> normalize(item).equals(ip))) {
            return true;
        }
        response.setStatus(403);
        response.setContentType("application/json;charset=UTF-8");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"code\":403,\"message\":\"IP不在允许访问名单内\",\"data\":null}");
        return false;
    }

    private String normalize(String ip) {
        if (ip == null) {
            return "";
        }
        if (ip.equals("0:0:0:0:0:0:0:1")) {
            return "::1";
        }
        if (ip.equals("::1")) {
            return "0:0:0:0:0:0:0:1";
        }
        return ip;
    }

    private List<String> parseAllowList() {
        String raw = settingService.get("ipAllow", "");
        if (raw == null || raw.isBlank()) {
            return Collections.emptyList();
        }
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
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
}
