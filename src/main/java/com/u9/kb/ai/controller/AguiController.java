package com.u9.kb.ai.controller;

import com.u9.kb.ai.dto.AguiRunRequest;
import com.u9.kb.ai.service.AguiService;
import com.u9.kb.auth.service.TokenService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/agui")
public class AguiController {

    private final AguiService aguiService;
    private final TokenService tokenService;

    public AguiController(AguiService aguiService, TokenService tokenService) {
        this.aguiService = aguiService;
        this.tokenService = tokenService;
    }

    @PostMapping(value = "/run", produces = "text/event-stream;charset=UTF-8")
    public SseEmitter run(@RequestBody(required = false) AguiRunRequest request,
                          HttpServletRequest httpRequest) {
        AguiRunRequest req = request == null ? new AguiRunRequest() : request;
        // principal 一律由服务端根据登录身份派生，忽略客户端传入值，防止租户越权。
        String token = TokenService.fromHeader(httpRequest.getHeader("Authorization"));
        String role = tokenService.isValid(token) ? tokenService.role(token) : null;
        req.setPrincipal(role == null || role.isBlank() ? null : "admin:" + role);
        return aguiService.run(req);
    }
}
