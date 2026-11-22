package ru.spmi.metcalc.model;

/**
 * Строка журнала расчётов (представление v_journal).
 *
 * @param id          идентификатор расчёта
 * @param createdAt   дата и время (гггг-ММ-дд чч:мм:сс)
 * @param title       название
 * @param author      логин автора
 * @param mode        режим ввода
 * @param grade       марка стали
 * @param width       ширина, м
 * @param thickness   толщина, м
 * @param speed       скорость вытягивания, м/мин
 * @param strands     число ручьёв
 * @param liquidDepth глубина лунки, м
 * @param radius      радиус, м
 * @param waterFlow   расход воды в ЗВО на ручей, м³/ч
 * @param nozzles     форсунок на ручей
 * @param status      уровень проверок
 * @param casterType  тип МНЛЗ
 */
public record JournalRow(long id, String createdAt, String title, String author, InputMode mode, String grade,
                         double width, double thickness, double speed, int strands, double liquidDepth, double radius,
                         double waterFlow, int nozzles, CheckLevel status, String casterType) {
}
