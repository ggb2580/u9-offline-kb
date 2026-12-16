package com.u9.kb.system.controller;

import com.u9.kb.common.Result;
import com.u9.kb.rag.retrieval.HybridRetrievalService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/health")
public class HealthController {

    private final HybridRetrievalService retrievalService;

    public HealthController(HybridRetrievalService retrievalService) {
        this.retrievalService = retrievalService;
    }

    @GetMapping
    public Result<Map<String, Object>> health() {
        return Result.ok(Map.of(
                "status", "UP",
                "service", "u9-offline-kb",
                "java", System.getProperty("java.version")
        ));
    }

    @GetMapping("/rag")
    public Result<Map<String, Object>> ragMetrics() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("vectorParseFailures", retrievalService.getVectorParseFailures());
        m.put("vectorDimMismatches", retrievalService.getVectorDimMismatches());
        return Result.ok(m);
    }
}
