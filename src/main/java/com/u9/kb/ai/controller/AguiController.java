package com.u9.kb.ai.controller;

import com.u9.kb.ai.dto.AguiRunRequest;
import com.u9.kb.ai.service.AguiService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/agui")
public class AguiController {

    private final AguiService aguiService;

    public AguiController(AguiService aguiService) {
        this.aguiService = aguiService;
    }

    @PostMapping(value = "/run", produces = "text/event-stream;charset=UTF-8")
    public SseEmitter run(@RequestBody(required = false) AguiRunRequest request) {
        return aguiService.run(request == null ? new AguiRunRequest() : request);
    }
}
