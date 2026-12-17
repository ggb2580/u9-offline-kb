package com.u9.kb.ai.controller;

import com.u9.kb.agent.AgentTool;
import com.u9.kb.agent.AgentToolRegistry;
import com.u9.kb.common.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Agent 工具目录：供前台展示当前可用工具及其说明。
 */
@RestController
@RequestMapping("/api/ai")
public class AgentToolController {

    private final AgentToolRegistry registry;

    public AgentToolController(AgentToolRegistry registry) {
        this.registry = registry;
    }

    @GetMapping("/tools")
    public Result<List<Map<String, Object>>> tools() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (AgentTool t : registry.all()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", t.name());
            m.put("description", t.description());
            String cat = "通用";
            String n = t.name();
            if (n.startsWith("knowledge")) cat = "知识库";
            else if (n.startsWith("web") || n.startsWith("http")) cat = "联网";
            else if (n.startsWith("file")) cat = "文件";
            else if (n.startsWith("terminal")) cat = "终端";
            else if (n.equals("memory")) cat = "记忆";
            else if (n.equals("calculator") || n.equals("datetime") || n.equals("text_transform")) cat = "计算";
            else if (n.startsWith("mcp_")) cat = "MCP";
            m.put("category", cat);
            m.put("parameters", t.parameters());
            out.add(m);
        }
        return Result.ok(out);
    }
}
