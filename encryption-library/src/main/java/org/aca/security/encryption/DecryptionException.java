package org.aca.security.encryption;

/** The payload is not valid: wrong cache key, changed data, or encrypted with another key. */
public class DecryptionException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public DecryptionException(String message) {
        super(message);
    }

    public DecryptionException(String message, Throwable cause) {
        super(message, cause);
    }
}
