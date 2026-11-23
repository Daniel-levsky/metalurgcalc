package ru.spmi.metcalc.service;

import ru.spmi.metcalc.exception.AppException;
import ru.spmi.metcalc.exception.ValidationException;
import ru.spmi.metcalc.model.ErrorCode;
import ru.spmi.metcalc.model.Role;
import ru.spmi.metcalc.model.User;
import ru.spmi.metcalc.repository.DataStore;
import ru.spmi.metcalc.repository.TableData;

import java.util.List;
import java.util.Map;

/** Администрирование: роли пользователей, снятие блокировки, правка таблиц методички, журнал аудита. */
public class AdminService {
    private final DataStore store;

    /** @param store хранилище */
    public AdminService(DataStore store) { this.store = store; }

    /** @return марки стали с составом */
    public List<ru.spmi.metcalc.model.SteelGrade> gradesList() { return store.references().grades(); }

    /** @return все пользователи */
    public List<User> users() { return store.users().findAll(); }

    /**
     * @param limit сколько записей
     * @return журнал аудита {время, логин, действие, подробности}
     */
    public List<String[]> audit(int limit) { return store.users().auditLog(limit); }

    /**
     * Меняет роль. Себе роль поменять нельзя — так в системе всегда остаётся администратор.
     *
     * @param admin  кто меняет
     * @param target чью роль
     * @param role   новая роль
     */
    public void setRole(User admin, User target, Role role) {
        requireAdmin(admin);
        if (admin.id() == target.id()) throw new AppException(ErrorCode.E045, "нельзя изменить собственную роль");
        store.users().updateRole(target.id(), role);
        store.users().audit(admin.id(), "ROLE", target.login() + " → " + role.title());
    }

    /**
     * Снимает блокировку входа и обнуляет счётчик попыток.
     *
     * @param admin  кто
     * @param target кого
     */
    public void unlock(User admin, User target) {
        requireAdmin(admin);
        store.users().updateAttempts(target.id(), 0, null);
        store.users().audit(admin.id(), "UNLOCK", target.login());
    }

    /**
     * @param table имя таблицы
     * @return содержимое справочной таблицы
     */
    public TableData table(String table) { return store.references().table(table); }

    /**
     * Меняет значение таблицы методички с проверкой: значение положительно, v_min ≤ v_max.
     *
     * @param admin  кто
     * @param table  таблица
     * @param key    ключ строки
     * @param column столбец
     * @param value  новое значение
     */
    public void updateReference(User admin, String table, Map<String, Double> key, String column, double value) {
        requireAdmin(admin);
        if (!(value > 0) || value > 1000) {
            throw new ValidationException(ErrorCode.E003, column, "значение должно быть больше 0 и не больше 1000");
        }
        if (column.equals("v_min") || column.equals("v_max")) {
            TableData t = table(table);
            int iMin = List.of(t.columns()).indexOf("v_min"), iMax = List.of(t.columns()).indexOf("v_max");
            for (Object[] row : t.rows()) {
                boolean match = key.entrySet().stream().allMatch(k -> {
                    int i = List.of(t.columns()).indexOf(k.getKey());
                    return i >= 0 && Math.abs(((Number) row[i]).doubleValue() - k.getValue()) < 1e-9;
                });
                if (!match) continue;
                double vMin = column.equals("v_min") ? value : ((Number) row[iMin]).doubleValue();
                double vMax = column.equals("v_max") ? value : ((Number) row[iMax]).doubleValue();
                if (vMin > vMax) throw new ValidationException(ErrorCode.E003, column, "v_min = " + vMin + " больше v_max = " + vMax);
            }
        }
        store.references().updateValue(table, key, column, value);
        store.users().audit(admin.id(), "REFERENCE", table + " " + key + " " + column + " = " + value);
    }

    private static void requireAdmin(User u) {
        if (u == null || !u.isAdmin()) throw new AppException(ErrorCode.E045, "администрирование");
    }
}
