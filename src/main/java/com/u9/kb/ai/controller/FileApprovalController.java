package com.u9.kb.ai.controller;

import com.u9.kb.ai.service.FileApprovalService;
import com.u9.kb.ai.entity.FileApproval;
import com.u9.kb.common.Result;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ai/file-approvals")
public class FileApprovalController {

    private final FileApprovalService fileApprovalService;

    public FileApprovalController(FileApprovalService fileApprovalService) {
        this.fileApprovalService = fileApprovalService;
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
    public Result<FileApproval> approve(@PathVariable String id, @RequestParam String operator) {
        return Result.ok(fileApprovalService.approve(id, operator));
    }

    @PostMapping("/{id}/reject")
    public Result<FileApproval> reject(@PathVariable String id,
                                       @RequestParam String operator,
                                       @RequestParam(required = false) String reason) {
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
