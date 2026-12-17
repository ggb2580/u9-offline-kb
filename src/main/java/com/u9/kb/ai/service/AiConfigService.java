package com.u9.kb.ai.service;

import com.u9.kb.setting.service.SecuritySettingService;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class AiConfigService {

    private static final String MASK = "********";

    private final SecuritySettingService settingService;
    private final tools.jackson.databind.ObjectMapper objectMapper;

    public AiConfigService(SecuritySettingService settingService, tools.jackson.databind.ObjectMapper objectMapper) {
        this.settingService = settingService;
        this.objectMapper = objectMapper;
    }

    public Map<String, String> getForAdmin() {
        Map<String, String> result = new LinkedHashMap<>();
        result.put("enabled", settingService.get("aiEnabled", "true"));
        result.put("mode", settingService.get("aiMode", "mock"));
        result.put("provider", settingService.get("aiProvider", "zhipu"));
        result.put("baseUrl", settingService.get("aiBaseUrl", "https://open.bigmodel.cn/api/paas/v4/chat/completions"));
        result.put("apiKey", maskKey(settingService.get("aiApiKey", "")));
        result.put("model", settingService.get("aiModel", "glm-4-flash"));
        result.put("systemPrompt", settingService.get("aiSystemPrompt", "你是企业知识库智能助手。"));
        result.put("temperature", settingService.get("aiTemperature", "0.7"));
        result.put("maxTokens", settingService.get("aiMaxTokens", "1024"));
        result.put("embeddingBaseUrl", settingService.get("embeddingBaseUrl", "https://api.siliconflow.cn/v1/embeddings"));
        result.put("embeddingModel", settingService.get("embeddingModel", "BAAI/bge-m3"));
        result.put("embeddingApiKey", maskKey(settingService.get("embeddingApiKey", "")));
        result.put("rerankProvider", settingService.get("rerankProvider", "model"));
        result.put("rerankModel", settingService.get("rerankModel", "BAAI/bge-reranker-v2-m3"));
        result.put("rerankBaseUrl", settingService.get("rerankBaseUrl", "https://api.siliconflow.cn/v1/rerank"));
        result.put("rerankApiKey", maskKey(settingService.get("rerankApiKey", "")));
        result.put("aguiTimeoutSeconds", settingService.get("aguiTimeoutSeconds", "300"));
        result.put("aiRetry", settingService.get("aiRetry", "1"));
        result.put("dailyTokenLimit", settingService.get("dailyTokenLimit", "0"));
        result.put("monthlyBudget", settingService.get("monthlyBudget", "0"));
        result.put("budgetAlertPercent", settingService.get("budgetAlertPercent", "80"));
        result.put("sessionKeepCount", settingService.get("sessionKeepCount", "0"));
        result.put("fallbackModels", settingService.get("fallbackModels", ""));
        result.put("auditEnabled", settingService.get("auditEnabled", "0"));
        result.put("maskEnabled", settingService.get("maskEnabled", "0"));
        result.put("aiAgentEnabled", settingService.get("aiAgentEnabled", "0"));
        result.put("aiAgentMaxRounds", settingService.get("aiAgentMaxRounds", "3"));
        result.put("outboundHostAllowList", settingService.get("outboundHostAllowList", ""));
        result.put("webSearchBaseUrl", settingService.get("webSearchBaseUrl", ""));
        result.put("webSearchApiKey", maskKey(settingService.get("webSearchApiKey", "")));
        result.put("mcpServers", settingService.get("mcpServers", ""));
        result.put("sandboxCommandAllowList", settingService.get("sandboxCommandAllowList", "ls,cat,pwd,head,tail,echo,date,whoami,uname,find,grep,wc,sort,uniq,stat,file,du,df"));
        result.put("priceJson", buildPriceJson());
        return result;
    }

    private String buildPriceJson() {
        String[][] keys = {
                {"deepseek-chat", "2", "8"}, {"deepseek-reasoner", "4", "16"},
                {"glm-4-flash", "0", "0"}, {"glm-4", "100", "100"},
                {"gpt-4o-mini", "1", "4"}, {"gpt-4o", "20", "60"},
                {"Qwen", "4", "12"}, {"bge-m3", "0", "0"}, {"bge-reranker", "0", "0"}
        };
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < keys.length; i++) {
            if (i > 0) sb.append(',');
            String m = keys[i][0];
            sb.append("{\"model\":\"").append(m).append("\"")
                    .append(",\"in\":\"").append(settingService.get("price." + m + ".in", keys[i][1])).append("\"")
                    .append(",\"out\":\"").append(settingService.get("price." + m + ".out", keys[i][2])).append("\"}");
        }
        return sb.append(']').toString();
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
        result.put("sessionKeepCount", String.valueOf(getInt("sessionKeepCount", 0)));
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
        putSecretIfChanged(mapped, values, "apiKey", "aiApiKey");
        putIfPresent(mapped, values, "model", "aiModel");
        putIfPresent(mapped, values, "systemPrompt", "aiSystemPrompt");
        putIfPresent(mapped, values, "temperature", "aiTemperature");
        putIfPresent(mapped, values, "maxTokens", "aiMaxTokens");
        putIfPresent(mapped, values, "embeddingBaseUrl", "embeddingBaseUrl");
        putIfPresent(mapped, values, "embeddingModel", "embeddingModel");
        putSecretIfChanged(mapped, values, "embeddingApiKey", "embeddingApiKey");
        putIfPresent(mapped, values, "rerankProvider", "rerankProvider");
        putIfPresent(mapped, values, "rerankModel", "rerankModel");
        putIfPresent(mapped, values, "rerankBaseUrl", "rerankBaseUrl");
        putSecretIfChanged(mapped, values, "rerankApiKey", "rerankApiKey");
        putIfPresent(mapped, values, "aguiTimeoutSeconds", "aguiTimeoutSeconds");
        putIfPresent(mapped, values, "aiRetry", "aiRetry");
        putIfPresent(mapped, values, "dailyTokenLimit", "dailyTokenLimit");
        putIfPresent(mapped, values, "monthlyBudget", "monthlyBudget");
        putIfPresent(mapped, values, "budgetAlertPercent", "budgetAlertPercent");
        putIfPresent(mapped, values, "sessionKeepCount", "sessionKeepCount");
        putIfPresent(mapped, values, "fallbackModels", "fallbackModels");
        putIfPresent(mapped, values, "auditEnabled", "auditEnabled");
        putIfPresent(mapped, values, "maskEnabled", "maskEnabled");
        putIfPresent(mapped, values, "aiAgentEnabled", "aiAgentEnabled");
        putIfPresent(mapped, values, "aiAgentMaxRounds", "aiAgentMaxRounds");
        putIfPresent(mapped, values, "outboundHostAllowList", "outboundHostAllowList");
        putIfPresent(mapped, values, "mcpServers", "mcpServers");
        putIfPresent(mapped, values, "webSearchBaseUrl", "webSearchBaseUrl");
        putSecretIfChanged(mapped, values, "webSearchApiKey", "webSearchApiKey");
        settingService.update(mapped);
        if (values.containsKey("priceJson")) {
            applyPrices(values.get("priceJson"));
        }
    }

    public void applyPrices(String json) {
        if (json == null || json.isBlank()) {
            return;
        }
        try {
            tools.jackson.databind.JsonNode arr = objectMapper.readTree(json);
            if (!arr.isArray()) return;
            Map<String, String> prices = new LinkedHashMap<>();
            for (tools.jackson.databind.JsonNode node : arr) {
                String model = node.path("model").asString("");
                if (model == null || model.isBlank()) continue;
                prices.put("price." + model + ".in", node.path("in").asString(""));
                prices.put("price." + model + ".out", node.path("out").asString(""));
            }
            if (!prices.isEmpty()) settingService.update(prices);
        } catch (Exception ignore) {
        }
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

    public boolean getBool(String key, boolean defaultValue) {
        return settingService.getBool(key, defaultValue);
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

    private String maskKey(String value) {
        if (value == null || value.isBlank()) return "";
        if (value.length() <= 8) return MASK;
        return value.substring(0, 4) + MASK + value.substring(value.length() - 4);
    }

    private void putSecretIfChanged(Map<String, String> target, Map<String, String> source,
                                    String from, String to) {
        if (!source.containsKey(from)) return;
        String v = source.get(from);
        if (v == null || v.isBlank() || v.contains(MASK)) return;
        target.put(to, v);
    }
}
