# ACA security: encryption service and token service

## What it does and why
ACA services keep personal data in a Redis cache and call each other with access tokens. This project provides both protections once, for all services:
- **Encryption:** nothing readable is stored in Redis. Keys are hashed and values are encrypted.
- **Tokens:** services get signed JWT access tokens (OAuth2 client credentials) and check them.

| Module | What it is |
|---|---|
| `encryption-library` | Key bundle, Redis key/value protection. Plain Java, no dependencies. |
| `token-library` | JWT creation, validation, JWKS. Needs `encryption-library` and `nimbus-jose-jwt`. |
| `encryption-service` | `POST /encrypt`, `POST /decrypt` |
| `token-service` | `POST /token`, `POST /introspect`, `GET /jwks` |

Other folders: `use-in-your-service` (two classes to copy into your service), `key-generator` (creates the keys), `openshift` (deployment files), `docs` (test report).

**Your services use the two libraries directly, with no API call (section 4).** The two microservices are only for callers that cannot use a Java library.

Both libraries are Java 8 bytecode, so Fuse services can use them too. The services are Spring Boot 3 / Java 17.

## How the parts fit together
```
                 OpenShift Secret "aca-security-keys"
                 private-key.pem + key-bundle.enc
                                |
          mounted in            v            mounted in
  +---------------------------------------------------------------+
  |                                                               |
  |  Your Java service                  Microservices (optional)  |
  |  +---------------------------+      +----------------------+  |
  |  | EncryptedCache            |      | encryption-service   |  |
  |  |   -> encryption-library   |      |   -> encryption-     |  |
  |  | TokenService              |      |      library         |  |
  |  |   -> token-library        |      +----------------------+  |
  |  |        -> encryption-     |      | token-service        |  |
  |  |           library         |      |   -> token-library   |  |
  |  +-------------+-------------+      +----------^-----------+  |
  +----------------|-------------------------------|--------------+
                   v                               |
                 Redis                 callers without the Java library
          (only protected data)                 (HTTP)
```

## Libraries or APIs?
| Use | When |
|---|---|
| **Libraries** (preferred) | Your service is Java 8 or newer. No network call, and clear data never leaves the service. |
| **APIs** | The caller cannot use a Java library. Clear data and client secrets travel over the network to the service. |

## How encryption works
The key bundle holds 64 random bytes: a 32-byte AES key and a 32-byte HMAC key. It is stored encrypted with the RSA public key (OAEP-SHA-256). At start, `CacheEncryptor` decrypts it once with the RSA private key.

- **Redis key** (`protectKey`): HMAC-SHA-256 of the original key. The same input always gives the same result, so the entry can be found again. It is one-way: the original key cannot be calculated from it.
- **Redis value** (`encryptValue`): AES-256-GCM with a new random IV each time. The original key is bound to the value, so a value copied to another key cannot be decrypted.
- **Stored format:** `v1.<AES key encrypted with RSA>.<IV>.<encrypted value>.<HMAC>`
- **HMAC:** checked before decryption. It proves that a holder of the key bundle wrote the value and that nothing was changed.

`decryptValue` throws `DecryptionException` for a wrong key or a changed value. `EncryptedCache` then returns `null`, as if there was no cached value.

## How tokens work
`TokenService` creates JWTs signed with RS256 by the RSA private key. A token carries `iss`, `sub`, `aud`, `client_id`, `scope`, `jti`, `iat`, `nbf` and `exp`.

| Endpoint | What it does | Who can call it |
|---|---|---|
| `POST /token` | Gives a client a token for the scopes it asks for (`client_credentials` grant) | A client with its id and secret (Basic authentication) |
| `POST /introspect` | Says whether a token is valid: `{"active": true, ...}` or `{"active": false}` | Any registered client |
| `GET /jwks` | Publishes the public key, so others can check signatures | Anyone |

**Clients:** `citizen-service`, `assets-service`, `debts-service` and `users-service`. Each may ask for the scopes `cache.encrypt` and `cache.decrypt`; its tokens live 15 minutes. `encryption-service` requires `cache.encrypt` for `/encrypt` and `cache.decrypt` for `/decrypt`.

## 1. Build
Set `spring.boot.version` in the parent `pom.xml` to the version your other Spring Boot 3 services use.

On the machine with internet, download everything into an empty folder, then copy its content into the work PC's `.m2\repository`:
```
mvn clean install "-Dmaven.repo.local=C:\m2-security"
```
On the work PC, install the two libraries into the local Maven repository, so your services can find them:
```
mvn clean install -o -pl encryption-library,token-library
```
To build the microservices too: `mvn clean package -o`

Notes for the offline PC:
- Use the same Maven version on both machines (tested with 3.9.9). Another version may need other plugin versions.
- The downloaded folder does not contain `spring-boot-starter-data-redis`, which services using `EncryptedCache` need. Check that the work PC already has it.

## 2. Create the keys (once per environment)
Double-click `key-generator\generate-keys.bat` on your work PC (needs only Java, no internet).
It creates, in `key-generator\keys`:
- `private-key.pem`: a new RSA 2048 key
- `key-bundle.enc`: a random AES key and a random HMAC key, encrypted with the RSA key (OAEP-SHA-256)

It never replaces existing keys. For production, move the `keys` folder away first and run it again: test and production must have different keys.
Do not commit these files or send them in chat.

## 3. OpenShift Secret
```
oc create secret generic aca-security-keys -n deploy --from-file=key-generator\keys
```
Delete the local `keys` folder afterwards, once the keys are backed up somewhere safe: without them, cached values cannot be read.

## 4. Use the libraries in your service (no API call)
1. In the service's `pom.xml`:
```xml
<dependency>
    <groupId>org.aca.security</groupId>
    <artifactId>encryption-library</artifactId>
    <version>1.0.0</version>
</dependency>
<!-- only if the service creates or validates tokens -->
<dependency>
    <groupId>org.aca.security</groupId>
    <artifactId>token-library</artifactId>
    <version>1.0.0</version>
</dependency>
```
2. Copy `SecurityLibraryConfig.java` and `EncryptedCache.java` from `use-in-your-service` into the service, and fix the `package` line. `EncryptedCache` needs `spring-boot-starter-data-redis`. The keys are read from `/etc/aca-keys` (property `aca.keys.dir`).
3. Mount the Secret in the service's `src/main/jkube/deployment.yml`:
```yaml
spec:
  template:
    spec:
      containers:
        - name: citizen-api        # the existing container
          volumeMounts:
            - name: aca-keys
              mountPath: /etc/aca-keys
              readOnly: true
      volumes:
        - name: aca-keys
          secret:
            secretName: aca-security-keys
```
4. **Set the Redis timeouts** in the service's `application.yml`. Without them, each cache call can block for 60 seconds when Redis stops.

Spring Boot 3:
```yaml
spring:
  data:
    redis:
      timeout: 1s
      connect-timeout: 1s
```
Fuse services (Spring Boot 2), where the property names are different:
```yaml
spring:
  redis:
    timeout: 1s
    connect-timeout: 1s
```
5. Use it:
```java
String json = cache.get("citizen:" + nationalId);
if (json == null) {
    json = loadFromDatabase(nationalId);
    cache.put("citizen:" + nationalId, json, Duration.ofHours(1));
}
```
Tokens:
```java
String jwt = tokenService.generate("citizen-service", Arrays.asList("cache.encrypt"), Duration.ofMinutes(15)).serialize();
JWTClaimsSet claims = tokenService.validate(jwt); // InvalidTokenException if not valid
```

## 5. Deploy the microservices (optional)
Create the client secrets, one per service (`{noop}` means clear text; use a `{bcrypt}` hash for production):
```
oc create secret generic aca-token-clients -n NAMESPACE --from-literal=citizen-service={noop}SECRET1 --from-literal=assets-service={noop}SECRET2 --from-literal=debts-service={noop}SECRET3 --from-literal=users-service={noop}SECRET4
```
Build the images the way you do for the other services, set `image:` in `openshift/*.yml`, then:
```
oc apply -n NAMESPACE -f openshift
```

### Run them on your PC
Build first, create test keys in a folder outside the project, then set these environment variables in both terminals:

| Variable | Value |
|---|---|
| `KEYS_DIR` | the folder with the test keys |
| `TOKEN_ISSUER` | `http://localhost:8081` |
| `TOKEN_JWKS_URI` | `http://localhost:8081/jwks` |
| `CITIZEN_SERVICE_SECRET`, `ASSETS_SERVICE_SECRET`, `DEBTS_SERVICE_SECRET`, `USERS_SERVICE_SECRET` | `{noop}` followed by a test secret |

```
java -jar token-service/target/token-service-1.0.0.jar --server.port=8081
java -jar encryption-service/target/encryption-service-1.0.0.jar --server.port=8082
```

## 6. Test the microservices
Get a token (Postman: Basic Auth with the client id and secret, body `x-www-form-urlencoded`):
```
curl -u citizen-service:SECRET -d grant_type=client_credentials -d "scope=cache.encrypt cache.decrypt" http://token-service:8080/token
```
Check it:
```
curl -u citizen-service:SECRET -d token=TOKEN http://token-service:8080/introspect
```
Encrypt, with header `Authorization: Bearer TOKEN` and `Content-Type: application/json`:
```
POST http://encryption-service:8080/encrypt
{"key": "citizen:123", "value": "{\"name\":\"test\"}"}
```
returns `redisKey` and `redisValue`. Decrypt:
```
POST http://encryption-service:8080/decrypt
{"key": "citizen:123", "redisValue": "v1...."}
```

| Test | Expected |
|---|---|
| Wrong client secret on /token | 401 |
| Scope not allowed for the client | 400 `invalid_scope` |
| Changed or expired token on /introspect | 200 `{"active": false}` |
| /encrypt without a token | 401 |
| /decrypt with a token that has only `cache.encrypt` | 403 |
| /decrypt with another key or a changed value | 422 |

## 7. Design notes
- **Redis key:** HMAC-SHA-256, one-way. The caller already knows the original key.
- **Redis value:** AES-256-GCM. The RSA-encrypted AES key is stored with each value, as required. RSA decryption runs once per encrypted AES key and the result stays in memory, so reads stay fast.
- **HMAC on the value:** anyone can encrypt with an RSA public key, so the HMAC proves the value was written by our service.
- **/introspect** validates the token itself instead of looking it up in memory, so it works with several pods and after restarts. The cost: a token cannot be cancelled before it expires (15 minutes).
- **Clients** are in `token-service/src/main/resources/application.yml`, with grant type, scopes and lifetime per client.
- **Same RSA key for encryption and tokens,** as required. Every service that uses the encryption library holds this key, so it could also create tokens. For production, use a second RSA key for tokens.
- **Changing the RSA key or the bundle** makes old cached values unreadable: clear the cache when you do it.

## 8. Known limits
- A token cannot be cancelled before it expires.
- Expired tokens are still accepted for a short time, to allow for clock differences: 5 seconds in the library and `/introspect`, 60 seconds in `encryption-service` (Spring Security default).
- The token's audience (`aud`) is not checked.
- Clients are not separated from each other in the cache API: any client with `cache.decrypt` can decrypt a value of any key that it knows.
- The services use plain HTTP. Add TLS, or keep them inside a trusted network.
- One RSA key is used for both encryption and tokens (see design notes).
- There is no key rotation: after a key change the cache starts empty.
- While Redis is down, every cache call still waits for the timeout and logs a warning.
- The repository has no automated tests.
- Not tested: a real Redis server or cluster, deployment on OpenShift, and Fuse.

## Test report
See [docs/TEST_REPORT.md](docs/TEST_REPORT.md) (also as [Word](docs/TEST_REPORT.docx)).
