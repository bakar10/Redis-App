package org.aca.security.token;

/** The token is malformed, expired, from another issuer, or its signature is wrong. */
public class InvalidTokenException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public InvalidTokenException(Throwable cause) {
        super("Invalid token", cause);
    }
}
