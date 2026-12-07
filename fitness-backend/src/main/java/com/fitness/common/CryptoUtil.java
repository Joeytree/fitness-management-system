package com.fitness.common;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * 模型 API Key 的对称加密（AES-256/GCM）。
 * 密钥来自 APP_CRYPTO_SECRET 环境变量，未配置时使用开发默认值（生产环境务必配置）。
 * 密文格式：base64(iv[12] + ciphertext)
 */
@Component
public class CryptoUtil {

    private static final String DEFAULT_SECRET = "fitness-ai-model-config-dev-secret";
    private final SecretKeySpec keySpec;

    public CryptoUtil(@Value("${app.crypto.secret:}") String secret) {
        String raw = (secret == null || secret.isBlank()) ? DEFAULT_SECRET : secret;
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            this.keySpec = new SecretKeySpec(digest, "AES");
        } catch (Exception e) {
            throw new IllegalStateException("无法初始化加密密钥", e);
        }
    }

    public String encrypt(String plain) {
        if (plain == null) return null;
        try {
            byte[] iv = new byte[12];
            new SecureRandom().nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, new GCMParameterSpec(128, iv));
            byte[] ct = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            byte[] out = new byte[iv.length + ct.length];
            System.arraycopy(iv, 0, out, 0, iv.length);
            System.arraycopy(ct, 0, out, iv.length, ct.length);
            return Base64.getEncoder().encodeToString(out);
        } catch (Exception e) {
            throw new IllegalStateException("API Key 加密失败", e);
        }
    }

    public String decrypt(String cipherText) {
        if (cipherText == null || cipherText.isBlank()) return null;
        try {
            byte[] all = Base64.getDecoder().decode(cipherText);
            byte[] iv = new byte[12];
            System.arraycopy(all, 0, iv, 0, 12);
            byte[] ct = new byte[all.length - 12];
            System.arraycopy(all, 12, ct, 0, ct.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, keySpec, new GCMParameterSpec(128, iv));
            return new String(cipher.doFinal(ct), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("API Key 解密失败，请重新保存该配置", e);
        }
    }

    /** 脱敏：sk-abcd****wxyz */
    public String mask(String plain) {
        if (plain == null || plain.isBlank()) return "";
        if (plain.length() <= 8) return "****";
        return plain.substring(0, 5) + "****" + plain.substring(plain.length() - 4);
    }
}
