package com.u9.kb.agent.tool;

import com.u9.kb.agent.AgentTool;
import com.u9.kb.ai.service.AiConfigService;
import com.u9.kb.security.OutboundUrlGuard;
import org.springframework.stereotype.Component;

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
 * 网页全文抓取与正文提取工具。
 * 用 OutboundUrlGuard 校验出站主机（与 web_search 共用白名单/拦截内网）。
 */
@Component
public class WebFetchTool implements AgentTool {

    private static final String NAME = "web_fetch";
    private static final String DESCRIPTION = "抓取指定 URL 的网页并提取正文文本，可用于阅读搜索结果、技术文档、政策原文等。仅抓取配置白名单内的外部地址，超时 20 秒，正文最多截取 20000 字符。";

    private static final int MAX_BODY_CHARS = 20000;
    private static final int MAX_RAW_BYTES = 2 * 1024 * 1024;

    private final AiConfigService configService;

    public WebFetchTool(AiConfigService configService) {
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
        url.put("description", "要抓取的网页完整 URL，必须以 http:// 或 https:// 开头");

        Map<String, Object> maxChars = new LinkedHashMap<>();
        maxChars.put("type", "integer");
        maxChars.put("description", "返回正文最大字符数，默认 8000，最大 20000");

        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("url", url);
        properties.put("maxChars", maxChars);

        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        schema.put("required", List.of("url"));
        return schema;
    }

    @Override
    public Result execute(Map<String, Object> args) {
        String url = args == null ? null : String.valueOf(args.get("url"));
        if (url == null || url.isBlank()) {
            return Result.failure("缺少 url 参数");
        }
        url = url.trim();
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            return Result.failure("只支持 http/https 链接");
        }
        int maxChars = 8000;
        Object rawMax = args.get("maxChars");
        if (rawMax != null) {
            try {
                maxChars = Math.max(200, Math.min(MAX_BODY_CHARS, Integer.parseInt(String.valueOf(rawMax))));
            } catch (Exception ignore) {
            }
        }
        try {
            OutboundUrlGuard.validate(url, configService.get("outboundHostAllowList", ""));
            if (hostIsPrivate(URI.create(url).getHost())) {
                return Result.failure("目标地址被拦截：不允许抓取内网/本机地址");
            }
        } catch (Exception e) {
            return Result.failure("目标地址被拦截：" + e.getMessage());
        }
        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(20))
                    .header("User-Agent", "U9KB-Agent/1.0")
                    .header("Accept", "text/html,application/xhtml+xml,application/json,text/plain;q=0.9,*/*;q=0.5")
                    .GET()
                    .build();
            HttpResponse<byte[]> resp = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(15))
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .build()
                    .send(req, HttpResponse.BodyHandlers.ofByteArray());
            if (resp.statusCode() / 100 != 2) {
                return Result.failure("网页返回 HTTP " + resp.statusCode());
            }
            byte[] bodyBytes = resp.body();
            if (bodyBytes == null) {
                bodyBytes = new byte[0];
            }
            if (bodyBytes.length > MAX_RAW_BYTES) {
                byte[] truncated = new byte[MAX_RAW_BYTES];
                System.arraycopy(bodyBytes, 0, truncated, 0, MAX_RAW_BYTES);
                bodyBytes = truncated;
            }
            String contentType = resp.headers().firstValue("Content-Type").orElse("");
            String raw = new String(bodyBytes, StandardCharsets.UTF_8);
            String text = contentType.contains("json") ? raw : extractText(raw);
            if (text.length() > maxChars) {
                text = text.substring(0, maxChars) + "\n…（正文已截断）";
            }
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("url", url);
            data.put("status", resp.statusCode());
            data.put("contentType", contentType);
            data.put("length", text.length());
            data.put("content", text);
            return Result.success(toJson(data));
        } catch (Exception e) {
            return Result.failure("网页抓取失败：" + e.getClass().getSimpleName() + ": " + e.getMessage());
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

    private String extractText(String html) {
        if (html == null) {
            return "";
        }
        String s = html
                .replaceAll("(?is)<script.*?</script>", " ")
                .replaceAll("(?is)<style.*?</style>", " ")
                .replaceAll("(?is)<noscript.*?</noscript>", " ")
                .replaceAll("(?is)<!--.*?-->", " ");
        // 保留基本块边界，避免整页挤成一行
        s = s.replaceAll("(?i)</p>|</div>|</li>|</tr>|</h[1-6]>|</br>|<br\\s*/?>", "\n");
        s = s.replaceAll("(?s)<[^>]*>", " ");
        s = s.replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&#x27;", "'")
                .replace("&#x2F;", "/");
        s = s.replaceAll("[ \\t\\x0B\\f\\r]+", " ");
        s = s.replaceAll("\\n\\s*\\n+", "\n");
        s = s.replaceAll("\\n{3,}", "\n\n");
        return s.trim();
    }

    private String toJson(Map<String, Object> data) {
        try {
            return new tools.jackson.databind.ObjectMapper().writeValueAsString(data);
        } catch (Exception e) {
            return String.valueOf(data);
        }
    }
}
