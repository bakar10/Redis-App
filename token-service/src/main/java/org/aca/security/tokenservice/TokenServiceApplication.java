package org.aca.security.tokenservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;

/** There are no users, only OAuth2 clients, so Spring's default user is switched off. */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class TokenServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(TokenServiceApplication.class, args);
    }
}
