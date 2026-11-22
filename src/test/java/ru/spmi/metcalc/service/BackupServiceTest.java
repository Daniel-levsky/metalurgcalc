package ru.spmi.metcalc.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.spmi.metcalc.dao.SqliteDataStore;
import ru.spmi.metcalc.exception.AppException;
import ru.spmi.metcalc.model.ErrorCode;
import ru.spmi.metcalc.model.User;
import ru.spmi.metcalc.repository.DataStore;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Резервное копирование и восстановление на временном файле базы. */
class BackupServiceTest {
    @TempDir Path dir;
    private DataStore store;
    private BackupService backups;
    private User admin;
    private User student;

    @BeforeEach
    void setUp() {
        store = new SqliteDataStore(dir.resolve("metcalc.db"));
        assertTrue(store.isNew());
        DataSeeder.seed(store);
        backups = new BackupService(store, dir.resolve("backups"));
        admin = store.users().findByLogin("admin").orElseThrow();
        student = store.users().findByLogin("student").orElseThrow();
    }

    @AfterEach
    void tearDown() { store.close(); }

    @Test
    @DisplayName("Копия → удаление расчётов → восстановление возвращает данные")
    void backupAndRestore() throws Exception {
        int before = store.calculations().count();
        Path copy = backups.backup(admin);
        assertTrue(Files.size(copy) > 0);

        long firstId = store.calculations().journal().get(0).id();
        assertEquals(1, store.calculations().delete(List.of(firstId)));
        assertEquals(before - 1, store.calculations().count());

        Path safety = backups.restore(admin, copy);
        assertEquals(before, store.calculations().count());
        assertTrue(Files.exists(safety), "перед восстановлением сохранена страховочная копия");
        assertEquals(2, backups.list().size());
    }

    @Test
    @DisplayName("Страховочная копия позволяет откатить восстановление")
    void undoRestore() {
        Path copy = backups.backup(admin);
        int before = store.calculations().count();
        store.calculations().delete(List.of(store.calculations().journal().get(0).id()));
        Path safety = backups.restore(admin, copy);
        backups.restore(admin, safety);
        assertEquals(before - 1, store.calculations().count());
    }

    @Test
    @DisplayName("Обычный пользователь не может делать копии (E-045)")
    void onlyAdmin() {
        AppException e = assertThrows(AppException.class, () -> backups.backup(student));
        assertEquals(ErrorCode.E045, e.code());
    }

    @Test
    @DisplayName("Посторонний файл не принимается и база не меняется (E-034)")
    void rejectForeignFile() throws Exception {
        Path junk = dir.resolve("junk.db");
        Files.writeString(junk, "это не база данных");
        int before = store.calculations().count();
        AppException e = assertThrows(AppException.class, () -> backups.restore(admin, junk));
        assertEquals(ErrorCode.E034, e.code());
        assertEquals(before, store.calculations().count());
        assertTrue(backups.list().isEmpty(), "страховочная копия не создаётся, если файл не прошёл проверку");
    }

    @Test
    @DisplayName("Пустая база SQLite без таблиц MetCalc отклоняется (E-034)")
    void rejectOtherSqlite() throws Exception {
        Path other = dir.resolve("other.db");
        try (var c = java.sql.DriverManager.getConnection("jdbc:sqlite:" + other); var st = c.createStatement()) {
            st.execute("CREATE TABLE t(x)");
        }
        AppException e = assertThrows(AppException.class, () -> store.validateBackup(other));
        assertEquals(ErrorCode.E034, e.code());
    }
}
