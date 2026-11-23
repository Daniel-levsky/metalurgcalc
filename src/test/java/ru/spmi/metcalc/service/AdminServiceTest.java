package ru.spmi.metcalc.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.spmi.metcalc.dao.SqliteDataStore;
import ru.spmi.metcalc.exception.AppException;
import ru.spmi.metcalc.model.BilletType;
import ru.spmi.metcalc.model.ErrorCode;
import ru.spmi.metcalc.model.Role;
import ru.spmi.metcalc.model.User;
import ru.spmi.metcalc.repository.DataStore;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Администрирование: роли, блокировка, правка таблиц методички и её влияние на расчёт. */
class AdminServiceTest {
    private DataStore store;
    private AdminService admin;
    private User root;
    private User student;

    @BeforeEach
    void setUp() {
        store = new SqliteDataStore("jdbc:sqlite::memory:");
        DataSeeder.seed(store);
        admin = new AdminService(store);
        root = store.users().findByLogin("admin").orElseThrow();
        student = store.users().findByLogin("student").orElseThrow();
    }

    @AfterEach
    void tearDown() { store.close(); }

    @Test
    @DisplayName("Роль меняется и пишется в аудит; свою роль сменить нельзя")
    void roles() {
        admin.setRole(root, student, Role.ADMIN);
        assertTrue(store.users().findByLogin("student").orElseThrow().isAdmin());
        assertEquals("ROLE", admin.audit(1).get(0)[2]);
        assertEquals(ErrorCode.E045, assertThrows(AppException.class, () -> admin.setRole(root, root, Role.USER)).code());
        assertEquals(ErrorCode.E045, assertThrows(AppException.class, () -> admin.unlock(student, root)).code());
    }

    @Test
    @DisplayName("Обычный пользователь не может администрировать (E-045)")
    void onlyAdmin() {
        assertEquals(ErrorCode.E045, assertThrows(AppException.class, () -> admin.setRole(student, root, Role.USER)).code());
        assertEquals(ErrorCode.E045, assertThrows(AppException.class,
                () -> admin.updateReference(student, "ladle_limits", Map.of("capacity_t", 160.0), "max_cast_min", 90)).code());
    }

    @Test
    @DisplayName("Снятие блокировки обнуляет счётчик попыток")
    void unlock() {
        store.users().updateAttempts(student.id(), 0, "2099-01-01T00:00:00");
        admin.unlock(root, student);
        User u = store.users().findByLogin("student").orElseThrow();
        assertNull(u.lockedUntil());
        assertEquals(0, u.failedAttempts());
    }

    @Test
    @DisplayName("Правка табл. 8.2 сразу меняет рекомендованную скорость в расчёте")
    void editAffectsCalculation() {
        CalculationService calc = new CalculationService(store);
        double[] before = calc.recommendedSpeed(BilletType.SLAB_WIDE, 1.3, 0.17, 0.15);
        admin.updateReference(root, "slab_speeds", Map.of("group_id", 1.0, "thickness_mm", 170.0), "v_max", 1.5);
        double[] after = calc.recommendedSpeed(BilletType.SLAB_WIDE, 1.3, 0.17, 0.15);
        assertEquals(1.4, before[1], 1e-9);
        assertEquals(1.5, after[1], 1e-9);
    }

    @Test
    @DisplayName("Недопустимые правки отклоняются: v_min > v_max, отрицательное значение, чужой столбец")
    void rejectBadEdits() {
        assertEquals(ErrorCode.E003, assertThrows(AppException.class, () -> admin.updateReference(root, "slab_speeds",
                Map.of("group_id", 1.0, "thickness_mm", 170.0), "v_min", 2.0)).code());
        assertEquals(ErrorCode.E003, assertThrows(AppException.class, () -> admin.updateReference(root, "ladle_limits",
                Map.of("capacity_t", 160.0), "max_cast_min", -5)).code());
        assertThrows(IllegalArgumentException.class, () -> admin.updateReference(root, "ladle_limits",
                Map.of("capacity_t", 160.0), "capacity_t", 170));
    }
}
