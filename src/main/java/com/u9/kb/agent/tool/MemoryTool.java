package com.u9.kb.agent.tool;

import com.u9.kb.agent.AgentTool;
import com.u9.kb.ai.entity.AiMemory;
import com.u9.kb.ai.service.AiMemoryService;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 长期记忆工具：让 Agent 能够主动记住用户偏好/事实，并在后续会话中回忆。
 */
@Component
public class MemoryTool implements AgentTool {

    private static final String NAME = "memory";
    private static final String DESCRIPTION = "长期记忆管理。支持 remember（记住用户偏好、常用设置、重要事实）、recall（按关键词回忆相关记忆）、list（列出全部记忆）、forget（删除某条记忆）。当用户表达长期偏好或重要事实、且未来跨会话仍可能用到时调用。";

    private final AiMemoryService memoryService;

    public MemoryTool(AiMemoryService memoryService) {
        this.memoryService = memoryService;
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
        Map<String, Object> op = new LinkedHashMap<>();
        op.put("type", "string");
        op.put("description", "操作：remember / recall / list / forget");
        op.put("enum", List.of("remember", "recall", "list", "forget"));

        Map<String, Object> kind = new LinkedHashMap<>();
        kind.put("type", "string");
        kind.put("description", "记忆类型：preference（偏好）/ fact（事实）/ instruction（指令）/ other");

        Map<String, Object> title = new LinkedHashMap<>();
        title.put("type", "string");
        title.put("description", "记忆标题，简短摘要");

        Map<String, Object> content = new LinkedHashMap<>();
        content.put("type", "string");
        content.put("description", "记忆正文内容");

        Map<String, Object> query = new LinkedHashMap<>();
        query.put("type", "string");
        query.put("description", "回忆/搜索关键词");

        Map<String, Object> id = new LinkedHashMap<>();
        id.put("type", "string");
        id.put("description", "要删除的记忆 ID（forget 时使用）");

        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("op", op);
        properties.put("kind", kind);
        properties.put("title", title);
        properties.put("content", content);
        properties.put("query", query);
        properties.put("id", id);

        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        schema.put("required", List.of("op"));
        return schema;
    }

    @Override
    public Result execute(Map<String, Object> args, ToolContext context) {
        String op = args == null ? null : str(args.get("op"));
        if (op == null || op.isBlank()) return Result.failure("缺少 op 参数");
        String principal = context == null ? null : context.principal();
        if (principal == null || principal.isBlank()) {
            return Result.failure("无法识别当前用户身份，不能使用长期记忆");
        }
        try {
            switch (op) {
                case "remember": {
                    AiMemory m = memoryService.remember(principal,
                            str(args.get("kind")), str(args.get("title")), str(args.get("content")));
                    if (m == null) return Result.failure("保存记忆失败");
                    Map<String, Object> data = new LinkedHashMap<>();
                    data.put("id", m.getId());
                    data.put("kind", m.getKind());
                    data.put("title", m.getTitle());
                    return Result.success(toJson(data));
                }
                case "recall": {
                    List<AiMemory> hits = memoryService.searchForPrompt(principal, str(args.get("query")), 10);
                    return Result.success(toJson(memoryList(hits)));
                }
                case "list": {
                    List<AiMemory> all = memoryService.list(principal, null);
                    return Result.success(toJson(memoryList(all)));
                }
                case "forget": {
                    String id = str(args.get("id"));
                    if (id == null || id.isBlank()) return Result.failure("forget 需要 id 参数");
                    boolean ok = memoryService.forget(id, principal);
                    return ok ? Result.success("记忆已删除：" + id) : Result.failure("记忆不存在或无权删除：" + id);
                }
                default:
                    return Result.failure("不支持的记忆操作：" + op);
            }
        } catch (Exception e) {
            return Result.failure("记忆操作失败：" + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    @Override
    public Result execute(Map<String, Object> args) {
        return execute(args, null);
    }

    private List<Map<String, Object>> memoryList(List<AiMemory> list) {
        return list.stream().map(m -> {
            Map<String, Object> d = new LinkedHashMap<>();
            d.put("id", m.getId());
            d.put("kind", m.getKind());
            d.put("title", m.getTitle());
            d.put("content", m.getContent());
            return d;
        }).toList();
    }

    private String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private String toJson(Object data) {
        try {
            return new ObjectMapper().writeValueAsString(data);
        } catch (Exception e) {
            return String.valueOf(data);
        }
    }
}
