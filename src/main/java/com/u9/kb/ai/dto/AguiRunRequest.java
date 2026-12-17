package com.u9.kb.ai.dto;

import java.util.List;
import java.util.Map;

public class AguiRunRequest {

    private List<Map<String, String>> messages;

    private String threadId;

    private String sessionId;

    private String principal;

    public String getPrincipal() {
        return principal;
    }

    public void setPrincipal(String principal) {
        this.principal = principal;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public List<Map<String, String>> getMessages() {
        return messages;
    }

    public void setMessages(List<Map<String, String>> messages) {
        this.messages = messages;
    }

    public String getThreadId() {
        return threadId;
    }

    public void setThreadId(String threadId) {
        this.threadId = threadId;
    }

    /** 用户已批准的审批单 ID（用于在审批通过后重放被拦截的高风险工具调用） */
    private String approvedApprovalId;

    public String getApprovedApprovalId() { return approvedApprovalId; }
    public void setApprovedApprovalId(String approvedApprovalId) { this.approvedApprovalId = approvedApprovalId; }
}
