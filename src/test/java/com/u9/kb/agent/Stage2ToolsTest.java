package com.u9.kb.agent;

import com.u9.kb.agent.tool.TerminalExecTool;
import com.u9.kb.agent.tool.WebFetchTool;
import com.u9.kb.ai.service.AiConfigService;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class Stage2ToolsTest {

    @Test
    void terminalRejectsNonWhiteListedCommand() {
        AiConfigService cfg = mock(AiConfigService.class);
        when(cfg.get(eq("sandboxCommandAllowList"), anyString())).thenReturn("ls,cat,pwd");
        TerminalExecTool tool = new TerminalExecTool(cfg, System.getProperty("java.io.tmpdir"));
        var r = tool.execute(Map.of("command", "rm -rf /"));
        assertFalse(r.ok());
        assertTrue(r.error().contains("白名单"));
    }

    @Test
    void terminalRejectsWorkDirEscape() {
        AiConfigService cfg = mock(AiConfigService.class);
        when(cfg.get(eq("sandboxCommandAllowList"), anyString())).thenReturn("ls,cat,pwd");
        TerminalExecTool tool = new TerminalExecTool(cfg, System.getProperty("java.io.tmpdir"));
        var r = tool.execute(Map.of("command", "ls", "workDir", "../../.."));
        assertFalse(r.ok());
        assertTrue(r.error().contains("越界") || r.error().contains("不存在"));
    }

    @Test
    void terminalRequiresCommandOrScript() {
        AiConfigService cfg = mock(AiConfigService.class);
        when(cfg.get(eq("sandboxCommandAllowList"), anyString())).thenReturn("ls");
        TerminalExecTool tool = new TerminalExecTool(cfg, System.getProperty("java.io.tmpdir"));
        var r = tool.execute(Map.of());
        assertFalse(r.ok());
        assertTrue(r.error().contains("command 或 script"));
    }

    @Test
    void webFetchRejectsNonHttpUrl() {
        AiConfigService cfg = mock(AiConfigService.class);
        when(cfg.get(eq("outboundHostAllowList"), anyString())).thenReturn("");
        WebFetchTool tool = new WebFetchTool(cfg);
        var r = tool.execute(Map.of("url", "file:///etc/passwd"));
        assertFalse(r.ok());
        assertTrue(r.error().contains("http"));
    }

    @Test
    void webFetchRejectsPrivateHost() {
        AiConfigService cfg = mock(AiConfigService.class);
        when(cfg.get(eq("outboundHostAllowList"), anyString())).thenReturn("");
        WebFetchTool tool = new WebFetchTool(cfg);
        var r = tool.execute(Map.of("url", "http://127.0.0.1:8080/api"));
        assertFalse(r.ok());
        assertTrue(r.error().contains("拦截"));
    }
}
