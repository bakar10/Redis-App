package org.aca.security.encryptionservice;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.aca.security.encryption.CacheEncryptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class EncryptionConfig {

    /** Reads the OpenShift Secret and decrypts the key bundle once. The application stops if a key is wrong. */
    @Bean
    public CacheEncryptor cacheEncryptor(@Value("${aca.keys.private-key}") Resource privateKey,
            @Value("${aca.keys.bundle}") Resource bundle) throws IOException {
        return CacheEncryptor.fromSecret(privateKey.getContentAsString(StandardCharsets.UTF_8),
                bundle.getContentAsString(StandardCharsets.UTF_8));
    }

    /** Callers need a token from token-service, with the scope of the endpoint they call. */
    @Bean
    public SecurityFilterChain security(HttpSecurity http) throws Exception {
        return http
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers("/actuator/health/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/encrypt").hasAuthority("SCOPE_cache.encrypt")
                        .requestMatchers(HttpMethod.POST, "/decrypt").hasAuthority("SCOPE_cache.decrypt")
                        .anyRequest().denyAll())
                .oauth2ResourceServer(server -> server.jwt(Customizer.withDefaults()))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(csrf -> csrf.disable()) // no browser and no cookies
                .build();
    }
}
