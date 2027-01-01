package com.mycplus.article11.naive;

import com.mycplus.platform.product.support.TestJwtTokens;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Shows what the two defaults do not do. A decoder that validates the issuer but not the audience
 * accepts a token minted for another audience. Spring's default converter reads scope/scp and
 * ignores realm_access.roles, so an admin token has no ROLE_ADMIN; a rule that only asks for an
 * authenticated caller would therefore accept a customer token. The production configuration
 * adds both checks, and ProductSecurityTest proves the result.
 */
@Tag("failure-demo")
class SecurityDefaultsFailureDemoTest {

    @Test
    void aDecoderWithoutTheAudienceCheckAcceptsATokenForAnotherAudience() {
        NimbusJwtDecoder naive = NimbusJwtDecoder.withPublicKey(TestJwtTokens.publicKey()).build();
        naive.setJwtValidator(JwtValidators.createDefaultWithIssuer(TestJwtTokens.ISSUER));

        Jwt decoded = naive.decode(TestJwtTokens.wrongAudienceToken());

        assertThat(decoded.getAudience()).containsExactly("product-service");
        assertThat(decoded.getSubject()).isEqualTo(TestJwtTokens.SUBJECT);
    }

    @Test
    void springDefaultAuthoritiesIgnoreRealmRoles() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();

        JwtAuthenticationToken admin = (JwtAuthenticationToken) converter.convert(
                TestJwtTokens.jwtWithRoles(List.of("ADMIN")));
        JwtAuthenticationToken customer = (JwtAuthenticationToken) converter.convert(
                TestJwtTokens.jwtWithRoles(List.of("CUSTOMER")));

        assertThat(admin.getAuthorities()).noneMatch(authority -> authority.getAuthority().startsWith("ROLE_"));
        assertThat(customer.getAuthorities()).noneMatch(authority -> authority.getAuthority().startsWith("ROLE_"));
        assertThat(customer.isAuthenticated()).isTrue();
    }
}
