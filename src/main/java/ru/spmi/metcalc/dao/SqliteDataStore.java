package ru.spmi.metcalc.dao;

import ru.spmi.metcalc.exception.AppException;
import ru.spmi.metcalc.exception.DataAccessException;
import ru.spmi.metcalc.model.ErrorCode;
import ru.spmi.metcalc.repository.CalculationRepository;
import ru.spmi.metcalc.repository.DataStore;
import ru.spmi.metcalc.repository.EquipmentRepository;
import ru.spmi.metcalc.repository.ReferenceRepository;
import ru.spmi.metcalc.repository.UserRepository;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

/**
 * Хранилище на SQLite: один файл metcalc.db. Резервная копия — команда VACUUM INTO (сжатая целостная копия
 * без остановки программы), восстановление — команда драйвера «restore from».
 */
public class SqliteDataStore implements DataStore {
    /** Таблицы, наличие которых проверяется в резервной копии. */
    static final List<String> REQUIRED_TABLES = List.of("users", "calculations", "calc_results", "steel_grades", "ladle_limits");

    private final Database db;
    private final UserDao users;
    private final ReferenceDao refs;
    private final CalculationDao calcs;
    private final EquipmentDao equipment;

    /** @param file путь к файлу базы (создаётся при первом запуске) */
    public SqliteDataStore(Path file) {
        this("jdbc:sqlite:" + file.toAbsolutePath());
    }

    /** @param url JDBC-адрес, например «jdbc:sqlite::memory:» для тестов */
    public SqliteDataStore(String url) {
        db = new Database(url);
        users = new UserDao(db);
        refs = new ReferenceDao(db);
        calcs = new CalculationDao(db, refs);
        equipment = new EquipmentDao(db);
    }

    @Override public UserRepository users() { return users; }
    @Override public ReferenceRepository references() { return refs; }
    @Override public CalculationRepository calculations() { return calcs; }
    @Override public EquipmentRepository equipment() { return equipment; }
    @Override public boolean isNew() { return db.isCreated(); }

    @Override
    public void backupTo(Path target) {
        if (Files.exists(target)) throw new AppException(ErrorCode.E035, "файл уже существует: " + target);
        try (Statement st = db.connection().createStatement()) {
            st.executeUpdate("VACUUM INTO " + quote(target));
        } catch (SQLException e) {
            throw new DataAccessException(ErrorCode.E035, "копия в " + target, e);
        }
    }

    @Override
    public void validateBackup(Path source) {
        if (!Files.isRegularFile(source)) throw new AppException(ErrorCode.E050, source.toString());
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + source.toAbsolutePath() + "?open_mode=1")) {
            try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("PRAGMA user_version")) {
                int v = rs.next() ? rs.getInt(1) : 0;
                if (v != Database.SCHEMA_VERSION) throw new AppException(ErrorCode.E034, "версия схемы " + v + ", нужна " + Database.SCHEMA_VERSION);
            }
            try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("PRAGMA integrity_check")) {
                String r = rs.next() ? rs.getString(1) : "";
                if (!"ok".equalsIgnoreCase(r)) throw new AppException(ErrorCode.E034, "файл повреждён: " + r);
            }
            for (String t : REQUIRED_TABLES) {
                try (Statement st = c.createStatement();
                     ResultSet rs = st.executeQuery("SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = '" + t + "'")) {
                    if (!rs.next()) throw new AppException(ErrorCode.E034, "нет таблицы " + t);
                }
            }
        } catch (SQLException e) {
            throw new AppException(ErrorCode.E034, "файл не открывается как база SQLite", e);
        }
    }

    @Override
    public void restoreFrom(Path source) {
        validateBackup(source);
        try (Statement st = db.connection().createStatement()) {
            st.executeUpdate("restore from " + quote(source));
        } catch (SQLException e) {
            throw new DataAccessException(ErrorCode.E035, "восстановление из " + source, e);
        }
        try (Statement st = db.connection().createStatement()) {
            st.execute("PRAGMA foreign_keys = ON");
        } catch (SQLException e) {
            throw new DataAccessException(ErrorCode.E030, "после восстановления", e);
        }
    }

    /** Путь в SQL-строку с экранированием апострофов. */
    private static String quote(Path p) {
        return "'" + p.toAbsolutePath().toString().replace("'", "''") + "'";
    }

    @Override
    public void close() { db.close(); }
}
