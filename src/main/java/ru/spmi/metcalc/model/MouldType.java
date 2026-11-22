package ru.spmi.metcalc.model;

/**
 * Тип кристаллизатора и коэффициенты формулы Дождикова q = A·v<sup>m</sup> (таблица 9.1 методички).
 */
public enum MouldType {
    SMOOTH_CURVED("Гладкостенный (криволинейные и радиальные МНЛЗ)", 953, 1.0 / 3),
    SMOOTH_VERTICAL("Гладкостенный (вертикальные МНЛЗ)", 1020, 0.5),
    PROFILED_VERTICAL("Профилированный (вертикальные МНЛЗ)", 1190, 0.5);

    private final String title;
    private final double a;
    private final double m;

    MouldType(String title, double a, double m) {
        this.title = title;
        this.a = a;
        this.m = m;
    }

    /** @return название для интерфейса */
    public String title() { return title; }

    /** @return коэффициент A, кВт/м² */
    public double a() { return a; }

    /** @return показатель степени m */
    public double m() { return m; }

    @Override
    public String toString() { return title; }
}
