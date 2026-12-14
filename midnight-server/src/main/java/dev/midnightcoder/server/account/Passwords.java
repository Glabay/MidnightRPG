package dev.midnightcoder.server.account;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;

/**
 * Hashes passwords with PBKDF2-HMAC-SHA256 and a random salt per account, and checks them in constant time.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class Passwords {
    public static final int MIN_LENGTH = 8;
    public static final int MAX_LENGTH = 64;
    private static final int SALT_BYTES = 16;
    private static final int HASH_BITS = 256;
    private static final SecureRandom RANDOM = new SecureRandom();

    private Passwords() {
    }

    /** @return what's wrong with a new password, or {@code null} when it will do */
    public static String problemWith(String password) {
        var length = password.codePointCount(0, password.length());
        if (length < MIN_LENGTH) {
            return "Your password must be at least %d characters long.".formatted(MIN_LENGTH);
        }
        if (length > MAX_LENGTH) {
            return "Your password can't be longer than %d characters.".formatted(MAX_LENGTH);
        }
        return null;
    }

    public static byte[] newSalt() {
        var salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        return salt;
    }

    public static byte[] hash(String password, byte[] salt, int iterations) {
        var spec = new PBEKeySpec(password.toCharArray(), salt, iterations, HASH_BITS);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec)
                .getEncoded();
        }
        catch (GeneralSecurityException e) {
            // Every Java runtime must provide PBKDF2WithHmacSHA256, so this means a broken runtime.
            throw new IllegalStateException("PBKDF2WithHmacSHA256 isn't available", e);
        }
        finally {
            spec.clearPassword();
        }
    }

    public static boolean matches(String password, byte[] salt, int iterations, byte[] expected) {
        return MessageDigest.isEqual(hash(password, salt, iterations), expected);
    }
}
