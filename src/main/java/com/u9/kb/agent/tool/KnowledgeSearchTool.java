package com.u9.kb.agent.tool;

import com.u9.kb.agent.AgentTool;
import com.u9.kb.rag.retrieval.HybridRetrievalService;
import com.u9.kb.rag.retrieval.RetrievalConfig;
import com.u9.kb.rag.retrieval.ScoredChunk;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class KnowledgeSearchTool implements AgentTool {

    private final HybridRetrievalService retrievalService;

    public KnowledgeSearchTool(HybridRetrievalService retrievalService) {
        this.retrievalService = retrievalService;
    }

    @Override
    public String name() {
        return "knowledge_search";
    }

    @Override
    public String description() {
        return "从企业知识库检索资料片段。回答 U9 业务、流程、操作手册等内部问题前应先调用此工具获取依据。";
    }

    @Override
    public Map<String, Object> parameters() {
        Map<String, Object> query = new LinkedHashMap<>();
        query.put("type", "string");
        query.put("description", "检索关键词或用户问题，建议包含业务实体与场景");
        Map<String, Object> topK = new LinkedHashMap<>();
        topK.put("type", "integer");
        topK.put("description", "返回片段数量，默认 5，最大 10");
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("query", query);
        properties.put("topK", topK);
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        schema.put("required", List.of("query"));
        return schema;
    }

    @Override
    public Result execute(Map<String, Object> args) {
        return execute(args, null);
    }

    @Override
    public Result execute(Map<String, Object> args, ToolContext context) {
        String query = args == null ? null : String.valueOf(args.get("query"));
        if (query == null || query.isBlank()) return Result.failure("缺少 query 参数");
        int topK = 5;
        Object rawTopK = args.get("topK");
        if (rawTopK != null) {
            try { topK = Math.max(1, Math.min(10, Integer.parseInt(String.valueOf(rawTopK)))); }
            catch (Exception ignore) { }
        }
        String sessionId = context == null ? null : context.sessionId();
        String principal = context == null ? null : context.principal();
        HybridRetrievalService.RetrieveResult result = retrievalService.retrieve(
                query, sessionId, principal, new RetrievalConfig(), "kb_search", false);
        List<ScoredChunk> chunks = result == null || result.chunks() == null ? List.of() : result.chunks();
        if (chunks.isEmpty()) return Result.success("知识库中未检索到相关资料。");
        StringBuilder sb = new StringBuilder();
        int n = Math.min(topK, chunks.size());
        for (int i = 0; i < n; i++) {
            ScoredChunk c = chunks.get(i);
            sb.append("【资料").append(i + 1).append("】");
            String title = c.getTitle() == null || c.getTitle().isBlank() ? c.getFileName() : c.getTitle();
            if (title != null && !title.isBlank()) sb.append(title);
            sb.append("\n").append(abbreviate(c.passage(), 1500)).append("\n\n");
        }
        return Result.success(sb.toString());
    }

    private static String abbreviate(String text, int max) {
        if (text == null) return "";
        String s = text.strip();
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }
}
