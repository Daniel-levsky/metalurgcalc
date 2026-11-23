package ru.spmi.metcalc.repository;

import ru.spmi.metcalc.calc.ReferenceTables;
import ru.spmi.metcalc.model.SteelGrade;

import java.util.List;

/** Хранилище справочников: марки стали и таблицы методички. Само является источником таблиц для расчёта. */
public interface ReferenceRepository extends ReferenceTables {

    /** @return марки стали с химическим составом */
    List<SteelGrade> grades();

    /**
     * @param name марка
     * @return идентификатор марки или null
     */
    Long gradeId(String name);

    /**
     * @param table имя справочной таблицы
     * @return заголовки и строки для окна «Справочники»
     */
    TableData table(String table);

    /**
     * Меняет одно значение в таблице методички (8.1–8.3). Таблица, ключевые и изменяемые столбцы
     * проверяются по белому списку, поэтому в SQL не попадает ничего постороннего.
     *
     * @param table  таблица: billet_speeds, slab_speeds или ladle_limits
     * @param key    значения ключевых столбцов: столбец → значение
     * @param column изменяемый столбец (v_min, v_max или max_cast_min)
     * @param value  новое значение
     */
    void updateValue(String table, java.util.Map<String, Double> key, String column, double value);
}
