package com.u9.kb.ai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.u9.kb.ai.entity.AiEvalCase;
import com.u9.kb.ai.entity.AiEvalResult;
import com.u9.kb.ai.mapper.AiEvalCaseMapper;
import com.u9.kb.ai.mapper.AiEvalResultMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Agent 评测服务：批量运行评测用例，统计通过率。
 */
@Service
public class AiEvalService {

    private final AiEvalCaseMapper caseMapper;
    private final AiEvalResultMapper resultMapper;
    private final AgentInvokeService agentInvokeService;

    public AiEvalService(AiEvalCaseMapper caseMapper, AiEvalResultMapper resultMapper,
                         AgentInvokeService agentInvokeService) {
        this.caseMapper = caseMapper;
        this.resultMapper = resultMapper;
        this.agentInvokeService = agentInvokeService;
    }

    public List<AiEvalCase> listCases() {
        return caseMapper.selectList(new LambdaQueryWrapper<AiEvalCase>().orderByDesc(AiEvalCase::getCreatedAt));
    }

    public AiEvalCase saveCase(AiEvalCase c) {
        if (c.getId() == null || c.getId().isBlank()) {
            c.setId("ec_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14));
            if (c.getEnabled() == null) c.setEnabled(1);
            c.setCreatedAt(LocalDateTime.now());
            c.setUpdatedAt(LocalDateTime.now());
            caseMapper.insert(c);
        } else {
            c.setUpdatedAt(LocalDateTime.now());
            caseMapper.updateById(c);
        }
        return c;
    }

    public boolean deleteCase(String id) {
        return caseMapper.deleteById(id) > 0;
    }

    public List<AiEvalResult> runAll(String principal) {
        List<AiEvalCase> cases = caseMapper.selectList(new LambdaQueryWrapper<AiEvalCase>()
                .eq(AiEvalCase::getEnabled, 1));
        String batchId = "batch_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        List<AiEvalResult> results = new ArrayList<>();
        for (AiEvalCase c : cases) {
            results.add(runOne(c, batchId, principal));
        }
        return results;
    }

    public List<AiEvalResult> runBatch(List<String> caseIds, String principal) {
        String batchId = "batch_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        List<AiEvalResult> results = new ArrayList<>();
        for (String id : caseIds) {
            AiEvalCase c = caseMapper.selectById(id);
            if (c != null) results.add(runOne(c, batchId, principal));
        }
        return results;
    }

    private AiEvalResult runOne(AiEvalCase c, String batchId, String principal) {
        AiEvalResult r = new AiEvalResult();
        r.setBatchId(batchId);
        r.setCaseId(c.getId());
        r.setCaseName(c.getName());
        r.setQuestion(c.getQuestion());
        long start = System.currentTimeMillis();
        String answer;
        java.util.List<String> toolsUsed = new java.util.ArrayList<>();
        try {
            AgentInvokeService.InvokeResult ir = agentInvokeService.invokeWithTools(c.getQuestion(), principal);
            answer = ir.answer;
            if (ir.toolsUsed != null) toolsUsed.addAll(ir.toolsUsed);
        } catch (Exception e) {
            answer = "评测执行失败：" + e.getMessage();
        }
        r.setToolsUsed(String.join(",", toolsUsed));
        long elapsed = System.currentTimeMillis() - start;
        r.setAnswer(answer);
        r.setElapsedMs(elapsed);

        Set<String> hits = new LinkedHashSet<>();
        Set<String> misses = new LinkedHashSet<>();
        if (c.getExpectedKeywords() != null && !c.getExpectedKeywords().isBlank()) {
            for (String kw : c.getExpectedKeywords().split(",")) {
                String k = kw.trim();
                if (k.isEmpty()) continue;
                if (answer != null && answer.contains(k)) hits.add(k);
                else misses.add(k);
            }
        }
        r.setHitKeywords(String.join(",", hits));
        r.setMissKeywords(String.join(",", misses));
        boolean passed = misses.isEmpty();
        if (c.getForbiddenKeywords() != null && !c.getForbiddenKeywords().isBlank()) {
            for (String kw : c.getForbiddenKeywords().split(",")) {
                String k = kw.trim();
                if (!k.isEmpty() && answer != null && answer.contains(k)) passed = false;
            }
        }
        if (c.getExpectedTool() != null && !c.getExpectedTool().isBlank()) {
            boolean toolMatched = toolsUsed.stream().anyMatch(t -> t.contains(c.getExpectedTool().trim()));
            r.setToolMatched(toolMatched);
            if (!toolMatched) passed = false;
        }
        r.setPassed(passed);
        r.setCreatedAt(LocalDateTime.now());
        resultMapper.insert(r);
        return r;
    }

    public List<AiEvalResult> results(String batchId) {
        LambdaQueryWrapper<AiEvalResult> q = new LambdaQueryWrapper<>();
        if (batchId != null && !batchId.isBlank()) q.eq(AiEvalResult::getBatchId, batchId);
        return resultMapper.selectList(q.orderByDesc(AiEvalResult::getCreatedAt));
    }

    public Map<String, Object> summary(String batchId) {
        List<AiEvalResult> list = results(batchId);
        long passed = list.stream().filter(r -> Boolean.TRUE.equals(r.getPassed())).count();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("batchId", batchId);
        out.put("total", list.size());
        out.put("passed", passed);
        out.put("failed", list.size() - passed);
        out.put("passRate", list.isEmpty() ? 0 : Math.round(passed * 1000.0 / list.size()) / 10.0);
        return out;
    }
}
