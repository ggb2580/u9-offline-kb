package com.u9.kb.ai.service;

import com.u9.kb.ai.dto.AguiRunRequest;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class AguiService {

    private final AiConfigService configService;
    private final ObjectMapper objectMapper;

    public AguiService(AiConfigService configService, ObjectMapper objectMapper) {
        this.configService = configService;
        this.objectMapper = objectMapper;
    }

    public SseEmitter run(AguiRunRequest request) {
        SseEmitter emitter = new SseEmitter(300000L);
        AtomicBoolean cancelled = new AtomicBoolean(false);
        emitter.onCompletion(() -> cancelled.set(true));
        emitter.onTimeout(() -> cancelled.set(true));
        Thread worker = new Thread(() -> doRun(request, emitter, cancelled), "agui-run");
        worker.setDaemon(true);
        worker.start();
        return emitter;
    }

    private void doRun(AguiRunRequest request, SseEmitter emitter, AtomicBoolean cancelled) {
        String messageId = "m_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        String threadId = request != null && request.getThreadId() != null ? request.getThreadId() : "";
        send(emitter, event("RUN_STARTED", "threadId", threadId, "runId", messageId), cancelled);

        if (!configService.enabled()) {
            send(emitter, event("RUN_ERROR", "message", "AI助手已在后台关闭"), cancelled);
            complete(emitter, cancelled);
            return;
        }

        send(emitter, event("TEXT_MESSAGE_START", "messageId", messageId, "role", "assistant"), cancelled);

        try {
            if (configService.online()) {
                streamOnline(request, emitter, cancelled, messageId);
            } else {
                streamMock(request, emitter, cancelled, messageId);
            }
            send(emitter, event("TEXT_MESSAGE_END", "messageId", messageId), cancelled);
            send(emitter, event("RUN_FINISHED", "result", "success"), cancelled);
        } catch (Exception e) {
            if (!cancelled.get()) {
                send(emitter, event("RUN_ERROR", "message", safeMessage(e)), cancelled);
            }
        } finally {
            complete(emitter, cancelled);
        }
    }

    private void streamMock(AguiRunRequest request, SseEmitter emitter, AtomicBoolean cancelled, String messageId)
            throws InterruptedException {
        String question = lastUserMessage(request);
        String answer = pickDemo(question);
        int i = 0;
        while (i < answer.length()) {
            if (cancelled.get()) {
                return;
            }
            int step = 3 + (int) (Math.random() * 5);
            String chunk = answer.substring(i, Math.min(i + step, answer.length()));
            i += step;
            send(emitter, event("TEXT_MESSAGE_CONTENT", "messageId", messageId, "delta", chunk), cancelled);
            Thread.sleep(16);
        }
    }

    private void streamOnline(AguiRunRequest request, SseEmitter emitter, AtomicBoolean cancelled, String messageId)
            throws Exception {
        String baseUrl = normalizeEndpoint(configService.get("aiBaseUrl", "https://open.bigmodel.cn/api/paas/v4/chat/completions"));
        String apiKey = configService.get("aiApiKey", "");
        String model = configService.get("aiModel", "glm-4-flash");
        String systemPrompt = configService.get("aiSystemPrompt", "你是企业知识库智能助手。");
        double temperature = configService.getDouble("aiTemperature", 0.7);
        int maxTokens = configService.getInt("aiMaxTokens", 1024);

        if (apiKey == null || apiKey.isBlank()) {
            send(emitter, event("RUN_ERROR", "message", "尚未配置API Key，请在后台「AI配置」中填写，或切回演示模式"), cancelled);
            return;
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("model", model);
        payload.put("stream", true);
        payload.put("temperature", temperature);
        payload.put("max_tokens", maxTokens);
        List<Map<String, String>> messages = new ArrayList<>();
        Map<String, String> system = new LinkedHashMap<>();
        system.put("role", "system");
        system.put("content", systemPrompt);
        messages.add(system);
        if (request != null && request.getMessages() != null) {
            for (Map<String, String> m : request.getMessages()) {
                if (m == null) {
                    continue;
                }
                String role = m.get("role");
                String content = m.get("content");
                if (role == null || content == null) {
                    continue;
                }
                if (!"system".equals(role)) {
                    Map<String, String> copy = new LinkedHashMap<>();
                    copy.put("role", role);
                    copy.put("content", content);
                    messages.add(copy);
                }
            }
        }
        payload.put("messages", messages);

        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();
        HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl))
                .timeout(Duration.ofSeconds(120))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                .build();

        HttpResponse<InputStream> response = client.send(httpRequest, HttpResponse.BodyHandlers.ofInputStream());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            String detail = readAll(response.body());
            send(emitter, event("RUN_ERROR", "message", "模型接口返回 " + response.statusCode() + "：" + abbreviate(detail, 200)), cancelled);
            return;
        }

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(response.body(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (cancelled.get()) {
                    return;
                }
                if (!line.startsWith("data:")) {
                    continue;
                }
                String data = line.substring(5).trim();
                if (data.isEmpty() || "[DONE]".equals(data)) {
                    continue;
                }
                try {
                    JsonNode node = objectMapper.readTree(data);
                    JsonNode choices = node.get("choices");
                    if (choices == null || !choices.isArray() || choices.isEmpty()) {
                        continue;
                    }
                    JsonNode delta = choices.get(0).get("delta");
                    if (delta == null) {
                        continue;
                    }
                    JsonNode contentNode = delta.get("content");
                    if (contentNode == null || contentNode.isNull()) {
                        continue;
                    }
                    String deltaText = contentNode.asString();
                    if (!deltaText.isEmpty()) {
                        send(emitter, event("TEXT_MESSAGE_CONTENT", "messageId", messageId, "delta", deltaText), cancelled);
                    }
                } catch (Exception ignore) {
                }
            }
        }
    }

    private String normalizeEndpoint(String raw) {
        String url = raw == null ? "" : raw.trim();
        if (url.isEmpty()) {
            return "https://open.bigmodel.cn/api/paas/v4/chat/completions";
        }
        if (!url.endsWith("/")) {
            url = url + "/";
        }
        if (url.endsWith("/chat/completions/")) {
            return url.substring(0, url.length() - 1);
        }
        if (url.endsWith("/v1/")) {
            return url + "chat/completions";
        }
        if (url.endsWith("/completions/")) {
            return url.substring(0, url.length() - 1);
        }
        return url + "chat/completions";
    }

    private String lastUserMessage(AguiRunRequest request) {
        if (request == null || request.getMessages() == null) {
            return "";
        }
        for (int i = request.getMessages().size() - 1; i >= 0; i--) {
            Map<String, String> m = request.getMessages().get(i);
            if (m != null && "user".equals(m.get("role"))) {
                return m.get("content") == null ? "" : m.get("content");
            }
        }
        return "";
    }

    private String pickDemo(String text) {
        String lower = String.valueOf(text == null ? "" : text).toLowerCase();
        if (containsAny(lower, "采购", "订单", "po")) {
            return "在 U9 里，采购订单的标准流程是：\n\n" +
                    "1. 采购部门根据需求生成**采购订单**\n" +
                    "2. 订单审核通过后，做**采购收货单**入库\n" +
                    "3. 收货单审核后生成**采购入库单**并更新库存\n" +
                    "4. 财务根据供应商发票做**应付单**结算\n\n" +
                    "你可以在左侧菜单的「U9 → 供应链 → 采购管理」下查看对应的操作手册。需要我展开某一步的详细说明吗？";
        }
        if (containsAny(lower, "报表", "统计", "查询")) {
            return "U9 的报表分两类：\n\n" +
                    "- **业务报表**：如采购明细表、销售统计表，在对应业务模块的「报表」菜单里\n" +
                    "- **财务报表**：如资产负债表、利润表，在「财务管理 → 总账」下\n\n" +
                    "查询时记得先选对**组织**和**期间**，否则会查不到数据。你想查哪一类报表？";
        }
        if (containsAny(lower, "报销", "费用")) {
            return "费用报销流程一般是：\n\n" +
                    "1. 员工发起**费用报销单**，填写费用明细和金额\n" +
                    "2. 部门主管审批\n" +
                    "3. 财务审核\n" +
                    "4. 出纳付款\n\n" +
                    "具体审批节点会根据金额和公司制度变化。左侧「费用报销」栏目里有详细的操作截图。";
        }
        return "这是知识库 AI 助手的**演示模式**回复。\n\n" +
                "当前未调用真实大模型，回复来自本地模拟数据，用于展示对话和流式输出效果。\n\n" +
                "在后台「AI配置」里填入 API Key 并切换到**在线模式**，即可用真实模型回答；以后换厂商只需改地址和模型名，代码不用动。";
    }

    private boolean containsAny(String text, String... keys) {
        for (String key : keys) {
            if (text.contains(key)) {
                return true;
            }
        }
        return false;
    }

    private void send(SseEmitter emitter, String json, AtomicBoolean cancelled) {
        if (cancelled.get()) {
            return;
        }
        try {
            emitter.send(SseEmitter.event().data(json));
        } catch (Exception e) {
            cancelled.set(true);
        }
    }

    private void complete(SseEmitter emitter, AtomicBoolean cancelled) {
        try {
            emitter.complete();
        } catch (Exception ignore) {
        }
    }

    private String event(String type, String... kv) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\"type\":\"").append(type).append("\"");
        for (int i = 0; i + 1 < kv.length; i += 2) {
            sb.append(",\"").append(kv[i]).append("\":\"").append(escape(kv[i + 1])).append("\"");
        }
        sb.append("}");
        return sb.toString();
    }

    private String escape(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (char c : text.toCharArray()) {
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }

    private String readAll(InputStream in) throws Exception {
        if (in == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
        }
        return sb.toString();
    }

    private String abbreviate(String text, int max) {
        if (text == null) {
            return "";
        }
        return text.length() <= max ? text : text.substring(0, max) + "...";
    }

    private String safeMessage(Exception e) {
        String msg = e.getMessage();
        if (msg == null || msg.isBlank()) {
            return e.getClass().getSimpleName();
        }
        return abbreviate(msg, 300);
    }
}
