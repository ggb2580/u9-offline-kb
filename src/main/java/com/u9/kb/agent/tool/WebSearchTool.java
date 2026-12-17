package com.u9.kb.agent.tool;

import com.u9.kb.ai.service.AiConfigService;
import com.u9.kb.agent.AgentTool;
import com.u9.kb.security.OutboundUrlGuard;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

@Component
public class WebSearchTool implements AgentTool {

    private static final String NAME = "web_search";
    private static final String DESCRIPTION = "联网搜索引擎，可用于查询知识库外的实时信息（如新闻、行情、政策、技术文档等）。仅在确定需要外部信息时调用。";

    private final AiConfigService configService;

    public WebSearchTool(AiConfigService configService) {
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
        Map<String, Object> query = new LinkedHashMap<>();
        query.put("type", "string");
        query.put("description", "搜索关键词，建议简洁、包含核心实体与场景");

        Map<String, Object> count = new LinkedHashMap<>();
        count.put("type", "integer");
        count.put("description", "返回结果数量，默认 5，最大 10");

        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("query", query);
        properties.put("count", count);

        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        schema.put("required", List.of("query"));
        return schema;
    }

    @Override
    public Result execute(Map<String, Object> args) {
        String query = args == null ? null : String.valueOf(args.get("query"));
        if (query == null || query.isBlank()) {
            return Result.failure("缺少 query 参数");
        }
        int count = 5;
        Object rawCount = args.get("count");
        if (rawCount != null) {
            try {
                count = Math.max(1, Math.min(10, Integer.parseInt(String.valueOf(rawCount))));
            } catch (Exception ignore) {
            }
        }
        String baseUrl = configService.get("webSearchBaseUrl", "").trim();
        String apiKey = configService.get("webSearchApiKey", "").trim();
        if (baseUrl == null || baseUrl.isBlank()) {
            return Result.failure("未配置联网搜索接口地址，请管理员到 AI 配置中填写");
        }
        OutboundUrlGuard.validate(baseUrl, configService.get("outboundHostAllowList", ""));
        String url = buildUrl(baseUrl, query, count, apiKey);
        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(15))
                    .header("Accept", "application/json")
                    .GET()
                    .build();
            HttpResponse<String> resp = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build()
                    .send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() / 100 != 2) {
                return Result.failure("联网搜索接口返回 " + resp.statusCode());
            }
            String body = resp.body() == null ? "" : resp.body();
            return Result.success(parseResults(body, count));
        } catch (Exception e) {
            return Result.failure("联网搜索失败：" + e.getClass().getSimpleName());
        }
    }

    private String buildUrl(String baseUrl, String query, int count, String apiKey) {
        String encoded = URLEncoder.encode(query, StandardCharsets.UTF_8);
        StringBuilder sb = new StringBuilder(baseUrl);
        if (!baseUrl.contains("?")) {
            sb.append("?");
        } else if (!baseUrl.endsWith("&") && !baseUrl.endsWith("?")) {
            sb.append("&");
        }
        sb.append("q=").append(encoded).append("&count=").append(count);
        if (apiKey != null && !apiKey.isBlank()) {
            sb.append("&apiKey=").append(URLEncoder.encode(apiKey, StandardCharsets.UTF_8));
        }
        return sb.toString();
    }

    private String parseResults(String body, int count) {
        try {
            ObjectMapper mapper = new ObjectMapper();
            JsonNode root = mapper.readTree(body);
            JsonNode arr = root.path("results");
            if (arr == null || !arr.isArray()) {
                arr = root.path("webPages").path("value");
            }
            if (arr == null || !arr.isArray() || arr.isEmpty()) {
                return stripHtml(body);
            }
            StringBuilder sb = new StringBuilder();
            int n = 0;
            for (JsonNode item : arr) {
                if (n >= count) {
                    break;
                }
                String title = item.path("title").asText("");
                String url = item.path("url").asText("");
                String snippet = item.path("snippet").asText("");
                if (title.isEmpty() && snippet.isEmpty() && url.isEmpty()) {
                    continue;
                }
                n++;
                sb.append("【结果").append(n).append("】");
                if (!title.isEmpty()) {
                    sb.append(title);
                }
                if (!snippet.isEmpty()) {
                    sb.append("\n").append(abbreviate(snippet, 400));
                }
                if (!url.isEmpty()) {
                    sb.append("\n来源：").append(url);
                }
                sb.append("\n\n");
            }
            if (n == 0) {
                return stripHtml(body);
            }
            return sb.toString();
        } catch (Exception ignore) {
            return stripHtml(body);
        }
    }

    private String stripHtml(String html) {
        if (html == null) {
            return "";
        }
        String s = html.replaceAll("(?is)<script.*?</script>", " ")
                .replaceAll("(?is)<style.*?</style>", " ")
                .replaceAll("(?s)<[^>]*>", " ")
                .replaceAll("&nbsp;", " ")
                .replaceAll("&amp;", "&")
                .replaceAll("&lt;", "<")
                .replaceAll("&gt;", ">")
                .replaceAll("&quot;", "\"")
                .replaceAll("&#39;", "'")
                .replaceAll("\\s+", " ")
                .trim();
        return abbreviate(s, 1500);
    }

    private String abbreviate(String text, int max) {
        if (text == null) {
            return "";
        }
        return text.length() <= max ? text : text.substring(0, max) + "…";
    }
}
