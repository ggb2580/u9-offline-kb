package com.u9.kb.ai.controller;

import com.u9.kb.ai.service.FileApprovalService;
import com.u9.kb.ai.entity.FileApproval;
import com.u9.kb.auth.service.TokenService;
import com.u9.kb.common.Result;
import com.u9.kb.security.PrincipalResolver;
import com.u9.kb.auth.service.RolePolicy;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ai/file-approvals")
public class FileApprovalController {

    private final FileApprovalService fileApprovalService;
    private final TokenService tokenService;
    private final RolePolicy rolePolicy;

    public FileApprovalController(FileApprovalService fileApprovalService,
                                  TokenService tokenService,
                                  RolePolicy rolePolicy) {
        this.fileApprovalService = fileApprovalService;
        this.tokenService = tokenService;
        this.rolePolicy = rolePolicy;
    }

    @GetMapping("/pending")
    public Result<List<FileApproval>> pending(@RequestParam String runId) {
        return Result.ok(fileApprovalService.listPendingApprovals(runId));
    }

    @GetMapping("/{id}")
    public Result<FileApproval> get(@PathVariable String id) {
        return Result.ok(fileApprovalService.getApproval(id));
    }

    @PostMapping("/{id}/approve")
    public Result<FileApproval> approve(@PathVariable String id, HttpServletRequest request) {
        String token = TokenService.fromHeader(request.getHeader("Authorization"));
        if (!tokenService.isValid(token)) {
            return Result.fail(401, "未登录");
        }
        String role = tokenService.role(token);
        if (rolePolicy.level(role) < rolePolicy.level(RolePolicy.ADMIN)) {
            return Result.fail(403, "无权批准该操作");
        }
        String operator = PrincipalResolver.operator(request, tokenService);
        return Result.ok(fileApprovalService.approve(id, operator));
    }

    @PostMapping("/{id}/reject")
    public Result<FileApproval> reject(@PathVariable String id,
                                       @RequestParam(required = false) String reason,
                                       HttpServletRequest request) {
        String token = TokenService.fromHeader(request.getHeader("Authorization"));
        if (!tokenService.isValid(token)) {
            return Result.fail(401, "未登录");
        }
        String role = tokenService.role(token);
        if (rolePolicy.level(role) < rolePolicy.level(RolePolicy.ADMIN)) {
            return Result.fail(403, "无权拒绝该操作");
        }
        String operator = PrincipalResolver.operator(request, tokenService);
        return Result.ok(fileApprovalService.reject(id, operator, reason));
    }

    @GetMapping("/run/{runId}")
    public Result<List<FileApproval>> listByRun(@PathVariable String runId) {
        return Result.ok(fileApprovalService.listByRun(runId));
    }

    @GetMapping("/stats")
    public Result<Map<String, Object>> stats() {
        return Result.ok(fileApprovalService.stats());
    }
}
