package ru.spmi.metcalc.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.spmi.metcalc.exception.AppException;
import ru.spmi.metcalc.model.ErrorCode;
import ru.spmi.metcalc.model.User;
import ru.spmi.metcalc.repository.InMemoryUserRepository;

import static org.junit.jupiter.api.Assertions.*;

/** Сервис входа на хранилище в памяти — без SQLite: проверка, что сервис не зависит от СУБД. */
class AuthServiceTest {
    private InMemoryUserRepository repo;
    private AuthService auth;

    @BeforeEach
    void setUp() {
        repo = new InMemoryUserRepository();
        auth = new AuthService(repo);
        auth.register("ivanov", "Иванов И. И.", "Steel2026".toCharArray(), "Steel2026".toCharArray());
    }

    @Test
    @DisplayName("Регистрация и вход работают без базы данных")
    void registerAndLogin() {
        User u = auth.login("ivanov", "Steel2026".toCharArray());
        assertEquals("Иванов И. И.", u.fullName());
        assertFalse(u.isAdmin());
        assertTrue(repo.audit.stream().anyMatch(a -> a[1].equals("REGISTER")));
    }

    @Test
    @DisplayName("Пароль хранится только в виде хеша")
    void passwordNotStored() {
        User u = repo.findByLogin("ivanov").orElseThrow();
        assertNotEquals("Steel2026", u.passwordHash());
        assertFalse(u.passwordHash().contains("Steel2026"));
    }

    @Test
    @DisplayName("Повторный логин отклоняется (E-042)")
    void duplicateLogin() {
        AppException e = assertThrows(AppException.class,
                () -> auth.register("IVANOV", "Другой", "Steel2027".toCharArray(), "Steel2027".toCharArray()));
        assertEquals(ErrorCode.E042, e.code());
    }

    @Test
    @DisplayName("После 5 неверных паролей вход блокируется (E-041)")
    void lockout() {
        for (int i = 1; i < AuthService.MAX_ATTEMPTS; i++) {
            AppException e = assertThrows(AppException.class, () -> auth.login("ivanov", "wrong123".toCharArray()));
            assertEquals(ErrorCode.E040, e.code());
        }
        AppException fifth = assertThrows(AppException.class, () -> auth.login("ivanov", "wrong123".toCharArray()));
        assertEquals(ErrorCode.E041, fifth.code(), "пятая ошибка блокирует вход");
        AppException e = assertThrows(AppException.class, () -> auth.login("ivanov", "Steel2026".toCharArray()));
        assertEquals(ErrorCode.E041, e.code(), "даже верный пароль не пускает до конца блокировки");
    }
}
