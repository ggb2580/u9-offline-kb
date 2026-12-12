package com.u9.kb.auth.controller;

import com.u9.kb.auth.dto.LoginRequest;
import com.u9.kb.auth.dto.LoginResult;
import com.u9.kb.auth.service.TokenService;
import com.u9.kb.common.Result;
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

    @Value("${auth.username}")
    private String username;

    @Value("${auth.password}")
    private String password;

    @Value("${auth.token-ttl-hours:12}")
    private long ttlHours;

    public AuthController(TokenService tokenService) {
        this.tokenService = tokenService;
    }

    @PostMapping("/login")
    public Result<LoginResult> login(@Valid @RequestBody LoginRequest request) {
        if (!username.equals(request.getUsername()) || !password.equals(request.getPassword())) {
            return Result.fail(401, "账号或密码错误");
        }
        LoginResult result = new LoginResult();
        result.setToken(tokenService.issue());
        result.setUsername(username);
        result.setExpiresIn(ttlHours * 60 * 60);
        return Result.ok(result);
    }

    @PostMapping("/logout")
    public Result<Void> logout(@RequestHeader(value = "Authorization", required = false) String authorization) {
        tokenService.revoke(TokenService.fromHeader(authorization));
        return Result.ok();
    }
}
