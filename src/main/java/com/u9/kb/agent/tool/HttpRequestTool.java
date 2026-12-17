package com.u9.kb.agent.tool;

import com.u9.kb.agent.AgentTool;
import com.u9.kb.ai.service.AiConfigService;
import com.u9.kb.security.OutboundUrlGuard;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 通用 HTTP 请求工具：对白名单域名发起 GET/POST 请求，返回状态码与响应体。
 * 与 web_fetch 的差别：可指定方法、请求头、请求体，适合调用外部 API。
 */
@Component
public class HttpRequestTool implements AgentTool {

    private static final String NAME = "http_request";
    private static final String DESCRIPTION = "调用外部 HTTP API。支持 GET/POST/PUT/DELETE，可指定请求头与 JSON 请求体，返回状态码与响应内容（截断 8000 字符）。目标域名必须在 outboundHostAllowList 白名单内。";

    private final AiConfigService configService;

    public HttpRequestTool(AiConfigService configService) {
        this.configService = configService;
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public String description() {
        return DESCRIPTION;
    }

    @Override
    public Map<String, Object> parameters() {
        Map<String, Object> url = new LinkedHashMap<>();
        url.put("type", "string");
        url.put("description", "完整 URL，http/https");

        Map<String, Object> method = new LinkedHashMap<>();
        method.put("type", "string");
        method.put("description", "HTTP 方法：GET / POST / PUT / DELETE，默认 GET");

        Map<String, Object> headers = new LinkedHashMap<>();
        headers.put("type", "object");
        headers.put("description", "可选请求头，如 {\"Authorization\":\"Bearer xxx\",\"Content-Type\":\"application/json\"}");

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", "string");
        body.put("description", "可选请求体（JSON 字符串）");

        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("url", url);
        properties.put("method", method);
        properties.put("headers", headers);
        properties.put("body", body);

        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        schema.put("required", List.of("url"));
        return schema;
    }

    @Override
    public Result execute(Map<String, Object> args) {
        String url = args == null ? null : String.valueOf(args.get("url"));
        if (url == null || url.isBlank()) return Result.failure("缺少 url 参数");
        url = url.trim();
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            return Result.failure("只支持 http/https 链接");
        }
        String method = args.get("method") == null ? "GET" : String.valueOf(args.get("method")).toUpperCase();
        if (!List.of("GET", "POST", "PUT", "DELETE", "PATCH").contains(method)) {
            return Result.failure("不支持的 HTTP 方法：" + method);
        }
        try {
            OutboundUrlGuard.validate(url, configService.get("outboundHostAllowList", ""));
            if (hostIsPrivate(URI.create(url).getHost())) {
                return Result.failure("目标地址被拦截：不允许访问内网/本机地址");
            }
        } catch (Exception e) {
            return Result.failure("目标地址被拦截：" + e.getMessage());
        }
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(20));
            Object h = args.get("headers");
            if (h instanceof Map<?, ?> hm) {
                for (Map.Entry<?, ?> e : hm.entrySet()) {
                    builder.header(String.valueOf(e.getKey()), String.valueOf(e.getValue()));
                }
            }
            String body = args.get("body") == null ? null : String.valueOf(args.get("body"));
            HttpRequest.BodyPublisher pub = body == null
                    ? HttpRequest.BodyPublishers.noBody()
                    : HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8);
            builder.method(method, pub);
            HttpResponse<String> resp = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(15))
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .build()
                    .send(builder.build(), HttpResponse.BodyHandlers.ofString());
            String content = resp.body() == null ? "" : resp.body();
            if (content.length() > 8000) content = content.substring(0, 8000) + "…（已截断）";
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("status", resp.statusCode());
            data.put("url", url);
            data.put("body", content);
            return Result.success(toJson(data));
        } catch (Exception e) {
            return Result.failure("HTTP 请求失败：" + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    private boolean hostIsPrivate(String host) {
        if (host == null || host.isBlank()) return true;
        String h = host.toLowerCase();
        if (h.equals("localhost") || h.endsWith(".localhost") || h.equals("127.0.0.1") || h.equals("::1")) return true;
        try {
            java.net.InetAddress addr = java.net.InetAddress.getByName(host);
            if (addr.isLoopbackAddress() || addr.isSiteLocalAddress() || addr.isAnyLocalAddress()) return true;
            byte[] b = addr.getAddress();
            if (b.length == 4) {
                int a = b[0] & 0xff;
                if (a == 10 || a == 127 || a == 0) return true;
                if (a == 172 && (b[1] & 0xff) >= 16 && (b[1] & 0xff) <= 31) return true;
                if (a == 192 && (b[1] & 0xff) == 168) return true;
                if (a == 169 && (b[1] & 0xff) == 254) return true;
            }
            return false;
        } catch (Exception e) {
            return true;
        }
    }

    private String toJson(Object o) {
        try {
            return new ObjectMapper().writeValueAsString(o);
        } catch (Exception e) {
            return String.valueOf(o);
        }
    }
}
