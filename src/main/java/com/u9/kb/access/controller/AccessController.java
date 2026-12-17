package com.u9.kb.access.controller;

import com.u9.kb.access.dto.GrantRequest;
import com.u9.kb.access.dto.LandingResult;
import com.u9.kb.access.dto.U9LandingRequest;
import com.u9.kb.access.service.AccessService;
import com.u9.kb.category.entity.Category;
import com.u9.kb.common.Result;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/access")
public class AccessController {

    private final AccessService accessService;

    public AccessController(AccessService accessService) {
        this.accessService = accessService;
    }

    @PostMapping("/landing")
    public Result<LandingResult> landing(@Valid @RequestBody U9LandingRequest request) {
        return Result.ok(accessService.landing(request));
    }

    @GetMapping("/visible-categories")
    public Result<List<Category>> visibleCategories(
            @RequestParam String account,
            @RequestParam(required = false) String channelKey) {
        return Result.ok(accessService.visibleCategories(account, channelKey));
    }

    @GetMapping("/modules")
    public Result<Set<String>> visibleModules(@RequestParam String account) {
        return Result.ok(accessService.visibleModules(account));
    }

    @GetMapping("/granted")
    public Result<List<String>> granted(@RequestParam String account) {
        return Result.ok(accessService.grantedModules(account));
    }

    @GetMapping("/users")
    public Result<List<com.u9.kb.access.entity.KbUser>> users() {
        return Result.ok(accessService.users());
    }

    @PutMapping("/users/{id}/enabled")
    public Result<Void> setEnabled(@PathVariable Long id, @RequestBody java.util.Map<String, Boolean> body) {
        accessService.setEnabled(id, body.get("enabled"));
        return Result.ok();
    }

    @PutMapping("/users/{id}/tenant")
    public Result<Void> setTenant(@PathVariable Long id, @RequestBody java.util.Map<String, String> body) {
        accessService.setTenant(id, body.get("tenantId"));
        return Result.ok();
    }

    @GetMapping("/module-codes")
    public Result<List<String>> moduleCodes() {
        return Result.ok(accessService.allModuleCodes());
    }

    @PostMapping("/grant")
    public Result<Void> grant(@Valid @RequestBody GrantRequest request) {
        accessService.grant(request);
        return Result.ok();
    }

    @PostMapping("/revoke")
    public Result<Void> revoke(@Valid @RequestBody GrantRequest request) {
        accessService.revoke(request);
        return Result.ok();
    }
}
