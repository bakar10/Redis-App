# ACA security: test report

## Summary

**What was tested.** We tested the build, key generation, the two Java libraries, the Redis cache classes, both microservices with real HTTP calls, and the offline build. Only fake data and temporary keys were used.

| | |
|---|---|
| Date | 27 December 2026 |
| Test PC | Windows 11 |
| Java | 21.0.5 (Temurin); libraries also run on Java 1.8.0_431 |
| Maven | 3.9.9 |
| Spring Boot | 3.4.1; Redis settings also checked on 2.7.18 |
| Result | 52 cases: 48 passed, 1 failed, 3 not tested |

**Conclusion.** The project is ready to move to the offline PC.

One case failed: when Redis stops while a service runs, each cache call blocks for about 60 seconds. Setting the Redis timeouts fixes this (RED-06, RED-07). Every service that uses EncryptedCache must add these settings.

Not tested: a real Redis (a small stand-in server was used instead), deployment on OpenShift, and Fuse. Test these before production.

The test programs and the stand-in server were written for this test and are not part of the repository. Tokens, client secrets and keys are shown as `<hidden>`.

## Overview

| ID | Test | Result |
|---|---|---|
| BLD-01 | Java and Maven versions | PASS |
| BLD-02 | Full build into an empty Maven repository | PASS |
| KEY-01 | Create new keys | PASS |
| KEY-02 | Existing keys are not replaced | PASS |
| KEY-03 | generate-keys.bat | PASS |
| KEY-04 | Shipped key-generator.jar matches the source | PASS |
| ENC-01 | Encrypt and decrypt text | PASS |
| ENC-02 | Encrypt and decrypt Arabic text | PASS |
| ENC-03 | Encrypt and decrypt a large JSON | PASS |
| ENC-04 | Protected Redis key | PASS |
| ENC-05 | Decrypt with another cache key | PASS |
| ENC-06 | Decrypt with another key bundle | PASS |
| ENC-07 | Changed value | PASS |
| ENC-08 | Text that is not a payload | PASS |
| ENC-09 | Libraries run on Java 8 | PASS |
| TOK-01 | Valid token | PASS |
| TOK-02 | Changed token | PASS |
| TOK-03 | Unsigned token (alg none) | PASS |
| TOK-04 | Expired token | PASS |
| TOK-05 | Token from another issuer | PASS |
| TOK-06 | Token signed by another key | PASS |
| RED-01 | Put and get | PASS |
| RED-02 | No clear text is sent to Redis | PASS |
| RED-03 | Changed value in the cache | PASS |
| RED-04 | Redis not running at all | PASS |
| RED-05 | Redis stops while the app runs (default settings) | **FAIL** |
| RED-06 | Fix: timeouts of 1 s, Spring Boot 3 | PASS |
| RED-07 | Fix: timeouts of 1 s, Spring Boot 2.7 property names | PASS |
| RED-08 | Real Redis | **NOT TESTED** |
| RED-09 | Inside a Fuse service | **NOT TESTED** |
| TSV-01 | Health | PASS |
| TSV-02 | Token for all 4 clients | PASS |
| TSV-03 | Wrong client secret | PASS |
| TSV-04 | Scope not allowed | PASS |
| TSV-05 | Introspect a valid token | PASS |
| TSV-06 | Introspect a changed token | PASS |
| TSV-07 | Introspect an expired token | PASS |
| TSV-08 | Public keys on /jwks | PASS |
| TSV-09 | Old token after a restart | PASS |
| TSV-10 | Deployment on OpenShift | **NOT TESTED** |
| ESV-01 | Health | PASS |
| ESV-02 | Encrypt | PASS |
| ESV-03 | Decrypt | PASS |
| ESV-04 | Large value | PASS |
| ESV-05 | No token | PASS |
| ESV-06 | Expired or changed token | PASS |
| ESV-07 | Missing scope | PASS |
| ESV-08 | Another key or changed value | PASS |
| ESV-09 | Logs contain no secrets or data | PASS |
| OFF-01 | Full build offline | PASS |
| OFF-02 | Install only the libraries offline | PASS |
| OFF-03 | Package everything offline | PASS |

## Build

### BLD-01: Java and Maven versions

**Status: PASS**

**Purpose:** The services need Java 17 or newer.

**Steps:**

```text
1. java -version
2. mvn -version
```

**Input:** `None`

**Expected result:** `Java 17 or newer, and Maven works`

**Actual result:**

```text
openjdk version "21.0.5" 2024-10-15 LTS
Apache Maven 3.9.9 (8e8579a9e76f7d015ee5ec7bfcdc97d260186937)
```

### BLD-02: Full build into an empty Maven repository

**Status: PASS**

**Purpose:** Shows that everything needed can be downloaded once and copied to the offline PC.

**Steps:**

```text
1. mvn clean install "-Dmaven.repo.local=C:\m2-security" (the folder did not exist before)
```

**Input:** `Project source`

**Expected result:** `All 4 modules build`

**Actual result:**

```text
[INFO] encryption-library ................................. SUCCESS [ 44.007 s]
[INFO] token-library ...................................... SUCCESS [  2.937 s]
[INFO] aca-security ....................................... SUCCESS [  0.032 s]
[INFO] encryption-service ................................. SUCCESS [ 23.666 s]
[INFO] token-service ...................................... SUCCESS [  2.499 s]
[INFO] BUILD SUCCESS
[INFO] Total time:  01:23 min
Warnings: Java says that compiling for Java 8 is obsolete (the two libraries). The build still passes.
```

## Key generation

### KEY-01: Create new keys

**Status: PASS**

**Purpose:** Every environment needs its own RSA key and key bundle.

**Steps:**

```text
1. java -jar key-generator/key-generator.jar <temp>/keys
```

**Input:** `An empty folder`

**Expected result:** `private-key.pem and key-bundle.enc are created`

**Actual result:**

```text
Ready: <temp>\keys\private-key.pem and <temp>\keys\key-bundle.enc
exit=0
key-bundle.enc
private-key.pem
```

### KEY-02: Existing keys are not replaced

**Status: PASS**

**Purpose:** Replacing keys would make all cached values unreadable.

**Steps:**

```text
1. Run the same command a second time
2. Compare the SHA-256 of both files before and after
```

**Input:** `The folder from KEY-01`

**Expected result:** `The tool refuses and changes nothing`

**Actual result:**

```text
<temp>\keys\key-bundle.enc already exists, nothing was changed
exit=1
files unchanged
```

### KEY-03: generate-keys.bat

**Status: PASS**

**Purpose:** This is the way the README tells people to create keys.

**Steps:**

```text
1. Copy generate-keys.bat and key-generator.jar to a temporary folder
2. Run generate-keys.bat
```

**Input:** `An empty folder`

**Expected result:** `Both files are created in the keys folder`

**Actual result:**

```text
Ready: keys\private-key.pem and keys\key-bundle.enc
Press any key to continue . . . 
files: key-bundle.enc, private-key.pem
```

### KEY-04: Shipped key-generator.jar matches the source

**Status: PASS**

**Purpose:** The jar is kept in Git, so it must contain the same code as the source.

**Steps:**

```text
1. Unpack key-generator.jar and the freshly built encryption-library jar
2. Compare the class files, then compare their code with javap -p -c -constants (constant pool numbers ignored)
```

**Input:** `The two jar files`

**Expected result:** `Same code`

**Actual result:**

```text
The class files are not byte-for-byte identical (the manifest of the shipped jar shows another JDK build, and the Maven build adds local variable debug data). The instructions and constants of all 7 classes are the same.
```

## Encryption library

### ENC-01: Encrypt and decrypt text

**Status: PASS**

**Purpose:** The basic function of the cache.

**Steps:**

```text
1. Test program on Java 8: java -cp <test jar and libraries> t.Main <temp>/keys
2. enc.encryptValue("citizen:123", value), then decryptValue on the same and on a second instance
```

**Input:** `{"name":"test"}`

**Expected result:** `The same value comes back`

**Actual result:**

```text
Both decrypted values were equal to the input.
```

### ENC-02: Encrypt and decrypt Arabic text

**Status: PASS**

**Purpose:** Arabic names must not be damaged.

**Steps:**

```text
1. Test program on Java 8: java -cp <test jar and libraries> t.Main <temp>/keys
2. enc.encryptValue("citizen:123", value), then decryptValue on the same and on a second instance
```

**Input:** `محمد اختبار - fake`

**Expected result:** `The same value comes back`

**Actual result:**

```text
Both decrypted values were equal to the input.
```

### ENC-03: Encrypt and decrypt a large JSON

**Status: PASS**

**Purpose:** Cached documents can be large.

**Steps:**

```text
1. Test program on Java 8: java -cp <test jar and libraries> t.Main <temp>/keys
2. enc.encryptValue("citizen:123", value), then decryptValue on the same and on a second instance
```

**Input:** `Fake JSON with Arabic text, 60,719 bytes`

**Expected result:** `The same value comes back`

**Actual result:**

```text
Both decrypted values were equal to the input.
```

### ENC-04: Protected Redis key

**Status: PASS**

**Purpose:** The same key must be found again, and must not show the original key.

**Steps:**

```text
1. Test program on Java 8: java -cp <test jar and libraries> t.Main <temp>/keys
2. enc.protectKey(key)
```

**Input:** `citizen:123 and citizen:124`

**Expected result:** `Same result for the same key, different for another key, original not visible`

**Actual result:**

```text
All three conditions were true.
```

### ENC-05: Decrypt with another cache key

**Status: PASS**

**Purpose:** A value copied to another Redis key must not be readable.

**Steps:**

```text
1. Test program on Java 8: java -cp <test jar and libraries> t.Main <temp>/keys
2. enc.decryptValue("citizen:999", payload)
```

**Input:** `A value encrypted for citizen:123`

**Expected result:** `DecryptionException`

**Actual result:**

```text
decrypt with another cache key: DecryptionException: The payload cannot be decrypted with this key
```

### ENC-06: Decrypt with another key bundle

**Status: PASS**

**Purpose:** Keys from another environment must not work.

**Steps:**

```text
1. Test program on Java 8: java -cp <test jar and libraries> t.Main <temp>/keys
2. Create a second CacheEncryptor with a new RSA key and bundle, then decryptValue
```

**Input:** `A value encrypted with the first bundle`

**Expected result:** `DecryptionException`

**Actual result:**

```text
decrypt with another key bundle: DecryptionException: The payload was changed or was encrypted with another key bundle
```

### ENC-07: Changed value

**Status: PASS**

**Purpose:** Detects any change of the stored value.

**Steps:**

```text
1. Test program on Java 8: java -cp <test jar and libraries> t.Main <temp>/keys
2. Change one character in each of the 5 parts, then decryptValue
```

**Input:** `A valid payload, changed`

**Expected result:** `DecryptionException every time`

**Actual result:**

```text
changed version: DecryptionException: Unknown payload format
changed encrypted AES key: DecryptionException: The payload was changed or was encrypted with another key bundle
changed IV: DecryptionException: The payload was changed or was encrypted with another key bundle
changed encrypted data: DecryptionException: The payload was changed or was encrypted with another key bundle
changed HMAC: DecryptionException: The payload was changed or was encrypted with another key bundle
```

### ENC-08: Text that is not a payload

**Status: PASS**

**Purpose:** Old or foreign Redis data must be refused cleanly.

**Steps:**

```text
1. Test program on Java 8: java -cp <test jar and libraries> t.Main <temp>/keys
2. enc.decryptValue("citizen:123", "hello")
```

**Input:** `hello`

**Expected result:** `DecryptionException`

**Actual result:**

```text
garbage payload: DecryptionException: Unknown payload format
```

### ENC-09: Libraries run on Java 8

**Status: PASS**

**Purpose:** The Fuse services use Java 8.

**Steps:**

```text
1. Build the test program with maven.compiler.release 8
2. Run it on the Java 8 runtime, then on Java 21
```

**Input:** `All checks in ENC and TOK`

**Expected result:** `All checks pass on both`

**Actual result:**

```text
Java 1.8.0_431: 25 of 25 checks passed
Java 21.0.5: 25 of 25 checks passed
```

## Token library

### TOK-01: Valid token

**Status: PASS**

**Purpose:** A correct token must be accepted.

**Steps:**

```text
1. Test program on Java 8: java -cp <test jar and libraries> t.Main <temp>/keys
2. tokens.generate("citizen-service", ["cache.encrypt"], 15 minutes), then tokens.validate(jwt)
```

**Input:** `Client citizen-service`

**Expected result:** `The claims are returned`

**Actual result:**

```text
validate returned subject citizen-service.
```

### TOK-02: Changed token

**Status: PASS**

**Purpose:** A changed token must be refused.

**Steps:**

```text
1. Test program on Java 8: java -cp <test jar and libraries> t.Main <temp>/keys
2. Change one character in the header, claims or signature, then validate
```

**Input:** `A valid token, changed`

**Expected result:** `InvalidTokenException`

**Actual result:**

```text
changed token header: InvalidTokenException: Invalid token
changed token claims: InvalidTokenException: Invalid token
changed token signature: InvalidTokenException: Invalid token
```

### TOK-03: Unsigned token (alg none)

**Status: PASS**

**Purpose:** A known attack on JWT.

**Steps:**

```text
1. Test program on Java 8: java -cp <test jar and libraries> t.Main <temp>/keys
2. Replace the header with {"alg":"none"} and remove the signature, then validate
```

**Input:** `Unsigned token <hidden>`

**Expected result:** `InvalidTokenException`

**Actual result:**

```text
unsigned (alg none) token: InvalidTokenException: Invalid token
```

### TOK-04: Expired token

**Status: PASS**

**Purpose:** Old tokens must stop working.

**Steps:**

```text
1. Test program on Java 8: java -cp <test jar and libraries> t.Main <temp>/keys
2. Token that expired 60 s ago
3. Token with 1 s lifetime, validated again after 8 s (5 s clock difference is allowed)
```

**Input:** `Expired tokens <hidden>`

**Expected result:** `InvalidTokenException`

**Actual result:**

```text
expired token (exp 60s ago): InvalidTokenException: Invalid token
expired token (1s lifetime, after 8s): InvalidTokenException: Invalid token
```

### TOK-05: Token from another issuer

**Status: PASS**

**Purpose:** Tokens of another environment must be refused.

**Steps:**

```text
1. Test program on Java 8: java -cp <test jar and libraries> t.Main <temp>/keys
2. Validate a token created with issuer http://other
```

**Input:** `Token <hidden>`

**Expected result:** `InvalidTokenException`

**Actual result:**

```text
token from another issuer: InvalidTokenException: Invalid token
```

### TOK-06: Token signed by another key

**Status: PASS**

**Purpose:** Only our key may create tokens.

**Steps:**

```text
1. Test program on Java 8: java -cp <test jar and libraries> t.Main <temp>/keys
2. Validate a token signed with a new RSA key
```

**Input:** `Token <hidden>`

**Expected result:** `InvalidTokenException`

**Actual result:**

```text
token signed by another RSA key: InvalidTokenException: Invalid token
```

## Redis cache

### RED-01: Put and get

**Status: PASS**

**Purpose:** The normal use of the cache.

**Steps:**

```text
1. Spring Boot 3.4.1 test app with SecurityLibraryConfig and EncryptedCache from use-in-your-service (only the package line changed)
2. cache.put(key, value, 5 minutes), then cache.get(key); get of a missing key
```

**Input:** `key citizen:FAKE-000111, value {"name":"FAKE Person اختبار"}, lifetime 5 minutes`

**Expected result:** `get returns the value; a missing key gives null`

**Actual result:**

```text
Stand-in server used, not a real Redis.
get returned the same value. The missing key returned null.
```

### RED-02: No clear text is sent to Redis

**Status: PASS**

**Purpose:** The main goal: data in Redis must not be readable.

**Steps:**

```text
1. Record every byte the app sends to the stand-in
2. Search it for citizen:, FAKE, Person, {"name and the Arabic text
```

**Input:** `key citizen:FAKE-000111, value {"name":"FAKE Person اختبار"}, lifetime 5 minutes`

**Expected result:** `None of them is found, and the value is stored with a lifetime`

**Actual result:**

```text
Stand-in server used, not a real Redis.
None of them was found. SET was sent with EX 300.
```

Sent by the app (long encoded text shortened):

```text
*2 $5 HELLO $1 3 *4 $6 CLIENT $7 SETINFO $8 lib-name $7 Lettuce *4 $6 CLIENT $7 SETINFO $7 lib-ver $21 6.4.1.RELEASE/08096cf *1 $4 PING *5 $3 SET $43 <base64> $475 <base64> $2 EX $3 300 *2 $3 GET $43 <base64> *2 $3 GET $43 <base64> 
```

Stored:

```text
stored key=<hidden> value=v1.<hidden> (475 chars)
```

### RED-03: Changed value in the cache

**Status: PASS**

**Purpose:** A changed cache entry must not reach the service.

**Steps:**

```text
1. Replace the stored value with v1.tampered
2. cache.get(key)
```

**Input:** `key citizen:FAKE-000111, value {"name":"FAKE Person اختبار"}, lifetime 5 minutes`

**Expected result:** `get returns null`

**Actual result:**

```text
Stand-in server used, not a real Redis.
get returned null.
```

### RED-04: Redis not running at all

**Status: PASS**

**Purpose:** The service must work without the cache.

**Steps:**

```text
1. Start the app with nothing listening on port 6379
2. put, then get
```

**Input:** `key citizen:FAKE-000111, value {"name":"FAKE Person اختبار"}, lifetime 5 minutes`

**Expected result:** `No error, get returns null`

**Actual result:**

```text
put: no exception, 299 ms
get: returned null, 3 ms
```

### RED-05: Redis stops while the app runs (default settings)

**Status: FAIL**

**Purpose:** A Redis outage must not stop the service.

**Steps:**

```text
1. After a successful put and get, stop the stand-in
2. put, then get, with no timeout settings
```

**Input:** `key citizen:FAKE-000111, value {"name":"FAKE Person اختبار"}, lifetime 5 minutes`

**Expected result:** `The app continues, without a long delay`

**Actual result:**

```text
Stand-in server used, not a real Redis.
Spring Boot 3.4.1:
put: no exception, 60010 ms
get: returned null, 60005 ms
Spring Boot 2.7.18:
put: no exception, 60010 ms
get: returned null, 60003 ms

There were no errors, but each call was blocked for about 60 seconds.
Cause: the Redis client's default command timeout is 60 s, and neither the README nor the copied classes changed it.
Fix: set the timeouts in the service (README). Results after the fix: RED-06 and RED-07.
```

### RED-06: Fix: timeouts of 1 s, Spring Boot 3

**Status: PASS**

**Purpose:** Checks the fix for RED-05.

**Steps:**

```text
1. spring.data.redis.timeout=1s
2. spring.data.redis.connect-timeout=1s
3. Repeat RED-05
```

**Input:** `key citizen:FAKE-000111, value {"name":"FAKE Person اختبار"}, lifetime 5 minutes`

**Expected result:** `Each call returns after about 1 s`

**Actual result:**

```text
Stand-in server used, not a real Redis.
put: no exception, 1018 ms
get: returned null, 1013 ms
```

### RED-07: Fix: timeouts of 1 s, Spring Boot 2.7 property names

**Status: PASS**

**Purpose:** The Fuse services use Spring Boot 2, which has other property names. This is not a test on Fuse.

**Steps:**

```text
1. Same test app on Spring Boot 2.7.18
2. spring.redis.timeout=1s
3. spring.redis.connect-timeout=1s
4. Compile the two copied classes for Java 8 against Spring Boot 2.7.18
```

**Input:** `key citizen:FAKE-000111, value {"name":"FAKE Person اختبار"}, lifetime 5 minutes`

**Expected result:** `Cache works, no clear text, each call returns after about 1 s when Redis stops, classes compile for Java 8`

**Actual result:**

```text
Stand-in server used, not a real Redis.
All 12 checks passed.
put: no exception, 1004 ms
get: returned null, 1008 ms
javac exit=0
```

### RED-08: Real Redis

**Status: NOT TESTED**

**Purpose:** A stand-in cannot prove behaviour of a real Redis server or a Redis cluster.

**Steps:**

```text
1. put, get, look at the data with redis-cli, stop Redis
```

**Input:** `Fake data`

**Expected result:** `Same results as with the stand-in`

**Actual result:**

```text
Not run: Docker and Redis are not installed on the test PC.
```

### RED-09: Inside a Fuse service

**Status: NOT TESTED**

**Purpose:** The README says the libraries can be used in Fuse.

**Steps:**

```text
1. Add the libraries and the two classes to a Fuse service
```

**Input:** `Fake data`

**Expected result:** `The service starts and the cache works`

**Actual result:**

```text
Not run: no Fuse environment was available.
```

## Token service

### TSV-01: Health

**Status: PASS**

**Purpose:** OpenShift uses these checks.

**Steps:**

```text
1. Start token-service on port 8081 and encryption-service on port 8082 with test keys and {noop} test secrets
2. GET /actuator/health, /liveness, /readiness
```

**Input:** `None`

**Expected result:** `200 UP`

**Actual result:**

```text
token-service /actuator/health: 200 UP
token-service /actuator/health/liveness: 200 UP
token-service /actuator/health/readiness: 200 UP
```

Request:

```text
GET http://localhost:8081/actuator/health
```

Response:

```text
HTTP 200
{"status":"UP","groups":["liveness","readiness"]}
```

Request:

```text
GET http://localhost:8081/actuator/health/liveness
```

Response:

```text
HTTP 200
{"status":"UP"}
```

Request:

```text
GET http://localhost:8081/actuator/health/readiness
```

Response:

```text
HTTP 200
{"status":"UP"}
```

### TSV-02: Token for all 4 clients

**Status: PASS**

**Purpose:** Every ACA service must be able to get a token.

**Steps:**

```text
1. Start token-service on port 8081 and encryption-service on port 8082 with test keys and {noop} test secrets
2. POST /token with Basic authentication
```

**Input:** `citizen-service, assets-service, debts-service, users-service`

**Expected result:** `200 with a token for each, lifetime 15 minutes`

**Actual result:**

```text
/token for citizen-service: 200 Bearer expires_in=900 scope=cache.encrypt cache.decrypt
/token for assets-service: 200 Bearer expires_in=900 scope=cache.encrypt cache.decrypt
/token for debts-service: 200 Bearer expires_in=900 scope=cache.encrypt cache.decrypt
/token for users-service: 200 Bearer expires_in=900 scope=cache.encrypt cache.decrypt
```

Request:

```text
POST http://localhost:8081/token
Authorization: Basic <hidden>

grant_type=client_credentials&scope=cache.encrypt cache.decrypt
```

Response:

```text
HTTP 200
{"access_token":"<hidden>","scope":"cache.encrypt cache.decrypt","token_type":"Bearer","expires_in":900}
```

Request:

```text
POST http://localhost:8081/token
Authorization: Basic <hidden>

grant_type=client_credentials&scope=cache.encrypt cache.decrypt
```

Response:

```text
HTTP 200
{"access_token":"<hidden>","scope":"cache.encrypt cache.decrypt","token_type":"Bearer","expires_in":900}
```

Request:

```text
POST http://localhost:8081/token
Authorization: Basic <hidden>

grant_type=client_credentials&scope=cache.encrypt cache.decrypt
```

Response:

```text
HTTP 200
{"access_token":"<hidden>","scope":"cache.encrypt cache.decrypt","token_type":"Bearer","expires_in":900}
```

Request:

```text
POST http://localhost:8081/token
Authorization: Basic <hidden>

grant_type=client_credentials&scope=cache.encrypt cache.decrypt
```

Response:

```text
HTTP 200
{"access_token":"<hidden>","scope":"cache.encrypt cache.decrypt","token_type":"Bearer","expires_in":900}
```

### TSV-03: Wrong client secret

**Status: PASS**

**Purpose:** Only known clients may get tokens.

**Steps:**

```text
1. Start token-service on port 8081 and encryption-service on port 8082 with test keys and {noop} test secrets
2. POST /token
```

**Input:** `Wrong secret`

**Expected result:** `401`

**Actual result:**

```text
wrong client secret on /token: 401 invalid_client
```

Request:

```text
POST http://localhost:8081/token
Authorization: Basic <hidden>

grant_type=client_credentials&scope=cache.encrypt
```

Response:

```text
HTTP 401
{"error":"invalid_client"}
```

### TSV-04: Scope not allowed

**Status: PASS**

**Purpose:** A client must not get rights it does not have.

**Steps:**

```text
1. Start token-service on port 8081 and encryption-service on port 8082 with test keys and {noop} test secrets
2. POST /token
```

**Input:** `scope=admin.all`

**Expected result:** `400 invalid_scope`

**Actual result:**

```text
scope not allowed for the client: 400 invalid_scope
```

Request:

```text
POST http://localhost:8081/token
Authorization: Basic <hidden>

grant_type=client_credentials&scope=admin.all
```

Response:

```text
HTTP 400
{"error":"invalid_scope"}
```

### TSV-05: Introspect a valid token

**Status: PASS**

**Purpose:** Services can ask if a token is valid.

**Steps:**

```text
1. Start token-service on port 8081 and encryption-service on port 8082 with test keys and {noop} test secrets
2. POST /introspect
```

**Input:** `A valid token`

**Expected result:** `200, active true`

**Actual result:**

```text
/introspect valid token: 200 active=true client_id=citizen-service
```

Request:

```text
POST http://localhost:8081/introspect
Authorization: Basic <hidden>

token=<hidden>
```

Response:

```text
HTTP 200
{"active":true,"token_type":"Bearer","client_id":"citizen-service","sub":"citizen-service","iss":"http://localhost:8081","jti":"db9e67ff-8a57-4f64-be14-4e4bb6c845a1","iat":1798372252,"exp":1798373152,"aud":["citizen-service"],"scope":"cache.encrypt cache.decrypt"}
```

### TSV-06: Introspect a changed token

**Status: PASS**

**Purpose:** A changed token is not active.

**Steps:**

```text
1. Start token-service on port 8081 and encryption-service on port 8082 with test keys and {noop} test secrets
2. POST /introspect
```

**Input:** `Token with changed claims, then with changed signature`

**Expected result:** `200 {"active":false}`

**Actual result:**

```text
/introspect changed token (claims): 200 {"active":false}
/introspect changed token (signature): 200 {"active":false}
```

Request:

```text
POST http://localhost:8081/introspect
Authorization: Basic <hidden>

token=<hidden>
```

Response:

```text
HTTP 200
{"active":false}
```

Request:

```text
POST http://localhost:8081/introspect
Authorization: Basic <hidden>

token=<hidden>
```

Response:

```text
HTTP 200
{"active":false}
```

### TSV-07: Introspect an expired token

**Status: PASS**

**Purpose:** An old token is not active.

**Steps:**

```text
1. Start token-service on port 8081 and encryption-service on port 8082 with test keys and {noop} test secrets
2. POST /introspect
3. The expired token was signed with the test key and an expiry 60 s in the past (no 15 minute wait)
```

**Input:** `Expired token`

**Expected result:** `200 {"active":false}`

**Actual result:**

```text
/introspect expired token: 200 {"active":false}
```

Request:

```text
POST http://localhost:8081/introspect
Authorization: Basic <hidden>

token=<hidden>
```

Response:

```text
HTTP 200
{"active":false}
```

### TSV-08: Public keys on /jwks

**Status: PASS**

**Purpose:** The private key must never be published.

**Steps:**

```text
1. Start token-service on port 8081 and encryption-service on port 8082 with test keys and {noop} test secrets
2. GET /jwks
```

**Input:** `None`

**Expected result:** `One public RSA key, no private fields`

**Actual result:**

```text
/jwks shows only the public key: 200, 1 key, fields: kty,e,use,kid,alg,n
```

Request:

```text
GET http://localhost:8081/jwks
```

Response:

```text
HTTP 200
{"keys":[{"kty":"RSA","e":"AQAB","use":"sig","kid":"<hidden>","alg":"RS256","n":"<hidden>"}]}
```

### TSV-09: Old token after a restart

**Status: PASS**

**Purpose:** Pods restart and there are several of them.

**Steps:**

```text
1. Start token-service on port 8081 and encryption-service on port 8082 with test keys and {noop} test secrets
2. Stop token-service, check that it no longer answers, start it again
3. POST /introspect with the old token
```

**Input:** `Token created before the restart`

**Expected result:** `200, active true`

**Actual result:**

```text
token-service really stopped: connection refused
/introspect old token after token-service restart: 200 active=true
```

Request:

```text
POST http://localhost:8081/introspect
Authorization: Basic <hidden>

token=<hidden>
```

Response:

```text
HTTP 200
{"active":true,"token_type":"Bearer","client_id":"citizen-service","sub":"citizen-service","iss":"http://localhost:8081","jti":"db9e67ff-8a57-4f64-be14-4e4bb6c845a1","iat":1798372252,"exp":1798373152,"aud":["citizen-service"],"scope":"cache.encrypt cache.decrypt"}
```

### TSV-10: Deployment on OpenShift

**Status: NOT TESTED**

**Purpose:** Both services are meant to run on OpenShift.

**Steps:**

```text
1. oc apply -n NAMESPACE -f openshift
```

**Input:** `None`

**Expected result:** `Both deployments become ready`

**Actual result:**

```text
Not run: no OpenShift cluster was used. Images, Secrets and probes are not verified.
```

## Encryption service

### ESV-01: Health

**Status: PASS**

**Purpose:** OpenShift uses these checks.

**Steps:**

```text
1. Start token-service on port 8081 and encryption-service on port 8082 with test keys and {noop} test secrets
2. GET /actuator/health, /liveness, /readiness
```

**Input:** `None`

**Expected result:** `200 UP`

**Actual result:**

```text
encryption-service /actuator/health: 200 UP
encryption-service /actuator/health/liveness: 200 UP
encryption-service /actuator/health/readiness: 200 UP
```

Request:

```text
GET http://localhost:8082/actuator/health
```

Response:

```text
HTTP 200
{"status":"UP","groups":["liveness","readiness"]}
```

Request:

```text
GET http://localhost:8082/actuator/health/liveness
```

Response:

```text
HTTP 200
{"status":"UP"}
```

Request:

```text
GET http://localhost:8082/actuator/health/readiness
```

Response:

```text
HTTP 200
{"status":"UP"}
```

### ESV-02: Encrypt

**Status: PASS**

**Purpose:** The API for callers that cannot use the Java library.

**Steps:**

```text
1. Start token-service on port 8081 and encryption-service on port 8082 with test keys and {noop} test secrets
2. POST /encrypt with a Bearer token
```

**Input:** `citizen:FAKE-123, {"name":"FAKE اختبار"}`

**Expected result:** `200 with redisKey and redisValue, no clear text`

**Actual result:**

```text
/encrypt with token: 200, redisValue v1....
```

Request:

```text
POST http://localhost:8082/encrypt
Content-Type: application/json
Authorization: Bearer <hidden>

{"key":"citizen:FAKE-123","value":"{\"name\":\"FAKE اختبار\"}"}
```

Response:

```text
HTTP 200
{"redisKey":"<hidden>","redisValue":"v1.<hidden>"}
```

### ESV-03: Decrypt

**Status: PASS**

**Purpose:** The value must come back unchanged.

**Steps:**

```text
1. Start token-service on port 8081 and encryption-service on port 8082 with test keys and {noop} test secrets
2. POST /decrypt with the redisValue from ESV-02
```

**Input:** `Same key`

**Expected result:** `200 with the original value, including Arabic`

**Actual result:**

```text
/decrypt returns the original value (with Arabic): 200 same=true
```

Request:

```text
POST http://localhost:8082/decrypt
Content-Type: application/json
Authorization: Bearer <hidden>

{"key":"citizen:FAKE-123","redisValue":"v1.<hidden>"}
```

Response:

```text
HTTP 200
{"value":"{\"name\":\"FAKE اختبار\"}"}
```

### ESV-04: Large value

**Status: PASS**

**Purpose:** Large documents must work through the API.

**Steps:**

```text
1. Start token-service on port 8081 and encryption-service on port 8082 with test keys and {noop} test secrets
2. POST /encrypt, then POST /decrypt
```

**Input:** `Fake JSON of about 50 KB`

**Expected result:** `The same value comes back`

**Actual result:**

```text
50 KB JSON through /encrypt and /decrypt: 200 same=true
```

Request:

```text
POST http://localhost:8082/encrypt
Content-Type: application/json
Authorization: Bearer <hidden>

{"key":"citizen:big","value":"{\"data\":\"xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx...(51211 characters)"}
```

Response:

```text
HTTP 200
{"redisKey":"<hidden>","redisValue":"v1.<hidden>"}
```

Request:

```text
POST http://localhost:8082/decrypt
Content-Type: application/json
Authorization: Bearer <hidden>

{"key":"citizen:big","redisValue":"v1.<hidden>"}
```

Response:

```text
HTTP 200
{"value":"{\"data\":\"xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx...(51211 characters)"}
```

### ESV-05: No token

**Status: PASS**

**Purpose:** The API must not be open.

**Steps:**

```text
1. Start token-service on port 8081 and encryption-service on port 8082 with test keys and {noop} test secrets
2. POST /encrypt and /decrypt without Authorization
```

**Input:** `Fake data`

**Expected result:** `401`

**Actual result:**

```text
/encrypt without a token: 401
/decrypt without a token: 401
```

Request:

```text
POST http://localhost:8082/encrypt
Content-Type: application/json

{"key":"citizen:FAKE-123","value":"{\"name\":\"FAKE اختبار\"}"}
```

Response:

```text
HTTP 401 (empty body)
```

Request:

```text
POST http://localhost:8082/decrypt
Content-Type: application/json

{"key":"citizen:FAKE-123","redisValue":"v1.<hidden>"}
```

Response:

```text
HTTP 401 (empty body)
```

### ESV-06: Expired or changed token

**Status: PASS**

**Purpose:** Bad tokens must be refused.

**Steps:**

```text
1. Start token-service on port 8081 and encryption-service on port 8082 with test keys and {noop} test secrets
2. POST /encrypt
```

**Input:** `Expired token, then changed token`

**Expected result:** `401`

**Actual result:**

```text
/encrypt with an expired token: 401
/encrypt with a changed token: 401
```

Request:

```text
POST http://localhost:8082/encrypt
Content-Type: application/json
Authorization: Bearer <hidden>

{"key":"citizen:FAKE-123","value":"{\"name\":\"FAKE اختبار\"}"}
```

Response:

```text
HTTP 401 (empty body)
```

Request:

```text
POST http://localhost:8082/encrypt
Content-Type: application/json
Authorization: Bearer <hidden>

{"key":"citizen:FAKE-123","value":"{\"name\":\"FAKE اختبار\"}"}
```

Response:

```text
HTTP 401 (empty body)
```

### ESV-07: Missing scope

**Status: PASS**

**Purpose:** A token for encryption only must not decrypt.

**Steps:**

```text
1. Start token-service on port 8081 and encryption-service on port 8082 with test keys and {noop} test secrets
2. POST /token with scope=cache.encrypt, then POST /decrypt
```

**Input:** `That token`

**Expected result:** `403`

**Actual result:**

```text
/decrypt with a cache.encrypt-only token: 403
```

Request:

```text
POST http://localhost:8081/token
Authorization: Basic <hidden>

grant_type=client_credentials&scope=cache.encrypt
```

Response:

```text
HTTP 200
{"access_token":"<hidden>","scope":"cache.encrypt","token_type":"Bearer","expires_in":900}
```

Request:

```text
POST http://localhost:8082/decrypt
Content-Type: application/json
Authorization: Bearer <hidden>

{"key":"citizen:FAKE-123","redisValue":"v1.<hidden>"}
```

Response:

```text
HTTP 403 (empty body)
```

### ESV-08: Another key or changed value

**Status: PASS**

**Purpose:** Wrong or changed data must be refused.

**Steps:**

```text
1. Start token-service on port 8081 and encryption-service on port 8082 with test keys and {noop} test secrets
2. POST /decrypt
```

**Input:** `key citizen:999, then a changed redisValue`

**Expected result:** `422`

**Actual result:**

```text
/decrypt with another key: 422
/decrypt with a changed value: 422
```

Request:

```text
POST http://localhost:8082/decrypt
Content-Type: application/json
Authorization: Bearer <hidden>

{"key":"citizen:999","redisValue":"v1.<hidden>"}
```

Response:

```text
HTTP 422
{"type":"about:blank","title":"Unprocessable Entity","status":422,"detail":"The value cannot be decrypted with this key","instance":"/decrypt"}
```

Request:

```text
POST http://localhost:8082/decrypt
Content-Type: application/json
Authorization: Bearer <hidden>

{"key":"citizen:FAKE-123","redisValue":"v1.<hidden>"}
```

Response:

```text
HTTP 422
{"type":"about:blank","title":"Unprocessable Entity","status":422,"detail":"The value cannot be decrypted with this key","instance":"/decrypt"}
```

### ESV-09: Logs contain no secrets or data

**Status: PASS**

**Purpose:** Logs are read by many people.

**Steps:**

```text
1. Search the logs of both services for the client secrets, a token, the test data and "PRIVATE KEY"
```

**Input:** `Service logs of the test run`

**Expected result:** `Nothing is found`

**Actual result:**

```text
service logs contain no secrets, tokens, test data or private key: 0 matches
```

## Offline build

### OFF-01: Full build offline

**Status: PASS**

**Purpose:** The work PC has no internet.

**Steps:**

```text
1. mvn clean install -o "-Dmaven.repo.local=C:\m2-security"
```

**Input:** `The repository filled in BLD-02`

**Expected result:** `All modules build`

**Actual result:**

```text
[INFO] encryption-library ................................. SUCCESS [ 16.203 s]
[INFO] token-library ...................................... SUCCESS [  1.220 s]
[INFO] aca-security ....................................... SUCCESS [  0.085 s]
[INFO] encryption-service ................................. SUCCESS [ 14.456 s]
[INFO] token-service ...................................... SUCCESS [  2.708 s]
[INFO] BUILD SUCCESS
exit=0
Maven ran in offline mode (-o). The network itself was not disconnected.
```

### OFF-02: Install only the libraries offline

**Status: PASS**

**Purpose:** The work PC has no internet.

**Steps:**

```text
1. mvn clean install -o -pl encryption-library,token-library "-Dmaven.repo.local=C:\m2-security"
```

**Input:** `The repository filled in BLD-02`

**Expected result:** `Both libraries build`

**Actual result:**

```text
[INFO] encryption-library ................................. SUCCESS [  6.353 s]
[INFO] token-library ...................................... SUCCESS [  0.855 s]
[INFO] BUILD SUCCESS
exit=0
Maven ran in offline mode (-o). The network itself was not disconnected.
```

### OFF-03: Package everything offline

**Status: PASS**

**Purpose:** The work PC has no internet.

**Steps:**

```text
1. mvn clean package -o "-Dmaven.repo.local=C:\m2-security"
```

**Input:** `The repository filled in BLD-02`

**Expected result:** `All modules build`

**Actual result:**

```text
[INFO] encryption-library ................................. SUCCESS [  5.680 s]
[INFO] token-library ...................................... SUCCESS [  0.793 s]
[INFO] aca-security ....................................... SUCCESS [  0.000 s]
[INFO] encryption-service ................................. SUCCESS [  3.804 s]
[INFO] token-service ...................................... SUCCESS [  2.324 s]
[INFO] BUILD SUCCESS
exit=0
Maven ran in offline mode (-o). The network itself was not disconnected.
```
