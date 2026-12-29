package com.example.legendaryshop.licensing;

import org.bukkit.plugin.java.JavaPlugin;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

public final class AetherisLicenseManager {
    private final String fingerprint;
    private final Verification verification;

    public AetherisLicenseManager(JavaPlugin plugin) {
        this.fingerprint = createServerFingerprint(plugin);
        this.verification = verify(plugin.getConfig().getString("license.public-key", ""),
                plugin.getConfig().getString("license.token", ""), fingerprint);
    }

    public boolean isValid() { return verification.valid(); }
    public String getFingerprint() { return fingerprint; }

    public String getStatus() {
        return verification.valid()
                ? "Valid for " + verification.licensee() + " (expires: " + verification.expiry() + ")."
                : verification.reason();
    }

    public static String createServerFingerprint(JavaPlugin plugin) {
        try {
            Path folder = plugin.getDataFolder().toPath();
            Files.createDirectories(folder);
            Path idFile = folder.resolve("installation.id");
            String id;
            if (Files.exists(idFile)) {
                id = Files.readString(idFile, StandardCharsets.UTF_8).trim();
                UUID.fromString(id);
            } else {
                id = UUID.randomUUID().toString();
                Files.writeString(idFile, id + System.lineSeparator(), StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            }
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(("AETHERISSHOP|INSTALLATION|1|" + id).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception exception) {
            throw new IllegalStateException("Could not create the AetherisShop installation fingerprint.", exception);
        }
    }

    public static Verification verify(String publicKeyPem, String token, String expectedFingerprint) {
        if (publicKeyPem == null || publicKeyPem.isBlank() || token == null || token.isBlank()) {
            return Verification.invalid("Missing public key or license token.");
        }
        if (expectedFingerprint == null || !expectedFingerprint.matches("[0-9a-f]{64}")) {
            return Verification.invalid("The installation fingerprint is missing or invalid.");
        }
        try {
            String[] parts = token.trim().split("\\.", 2);
            if (parts.length != 2) return Verification.invalid("Malformed license token.");
            byte[] payloadBytes = Base64.getUrlDecoder().decode(parts[0]);
            byte[] signatureBytes = Base64.getUrlDecoder().decode(parts[1]);
            String normalized = publicKeyPem.replace("-----BEGIN PUBLIC KEY-----", "")
                    .replace("-----END PUBLIC KEY-----", "").replaceAll("\\s", "");
            PublicKey publicKey = KeyFactory.getInstance("Ed25519")
                    .generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(normalized)));
            Signature verifier = Signature.getInstance("Ed25519");
            verifier.initVerify(publicKey);
            verifier.update(payloadBytes);
            if (!verifier.verify(signatureBytes)) return Verification.invalid("License signature is invalid.");

            String payload = new String(payloadBytes, StandardCharsets.UTF_8);
            String[] fields = payload.split("\\|", 5);
            if (fields.length != 5 || !"AETHERISSHOP".equals(fields[0]) || !"1".equals(fields[1])) {
                return Verification.invalid("License token is not for AetherisShop.");
            }
            if (fields[2].isBlank()) return Verification.invalid("Licensee is missing.");
            if (!fields[4].matches("[0-9a-f]{64}")) {
                return Verification.invalid("The signed installation fingerprint is invalid.");
            }
            if (!MessageDigest.isEqual(fields[4].getBytes(StandardCharsets.US_ASCII),
                    expectedFingerprint.getBytes(StandardCharsets.US_ASCII))) {
                return Verification.invalid("This license was issued for a different installation.");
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
        private static Verification valid(String licensee, String expiry) {
            return new Verification(true, licensee, expiry, "Signature and installation binding are valid.");
        }
        private static Verification invalid(String reason) {
            return new Verification(false, "", "", reason);
        }
    }
}
