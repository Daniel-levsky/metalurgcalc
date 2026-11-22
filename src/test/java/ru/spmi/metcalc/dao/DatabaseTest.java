package ru.spmi.metcalc.dao;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.spmi.metcalc.calc.CalculationPipeline;
import ru.spmi.metcalc.calc.MethodologyTables;
import ru.spmi.metcalc.exception.AppException;
import ru.spmi.metcalc.model.BilletType;
import ru.spmi.metcalc.model.CastingInput;
import ru.spmi.metcalc.model.ErrorCode;
import ru.spmi.metcalc.model.JournalRow;
import ru.spmi.metcalc.service.AuthService;
import ru.spmi.metcalc.service.DataSeeder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Тесты БД на временной базе в памяти: создание схемы, справочники, сидирование, журнал, вход. */
class DatabaseTest {
    private Database db;
    private UserDao users;
    private ReferenceDao refs;
    private CalculationDao calcs;

    @BeforeEach
    void open() {
        db = new Database("jdbc:sqlite::memory:");
        users = new UserDao(db);
        refs = new ReferenceDao(db);
        calcs = new CalculationDao(db, refs);
    }

    @AfterEach
    void close() { db.close(); }

    @Test
    @DisplayName("Справочники из БД совпадают с таблицами методички")
    void referenceTables() {
        MethodologyTables code = new MethodologyTables();
        assertEquals(code.maxCastingTime(140), refs.maxCastingTime(140), 1e-9);
        assertArrayEquals(code.recommendedSpeed(BilletType.SLAB_WIDE, 1.3, 0.16, 0.15),
                refs.recommendedSpeed(BilletType.SLAB_WIDE, 1.3, 0.16, 0.15), 1e-9);
        assertArrayEquals(code.recommendedSpeed(BilletType.BLOOM, 0.2, 0.2, 0.7),
                refs.recommendedSpeed(BilletType.BLOOM, 0.2, 0.2, 0.7), 1e-9);
        assertEquals(15, refs.grades().size());
        assertEquals(0.15, refs.grades().get(0).carbon(), 1e-9);
    }

    @Test
    @DisplayName("Сидирование: не менее 100 расчётов, контрольный пример сверху")
    void seed() {
        DataSeeder.seed(users, refs, calcs);
        assertEquals(DataSeeder.DEMO_CALCULATIONS, calcs.count());
        assertTrue(calcs.count() >= 100);
        List<JournalRow> j = calcs.journal();
        assertTrue(j.get(0).title().startsWith("Контрольный пример"));
        assertEquals(13.2, j.get(0).liquidDepth(), 0.05);
        assertFalse(calcs.statsByGrade().isEmpty());
    }

    @Test
    @DisplayName("Сохранение, загрузка, поиск LIKE и каскадное удаление")
    void saveLoadDelete() {
        CastingInput in = CastingInput.controlExample();
        in.setCastingSpeed(1.25);
        in.setCycleRatio(1.25); // n = 1,3 → 1: замечание E-011
        long id = calcs.save(new CalculationPipeline(refs).run(in), null, null);
        CastingInput back = calcs.load(id).orElseThrow();
        assertEquals(1.25, back.getCastingSpeed(), 1e-9);
        assertEquals("Ст3сп", back.getSteelGrade());
        assertEquals(1, calcs.search("Ст3сп").size());
        assertFalse(calcs.warnings(id).isEmpty());
        assertEquals(1, calcs.delete(List.of(id)));
        assertTrue(calcs.load(id).isEmpty());
        assertTrue(calcs.warnings(id).isEmpty(), "замечания удалены каскадно");
    }

    @Test
    @DisplayName("Вход: верный пароль, неверный пароль, блокировка после 5 попыток")
    void login() {
        DataSeeder.seed(users, refs, calcs);
        AuthService auth = new AuthService(users);
        assertEquals("admin", auth.login("admin", DataSeeder.ADMIN_PASSWORD.toCharArray()).login());
        for (int i = 0; i < 4; i++) {
            assertEquals(ErrorCode.E040, assertThrows(AppException.class, () -> auth.login("student", "wrong123".toCharArray())).code());
        }
        assertEquals(ErrorCode.E041, assertThrows(AppException.class, () -> auth.login("student", "wrong123".toCharArray())).code());
        assertEquals(ErrorCode.E041, assertThrows(AppException.class,
                () -> auth.login("student", DataSeeder.DEMO_PASSWORD.toCharArray())).code(), "даже верный пароль во время блокировки");
    }

    @Test
    @DisplayName("Регистрация: занятый логин, несовпадающие и слабые пароли")
    void register() {
        AuthService auth = new AuthService(users);
        auth.register("daniil", "Могилевский Д.Д.", "Mnlz2026x".toCharArray(), "Mnlz2026x".toCharArray());
        assertEquals(ErrorCode.E042, assertThrows(AppException.class,
                () -> auth.register("Daniil", "", "Mnlz2026x".toCharArray(), "Mnlz2026x".toCharArray())).code());
        assertEquals(ErrorCode.E044, assertThrows(AppException.class,
                () -> auth.register("ivan", "", "Mnlz2026x".toCharArray(), "Mnlz2026y".toCharArray())).code());
        assertEquals(ErrorCode.E043, assertThrows(AppException.class,
                () -> auth.register("ivan", "", "short".toCharArray(), "short".toCharArray())).code());
        assertNotEquals("Mnlz2026x", users.findByLogin("daniil").orElseThrow().passwordHash());
    }

    @Test
    @DisplayName("Разбор SQL-скрипта: «;» внутри строки не делит оператор")
    void splitScript() {
        List<String> s = Database.splitStatements("-- комментарий; тут\nINSERT INTO t VALUES ('a;b');\nSELECT 1;");
        assertEquals(2, s.size());
        assertTrue(s.get(0).contains("'a;b'"));
    }
}
