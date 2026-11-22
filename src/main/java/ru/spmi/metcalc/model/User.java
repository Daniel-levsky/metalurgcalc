package ru.spmi.metcalc.model;

/**
 * Учётная запись пользователя.
 *
 * @param id             идентификатор
 * @param login          логин
 * @param fullName       ФИО
 * @param role           роль
 * @param passwordHash   хеш пароля (Base64)
 * @param salt           соль (Base64)
 * @param createdAt      дата регистрации
 * @param failedAttempts число неудачных попыток входа подряд
 * @param lockedUntil    до какого момента вход заблокирован (ISO), или null
 */
public record User(long id, String login, String fullName, Role role, String passwordHash, String salt,
                   String createdAt, int failedAttempts, String lockedUntil) {

    /** @return true для администратора */
    public boolean isAdmin() { return role == Role.ADMIN; }
}
