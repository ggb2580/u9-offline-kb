package com.u9.kb.auth.interceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class LoginLockInterceptor implements HandlerInterceptor {

    private static final int MAX_FAILURES = 5;
    private static final long LOCK_MILLIS = 10L * 60 * 1000;

    private final Map<String, long[]> failures = new ConcurrentHashMap<>();

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String ip = request.getRemoteAddr();
        long[] rec = failures.get(ip);
        if (rec != null && rec[1] > System.currentTimeMillis()) {
            long minutes = (rec[1] - System.currentTimeMillis()) / 60000 + 1;
            response.setStatus(429);
            response.setContentType("application/json;charset=UTF-8");
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.getWriter().write("{\"code\":429,\"message\":\"登录失败次数过多，请 " + minutes + " 分钟后重试\",\"data\":null}");
            return false;
        }
        return true;
    }

    @Override
    public void postHandle(HttpServletRequest request, HttpServletResponse response, Object handler,
                           org.springframework.web.servlet.ModelAndView modelAndView) {
        Object loginOk = request.getAttribute("_login_ok");
        if (loginOk == null) return;
        String ip = request.getRemoteAddr();
        if (Boolean.TRUE.equals(loginOk)) {
            failures.remove(ip);
        } else {
            long[] cur = failures.computeIfAbsent(ip, k -> new long[]{0, 0});
            cur[0]++;
            if (cur[0] >= MAX_FAILURES) cur[1] = System.currentTimeMillis() + LOCK_MILLIS;
        }
    }
}
