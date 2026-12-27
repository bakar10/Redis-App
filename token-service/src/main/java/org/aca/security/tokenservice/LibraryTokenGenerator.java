package org.aca.security.tokenservice;

import java.time.Duration;
import java.util.Map;

import org.aca.security.token.TokenService;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenGenerator;

import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

/** Used by /token: Spring checks the client and its scopes, the token library creates the JWT. */
class LibraryTokenGenerator implements OAuth2TokenGenerator<Jwt> {

    private final TokenService tokenService;

    LibraryTokenGenerator(TokenService tokenService) {
        this.tokenService = tokenService;
    }

    @Override
    public Jwt generate(OAuth2TokenContext context) {
        if (!OAuth2TokenType.ACCESS_TOKEN.equals(context.getTokenType())) {
            return null; // only access tokens are supported
        }
        Duration lifetime = context.getRegisteredClient().getTokenSettings().getAccessTokenTimeToLive();
        SignedJWT token = tokenService.generate(
                context.getRegisteredClient().getClientId(), context.getAuthorizedScopes(), lifetime);
        try {
            JWTClaimsSet claims = token.getJWTClaimsSet();
            return Jwt.withTokenValue(token.serialize())
                    .headers(headers -> headers.putAll(Map.of("alg", "RS256", "kid", token.getHeader().getKeyID())))
                    .issuer(claims.getIssuer())
                    .subject(claims.getSubject())
                    .audience(claims.getAudience())
                    .jti(claims.getJWTID())
                    .issuedAt(claims.getIssueTime().toInstant())
                    .notBefore(claims.getNotBeforeTime().toInstant())
                    .expiresAt(claims.getExpirationTime().toInstant())
                    .claim("client_id", claims.getSubject())
                    .claim("scope", claims.getClaim("scope"))
                    .build();
        } catch (java.text.ParseException e) {
            throw new IllegalStateException("The generated token cannot be read", e);
        }
    }
}
