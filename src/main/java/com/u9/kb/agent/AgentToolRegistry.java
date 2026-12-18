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
        this(toolList, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public AgentToolRegistry(List<AgentTool> toolList,
                             @org.springframework.context.annotation.Lazy com.u9.kb.agent.mcp.McpServerManager mcpServerManager) {
        for (AgentTool tool : toolList) tools.put(tool.name(), tool);
        this.mcpServerManager = mcpServerManager;
    }

    private final com.u9.kb.agent.mcp.McpServerManager mcpServerManager;

    private void refreshMcpTools() {
        if (mcpServerManager == null) return;
        try {
            List<AgentTool> mcpTools = mcpServerManager.tools();
            // 移除已不存在的 MCP 工具（重连/配置变更后 MCP 工具可能消失）
            tools.keySet().removeIf(name -> name.startsWith("mcp_")
                    && mcpTools.stream().noneMatch(t -> t.name().equals(name)));
            for (AgentTool t : mcpTools) {
                // 用最新实例覆盖（MCP 重连后代理对象可能变化）
                tools.put(t.name(), t);
            }
        } catch (Exception ignore) {
        }
    }

    public List<AgentTool> all() {
        refreshMcpTools();
        return new ArrayList<>(tools.values());
    }

    public AgentTool get(String name) {
        refreshMcpTools();
        return tools.get(name);
    }

    public List<Map<String, Object>> definitions() {
        refreshMcpTools();
        List<Map<String, Object>> out = new ArrayList<>();
        tools.values().forEach(t -> {
            Map<String, Object> function = new LinkedHashMap<>();
            function.put("name", t.name());
            function.put("description", t.description());
            function.put("parameters", t.parameters());
            Map<String, Object> def = new LinkedHashMap<>();
            def.put("type", "function");
            def.put("function", function);
            out.add(def);
        });
        return out;
    }

    public AgentTool.Result invoke(String name, Map<String, Object> args) {
        return invoke(name, args, null);
    }

    public AgentTool.Result invoke(String name, Map<String, Object> args, AgentTool.ToolContext context) {
        AgentTool tool = tools.get(name);
        if (tool == null) { refreshMcpTools(); tool = tools.get(name); }
        if (tool == null) return AgentTool.Result.failure("未注册的工具：" + name);
        try {
            return tool.execute(args == null ? Map.of() : args, context);
        } catch (com.u9.kb.agent.tool.FileManagementTool.NeedApprovalException e) {
            // 高风险操作：向上抛出，由调用方（AguiService）创建审批单并暂停执行
            throw e;
        } catch (Exception e) {
            return AgentTool.Result.failure("工具执行失败：" + e.getClass().getSimpleName());
        }
    }
}
