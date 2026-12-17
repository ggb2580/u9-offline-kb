package com.u9.kb.ai.controller;

import com.u9.kb.ai.entity.AiScheduledTask;
import com.u9.kb.ai.service.AiScheduledTaskService;
import com.u9.kb.common.Result;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ai/scheduled-tasks")
public class AiScheduledTaskController {

    private final AiScheduledTaskService service;

    public AiScheduledTaskController(AiScheduledTaskService service) {
        this.service = service;
    }

    @GetMapping
    public Result<List<AiScheduledTask>> list(@RequestParam(required = false) String principal) {
        return Result.ok(service.list(principal));
    }

    @PostMapping
    public Result<AiScheduledTask> create(@RequestBody AiScheduledTask task) {
        return Result.ok(service.create(task));
    }

    @PostMapping("/{id}/toggle")
    public Result<AiScheduledTask> toggle(@PathVariable String id, @RequestParam boolean enabled) {
        AiScheduledTask t = service.setEnabled(id, enabled);
        return t == null ? Result.fail(404, "任务不存在") : Result.ok(t);
    }

    @DeleteMapping("/{id}")
    public Result<Boolean> delete(@PathVariable String id, @RequestParam(required = false) String principal) {
        return Result.ok(service.delete(id, principal));
    }
}
