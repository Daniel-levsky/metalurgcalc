package ru.spmi.metcalc.service;

import ru.spmi.metcalc.exception.AppException;
import ru.spmi.metcalc.model.ErrorCode;
import ru.spmi.metcalc.model.Role;
import ru.spmi.metcalc.model.User;
import ru.spmi.metcalc.repository.UserRepository;
import ru.spmi.metcalc.security.PasswordHasher;
import ru.spmi.metcalc.security.PasswordPolicy;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;

/**
 * Регистрация и вход. После {@value #MAX_ATTEMPTS} неверных паролей подряд вход блокируется
 * на {@value #LOCK_SECONDS} секунд.
 */
public class AuthService {
    /** Число неверных попыток до блокировки. */
    public static final int MAX_ATTEMPTS = 5;
    /** Длительность блокировки, с. */
    public static final int LOCK_SECONDS = 60;
    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    private final UserRepository users;

    /** @param users хранилище пользователей (любая реализация) */
    public AuthService(UserRepository users) { this.users = users; }

    /**
     * Регистрирует нового пользователя с ролью user.
     *
     * @param login    логин
     * @param fullName ФИО
     * @param password пароль (массив затирается после использования)
     * @param repeat   повтор пароля
     * @return созданный пользователь
     * @throws AppException E-046, E-042, E-043, E-044
     */
    public User register(String login, String fullName, char[] password, char[] repeat) {
        try {
            if (!PasswordPolicy.isValidLogin(login)) throw new AppException(ErrorCode.E046, "«" + login + "»");
            if (users.findByLogin(login).isPresent()) throw new AppException(ErrorCode.E042, "«" + login + "»");
            if (!Arrays.equals(password, repeat)) throw new AppException(ErrorCode.E044, null);
            if (!PasswordPolicy.isAcceptable(password)) throw new AppException(ErrorCode.E043, null);
            PasswordHasher.Hashed h = PasswordHasher.hash(password);
            long id = users.insert(login, fullName, h.hash(), h.salt(), Role.USER);
            users.audit(id, "REGISTER", login);
            return users.findByLogin(login).orElseThrow();
        } finally {
            Arrays.fill(password, '\0');
            Arrays.fill(repeat, '\0');
        }
    }

    /**
     * Проверяет логин и пароль.
     *
     * @param login    логин
     * @param password пароль (массив затирается после использования)
     * @return пользователь при успехе
     * @throws AppException E-040 — неверный логин или пароль, E-041 — учётная запись заблокирована
     */
    public User login(String login, char[] password) {
        try {
            User u = users.findByLogin(login == null ? "" : login.trim())
                    .orElseThrow(() -> new AppException(ErrorCode.E040, null));
            LocalDateTime now = LocalDateTime.now();
            if (u.lockedUntil() != null && now.isBefore(LocalDateTime.parse(u.lockedUntil(), ISO))) {
                long sec = java.time.Duration.between(now, LocalDateTime.parse(u.lockedUntil(), ISO)).getSeconds() + 1;
                throw new AppException(ErrorCode.E041, "осталось " + sec + " с");
            }
            if (!PasswordHasher.verify(password, u.salt(), u.passwordHash())) {
                int attempts = u.failedAttempts() + 1;
                String lock = attempts >= MAX_ATTEMPTS ? now.plusSeconds(LOCK_SECONDS).format(ISO) : null;
                users.updateAttempts(u.id(), lock != null ? 0 : attempts, lock);
                users.audit(u.id(), "LOGIN_FAILED", "попытка " + attempts);
                if (lock != null) throw new AppException(ErrorCode.E041, "вход заблокирован на " + LOCK_SECONDS + " с");
                throw new AppException(ErrorCode.E040, "осталось попыток: " + (MAX_ATTEMPTS - attempts));
            }
            users.updateAttempts(u.id(), 0, null);
            users.audit(u.id(), "LOGIN", null);
            return u;
        } finally {
            if (password != null) Arrays.fill(password, '\0');
        }
    }
}
