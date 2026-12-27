package org.aca.security.encryption;

import java.security.GeneralSecurityException;
import java.security.Key;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.MGF1ParameterSpec;

import javax.crypto.Cipher;
import javax.crypto.spec.OAEPParameterSpec;
import javax.crypto.spec.PSource;

/**
 * RSA encryption with OAEP-SHA-256, used only for small secrets (the key bundle and the AES key).
 * SHA-256 is set for both OAEP and MGF1, because Java uses SHA-1 for MGF1 by default.
 */
final class RsaOaep {

    private static final OAEPParameterSpec OAEP_SHA_256 = new OAEPParameterSpec(
            "SHA-256", "MGF1", MGF1ParameterSpec.SHA256, PSource.PSpecified.DEFAULT);

    private RsaOaep() {
    }

    static byte[] encrypt(RSAPublicKey key, byte[] data) {
        try {
            return run(Cipher.ENCRYPT_MODE, key, data);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("RSA encryption failed", e);
        }
    }

    static byte[] decrypt(RSAPrivateKey key, byte[] data) throws GeneralSecurityException {
        return run(Cipher.DECRYPT_MODE, key, data);
    }

    private static byte[] run(int mode, Key key, byte[] data) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("RSA/ECB/OAEPPadding");
        cipher.init(mode, key, OAEP_SHA_256);
        return cipher.doFinal(data);
    }
}
