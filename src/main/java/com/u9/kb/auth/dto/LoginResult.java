package com.u9.kb.auth.dto;

import lombok.Data;

@Data
public class LoginResult {

    private String token;
    private String username;
    private String role;
    private long expiresIn;
}
