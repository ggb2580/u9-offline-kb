package com.u9.kb.rag;

import com.u9.kb.setting.service.SecuritySettingService;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class RagSettings {

    private static RagSettings instance;

    private static final String[] SNAPSHOT_KEYS = {
            "chunk-size", "chunk-overlap", "strategy", "parent-chunk-size", "child-chunk-size",
            "retrieval-top-k", "vector-threshold", "keyword-threshold", "rerank-top-k",
            "rerank-threshold", "rrf-k", "rrf-vector-weight", "rrf-keyword-weight", "mmr-lambda",
            "composite-model-weight", "composite-base-weight", "composite-source-weight"
    };

    private final SecuritySettingService settingService;
    private volatile Map<String, String> snapshot = new ConcurrentHashMap<>();

    @Value("${rag.chunk-size:512}")
    private int chunkSizeDefault;
    @Value("${rag.chunk-overlap:80}")
    private int chunkOverlapDefault;
    @Value("${rag.strategy:auto}")
    private String strategyDefault;
    @Value("${rag.parent-chunk-size:4096}")
    private int parentChunkSizeDefault;
    @Value("${rag.child-chunk-size:384}")
    private int childChunkSizeDefault;
    @Value("${rag.retrieval-top-k:50}")
    private int retrievalTopKDefault;
    @Value("${rag.vector-threshold:0.15}")
    private double vectorThresholdDefault;
    @Value("${rag.keyword-threshold:0.3}")
    private double keywordThresholdDefault;
    @Value("${rag.rerank-top-k:10}")
    private int rerankTopKDefault;
    @Value("${rag.rerank-threshold:0.2}")
    private double rerankThresholdDefault;
    @Value("${rag.rrf-k:60}")
    private int rrfKDefault;
    @Value("${rag.rrf-vector-weight:0.7}")
    private double rrfVectorWeightDefault;
    @Value("${rag.rrf-keyword-weight:0.3}")
    private double rrfKeywordWeightDefault;
    @Value("${rag.mmr-lambda:0.7}")
    private double mmrLambdaDefault;
    @Value("${rag.composite-model-weight:0.6}")
    private double compositeModelWeightDefault;
    @Value("${rag.composite-base-weight:0.3}")
    private double compositeBaseWeightDefault;
    @Value("${rag.composite-source-weight:0.1}")
    private double compositeSourceWeightDefault;

    public RagSettings(SecuritySettingService settingService) {
        this.settingService = settingService;
    }

    @PostConstruct
    public void init() {
        instance = this;
        refresh();
    }

    private void refresh() {
        Map<String, String> fresh = new ConcurrentHashMap<>();
        for (String key : SNAPSHOT_KEYS) {
            String value = settingService.get("rag." + key, "");
            fresh.put(key, value == null ? "" : value.trim());
        }
        snapshot = fresh;
    }

    private String raw(String key) {
        String value = snapshot.get(key);
        return value == null ? "" : value;
    }

    private static RagSettings self() {
        return instance;
    }

    public static int getInt(String key, int fallback) {
        if (instance == null) return fallback;
        String v = instance.raw(key);
        if (v.isEmpty()) return fallback;
        try {
            return Integer.parseInt(v);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public static double getDouble(String key, double fallback) {
        if (instance == null) return fallback;
        String v = instance.raw(key);
        if (v.isEmpty()) return fallback;
        try {
            return Double.parseDouble(v);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public static String getStr(String key, String fallback) {
        if (instance == null) return fallback;
        String v = instance.raw(key);
        return v.isEmpty() ? fallback : v;
    }

    public static int chunkSize() {
        return getInt("chunk-size", instance == null ? 512 : instance.chunkSizeDefault);
    }

    public static int chunkOverlap() {
        return getInt("chunk-overlap", instance == null ? 80 : instance.chunkOverlapDefault);
    }

    public static String strategy() {
        return getStr("strategy", instance == null ? "auto" : instance.strategyDefault);
    }

    public static int parentChunkSize() {
        return getInt("parent-chunk-size", instance == null ? 4096 : instance.parentChunkSizeDefault);
    }

    public static int childChunkSize() {
        return getInt("child-chunk-size", instance == null ? 384 : instance.childChunkSizeDefault);
    }

    public static int retrievalTopK() {
        return getInt("retrieval-top-k", instance == null ? 50 : instance.retrievalTopKDefault);
    }

    public static double vectorThreshold() {
        return getDouble("vector-threshold", instance == null ? 0.15 : instance.vectorThresholdDefault);
    }

    public static double keywordThreshold() {
        return getDouble("keyword-threshold", instance == null ? 0.3 : instance.keywordThresholdDefault);
    }

    public static int rerankTopK() {
        return getInt("rerank-top-k", instance == null ? 10 : instance.rerankTopKDefault);
    }

    public static double rerankThreshold() {
        return getDouble("rerank-threshold", instance == null ? 0.2 : instance.rerankThresholdDefault);
    }

    public static int rrfK() {
        return getInt("rrf-k", instance == null ? 60 : instance.rrfKDefault);
    }

    public static double rrfVectorWeight() {
        return getDouble("rrf-vector-weight", instance == null ? 0.7 : instance.rrfVectorWeightDefault);
    }

    public static double rrfKeywordWeight() {
        return getDouble("rrf-keyword-weight", instance == null ? 0.3 : instance.rrfKeywordWeightDefault);
    }

    public static double mmrLambda() {
        return getDouble("mmr-lambda", instance == null ? 0.7 : instance.mmrLambdaDefault);
    }

    public static double compositeModelWeight() {
        return getDouble("composite-model-weight", instance == null ? 0.6 : instance.compositeModelWeightDefault);
    }

    public static double compositeBaseWeight() {
        return getDouble("composite-base-weight", instance == null ? 0.3 : instance.compositeBaseWeightDefault);
    }

    public static double compositeSourceWeight() {
        return getDouble("composite-source-weight", instance == null ? 0.1 : instance.compositeSourceWeightDefault);
    }

    public static int embeddingDim() {
        return getInt("embeddingDim", 1024);
    }

    public Map<String, String> getForAdmin() {
        Map<String, String> result = new LinkedHashMap<>();
        result.put("chunkSize", String.valueOf(chunkSize()));
        result.put("chunkOverlap", String.valueOf(chunkOverlap()));
        result.put("strategy", strategy());
        result.put("parentChunkSize", String.valueOf(parentChunkSize()));
        result.put("childChunkSize", String.valueOf(childChunkSize()));
        result.put("retrievalTopK", String.valueOf(retrievalTopK()));
        result.put("vectorThreshold", String.valueOf(vectorThreshold()));
        result.put("keywordThreshold", String.valueOf(keywordThreshold()));
        result.put("rerankTopK", String.valueOf(rerankTopK()));
        result.put("rerankThreshold", String.valueOf(rerankThreshold()));
        result.put("rrfK", String.valueOf(rrfK()));
        result.put("rrfVectorWeight", String.valueOf(rrfVectorWeight()));
        result.put("rrfKeywordWeight", String.valueOf(rrfKeywordWeight()));
        result.put("mmrLambda", String.valueOf(mmrLambda()));
        result.put("compositeModelWeight", String.valueOf(compositeModelWeight()));
        result.put("compositeBaseWeight", String.valueOf(compositeBaseWeight()));
        result.put("compositeSourceWeight", String.valueOf(compositeSourceWeight()));
        result.put("rerankEnabled", String.valueOf(isRerankEnabled()));
        return result;
    }

    private boolean isRerankEnabled() {
        String value = settingService.get("ragRerankEnabled", "1");
        if (value == null || value.isBlank()) return true;
        return "1".equals(value.trim()) || Boolean.parseBoolean(value.trim());
    }

    public void update(Map<String, String> values) {
        if (values == null || values.isEmpty()) return;
        Map<String, String> mapped = new LinkedHashMap<>();
        put(mapped, values, "chunkSize", "rag.chunk-size");
        put(mapped, values, "chunkOverlap", "rag.chunk-overlap");
        put(mapped, values, "strategy", "rag.strategy");
        put(mapped, values, "parentChunkSize", "rag.parent-chunk-size");
        put(mapped, values, "childChunkSize", "rag.child-chunk-size");
        put(mapped, values, "retrievalTopK", "rag.retrieval-top-k");
        put(mapped, values, "vectorThreshold", "rag.vector-threshold");
        put(mapped, values, "keywordThreshold", "rag.keyword-threshold");
        put(mapped, values, "rerankTopK", "rag.rerank-top-k");
        put(mapped, values, "rerankThreshold", "rag.rerank-threshold");
        put(mapped, values, "rrfK", "rag.rrf-k");
        put(mapped, values, "rrfVectorWeight", "rag.rrf-vector-weight");
        put(mapped, values, "rrfKeywordWeight", "rag.rrf-keyword-weight");
        put(mapped, values, "mmrLambda", "rag.mmr-lambda");
        put(mapped, values, "compositeModelWeight", "rag.composite-model-weight");
        put(mapped, values, "compositeBaseWeight", "rag.composite-base-weight");
        put(mapped, values, "compositeSourceWeight", "rag.composite-source-weight");
        if (values.containsKey("rerankEnabled")) {
            mapped.put("ragRerankEnabled", "true".equalsIgnoreCase(values.get("rerankEnabled")) ? "1" : "0");
        }
        settingService.upsert(mapped);
        refresh();
    }

    private void put(Map<String, String> target, Map<String, String> source, String from, String to) {
        if (source.containsKey(from)) {
            String v = source.get(from);
            target.put(to, v == null ? "" : v.trim());
        }
    }
}
