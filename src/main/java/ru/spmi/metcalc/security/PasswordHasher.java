package ru.spmi.metcalc.security;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Хеширование паролей алгоритмом PBKDF2-HMAC-SHA256 (встроен в JDK).
 * Пароль не хранится и не может быть восстановлен: в БД лежат только соль и хеш.
 * Каждому пользователю — своя случайная соль, поэтому одинаковые пароли дают разные хеши.
 */
public final class PasswordHasher {
    /** Число итераций — замедляет перебор паролей (рекомендация OWASP для PBKDF2-SHA256). */
    public static final int ITERATIONS = 210_000;
    /** Длина соли, байт. */
    public static final int SALT_BYTES = 16;
    /** Длина хеша, бит. */
    public static final int HASH_BITS = 256;
    private static final SecureRandom RANDOM = new SecureRandom();

    /** Хеш вместе с солью, обе части в Base64. */
    public record Hashed(String salt, String hash) { }

    private PasswordHasher() { }

    /**
     * Вычисляет хеш пароля с новой случайной солью.
     *
     * @param password пароль
     * @return соль и хеш
     */
    public static Hashed hash(char[] password) {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        return new Hashed(Base64.getEncoder().encodeToString(salt), Base64.getEncoder().encodeToString(pbkdf2(password, salt)));
    }

    /**
     * Проверяет пароль. Сравнение выполняется за постоянное время, чтобы не выдавать совпадение по времени ответа.
     *
     * @param password   введённый пароль
     * @param saltBase64 соль из БД
     * @param hashBase64 хеш из БД
     * @return true, если пароль верный
     */
    public static boolean verify(char[] password, String saltBase64, String hashBase64) {
        byte[] salt = Base64.getDecoder().decode(saltBase64);
        byte[] expected = Base64.getDecoder().decode(hashBase64);
        return MessageDigest.isEqual(expected, pbkdf2(password, salt));
    }

    private static byte[] pbkdf2(char[] password, byte[] salt) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, ITERATIONS, HASH_BITS);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("PBKDF2WithHmacSHA256 недоступен", e);
        } finally {
            spec.clearPassword();
        }
    }
}
