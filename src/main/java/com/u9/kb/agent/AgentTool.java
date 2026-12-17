package com.u9.kb.agent;

import java.util.Map;

public interface AgentTool {

    String name();

    String description();

    Map<String, Object> parameters();

    default Result execute(Map<String, Object> args, ToolContext context) {
        return execute(args);
    }

    Result execute(Map<String, Object> args);

    record ToolContext(String sessionId, String principal) {}

    record Result(boolean ok, String content, String error) {
        public static Result success(String content) {
            return new Result(true, content, null);
        }

        public static Result failure(String error) {
            return new Result(false, null, error);
        }
    }
}
