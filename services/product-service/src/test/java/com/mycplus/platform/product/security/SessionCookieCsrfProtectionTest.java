package com.mycplus.platform.product.security;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class SessionCookieCsrfProtectionTest {

    @Test
    void unsafeRequestsNeedATokenOnlyWhenTheyCarryASessionCookie() {
        assertThat(SessionCookieCsrfProtection.requiresToken(request("POST"))).isFalse();
        assertThat(SessionCookieCsrfProtection.requiresToken(request("GET"))).isFalse();

        MockHttpServletRequest withSession = request("POST");
        withSession.setCookies(new Cookie("JSESSIONID", "test-session"));
        assertThat(SessionCookieCsrfProtection.requiresToken(withSession)).isTrue();

        MockHttpServletRequest getWithSession = request("GET");
        getWithSession.setCookies(new Cookie("JSESSIONID", "test-session"));
        assertThat(SessionCookieCsrfProtection.requiresToken(getWithSession)).isFalse();
    }

    private static MockHttpServletRequest request(String method) {
        return new MockHttpServletRequest(method, "/api/v1/admin/products");
    }
}
