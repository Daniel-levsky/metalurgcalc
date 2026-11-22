package ru.spmi.metcalc.service;

import ru.spmi.metcalc.calc.CalculationPipeline;
import ru.spmi.metcalc.model.CalculationResult;
import ru.spmi.metcalc.model.CastingInput;
import ru.spmi.metcalc.model.Role;
import ru.spmi.metcalc.repository.CalculationRepository;
import ru.spmi.metcalc.repository.DataStore;
import ru.spmi.metcalc.repository.ReferenceRepository;
import ru.spmi.metcalc.repository.UserRepository;
import ru.spmi.metcalc.security.PasswordHasher;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Первоначальное заполнение новой базы: учётные записи по умолчанию, контрольный пример
 * и {@value #DEMO_CALCULATIONS} сгенерированных расчётов (требование ТЗ — не менее 100 записей).
 */
public final class DataSeeder {
    /** Число демонстрационных расчётов. */
    public static final int DEMO_CALCULATIONS = 120;
    /** Логин и пароль администратора по умолчанию (сменить после установки). */
    public static final String ADMIN_LOGIN = "admin", ADMIN_PASSWORD = "Admin2026";
    /** Демонстрационный пользователь. */
    public static final String DEMO_LOGIN = "student", DEMO_PASSWORD = "Mnlz2026";

    private DataSeeder() { }

    /**
     * Заполняет новое хранилище.
     *
     * @param store хранилище
     */
    public static void seed(DataStore store) {
        seed(store.users(), store.references(), store.calculations());
    }

    /**
     * Заполняет базу.
     *
     * @param users пользователи
     * @param refs  справочники
     * @param calcs журнал расчётов
     */
    public static void seed(UserRepository users, ReferenceRepository refs, CalculationRepository calcs) {
        PasswordHasher.Hashed a = PasswordHasher.hash(ADMIN_PASSWORD.toCharArray());
        long adminId = users.insert(ADMIN_LOGIN, "Администратор", a.hash(), a.salt(), Role.ADMIN);
        PasswordHasher.Hashed d = PasswordHasher.hash(DEMO_PASSWORD.toCharArray());
        long demoId = users.insert(DEMO_LOGIN, "Демонстрационный пользователь", d.hash(), d.salt(), Role.USER);

        CalculationPipeline pipeline = new CalculationPipeline(refs);
        DataGenerator gen = new DataGenerator(2026, refs, refs.grades());
        List<CalculationResult> results = new ArrayList<>();
        List<String> dates = new ArrayList<>();
        DateTimeFormatter f = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        LocalDateTime t = LocalDateTime.now().withSecond(0).withNano(0).minusMinutes(5);
        for (CastingInput in : gen.generate(DEMO_CALCULATIONS - 1)) {
            results.add(0, pipeline.run(in));
            dates.add(0, t.format(f));
            t = t.minusMinutes(70 + (in.hashCode() & 63));
        }
        calcs.saveAll(results, demoId, dates);
        calcs.save(pipeline.run(CastingInput.controlExample()), adminId, null);
        users.audit(adminId, "SEED", DEMO_CALCULATIONS + " расчётов");
    }
}
