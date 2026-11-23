package ru.spmi.metcalc.dao;

import ru.spmi.metcalc.exception.DataAccessException;
import ru.spmi.metcalc.model.ErrorCode;
import ru.spmi.metcalc.model.Role;
import ru.spmi.metcalc.model.User;
import ru.spmi.metcalc.repository.UserRepository;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Реализация {@link UserRepository} на SQLite: таблицы users и audit_log. Все запросы — PreparedStatement (защита от SQL-инъекций). */
public class UserDao implements UserRepository {
    private final Database db;

    /** @param db база данных */
    public UserDao(Database db) { this.db = db; }

    /**
     * @param login логин (без учёта регистра)
     * @return пользователь, если найден
     */
    public Optional<User> findByLogin(String login) {
        try (PreparedStatement ps = db.connection().prepareStatement("SELECT * FROM users WHERE login = ?")) {
            ps.setString(1, login);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException(ErrorCode.E030, "поиск пользователя", e);
        }
    }

    /**
     * Создаёт пользователя.
     *
     * @param login    логин
     * @param fullName ФИО
     * @param hash     хеш пароля
     * @param salt     соль
     * @param role     роль
     * @return идентификатор
     */
    public long insert(String login, String fullName, String hash, String salt, Role role) {
        try (PreparedStatement ps = db.connection().prepareStatement(
                "INSERT INTO users(login, full_name, password_hash, salt, role_id) VALUES (?,?,?,?,?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, login);
            ps.setString(2, fullName);
            ps.setString(3, hash);
            ps.setString(4, salt);
            ps.setInt(5, role.id());
            ps.executeUpdate();
            try (ResultSet k = ps.getGeneratedKeys()) {
                k.next();
                return k.getLong(1);
            }
        } catch (SQLException e) {
            throw new DataAccessException(ErrorCode.E031, "создание пользователя " + login, e);
        }
    }

    /**
     * Обновляет счётчик неудачных попыток и блокировку.
     *
     * @param id          пользователь
     * @param attempts    неудачных попыток подряд
     * @param lockedUntil до какого момента заблокирован (ISO) или null
     */
    public void updateAttempts(long id, int attempts, String lockedUntil) {
        try (PreparedStatement ps = db.connection().prepareStatement(
                "UPDATE users SET failed_attempts = ?, locked_until = ? WHERE id = ?")) {
            ps.setInt(1, attempts);
            ps.setString(2, lockedUntil);
            ps.setLong(3, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException(ErrorCode.E031, "обновление попыток входа", e);
        }
    }

    /**
     * Меняет роль пользователя.
     *
     * @param id   пользователь
     * @param role новая роль
     */
    public void updateRole(long id, Role role) {
        try (PreparedStatement ps = db.connection().prepareStatement("UPDATE users SET role_id = ? WHERE id = ?")) {
            ps.setInt(1, role.id());
            ps.setLong(2, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException(ErrorCode.E031, "смена роли", e);
        }
    }

    /** @return все пользователи по логину */
    public List<User> findAll() {
        List<User> out = new ArrayList<>();
        try (PreparedStatement ps = db.connection().prepareStatement("SELECT * FROM users ORDER BY login");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) out.add(map(rs));
        } catch (SQLException e) {
            throw new DataAccessException(ErrorCode.E030, "список пользователей", e);
        }
        return out;
    }

    /**
     * Пишет событие в журнал аудита.
     *
     * @param userId  пользователь или null
     * @param action  код события
     * @param details подробности
     */
    public void audit(Long userId, String action, String details) {
        try (PreparedStatement ps = db.connection().prepareStatement(
                "INSERT INTO audit_log(user_id, action, details) VALUES (?,?,?)")) {
            if (userId == null) ps.setNull(1, java.sql.Types.INTEGER); else ps.setLong(1, userId);
            ps.setString(2, action);
            ps.setString(3, details);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException(ErrorCode.E031, "запись аудита", e);
        }
    }

    @Override
    public List<String[]> auditLog(int limit) {
        List<String[]> out = new ArrayList<>();
        try (PreparedStatement ps = db.connection().prepareStatement(
                "SELECT a.at, u.login, a.action, a.details FROM audit_log a LEFT JOIN users u ON u.id = a.user_id ORDER BY a.id DESC LIMIT ?")) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(new String[]{rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4)});
            }
        } catch (SQLException e) {
            throw new DataAccessException(ErrorCode.E030, "журнал аудита", e);
        }
        return out;
    }

    private static User map(ResultSet rs) throws SQLException {
        return new User(rs.getLong("id"), rs.getString("login"), rs.getString("full_name"), Role.byId(rs.getInt("role_id")),
                rs.getString("password_hash"), rs.getString("salt"), rs.getString("created_at"),
                rs.getInt("failed_attempts"), rs.getString("locked_until"));
    }
}
