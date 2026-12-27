package org.aca.security.tokenservice;

import org.aca.security.token.InvalidTokenException;
import org.aca.security.token.TokenService;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenIntrospection;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2TokenIntrospectionAuthenticationToken;

import com.nimbusds.jwt.JWTClaimsSet;

/**
 * Used by /introspect: the token library checks the signature, issuer and expiry.
 * Nothing is looked up in memory, so every pod gives the same answer, also after a restart.
 */
class LibraryIntrospectionProvider implements AuthenticationProvider {

    private final TokenService tokenService;

    LibraryIntrospectionProvider(TokenService tokenService) {
        this.tokenService = tokenService;
    }

    @Override
    public Authentication authenticate(Authentication authentication) {
        OAuth2TokenIntrospectionAuthenticationToken request =
                (OAuth2TokenIntrospectionAuthenticationToken) authentication;
        return new OAuth2TokenIntrospectionAuthenticationToken(request.getToken(),
                (Authentication) request.getPrincipal(), introspect(request.getToken()));
    }

    private OAuth2TokenIntrospection introspect(String token) {
        try {
            JWTClaimsSet claims = tokenService.validate(token);
            OAuth2TokenIntrospection.Builder result = OAuth2TokenIntrospection.builder(true)
                    .tokenType("Bearer")
                    .clientId((String) claims.getClaim("client_id"))
                    .subject(claims.getSubject())
                    .issuer(claims.getIssuer())
                    .id(claims.getJWTID())
                    .issuedAt(claims.getIssueTime().toInstant())
                    .expiresAt(claims.getExpirationTime().toInstant());
            claims.getAudience().forEach(result::audience);
            String scopes = (String) claims.getClaim("scope");
            if (scopes != null && !scopes.isEmpty()) {
                for (String scope : scopes.split(" ")) {
                    result.scope(scope);
                }
            }
            return result.build();
        } catch (InvalidTokenException e) {
            return OAuth2TokenIntrospection.builder(false).build(); // {"active": false}, as the standard asks
        }
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return OAuth2TokenIntrospectionAuthenticationToken.class.isAssignableFrom(authentication);
    }
}
