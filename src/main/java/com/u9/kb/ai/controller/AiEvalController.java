package com.u9.kb.ai.controller;

import com.u9.kb.ai.entity.AiEvalCase;
import com.u9.kb.ai.entity.AiEvalResult;
import com.u9.kb.ai.service.AiEvalService;
import com.u9.kb.common.Result;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ai/eval")
public class AiEvalController {

    private final AiEvalService service;

    public AiEvalController(AiEvalService service) {
        this.service = service;
    }

    @GetMapping("/cases")
    public Result<List<AiEvalCase>> cases() {
        return Result.ok(service.listCases());
    }

    @PostMapping("/cases")
    public Result<AiEvalCase> saveCase(@RequestBody AiEvalCase c) {
        return Result.ok(service.saveCase(c));
    }

    @DeleteMapping("/cases/{id}")
    public Result<Boolean> deleteCase(@PathVariable String id) {
        return Result.ok(service.deleteCase(id));
    }

    @PostMapping("/run")
    public Result<List<AiEvalResult>> run(@RequestParam(required = false) String principal) {
        return Result.ok(service.runAll(principal));
    }

    @PostMapping("/run-batch")
    public Result<List<AiEvalResult>> runBatch(@RequestBody List<String> caseIds,
                                               @RequestParam(required = false) String principal) {
        return Result.ok(service.runBatch(caseIds, principal));
    }

    @GetMapping("/results")
    public Result<List<AiEvalResult>> results(@RequestParam(required = false) String batchId) {
        return Result.ok(service.results(batchId));
    }

    @GetMapping("/summary")
    public Result<Map<String, Object>> summary(@RequestParam(required = false) String batchId) {
        return Result.ok(service.summary(batchId));
    }
}
