package org.aca.security.encryption;

import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.Arrays;
import java.util.Base64;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

/**
 * The 64-byte key bundle: 32 bytes AES key followed by 32 bytes HMAC key.
 * It is stored in the OpenShift Secret encrypted with the RSA public key (OAEP-SHA-256, Base64 text).
 */
public final class KeyBundle {

    private static final int KEY_BYTES = 32;

    private final byte[] bytes;

    private KeyBundle(byte[] bytes) {
        this.bytes = bytes;
    }

    /** Generates a new random AES key and a separate random HMAC key. */
    public static KeyBundle generate() {
        byte[] bytes = new byte[2 * KEY_BYTES];
        new SecureRandom().nextBytes(bytes);
        return new KeyBundle(bytes);
    }

    /** Decrypts the bundle with the RSA private key (done once, when the application starts). */
    public static KeyBundle decrypt(String encryptedBundle, RSAPrivateKey privateKey) {
        byte[] bytes;
        try {
            bytes = RsaOaep.decrypt(privateKey, Base64.getMimeDecoder().decode(encryptedBundle));
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "The key bundle cannot be decrypted, check that it was encrypted for this RSA key", e);
        }
        if (bytes.length != 2 * KEY_BYTES) {
            throw new IllegalArgumentException("The key bundle must be exactly 64 bytes");
        }
        return new KeyBundle(bytes);
    }

    /** Encrypts the bundle with the RSA public key. */
    public String encrypt(RSAPublicKey publicKey) {
        return Base64.getEncoder().encodeToString(RsaOaep.encrypt(publicKey, bytes));
    }

    SecretKey aesKey() {
        return new SecretKeySpec(Arrays.copyOfRange(bytes, 0, KEY_BYTES), "AES");
    }

    SecretKey hmacKey() {
        return new SecretKeySpec(Arrays.copyOfRange(bytes, KEY_BYTES, 2 * KEY_BYTES), "HmacSHA256");
    }
}
