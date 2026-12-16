package com.u9.kb.agent;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class AgentToolRegistry {

    private final Map<String, AgentTool> tools = new LinkedHashMap<>();

    public AgentToolRegistry(List<AgentTool> toolList) {
        for (AgentTool tool : toolList) tools.put(tool.name(), tool);
    }

    public AgentTool get(String name) {
        return tools.get(name);
    }

    public List<Map<String, Object>> definitions() {
        List<Map<String, Object>> out = new ArrayList<>();
        tools.values().forEach(t -> {
            Map<String, Object> def = new LinkedHashMap<>();
            def.put("name", t.name());
            def.put("description", t.description());
            def.put("parameters", t.parameters());
            out.add(def);
        });
        return out;
    }

    public AgentTool.Result invoke(String name, Map<String, Object> args) {
        AgentTool tool = tools.get(name);
        if (tool == null) return AgentTool.Result.failure("未注册的工具：" + name);
        try {
            return tool.execute(args == null ? Map.of() : args);
        } catch (Exception e) {
            return AgentTool.Result.failure("工具执行失败：" + e.getClass().getSimpleName());
        }
    }
}
