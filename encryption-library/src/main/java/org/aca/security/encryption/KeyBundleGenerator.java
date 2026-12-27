package org.aca.security.encryption;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateCrtKey;
import java.util.Base64;

/**
 * Command line tool that creates the two files of the OpenShift Secret:
 * <pre>java -cp encryption-library-1.0.0.jar org.aca.security.encryption.KeyBundleGenerator keys</pre>
 * If keys/private-key.pem already exists it is reused, and only the bundle is created.
 * An existing bundle is never replaced. The AES and HMAC keys are never printed or saved in clear.
 */
public final class KeyBundleGenerator {

    private KeyBundleGenerator() {
    }

    public static void main(String[] args) throws IOException, GeneralSecurityException {
        Path folder = Files.createDirectories(Paths.get(args.length > 0 ? args[0] : "keys"));
        Path keyFile = folder.resolve("private-key.pem");
        Path bundleFile = folder.resolve("key-bundle.enc");

        if (Files.exists(bundleFile)) {
            System.err.println(bundleFile + " already exists, nothing was changed");
            System.exit(1);
        }
        if (!Files.exists(keyFile)) {
            write(keyFile, newPrivateKeyPem());
        }

        String pem = new String(Files.readAllBytes(keyFile), StandardCharsets.US_ASCII);
        RSAPrivateCrtKey privateKey = RsaKeys.parsePrivateKey(pem);
        String encryptedBundle = KeyBundle.generate().encrypt(RsaKeys.publicKeyOf(privateKey));
        KeyBundle.decrypt(encryptedBundle, privateKey); // check that it can be read back
        write(bundleFile, encryptedBundle);

        System.out.println("Ready: " + keyFile + " and " + bundleFile);
    }

    private static String newPrivateKeyPem() throws GeneralSecurityException {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair pair = generator.generateKeyPair();
        String base64 = Base64.getMimeEncoder(64, new byte[] { '\n' }).encodeToString(pair.getPrivate().getEncoded());
        return "-----BEGIN PRIVATE KEY-----\n" + base64 + "\n-----END PRIVATE KEY-----\n";
    }

    private static void write(Path file, String text) throws IOException {
        Files.write(file, text.getBytes(StandardCharsets.US_ASCII), StandardOpenOption.CREATE_NEW);
    }
}
