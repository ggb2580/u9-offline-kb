package com.u9.kb.ai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.u9.kb.ai.entity.AiRun;
import com.u9.kb.ai.entity.AiRunStep;
import com.u9.kb.ai.entity.AiUsage;
import com.u9.kb.ai.mapper.AiRunMapper;
import com.u9.kb.ai.mapper.AiRunStepMapper;
import com.u9.kb.ai.mapper.AiUsageMapper;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

/**
 * Agent 运行监控指标聚合服务。
 */
@Service
public class AgentMonitorService {

    private final AiRunMapper runMapper;
    private final AiRunStepMapper stepMapper;
    private final AiUsageMapper usageMapper;

    public AgentMonitorService(AiRunMapper runMapper, AiRunStepMapper stepMapper, AiUsageMapper usageMapper) {
        this.runMapper = runMapper;
        this.stepMapper = stepMapper;
        this.usageMapper = usageMapper;
    }

    /**
     * 综合监控总览。
     */
    public Map<String, Object> overview(int days) {
        int d = Math.max(1, Math.min(90, days));
        LocalDateTime from = LocalDateTime.of(LocalDate.now().minusDays(d - 1L), LocalTime.MIN);
        List<AiRun> runs = runMapper.selectList(new LambdaQueryWrapper<AiRun>()
                .ge(AiRun::getCreatedAt, from)
                .orderByAsc(AiRun::getCreatedAt));
        long total = runs.size();
        long success = runs.stream().filter(r -> Boolean.TRUE.equals(r.getSuccess())).count();
        long failed = total - success;
        long toolCalls;
        long avgElapsed = total == 0 ? 0 : runs.stream().mapToLong(r -> r.getElapsedMs() == null ? 0L : r.getElapsedMs()).sum() / total;
        long sumTokens = runs.stream().mapToLong(r -> r.getTotalTokens() == null ? 0L : r.getTotalTokens()).sum();
        BigDecimal sumCost = runs.stream()
                .map(r -> r.getCost() == null ? BigDecimal.ZERO : r.getCost())
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // 按天趋势
        Map<LocalDate, long[]> trend = new TreeMap<>();
        for (int i = 0; i < d; i++) {
            trend.put(LocalDate.now().minusDays(d - 1L - i), new long[]{0, 0, 0, 0});
        }
        for (AiRun r : runs) {
            if (r.getCreatedAt() == null) continue;
            LocalDate day = r.getCreatedAt().toLocalDate();
            long[] arr = trend.get(day);
            if (arr == null) continue;
            arr[0]++; // runs
            if (Boolean.TRUE.equals(r.getSuccess())) arr[1]++; else arr[2]++; // success / failed
            arr[3] += r.getTotalTokens() == null ? 0 : r.getTotalTokens();
        }
        List<Map<String, Object>> daily = new ArrayList<>();
        for (Map.Entry<LocalDate, long[]> e : trend.entrySet()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("date", e.getKey().toString());
            m.put("runs", e.getValue()[0]);
            m.put("success", e.getValue()[1]);
            m.put("failed", e.getValue()[2]);
            m.put("tokens", e.getValue()[3]);
            daily.add(m);
        }

        // 工具使用统计
        List<AiRunStep> steps = stepMapper.selectList(new LambdaQueryWrapper<AiRunStep>()
                .eq(AiRunStep::getStepType, "tool")
                .ge(AiRunStep::getCreatedAt, from));
        Map<String, Long> toolUsage = new LinkedHashMap<>();
        Map<String, Long> toolFailures = new LinkedHashMap<>();
        toolCalls = steps.size();
        for (AiRunStep s : steps) {
            String name = s.getName() == null ? "unknown" : s.getName();
            toolUsage.merge(name, 1L, Long::sum);
            if (Boolean.FALSE.equals(s.getOk())) toolFailures.merge(name, 1L, Long::sum);
        }
        List<Map<String, Object>> toolStats = new ArrayList<>();
        for (Map.Entry<String, Long> e : toolUsage.entrySet()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", e.getKey());
            m.put("calls", e.getValue());
            m.put("failures", toolFailures.getOrDefault(e.getKey(), 0L));
            toolStats.add(m);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("days", d);
        out.put("totalRuns", total);
        out.put("successRuns", success);
        out.put("failedRuns", failed);
        out.put("successRate", total == 0 ? 0 : Math.round(success * 1000.0 / total) / 10.0);
        out.put("toolCalls", toolCalls);
        out.put("avgElapsedMs", avgElapsed);
        out.put("totalTokens", sumTokens);
        out.put("totalCost", sumCost);
        out.put("daily", daily);
        out.put("toolStats", toolStats);
        return out;
    }
}
