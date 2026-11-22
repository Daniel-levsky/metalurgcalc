package ru.spmi.metcalc.model;

import java.util.Map;

/**
 * Марка стали с химическим составом.
 *
 * @param id          идентификатор
 * @param name        марка
 * @param standard    стандарт
 * @param groupId     группа для табл. 8.2
 * @param groupName   название группы
 * @param description описание
 * @param composition состав: символ элемента → содержание, %
 */
public record SteelGrade(long id, String name, String standard, int groupId, String groupName, String description,
                         Map<String, Double> composition) {

    /** @return содержание углерода, % (0, если не задано) */
    public double carbon() { return composition.getOrDefault("C", 0.0); }

    @Override
    public String toString() {
        return name + "  (C = " + ru.spmi.metcalc.util.Fmt.num(carbon(), 2) + " %)";
    }
}
