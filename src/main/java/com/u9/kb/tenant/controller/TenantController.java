package com.u9.kb.tenant.controller;

import com.u9.kb.common.Result;
import com.u9.kb.tenant.entity.Tenant;
import com.u9.kb.tenant.service.TenantService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/tenants")
public class TenantController {

    private final TenantService service;

    public TenantController(TenantService service) {
        this.service = service;
    }

    @GetMapping
    public Result<List<Tenant>> list() {
        return Result.ok(service.list());
    }

    @PostMapping
    public Result<Tenant> create(@RequestBody(required = false) Map<String, Object> body) {
        if (body == null) {
            return Result.fail(400, "参数错误");
        }
        String code = str(body.get("code"));
        String name = str(body.get("name"));
        if (code == null || code.isBlank() || name == null || name.isBlank()) {
            return Result.fail(400, "租户编码和名称不能为空");
        }
        if (service.existsCode(code)) {
            return Result.fail(400, "租户编码已存在");
        }
        return Result.ok(service.create(code.trim(), name, str(body.get("description"))));
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        if (body == null) {
            return Result.ok();
        }
        Boolean enabled = null;
        if (body.containsKey("enabled")) {
            enabled = Boolean.parseBoolean(String.valueOf(body.get("enabled")));
        }
        service.update(id, str(body.get("name")), str(body.get("description")), enabled);
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return Result.ok();
    }

    private static String str(Object v) {
        return v == null ? null : String.valueOf(v);
    }
}
