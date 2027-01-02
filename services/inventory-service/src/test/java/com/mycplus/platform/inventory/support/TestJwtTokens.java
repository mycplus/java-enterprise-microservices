package com.mycplus.platform.inventory.support;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;

/**
 * Signs tokens in the tests without a Keycloak container. The production validators do the real
 * signature, issuer, audience and timestamp checks; only the key source is local.
 */
public final class TestJwtTokens {

    public static final String ISSUER = "http://localhost:8180/realms/mycplus";
    public static final String AUDIENCE = "mycplus-api";
    public static final String SUBJECT = "customer-1111";

    private static final KeyPair KEY_PAIR = generate();
    private static final KeyPair OTHER_KEY_PAIR = generate();
    private static final NimbusJwtEncoder ENCODER = encoder(KEY_PAIR);
    private static final NimbusJwtEncoder OTHER_ENCODER = encoder(OTHER_KEY_PAIR);

    private TestJwtTokens() {
    }

    public static RSAPublicKey publicKey() {
        return (RSAPublicKey) KEY_PAIR.getPublic();
    }

    public static String publicKeySet() {
        try {
            return new JWKSet(new RSAKey.Builder(publicKey()).keyIDFromThumbprint().build()).toString();
        }
        catch (JOSEException ex) {
            throw new IllegalStateException(ex);
        }
    }

    public static String customerToken() {
        return sign(baseClaims().claim("realm_access", Map.of("roles", List.of("CUSTOMER"))).build());
    }

    public static String adminToken() {
        return sign(baseClaims().claim("realm_access", Map.of("roles", List.of("ADMIN"))).build());
    }

    public static String bothRolesToken() {
        return sign(baseClaims().claim("realm_access", Map.of("roles", List.of("CUSTOMER", "ADMIN"))).build());
    }

    public static String token(String subject, List<String> roles) {
        return sign(baseClaims().subject(subject)
                .claim("realm_access", Map.of("roles", roles)).build());
    }

    public static JwtClaimsSet.Builder baseClaims() {
        Instant now = Instant.now();
        return JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(SUBJECT)
                .audience(List.of(AUDIENCE))
                .issuedAt(now.minusSeconds(10))
                .expiresAt(now.plusSeconds(300));
    }

    public static String sign(JwtClaimsSet claims) {
        return sign(claims, false);
    }

    public static String sign(JwtClaimsSet claims, boolean wrongKey) {
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).build();
        NimbusJwtEncoder encoder = wrongKey ? OTHER_ENCODER : ENCODER;
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    public static String wrongKeyToken() {
        return sign(baseClaims().claim("realm_access", Map.of("roles", List.of("ADMIN"))).build(), true);
    }

    public static String wrongIssuerToken() {
        return sign(baseClaims().issuer("http://localhost:8180/realms/other")
                .claim("realm_access", Map.of("roles", List.of("ADMIN"))).build());
    }

    public static String wrongAudienceToken() {
        return sign(baseClaims().audience(List.of("product-service"))
                .claim("realm_access", Map.of("roles", List.of("ADMIN"))).build());
    }

    public static String expiredToken() {
        Instant now = Instant.now();
        return sign(baseClaims()
                .issuedAt(now.minusSeconds(600))
                .expiresAt(now.minusSeconds(120))
                .claim("realm_access", Map.of("roles", List.of("ADMIN")))
                .build());
    }

    public static String algNoneToken() {
        Instant now = Instant.now();
        String header = base64Url("{\"alg\":\"none\",\"typ\":\"JWT\"}");
        String payload = base64Url("{\"sub\":\"" + SUBJECT + "\",\"iss\":\"" + ISSUER
                + "\",\"aud\":\"" + AUDIENCE + "\",\"exp\":" + now.plusSeconds(300).getEpochSecond() + "}");
        return header + "." + payload + ".";
    }

    public static String missingSubjectToken() {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .audience(List.of(AUDIENCE))
                .issuedAt(now.minusSeconds(10))
                .expiresAt(now.plusSeconds(300))
                .claim("realm_access", Map.of("roles", List.of("CUSTOMER")))
                .build();
        return sign(claims);
    }

    public static Jwt jwtWithRoles(List<String> roles) {
        return Jwt.withTokenValue("test-token")
                .header("alg", "RS256")
                .subject(SUBJECT)
                .claim("realm_access", Map.of("roles", roles))
                .build();
    }

    private static String base64Url(String value) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private static NimbusJwtEncoder encoder(KeyPair pair) {
        return NimbusJwtEncoder.withKeyPair(
                (RSAPublicKey) pair.getPublic(), (RSAPrivateKey) pair.getPrivate()).build();
    }

    private static KeyPair generate() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        }
        catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
