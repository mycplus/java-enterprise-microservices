package com.mycplus.platform.inventory.security;

import com.mycplus.platform.inventory.web.ApiErrorCode;
import com.mycplus.platform.inventory.web.CorrelationIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.spi.LoggingEventBuilder;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Writes 401, 403 and the login 503 in the same Problem Details format as the MVC error handler.
 *
 * <p>These failures happen in the security filter chain, before a controller advice can run.
 * The body contains no token, claim, exception message or header value.
 */
@Component
public final class SecurityProblemHandler implements AuthenticationEntryPoint, AccessDeniedHandler {

    static final String UNAUTHENTICATED_DETAIL = "A valid bearer token is required.";
    static final String LOGIN_UNAVAILABLE_DETAIL = "The token cannot be checked right now. Try again later.";
    static final String ACCESS_DENIED_DETAIL = "You do not have permission to perform this operation.";

    private static final Logger log = LoggerFactory.getLogger(SecurityProblemHandler.class);

    private final JsonMapper jsonMapper;

    public SecurityProblemHandler(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    @Override
    public void commence(
            HttpServletRequest request, HttpServletResponse response, AuthenticationException authException)
            throws IOException {
        if (authException instanceof AuthenticationServiceException) {
            write(request, response, ApiErrorCode.LOGIN_UNAVAILABLE, LOGIN_UNAVAILABLE_DETAIL);
            return;
        }
        String challenge = hasBearerToken(request)
                ? "Bearer realm=\"mycplus\", error=\"invalid_token\""
                : "Bearer realm=\"mycplus\"";
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, challenge);
        write(request, response, ApiErrorCode.UNAUTHENTICATED, UNAUTHENTICATED_DETAIL);
    }

    @Override
    public void handle(
            HttpServletRequest request, HttpServletResponse response, AccessDeniedException accessDeniedException)
            throws IOException {
        write(request, response, ApiErrorCode.ACCESS_DENIED, ACCESS_DENIED_DETAIL);
    }

    private void write(
            HttpServletRequest request, HttpServletResponse response, ApiErrorCode code, String detail)
            throws IOException {
        String correlationId = correlationId(request);
        response.setHeader(CorrelationIdFilter.HEADER, correlationId);
        response.setStatus(code.status().value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", code.type().toString());
        body.put("title", code.title());
        body.put("status", code.status().value());
        body.put("detail", detail);
        body.put("instance", request.getRequestURI() == null ? "/" : request.getRequestURI());
        body.put("code", code.code());
        body.put("correlationId", correlationId);
        jsonMapper.writeValue(response.getOutputStream(), body);

        LoggingEventBuilder event = log.atLevel(code.logLevel());
        event.log("API error code={} status={} path={} correlationId={}",
                code.code(), code.status().value(), request.getRequestURI(), correlationId);
    }

    private static String correlationId(HttpServletRequest request) {
        Object attribute = request.getAttribute(CorrelationIdFilter.ATTRIBUTE);
        if (attribute instanceof String correlationId) {
            return correlationId;
        }
        String generated = UUID.randomUUID().toString();
        request.setAttribute(CorrelationIdFilter.ATTRIBUTE, generated);
        return generated;
    }

    private static boolean hasBearerToken(HttpServletRequest request) {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        return authorization != null && authorization.regionMatches(true, 0, "Bearer ", 0, 7);
    }
}
