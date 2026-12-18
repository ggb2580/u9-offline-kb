package com.u9.kb.ai.service;

import com.u9.kb.ai.entity.FileApproval;
import com.u9.kb.ai.mapper.FileApprovalMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class FileApprovalService {

    private final FileApprovalMapper mapper;

    public FileApprovalService(FileApprovalMapper mapper) {
        this.mapper = mapper;
    }

    public FileApproval createApproval(String runId, String toolCallId, String toolName,
                                       String op, String path, String argsJson, String operator) {
        FileApproval approval = new FileApproval();
        String id = "fa_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        approval.setId(id);
        approval.setRunId(runId);
        approval.setToolCallId(toolCallId);
        approval.setToolName(toolName);
        approval.setOp(op);
        approval.setPath(path);
        approval.setArgsJson(argsJson);
        approval.setOperator(operator);
        approval.setStatus("PENDING");
        approval.setCreatedAt(LocalDateTime.now());
        approval.setUpdatedAt(LocalDateTime.now());
        mapper.insert(approval);
        return approval;
    }

    public FileApproval getApproval(String id) {
        return mapper.selectById(id);
    }

    public List<FileApproval> listPendingApprovals(String runId) {
        return mapper.selectList(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<FileApproval>()
                .eq(FileApproval::getRunId, runId)
                .eq(FileApproval::getStatus, "PENDING"));
    }

    @Transactional
    public FileApproval approve(String id, String operator) {
        FileApproval approval = mapper.selectById(id);
        if (approval == null) {
            throw com.u9.kb.common.BizException.of(404, "审批记录不存在：" + id);
        }
        if (!"PENDING".equals(approval.getStatus())) {
            throw com.u9.kb.common.BizException.of(400, "审批记录已处理，状态为：" + approval.getStatus());
        }
        approval.setStatus("APPROVED");
        approval.setApprovedBy(operator);
        approval.setApprovedAt(LocalDateTime.now());
        approval.setUpdatedAt(LocalDateTime.now());
        mapper.updateById(approval);
        return approval;
    }

    @Transactional
    public FileApproval reject(String id, String operator, String reason) {
        FileApproval approval = mapper.selectById(id);
        if (approval == null) {
            throw com.u9.kb.common.BizException.of(404, "审批记录不存在：" + id);
        }
        if (!"PENDING".equals(approval.getStatus())) {
            throw com.u9.kb.common.BizException.of(400, "审批记录已处理，状态为：" + approval.getStatus());
        }
        approval.setStatus("REJECTED");
        approval.setApprovedBy(operator);
        approval.setRejectReason(reason);
        approval.setApprovedAt(LocalDateTime.now());
        approval.setUpdatedAt(LocalDateTime.now());
        mapper.updateById(approval);
        return approval;
    }

    public List<FileApproval> listByRun(String runId) {
        return mapper.selectList(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<FileApproval>()
                .eq(FileApproval::getRunId, runId)
                .orderByDesc(FileApproval::getCreatedAt));
    }

    /**
     * 审批单一次性消费：重放执行完成后标记为 CONSUMED，避免同一张已批准单被重复使用。
     */
    @Transactional
    public void markConsumed(String id) {
        FileApproval approval = mapper.selectById(id);
        if (approval == null) return;
        if ("APPROVED".equals(approval.getStatus())) {
            approval.setStatus("CONSUMED");
            approval.setUpdatedAt(LocalDateTime.now());
            mapper.updateById(approval);
        }
    }

    public Map<String, Object> stats() {
        List<FileApproval> all = mapper.selectList(null);
        long pending = all.stream().filter(a -> "PENDING".equals(a.getStatus())).count();
        long approved = all.stream().filter(a -> "APPROVED".equals(a.getStatus())).count();
        long rejected = all.stream().filter(a -> "REJECTED".equals(a.getStatus())).count();
        Map<String, Object> data = new java.util.LinkedHashMap<>();
        data.put("total", all.size());
        data.put("pending", pending);
        data.put("approved", approved);
        data.put("rejected", rejected);
        return data;
    }
}
