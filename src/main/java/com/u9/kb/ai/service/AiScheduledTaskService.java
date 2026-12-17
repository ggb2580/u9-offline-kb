package com.u9.kb.ai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.u9.kb.ai.entity.AiScheduledTask;
import com.u9.kb.ai.mapper.AiScheduledTaskMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 定时 Agent 任务调度服务。
 * 每隔一段时间扫描到期任务并交给 Agent 执行。
 */
@Service
public class AiScheduledTaskService {

    private static final Logger log = LoggerFactory.getLogger(AiScheduledTaskService.class);

    private final AiScheduledTaskMapper mapper;
    private final AgentInvokeService agentInvokeService;

    public AiScheduledTaskService(AiScheduledTaskMapper mapper, AgentInvokeService agentInvokeService) {
        this.mapper = mapper;
        this.agentInvokeService = agentInvokeService;
    }

    public AiScheduledTask create(AiScheduledTask task) {
        task.setId("st_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16));
        if (task.getEnabled() == null) task.setEnabled(1);
        if (task.getFrequency() == null || task.getFrequency().isBlank()) task.setFrequency("DAILY");
        task.setCreatedAt(LocalDateTime.now());
        task.setUpdatedAt(LocalDateTime.now());
        task.setNextRunAt(computeNextRun(task, LocalDateTime.now()));
        mapper.insert(task);
        return task;
    }

    public List<AiScheduledTask> list(String principal) {
        LambdaQueryWrapper<AiScheduledTask> q = new LambdaQueryWrapper<>();
        if (principal != null && !principal.isBlank()) q.eq(AiScheduledTask::getPrincipal, principal);
        return mapper.selectList(q.orderByDesc(AiScheduledTask::getCreatedAt));
    }

    public AiScheduledTask get(String id) {
        return mapper.selectById(id);
    }

    public boolean delete(String id, String principal) {
        AiScheduledTask t = mapper.selectById(id);
        if (t == null) return false;
        if (principal != null && !principal.isBlank() && !principal.equals(t.getPrincipal())) return false;
        mapper.deleteById(id);
        return true;
    }

    public AiScheduledTask setEnabled(String id, boolean enabled) {
        AiScheduledTask t = mapper.selectById(id);
        if (t == null) return null;
        t.setEnabled(enabled ? 1 : 0);
        if (enabled) t.setNextRunAt(computeNextRun(t, LocalDateTime.now()));
        t.setUpdatedAt(LocalDateTime.now());
        mapper.updateById(t);
        return t;
    }

    /** 每分钟扫描一次到期任务 */
    @Scheduled(fixedDelay = 60_000L, initialDelay = 30_000L)
    public void tick() {
        try {
            LocalDateTime now = LocalDateTime.now();
            List<AiScheduledTask> due = mapper.selectList(new LambdaQueryWrapper<AiScheduledTask>()
                    .eq(AiScheduledTask::getEnabled, 1)
                    .isNotNull(AiScheduledTask::getNextRunAt)
                    .le(AiScheduledTask::getNextRunAt, now));
            for (AiScheduledTask t : due) {
                runTask(t);
            }
        } catch (Exception e) {
            log.warn("scheduled task tick failed: {}", e.getMessage());
        }
    }

    private void runTask(AiScheduledTask t) {
        try {
            String result = agentInvokeService.invoke(t.getPrompt(), t.getPrincipal());
            t.setLastRunAt(LocalDateTime.now());
            t.setLastStatus("SUCCESS");
            t.setLastResult(abbreviate(result, 4000));
            t.setNextRunAt(computeNextRun(t, LocalDateTime.now()));
            t.setUpdatedAt(LocalDateTime.now());
            mapper.updateById(t);
        } catch (Exception e) {
            t.setLastRunAt(LocalDateTime.now());
            t.setLastStatus("FAILED");
            t.setLastResult(abbreviate("执行失败：" + e.getMessage(), 2000));
            t.setNextRunAt(computeNextRun(t, LocalDateTime.now()));
            t.setUpdatedAt(LocalDateTime.now());
            mapper.updateById(t);
        }
    }

    private LocalDateTime computeNextRun(AiScheduledTask t, LocalDateTime from) {
        String freq = t.getFrequency() == null ? "DAILY" : t.getFrequency().toUpperCase();
        String rt = t.getRunTime() == null ? "09:00" : t.getRunTime();
        int hour = 9, minute = 0;
        try {
            String[] parts = rt.split(":");
            hour = Math.max(0, Math.min(23, Integer.parseInt(parts[0].trim())));
            if (parts.length > 1) minute = Math.max(0, Math.min(59, Integer.parseInt(parts[1].trim())));
        } catch (Exception ignore) {
        }
        switch (freq) {
            case "HOURLY": {
                LocalDateTime base = from.plusHours(1).withMinute(minute).withSecond(0).withNano(0);
                return base;
            }
            case "WEEKLY": {
                int dow = t.getDayOfWeek() == null ? 1 : Math.max(1, Math.min(7, t.getDayOfWeek()));
                LocalDateTime base = from.withHour(hour).withMinute(minute).withSecond(0).withNano(0);
                int delta = (dow - base.getDayOfWeek().getValue() + 7) % 7;
                if (delta == 0 && !base.isAfter(from)) delta = 7;
                return base.plusDays(delta);
            }
            case "ONCE": {
                return from.withHour(hour).withMinute(minute).withSecond(0).withNano(0);
            }
            case "DAILY":
            default: {
                LocalDateTime base = from.withHour(hour).withMinute(minute).withSecond(0).withNano(0);
                if (!base.isAfter(from)) base = base.plusDays(1);
                return base;
            }
        }
    }

    private String abbreviate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }
}
