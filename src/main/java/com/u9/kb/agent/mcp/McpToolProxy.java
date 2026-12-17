package com.u9.kb.agent.mcp;

import com.u9.kb.agent.AgentTool;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * MCP 工具代理：把一个外部 MCP Server 提供的工具包装成 AgentTool，
 * 使得 Agent 可以像调用本地工具一样调用 MCP 工具。
 */
public class McpToolProxy implements AgentTool {

    private final String serverName;
    private final String toolName;
    private final String toolDescription;
    private final Map<String, Object> inputSchema;
    private final McpClient client;

    public McpToolProxy(String serverName, String toolName, String toolDescription,
                        Map<String, Object> inputSchema, McpClient client) {
        this.serverName = serverName;
        this.toolName = toolName;
        this.toolDescription = toolDescription;
        this.inputSchema = inputSchema == null ? Map.of() : inputSchema;
        this.client = client;
    }

    @Override
    public String name() {
        return "mcp_" + sanitize(serverName) + "_" + sanitize(toolName);
    }

    @Override
    public String description() {
        return "[MCP:" + serverName + "] " + (toolDescription == null ? "" : toolDescription);
    }

    @Override
    public Map<String, Object> parameters() {
        return inputSchema;
    }

    @Override
    public Result execute(Map<String, Object> args) {
        try {
            String out = client.callTool(toolName, args == null ? Map.of() : args);
            return Result.success(out);
        } catch (Exception e) {
            return Result.failure("MCP 工具调用失败：" + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    @Override
    public Result execute(Map<String, Object> args, ToolContext context) {
        return execute(args);
    }

    private String sanitize(String s) {
        if (s == null) return "unknown";
        return s.replaceAll("[^a-zA-Z0-9_]", "_");
    }
}
