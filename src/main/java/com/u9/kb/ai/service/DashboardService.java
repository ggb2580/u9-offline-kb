package com.u9.kb.ai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.u9.kb.article.entity.Article;
import com.u9.kb.article.mapper.ArticleMapper;
import com.u9.kb.ai.entity.AiRun;
import com.u9.kb.ai.entity.AiRunStep;
import com.u9.kb.ai.entity.AiUsage;
import com.u9.kb.ai.mapper.AiRunMapper;
import com.u9.kb.ai.mapper.AiRunStepMapper;
import com.u9.kb.ai.mapper.AiUsageMapper;
import com.u9.kb.chat.entity.ChatMessage;
import com.u9.kb.chat.entity.ChatSession;
import com.u9.kb.chat.mapper.ChatMessageMapper;
import com.u9.kb.chat.mapper.ChatSessionMapper;
import com.u9.kb.knowledge.entity.AiFeedback;
import com.u9.kb.knowledge.entity.KnowledgeDoc;
import com.u9.kb.knowledge.mapper.AiFeedbackMapper;
import com.u9.kb.knowledge.mapper.KnowledgeDocMapper;
import com.u9.kb.log.entity.OperationLog;
import com.u9.kb.log.mapper.OperationLogMapper;
import com.u9.kb.auth.entity.AdminUser;
import com.u9.kb.auth.mapper.AdminUserMapper;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

/**
 * 后台数字大屏：全站数据聚合（用量、会话、运行、工具、操作日志、登录、异常、内容、知识库、反馈）。
 */
@Service
public class DashboardService {

    private final AiUsageMapper usageMapper;
    private final AiRunMapper runMapper;
    private final AiRunStepMapper stepMapper;
    private final ChatSessionMapper chatSessionMapper;
    private final ChatMessageMapper chatMessageMapper;
    private final OperationLogMapper operationLogMapper;
    private final KnowledgeDocMapper knowledgeDocMapper;
    private final ArticleMapper articleMapper;
    private final AiFeedbackMapper feedbackMapper;
    private final AdminUserMapper adminUserMapper;

    public DashboardService(AiUsageMapper usageMapper, AiRunMapper runMapper, AiRunStepMapper stepMapper,
                            ChatSessionMapper chatSessionMapper, ChatMessageMapper chatMessageMapper,
                            OperationLogMapper operationLogMapper, KnowledgeDocMapper knowledgeDocMapper,
                            ArticleMapper articleMapper, AiFeedbackMapper feedbackMapper,
                            AdminUserMapper adminUserMapper) {
        this.usageMapper = usageMapper;
        this.runMapper = runMapper;
        this.stepMapper = stepMapper;
        this.chatSessionMapper = chatSessionMapper;
        this.chatMessageMapper = chatMessageMapper;
        this.operationLogMapper = operationLogMapper;
        this.knowledgeDocMapper = knowledgeDocMapper;
        this.articleMapper = articleMapper;
        this.feedbackMapper = feedbackMapper;
        this.adminUserMapper = adminUserMapper;
    }

    public Map<String, Object> overview(int days) {
        int d = Math.max(1, Math.min(90, days));
        LocalDateTime from = LocalDateTime.of(LocalDate.now().minusDays(d - 1L), LocalTime.MIN);

        List<AiUsage> usages = usageMapper.selectList(
                new LambdaQueryWrapper<AiUsage>().ge(AiUsage::getCreatedAt, from).orderByAsc(AiUsage::getCreatedAt));
        List<AiRun> runs = runMapper.selectList(
                new LambdaQueryWrapper<AiRun>().ge(AiRun::getCreatedAt, from).orderByAsc(AiRun::getCreatedAt));
        List<AiRunStep> steps = stepMapper.selectList(
                new LambdaQueryWrapper<AiRunStep>().eq(AiRunStep::getStepType, "tool").ge(AiRunStep::getCreatedAt, from));
        List<ChatSession> sessions = chatSessionMapper.selectList(
                new LambdaQueryWrapper<ChatSession>().orderByDesc(ChatSession::getUpdatedAt).last("LIMIT 50"));
        List<OperationLog> logs = operationLogMapper.selectList(
                new LambdaQueryWrapper<OperationLog>().ge(OperationLog::getCreatedAt, from).orderByDesc(OperationLog::getCreatedAt).last("LIMIT 500"));
        List<KnowledgeDoc> docs = knowledgeDocMapper.selectList(null);
        List<Article> articles = articleMapper.selectList(null);
        List<AiFeedback> feedbacks = feedbackMapper.selectList(null);
        List<AdminUser> adminUsers = adminUserMapper.selectList(null);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("rangeDays", d);
        out.put("generatedAt", LocalDateTime.now().toString());

        // ============ 顶部 KPI ============
        long totalTokens = usages.stream().mapToLong(u -> u.getTotalTokens() == null ? 0 : u.getTotalTokens()).sum();
        long promptTokens = usages.stream().mapToLong(u -> u.getPromptTokens() == null ? 0 : u.getPromptTokens()).sum();
        long completionTokens = usages.stream().mapToLong(u -> u.getCompletionTokens() == null ? 0 : u.getCompletionTokens()).sum();
        BigDecimal totalCost = usages.stream().map(u -> u.getCost() == null ? BigDecimal.ZERO : u.getCost())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        long calls = usages.size();
        long okCalls = usages.stream().filter(u -> Boolean.TRUE.equals(u.getSuccess())).count();
        double successRate = calls == 0 ? 100.0 : Math.round(okCalls * 1000.0 / calls) / 10.0;
        long activeSeconds = usages.stream().mapToLong(u -> u.getElapsedMs() == null ? 0 : u.getElapsedMs()).sum() / 1000;
        long toolCalls = steps.size();
        long sessionTotal = chatSessionMapper.selectCount(null);
        long sessionToday = chatSessionMapper.selectCount(new LambdaQueryWrapper<ChatSession>()
                .ge(ChatSession::getUpdateTime, LocalDateTime.of(LocalDate.now(), LocalTime.MIN)));

        Map<String, Object> kpi = new LinkedHashMap<>();
        kpi.put("sessions", sessionTotal);
        kpi.put("sessionsToday", sessionToday);
        kpi.put("tokens", totalTokens);
        kpi.put("calls", calls);
        kpi.put("cost", totalCost.setScale(4, java.math.RoundingMode.HALF_UP));
        kpi.put("successRate", successRate);
        kpi.put("activeSeconds", activeSeconds);
        kpi.put("toolCalls", toolCalls);
        kpi.put("promptTokens", promptTokens);
        kpi.put("completionTokens", completionTokens);
        // 全站
        kpi.put("users", adminUsers.size());
        kpi.put("logs", logs.size());
        kpi.put("errorLogs", logs.stream().filter(l -> Boolean.FALSE.equals(l.getSuccess())).count());
        kpi.put("docs", docs.size());
        kpi.put("articles", articles.size());
        kpi.put("feedbacks", feedbacks.size());
        kpi.put("pendingFeedbacks", feedbacks.stream().filter(f -> "PENDING".equals(f.getStatus())).count());
        kpi.put("todayCalls", chatMessageMapper.selectCount(new LambdaQueryWrapper<ChatMessage>()
                .ge(ChatMessage::getCreatedAt, LocalDateTime.of(LocalDate.now(), LocalTime.MIN))));
        out.put("kpi", kpi);

        // ============ 每日用量趋势 ============
        Map<LocalDate, long[]> dayMap = new TreeMap<>();
        for (int i = 0; i < d; i++) {
            dayMap.put(LocalDate.now().minusDays(d - 1L - i), new long[]{0, 0, 0, 0});
        }
        for (AiUsage u : usages) {
            if (u.getCreatedAt() == null) continue;
            long[] arr = dayMap.get(u.getCreatedAt().toLocalDate());
            if (arr == null) continue;
            arr[0] += u.getTotalTokens() == null ? 0 : u.getTotalTokens();
            arr[1] += 1;
            arr[2] += u.getCost() == null ? 0 : u.getCost().multiply(BigDecimal.valueOf(10000)).longValue();
        }
        // 每日操作日志数（异常监控）
        for (OperationLog l : logs) {
            if (l.getCreatedAt() == null) continue;
            long[] arr = dayMap.get(l.getCreatedAt().toLocalDate());
            if (arr == null) continue;
            arr[3] += 1;
        }
        List<Map<String, Object>> daily = new ArrayList<>();
        for (Map.Entry<LocalDate, long[]> e : dayMap.entrySet()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("date", e.getKey().toString());
            m.put("tokens", e.getValue()[0]);
            m.put("calls", e.getValue()[1]);
            m.put("cost", e.getValue()[2] / 10000.0);
            m.put("logs", e.getValue()[3]);
            daily.add(m);
        }
        out.put("daily", daily);

        // ============ 活跃度（周 × 时段 热力，按操作日志 + AI 调用合计）============
        long[][] active = new long[7][12];
        for (AiUsage u : usages) {
            if (u.getCreatedAt() == null) continue;
            int dow = u.getCreatedAt().getDayOfWeek().getValue() - 1;
            int bucket = Math.min(11, u.getCreatedAt().getHour() / 2);
            active[dow][bucket] += 1;
        }
        for (OperationLog l : logs) {
            if (l.getCreatedAt() == null) continue;
            int dow = l.getCreatedAt().getDayOfWeek().getValue() - 1;
            int bucket = Math.min(11, l.getCreatedAt().getHour() / 2);
            active[dow][bucket] += 1;
        }
        List<List<Long>> heat = new ArrayList<>();
        for (long[] row : active) {
            List<Long> list = new ArrayList<>();
            for (long v : row) list.add(v);
            heat.add(list);
        }
        Map<String, Object> activity = new LinkedHashMap<>();
        activity.put("rows", List.of("周一", "周二", "周三", "周四", "周五", "周六", "周日"));
        activity.put("cols", List.of("0-2", "2-4", "4-6", "6-8", "8-10", "10-12", "12-14", "14-16", "16-18", "18-20", "20-22", "22-24"));
        activity.put("values", heat);
        out.put("activity", activity);

        // ============ Token 构成（按来源）============
        Map<String, long[]> bySource = new LinkedHashMap<>();
        for (AiUsage u : usages) {
            String src = u.getSource() == null ? "UNKNOWN" : u.getSource();
            long[] agg = bySource.computeIfAbsent(src, k -> new long[]{0, 0});
            agg[0] += u.getTotalTokens() == null ? 0 : u.getTotalTokens();
            agg[1] += 1;
        }
        List<Map<String, Object>> sources = new ArrayList<>();
        for (Map.Entry<String, long[]> e : bySource.entrySet()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", e.getKey());
            m.put("tokens", e.getValue()[0]);
            m.put("calls", e.getValue()[1]);
            m.put("percent", totalTokens == 0 ? 0 : Math.round(e.getValue()[0] * 1000.0 / totalTokens) / 10.0);
            sources.add(m);
        }
        out.put("tokenSources", sources);

        // ============ 耗时统计 ============
        Map<String, long[]> bySourceMs = new LinkedHashMap<>();
        for (AiUsage u : usages) {
            String src = u.getSource() == null ? "UNKNOWN" : u.getSource();
            long[] agg = bySourceMs.computeIfAbsent(src, k -> new long[]{0, 0});
            agg[0] += u.getElapsedMs() == null ? 0 : u.getElapsedMs();
            agg[1] += 1;
        }
        List<Map<String, Object>> timings = new ArrayList<>();
        for (Map.Entry<String, long[]> e : bySourceMs.entrySet()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", e.getKey());
            m.put("avgMs", e.getValue()[1] == 0 ? 0 : e.getValue()[0] / e.getValue()[1]);
            m.put("calls", e.getValue()[1]);
            m.put("totalMs", e.getValue()[0]);
            timings.add(m);
        }
        out.put("timings", timings);

        // ============ 工具调用排行 ============
        Map<String, long[]> toolMap = new LinkedHashMap<>();
        for (AiRunStep s : steps) {
            String name = s.getName() == null ? "unknown" : s.getName();
            long[] agg = toolMap.computeIfAbsent(name, k -> new long[]{0, 0});
            agg[0]++;
            if (Boolean.FALSE.equals(s.getOk())) agg[1]++;
        }
        List<Map<String, Object>> tools = toolMap.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue()[0], a.getValue()[0]))
                .map(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("name", e.getKey());
                    m.put("calls", e.getValue()[0]);
                    m.put("failures", e.getValue()[1]);
                    return m;
                }).toList();
        out.put("tools", tools);

        // ============ 模型分布 ============
        Map<String, long[]> modelMap = new LinkedHashMap<>();
        for (AiUsage u : usages) {
            String model = u.getModel() == null ? "unknown" : u.getModel();
            long[] agg = modelMap.computeIfAbsent(model, k -> new long[]{0, 0});
            agg[0] += u.getTotalTokens() == null ? 0 : u.getTotalTokens();
            agg[1]++;
        }
        List<Map<String, Object>> models = new ArrayList<>();
        for (Map.Entry<String, long[]> e : modelMap.entrySet()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", e.getKey());
            m.put("tokens", e.getValue()[0]);
            m.put("calls", e.getValue()[1]);
            models.add(m);
        }
        out.put("models", models);

        // ============ 操作日志统计 ============
        Map<String, Long> moduleMap = new LinkedHashMap<>();
        Map<String, Long> actionMap = new LinkedHashMap<>();
        for (OperationLog l : logs) {
            moduleMap.merge(l.getModule() == null ? "其他" : l.getModule(), 1L, Long::sum);
            actionMap.merge(l.getAction() == null ? "其他" : l.getAction(), 1L, Long::sum);
        }
        List<Map<String, Object>> modules = moduleMap.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue(), a.getValue()))
                .limit(10)
                .map(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("name", e.getKey());
                    m.put("count", e.getValue());
                    return m;
                }).toList();
        List<Map<String, Object>> actions = actionMap.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue(), a.getValue()))
                .limit(10)
                .map(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("name", e.getKey());
                    m.put("count", e.getValue());
                    return m;
                }).toList();
        out.put("operationModules", modules);
        out.put("operationActions", actions);

        // 最近操作日志（异常与操作）
        List<Map<String, Object>> recentLogs = new ArrayList<>();
        for (OperationLog l : logs.stream().limit(15).toList()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("operator", l.getOperatorName() == null ? l.getOperator() : l.getOperatorName());
            m.put("module", l.getModule());
            m.put("action", l.getAction());
            m.put("path", l.getPath());
            m.put("ip", l.getIp());
            m.put("success", l.getSuccess());
            m.put("status", l.getStatus());
            m.put("errorMsg", l.getErrorMsg());
            m.put("createdAt", l.getCreatedAt());
            recentLogs.add(m);
        }
        out.put("recentLogs", recentLogs);

        // ============ 用户登录/活跃 ============
        List<Map<String, Object>> userActivity = new ArrayList<>();
        for (AdminUser u : adminUsers) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("username", u.getUsername());
            m.put("realName", u.getRealName());
            m.put("role", u.getRole());
            m.put("enabled", u.getEnabled());
            m.put("lastLoginAt", u.getLastLoginAt());
            userActivity.add(m);
        }
        out.put("userActivity", userActivity);

        // 登录日志统计（从操作日志里按 action/module 含“登录”的计数）
        long loginCount = logs.stream().filter(l -> (l.getAction() != null && l.getAction().contains("登录"))
                || (l.getPath() != null && l.getPath().contains("login"))).count();
        long loginFailed = logs.stream().filter(l -> Boolean.FALSE.equals(l.getSuccess())
                && ((l.getAction() != null && l.getAction().contains("登录"))
                || (l.getPath() != null && l.getPath().contains("login")))).count();
        Map<String, Object> loginStats = new LinkedHashMap<>();
        loginStats.put("total", loginCount);
        loginStats.put("failed", loginFailed);
        out.put("loginStats", loginStats);

        // ============ 异常监控 ============
        long errorLogs = logs.stream().filter(l -> Boolean.FALSE.equals(l.getSuccess())).count();
        long aiErrors = usages.stream().filter(u -> Boolean.FALSE.equals(u.getSuccess())).count();
        long runFailed = runs.stream().filter(r -> Boolean.FALSE.equals(r.getSuccess())).count();
        Map<String, Object> errors = new LinkedHashMap<>();
        errors.put("logErrors", errorLogs);
        errors.put("aiErrors", aiErrors);
        errors.put("runFailed", runFailed);
        List<Map<String, Object>> errorItems = new ArrayList<>();
        for (OperationLog l : logs.stream().filter(x -> Boolean.FALSE.equals(x.getSuccess())).limit(10).toList()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("type", "操作异常");
            m.put("operator", l.getOperatorName() == null ? l.getOperator() : l.getOperatorName());
            m.put("path", l.getPath());
            m.put("errorMsg", l.getErrorMsg());
            m.put("createdAt", l.getCreatedAt());
            errorItems.add(m);
        }
        for (AiRun r : runs.stream().filter(x -> Boolean.FALSE.equals(x.getSuccess())).limit(10).toList()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("type", "AI 运行失败");
            m.put("operator", r.getUsername());
            m.put("path", "run/" + r.getId());
            m.put("errorMsg", r.getError());
            m.put("createdAt", r.getCreatedAt());
            errorItems.add(m);
        }
        errors.put("items", errorItems);
        out.put("errors", errors);

        // ============ 内容与知识库 ============
        Map<String, Long> docStatus = new LinkedHashMap<>();
        for (KnowledgeDoc doc : docs) {
            docStatus.merge(doc.getStatus() == null ? "UNKNOWN" : doc.getStatus(), 1L, Long::sum);
        }
        List<Map<String, Object>> docStatusList = docStatus.entrySet().stream()
                .map(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("name", e.getKey());
                    m.put("count", e.getValue());
                    return m;
                }).toList();
        out.put("docStatus", docStatusList);

        long published = articles.stream().filter(a -> "PUBLISHED".equals(a.getStatus())).count();
        long draft = articles.stream().filter(a -> "DRAFT".equals(a.getStatus())).count();
        Map<String, Object> contentStats = new LinkedHashMap<>();
        contentStats.put("articles", articles.size());
        contentStats.put("published", published);
        contentStats.put("draft", draft);
        contentStats.put("docs", docs.size());
        contentStats.put("chunks", docs.stream().mapToLong(dd -> dd.getChunkCount() == null ? 0 : dd.getChunkCount()).sum());
        contentStats.put("chars", docs.stream().mapToLong(dd -> dd.getCharCount() == null ? 0 : dd.getCharCount()).sum());
        out.put("contentStats", contentStats);

        // ============ 反馈 ============
        Map<String, Long> fbStatus = new LinkedHashMap<>();
        for (AiFeedback f : feedbacks) {
            fbStatus.merge(f.getStatus() == null ? "UNKNOWN" : f.getStatus(), 1L, Long::sum);
        }
        List<Map<String, Object>> feedbackStatus = fbStatus.entrySet().stream()
                .map(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("name", e.getKey());
                    m.put("count", e.getValue());
                    return m;
                }).toList();
        out.put("feedbackStatus", feedbackStatus);
        long up = feedbacks.stream().filter(f -> f.getRating() != null && f.getRating() == 1).count();
        long down = feedbacks.stream().filter(f -> f.getRating() != null && f.getRating() == 0).count();
        Map<String, Object> feedbackStats = new LinkedHashMap<>();
        feedbackStats.put("total", feedbacks.size());
        feedbackStats.put("up", up);
        feedbackStats.put("down", down);
        out.put("feedbackStats", feedbackStats);

        // ============ 会话列表 ============
        List<Map<String, Object>> sessionList = new ArrayList<>();
        for (ChatSession s : sessions) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", s.getId());
            m.put("title", s.getTitle());
            m.put("visitorId", s.getVisitorId());
            m.put("updatedAt", s.getUpdatedAt());
            m.put("updateTime", s.getUpdateTime());
            sessionList.add(m);
        }
        out.put("sessions", sessionList);

        // ============ 失败模块排行（异常聚焦）============
        Map<String, Long> errorModule = new LinkedHashMap<>();
        for (OperationLog l : logs) {
            if (!Boolean.FALSE.equals(l.getSuccess())) continue;
            errorModule.merge(l.getModule() == null ? "其他" : l.getModule(), 1L, Long::sum);
        }
        List<Map<String, Object>> errorModules = errorModule.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue(), a.getValue()))
                .limit(8)
                .map(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("name", e.getKey());
                    m.put("count", e.getValue());
                    return m;
                }).toList();
        out.put("errorModules", errorModules);

        // ============ 最近登录记录 ============
        List<Map<String, Object>> recentLogins = new ArrayList<>();
        for (OperationLog l : logs) {
            boolean isLogin = (l.getPath() != null && l.getPath().contains("login"))
                    || (l.getAction() != null && l.getAction().contains("登录"));
            if (!isLogin) continue;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("operator", l.getOperatorName() == null ? l.getOperator() : l.getOperatorName());
            m.put("ip", l.getIp());
            m.put("success", l.getSuccess());
            m.put("createdAt", l.getCreatedAt());
            recentLogins.add(m);
            if (recentLogins.size() >= 8) break;
        }
        out.put("recentLogins", recentLogins);

        // ============ API 路径 TOP ============
        Map<String, Long> pathMap = new LinkedHashMap<>();
        for (OperationLog l : logs) {
            if (l.getPath() == null) continue;
            String p = l.getPath();
            // 合并为一级资源：/api/knowledge/upload -> /api/knowledge
            String key = p;
            String[] seg = p.split("/");
            if (seg.length >= 3) key = "/" + seg[1] + "/" + seg[2];
            pathMap.merge(key, 1L, Long::sum);
        }
        List<Map<String, Object>> topPaths = pathMap.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue(), a.getValue()))
                .limit(8)
                .map(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("path", e.getKey());
                    m.put("count", e.getValue());
                    return m;
                }).toList();
        out.put("topPaths", topPaths);

        // ============ 文档解析进度 ============
        long docReady = docs.stream().filter(dd -> "READY".equals(dd.getStatus())).count();
        long docProcessing = docs.stream().filter(dd -> "PROCESSING".equals(dd.getStatus()) || "PENDING".equals(dd.getStatus())).count();
        long docFailed = docs.stream().filter(dd -> "FAILED".equals(dd.getStatus()) || "ERROR".equals(dd.getStatus())).count();
        Map<String, Object> docProgress = new LinkedHashMap<>();
        docProgress.put("ready", docReady);
        docProgress.put("processing", docProcessing);
        docProgress.put("failed", docFailed);
        docProgress.put("total", docs.size());
        out.put("docProgress", docProgress);

        return out;
    }
}
