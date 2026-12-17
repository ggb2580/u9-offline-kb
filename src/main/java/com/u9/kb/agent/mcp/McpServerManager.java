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
    private final List<Map<String, Object>> serverStates = new ArrayList<>();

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
                recordFailed(trimmed, e.getMessage());
            }
        }
    }

    private void recordFailed(String json, String err) {
        try {
            Map<String, Object> def = new tools.jackson.databind.ObjectMapper().readValue(json, Map.class);
            Map<String, Object> st = new LinkedHashMap<>();
            st.put("name", String.valueOf(def.getOrDefault("name", "mcp")));
            st.put("ok", false);
            st.put("error", err);
            serverStates.add(st);
        } catch (Exception ignore) {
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
        Map<String, Object> st = new LinkedHashMap<>();
        st.put("name", name);
        st.put("ok", true);
        st.put("tools", toolDefs.size());
        serverStates.add(st);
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
        serverStates.clear();
    }

    public List<AgentTool> tools() {
        return new ArrayList<>(tools);
    }

    public List<String> serverNames() {
        List<String> names = new ArrayList<>();
        for (McpClient c : clients) names.add(c.serverName());
        return names;
    }

    /** 当前 MCP 连接状态（供后台展示/排查） */
    public List<Map<String, Object>> status() {
        return new ArrayList<>(serverStates);
    }

    /**
     * 内置常用 MCP 服务器预设（用户可一键填入 ai 配置的 mcpServers）。
     * 注意：stdio 预设需要服务器安装 Node.js 且能执行 npx 命令。
     */
    public static List<Map<String, Object>> presets() {
        List<Map<String, Object>> list = new ArrayList<>();
        list.add(preset("filesystem", "文件系统服务：读写本地目录文件",
                "{\"name\":\"filesystem\",\"transport\":\"stdio\",\"command\":\"npx\",\"args\":[\"-y\",\"@modelcontextprotocol/server-filesystem\",\"${UPLOAD_DIR}\"]}"));
        list.add(preset("fetch", "网页抓取服务：抓取并转换网页内容",
                "{\"name\":\"fetch\",\"transport\":\"stdio\",\"command\":\"npx\",\"args\":[\"-y\",\"@modelcontextprotocol/server-fetch\"]}"));
        list.add(preset("sequential-thinking", "顺序思考服务：结构化的分步推理",
                "{\"name\":\"sequential-thinking\",\"transport\":\"stdio\",\"command\":\"npx\",\"args\":[\"-y\",\"@modelcontextprotocol/server-sequential-thinking\"]}"));
        list.add(preset("memory", "记忆服务：知识图谱形式的长期记忆",
                "{\"name\":\"memory\",\"transport\":\"stdio\",\"command\":\"npx\",\"args\":[\"-y\",\"@modelcontextprotocol/server-memory\"]}"));
        list.add(preset("time", "时间服务：获取当前时间与时区换算",
                "{\"name\":\"time\",\"transport\":\"stdio\",\"command\":\"npx\",\"args\":[\"-y\",\"@modelcontextprotocol/server-time\"]}"));
        list.add(preset("github", "GitHub 服务：查询仓库、Issue、PR（需设置 GITHUB_TOKEN）",
                "{\"name\":\"github\",\"transport\":\"stdio\",\"command\":\"npx\",\"args\":[\"-y\",\"@modelcontextprotocol/server-github\"],\"env\":{\"GITHUB_PERSONAL_ACCESS_TOKEN\":\"${GITHUB_TOKEN}\"}}"));
        list.add(preset("http-example", "HTTP 传输示例：接入远程 MCP 服务",
                "{\"name\":\"remote\",\"transport\":\"http\",\"url\":\"https://mcp.example.com/mcp\",\"token\":\"${MCP_TOKEN}\"}"));
        return list;
    }

    private static Map<String, Object> preset(String name, String desc, String json) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", name);
        m.put("description", desc);
        m.put("config", json);
        return m;
    }
}
