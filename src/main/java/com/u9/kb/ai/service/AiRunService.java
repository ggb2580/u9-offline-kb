package com.u9.kb.ai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.u9.kb.ai.entity.AiRun;
import com.u9.kb.ai.entity.AiRunStep;
import com.u9.kb.ai.mapper.AiRunMapper;
import com.u9.kb.ai.mapper.AiRunStepMapper;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class AiRunService {

    private final AiRunMapper runMapper;
    private final AiRunStepMapper stepMapper;

    public AiRunService(AiRunMapper runMapper, AiRunStepMapper stepMapper) {
        this.runMapper = runMapper;
        this.stepMapper = stepMapper;
    }

    public AiRun createRun(String runId, String sessionId, String visitorId, String username, String role, String model) {
        AiRun run = new AiRun();
        run.setId(runId);
        run.setSessionId(sessionId);
        run.setVisitorId(visitorId);
        run.setUsername(username);
        run.setRole(role);
        run.setModel(model);
        run.setStatus("running");
        run.setPromptTokens(0);
        run.setCompletionTokens(0);
        run.setTotalTokens(0);
        run.setCost(BigDecimal.ZERO);
        run.setElapsedMs(0L);
        run.setSuccess(true);
        run.setCreatedAt(LocalDateTime.now());
        run.setUpdatedAt(LocalDateTime.now());
        runMapper.insert(run);
        return run;
    }

    public void finishRun(String runId, String model, Integer promptTokens, Integer completionTokens,
                          Integer totalTokens, java.math.BigDecimal cost, Long elapsedMs,
                          boolean success, String error) {
        AiRun run = new AiRun();
        run.setId(runId);
        run.setModel(model);
        run.setStatus(success ? "finished" : "failed");
        run.setPromptTokens(promptTokens);
        run.setCompletionTokens(completionTokens);
        run.setTotalTokens(totalTokens);
        run.setCost(cost);
        run.setElapsedMs(elapsedMs);
        run.setSuccess(success);
        run.setError(error);
        run.setUpdatedAt(LocalDateTime.now());
        runMapper.updateById(run);
    }

    public void addStep(String runId, int stepIndex, String stepType, String name,
                        String argsJson, String resultJson, boolean ok, String error) {
        AiRunStep step = new AiRunStep();
        step.setRunId(runId);
        step.setStepIndex(stepIndex);
        step.setStepType(stepType);
        step.setName(name);
        step.setArgsJson(argsJson);
        step.setResultJson(resultJson);
        step.setOk(ok);
        step.setError(error);
        step.setCreatedAt(LocalDateTime.now());
        stepMapper.insert(step);
    }

    public List<AiRunStep> listSteps(String runId) {
        return stepMapper.selectList(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<AiRunStep>()
                .eq(AiRunStep::getRunId, runId)
                .orderByAsc(AiRunStep::getStepIndex));
    }

    public AiRun getRun(String runId) {
        return runMapper.selectById(runId);
    }
}
