package com.fitness.controller;

import com.fitness.common.Result;
import com.fitness.security.RequireAdmin;
import com.fitness.service.AdminWorkbenchService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 管理端工作台聚合接口（超管 / 运营共用，只读）。
 */
@RestController
@RequestMapping("/api/admin/workbench")
@RequireAdmin
@RequiredArgsConstructor
public class AdminWorkbenchController {

    private final AdminWorkbenchService workbenchService;

    @GetMapping("/overview")
    public Result<Map<String, Object>> overview() {
        return Result.ok(workbenchService.overview());
    }
}
