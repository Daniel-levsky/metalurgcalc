package ru.spmi.metcalc.dao;

import ru.spmi.metcalc.exception.DataAccessException;
import ru.spmi.metcalc.model.ErrorCode;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Подключение к базе данных SQLite. При первом запуске создаёт таблицы (db/schema.sql)
 * и заполняет справочники (db/seed.sql).
 */
public class Database implements AutoCloseable {
    /** Версия схемы; хранится в PRAGMA user_version. */
    public static final int SCHEMA_VERSION = 1;

    private final Connection connection;
    private final boolean created;

    /**
     * Открывает (или создаёт) базу данных.
     *
     * @param url JDBC-адрес, например «jdbc:sqlite:C:/…/metcalc.db» или «jdbc:sqlite::memory:»
     * @throws DataAccessException E-030 — нет доступа, E-033 — несовместимая версия
     */
    public Database(String url) {
        try {
            connection = DriverManager.getConnection(url);
            try (Statement st = connection.createStatement()) {
                st.execute("PRAGMA foreign_keys = ON");
            }
            int version = userVersion();
            if (version == 0) {
                runScript("/db/schema.sql");
                runScript("/db/seed.sql");
                try (Statement st = connection.createStatement()) {
                    st.execute("PRAGMA user_version = " + SCHEMA_VERSION);
                }
                created = true;
            } else if (version != SCHEMA_VERSION) {
                throw new DataAccessException(ErrorCode.E033, "версия схемы " + version + ", ожидается " + SCHEMA_VERSION, null);
            } else {
                created = false;
            }
        } catch (SQLException e) {
            throw new DataAccessException(ErrorCode.E030, "не удалось открыть " + url, e);
        }
    }

    /** @return true, если база была создана при этом запуске (нужно заполнить пользователями и расчётами) */
    public boolean isCreated() { return created; }

    /** @return соединение JDBC */
    public Connection connection() { return connection; }

    /**
     * Выполняет действие в транзакции: при исключении все изменения откатываются.
     *
     * @param action действие с соединением
     * @param <T>    тип результата
     * @return результат действия
     */
    public <T> T inTransaction(SqlFunction<T> action) {
        try {
            boolean auto = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                T result = action.apply(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(auto);
            }
        } catch (SQLException e) {
            throw new DataAccessException(ErrorCode.E031, "транзакция отменена", e);
        }
    }

    /** Функция, работающая с соединением и бросающая SQLException. */
    @FunctionalInterface
    public interface SqlFunction<T> {
        /**
         * @param c соединение
         * @return результат
         * @throws SQLException ошибка SQL
         */
        T apply(Connection c) throws SQLException;
    }

    private int userVersion() throws SQLException {
        try (Statement st = connection.createStatement(); ResultSet rs = st.executeQuery("PRAGMA user_version")) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private void runScript(String resource) throws SQLException {
        String sql;
        try (InputStream in = Database.class.getResourceAsStream(resource)) {
            if (in == null) throw new SQLException("нет ресурса " + resource);
            sql = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new SQLException("не прочитан " + resource, e);
        }
        try (Statement st = connection.createStatement()) {
            for (String s : splitStatements(sql)) st.execute(s);
        }
    }

    /**
     * Делит SQL-скрипт на операторы по «;», не трогая точки с запятой внутри строк и комментарии.
     *
     * @param sql текст скрипта
     * @return операторы без завершающей «;»
     */
    static List<String> splitStatements(String sql) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inString = false;
        for (int i = 0; i < sql.length(); i++) {
            char ch = sql.charAt(i);
            if (!inString && ch == '-' && i + 1 < sql.length() && sql.charAt(i + 1) == '-') {
                while (i < sql.length() && sql.charAt(i) != '\n') i++;
                cur.append('\n');
                continue;
            }
            if (ch == '\'') inString = !inString;
            if (ch == ';' && !inString) {
                if (!cur.toString().isBlank()) out.add(cur.toString().trim());
                cur.setLength(0);
            } else {
                cur.append(ch);
            }
        }
        if (!cur.toString().isBlank()) out.add(cur.toString().trim());
        return out;
    }

    @Override
    public void close() {
        try {
            connection.close();
        } catch (SQLException ignored) {
            // закрытие при выходе из программы
        }
    }
}
