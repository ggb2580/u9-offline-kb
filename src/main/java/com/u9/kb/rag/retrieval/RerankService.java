package com.u9.kb.rag.retrieval;

import com.u9.kb.ai.service.AiConfigService;
import com.u9.kb.knowledge.service.LlmClient;
import com.u9.kb.rag.RagConstants;
import com.u9.kb.rag.RagSettings;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class RerankService {

    private final LlmClient llmClient;
    private final AiConfigService configService;
    private final ObjectMapper objectMapper;
    private final com.u9.kb.ai.service.UsageService usageService;

    public RerankService(LlmClient llmClient, AiConfigService configService, ObjectMapper objectMapper,
                         com.u9.kb.ai.service.UsageService usageService) {
        this.llmClient = llmClient;
        this.configService = configService;
        this.objectMapper = objectMapper;
        this.usageService = usageService;
    }

    public record RerankResult(List<ScoredChunk> results, String outcome, double effectiveThreshold) {
    }

    public RerankResult rerank(String query, List<ScoredChunk> candidates, RetrievalConfig cfg) {
        List<ScoredChunk> pool = new ArrayList<>(candidates);
        if (pool.size() > RagConstants.RERANK_MAX_CANDIDATES) {
            pool.sort(Comparator.comparingDouble(ScoredChunk::getScore).reversed());
            pool = new ArrayList<>(pool.subList(0, RagConstants.RERANK_MAX_CANDIDATES));
        }
        int topK = cfg.effectiveRerankTopK();
        double threshold = cfg.effectiveRerankThreshold();

        String provider = configService.get("rerankProvider", "model");
        Map<Integer, Double> modelScores = null;
        if (!"off".equalsIgnoreCase(provider)) {
            if ("llm".equalsIgnoreCase(provider)) {
                modelScores = scoreWithLLM(query, pool);
            } else {
                modelScores = scoreWithRerankModel(query, pool);
                if (modelScores == null || modelScores.isEmpty()) {
                    modelScores = scoreWithLLM(query, pool);
                }
            }
        }
        if (modelScores == null || modelScores.isEmpty()) {
            List<ScoredChunk> fallback = new ArrayList<>(pool);
            fallback.sort(Comparator.comparingDouble(ScoredChunk::getScore).reversed());
            if (fallback.size() > topK) {
                fallback = new ArrayList<>(fallback.subList(0, topK));
            }
            return new RerankResult(fallback, "model_unavailable", threshold);
        }

        for (int i = 0; i < pool.size(); i++) {
            ScoredChunk c = pool.get(i);
            double ms = modelScores.getOrDefault(i, c.getScore());
            c.setModelScore(ms);
            c.setBaseScore(c.getScore());
            c.setScore(compositeScore(c, ms, c.getBaseScore()));
        }

        List<ScoredChunk> passing = filterByThreshold(pool, threshold);
        double effective = threshold;
        String outcome = "ok";
        if (passing.isEmpty()) {
            if (threshold > RagConstants.RERANK_DEGRADE_FLOOR) {
                effective = Math.max(threshold * RagConstants.RERANK_DEGRADE_FACTOR, RagConstants.RERANK_DEGRADE_FLOOR);
                passing = filterByThreshold(pool, effective);
                if (!passing.isEmpty()) {
                    outcome = "threshold_degraded";
                }
            }
            if (passing.isEmpty()) {
                ScoredChunk top = pool.stream().max(Comparator.comparingDouble(ScoredChunk::getModelScore)).orElse(null);
                if (top != null && top.getModelScore() >= RagConstants.RERANK_FALLBACK_MIN_SCORE) {
                    passing = new ArrayList<>(List.of(top));
                    outcome = "fallback_top1";
                } else {
                    return new RerankResult(new ArrayList<>(), "all_below_threshold", effective);
                }
            }
        }
        passing.sort(Comparator.comparingDouble(ScoredChunk::getScore).reversed());
        List<ScoredChunk> finalList = MmrSelector.selectMMR(passing, Math.min(topK, passing.size()));
        return new RerankResult(finalList, outcome, effective);
    }

    private List<ScoredChunk> filterByThreshold(List<ScoredChunk> pool, double threshold) {
        List<ScoredChunk> out = new ArrayList<>();
        for (ScoredChunk c : pool) {
            if (c.getModelScore() >= threshold) {
                out.add(c);
            }
        }
        return out;
    }

    private double compositeScore(ScoredChunk c, double modelScore, double baseScore) {
        double sourceWeight = 1.0;
        if ("web_search".equalsIgnoreCase(c.getSourceType())) {
            sourceWeight = RagConstants.WEB_SOURCE_WEIGHT;
        }
        double composite = RagSettings.compositeModelWeight() * modelScore
                + RagSettings.compositeBaseWeight() * baseScore
                + RagSettings.compositeSourceWeight() * sourceWeight;
        return Math.max(0, Math.min(1, composite));
    }

    private Map<Integer, Double> scoreWithRerankModel(String query, List<ScoredChunk> pool) {
        String apiKey = configService.get("rerankApiKey", configService.get("embeddingApiKey", ""));
        if (apiKey == null || apiKey.isBlank() || pool.isEmpty()) {
            return null;
        }
        String baseUrl = configService.get("rerankBaseUrl", "https://api.siliconflow.cn/v1/rerank");
        String model = configService.get("rerankModel", "BAAI/bge-reranker-v2-m3");
        List<String> docs = new ArrayList<>();
        for (ScoredChunk c : pool) {
            String passage = c.passage();
            docs.add(passage.length() > 1200 ? passage.substring(0, 1200) : passage);
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("query", query);
        body.put("documents", docs);
        body.put("top_n", docs.size());
        try {
            String json = objectMapper.writeValueAsString(body);
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(guardedRerankUrl(normalizeRerankUrl(baseUrl))))
                    .timeout(Duration.ofSeconds(60))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();
            HttpResponse<String> resp = buildClient().send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() / 100 != 2) {
                return null;
            }
            JsonNode root = objectMapper.readTree(resp.body());
            JsonNode usageNode = root.get("usage");
            int promptTokens = usageNode == null ? 0 : usageNode.path("prompt_tokens").asInt(0);
            int totalTokens = usageNode == null ? 0 : usageNode.path("total_tokens").asInt(0);
            if (totalTokens > 0) {
                usageService.record("rr_" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 12),
                        null, "RERANK", model, promptTokens, Math.max(0, totalTokens - promptTokens), 0, true, null);
            }
            JsonNode results = root.get("results");
            if (results == null || !results.isArray()) {
                return null;
            }
            Map<Integer, Double> map = new HashMap<>();
            for (JsonNode item : results) {
                JsonNode idx = item.get("index");
                JsonNode score = item.get("relevance_score");
                if (idx == null || score == null) {
                    continue;
                }
                int i = idx.asInt();
                if (i >= 0 && i < pool.size()) {
                    map.put(i, Math.max(0, Math.min(1, score.asDouble())));
                }
            }
            return map.isEmpty() ? null : map;
        } catch (Exception e) {
            return null;
        }
    }

    private String normalizeRerankUrl(String raw) {
        String s = raw == null || raw.isBlank() ? "https://api.siliconflow.cn/v1/rerank" : raw.trim();
        if (s.endsWith("/")) {
            s = s.substring(0, s.length() - 1);
        }
        if (!s.endsWith("/rerank")) {
            s = s + "/rerank";
        }
        return s;
    }

    private String guardedRerankUrl(String url) {
        com.u9.kb.security.OutboundUrlGuard.validate(url, configService.get("outboundHostAllowList", ""));
        return url;
    }

    private HttpClient buildClient() {
        HttpClient.Builder b = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15));
        String proxy = firstEnv("HTTPS_PROXY", "https_proxy", "HTTP_PROXY", "http_proxy");
        if (proxy != null && !proxy.isBlank()) {
            try {
                URI pu = URI.create(proxy);
                Proxy p = new Proxy(Proxy.Type.HTTP, new InetSocketAddress(pu.getHost(), pu.getPort()));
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
            if (v != null && !v.isBlank()) {
                return v;
            }
        }
        return null;
    }

    private Map<Integer, Double> scoreWithLLM(String query, List<ScoredChunk> pool) {
        String apiKey = configService.get("aiApiKey", "");
        if (apiKey == null || apiKey.isBlank() || pool.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("你是检索重排模型。给定查询和若干候选片段，对每个片段与查询的相关性打分。\n");
        sb.append("只输出一个合法 JSON 对象，格式 {\"scores\":[{\"index\":0,\"score\":0.8},{\"index\":1,\"score\":0.2}]}，");
        sb.append("index 是候选方括号里的编号，score 是 0 到 1 之间的相关性小数，不要输出任何其他文字。\n\n");
        sb.append("查询：").append(query).append("\n\n候选片段：\n");
        int limit = Math.min(pool.size(), 30);
        for (int i = 0; i < limit; i++) {
            String passage = pool.get(i).passage();
            if (passage.length() > 600) {
                passage = passage.substring(0, 600);
            }
            sb.append("[").append(i).append("] ").append(passage.replace("\n", " ")).append("\n");
        }
        try {
            String out = llmClient.generate("你是一个精确的相关性打分器，只输出JSON。", sb.toString());
            JsonNode root = objectMapper.readTree(extractJson(out));
            JsonNode scores = root.get("scores");
            if (scores == null || !scores.isArray()) {
                return null;
            }
            Map<Integer, Double> map = new HashMap<>();
            for (JsonNode item : scores) {
                if (item.isObject()) {
                    JsonNode idxNode = item.get("index");
                    JsonNode scoreNode = item.get("score");
                    if (idxNode == null || scoreNode == null || !idxNode.canConvertToInt()) continue;
                    int idx = idxNode.asInt();
                    if (idx < 0 || idx >= Math.min(pool.size(), 30)) continue;
                    map.put(idx, Math.max(0, Math.min(1, scoreNode.asDouble())));
                }
            }
            if (map.isEmpty()) {
                for (int i = 0; i < scores.size() && i < Math.min(pool.size(), 30); i++) {
                    JsonNode v = scores.get(i);
                    if (v.isNumber()) map.put(i, Math.max(0, Math.min(1, v.asDouble())));
                }
            }
            return map.isEmpty() ? null : map;
        } catch (Exception e) {
            return null;
        }
    }

    private String extractJson(String s) {
        if (s == null) {
            return "{}";
        }
        int start = s.indexOf('{');
        int end = s.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return s.substring(start, end + 1);
        }
        return s.strip();
    }
}
