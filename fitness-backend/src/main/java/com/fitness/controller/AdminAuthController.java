package com.fitness.controller;

import com.fitness.common.BusinessException;
import com.fitness.common.Result;
import com.fitness.common.ResultCode;
import com.fitness.dto.AdminLoginRequest;
import com.fitness.security.UserContext;
import com.fitness.service.AdminService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 管理员认证接口
 */
@RestController
@RequestMapping("/api/admin/auth")
@RequiredArgsConstructor
public class AdminAuthController {

    private final AdminService adminService;

    @PostMapping("/login")
    public Result<Map<String, Object>> login(@Valid @RequestBody AdminLoginRequest req) {
        return Result.ok(adminService.login(req.getUsername(), req.getPassword(), req.getRole()));
    }

    @GetMapping("/me")
    public Result<Map<String, Object>> me() {
        // 仅管理员登录态（含教练）可查自身信息；教练需据此拿到 COACH 角色与菜单权限
        if (!UserContext.isAdmin()) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "未登录");
        }
        return Result.ok(adminService.me(UserContext.getUserId()));
    }
}
