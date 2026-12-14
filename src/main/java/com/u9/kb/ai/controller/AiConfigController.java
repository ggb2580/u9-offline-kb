package com.u9.kb.ai.controller;

import com.u9.kb.ai.service.AiConfigService;
import com.u9.kb.common.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/ai")
public class AiConfigController {

    private final AiConfigService configService;

    public AiConfigController(AiConfigService configService) {
        this.configService = configService;
    }

    @GetMapping("/config")
    public Result<Map<String, String>> get() {
        return Result.ok(configService.getForAdmin());
    }

    @PutMapping("/config")
    public Result<Map<String, String>> update(@RequestBody Map<String, String> body) {
        configService.update(body);
        return Result.ok(configService.getForAdmin());
    }

    @GetMapping("/public")
    public Result<Map<String, String>> publicInfo() {
        return Result.ok(configService.publicInfo());
    }
}
