package com.u9.kb.agent.mcp;

import com.u9.kb.agent.AgentTool;
import com.u9.kb.ai.service.AiConfigService;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * MCP 服务器管理：
 * 从 AI 配置项 mcpServers 读取外部 MCP 服务器定义（每行一个 JSON），
 * 连接后把其工具注册为 AgentTool，供 Agent 调用。
 *
 * mcpServers 配置示例（每行一个）：
 * {"name":"filesystem","transport":"stdio","command":"npx","args":["-y","@modelcontextprotocol/server-filesystem","/data"]}
 * {"name":"weather","transport":"http","url":"https://mcp.example.com/mcp","token":"xxx"}
 */
@Component
public class McpServerManager {

    private static final Logger log = LoggerFactory.getLogger(McpServerManager.class);

    private final AiConfigService configService;
    private final List<McpClient> clients = new ArrayList<>();
    private final List<AgentTool> tools = new ArrayList<>();

    public McpServerManager(AiConfigService configService) {
        this.configService = configService;
    }

    @PostConstruct
    public void init() {
        try {
            connectAll();
        } catch (Exception e) {
            log.warn("MCP servers init failed: {}", e.getMessage());
        }
    }

    public synchronized void connectAll() {
        closeAll();
        String raw = configService.get("mcpServers", "");
        if (raw == null || raw.isBlank()) return;
        for (String line : raw.split("\\r?\\n")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
            try {
                connectOne(trimmed);
            } catch (Exception e) {
                log.warn("connect MCP server failed: {} -> {}", trimmed, e.getMessage());
            }
        }
    }

    @SuppressWarnings("unchecked")
    private void connectOne(String json) throws Exception {
        Map<String, Object> def = new tools.jackson.databind.ObjectMapper().readValue(json, Map.class);
        String name = String.valueOf(def.getOrDefault("name", "mcp"));
        String transport = String.valueOf(def.getOrDefault("transport", "stdio"));
        McpClient client;
        if ("http".equalsIgnoreCase(transport)) {
            String url = String.valueOf(def.getOrDefault("url", ""));
            if (url.isBlank()) throw new IllegalArgumentException("HTTP MCP 缺少 url");
            String token = def.get("token") == null ? null : String.valueOf(def.get("token"));
            client = McpClient.http(name, url, token);
        } else {
            Object cmdObj = def.get("command");
            List<String> command = new ArrayList<>();
            if (cmdObj != null) command.add(String.valueOf(cmdObj));
            Object argsObj = def.get("args");
            if (argsObj instanceof List<?> list) {
                for (Object a : list) command.add(String.valueOf(a));
            }
            if (command.isEmpty()) throw new IllegalArgumentException("stdio MCP 缺少 command");
            Map<String, String> env = new LinkedHashMap<>();
            Object envObj = def.get("env");
            if (envObj instanceof Map<?, ?> em) {
                for (Map.Entry<?, ?> en : em.entrySet()) env.put(String.valueOf(en.getKey()), String.valueOf(en.getValue()));
            }
            client = McpClient.stdio(name, command, env);
        }
        clients.add(client);
        List<Map<String, Object>> toolDefs = client.listTools();
        for (Map<String, Object> td : toolDefs) {
            String toolName = String.valueOf(td.getOrDefault("name", ""));
            String desc = String.valueOf(td.getOrDefault("description", ""));
            Map<String, Object> schema = td.get("inputSchema") instanceof Map<?, ?> m
                    ? (Map<String, Object>) m : Map.of();
            tools.add(new McpToolProxy(name, toolName, desc, schema, client));
        }
        log.info("MCP server [{}] connected, {} tools", name, toolDefs.size());
    }

    @PreDestroy
    public void closeAll() {
        for (McpClient c : clients) {
            try {
                c.close();
            } catch (Exception ignore) {
            }
        }
        clients.clear();
        tools.clear();
    }

    public List<AgentTool> tools() {
        return new ArrayList<>(tools);
    }

    public List<String> serverNames() {
        List<String> names = new ArrayList<>();
        for (McpClient c : clients) names.add(c.serverName());
        return names;
    }
}
