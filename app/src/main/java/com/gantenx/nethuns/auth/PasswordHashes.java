package com.gantenx.nethuns.auth;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

final class PasswordHashes {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int ITERATIONS = 120000;
    private static final int KEY_BITS = 256;
    private static final String DUMMY = hash("nethuns-missing-account");

    private PasswordHashes() {
    }

    static String hash(String password) {
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        return "pbkdf2$" + ITERATIONS + "$" + hex(salt) + "$" + hex(pbkdf2(password, salt, ITERATIONS));
    }

    static boolean matches(String password, String stored) {
        String value = stored == null || stored.isEmpty() ? DUMMY : stored;
        String[] parts = value.split("\\$");
        if (parts.length != 4 || !"pbkdf2".equals(parts[0])) {
            pbkdf2(password == null ? "" : password, new byte[16], ITERATIONS);
            return false;
        }
        int iterations;
        try {
            iterations = Integer.parseInt(parts[1]);
        } catch (NumberFormatException e) {
            return false;
        }
        byte[] salt = unhex(parts[2]);
        byte[] expected = unhex(parts[3]);
        if (salt.length == 0 || expected.length == 0 || iterations <= 0) {
            return false;
        }
        byte[] actual = pbkdf2(password == null ? "" : password, salt, iterations);
        return MessageDigest.isEqual(expected, actual);
    }

    static boolean matchesOrDummy(String password, String stored) {
        boolean matched = matches(password, stored);
        return stored != null && !stored.isEmpty() && matched;
    }

    private static byte[] pbkdf2(String password, byte[] salt, int iterations) {
        try {
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, iterations, KEY_BITS);
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("PBKDF2WithHmacSHA256 is required", e);
        } catch (InvalidKeySpecException e) {
            throw new IllegalStateException("PBKDF2 key is invalid", e);
        }
    }

    private static String hex(byte[] bytes) {
        StringBuilder hex = new StringBuilder(bytes.length * 2);
        for (int i = 0; i < bytes.length; i++) {
            hex.append(String.format("%02x", Integer.valueOf(bytes[i] & 0xff)));
        }
        return hex.toString();
    }

    private static byte[] unhex(String hex) {
        if (hex == null || hex.length() % 2 != 0) {
            return new byte[0];
        }
        byte[] bytes = new byte[hex.length() / 2];
        for (int i = 0; i < bytes.length; i++) {
            int value = Character.digit(hex.charAt(i * 2), 16) << 4 | Character.digit(hex.charAt(i * 2 + 1), 16);
            if (value < 0) {
                return new byte[0];
            }
            bytes[i] = (byte) value;
        }
        return bytes;
    }
}
