package com.u9.kb.ai.controller;

import com.u9.kb.ai.entity.AiMemory;
import com.u9.kb.ai.service.AiMemoryService;
import com.u9.kb.common.Result;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ai/memories")
public class AiMemoryController {

    private final AiMemoryService memoryService;

    public AiMemoryController(AiMemoryService memoryService) {
        this.memoryService = memoryService;
    }

    @GetMapping
    public Result<List<AiMemory>> list(@RequestParam String principal,
                                       @RequestParam(required = false) String keyword) {
        return Result.ok(memoryService.list(principal, keyword));
    }

    @PostMapping
    public Result<AiMemory> remember(@RequestBody Map<String, String> body) {
        AiMemory m = memoryService.remember(body.get("principal"), body.get("kind"),
                body.get("title"), body.get("content"));
        return m == null ? Result.fail(400, "保存失败：缺少用户身份") : Result.ok(m);
    }

    @DeleteMapping("/{id}")
    public Result<Boolean> forget(@PathVariable String id, @RequestParam(required = false) String principal) {
        return Result.ok(memoryService.forget(id, principal));
    }
}
