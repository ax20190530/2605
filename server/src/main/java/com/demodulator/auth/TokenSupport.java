package com.demodulator.auth;

import javax.servlet.http.HttpServletRequest;

/**
 * Token 提取：支持 Authorization: Bearer xxx、Authorization: xxx、X-Token: xxx
 */
public final class TokenSupport {

    private TokenSupport() {
    }

    public static String resolve(HttpServletRequest request) {
        String authorization = request.getHeader("Authorization");
        if (authorization != null && !authorization.trim().isEmpty()) {
            String value = authorization.trim();
            if (value.regionMatches(true, 0, "Bearer ", 0, 7)) {
                return value.substring(7).trim();
            }
            return value;
        }
        String xToken = request.getHeader("X-Token");
        if (xToken != null && !xToken.trim().isEmpty()) {
            return xToken.trim();
        }
        return request.getHeader("token");
    }
}
