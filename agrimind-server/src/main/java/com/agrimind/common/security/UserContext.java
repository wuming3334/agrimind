package com.agrimind.common.security;

import lombok.Data;

/**
 * 当前登录用户上下文(线程变量)
 *
 * @author AgriMind
 */
public class UserContext {

    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    public static void set(LoginUser user) {
        HOLDER.set(user);
    }

    public static LoginUser get() {
        return HOLDER.get();
    }

    public static Long getUserId() {
        LoginUser u = get();
        return u == null ? null : u.getUserId();
    }

    public static String getUsername() {
        LoginUser u = get();
        return u == null ? null : u.getUsername();
    }

    public static String getRole() {
        LoginUser u = get();
        return u == null ? null : u.getRole();
    }

    /** 是否为超级管理员 */
    public static boolean isSuperAdmin() {
        return "super_admin".equals(getRole());
    }

    /** 是否为运营管理员 */
    public static boolean isAdmin() {
        return "admin".equals(getRole());
    }

    /** 是否至少是运营管理员(包含 super_admin) */
    public static boolean isAtLeastAdmin() {
        return isAdmin() || isSuperAdmin();
    }

    /**
     * 返回角色等级(数字越大权限越高)
     * <p>
     * 1 = user, 2 = admin, 3 = super_admin
     */
    public static int getRoleLevel() {
        return switch (getRole() == null ? "" : getRole()) {
            case "super_admin" -> 3;
            case "admin" -> 2;
            default -> 1;
        };
    }

    public static void clear() {
        HOLDER.remove();
    }

    @Data
    public static class LoginUser {
        private Long userId;
        private String username;
        private String role;

        public LoginUser(Long userId, String username, String role) {
            this.userId = userId;
            this.username = username;
            this.role = role;
        }
    }
}
