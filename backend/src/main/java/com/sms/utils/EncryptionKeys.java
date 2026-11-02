package com.sms.utils;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 加密密钥环。{@code v1} 永远是 {@code ENCRYPTION_KEY}，保证已有 {@code v1:} 密文可解。
 * 新密文使用 {@code sms.encryption.active-version}。可选 {@code ENCRYPTION_KEY_V2} 登记为 {@code v2}。
 * 敏感字段用用户 ID 作为 GCM AAD，避免把一名学生的密文改挂到另一名学生后仍能解开。
 */
@Component
public class EncryptionKeys {

    private final EncryptionUtil.KeyRing ring;

    /**
     * 测试工厂另有私有构造器。存在多个构造器时，Spring 不会自动选择，必须标明这一个为注入入口。
     */
    @Autowired
    public EncryptionKeys(
            @Value("${sms.encryption.key}") String primary,
            @Value("${sms.encryption.active-version:v1}") String activeVersion,
            @Value("${sms.encryption.keys.v2:}") String nextKey) {
        this.ring = build(primary, activeVersion, nextKey);
    }

    private EncryptionKeys(EncryptionUtil.KeyRing ring) {
        this.ring = ring;
    }

    public static EncryptionKeys forTests(String seed) {
        return new EncryptionKeys(build(seed, "v1", ""));
    }

    public static EncryptionKeys forTests(String primary, String activeVersion, String nextKey) {
        return new EncryptionKeys(build(primary, activeVersion, nextKey));
    }

    public String activeVersion() {
        return ring.activeVersion();
    }

    public String encryptForUser(String plaintext, Long userId) {
        if (plaintext == null || plaintext.isEmpty()) {
            return plaintext;
        }
        if (userId == null) {
            throw new IllegalArgumentException("加密必须绑定用户");
        }
        return EncryptionUtil.encrypt(plaintext, ring, aad(userId));
    }

    /**
     * 无版本前缀的旧明文原样返回。带版本前缀时先按用户 AAD 解密，失败再尝试无 AAD 的历史密文。
     */
    public String decryptForUser(String stored, Long userId) {
        if (stored == null || stored.isEmpty() || !EncryptionUtil.isEncrypted(stored)) {
            return stored;
        }
        if (userId == null) {
            throw new EncryptionUtil.DecryptionException("缺少用户标识，无法解密", null);
        }
        return EncryptionUtil.decrypt(stored, ring, aad(userId));
    }

    private static String aad(Long userId) {
        return Long.toString(userId);
    }

    private static EncryptionUtil.KeyRing build(String primary, String activeVersion, String nextKey) {
        if (primary == null || primary.isBlank()) {
            throw new IllegalStateException("sms.encryption.key 未配置");
        }
        String active = activeVersion == null || activeVersion.isBlank() ? "v1" : activeVersion.trim();
        if (!active.matches("v\\d+")) {
            throw new IllegalStateException("sms.encryption.active-version 必须形如 v1、v2");
        }
        Map<String, SecretKey> keys = new LinkedHashMap<>();
        keys.put("v1", EncryptionUtil.deriveKey(primary));
        if (nextKey != null && !nextKey.isBlank()) {
            keys.put("v2", EncryptionUtil.deriveKey(nextKey));
        }
        if (!keys.containsKey(active)) {
            throw new IllegalStateException("加密密钥版本 " + active
                    + " 未配置。v1 使用 ENCRYPTION_KEY；v2 使用 ENCRYPTION_KEY_V2。不要删除仍被旧密文使用的版本。");
        }
        return new EncryptionUtil.KeyRing(active, keys);
    }
}
