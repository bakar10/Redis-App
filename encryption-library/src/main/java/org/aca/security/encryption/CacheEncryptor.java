package org.aca.security.encryption;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.interfaces.RSAPrivateCrtKey;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Protects Redis keys and values. Thread safe: create one instance and share it.
 * <ul>
 * <li>Redis key: HMAC-SHA-256. The same key always gives the same result, so it can be looked up.
 * It is one-way: the caller already knows the original key.</li>
 * <li>Redis value: AES-256-GCM, with a new random IV for every value.</li>
 * </ul>
 * Stored value: {@code v1.<AES key encrypted with RSA>.<IV>.<encrypted value>.<HMAC of the previous parts>}
 */
public final class CacheEncryptor {

    private static final String VERSION = "v1";
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final int MAX_KNOWN_AES_KEYS = 100;

    private final RSAPrivateCrtKey privateKey;
    private final SecretKey aesKey;
    private final SecretKey hmacKey;
    private final String encryptedAesKey;
    private final SecureRandom random = new SecureRandom();

    /**
     * AES keys already recovered with RSA. RSA decryption is slow, so it runs once per encrypted
     * AES key (one per application start), not once per Redis read.
     */
    private final Map<String, SecretKey> knownAesKeys = new LinkedHashMap<String, SecretKey>(16, 0.75f, true) {
        private static final long serialVersionUID = 1L;

        @Override
        protected boolean removeEldestEntry(Map.Entry<String, SecretKey> eldest) {
            return size() > MAX_KNOWN_AES_KEYS;
        }
    };

    public CacheEncryptor(KeyBundle bundle, RSAPrivateCrtKey privateKey) {
        this.privateKey = privateKey;
        this.aesKey = bundle.aesKey();
        this.hmacKey = bundle.hmacKey();
        this.encryptedAesKey = encode(RsaOaep.encrypt(RsaKeys.publicKeyOf(privateKey), aesKey.getEncoded()));
        this.knownAesKeys.put(encryptedAesKey, aesKey);
    }

    /** Creates the encryptor from the two entries of the OpenShift Secret. */
    public static CacheEncryptor fromSecret(String privateKeyPem, String encryptedBundle) {
        RSAPrivateCrtKey privateKey = RsaKeys.parsePrivateKey(privateKeyPem);
        return new CacheEncryptor(KeyBundle.decrypt(encryptedBundle, privateKey), privateKey);
    }

    /** Returns the key to use in Redis instead of the original one. */
    public String protectKey(String key) {
        return encode(hmac("key:" + key));
    }

    /** Encrypts a value. The original key is needed again to decrypt it, so values cannot be swapped. */
    public String encryptValue(String key, String value) {
        byte[] iv = new byte[IV_BYTES];
        random.nextBytes(iv);
        byte[] encrypted;
        try {
            encrypted = aes(Cipher.ENCRYPT_MODE, aesKey, iv, key, value.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("AES encryption failed", e);
        }
        String content = VERSION + "." + encryptedAesKey + "." + encode(iv) + "." + encode(encrypted);
        return content + "." + encode(hmac("value:" + content));
    }

    /**
     * Decrypts a value stored under the given original key.
     * @throws DecryptionException if the payload was changed or belongs to another key
     */
    public String decryptValue(String key, String payload) {
        String[] parts = payload.split("\\.", -1);
        if (parts.length != 5 || !VERSION.equals(parts[0])) {
            throw new DecryptionException("Unknown payload format");
        }
        try {
            // Checked first: only this service can create a valid HMAC, anyone can use the RSA public key
            String content = payload.substring(0, payload.lastIndexOf('.'));
            if (!MessageDigest.isEqual(hmac("value:" + content), decode(parts[4]))) {
                throw new DecryptionException("The payload was changed or was encrypted with another key bundle");
            }
            byte[] value = aes(Cipher.DECRYPT_MODE, recoverAesKey(parts[1]), decode(parts[2]), key, decode(parts[3]));
            return new String(value, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new DecryptionException("The payload cannot be decrypted with this key", e);
        }
    }

    private SecretKey recoverAesKey(String encryptedKey) throws GeneralSecurityException {
        synchronized (knownAesKeys) {
            SecretKey known = knownAesKeys.get(encryptedKey);
            if (known == null) {
                known = new SecretKeySpec(RsaOaep.decrypt(privateKey, decode(encryptedKey)), "AES");
                knownAesKeys.put(encryptedKey, known);
            }
            return known;
        }
    }

    private static byte[] aes(int mode, SecretKey aesKey, byte[] iv, String key, byte[] data)
            throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, aesKey, new GCMParameterSpec(TAG_BITS, iv));
        cipher.updateAAD(key.getBytes(StandardCharsets.UTF_8));
        return cipher.doFinal(data);
    }

    private byte[] hmac(String text) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(hmacKey);
            return mac.doFinal(text.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA-256 failed", e);
        }
    }

    private static String encode(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static byte[] decode(String text) {
        return Base64.getUrlDecoder().decode(text);
    }
}
