package com.u9.kb.ai.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.u9.kb.ai.entity.AiRun;
import com.u9.kb.ai.entity.AiRunStep;
import com.u9.kb.ai.mapper.AiRunMapper;
import com.u9.kb.ai.mapper.AiRunStepMapper;
import com.u9.kb.common.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Agent 运行历史：查看某次运行的模型、耗时、token、工具步骤。
 */
@RestController
@RequestMapping("/api/ai/runs")
public class AgentRunController {

    private final AiRunMapper runMapper;
    private final AiRunStepMapper stepMapper;

    public AgentRunController(AiRunMapper runMapper, AiRunStepMapper stepMapper) {
        this.runMapper = runMapper;
        this.stepMapper = stepMapper;
    }

    @GetMapping
    public Result<List<AiRun>> list(@RequestParam(required = false) String sessionId,
                                    @RequestParam(defaultValue = "20") int limit) {
        int l = Math.max(1, Math.min(100, limit));
        LambdaQueryWrapper<AiRun> q = new LambdaQueryWrapper<>();
        if (sessionId != null && !sessionId.isBlank()) q.eq(AiRun::getSessionId, sessionId);
        q.orderByDesc(AiRun::getCreatedAt).last("LIMIT " + l);
        return Result.ok(runMapper.selectList(q));
    }

    @GetMapping("/{runId}")
    public Result<Map<String, Object>> detail(@PathVariable String runId) {
        AiRun run = runMapper.selectById(runId);
        if (run == null) return Result.fail(404, "运行记录不存在");
        List<AiRunStep> steps = stepMapper.selectList(new LambdaQueryWrapper<AiRunStep>()
                .eq(AiRunStep::getRunId, runId)
                .orderByAsc(AiRunStep::getStepIndex));
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("run", run);
        data.put("steps", steps == null ? new ArrayList<>() : steps);
        return Result.ok(data);
    }
}
