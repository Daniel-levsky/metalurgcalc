package ru.spmi.metcalc.model;

/**
 * Тип непрерывнолитой заготовки. Определяет коэффициент полного затвердевания k<sub>з</sub>
 * в формулах (8.4) и (8.5) методички.
 */
public enum BilletType {
    /** Слэб шириной более 1200 мм. */
    SLAB_WIDE("Слэб, B > 1200 мм", 340),
    /** Слэб шириной до 1200 мм включительно. */
    SLAB_NARROW("Слэб, B ≤ 1200 мм", 290),
    /** Сортовая (квадратная) заготовка. */
    BLOOM("Сортовая заготовка", 240);

    private final String title;
    private final double solidificationFactor;

    BilletType(String title, double solidificationFactor) {
        this.title = title;
        this.solidificationFactor = solidificationFactor;
    }

    /** @return название для интерфейса */
    public String title() { return title; }

    /** @return коэффициент полного затвердевания k<sub>з</sub>, мин/м² */
    public double solidificationFactor() { return solidificationFactor; }

    /**
     * Подбирает тип заготовки по размерам сечения.
     *
     * @param widthM     ширина B, м
     * @param thicknessM толщина b, м
     * @return сортовая — если сечение почти квадратное, иначе слэб узкий или широкий
     */
    public static BilletType bySection(double widthM, double thicknessM) {
        if (widthM <= thicknessM * 1.3) return BLOOM;
        return widthM > 1.2 ? SLAB_WIDE : SLAB_NARROW;
    }

    @Override
    public String toString() { return title; }
}
