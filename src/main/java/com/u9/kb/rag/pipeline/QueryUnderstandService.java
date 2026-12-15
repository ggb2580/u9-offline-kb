package com.u9.kb.rag.pipeline;

import com.u9.kb.ai.service.AiConfigService;
import com.u9.kb.knowledge.service.LlmClient;
import com.u9.kb.rag.RagConstants;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class QueryUnderstandService {

    private final LlmClient llmClient;
    private final AiConfigService configService;
    private final ObjectMapper objectMapper;

    private static final List<String> INTENTS = List.of(
            "kb_search", "web_search", "greeting", "chitchat", "follow_up",
            "image_only", "doc_only", "summarize", "clarification");

    public QueryUnderstandService(LlmClient llmClient, AiConfigService configService, ObjectMapper objectMapper) {
        this.llmClient = llmClient;
        this.configService = configService;
        this.objectMapper = objectMapper;
    }

    public record Result(String rewriteQuery, String intent) {
    }

    public Result understand(String query, List<Map<String, String>> history) {
        if (query == null || query.isBlank()) {
            return new Result(query, "kb_search");
        }
        String apiKey = configService.get("aiApiKey", "");
        if (apiKey == null || apiKey.isBlank()) {
            return new Result(query, "kb_search");
        }
        StringBuilder sb = new StringBuilder();
        sb.append("你是查询理解模块。分析用户当前问题，结合历史对话完成两个任务：\n");
        sb.append("1. 把追问/指代补全成可独立检索的完整问题（rewrite_query）；\n");
        sb.append("2. 判断意图 intent，只能是以下之一：kb_search, web_search, greeting, chitchat, follow_up, image_only, doc_only, summarize, clarification。\n");
        sb.append("greeting/chitchat 表示打招呼闲聊不需要检索；kb_search 表示需要检索知识库；clarification 表示需要澄清。\n");
        sb.append("重要：像「那其他城市呢」「它多少钱」「还有吗」这类指代追问，如果追问的是具体资料内容，必须判为 kb_search，");
        sb.append("并在 rewrite_query 里把指代补全成可独立检索的完整问题（例如「那其他城市呢」改成「其他城市住宿费上限是多少」）。\n");
        sb.append("只输出合法 JSON：{\"rewrite_query\":\"...\",\"intent\":\"...\"}，不要其他文字。\n\n");
        if (history != null && !history.isEmpty()) {
            sb.append("历史对话（最新在前）：\n");
            int start = Math.max(0, history.size() - 5);
            for (int i = history.size() - 1; i >= start; i--) {
                Map<String, String> m = history.get(i);
                sb.append("User: ").append(m.get("content")).append("\n");
            }
            sb.append("\n");
        }
        sb.append("当前问题：").append(query).append("\n");
        try {
            String out = llmClient.generate("你是查询理解模块，只输出JSON。", sb.toString());
            JsonNode root = objectMapper.readTree(extractJson(out));
            String rewrite = firstString(root, "rewrite_query", "rewritten_query", "query", "question");
            String intent = normalizeIntent(firstString(root, "intent"));
            if (rewrite == null || rewrite.isBlank()) {
                rewrite = query;
            }
            return new Result(rewrite.strip(), intent);
        } catch (Exception e) {
            return new Result(query, "kb_search");
        }
    }

    public static boolean needsRetrieval(String intent) {
        if (intent == null || intent.isEmpty() || "kb_search".equals(intent)
                || "clarification".equals(intent) || "follow_up".equals(intent)) {
            return true;
        }
        return false;
    }

    private String normalizeIntent(String raw) {
        if (raw == null) {
            return "";
        }
        String label = raw.strip().toLowerCase().replace('-', '_').replace(' ', '_');
        return INTENTS.contains(label) ? label : "";
    }

    private String firstString(JsonNode root, String... keys) {
        for (String k : keys) {
            JsonNode n = root.get(k);
            if (n != null && n.isValueNode() && !n.asString().isBlank()) {
                return n.asString();
            }
        }
        return null;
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
