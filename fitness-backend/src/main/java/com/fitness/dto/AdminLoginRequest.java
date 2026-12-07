package com.fitness.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class AdminLoginRequest {

    @NotBlank(message = "账号不能为空")
    private String username;

    @NotBlank(message = "密码不能为空")
    private String password;

    /** 选择的登录角色：admin / editor / coach；为空则按账号实际角色放行（兼容旧客户端） */
    private String role;
}
