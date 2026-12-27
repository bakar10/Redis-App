package org.aca.security.encryptionservice;

import org.aca.security.encryption.CacheEncryptor;
import org.aca.security.encryption.DecryptionException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Never log the requests or responses of this controller: they contain the clear data. */
@RestController
public class EncryptionController {

    public record EncryptRequest(String key, String value) {
    }

    /** What to store in Redis: SET redisKey redisValue. */
    public record EncryptResponse(String redisKey, String redisValue) {
    }

    public record DecryptRequest(String key, String redisValue) {
    }

    public record DecryptResponse(String value) {
    }

    private final CacheEncryptor encryptor;

    public EncryptionController(CacheEncryptor encryptor) {
        this.encryptor = encryptor;
    }

    @PostMapping("/encrypt")
    public EncryptResponse encrypt(@RequestBody EncryptRequest request) {
        require(request.key(), "key");
        require(request.value(), "value");
        return new EncryptResponse(encryptor.protectKey(request.key()),
                encryptor.encryptValue(request.key(), request.value()));
    }

    @PostMapping("/decrypt")
    public DecryptResponse decrypt(@RequestBody DecryptRequest request) {
        require(request.key(), "key");
        require(request.redisValue(), "redisValue");
        return new DecryptResponse(encryptor.decryptValue(request.key(), request.redisValue()));
    }

    /** One message for every reason, so the caller cannot learn why a payload was refused. */
    @ExceptionHandler(DecryptionException.class)
    public ProblemDetail decryptionFailed() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY,
                "The value cannot be decrypted with this key");
    }

    private static void require(String field, String name) {
        if (field == null || field.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, name + " is required");
        }
    }
}
