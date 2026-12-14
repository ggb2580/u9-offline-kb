package com.u9.kb.access.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.List;

@Data
public class U9LandingRequest {

    @NotBlank(message = "账号不能为空")
    private String account;

    private String name;

    private List<String> modules;

    private List<String> moduleNames;

    private String timestamp;

    private String sign;
}
