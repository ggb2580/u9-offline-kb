package com.u9.kb.knowledge.service;

import com.u9.kb.ai.service.AiConfigService;
import com.u9.kb.ai.service.UsageService;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class LlmClient {

    private final AiConfigService configService;
    private final ObjectMapper objectMapper;
    private final UsageService usageService;

    public LlmClient(AiConfigService configService, ObjectMapper objectMapper, UsageService usageService) {
        this.configService = configService;
        this.objectMapper = objectMapper;
        this.usageService = usageService;
    }

    public String generate(String systemPrompt, String userPrompt) throws Exception {
        long startMs = System.currentTimeMillis();
        String apiKey = configService.get("aiApiKey", "");
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("未配置大模型 API Key");
        }
        String baseUrl = configService.get("aiBaseUrl", "https://open.bigmodel.cn/api/paas/v4/chat/completions");
        String model = configService.get("aiModel", "glm-4-flash");

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("temperature", 0.3);
        body.put("max_tokens", 1200);
        body.put("stream", false);
        body.put("messages", List.of(
                Map.of("role", "system", "content", systemPrompt),
                Map.of("role", "user", "content", userPrompt)
        ));
        String json = objectMapper.writeValueAsString(body);

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(guardedUrl(normalize(baseUrl))))
                .timeout(Duration.ofSeconds(90))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();

        HttpResponse<String> resp = buildClient().send(req, HttpResponse.BodyHandlers.ofString());
        long elapsedMs = System.currentTimeMillis() - startMs;
        if (resp.statusCode() / 100 != 2) {
            usageService.record("llm_" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 12),
                    null, "LLM", model, 0, 0, elapsedMs, false, "HTTP " + resp.statusCode());
            throw new IllegalStateException("大模型接口返回 " + resp.statusCode());
        }
        JsonNode root = objectMapper.readTree(resp.body());
        JsonNode choices = root.get("choices");
        if (choices == null || !choices.isArray() || choices.isEmpty()) {
            usageService.record("llm_" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 12),
                    null, "LLM", model, 0, 0, elapsedMs, false, "大模型返回格式异常");
            throw new IllegalStateException("大模型返回格式异常");
        }
        JsonNode msg = choices.get(0).get("message");
        if (msg == null || msg.get("content") == null) {
            usageService.record("llm_" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 12),
                    null, "LLM", model, 0, 0, elapsedMs, false, "大模型返回内容为空");
            throw new IllegalStateException("大模型返回内容为空");
        }
        String content = msg.get("content").asText();
        JsonNode usageNode = root.get("usage");
        int prompt = usageNode == null ? 0 : usageNode.path("prompt_tokens").asInt(0);
        int completion = usageNode == null ? 0 : usageNode.path("completion_tokens").asInt(0);
        if (prompt > 0 || completion > 0) {
            usageService.record("llm_" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 12),
                    null, "LLM", model, prompt, completion, elapsedMs, true, null);
        }
        return content;
    }

    private String normalize(String raw) {
        String s = raw == null ? "" : raw.trim();
        if (s.isEmpty()) return "https://open.bigmodel.cn/api/paas/v4/chat/completions";
        if (!s.toLowerCase().contains("/chat/completions")) {
            if (s.endsWith("/")) s = s.substring(0, s.length() - 1);
            s = s + "/chat/completions";
        }
        return s;
    }

    private String guardedUrl(String url) {
        com.u9.kb.security.OutboundUrlGuard.validate(url, configService.get("outboundHostAllowList", ""));
        return url;
    }

    private HttpClient buildClient() {
        HttpClient.Builder b = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15));
        String proxy = firstEnv("HTTPS_PROXY", "https_proxy", "HTTP_PROXY", "http_proxy");
        if (proxy != null && !proxy.isBlank()) {
            try {
                URI pu = URI.create(proxy);
                InetSocketAddress addr = new InetSocketAddress(pu.getHost(), pu.getPort());
                Proxy p = new Proxy(Proxy.Type.HTTP, addr);
                b.proxy(new java.net.ProxySelector() {
                    public List<Proxy> select(URI uri) { return List.of(p); }
                    public void connectFailed(URI uri, java.net.SocketAddress sa, java.io.IOException ioe) { }
                });
            } catch (Exception ignored) {
            }
        }
        return b.build();
    }

    private String firstEnv(String... keys) {
        for (String k : keys) {
            String v = System.getenv(k);
            if (v != null && !v.isBlank()) return v;
        }
        return null;
    }
}
