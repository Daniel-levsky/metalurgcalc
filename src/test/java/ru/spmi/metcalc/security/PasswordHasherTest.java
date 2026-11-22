package ru.spmi.metcalc.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Тесты хеширования паролей и требований к паролю. */
class PasswordHasherTest {

    @Test
    @DisplayName("Верный пароль проходит проверку, неверный — нет")
    void verify() {
        PasswordHasher.Hashed h = PasswordHasher.hash("Mnlz2026".toCharArray());
        assertTrue(PasswordHasher.verify("Mnlz2026".toCharArray(), h.salt(), h.hash()));
        assertFalse(PasswordHasher.verify("mnlz2026".toCharArray(), h.salt(), h.hash()));
    }

    @Test
    @DisplayName("Одинаковые пароли дают разные хеши благодаря соли")
    void saltMakesHashesDifferent() {
        PasswordHasher.Hashed a = PasswordHasher.hash("password1".toCharArray());
        PasswordHasher.Hashed b = PasswordHasher.hash("password1".toCharArray());
        assertNotEquals(a.salt(), b.salt());
        assertNotEquals(a.hash(), b.hash());
    }

    @Test
    @DisplayName("Хеш не содержит пароль в открытом виде")
    void noPlainText() {
        PasswordHasher.Hashed h = PasswordHasher.hash("secret123".toCharArray());
        assertFalse(h.hash().contains("secret123"));
        assertEquals(44, h.hash().length(), "256 бит в Base64 — 44 символа");
    }

    @Test
    @DisplayName("Требования к паролю и логину")
    void policy() {
        assertFalse(PasswordPolicy.isAcceptable("short1".toCharArray()));
        assertFalse(PasswordPolicy.isAcceptable("onlyletters".toCharArray()));
        assertTrue(PasswordPolicy.isAcceptable("letters123".toCharArray()));
        assertTrue(PasswordPolicy.strength("Mnlz-2026!".toCharArray()) >= 3);
        assertTrue(PasswordPolicy.isValidLogin("daniil.m"));
        assertFalse(PasswordPolicy.isValidLogin("даниил"));
        assertFalse(PasswordPolicy.isValidLogin("ab"));
    }
}
