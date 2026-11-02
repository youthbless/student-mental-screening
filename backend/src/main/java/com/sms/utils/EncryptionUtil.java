package com.sms.utils;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * AES-256-GCM 对称加密工具。
 * 用于加密存储在数据库中的敏感字段。
 *
 * <p>密文格式：{@code vN:Base64(IV[12] + ciphertext + authTag[16])}。
 * 版本前缀选择密钥，不是装饰。{@code v1} 对应历史 {@code ENCRYPTION_KEY}，
 * 已有 {@code v1:} 密文仍用该密钥解密。轮换时保留旧种子，把新种子登记为更高版本。
 * 新写入可附带 AAD（当前为用户 ID）；没有 AAD 的旧密文仍可解密。
 * 没有 {@code vN:} 前缀的值视为明文，避免把长文本误判成密文。
 */
public final class EncryptionUtil {

    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final int IV_LENGTH = 12;
    private static final int TAG_LENGTH = 128;
    private static final String VERSION_DELIMITER = ":";
    private static final Pattern VERSIONED = Pattern.compile("^(v\\d+):(.+)$", Pattern.DOTALL);

    private EncryptionUtil() {
    }

    /**
     * 版本到密钥的映射。活跃版本只决定新密文的前缀。
     */
    public static final class KeyRing {
        private final String activeVersion;
        private final Map<String, SecretKey> keys;

        public KeyRing(String activeVersion, Map<String, SecretKey> keys) {
            this.activeVersion = activeVersion;
            this.keys = Map.copyOf(keys);
        }

        public String activeVersion() {
            return activeVersion;
        }

        public SecretKey key(String version) {
            SecretKey key = keys.get(version);
            if (key == null) {
                throw new DecryptionException("未配置密文版本 " + version + " 的密钥", null);
            }
            return key;
        }

        public SecretKey activeKey() {
            return key(activeVersion);
        }
    }

    /**
     * 使用 seed 派生 AES-256 密钥。
     */
    public static SecretKey deriveKey(String seed) {
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            byte[] keyBytes = sha256.digest(seed.getBytes(StandardCharsets.UTF_8));
            return new SecretKeySpec(keyBytes, "AES");
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 算法不可用", e);
        }
    }

    /**
     * 用 v1 密钥加密，不绑定 AAD。保留给尚无用户上下文的旧调用和历史夹具。
     */
    public static String encrypt(String plaintext, SecretKey key) {
        return encrypt(plaintext, key, "v1", null);
    }

    /**
     * 用活跃版本加密，并绑定 AAD。
     */
    public static String encrypt(String plaintext, KeyRing ring, String aad) {
        if (plaintext == null || plaintext.isEmpty()) {
            return plaintext;
        }
        return encrypt(plaintext, ring.activeKey(), ring.activeVersion(), aad);
    }

    private static String encrypt(String plaintext, SecretKey key, String version, String aad) {
        if (plaintext == null || plaintext.isEmpty()) {
            return plaintext;
        }
        try {
            byte[] iv = new byte[IV_LENGTH];
            new SecureRandom().nextBytes(iv);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_LENGTH, iv));
            if (aad != null && !aad.isEmpty()) {
                cipher.updateAAD(aad.getBytes(StandardCharsets.UTF_8));
            }

            byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            ByteBuffer buffer = ByteBuffer.allocate(iv.length + ciphertext.length);
            buffer.put(iv);
            buffer.put(ciphertext);
            return version + VERSION_DELIMITER + Base64.getEncoder().encodeToString(buffer.array());
        } catch (Exception e) {
            throw new RuntimeException("加密失败", e);
        }
    }

    /**
     * 用单一密钥解密。版本前缀只用于切出载荷，密钥由调用方提供。
     * 没有版本前缀时原样返回，不再按长度猜测密文。
     */
    public static String decrypt(String encrypted, SecretKey key) {
        if (encrypted == null || encrypted.isEmpty()) {
            return encrypted;
        }
        Matcher matcher = VERSIONED.matcher(encrypted);
        if (!matcher.matches()) {
            return encrypted;
        }
        try {
            return decryptPayload(matcher.group(2), key, null);
        } catch (Exception e) {
            throw new DecryptionException("解密失败，数据可能已损坏或使用不同密钥加密", e);
        }
    }

    /**
     * 按版本前缀选择密钥。若带 AAD 解密失败，再尝试无 AAD 的历史密文。
     * 没有版本前缀时原样返回明文。
     */
    public static String decrypt(String encrypted, KeyRing ring, String aad) {
        if (encrypted == null || encrypted.isEmpty()) {
            return encrypted;
        }
        Matcher matcher = VERSIONED.matcher(encrypted);
        if (!matcher.matches()) {
            return encrypted;
        }
        SecretKey key = ring.key(matcher.group(1));
        String payload = matcher.group(2);
        try {
            return decryptPayload(payload, key, aad);
        } catch (Exception withAad) {
            if (aad == null || aad.isEmpty()) {
                throw new DecryptionException("解密失败，数据可能已损坏或使用不同密钥加密", withAad);
            }
            try {
                return decryptPayload(payload, key, null);
            } catch (Exception ignored) {
                throw new DecryptionException("解密失败，数据可能已损坏或使用不同密钥加密", withAad);
            }
        }
    }

    private static String decryptPayload(String base64, SecretKey key, String aad) throws Exception {
        byte[] decoded = Base64.getDecoder().decode(base64);
        ByteBuffer buffer = ByteBuffer.wrap(decoded);
        byte[] iv = new byte[IV_LENGTH];
        buffer.get(iv);
        byte[] ciphertext = new byte[buffer.remaining()];
        buffer.get(ciphertext);

        Cipher cipher = Cipher.getInstance(ALGORITHM);
        cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_LENGTH, iv));
        if (aad != null && !aad.isEmpty()) {
            cipher.updateAAD(aad.getBytes(StandardCharsets.UTF_8));
        }
        return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
    }

    /**
     * 只认版本前缀。长且无空格的明文不再视为密文。
     */
    public static boolean isEncrypted(String text) {
        return text != null && VERSIONED.matcher(text).matches();
    }

    public static class DecryptionException extends RuntimeException {
        public DecryptionException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
