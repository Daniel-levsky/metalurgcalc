package ru.spmi.metcalc.model;

import java.util.List;

/**
 * Единица оборудования в витрине.
 *
 * @param id          идентификатор
 * @param category    категория (МНЛЗ, кристаллизатор, форсунка, агрегат, ковш)
 * @param name        название
 * @param subtitle    краткая характеристика
 * @param description описание
 * @param picture     вид пиктограммы
 * @param capacityT   садка или вместимость, т (для агрегатов и ковшей), иначе null
 * @param cycleMin    цикл плавки, мин (для агрегатов), иначе null
 * @param params      таблица параметров: пары «название — значение»
 */
public record Equipment(long id, String category, String name, String subtitle, String description, String picture,
                        Double capacityT, Double cycleMin, List<String[]> params) {

    @Override
    public String toString() { return name; }
}
