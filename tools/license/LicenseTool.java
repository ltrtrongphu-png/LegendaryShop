import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.LocalDate;
import java.util.Base64;

public final class LicenseTool {
    private LicenseTool() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 0) {
            usage();
            System.exit(2);
        }
        switch (args[0].toLowerCase()) {
            case "keygen" -> {
                if (args.length != 3) usageAndExit();
                generateKeys(Path.of(args[1]), Path.of(args[2]));
            }
            case "sign" -> {
                if (args.length != 6) usageAndExit();
                sign(Path.of(args[1]), args[2], args[3], args[4], Path.of(args[5]));
            }
            default -> usageAndExit();
        }
    }

    private static void generateKeys(Path privatePath, Path publicPath) throws Exception {
        if (Files.exists(privatePath) || Files.exists(publicPath)) {
            throw new IllegalStateException("Refusing to overwrite an existing key file.");
        }
        KeyPair pair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        Files.writeString(privatePath, pem("PRIVATE KEY", pair.getPrivate().getEncoded()));
        Files.writeString(publicPath, pem("PUBLIC KEY", pair.getPublic().getEncoded()));
        System.out.println("Key pair generated. Keep the private key offline and never commit it.");
    }

    private static void sign(Path privatePath, String licensee, String expiry,
                             String serverFingerprint, Path output) throws Exception {
        if (licensee.isBlank() || licensee.contains("|")) {
            throw new IllegalArgumentException("Licensee must be non-empty and cannot contain '|'.");
        }
        if (!"NEVER".equalsIgnoreCase(expiry)) LocalDate.parse(expiry);
        if (serverFingerprint == null || !serverFingerprint.matches("[0-9a-f]{64}")) {
            throw new IllegalArgumentException("Server fingerprint must be a 64-character lowercase SHA-256 hex value.");
        }

        String pem = Files.readString(privatePath);
        String normalized = pem.replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "").replaceAll("\\s", "");
        PrivateKey privateKey = KeyFactory.getInstance("Ed25519")
                .generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(normalized)));
        String payload = "LEGENDARYSHOP-PREMIUM|1|" + licensee + "|"
                + expiry.toUpperCase() + "|" + serverFingerprint;
        byte[] bytes = payload.getBytes(StandardCharsets.UTF_8);
        Signature signer = Signature.getInstance("Ed25519");
        signer.initSign(privateKey);
        signer.update(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes) + "."
                + Base64.getUrlEncoder().withoutPadding().encodeToString(signer.sign());
        Files.writeString(output, token + System.lineSeparator(), StandardCharsets.UTF_8);
        System.out.println("Server-bound signed license written to " + output + ".");
        System.out.println("The token is valid only for the supplied server fingerprint.");
        System.out.println("Keep the private key offline and never commit it.");
    }

    private static String pem(String label, byte[] bytes) {
        return "-----BEGIN " + label + "-----\n"
                + Base64.getMimeEncoder(64, new byte[]{'\n'}).encodeToString(bytes)
                + "\n-----END " + label + "-----\n";
    }

    private static void usage() {
        System.out.println("LicenseTool keygen <private.pem> <public.pem>");
        System.out.println("LicenseTool sign <private.pem> <licensee> <yyyy-MM-dd|NEVER> <server-fingerprint> <license.token>");
    }

    private static void usageAndExit() {
        usage();
        System.exit(2);
    }
}
