package com.example.legendaryshop.premium;

import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Base64;

public final class PremiumLicenseVerifier {
    private PremiumLicenseVerifier() {
    }

    public static Verification verify(String publicKeyPem, String token) {
        if (publicKeyPem == null || publicKeyPem.isBlank() || token == null || token.isBlank()) {
            return Verification.invalid("Missing public key or license token.");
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

            String[] fields = payload.split("\\|", 4);
            if (fields.length != 4 || !"LEGENDARYSHOP-PREMIUM".equals(fields[0]) || !"1".equals(fields[1])) {
                return Verification.invalid("License payload is not for LegendaryShop Premium.");
            }
            if (fields[2].isBlank()) return Verification.invalid("Licensee is missing.");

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
            return new Verification(true, licensee, expiry, "Signature valid.");
        }

        static Verification invalid(String reason) {
            return new Verification(false, "", "", reason);
        }
    }
}
