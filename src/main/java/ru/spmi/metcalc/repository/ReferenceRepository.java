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
}
