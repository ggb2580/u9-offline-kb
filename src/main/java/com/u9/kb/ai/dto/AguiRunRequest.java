package com.u9.kb.ai.dto;

import java.util.List;
import java.util.Map;

public class AguiRunRequest {

    private List<Map<String, String>> messages;

    private String threadId;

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
}
