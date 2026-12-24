package com.example.legendaryshop.premium;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class PremiumLicenseVerifierTest {
    @Test
    void acceptsValidSignedLicense() throws Exception {
        KeyPair pair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        String token = sign(pair, "LEGENDARYSHOP-PREMIUM|1|Test Owner|NEVER");
        String publicPem = pem("PUBLIC KEY", pair.getPublic().getEncoded());

        PremiumLicenseVerifier.Verification result = PremiumLicenseVerifier.verify(publicPem, token);
        assertTrue(result.valid(), result.reason());
        assertEquals("Test Owner", result.licensee());
        assertEquals("Never", result.expiry());
    }

    @Test
    void rejectsTamperedPayload() throws Exception {
        KeyPair pair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        String token = sign(pair, "LEGENDARYSHOP-PREMIUM|1|Test Owner|NEVER");
        String tampered = token.substring(0, token.indexOf('.')) + "x." + token.substring(token.indexOf('.') + 1);
        String publicPem = pem("PUBLIC KEY", pair.getPublic().getEncoded());

        assertFalse(PremiumLicenseVerifier.verify(publicPem, tampered).valid());
    }

    private String sign(KeyPair pair, String payload) throws Exception {
        byte[] bytes = payload.getBytes(StandardCharsets.UTF_8);
        Signature signer = Signature.getInstance("Ed25519");
        signer.initSign(pair.getPrivate());
        signer.update(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes) + "."
                + Base64.getUrlEncoder().withoutPadding().encodeToString(signer.sign());
    }

    private String pem(String label, byte[] bytes) {
        return "-----BEGIN " + label + "-----\n"
                + Base64.getMimeEncoder(64, new byte[]{'\n'}).encodeToString(bytes)
                + "\n-----END " + label + "-----";
    }
}
