package com.u9.kb.auth.controller;

import com.u9.kb.auth.dto.LoginRequest;
import com.u9.kb.auth.dto.LoginResult;
import com.u9.kb.auth.service.TokenService;
import com.u9.kb.common.Result;
import com.u9.kb.setting.service.SecuritySettingService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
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

    public AuthController(TokenService tokenService, SecuritySettingService settingService) {
        this.tokenService = tokenService;
        this.settingService = settingService;
    }

    @PostMapping("/logout")
    public Result<Void> logout(@RequestHeader(value = "Authorization", required = false) String authorization) {
        tokenService.revoke(TokenService.fromHeader(authorization));
        return Result.ok();
    }

    /**
     * 旧公开登录入口已停用。管理后台统一使用 /api/auth/admin-login，并受账号与权限体系管控。
     */
    @PostMapping("/login")
    public Result<LoginResult> login(@Valid @RequestBody LoginRequest request,
                                     HttpServletRequest httpRequest) {
        httpRequest.setAttribute("_login_ok", Boolean.FALSE);
        return Result.fail(403, "该登录入口已停用，请使用管理后台登录接口");
    }
}
