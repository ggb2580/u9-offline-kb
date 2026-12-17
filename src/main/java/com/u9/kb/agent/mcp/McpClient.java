package com.u9.kb.agent.mcp;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.*;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

/**
 * 轻量 MCP（Model Context Protocol）客户端。
 * 支持两种传输：
 *  - stdio：启动子进程，通过 stdin/stdout 交换 JSON-RPC 消息
 *  - http：通过 HTTP POST 使用 Streamable HTTP 传输
 * 实现 MCP 初始化握手、tools/list、tools/call。
 */
public class McpClient implements Closeable {

    private final ObjectMapper mapper = new ObjectMapper();
    private final String serverName;

    private Process process;
    private BufferedWriter procIn;
    private BufferedReader procOut;
    private String endpointUrl;
    private String authToken;
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private int nextId = 1;

    private McpClient(String serverName) {
        this.serverName = serverName;
    }

    public static McpClient stdio(String serverName, List<String> command, Map<String, String> env) throws Exception {
        McpClient c = new McpClient(serverName);
        ProcessBuilder pb = new ProcessBuilder(command);
        if (env != null) pb.environment().putAll(env);
        pb.redirectErrorStream(false);
        c.process = pb.start();
        c.procIn = new BufferedWriter(new OutputStreamWriter(c.process.getOutputStream(), StandardCharsets.UTF_8));
        c.procOut = new BufferedReader(new InputStreamReader(c.process.getInputStream(), StandardCharsets.UTF_8));
        c.initialize();
        return c;
    }

    public static McpClient http(String serverName, String endpointUrl, String authToken) throws Exception {
        McpClient c = new McpClient(serverName);
        c.endpointUrl = endpointUrl;
        c.authToken = authToken;
        c.initialize();
        return c;
    }

    private synchronized JsonNode rpc(String method, Map<String, Object> params) throws Exception {
        int id = nextId++;
        Map<String, Object> msg = new LinkedHashMap<>();
        msg.put("jsonrpc", "2.0");
        msg.put("id", id);
        msg.put("method", method);
        if (params != null) msg.put("params", params);
        if (endpointUrl != null) {
            return httpRpc(msg);
        }
        procIn.write(mapper.writeValueAsString(msg));
        procIn.newLine();
        procIn.flush();
        String line;
        while ((line = procOut.readLine()) != null) {
            if (line.isBlank()) continue;
            JsonNode node = mapper.readTree(line);
            if (node.has("id") && node.get("id").asInt() == id) {
                if (node.has("error")) {
                    throw new RuntimeException("MCP error: " + node.get("error").toString());
                }
                return node.get("result");
            }
        }
        throw new RuntimeException("MCP server closed connection");
    }

    private JsonNode httpRpc(Map<String, Object> msg) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder()
                .uri(URI.create(endpointUrl))
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json, text/event-stream")
                .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(msg)));
        if (authToken != null && !authToken.isBlank()) {
            b.header("Authorization", "Bearer " + authToken);
        }
        HttpResponse<String> resp = httpClient.send(b.build(), HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() / 100 != 2) {
            throw new RuntimeException("MCP HTTP " + resp.statusCode());
        }
        String body = resp.body();
        if (body.startsWith("event:") || body.contains("\ndata:")) {
            // SSE 格式响应，取 data 行
            String lastData = null;
            for (String l : body.split("\n")) {
                if (l.startsWith("data:")) lastData = l.substring(5).trim();
            }
            body = lastData == null ? "{}" : lastData;
        }
        JsonNode node = mapper.readTree(body);
        if (node.has("error")) throw new RuntimeException("MCP error: " + node.get("error").toString());
        return node.has("result") ? node.get("result") : node;
    }

    private void initialize() throws Exception {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("protocolVersion", "2024-11-05");
        params.put("capabilities", Map.of());
        params.put("clientInfo", Map.of("name", "u9-kb-agent", "version", "1.0"));
        rpc("initialize", params);
        // initialized notification (no id)
        if (endpointUrl == null) {
            try {
                Map<String, Object> note = new LinkedHashMap<>();
                note.put("jsonrpc", "2.0");
                note.put("method", "notifications/initialized");
                procIn.write(mapper.writeValueAsString(note));
                procIn.newLine();
                procIn.flush();
            } catch (Exception ignore) {
            }
        }
    }

    public List<Map<String, Object>> listTools() throws Exception {
        JsonNode res = rpc("tools/list", Map.of());
        JsonNode arr = res == null ? null : res.path("tools");
        List<Map<String, Object>> out = new ArrayList<>();
        if (arr != null && arr.isArray()) {
            for (JsonNode t : arr) {
                Map<String, Object> def = new LinkedHashMap<>();
                def.put("name", t.path("name").asText(""));
                def.put("description", t.path("description").asText(""));
                Map<String, Object> schema = t.has("inputSchema")
                        ? mapper.convertValue(t.get("inputSchema"), Map.class)
                        : new LinkedHashMap<>();
                def.put("inputSchema", schema);
                out.add(def);
            }
        }
        return out;
    }

    public String callTool(String toolName, Map<String, Object> args) throws Exception {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("name", toolName);
        params.put("arguments", args == null ? Map.of() : args);
        JsonNode res = rpc("tools/call", params);
        if (res == null) return "";
        JsonNode content = res.path("content");
        if (content != null && content.isArray()) {
            StringBuilder sb = new StringBuilder();
            for (JsonNode c : content) {
                String type = c.path("type").asText("");
                if ("text".equals(type)) {
                    sb.append(c.path("text").asText(""));
                } else {
                    sb.append(c.toString());
                }
                sb.append("\n");
            }
            return sb.toString().trim();
        }
        return res.toString();
    }

    public String serverName() {
        return serverName;
    }

    @Override
    public void close() {
        try {
            if (procIn != null) procIn.close();
        } catch (Exception ignore) {
        }
        if (process != null) {
            process.destroyForcibly();
        }
    }
}
