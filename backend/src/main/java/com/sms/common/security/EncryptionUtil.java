package com.sms.common.security;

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

/**
 * AES-256-GCM 对称加密工具。
 * 用于加密存储在数据库中的敏感字段（如聊天记录内容）。
 *
 * 密文格式: v1:Base64( IV[12] + ciphertext + authTag[16] )
 * 版本前缀用于未来密钥轮换时兼容旧数据解密。
 */
public final class EncryptionUtil {

    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final int IV_LENGTH = 12;       // GCM 推荐 IV 长度
    private static final int TAG_LENGTH = 128;     // GCM 认证标签长度（位）
    private static final String KEY_VERSION = "v1"; // 当前密钥版本前缀
    private static final String VERSION_DELIMITER = ":";

    private EncryptionUtil() {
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
     * 加密明文，返回带版本前缀的 Base64 编码密文。
     */
    public static String encrypt(String plaintext, SecretKey key) {
        if (plaintext == null || plaintext.isEmpty()) {
            return plaintext;
        }
        try {
            byte[] iv = new byte[IV_LENGTH];
            new SecureRandom().nextBytes(iv);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_LENGTH, iv));

            byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));

            // IV + ciphertext（包含 auth tag）
            ByteBuffer buffer = ByteBuffer.allocate(iv.length + ciphertext.length);
            buffer.put(iv);
            buffer.put(ciphertext);

            String base64 = Base64.getEncoder().encodeToString(buffer.array());
            return KEY_VERSION + VERSION_DELIMITER + base64;
        } catch (Exception e) {
            throw new RuntimeException("加密失败", e);
        }
    }

    /**
     * 解密带版本前缀的 Base64 编码密文，返回明文。
     * 如果密文没有版本前缀（兼容旧数据），直接尝试解密。
     */
    public static String decrypt(String encrypted, SecretKey key) {
        if (encrypted == null || encrypted.isEmpty()) {
            return encrypted;
        }
        try {
            String base64 = encrypted;
            // 检查是否有版本前缀
            if (encrypted.contains(VERSION_DELIMITER)) {
                int delimiterIndex = encrypted.indexOf(VERSION_DELIMITER);
                // 验证版本前缀格式
                String version = encrypted.substring(0, delimiterIndex);
                if (!version.matches("v\\d+")) {
                    // 不是版本前缀，按旧格式处理
                    base64 = encrypted;
                } else {
                    base64 = encrypted.substring(delimiterIndex + 1);
                }
            }

            byte[] decoded = Base64.getDecoder().decode(base64);
            ByteBuffer buffer = ByteBuffer.wrap(decoded);

            byte[] iv = new byte[IV_LENGTH];
            buffer.get(iv);

            byte[] ciphertext = new byte[buffer.remaining()];
            buffer.get(ciphertext);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_LENGTH, iv));

            return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new DecryptionException("解密失败，数据可能已损坏或使用不同密钥加密", e);
        }
    }

    /**
     * 判断密文是否为加密格式（包含版本前缀或看起来像 Base64 密文）
     */
    public static boolean isEncrypted(String text) {
        if (text == null || text.isEmpty()) {
            return false;
        }
        if (text.startsWith(KEY_VERSION + VERSION_DELIMITER)) {
            return true;
        }
        // 旧数据兼容：长文本且不含中文空格特征
        return text.length() > 40 && !text.contains(" ");
    }

    /**
     * 解密异常
     */
    public static class DecryptionException extends RuntimeException {
        public DecryptionException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
