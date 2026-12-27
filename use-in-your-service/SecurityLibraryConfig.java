package CHANGE.ME; // a package that your service scans

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import org.aca.security.encryption.CacheEncryptor;
import org.aca.security.token.TokenService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Creates the library objects from the mounted OpenShift Secret. Works in Fuse and in Spring Boot 3. */
@Configuration
public class SecurityLibraryConfig {

    @Value("${aca.keys.dir:/etc/aca-keys}")
    private String keysDir;

    @Bean
    public CacheEncryptor cacheEncryptor() throws IOException {
        return CacheEncryptor.fromSecret(read("private-key.pem"), read("key-bundle.enc"));
    }

    /** Remove this bean, and the token-library dependency, if the service does not use tokens. */
    @Bean
    public TokenService tokenService(@Value("${aca.token.issuer:http://token-service:8080}") String issuer)
            throws IOException {
        return TokenService.fromSecret(read("private-key.pem"), issuer);
    }

    private String read(String fileName) throws IOException {
        Path file = Paths.get(keysDir, fileName);
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }
}
