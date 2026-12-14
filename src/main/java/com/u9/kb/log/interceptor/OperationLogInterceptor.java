package com.u9.kb.log.interceptor;

import com.u9.kb.auth.service.TokenService;
import com.u9.kb.log.entity.OperationLog;
import com.u9.kb.log.service.OperationLogService;
import com.u9.kb.log.util.IpRegionUtil;
import com.u9.kb.log.util.LocalIpUtil;
import com.u9.kb.security.RequestPath;
import com.u9.kb.setting.service.SecuritySettingService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.util.ContentCachingRequestWrapper;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

@Component
@Order(1)
public class OperationLogInterceptor implements HandlerInterceptor {

    private static final Logger LOGGER = LoggerFactory.getLogger(OperationLogInterceptor.class);
    private static final String START_ATTR = "_op_start";
    private static final Set<String> SKIP_PATHS = new HashSet<>(Arrays.asList(
            "/api/health", "/api/security/logs", "/api/agui/run"
    ));

    private final OperationLogService logService;
    private final TokenService tokenService;
    private final SecuritySettingService settingService;

    public OperationLogInterceptor(OperationLogService logService, TokenService tokenService,
                                   SecuritySettingService settingService) {
        this.logService = logService;
        this.tokenService = tokenService;
        this.settingService = settingService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        request.setAttribute(START_ATTR, System.currentTimeMillis());
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        try {
            String path = request.getRequestURI();
            if (!path.startsWith("/api/") || SKIP_PATHS.contains(path)) {
                return;
            }
            if (request.getHeader("X-Operator") != null) {
                return;
            }
            String method = request.getMethod();
            int status = response.getStatus();

            boolean isLogin = path.equals("/api/auth/login");
            boolean isLogout = path.equals("/api/auth/logout");
            boolean isWrite = !RequestPath.isReadOnlyApi(path, method);
            boolean isBlocked = status == 401 || status == 403 || status == 429;
            if (!isLogin && !isLogout && !isWrite && !isBlocked) {
                return;
            }

            Object loginOk = request.getAttribute("_login_ok");
            boolean loginSuccess = !isLogin || !Boolean.FALSE.equals(loginOk);
            int finalStatus = isLogin && !loginSuccess ? 401 : status;
            String finalAction = isLogin && !loginSuccess ? "登录失败"
                    : (isLogin ? "登录成功" : null);

            OperationLog log = new OperationLog();
            String token = TokenService.fromHeader(request.getHeader("Authorization"));
            String owner = tokenService.owner(token);
            String[] identity = resolveIdentity(isLogin, loginSuccess, request, owner);
            log.setOperator(identity[0]);
            log.setOperatorName(identity[0]);
            log.setRole(identity[1]);
            String clientIp = resolveIp(request);
            log.setIp(clientIp);
            try {
                log.setIpRegion(IpRegionUtil.resolve(clientIp));
            } catch (Throwable t) {
                log.setIpRegion("未知");
            }
            log.setMethod(method);
            log.setPath(path);
            String[] meta = resolveMeta(path, method, finalStatus, isLogin);
            log.setModule(meta[0]);
            log.setAction(finalAction != null ? finalAction : meta[1]);
            log.setTarget(meta[2]);
            log.setDetail(extractDetail(request));
            log.setStatus(finalStatus);
            log.setSuccess(loginSuccess && status >= 200 && status < 400);
            log.setErrorMsg(ex == null ? null : truncate(ex.getMessage(), 900));
            Object start = request.getAttribute(START_ATTR);
            log.setDurationMs(start instanceof Long s ? System.currentTimeMillis() - s : null);
            log.setCreatedAt(LocalDateTime.now());
            log.setCreatedBy(identity[0]);
            log.setUpdatedBy(identity[0]);
            logService.record(log);
        } catch (Throwable e) {
            LOGGER.warn("写入操作日志失败, path={}", request.getRequestURI(), e);
        }
    }

    private String[] resolveIdentity(boolean isLogin, boolean loginSuccess, HttpServletRequest request, String owner) {
        if (isLogin) {
            String account = extractLoginAccount(request);
            return new String[]{account == null ? "anonymous" : account,
                    loginSuccess ? "超级管理员" : "未认证"};
        }
        if (owner != null && !owner.isBlank()) {
            return new String[]{owner, "超级管理员"};
        }
        return new String[]{"anonymous", "未认证"};
    }

    private String extractLoginAccount(HttpServletRequest request) {
        if (!(request instanceof ContentCachingRequestWrapper wrapper)) {
            return null;
        }
        byte[] body = wrapper.getContentAsByteArray();
        if (body.length == 0) {
            return null;
        }
        String text = new String(body, StandardCharsets.UTF_8);
        int idx = text.indexOf("\"username\"");
        if (idx < 0) {
            return null;
        }
        int colon = text.indexOf(':', idx);
        int comma = text.indexOf(',', colon + 1);
        int brace = text.indexOf('}', colon + 1);
        int end = comma > 0 && (brace < 0 || comma < brace) ? comma : brace;
        if (colon < 0 || end < 0) {
            return null;
        }
        return text.substring(colon + 1, end).replace("\"", "").trim();
    }

    private String extractDetail(HttpServletRequest request) {
        String query = request.getQueryString();
        StringBuilder sb = new StringBuilder();
        if (query != null && !query.isBlank()) {
            sb.append("参数: ").append(truncate(query, 600));
        }
        if (request instanceof ContentCachingRequestWrapper wrapper) {
            byte[] body = wrapper.getContentAsByteArray();
            if (body.length > 0) {
                String text = new String(body, StandardCharsets.UTF_8);
                text = text.replaceAll("(?i)(\"[^\"]*(password|pwd|secret|token)[^\"]*\"\\s*:\\s*)\"[^\"]*\"", "$1\"***\"");
                if (sb.length() > 0) {
                    sb.append(" | ");
                }
                sb.append("请求体: ").append(truncate(text, 900));
            }
        }
        return sb.length() == 0 ? null : sb.toString();
    }

    private String[] resolveMeta(String path, String method, int status, boolean isLogin) {
        String module;
        if (path.startsWith("/api/articles")) module = "文章管理";
        else if (path.startsWith("/api/categories")) module = "栏目管理";
        else if (path.startsWith("/api/files")) module = "文件管理";
        else if (path.startsWith("/api/access")) module = "用户权限";
        else if (path.startsWith("/api/security")) module = "安全设置";
        else if (path.startsWith("/api/auth")) module = "认证";
        else if (path.startsWith("/api/search")) module = "搜索";
        else module = "其他";

        if (isLogin) {
            return new String[]{module, "登录", null};
        }
        if (status == 429) return new String[]{module, "限流拦截", null};
        if (status == 403) return new String[]{module, "IP拦截", null};
        if (status == 401) return new String[]{module, "鉴权拦截", null};

        String action;
        if ("POST".equalsIgnoreCase(method)) action = "新增";
        else if ("PUT".equalsIgnoreCase(method)) action = "修改";
        else if ("DELETE".equalsIgnoreCase(method)) action = "删除";
        else if ("PATCH".equalsIgnoreCase(method)) action = "更新";
        else action = method;

        String target = null;
        String[] parts = path.split("/");
        if (parts.length > 0) {
            String last = parts[parts.length - 1];
            if (last.matches("\\d+") || (!last.equals(method) && last.length() <= 64)) {
                target = last;
            }
        }
        return new String[]{module, action, target};
    }

    private String resolveIp(HttpServletRequest request) {
        String ip;
        if (!settingService.getBool("trustProxy", false)) {
            ip = request.getRemoteAddr();
        } else {
            ip = RequestPath.clientIp(
                    request.getHeader("X-Forwarded-For"),
                    request.getHeader("X-Real-IP"),
                    request.getRemoteAddr());
        }
        if (ip == null || isLoopback(ip)) {
            String localIp = LocalIpUtil.getLocalIp();
            if (localIp != null) {
                return localIp;
            }
        }
        return "0:0:0:0:0:0:0:1".equals(ip) ? "::1" : ip;
    }

    private boolean isLoopback(String ip) {
        return "::1".equals(ip) || "0:0:0:0:0:0:0:1".equals(ip)
                || ip.equals("127.0.0.1") || ip.startsWith("127.");
    }

    private String truncate(String text, int max) {
        if (text == null) {
            return null;
        }
        return text.length() <= max ? text : text.substring(0, max) + "...";
    }
}
