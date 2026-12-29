package com.example.legendaryshop.licensing;

import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.Base64;
import static org.junit.jupiter.api.Assertions.*;

class AetherisLicenseManagerTest {
    private static final String INSTALLATION = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
    private static final String OTHER = "abcdef0123456789abcdef0123456789abcdef0123456789abcdef0123456789";

    @Test
    void acceptsValidAetherisShopToken() throws Exception {
        KeyPair pair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        String token = sign(pair, "AETHERISSHOP|1|Test Owner|NEVER|" + INSTALLATION);
        var result = AetherisLicenseManager.verify(pem(pair), token, INSTALLATION);
        assertTrue(result.valid(), result.reason());
        assertEquals("Test Owner", result.licensee());
        assertEquals("Never", result.expiry());
    }

    @Test
    void rejectsDifferentInstallation() throws Exception {
        KeyPair pair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        String token = sign(pair, "AETHERISSHOP|1|Test Owner|NEVER|" + INSTALLATION);
        var result = AetherisLicenseManager.verify(pem(pair), token, OTHER);
        assertFalse(result.valid());
        assertTrue(result.reason().contains("different installation"));
    }

    @Test
    void rejectsLegacyProductToken() throws Exception {
        KeyPair pair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        String token = sign(pair, "LEGENDARYSHOP-PREMIUM|1|Test Owner|NEVER|" + INSTALLATION);
        var result = AetherisLicenseManager.verify(pem(pair), token, INSTALLATION);
        assertFalse(result.valid());
        assertTrue(result.reason().contains("not for AetherisShop"));
    }

    private String sign(KeyPair pair, String payload) throws Exception {
        byte[] bytes = payload.getBytes(StandardCharsets.UTF_8);
        Signature signature = Signature.getInstance("Ed25519");
        signature.initSign(pair.getPrivate());
        signature.update(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes) + "."
                + Base64.getUrlEncoder().withoutPadding().encodeToString(signature.sign());
    }

    private String pem(KeyPair pair) {
        return "-----BEGIN PUBLIC KEY-----\n"
                + Base64.getMimeEncoder(64, new byte[]{'\n'}).encodeToString(pair.getPublic().getEncoded())
                + "\n-----END PUBLIC KEY-----";
    }
}
