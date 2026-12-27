package org.aca.security.tokenservice;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.aca.security.token.TokenService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.Resource;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.config.annotation.web.configurers.OAuth2AuthorizationServerConfigurer;
import org.springframework.security.oauth2.server.authorization.settings.AuthorizationServerSettings;
import org.springframework.security.web.SecurityFilterChain;

import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;

/** OAuth2 authorization server. The clients, their scopes and grant types are in application.yml. */
@Configuration
public class TokenConfig {

    /** Reads the RSA private key from the OpenShift Secret. */
    @Bean
    public TokenService tokenService(@Value("${aca.keys.private-key}") Resource privateKey,
            @Value("${aca.token.issuer}") String issuer) throws IOException {
        return TokenService.fromSecret(privateKey.getContentAsString(StandardCharsets.UTF_8), issuer);
    }

    /** Published on /jwks, public keys only. */
    @Bean
    public JWKSource<SecurityContext> jwkSource(TokenService tokenService) {
        return new ImmutableJWKSet<>(tokenService.publicKeys());
    }

    @Bean
    public AuthorizationServerSettings endpoints(@Value("${aca.token.issuer}") String issuer) {
        return AuthorizationServerSettings.builder()
                .issuer(issuer)
                .tokenEndpoint("/token")
                .tokenIntrospectionEndpoint("/introspect")
                .jwkSetEndpoint("/jwks")
                .build();
    }

    @Bean
    public OAuth2AuthorizationService authorizationService() {
        return new StatelessAuthorizationService();
    }

    @Bean
    @Order(1)
    public SecurityFilterChain oauth2Endpoints(HttpSecurity http, TokenService tokenService) throws Exception {
        OAuth2AuthorizationServerConfigurer oauth2 = new OAuth2AuthorizationServerConfigurer();
        return http
                .securityMatcher(oauth2.getEndpointsMatcher())
                .with(oauth2, server -> server
                        .tokenGenerator(new LibraryTokenGenerator(tokenService))
                        .tokenIntrospectionEndpoint(endpoint -> endpoint
                                .authenticationProvider(new LibraryIntrospectionProvider(tokenService))))
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers("/oauth2/revoke").denyAll() // tokens are not stored, so they cannot be revoked
                        .anyRequest().authenticated())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(csrf -> csrf.disable()) // no browser and no cookies
                .build();
    }

    @Bean
    @Order(2)
    public SecurityFilterChain everythingElse(HttpSecurity http) throws Exception {
        return http
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers("/actuator/health/**").permitAll()
                        .anyRequest().denyAll())
                .csrf(csrf -> csrf.disable())
                .build();
    }
}
