package com.u9.kb.agent.mcp;

import com.u9.kb.agent.mcp.McpServerManager;
import com.u9.kb.common.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * MCP 管理接口：查看状态 / 预设列表 / 重连。
 */
@RestController
@RequestMapping("/api/ai/mcp")
public class McpController {

    private final McpServerManager manager;

    public McpController(McpServerManager manager) {
        this.manager = manager;
    }

    @GetMapping("/status")
    public Result<Map<String, Object>> status() {
        return Result.ok(Map.of(
                "servers", manager.status(),
                "tools", manager.tools().size(),
                "serverNames", manager.serverNames()
        ));
    }

    @GetMapping("/presets")
    public Result<List<Map<String, Object>>> presets() {
        return Result.ok(McpServerManager.presets());
    }

    @PostMapping("/reconnect")
    public Result<Map<String, Object>> reconnect() {
        manager.connectAll();
        return Result.ok(Map.of(
                "servers", manager.status(),
                "tools", manager.tools().size()
        ));
    }
}
