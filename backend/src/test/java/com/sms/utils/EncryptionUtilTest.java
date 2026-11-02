package com.sms.utils;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EncryptionUtilTest {
    private static final String V1 = "encryption-v1-seed-at-least-32-bytes";
    private static final String V2 = "encryption-v2-seed-at-least-32-bytes";

    @Test
    void versionPrefixSelectsKeyAndLongPlaintextIsNotCiphertext() {
        String plain = "0123456789abcdef0123456789abcdef0123456789";
        assertFalse(EncryptionUtil.isEncrypted(plain));
        assertFalse(plain.contains(" "));
        assertTrue(plain.length() > 40);

        EncryptionKeys rotated = EncryptionKeys.forTests(V1, "v2", V2);
        String current = rotated.encryptForUser("新摘要", 7L);
        assertTrue(current.startsWith("v2:"));
        assertEquals("新摘要", rotated.decryptForUser(current, 7L));
        assertThrows(EncryptionUtil.DecryptionException.class, () -> rotated.decryptForUser(current, 8L));

        String legacy = EncryptionUtil.encrypt("旧聊天", EncryptionUtil.deriveKey(V1));
        assertTrue(legacy.startsWith("v1:"));
        assertEquals("旧聊天", rotated.decryptForUser(legacy, 7L));
        assertEquals(plain, rotated.decryptForUser(plain, 7L));
    }

    @Test
    void missingVersionCannotBeActivated() {
        assertThrows(IllegalStateException.class, () -> EncryptionKeys.forTests(V1, "v2", ""));
    }
}
