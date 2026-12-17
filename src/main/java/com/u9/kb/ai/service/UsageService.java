package com.u9.kb.ai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.u9.kb.ai.entity.AiUsage;
import com.u9.kb.ai.mapper.AiUsageMapper;
import com.u9.kb.setting.service.SecuritySettingService;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class UsageService {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("yyyy-MM");

    private static final String[][] PRICES = {
            {"deepseek-chat", "2", "8"},
            {"deepseek-reasoner", "4", "16"},
            {"glm-4-flash", "0", "0"},
            {"glm-4", "100", "100"},
            {"gpt-4o-mini", "1", "4"},
            {"gpt-4o", "20", "60"},
            {"Qwen", "4", "12"},
            {"bge-m3", "0", "0"},
            {"bge-reranker", "0", "0"}
    };

    private final AiUsageMapper mapper;
    private final SecuritySettingService settingService;
    private final AtomicLong todayTokenCounter = new AtomicLong(-1);
    private final AtomicLong todayTokenDay = new AtomicLong(-1);
    private final ExecutorService writer = new ThreadPoolExecutor(
            1, 2, 60L, TimeUnit.SECONDS, new LinkedBlockingQueue<>(2048),
            r -> {
                Thread t = new Thread(r, "ai-usage-writer");
                t.setDaemon(true);
                return t;
            },
            new ThreadPoolExecutor.CallerRunsPolicy());

    public UsageService(AiUsageMapper mapper, SecuritySettingService settingService) {
        this.mapper = mapper;
        this.settingService = settingService;
    }

    @PreDestroy
    public void shutdown() {
        writer.shutdown();
    }

    public void record(String requestId, String sessionId, String source, String model,
                       int promptTokens, int completionTokens, long elapsedMs,
                       boolean success, String error) {
        AiUsage u = new AiUsage();
        u.setRequestId(requestId);
        u.setSessionId(sessionId);
        u.setSource(source);
        u.setModel(model == null ? "" : model);
        u.setPromptTokens(promptTokens);
        u.setCompletionTokens(completionTokens);
        u.setTotalTokens(promptTokens + completionTokens);
        u.setElapsedMs(elapsedMs);
        u.setSuccess(success);
        u.setCost(calcCost(model, promptTokens, completionTokens));
        u.setError(error == null ? null : error.substring(0, Math.min(error.length(), 500)));
        u.setCreatedAt(LocalDateTime.now());
        int total = promptTokens + completionTokens;
        if (total > 0) todayTokenCounter.addAndGet(total);
        final AiUsage row = u;
        writer.execute(() -> {
            try {
                mapper.insert(row);
            } catch (Exception e) {
                org.slf4j.LoggerFactory.getLogger(UsageService.class)
                        .warn("用量记录写入失败: {}", e.getMessage());
            }
        });
    }

    private long dayKey() {
        return LocalDateTime.now().toLocalDate().toEpochDay();
    }

    private long counterSnapshot() {
        long day = dayKey();
        if (todayTokenDay.get() != day) {
            synchronized (this) {
                if (todayTokenDay.get() != day) {
                    todayTokenCounter.set(sumTokensSince(LocalDateTime.now().toLocalDate().atStartOfDay()));
                    todayTokenDay.set(day);
                }
            }
        }
        return Math.max(0, todayTokenCounter.get());
    }

    private long sumTokensSince(LocalDateTime start) {
        List<AiUsage> rows = mapper.selectList(new LambdaQueryWrapper<AiUsage>()
                .ge(AiUsage::getCreatedAt, start));
        long total = 0;
        for (AiUsage u : rows) total += u.getTotalTokens() == null ? 0 : u.getTotalTokens();
        return total;
    }

    public boolean tryReserveDailyTokens(int estimate) {
        long limit = parseLong(settingService.get("dailyTokenLimit", "0"));
        if (limit <= 0) return true;
        counterSnapshot();
        while (true) {
            long current = todayTokenCounter.get();
            if (current + estimate > limit) return false;
            if (todayTokenCounter.compareAndSet(current, current + estimate)) return true;
        }
    }

    public boolean budgetExceeded() {
        double budget = parseDouble(settingService.get("monthlyBudget", "0"));
        if (budget <= 0) return false;
        return monthCost().compareTo(BigDecimal.valueOf(budget)) >= 0;
    }

    public BigDecimal monthCost() {
        LocalDateTime start = LocalDateTime.now().withDayOfMonth(1).toLocalDate().atStartOfDay();
        List<AiUsage> rows = mapper.selectList(new LambdaQueryWrapper<AiUsage>()
                .ge(AiUsage::getCreatedAt, start));
        BigDecimal total = BigDecimal.ZERO;
        for (AiUsage u : rows) total = total.add(u.getCost() == null ? BigDecimal.ZERO : u.getCost());
        return total;
    }

    private static long parseLong(String s) {
        try { return s == null ? 0 : Long.parseLong(s.trim()); } catch (Exception e) { return 0; }
    }

    private static double parseDouble(String s) {
        try { return s == null ? 0 : Double.parseDouble(s.trim()); } catch (Exception e) { return 0; }
    }

    private BigDecimal calcCost(String model, int prompt, int completion) {
        if (model == null) return BigDecimal.ZERO;
        String inPrice = null;
        String outPrice = null;
        for (String[] p : PRICES) {
            if (model.toLowerCase().contains(p[0].toLowerCase())) {
                inPrice = settingService.get("price." + p[0] + ".in", p[1]);
                outPrice = settingService.get("price." + p[0] + ".out", p[2]);
                break;
            }
        }
        if (inPrice == null) return BigDecimal.ZERO;
        try {
            BigDecimal in = new BigDecimal(inPrice).multiply(BigDecimal.valueOf(prompt));
            BigDecimal out = new BigDecimal(outPrice).multiply(BigDecimal.valueOf(completion));
            return in.add(out).divide(BigDecimal.valueOf(1_000_000), 6, RoundingMode.HALF_UP);
        } catch (Exception e) {
            return BigDecimal.ZERO;
        }
    }

    public long todayTokens() {
        return counterSnapshot();
    }

    public Map<String, Object> stats() {
        List<AiUsage> all = mapper.selectList(new LambdaQueryWrapper<AiUsage>()
                .ge(AiUsage::getCreatedAt, LocalDateTime.now().minusDays(30)));
        String today = LocalDateTime.now().format(DAY);
        String month = LocalDateTime.now().format(MONTH);

        long todayTokens = 0, monthTokens = 0, todayCalls = 0, monthCalls = 0, errors = 0;
        BigDecimal todayCost = BigDecimal.ZERO, monthCost = BigDecimal.ZERO;
        Map<String, long[]> byModel = new LinkedHashMap<>();
        Map<String, long[]> bySource = new LinkedHashMap<>();
        Map<String, long[]> byDay = new LinkedHashMap<>();

        for (AiUsage u : all) {
            long tokens = u.getTotalTokens() == null ? 0 : u.getTotalTokens();
            BigDecimal cost = u.getCost() == null ? BigDecimal.ZERO : u.getCost();
            String d = u.getCreatedAt() == null ? "" : u.getCreatedAt().format(DAY);
            String m = u.getCreatedAt() == null ? "" : u.getCreatedAt().format(MONTH);
            if (today.equals(d)) {
                todayTokens += tokens;
                todayCalls++;
                todayCost = todayCost.add(cost);
            }
            if (month.equals(m)) {
                monthTokens += tokens;
                monthCalls++;
                monthCost = monthCost.add(cost);
            }
            if (Boolean.FALSE.equals(u.getSuccess())) errors++;
            accumulate(byModel, u.getModel() == null ? "unknown" : u.getModel(), tokens, cost);
            accumulate(bySource, u.getSource() == null ? "unknown" : u.getSource(), tokens, cost);
            accumulate(byDay, d, tokens, cost);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("todayTokens", todayTokens);
        result.put("todayCalls", todayCalls);
        result.put("todayCost", todayCost.setScale(4, RoundingMode.HALF_UP).toPlainString());
        result.put("monthTokens", monthTokens);
        result.put("monthCalls", monthCalls);
        result.put("monthCost", monthCost.setScale(4, RoundingMode.HALF_UP).toPlainString());
        result.put("errors", errors);
        result.put("byModel", detailList(byModel));
        result.put("bySource", detailList(bySource));
        result.put("byDay", detailList(byDay));
        String budgetRaw = settingService.get("monthlyBudget", "0");
        result.put("budget", budgetRaw);
        double budget = parseDouble(budgetRaw);
        BigDecimal used = monthCost();
        int alertPercent = (int) parseLong(settingService.get("budgetAlertPercent", "80"));
        boolean overBudget = budget > 0 && used.compareTo(BigDecimal.valueOf(budget)) >= 0;
        boolean budgetAlert = budget > 0 && !overBudget
                && used.compareTo(BigDecimal.valueOf(budget).multiply(BigDecimal.valueOf(alertPercent)).divide(BigDecimal.valueOf(100))) >= 0;
        result.put("monthCost", used.setScale(4, RoundingMode.HALF_UP).toPlainString());
        result.put("budgetAlertPercent", alertPercent);
        result.put("budgetAlert", budgetAlert);
        result.put("overBudget", overBudget);
        return result;
    }

    private void accumulate(Map<String, long[]> map, String key, long tokens, BigDecimal cost) {
        long[] v = map.computeIfAbsent(key, k -> new long[]{0, 0});
        v[0] += tokens;
        v[1] += cost.multiply(BigDecimal.valueOf(1_000_000)).longValue();
    }

    private List<Map<String, Object>> detailList(Map<String, long[]> map) {
        List<Map<String, Object>> out = new ArrayList<>();
        map.forEach((k, v) -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("name", k);
            row.put("tokens", v[0]);
            row.put("cost", BigDecimal.valueOf(v[1]).divide(BigDecimal.valueOf(1_000_000), 4, RoundingMode.HALF_UP).toPlainString());
            out.add(row);
        });
        return out;
    }
}
