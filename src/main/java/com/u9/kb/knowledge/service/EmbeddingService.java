package com.u9.kb.knowledge.service;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.u9.kb.ai.service.AiConfigService;
import org.springframework.stereotype.Service;

import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class EmbeddingService {

    private static final String DEFAULT_URL = "https://api.siliconflow.cn/v1/embeddings";
    private static final String DEFAULT_MODEL = "BAAI/bge-m3";

    private final AiConfigService configService;
    private final ObjectMapper objectMapper;
    private final com.u9.kb.ai.service.UsageService usageService;

    public EmbeddingService(AiConfigService configService, ObjectMapper objectMapper,
                            com.u9.kb.ai.service.UsageService usageService) {
        this.configService = configService;
        this.objectMapper = objectMapper;
        this.usageService = usageService;
    }

    public List<float[]> embed(List<String> texts) throws Exception {
        if (texts == null || texts.isEmpty()) return List.of();

        String apiKey = configService.get("embeddingApiKey", configService.get("aiApiKey", ""));
        if (apiKey == null || apiKey.isBlank()) {
            return localEmbed(texts);
        }

        String baseUrl = configService.get("embeddingBaseUrl", DEFAULT_URL);
        String model = configService.get("embeddingModel", DEFAULT_MODEL);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("input", texts);
        String json = objectMapper.writeValueAsString(body);

        HttpClient client = buildClient();
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(guardedUrl(normalize(baseUrl))))
                .timeout(Duration.ofSeconds(60))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();

        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() / 100 != 2) {
            throw new IllegalStateException("Embedding 接口返回 " + resp.statusCode() + "：" + abbreviate(resp.body()));
        }

        JsonNode root = objectMapper.readTree(resp.body());
        JsonNode data = root.get("data");
        if (data == null || !data.isArray()) {
            throw new IllegalStateException("Embedding 返回格式异常：" + abbreviate(resp.body()));
        }
        JsonNode usageNode = root.get("usage");
        int promptTokens = usageNode == null ? 0 : usageNode.path("prompt_tokens").asInt(0);
        int totalTokens = usageNode == null ? 0 : usageNode.path("total_tokens").asInt(0);
        if (totalTokens > 0) {
            usageService.record("emb_" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 12),
                    null, "EMBEDDING", model, promptTokens, Math.max(0, totalTokens - promptTokens), 0, true, null);
        }

        List<float[]> result = new ArrayList<>();
        for (int i = 0; i < data.size(); i++) {
            JsonNode emb = data.get(i).get("embedding");
            float[] vec = new float[emb.size()];
            for (int j = 0; j < emb.size(); j++) vec[j] = emb.get(j).floatValue();
            result.add(vec);
        }
        return result;
    }

    private static final int LOCAL_DIM = 256;

    public boolean isLocalMode() {
        String key = configService.get("embeddingApiKey", configService.get("aiApiKey", ""));
        return key == null || key.isBlank();
    }

    private List<float[]> localEmbed(List<String> texts) {
        List<float[]> out = new ArrayList<>();
        for (String text : texts) out.add(localVector(text == null ? "" : text));
        return out;
    }

    private float[] localVector(String text) {
        float[] v = new float[LOCAL_DIM];
        String s = text.toLowerCase().replaceAll("\\s+", "");
        for (int i = 0; i < s.length(); i++) {
            v[hash(String.valueOf(s.charAt(i))) % LOCAL_DIM] += 1.0f;
            if (i + 1 < s.length()) {
                v[hash(s.substring(i, i + 2)) % LOCAL_DIM] += 0.6f;
            }
        }
        float norm = 0;
        for (float x : v) norm += x * x;
        norm = (float) Math.sqrt(norm);
        if (norm > 0) for (int i = 0; i < v.length; i++) v[i] /= norm;
        return v;
    }

    private int hash(String s) {
        int h = 0;
        for (int i = 0; i < s.length(); i++) h = 31 * h + s.charAt(i);
        return Math.abs(h);
    }

    private HttpClient buildClient() {
        HttpClient.Builder b = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15));
        String proxy = firstEnv("HTTPS_PROXY", "https_proxy", "HTTP_PROXY", "http_proxy");
        if (proxy != null && !proxy.isBlank()) {
            try {
                URI pu = URI.create(proxy);
                b.proxy(ProxySelectorWrapper.of(new InetSocketAddress(pu.getHost(), pu.getPort())));
            } catch (Exception ignored) {
            }
        }
        return b.build();
    }

    private static class ProxySelectorWrapper {
        static java.net.ProxySelector of(InetSocketAddress addr) {
            Proxy p = new Proxy(Proxy.Type.HTTP, addr);
            return new java.net.ProxySelector() {
                public List<Proxy> select(URI uri) { return List.of(p); }
                public void connectFailed(URI uri, java.net.SocketAddress sa, java.io.IOException ioe) { }
            };
        }
    }

    private String firstEnv(String... keys) {
        for (String k : keys) {
            String v = System.getenv(k);
            if (v != null && !v.isBlank()) return v;
        }
        return null;
    }

    private String normalize(String raw) {
        String s = raw == null || raw.isBlank() ? DEFAULT_URL : raw.trim();
        if (s.endsWith("/chat/completions")) s = s.substring(0, s.length() - "/chat/completions".length());
        if (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        if (!s.endsWith("/embeddings")) s = s + "/embeddings";
        return s;
    }

    private String guardedUrl(String url) {
        com.u9.kb.security.OutboundUrlGuard.validate(url, configService.get("outboundHostAllowList", ""));
        return url;
    }

    private String abbreviate(String s) {
        if (s == null) return "";
        return s.length() > 300 ? s.substring(0, 300) : s;
    }
}
