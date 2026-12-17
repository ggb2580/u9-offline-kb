package com.u9.kb.agent.tool;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.u9.kb.agent.AgentTool;
import com.u9.kb.knowledge.entity.KnowledgeDoc;
import com.u9.kb.knowledge.mapper.KnowledgeDocMapper;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class DocStatsTool implements AgentTool {

    private final KnowledgeDocMapper docMapper;

    public DocStatsTool(KnowledgeDocMapper docMapper) {
        this.docMapper = docMapper;
    }

    @Override
    public String name() {
        return "knowledge_stats";
    }

    @Override
    public String description() {
        return "查询知识库文档数量与状态统计。无需参数。";
    }

    @Override
    public Map<String, Object> parameters() {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", Map.of());
        return schema;
    }

    @Override
    public Result execute(Map<String, Object> args) {
        Long total = docMapper.selectCount(new LambdaQueryWrapper<KnowledgeDoc>()
                .eq(KnowledgeDoc::getDeleted, 0));
        Long ready = docMapper.selectCount(new LambdaQueryWrapper<KnowledgeDoc>()
                .eq(KnowledgeDoc::getDeleted, 0)
                .eq(KnowledgeDoc::getStatus, "READY"));
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("total", total == null ? 0 : total);
        data.put("ready", ready == null ? 0 : ready);
        return Result.success("知识库共 " + data.get("total") + " 篇文档，其中 " + data.get("ready") + " 篇已就绪。");
    }
}
