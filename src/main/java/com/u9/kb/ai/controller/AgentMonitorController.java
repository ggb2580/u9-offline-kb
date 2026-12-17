package com.u9.kb.ai.controller;

import com.u9.kb.ai.service.AgentMonitorService;
import com.u9.kb.common.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/ai/monitor")
public class AgentMonitorController {

    private final AgentMonitorService monitorService;

    public AgentMonitorController(AgentMonitorService monitorService) {
        this.monitorService = monitorService;
    }

    @GetMapping("/overview")
    public Result<Map<String, Object>> overview(@RequestParam(defaultValue = "7") int days) {
        return Result.ok(monitorService.overview(days));
    }
}
