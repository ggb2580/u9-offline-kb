package com.u9.kb.ai.controller;

import com.u9.kb.ai.entity.AiScheduledTask;
import com.u9.kb.ai.service.AiScheduledTaskService;
import com.u9.kb.auth.service.TokenService;
import com.u9.kb.common.Result;
import com.u9.kb.security.PrincipalResolver;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/ai/scheduled-tasks")
public class AiScheduledTaskController {

    private final AiScheduledTaskService service;
    private final TokenService tokenService;

    public AiScheduledTaskController(AiScheduledTaskService service, TokenService tokenService) {
        this.service = service;
        this.tokenService = tokenService;
    }

    @GetMapping
    public Result<List<AiScheduledTask>> list(HttpServletRequest request) {
        String principal = PrincipalResolver.fromRequest(request, tokenService);
        return Result.ok(service.list(principal));
    }

    @PostMapping
    public Result<AiScheduledTask> create(@RequestBody AiScheduledTask task, HttpServletRequest request) {
        String principal = PrincipalResolver.fromRequest(request, tokenService);
        if (principal == null) return Result.fail(401, "未登录");
        task.setPrincipal(principal);
        return Result.ok(service.create(task));
    }

    @PostMapping("/{id}/toggle")
    public Result<AiScheduledTask> toggle(@PathVariable String id, @RequestParam boolean enabled) {
        AiScheduledTask t = service.setEnabled(id, enabled);
        return t == null ? Result.fail(404, "任务不存在") : Result.ok(t);
    }

    @DeleteMapping("/{id}")
    public Result<Boolean> delete(@PathVariable String id, HttpServletRequest request) {
        String principal = PrincipalResolver.fromRequest(request, tokenService);
        return Result.ok(service.delete(id, principal));
    }
}
