package com.u9.kb.ai.service;

import com.u9.kb.setting.service.SecuritySettingService;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class AiConfigService {

    private final SecuritySettingService settingService;

    public AiConfigService(SecuritySettingService settingService) {
        this.settingService = settingService;
    }

    public Map<String, String> getForAdmin() {
        Map<String, String> result = new LinkedHashMap<>();
        result.put("enabled", settingService.get("aiEnabled", "true"));
        result.put("mode", settingService.get("aiMode", "mock"));
        result.put("provider", settingService.get("aiProvider", "zhipu"));
        result.put("baseUrl", settingService.get("aiBaseUrl", "https://open.bigmodel.cn/api/paas/v4/chat/completions"));
        result.put("apiKey", settingService.get("aiApiKey", ""));
        result.put("model", settingService.get("aiModel", "glm-4-flash"));
        result.put("systemPrompt", settingService.get("aiSystemPrompt", "你是企业知识库智能助手。"));
        result.put("temperature", settingService.get("aiTemperature", "0.7"));
        result.put("maxTokens", settingService.get("aiMaxTokens", "1024"));
        result.put("embeddingBaseUrl", settingService.get("embeddingBaseUrl", "https://api.siliconflow.cn/v1/embeddings"));
        result.put("embeddingModel", settingService.get("embeddingModel", "BAAI/bge-m3"));
        result.put("embeddingApiKey", settingService.get("embeddingApiKey", ""));
        result.put("rerankProvider", settingService.get("rerankProvider", "model"));
        result.put("rerankModel", settingService.get("rerankModel", "BAAI/bge-reranker-v2-m3"));
        result.put("rerankBaseUrl", settingService.get("rerankBaseUrl", "https://api.siliconflow.cn/v1/rerank"));
        result.put("rerankApiKey", settingService.get("rerankApiKey", ""));
        return result;
    }

    public Map<String, String> publicInfo() {
        Map<String, String> result = new LinkedHashMap<>();
        result.put("enabled", settingService.get("aiEnabled", "true"));
        result.put("mode", settingService.get("aiMode", "mock"));
        result.put("provider", settingService.get("aiProvider", "zhipu"));
        result.put("model", settingService.get("aiModel", "glm-4-flash"));
        result.put("apiKeySet", settingService.get("aiApiKey", "").isEmpty() ? "false" : "true");
        String embedKey = settingService.get("embeddingApiKey", settingService.get("aiApiKey", ""));
        result.put("embeddingLocal", String.valueOf(embedKey == null || embedKey.isBlank()));
        return result;
    }

    public void update(Map<String, String> values) {
        if (values == null || values.isEmpty()) {
            return;
        }
        Map<String, String> mapped = new LinkedHashMap<>();
        putIfPresent(mapped, values, "enabled", "aiEnabled");
        putIfPresent(mapped, values, "mode", "aiMode");
        putIfPresent(mapped, values, "provider", "aiProvider");
        putIfPresent(mapped, values, "baseUrl", "aiBaseUrl");
        putIfPresent(mapped, values, "apiKey", "aiApiKey");
        putIfPresent(mapped, values, "model", "aiModel");
        putIfPresent(mapped, values, "systemPrompt", "aiSystemPrompt");
        putIfPresent(mapped, values, "temperature", "aiTemperature");
        putIfPresent(mapped, values, "maxTokens", "aiMaxTokens");
        putIfPresent(mapped, values, "embeddingBaseUrl", "embeddingBaseUrl");
        putIfPresent(mapped, values, "embeddingModel", "embeddingModel");
        putIfPresent(mapped, values, "embeddingApiKey", "embeddingApiKey");
        putIfPresent(mapped, values, "rerankProvider", "rerankProvider");
        putIfPresent(mapped, values, "rerankModel", "rerankModel");
        putIfPresent(mapped, values, "rerankBaseUrl", "rerankBaseUrl");
        putIfPresent(mapped, values, "rerankApiKey", "rerankApiKey");
        settingService.update(mapped);
    }

    public boolean enabled() {
        return settingService.getBool("aiEnabled", true);
    }

    public boolean online() {
        return "online".equalsIgnoreCase(settingService.get("aiMode", "mock"));
    }

    public String get(String key, String defaultValue) {
        return settingService.get(key, defaultValue);
    }

    public double getDouble(String key, double defaultValue) {
        String value = settingService.get(key, "");
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            return Double.parseDouble(value.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public int getInt(String key, int defaultValue) {
        String value = settingService.get(key, "");
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private void putIfPresent(Map<String, String> target, Map<String, String> source, String from, String to) {
        if (source.containsKey(from)) {
            String v = source.get(from);
            target.put(to, v == null ? "" : v);
        }
    }
}
