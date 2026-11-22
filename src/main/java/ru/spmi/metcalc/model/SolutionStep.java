package ru.spmi.metcalc.model;

/**
 * Один шаг хода решения в виде, как в методичке: формула, подстановка чисел и результат.
 *
 * @param stage        этап («Гл. 8», «Стык», «Гл. 10»)
 * @param formulaRef   номер формулы в методичке, например «8.5»
 * @param title        что вычисляется
 * @param formula      формула в общем виде
 * @param substitution формула с подставленными числами
 * @param result       результат с единицами измерения
 */
public record SolutionStep(String stage, String formulaRef, String title, String formula, String substitution,
                           String result) {
}
