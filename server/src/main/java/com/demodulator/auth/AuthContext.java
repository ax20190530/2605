package com.demodulator.auth;

/**
 * 当前请求登录用户（由 AuthInterceptor 写入，请求结束后清理）
 */
public final class AuthContext {

    private static final ThreadLocal<String> USERNAME = new ThreadLocal<>();

    private AuthContext() {
    }

    public static void set(String username) {
        USERNAME.set(username);
    }

    public static String get() {
        String username = USERNAME.get();
        return username == null ? "anonymous" : username;
    }

    public static void clear() {
        USERNAME.remove();
    }
}
