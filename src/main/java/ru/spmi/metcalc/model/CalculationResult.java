package ru.spmi.metcalc.model;

import java.util.List;

/**
 * Полный результат расчёта: исходные данные, результаты трёх шагов, проверки и ход решения.
 *
 * @param input     исходные данные (копия)
 * @param caster    параметры МНЛЗ (гл. 8)
 * @param mouldExit выход из кристаллизатора (стык)
 * @param cooling   зона вторичного охлаждения (гл. 10)
 * @param checks    результаты проверок
 * @param steps     ход решения — формулы с подставленными числами
 */
public record CalculationResult(CastingInput input, CasterResult caster, MouldExitResult mouldExit,
                                CoolingResult cooling, List<Check> checks, List<SolutionStep> steps) {

    /** @return наихудший уровень среди проверок */
    public CheckLevel status() {
        CheckLevel s = CheckLevel.OK;
        for (Check c : checks) s = s.worst(c.level());
        return s;
    }

    /** @return число проверок заданного уровня */
    public long count(CheckLevel level) { return checks.stream().filter(c -> c.level() == level).count(); }
}
