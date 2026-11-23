package ru.spmi.metcalc.repository;

import ru.spmi.metcalc.model.Role;
import ru.spmi.metcalc.model.User;

import java.util.List;
import java.util.Optional;

/** Хранилище учётных записей и журнала аудита. Сервисы работают только с этим интерфейсом. */
public interface UserRepository {

    /**
     * @param login логин (без учёта регистра)
     * @return пользователь, если найден
     */
    Optional<User> findByLogin(String login);

    /**
     * @param login    логин
     * @param fullName ФИО
     * @param hash     хеш пароля
     * @param salt     соль
     * @param role     роль
     * @return идентификатор нового пользователя
     */
    long insert(String login, String fullName, String hash, String salt, Role role);

    /**
     * @param id          пользователь
     * @param attempts    неудачных попыток подряд
     * @param lockedUntil до какого момента заблокирован (ISO) или null
     */
    void updateAttempts(long id, int attempts, String lockedUntil);

    /**
     * @param id   пользователь
     * @param role новая роль
     */
    void updateRole(long id, Role role);

    /** @return все пользователи */
    List<User> findAll();

    /**
     * @param userId  пользователь или null
     * @param action  код события (LOGIN, LOGIN_FAILED, BACKUP…)
     * @param details подробности
     */
    void audit(Long userId, String action, String details);

    /**
     * @param limit сколько последних записей
     * @return журнал аудита, новые сверху: {время, логин, действие, подробности}
     */
    List<String[]> auditLog(int limit);
}
