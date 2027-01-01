package com.mycplus.platform.user.support;

import com.mycplus.platform.user.security.TokenFailureMappingJwtDecoder;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * Replaces only the signing-key source for fast tests. The validators and failure wrapper are the
 * production ones; the real Keycloak test uses the production JWK-set decoder.
 */
@TestConfiguration(proxyBeanMethods = false)
public class SecurityTestConfiguration {

    @Bean
    @Primary
    JwtDecoder testJwtDecoder() {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(TestJwtTokens.publicKey()).build();
        OAuth2TokenValidator<Jwt> defaults = JwtValidators.createDefaultWithIssuer(TestJwtTokens.ISSUER);
        OAuth2TokenValidator<Jwt> audience = new JwtClaimValidator<>(
                "aud", (List<String> audiences) -> audiences != null && audiences.contains(TestJwtTokens.AUDIENCE));
        OAuth2TokenValidator<Jwt> subject = jwt -> StringUtils.hasText(jwt.getSubject())
                ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(
                        new OAuth2Error("invalid_token", "The subject claim is missing", null));
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(defaults, audience, subject));
        return new TokenFailureMappingJwtDecoder(decoder);
    }
}
