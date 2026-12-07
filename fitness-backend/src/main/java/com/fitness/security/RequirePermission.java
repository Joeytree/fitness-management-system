package com.fitness.security;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 细粒度权限校验：管理员角色需拥有任一指定权限码。
 * 与 @RequireAdmin 叠加使用（先过身份，再判权限）。
 * 例：@RequirePermission({"ai:knowledge:view", "ai:knowledge:edit"})
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequirePermission {
    String[] value();
}
