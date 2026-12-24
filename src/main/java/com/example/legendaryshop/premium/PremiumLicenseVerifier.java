package com.example.legendaryshop.premium;

import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.HexFormat;

public final class PremiumLicenseVerifier {
    private PremiumLicenseVerifier() {
    }

    public static String createServerFingerprint(JavaPlugin plugin) {
        try {
            String hostName = System.getenv().getOrDefault("HOSTNAME",
                    System.getenv().getOrDefault("COMPUTERNAME", "unknown-host"));
            try {
                hostName = InetAddress.getLocalHost().getHostName();
            } catch (IOException ignored) {
                // Keep the environment-provided hostname as a fallback for containers without local DNS.
            }

            String canonicalDataPath = plugin.getDataFolder().getCanonicalPath();
            String identity = String.join("|",
                    "LegendaryShopServerV1",
                    System.getProperty("os.name", "unknown"),
                    System.getProperty("os.arch", "unknown"),
                    hostName,
                    plugin.getServer().getIp() == null ? "" : plugin.getServer().getIp(),
                    Integer.toString(plugin.getServer().getPort()),
                    Boolean.toString(Bukkit.getOnlineMode()),
                    canonicalDataPath);

            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(identity.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception exception) {
            throw new IllegalStateException("Could not create the Premium server fingerprint.", exception);
        }
    }

    public static Verification verify(String publicKeyPem, String token, String expectedServerFingerprint) {
        if (publicKeyPem == null || publicKeyPem.isBlank() || token == null || token.isBlank()) {
            return Verification.invalid("Missing public key or license token.");
        }
        if (expectedServerFingerprint == null || !expectedServerFingerprint.matches("[0-9a-f]{64}")) {
            return Verification.invalid("The server fingerprint is missing or invalid.");
        }

        try {
            String[] parts = token.trim().split("\\.", 2);
            if (parts.length != 2) return Verification.invalid("Malformed license token.");

            byte[] payloadBytes = Base64.getUrlDecoder().decode(parts[0]);
            byte[] signatureBytes = Base64.getUrlDecoder().decode(parts[1]);
            String payload = new String(payloadBytes, StandardCharsets.UTF_8);
            String normalizedPem = publicKeyPem
                    .replace("-----BEGIN PUBLIC KEY-----", "")
                    .replace("-----END PUBLIC KEY-----", "")
                    .replaceAll("\\s", "");
            byte[] keyBytes = Base64.getDecoder().decode(normalizedPem);
            PublicKey publicKey = KeyFactory.getInstance("Ed25519")
                    .generatePublic(new X509EncodedKeySpec(keyBytes));

            Signature verifier = Signature.getInstance("Ed25519");
            verifier.initVerify(publicKey);
            verifier.update(payloadBytes);
            if (!verifier.verify(signatureBytes)) {
                return Verification.invalid("License signature is invalid.");
            }

            String[] fields = payload.split("\\|", 5);
            if (fields.length != 5 || !"LEGENDARYSHOP-PREMIUM".equals(fields[0]) || !"1".equals(fields[1])) {
                return Verification.invalid("License payload is not for LegendaryShop Premium.");
            }
            if (fields[2].isBlank()) return Verification.invalid("Licensee is missing.");
            if (!fields[4].matches("[0-9a-f]{64}")) {
                return Verification.invalid("The signed server fingerprint is invalid.");
            }

            byte[] signedFingerprint = fields[4].getBytes(StandardCharsets.US_ASCII);
            byte[] currentFingerprint = expectedServerFingerprint.getBytes(StandardCharsets.US_ASCII);
            if (!MessageDigest.isEqual(signedFingerprint, currentFingerprint)) {
                return Verification.invalid("This Premium license was issued for a different server installation.");
            }

            LocalDate expiry = null;
            if (!"NEVER".equalsIgnoreCase(fields[3])) {
                expiry = LocalDate.parse(fields[3]);
                if (LocalDate.now(ZoneOffset.UTC).isAfter(expiry)) {
                    return Verification.invalid("License expired on " + expiry + ".");
                }
            }
            return Verification.valid(fields[2], expiry == null ? "Never" : expiry.toString());
        } catch (Exception exception) {
            return Verification.invalid("License verification failed: " + exception.getMessage());
        }
    }

    public record Verification(boolean valid, String licensee, String expiry, String reason) {
        static Verification valid(String licensee, String expiry) {
            return new Verification(true, licensee, expiry, "Signature and server binding are valid.");
        }

        static Verification invalid(String reason) {
            return new Verification(false, "", "", reason);
        }
    }
}
