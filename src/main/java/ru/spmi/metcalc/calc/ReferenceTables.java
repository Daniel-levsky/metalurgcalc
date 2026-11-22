package ru.spmi.metcalc.calc;

import ru.spmi.metcalc.model.BilletType;

/**
 * Справочные таблицы методички, нужные расчёту. Реализация по умолчанию — {@link MethodologyTables};
 * в приложении таблицы читаются из базы данных, чтобы администратор мог их уточнять.
 */
public interface ReferenceTables {

    /**
     * Максимально допустимая продолжительность разливки из ковша (табл. 8.3).
     *
     * @param ladleCapacityT вместимость ковша, т
     * @return τmax, мин (линейная интерполяция между строками таблицы)
     */
    double maxCastingTime(double ladleCapacityT);

    /**
     * Рекомендованная скорость разливки (табл. 8.1 — сортовые, 8.2 — слябы).
     *
     * @param type       тип заготовки
     * @param widthM     ширина B, м
     * @param thicknessM толщина b, м
     * @param carbonPct  содержание углерода, %
     * @return {v_min, v_max}, м/мин
     */
    double[] recommendedSpeed(BilletType type, double widthM, double thicknessM, double carbonPct);
}
