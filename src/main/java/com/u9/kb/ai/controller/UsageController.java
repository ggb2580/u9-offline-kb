package com.u9.kb.ai.controller;

import com.u9.kb.ai.service.UsageService;
import com.u9.kb.setting.service.SecuritySettingService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/usage")
public class UsageController {

    private final UsageService usageService;
    private final SecuritySettingService settingService;

    public UsageController(UsageService usageService, SecuritySettingService settingService) {
        this.usageService = usageService;
        this.settingService = settingService;
    }

    @GetMapping("/stats")
    public Map<String, Object> stats() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("code", 0);
        out.put("data", usageService.stats());
        return out;
    }

    @GetMapping("/balance")
    public Map<String, Object> balance() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("code", 0);
        String provider = settingService.get("aiProvider", "zhipu");
        String key = settingService.get("aiApiKey", "");
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("provider", provider);
        if (key == null || key.isBlank()) {
            data.put("available", false);
            data.put("message", "尚未配置 API Key");
            out.put("data", data);
            return out;
        }
        String url = switch (provider.toLowerCase()) {
            case "deepseek" -> "https://api.deepseek.com/user/balance";
            case "siliconflow", "silicon" -> "https://api.siliconflow.cn/v1/user/balance";
            case "moonshot", "kimi" -> "https://api.moonshot.cn/v1/users/me/balance";
            default -> null;
        };
        if (url != null) {
            try {
                com.u9.kb.security.OutboundUrlGuard.validate(url,
                        settingService.get("outboundHostAllowList", ""));
            } catch (Exception e) {
                data.put("available", false);
                data.put("message", "余额接口域名不在出站白名单：" + e.getMessage());
                out.put("data", data);
                return out;
            }
        }
        if (url == null) {
            data.put("available", false);
            data.put("message", "当前厂商未提供标准余额接口，请到厂商控制台查看，或使用下方本月估算花费");
            out.put("data", data);
            return out;
        }
        try {
            HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + key)
                    .GET().build();
            HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());
            String body = resp.body();
            data.put("available", resp.statusCode() >= 200 && resp.statusCode() < 300);
            data.put("raw", body == null ? "" : body.substring(0, Math.min(body.length(), 2000)));
        } catch (Exception e) {
            data.put("available", false);
            data.put("message", "余额查询失败：" + e.getClass().getSimpleName());
        }
        out.put("data", data);
        return out;
    }
}
