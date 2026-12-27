package org.aca.security.token;

import java.security.interfaces.RSAPrivateCrtKey;
import java.text.ParseException;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collection;
import java.util.Date;
import java.util.HashSet;
import java.util.UUID;

import org.aca.security.encryption.RsaKeys;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.proc.BadJOSEException;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.nimbusds.jwt.proc.DefaultJWTClaimsVerifier;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;

/**
 * Creates and validates JWT access tokens (RS256). Thread safe: create one instance and share it.
 * The RSA private key signs; the public key, published as JWKS, validates.
 */
public final class TokenService {

    private final String issuer;
    private final RSAKey publicJwk;
    private final RSASSASigner signer;
    private final DefaultJWTProcessor<SecurityContext> validator;

    public TokenService(RSAPrivateCrtKey privateKey, String issuer) {
        this.issuer = issuer;
        try {
            // The key id is the key's thumbprint, so it changes only when the key changes
            this.publicJwk = new RSAKey.Builder(RsaKeys.publicKeyOf(privateKey))
                    .keyUse(KeyUse.SIGNATURE)
                    .algorithm(JWSAlgorithm.RS256)
                    .keyIDFromThumbprint()
                    .build();
        } catch (JOSEException e) {
            throw new IllegalStateException("The key id cannot be calculated", e);
        }
        this.signer = new RSASSASigner(privateKey);
        this.validator = newValidator();
    }

    /** Creates the service from the RSA private key (PEM) of the OpenShift Secret. */
    public static TokenService fromSecret(String privateKeyPem, String issuer) {
        return new TokenService(RsaKeys.parsePrivateKey(privateKeyPem), issuer);
    }

    /** Creates a signed token for a client, with the given scopes and lifetime. */
    public SignedJWT generate(String clientId, Collection<String> scopes, Duration lifetime) {
        Instant now = Instant.now();
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(issuer)
                .subject(clientId)
                .audience(clientId)
                .claim("client_id", clientId)
                .claim("scope", String.join(" ", scopes))
                .jwtID(UUID.randomUUID().toString())
                .issueTime(Date.from(now))
                .notBeforeTime(Date.from(now))
                .expirationTime(Date.from(now.plus(lifetime)))
                .build();
        SignedJWT token = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(publicJwk.getKeyID()).build(), claims);
        try {
            token.sign(signer);
        } catch (JOSEException e) {
            throw new IllegalStateException("The token cannot be signed", e);
        }
        return token;
    }

    /**
     * Checks the signature, issuer and expiry, and returns the token's claims.
     * @throws InvalidTokenException if any check fails
     */
    public JWTClaimsSet validate(String token) {
        try {
            return validator.process(token, null);
        } catch (ParseException | BadJOSEException | JOSEException e) {
            throw new InvalidTokenException(e);
        }
    }

    /** The public keys, to publish on the JWKS endpoint. Never contains the private key. */
    public JWKSet publicKeys() {
        return new JWKSet(publicJwk);
    }

    private DefaultJWTProcessor<SecurityContext> newValidator() {
        DefaultJWTClaimsVerifier<SecurityContext> claimsVerifier = new DefaultJWTClaimsVerifier<>(
                new JWTClaimsSet.Builder().issuer(issuer).build(),
                new HashSet<>(Arrays.asList("sub", "client_id", "iat", "exp", "jti")));
        claimsVerifier.setMaxClockSkew(5); // seconds: pods can have slightly different clocks

        DefaultJWTProcessor<SecurityContext> processor = new DefaultJWTProcessor<>();
        processor.setJWSKeySelector(new JWSVerificationKeySelector<>(
                JWSAlgorithm.RS256, new ImmutableJWKSet<>(publicKeys())));
        processor.setJWTClaimsSetVerifier(claimsVerifier);
        return processor;
    }
}
