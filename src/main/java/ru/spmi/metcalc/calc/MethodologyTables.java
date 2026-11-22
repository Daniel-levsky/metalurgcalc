package ru.spmi.metcalc.calc;

import ru.spmi.metcalc.model.BilletType;

/** Таблицы 8.1–8.3 методички, зашитые в код. Используются в тестах и как запасной вариант без БД. */
public class MethodologyTables implements ReferenceTables {
    /** Табл. 8.3: вместимость ковша, т. */
    static final double[] LADLE_T = {12, 25, 50, 100, 160, 200, 300};
    /** Табл. 8.3: максимальная продолжительность разливки, мин. */
    static final double[] LADLE_MIN = {40, 50, 60, 75, 85, 90, 110};
    /** Табл. 8.1: сторона сортовой заготовки, мм (для 300×360 — меньшая сторона). */
    static final double[] BLOOM_MM = {80, 100, 125, 180, 200, 250, 300};
    static final double[] BLOOM_VMIN = {5.3, 5.0, 3.1, 2.3, 1.6, 0.8, 0.65};
    static final double[] BLOOM_VMAX = {5.5, 5.3, 4.4, 2.5, 2.1, 1.1, 0.70};
    /** Табл. 8.2: толщина сляба, мм. */
    static final double[] SLAB_MM = {170, 250};
    static final double[] SLAB_LOW_VMIN = {1.3, 0.9}, SLAB_LOW_VMAX = {1.4, 1.1};
    static final double[] SLAB_HIGH_VMIN = {0.9, 0.8}, SLAB_HIGH_VMAX = {1.1, 0.9};
    /** Граница высокоуглеродистой стали, % C. */
    public static final double HIGH_CARBON = 0.6;

    @Override
    public double maxCastingTime(double ladleCapacityT) {
        return interpolate(LADLE_T, LADLE_MIN, ladleCapacityT);
    }

    @Override
    public double[] recommendedSpeed(BilletType type, double widthM, double thicknessM, double carbonPct) {
        double mm = thicknessM * 1000;
        if (type == BilletType.BLOOM) {
            return new double[]{interpolate(BLOOM_MM, BLOOM_VMIN, mm), interpolate(BLOOM_MM, BLOOM_VMAX, mm)};
        }
        boolean high = carbonPct >= HIGH_CARBON;
        return new double[]{interpolate(SLAB_MM, high ? SLAB_HIGH_VMIN : SLAB_LOW_VMIN, mm),
                interpolate(SLAB_MM, high ? SLAB_HIGH_VMAX : SLAB_LOW_VMAX, mm)};
    }

    /**
     * Кусочно-линейная интерполяция; за пределами таблицы — крайние значения.
     *
     * @param xs возрастающие значения аргумента
     * @param ys значения функции
     * @param x  аргумент
     * @return интерполированное значение
     */
    public static double interpolate(double[] xs, double[] ys, double x) {
        if (x <= xs[0]) return ys[0];
        for (int i = 1; i < xs.length; i++) {
            if (x <= xs[i]) {
                double t = (x - xs[i - 1]) / (xs[i] - xs[i - 1]);
                return ys[i - 1] + t * (ys[i] - ys[i - 1]);
            }
        }
        return ys[ys.length - 1];
    }
}
