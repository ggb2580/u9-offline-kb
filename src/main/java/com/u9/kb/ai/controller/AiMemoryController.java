package com.u9.kb.ai.controller;

import com.u9.kb.ai.entity.AiMemory;
import com.u9.kb.ai.service.AiMemoryService;
import com.u9.kb.auth.service.TokenService;
import com.u9.kb.common.Result;
import com.u9.kb.security.PrincipalResolver;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ai/memories")
public class AiMemoryController {

    private final AiMemoryService memoryService;
    private final TokenService tokenService;

    public AiMemoryController(AiMemoryService memoryService, TokenService tokenService) {
        this.memoryService = memoryService;
        this.tokenService = tokenService;
    }

    @GetMapping
    public Result<List<AiMemory>> list(@RequestParam(required = false) String keyword,
                                       HttpServletRequest request) {
        String principal = PrincipalResolver.fromRequest(request, tokenService);
        if (principal == null) return Result.fail(401, "未登录");
        return Result.ok(memoryService.list(principal, keyword));
    }

    @PostMapping
    public Result<AiMemory> remember(@RequestBody Map<String, String> body,
                                     HttpServletRequest request) {
        String principal = PrincipalResolver.fromRequest(request, tokenService);
        if (principal == null) return Result.fail(401, "未登录");
        AiMemory m = memoryService.remember(principal, body.get("kind"),
                body.get("title"), body.get("content"));
        return m == null ? Result.fail(400, "保存失败：缺少用户身份") : Result.ok(m);
    }

    @DeleteMapping("/{id}")
    public Result<Boolean> forget(@PathVariable String id, HttpServletRequest request) {
        String principal = PrincipalResolver.fromRequest(request, tokenService);
        if (principal == null) return Result.fail(401, "未登录");
        return Result.ok(memoryService.forget(id, principal));
    }
}
