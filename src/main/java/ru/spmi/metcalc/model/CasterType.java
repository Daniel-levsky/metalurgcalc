package ru.spmi.metcalc.model;

/**
 * Тип МНЛЗ и максимальная протяжённость жидкой фазы для него (раздел 8.1.1 методички).
 */
public enum CasterType {
    VERTICAL("Вертикальная", 16.0),
    RADIAL_SOLID("Радиальная, выпрямление затвердевшей заготовки", 19.0),
    RADIAL_TWO_PHASE("Радиальная, выпрямление в двухфазном состоянии", 30.0),
    CURVED("Криволинейная с дифференцированным выпрямлением", 35.0);

    /** Максимальная скорость вытягивания на вертикальных МНЛЗ, м/мин. */
    public static final double VERTICAL_MAX_SPEED = 0.9;

    private final String title;
    private final double maxLiquidDepth;

    CasterType(String title, double maxLiquidDepth) {
        this.title = title;
        this.maxLiquidDepth = maxLiquidDepth;
    }

    /** @return название для интерфейса */
    public String title() { return title; }

    /** @return максимальная протяжённость жидкой фазы, м */
    public double maxLiquidDepth() { return maxLiquidDepth; }

    /** @return true для МНЛЗ с криволинейной технологической осью (вода по сторонам R и r различается) */
    public boolean isCurved() { return this != VERTICAL; }

    @Override
    public String toString() { return title; }
}
