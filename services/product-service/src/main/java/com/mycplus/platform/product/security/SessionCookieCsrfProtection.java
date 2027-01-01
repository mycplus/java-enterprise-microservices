package com.mycplus.platform.product.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Requires a CSRF token only when an unsafe request carries a session cookie.
 *
 * <p>This service is a stateless bearer-token API: every authenticated call carries an explicit
 * Authorization header and no login flow creates an HTTP session. CSRF relies on credentials a
 * browser attaches by itself, so the bearer API needs no token. Scoping the CSRF matcher to
 * session-cookie requests keeps protection in place if a cookie-backed browser route is added.
 */
final class SessionCookieCsrfProtection {

    private static final String SESSION_COOKIE = "JSESSIONID";

    private SessionCookieCsrfProtection() {
    }

    static boolean requiresToken(HttpServletRequest request) {
        if (isSafeMethod(request.getMethod())) {
            return false;
        }
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return false;
        }
        for (Cookie cookie : cookies) {
            if (SESSION_COOKIE.equals(cookie.getName())) {
                return true;
            }
        }
        return false;
    }

    private static boolean isSafeMethod(String method) {
        return "GET".equals(method) || "HEAD".equals(method) || "TRACE".equals(method)
                || "OPTIONS".equals(method);
    }
}
