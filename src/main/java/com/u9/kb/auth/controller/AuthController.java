package com.u9.kb.auth.controller;

import com.u9.kb.auth.dto.LoginRequest;
import com.u9.kb.auth.dto.LoginResult;
import com.u9.kb.auth.service.TokenService;
import com.u9.kb.common.Result;
import com.u9.kb.setting.service.SecuritySettingService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final TokenService tokenService;
    private final SecuritySettingService settingService;

    @Value("${auth.token-ttl-hours:12}")
    private long ttlHours;

    public AuthController(TokenService tokenService, SecuritySettingService settingService) {
        this.tokenService = tokenService;
        this.settingService = settingService;
    }

    @PostMapping("/login")
    public Result<LoginResult> login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        String username = settingService.get("authUsername", "admin");
        String password = settingService.get("authPassword", "admin123");
        if (!username.equals(request.getUsername()) || !password.equals(request.getPassword())) {
            httpRequest.setAttribute("_login_ok", Boolean.FALSE);
            return Result.fail(401, "账号或密码错误");
        }
        LoginResult result = new LoginResult();
        result.setToken(tokenService.issue(username));
        result.setUsername(username);
        //TODO ttl过期时间会不会太长了
        result.setExpiresIn(ttlHours * 60 * 60);
        httpRequest.setAttribute("_login_ok", Boolean.TRUE);
        return Result.ok(result);
    }

    @PostMapping("/logout")
    public Result<Void> logout(@RequestHeader(value = "Authorization", required = false) String authorization) {
        tokenService.revoke(TokenService.fromHeader(authorization));
        return Result.ok();
    }
}
