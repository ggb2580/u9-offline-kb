package com.u9.kb.auth.controller;

import com.u9.kb.auth.entity.AdminUser;
import com.u9.kb.auth.service.AdminAccountService;
import com.u9.kb.auth.service.RolePolicy;
import com.u9.kb.auth.service.TokenService;
import com.u9.kb.common.Result;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminAccountController {

    private final AdminAccountService accounts;
    private final TokenService tokenService;
    private final RolePolicy rolePolicy;

    public AdminAccountController(AdminAccountService accounts, TokenService tokenService, RolePolicy rolePolicy) {
        this.accounts = accounts;
        this.tokenService = tokenService;
        this.rolePolicy = rolePolicy;
    }

    @GetMapping("/accounts")
    public Result<List<Map<String, Object>>> list() {
        List<Map<String, Object>> out = new java.util.ArrayList<>();
        for (AdminUser u : accounts.list()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", u.getId());
            item.put("username", u.getUsername());
            item.put("realName", u.getRealName());
            item.put("role", u.getRole());
            item.put("enabled", u.getEnabled());
            item.put("builtin", u.getBuiltin());
            item.put("lastLoginAt", u.getLastLoginAt());
            out.add(item);
        }
        return Result.ok(out);
    }

    @PostMapping("/accounts")
    public Result<AdminUser> create(@RequestBody(required = false) Map<String, Object> body) {
        if (body == null) {
            return Result.fail(400, "参数错误");
        }
        String username = str(body.get("username"));
        String password = str(body.get("password"));
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            return Result.fail(400, "账号和密码不能为空");
        }
        if (accounts.existsUsername(username)) {
            return Result.fail(400, "账号已存在");
        }
        return Result.ok(accounts.create(username, password, str(body.get("realName")), str(body.get("role"))));
    }

    @PutMapping("/accounts/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        if (body == null) {
            return Result.ok();
        }
        Boolean enabled = null;
        if (body.containsKey("enabled")) {
            enabled = Boolean.parseBoolean(String.valueOf(body.get("enabled")));
        }
        accounts.update(id, str(body.get("realName")), str(body.get("role")), enabled);
        return Result.ok();
    }

    @PutMapping("/accounts/{id}/password")
    public Result<Void> password(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        if (body == null) {
            return Result.fail(400, "参数错误");
        }
        try {
            accounts.changePassword(id, str(body.get("oldPassword")), str(body.get("newPassword")));
            return Result.ok();
        } catch (IllegalArgumentException e) {
            return Result.fail(400, e.getMessage());
        }
    }

    @DeleteMapping("/accounts/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        AdminUser u = accounts.get(id);
        if (u != null && Boolean.TRUE.equals(u.getBuiltin())) {
            return Result.fail(400, "内置超管账号不可删除");
        }
        accounts.delete(id);
        return Result.ok();
    }

    @GetMapping("/roles")
    public Result<List<Map<String, Object>>> roles() {
        List<Map<String, Object>> out = new java.util.ArrayList<>();
        out.add(roleItem(RolePolicy.SUPER_ADMIN, "超级管理员", "全部权限，含账号与系统配置"));
        out.add(roleItem(RolePolicy.ADMIN, "管理员", "系统配置与授权，不能管理账号"));
        out.add(roleItem(RolePolicy.EDITOR, "编辑", "内容、知识文档与上传"));
        out.add(roleItem(RolePolicy.VIEWER, "只读", "仅查看后台数据"));
        return Result.ok(out);
    }

    @GetMapping("/sessions")
    public Result<List<Map<String, Object>>> sessions() {
        return Result.ok(tokenService.activeSessions());
    }

    @DeleteMapping("/sessions")
    public Result<Void> revokeSession(@RequestBody(required = false) Map<String, Object> body) {
        if (body != null) {
            tokenService.revokeByPrefix(str(body.get("tokenPrefix")));
        }
        return Result.ok();
    }

    private Map<String, Object> roleItem(String code, String name, String desc) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("code", code);
        item.put("name", name);
        item.put("description", desc);
        return item;
    }

    private static String str(Object v) {
        return v == null ? null : String.valueOf(v);
    }
}
