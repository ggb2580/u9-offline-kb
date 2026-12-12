package com.u9.kb.access.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.List;

@Data
public class GrantRequest {

    @NotBlank(message = "账号不能为空")
    private String account;

    private List<String> modules;
}
