package ru.spmi.metcalc.repository;

import ru.spmi.metcalc.model.Role;
import ru.spmi.metcalc.model.User;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Хранилище пользователей в памяти — тестовый двойник без базы данных.
 * Показывает, что сервисы зависят только от интерфейса {@link UserRepository}:
 * подменить СУБД можно, не меняя код сервисов.
 */
public class InMemoryUserRepository implements UserRepository {
    private final Map<Long, User> byId = new LinkedHashMap<>();
    /** Записи аудита: {userId, action, details}. */
    public final List<String[]> audit = new ArrayList<>();
    private long nextId = 1;

    @Override
    public Optional<User> findByLogin(String login) {
        return byId.values().stream().filter(u -> u.login().equalsIgnoreCase(login)).findFirst();
    }

    @Override
    public long insert(String login, String fullName, String hash, String salt, Role role) {
        long id = nextId++;
        byId.put(id, new User(id, login, fullName, role, hash, salt, "2026-11-23T00:00:00", 0, null));
        return id;
    }

    @Override
    public void updateAttempts(long id, int attempts, String lockedUntil) {
        User u = byId.get(id);
        byId.put(id, new User(id, u.login(), u.fullName(), u.role(), u.passwordHash(), u.salt(), u.createdAt(), attempts, lockedUntil));
    }

    @Override
    public void updateRole(long id, Role role) {
        User u = byId.get(id);
        byId.put(id, new User(id, u.login(), u.fullName(), role, u.passwordHash(), u.salt(), u.createdAt(), u.failedAttempts(), u.lockedUntil()));
    }

    @Override
    public List<User> findAll() { return new ArrayList<>(byId.values()); }

    @Override
    public void audit(Long userId, String action, String details) {
        audit.add(new String[]{String.valueOf(userId), action, details});
    }

    @Override
    public List<String[]> auditLog(int limit) {
        List<String[]> out = new ArrayList<>();
        for (int i = audit.size() - 1; i >= 0 && out.size() < limit; i--) {
            String[] a = audit.get(i);
            out.add(new String[]{"", a[0], a[1], a[2]});
        }
        return out;
    }
}
