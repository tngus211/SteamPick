package com.steampick.util;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

// 비밀번호 해시: PBKDF2WithHmacSHA256 + 회원별 랜덤 Salt (원문은 절대 저장하지 않음)
public class PasswordUtil {
    private static final int ITERATIONS = 600_000;   // OWASP 권장 기준
    private static final int KEY_LENGTH = 256;       // bit
    private static final SecureRandom RANDOM = new SecureRandom();

    public static String newSalt() {
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt);
    }

    public static String hash(String password, String saltB64) {
        try {
            byte[] salt = Base64.getDecoder().decode(saltB64);
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_LENGTH);
            SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            byte[] hash = factory.generateSecret(spec).getEncoded();
            spec.clearPassword();
            return Base64.getEncoder().encodeToString(hash);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    // 상수 시간 비교로 검증 (타이밍 공격 방지)
    public static boolean verify(String password, String saltB64, String expectedHashB64) {
        if (password == null || saltB64 == null || expectedHashB64 == null) return false;
        byte[] actual = Base64.getDecoder().decode(hash(password, saltB64));
        byte[] expected = Base64.getDecoder().decode(expectedHashB64);
        return MessageDigest.isEqual(actual, expected);
    }
}
