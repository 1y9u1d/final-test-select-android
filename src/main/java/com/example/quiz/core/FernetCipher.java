package com.example.quiz.core;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;

/**
 * 与 Python cryptography.fernet.Fernet 兼容的最小实现。
 *
 * 仅用于读取原程序中已经加密的 API Key，以及把新输入的 Key 写成同样格式；
 * 不实现 TTL 过期校验（原程序的 Fernet 解密同样没有传入 ttl）。
 */
public final class FernetCipher {

    /**
     * 原 Python 程序内置的 Fernet 密钥，保留它是为了兼容 user_data.db 中已有的密文。
     * 该常量不写入日志，也不应被当作强保护秘密。
     */
    public static final String DEFAULT_KEY =
            "RFIRT77kbQZHBKIgj1cP6FV_brhfmozjam6pX4I1Lis=";

    private static final byte TOKEN_VERSION = (byte) 0x80;
    private static final int TIMESTAMP_LENGTH = 8;
    private static final int IV_LENGTH = 16;
    private static final int HMAC_LENGTH = 32;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final byte[] signingKey;
    private final byte[] encryptionKey;

    public FernetCipher(String base64Key) {
        byte[] rawKey;
        try {
            rawKey = Base64.getUrlDecoder().decode(padBase64(base64Key));
        } catch (RuntimeException e) {
            throw new FernetException("Fernet 密钥不是合法的 Base64URL 文本", e);
        }
        if (rawKey.length != 32) {
            throw new FernetException("Fernet 密钥必须是 32 字节");
        }
        signingKey = Arrays.copyOfRange(rawKey, 0, 16);
        encryptionKey = Arrays.copyOfRange(rawKey, 16, 32);
    }

    /** 生成带当前时间戳的标准 Fernet token。 */
    public String encrypt(String plaintext) {
        if (plaintext == null) {
            throw new FernetException("待加密文本不能为空");
        }
        try {
            byte[] iv = new byte[IV_LENGTH];
            RANDOM.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
            cipher.init(
                    Cipher.ENCRYPT_MODE,
                    new SecretKeySpec(encryptionKey, "AES"),
                    new IvParameterSpec(iv)
            );
            byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            byte[] timestamp = ByteBuffer.allocate(TIMESTAMP_LENGTH)
                    .putLong(Instant.now().getEpochSecond())
                    .array();
            byte[] body = new byte[1 + TIMESTAMP_LENGTH + IV_LENGTH + ciphertext.length];
            body[0] = TOKEN_VERSION;
            System.arraycopy(timestamp, 0, body, 1, TIMESTAMP_LENGTH);
            System.arraycopy(iv, 0, body, 1 + TIMESTAMP_LENGTH, IV_LENGTH);
            System.arraycopy(ciphertext, 0, body, 1 + TIMESTAMP_LENGTH + IV_LENGTH, ciphertext.length);

            byte[] mac = hmac(body);
            byte[] token = new byte[body.length + HMAC_LENGTH];
            System.arraycopy(body, 0, token, 0, body.length);
            System.arraycopy(mac, 0, token, body.length, HMAC_LENGTH);
            return Base64.getUrlEncoder().encodeToString(token);
        } catch (GeneralSecurityException e) {
            throw new FernetException("Fernet 加密失败", e);
        }
    }

    /**
     * 校验 HMAC 并解密。任何格式、版本或认证失败都统一抛出 FernetException，
     * 避免把解密细节暴露给界面。
     */
    public String decrypt(String tokenText) {
        if (tokenText == null || tokenText.isBlank()) {
            throw new FernetException("Fernet 密文为空");
        }
        byte[] token;
        try {
            token = Base64.getUrlDecoder().decode(padBase64(tokenText.strip()));
        } catch (RuntimeException e) {
            throw new FernetException("Fernet 密文不是合法的 Base64URL 文本", e);
        }
        int macStart = token.length - HMAC_LENGTH;
        if (macStart < 1 + TIMESTAMP_LENGTH + IV_LENGTH) {
            throw new FernetException("Fernet 密文长度不足");
        }
        byte[] body = Arrays.copyOfRange(token, 0, macStart);
        byte[] actualMac = Arrays.copyOfRange(token, macStart, token.length);
        byte[] expectedMac = hmac(body);
        if (!MessageDigest.isEqual(actualMac, expectedMac)) {
            throw new FernetException("Fernet 密文认证失败");
        }
        if (body[0] != TOKEN_VERSION) {
            throw new FernetException("不支持的 Fernet token 版本");
        }
        byte[] iv = Arrays.copyOfRange(body, 1 + TIMESTAMP_LENGTH, 1 + TIMESTAMP_LENGTH + IV_LENGTH);
        byte[] ciphertext = Arrays.copyOfRange(body, 1 + TIMESTAMP_LENGTH + IV_LENGTH, body.length);
        if (ciphertext.length == 0 || ciphertext.length % 16 != 0) {
            throw new FernetException("Fernet 密文块长度非法");
        }
        try {
            Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
            cipher.init(
                    Cipher.DECRYPT_MODE,
                    new SecretKeySpec(encryptionKey, "AES"),
                    new IvParameterSpec(iv)
            );
            byte[] plaintext = cipher.doFinal(ciphertext);
            return new String(plaintext, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new FernetException("Fernet 解密失败", e);
        }
    }

    private byte[] hmac(byte[] data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(signingKey, "HmacSHA256"));
            return mac.doFinal(data);
        } catch (GeneralSecurityException e) {
            throw new FernetException("Fernet HMAC 计算失败", e);
        }
    }

    private static String padBase64(String value) {
        int remainder = value.length() % 4;
        if (remainder == 0) {
            return value;
        }
        if (remainder == 1) {
            throw new IllegalArgumentException("非法 Base64 长度");
        }
        return value + "=".repeat(4 - remainder);
    }

    public static class FernetException extends RuntimeException {
        public FernetException(String message) {
            super(message);
        }

        public FernetException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
