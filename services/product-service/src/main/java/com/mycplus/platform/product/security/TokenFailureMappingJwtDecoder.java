package com.mycplus.platform.product.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

/**
 * Turns signature and key-fetch failures into a rejected bearer token.
 *
 * <p>Nimbus wraps a bad signature or an unreachable JWK set in a plain {@code JwtException}.
 * Spring Security maps that to an {@code AuthenticationServiceException}, which its bearer filter
 * rethrows as a server error. The API contract says an unverifiable token is a 401, so this
 * wrapper converts every non-validation failure into a {@code BadJwtException}. The token is
 * never logged.
 */
public final class TokenFailureMappingJwtDecoder implements JwtDecoder {

    private static final Logger log = LoggerFactory.getLogger(TokenFailureMappingJwtDecoder.class);

    private final JwtDecoder delegate;

    public TokenFailureMappingJwtDecoder(JwtDecoder delegate) {
        this.delegate = delegate;
    }

    @Override
    public Jwt decode(String token) throws JwtException {
        try {
            return delegate.decode(token);
        }
        catch (BadJwtException ex) {
            throw ex;
        }
        catch (JwtException ex) {
            if (keySourceFailure(ex)) {
                log.warn("The signing keys could not be retrieved; the bearer token was rejected");
            }
            else {
                log.debug("The bearer token could not be verified");
            }
            throw new BadJwtException("The access token could not be verified.", ex);
        }
    }

    private static boolean keySourceFailure(Throwable failure) {
        for (Throwable current = failure; current != null; current = current.getCause()) {
            if (current.getClass().getSimpleName().contains("RemoteKeySource")) {
                return true;
            }
        }
        return false;
    }
}
