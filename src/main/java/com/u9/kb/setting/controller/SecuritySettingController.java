package com.u9.kb.setting.controller;

import com.u9.kb.common.Result;
import com.u9.kb.setting.service.SecuritySettingService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/security/settings")
public class SecuritySettingController {

    private final SecuritySettingService settingService;

    public SecuritySettingController(SecuritySettingService settingService) {
        this.settingService = settingService;
    }

    @GetMapping
    public Result<Map<String, String>> get() {
        return Result.ok(settingService.publicMap());
    }

    @GetMapping("/display")
    public Result<Map<String, String>> display() {
        Map<String, String> result = new LinkedHashMap<>();
        result.put("articleViewMode", settingService.get("articleViewMode", "SINGLE"));
        return Result.ok(result);
    }

    @PutMapping
    public Result<Map<String, String>> update(@RequestBody Map<String, String> body) {
        settingService.update(body);
        return Result.ok(settingService.publicMap());
    }
}
