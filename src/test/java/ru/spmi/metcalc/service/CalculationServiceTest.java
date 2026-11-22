package ru.spmi.metcalc.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.spmi.metcalc.dao.SqliteDataStore;
import ru.spmi.metcalc.exception.ValidationException;
import ru.spmi.metcalc.model.CalculationResult;
import ru.spmi.metcalc.model.CastingInput;
import ru.spmi.metcalc.model.CheckLevel;
import ru.spmi.metcalc.model.ErrorCode;
import ru.spmi.metcalc.repository.DataStore;
import ru.spmi.metcalc.ui.calc.ResultRows;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Сценарий «Расчёт»: таблицы из базы, проверка ввода, сохранение, строки таблицы результатов. */
class CalculationServiceTest {
    private DataStore store;
    private CalculationService service;

    @BeforeEach
    void setUp() {
        store = new SqliteDataStore("jdbc:sqlite::memory:");
        service = new CalculationService(store);
    }

    @AfterEach
    void tearDown() { store.close(); }

    @Test
    @DisplayName("Контрольный пример по таблицам из базы: n = 1, R = 8,4 м, Gв ≈ 93 м³/ч")
    void controlExample() {
        CalculationResult r = service.calculate(CastingInput.controlExample());
        assertEquals(1, r.caster().strands());
        assertEquals(8.4, r.caster().radius(), 0.05);
        assertEquals(93.2, r.cooling().waterFlow(), 0.5);
        assertEquals(CheckLevel.OK, r.status());
    }

    @Test
    @DisplayName("Ошибка ввода останавливает расчёт (E-003) и ничего не сохраняется")
    void invalidInput() {
        CastingInput in = CastingInput.controlExample();
        in.setThickness(0.5);
        int before = store.calculations().count();
        ValidationException e = assertThrows(ValidationException.class, () -> service.calculate(in));
        assertEquals(ErrorCode.E003, e.code());
        assertEquals("thickness", e.field());
        assertEquals(before, store.calculations().count());
    }

    @Test
    @DisplayName("Сохранение в журнал добавляет одну запись")
    void save() {
        int before = store.calculations().count();
        long id = service.save(service.calculate(CastingInput.controlExample()), null);
        assertTrue(id > 0);
        assertEquals(before + 1, store.calculations().count());
    }

    @Test
    @DisplayName("Таблица результатов: три этапа, превышение скорости отмечено замечанием E-012")
    void resultRows() {
        CastingInput in = CastingInput.controlExample();
        in.setCastingSpeed(1.9);
        List<ResultRows.Row> rows = ResultRows.of(service.calculate(in));
        assertEquals(3, rows.stream().filter(ResultRows.Row::header).count());
        ResultRows.Row speed = rows.stream().filter(r -> r.name().startsWith("Рекомендуемая скорость")).findFirst().orElseThrow();
        assertEquals(CheckLevel.WARNING, speed.level());
        assertTrue(speed.note().contains("1,90"));
    }

    @Test
    @DisplayName("Рекомендованная скорость для слябов 160 мм — 1,3…1,4 м/мин (табл. 8.2)")
    void recommendedSpeed() {
        double[] v = service.recommendedSpeed(ru.spmi.metcalc.model.BilletType.SLAB_WIDE, 1.3, 0.16, 0.15);
        assertEquals(1.3, v[0], 1e-9);
        assertEquals(1.4, v[1], 1e-9);
    }
}
