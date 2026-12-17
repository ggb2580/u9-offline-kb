package com.u9.kb.auth.controller;

import com.u9.kb.auth.dto.LoginRequest;
import com.u9.kb.auth.dto.LoginResult;
import com.u9.kb.auth.entity.AdminUser;
import com.u9.kb.auth.service.AdminAccountService;
import com.u9.kb.auth.service.TokenService;
import com.u9.kb.common.Result;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AdminAuthController {

    private final TokenService tokenService;
    private final AdminAccountService accounts;

    @Value("${auth.token-ttl-hours:12}")
    private long ttlHours;

    public AdminAuthController(TokenService tokenService, AdminAccountService accounts) {
        this.tokenService = tokenService;
        this.accounts = accounts;
    }

    @PostMapping("/admin-login")
    public Result<LoginResult> login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        AdminUser user = accounts.authenticate(request.getUsername(), request.getPassword());
        if (user == null) {
            httpRequest.setAttribute("_login_ok", Boolean.FALSE);
            return Result.fail(401, "账号或密码错误");
        }
        String token = tokenService.issue(user.getUsername(), user.getRole());
        LoginResult result = new LoginResult();
        result.setToken(token);
        result.setUsername(user.getUsername());
        result.setRole(user.getRole());
        result.setExpiresIn(ttlHours * 60 * 60);
        httpRequest.setAttribute("_login_ok", Boolean.TRUE);
        return Result.ok(result);
    }

    @GetMapping("/me")
    public Result<Map<String, Object>> me(@RequestHeader(value = "Authorization", required = false) String authorization) {
        String token = TokenService.fromHeader(authorization);
        Map<String, Object> data = new LinkedHashMap<>();
        if (!tokenService.isValid(token)) {
            return Result.ok(data);
        }
        data.put("username", tokenService.owner(token));
        data.put("role", tokenService.role(token));
        return Result.ok(data);
    }
}
