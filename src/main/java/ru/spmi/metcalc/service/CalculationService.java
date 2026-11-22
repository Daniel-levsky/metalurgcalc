package ru.spmi.metcalc.service;

import ru.spmi.metcalc.calc.CalculationPipeline;
import ru.spmi.metcalc.exception.ValidationException;
import ru.spmi.metcalc.model.BilletType;
import ru.spmi.metcalc.model.CalculationResult;
import ru.spmi.metcalc.model.CastingInput;
import ru.spmi.metcalc.model.Equipment;
import ru.spmi.metcalc.model.SteelGrade;
import ru.spmi.metcalc.model.User;
import ru.spmi.metcalc.repository.DataStore;
import ru.spmi.metcalc.validation.InputValidator;

import java.util.List;

/**
 * Сценарий «Расчёт»: проверка исходных данных, сквозной расчёт по таблицам из базы и сохранение в журнал.
 * Интерфейс обращается к расчёту только через этот класс.
 */
public class CalculationService {
    private final DataStore store;
    private final CalculationPipeline pipeline;

    /** @param store хранилище; справочные таблицы 8.1–8.3 берутся из него */
    public CalculationService(DataStore store) {
        this.store = store;
        this.pipeline = new CalculationPipeline(store.references());
    }

    /**
     * @param in исходные данные
     * @return ошибки ввода (пусто — можно считать)
     */
    public List<ValidationException> validate(CastingInput in) {
        return InputValidator.validate(in);
    }

    /**
     * Проверяет данные и выполняет расчёт.
     *
     * @param in исходные данные
     * @return результат
     * @throws ValidationException первая найденная ошибка ввода
     */
    public CalculationResult calculate(CastingInput in) {
        List<ValidationException> errors = validate(in);
        if (!errors.isEmpty()) throw errors.get(0);
        return pipeline.run(in);
    }

    /**
     * Сохраняет результат в журнал.
     *
     * @param r    результат
     * @param user автор
     * @return номер записи журнала
     */
    public long save(CalculationResult r, User user) {
        return store.calculations().save(r, user == null ? null : user.id(), null);
    }

    /**
     * Рекомендованная скорость по табл. 8.1 (сортовые) или 8.2 (слябы).
     *
     * @param type      тип заготовки
     * @param width     B, м
     * @param thickness b, м
     * @param carbon    [C], %
     * @return {v_min, v_max}, м/мин
     */
    public double[] recommendedSpeed(BilletType type, double width, double thickness, double carbon) {
        return store.references().recommendedSpeed(type, width, thickness, carbon);
    }

    /** @return марки стали из справочника */
    public List<SteelGrade> grades() { return store.references().grades(); }

    /** @return сталеплавильные агрегаты витрины (с садкой и циклом плавки) */
    public List<Equipment> furnaces() {
        return store.equipment().findAll().stream().filter(e -> e.capacityT() != null && e.cycleMin() != null).toList();
    }

    /** @return число записей в журнале */
    public int journalSize() { return store.calculations().count(); }
}
