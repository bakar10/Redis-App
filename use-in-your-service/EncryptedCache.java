package CHANGE.ME; // a package that your service scans

import java.time.Duration;

import org.aca.security.encryption.CacheEncryptor;
import org.aca.security.encryption.DecryptionException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/** Redis cache with protected keys and values. If Redis is down, the service continues without the cache. */
@Component
public class EncryptedCache {

    private static final Logger LOG = LoggerFactory.getLogger(EncryptedCache.class);

    private final StringRedisTemplate redis;
    private final CacheEncryptor encryptor;

    public EncryptedCache(StringRedisTemplate redis, CacheEncryptor encryptor) {
        this.redis = redis;
        this.encryptor = encryptor;
    }

    /** Returns the cached value, or null if there is none. */
    public String get(String key) {
        try {
            String encrypted = redis.opsForValue().get(encryptor.protectKey(key));
            return encrypted == null ? null : encryptor.decryptValue(key, encrypted);
        } catch (DataAccessException | DecryptionException e) {
            LOG.warn("Cache read failed, continuing without the cache", e);
            return null;
        }
    }

    public void put(String key, String value, Duration lifetime) {
        try {
            redis.opsForValue().set(encryptor.protectKey(key), encryptor.encryptValue(key, value), lifetime);
        } catch (DataAccessException e) {
            LOG.warn("Cache write failed, continuing without the cache", e);
        }
    }
}
