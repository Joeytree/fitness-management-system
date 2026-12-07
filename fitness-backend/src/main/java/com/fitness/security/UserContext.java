package com.fitness.security;

/**
 * 当前登录用户上下文（ThreadLocal）
 */
public final class UserContext {

    private static final ThreadLocal<Long> USER_ID = new ThreadLocal<>();
    private static final ThreadLocal<String> ROLE = new ThreadLocal<>();
    /** 管理员登录时对应的 RBAC 角色编码（如 SUPER_ADMIN / COACH），用于区分管理员与教练 */
    private static final ThreadLocal<String> ADMIN_ROLE_CODE = new ThreadLocal<>();
    /** 管理员登录时对应的 RBAC 角色 ID，用于权限码校验 */
    private static final ThreadLocal<Long> ADMIN_ROLE_ID = new ThreadLocal<>();

    private UserContext() {
    }

    public static void set(Long userId, String role) {
        USER_ID.set(userId);
        ROLE.set(role);
    }

    public static void setAdminRoleCode(String roleCode) {
        ADMIN_ROLE_CODE.set(roleCode);
    }

    public static void setAdminRoleId(Long roleId) {
        ADMIN_ROLE_ID.set(roleId);
    }

    public static Long getAdminRoleId() {
        return ADMIN_ROLE_ID.get();
    }

    public static Long getUserId() {
        return USER_ID.get();
    }

    public static String getRole() {
        return ROLE.get();
    }

    public static String getAdminRoleCode() {
        return ADMIN_ROLE_CODE.get();
    }

    public static boolean isAdmin() {
        return "admin".equals(ROLE.get());
    }

    /** 教练身份：admin 登录态 且 RBAC 角色编码为 COACH */
    public static boolean isCoach() {
        return "admin".equals(ROLE.get()) && "COACH".equals(ADMIN_ROLE_CODE.get());
    }

    public static void clear() {
        USER_ID.remove();
        ROLE.remove();
        ADMIN_ROLE_CODE.remove();
        ADMIN_ROLE_ID.remove();
    }
}
