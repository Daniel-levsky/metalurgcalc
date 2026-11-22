package ru.spmi.metcalc.calc;

import ru.spmi.metcalc.model.Check;
import ru.spmi.metcalc.model.CheckLevel;
import ru.spmi.metcalc.model.ErrorCode;
import ru.spmi.metcalc.model.SolutionStep;

import java.util.ArrayList;
import java.util.List;

/** Накопитель хода решения и результатов проверок во время одного расчёта. */
public class CalcLog {
    private final List<SolutionStep> steps = new ArrayList<>();
    private final List<Check> checks = new ArrayList<>();

    /**
     * Записывает шаг хода решения.
     *
     * @param stage        этап
     * @param ref          номер формулы
     * @param title        что вычисляется
     * @param formula      формула в общем виде
     * @param substitution подстановка чисел
     * @param result       результат с единицами
     */
    public void step(String stage, String ref, String title, String formula, String substitution, String result) {
        steps.add(new SolutionStep(stage, ref, title, formula, substitution, result));
    }

    /**
     * Добавляет замечание или ошибку.
     *
     * @param code    код из каталога
     * @param level   уровень
     * @param message сообщение с конкретными числами
     */
    public void check(ErrorCode code, CheckLevel level, String message) {
        checks.add(new Check(code, level, message));
    }

    /** @return шаги хода решения */
    public List<SolutionStep> steps() { return steps; }

    /** @return проверки */
    public List<Check> checks() { return checks; }
}
