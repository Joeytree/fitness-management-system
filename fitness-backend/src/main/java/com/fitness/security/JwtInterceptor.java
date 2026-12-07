package com.fitness.security;

import com.fitness.common.BusinessException;
import com.fitness.common.ResultCode;
import com.fitness.entity.Admin;
import com.fitness.entity.Role;
import com.fitness.entity.User;
import com.fitness.mapper.AdminMapper;
import com.fitness.mapper.RoleMapper;
import com.fitness.mapper.UserMapper;
import com.fitness.service.PermissionGuardService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * JWT 鉴权拦截器
 * - 总是尝试解析 Token 放入上下文（支持匿名接口的可选登录态）
 * - 根据 @RequireLogin / @RequireAdmin / @RequireCoach 注解强制校验身份
 */
@Component
@RequiredArgsConstructor
public class JwtInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;
    private final UserMapper userMapper;
    private final AdminMapper adminMapper;
    private final RoleMapper roleMapper;
    private final PermissionGuardService permissionGuardService;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }

        try {
            // 防御性清理：确保上一个请求若因异常残留身份，本次先清空
            UserContext.clear();

            // 可选登录态：尝试解析 Token 并校验状态
            String token = resolveToken(request);
            if (token != null) {
                String role = jwtUtil.getRole(token);
                Long userId = jwtUtil.getUserId(token);
                if (userId != null && "admin".equals(role)) {
                    Admin admin = adminMapper.selectById(userId);
                    if (admin != null && admin.getStatus() != null && admin.getStatus() == 1) {
                        UserContext.set(userId, "admin");
                        Role adminRole = admin.getRoleId() != null ? roleMapper.selectById(admin.getRoleId()) : null;
                        UserContext.setAdminRoleCode(adminRole != null ? adminRole.getCode() : null);
                        UserContext.setAdminRoleId(admin.getRoleId());
                    }
                } else if (userId != null) {
                    User user = userMapper.selectById(userId);
                    if (user != null && user.getStatus() != null && user.getStatus() == 1) {
                        UserContext.set(userId, "user");
                    }
                }
            }

            boolean needLogin = handlerMethod.hasMethodAnnotation(RequireLogin.class)
                    || handlerMethod.getBeanType().isAnnotationPresent(RequireLogin.class);
            boolean needAdmin = handlerMethod.hasMethodAnnotation(RequireAdmin.class)
                    || handlerMethod.getBeanType().isAnnotationPresent(RequireAdmin.class);
            boolean needCoach = handlerMethod.hasMethodAnnotation(RequireCoach.class)
                    || handlerMethod.getBeanType().isAnnotationPresent(RequireCoach.class);

            if (needAdmin) {
                if (!UserContext.isAdmin()) {
                    throw new BusinessException(ResultCode.UNAUTHORIZED, "请使用管理员账号登录");
                }
                if (UserContext.isCoach()) {
                    throw new BusinessException(ResultCode.FORBIDDEN, "教练无管理员权限");
                }
                RequirePermission requirePermission = handlerMethod.getMethodAnnotation(RequirePermission.class);
                if (requirePermission == null) {
                    requirePermission = handlerMethod.getBeanType().getAnnotation(RequirePermission.class);
                }
                if (requirePermission != null
                        && !permissionGuardService.has(UserContext.getAdminRoleId(), requirePermission.value())) {
                    throw new BusinessException(ResultCode.FORBIDDEN, "无该功能权限，请联系管理员授权");
                }
                return true;
            }
            if (needCoach) {
                if (!UserContext.isAdmin()) {
                    throw new BusinessException(ResultCode.UNAUTHORIZED, "请使用教练账号登录");
                }
                if (!UserContext.isCoach()) {
                    throw new BusinessException(ResultCode.FORBIDDEN, "无教练权限");
                }
                return true;
            }
            if (needLogin) {
                if (UserContext.getUserId() == null || UserContext.isAdmin()) {
                    throw new BusinessException(ResultCode.UNAUTHORIZED, "未登录，请先登录");
                }
                return true;
            }
            return true;
        } catch (RuntimeException e) {
            // 关键修复（ISS-012）：preHandle 抛异常时 Spring 不会回调 afterCompletion，
            // 必须在此清理 ThreadLocal，否则身份残留到同线程的下一个请求。
            UserContext.clear();
            throw e;
        }
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        UserContext.clear();
    }

    private String resolveToken(HttpServletRequest request) {
        String auth = request.getHeader("Authorization");
        if (auth != null && auth.startsWith("Bearer ")) {
            return auth.substring(7);
        }
        return null;
    }
}
