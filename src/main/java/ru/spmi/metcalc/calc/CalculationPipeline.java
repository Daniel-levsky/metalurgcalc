package ru.spmi.metcalc.calc;

import ru.spmi.metcalc.model.CalculationResult;
import ru.spmi.metcalc.model.CasterResult;
import ru.spmi.metcalc.model.CastingInput;
import ru.spmi.metcalc.model.CoolingResult;
import ru.spmi.metcalc.model.MouldExitResult;

import java.util.List;

/**
 * Сквозной расчёт варианта 5: глава 8 → стык (выход из кристаллизатора) → глава 10.
 */
public class CalculationPipeline {
    private final CasterParametersCalculator caster;
    private final MouldExitEstimator mould = new MouldExitEstimator();
    private final SecondaryCoolingCalculator cooling = new SecondaryCoolingCalculator();

    /** Конвейер с таблицами методички, зашитыми в код. */
    public CalculationPipeline() {
        this(new MethodologyTables());
    }

    /** @param tables справочные таблицы (из БД или из кода) */
    public CalculationPipeline(ReferenceTables tables) {
        this.caster = new CasterParametersCalculator(tables);
    }

    /**
     * Выполняет полный расчёт. Исходные данные должны быть предварительно проверены валидатором.
     *
     * @param input исходные данные (не изменяются)
     * @return результат со всеми шагами и проверками
     */
    public CalculationResult run(CastingInput input) {
        CastingInput in = input.copy();
        CalcLog log = new CalcLog();
        CasterResult c = caster.calculate(in, log);
        MouldExitResult m = mould.calculate(in, log);
        CoolingResult z = cooling.calculate(in, c, m, log);
        return new CalculationResult(in, c, m, z, List.copyOf(log.checks()), List.copyOf(log.steps()));
    }
}
