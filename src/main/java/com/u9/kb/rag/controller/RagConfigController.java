package com.u9.kb.rag.controller;

import com.u9.kb.common.Result;
import com.u9.kb.rag.RagSettings;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/rag")
public class RagConfigController {

    private final RagSettings ragSettings;

    public RagConfigController(RagSettings ragSettings) {
        this.ragSettings = ragSettings;
    }

    @GetMapping("/config")
    public Result<Map<String, String>> get() {
        return Result.ok(ragSettings.getForAdmin());
    }

    @PutMapping("/config")
    public Result<Map<String, String>> update(@RequestBody Map<String, String> body) {
        ragSettings.update(body);
        return Result.ok(ragSettings.getForAdmin());
    }
}
