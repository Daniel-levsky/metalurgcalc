package ru.spmi.metcalc.model;

/**
 * Тип форсунок зоны вторичного охлаждения и эффективный угол раскрытия факела β<sub>эф</sub>.
 */
public enum NozzleType {
    FLAT_100("Плоскофакельная, β = 100°", 100),
    FLAT_110("Плоскофакельная, β = 110°", 110),
    ROUND_60("Круглофакельная, β = 60°", 60);

    private final String title;
    private final double angleDeg;

    NozzleType(String title, double angleDeg) {
        this.title = title;
        this.angleDeg = angleDeg;
    }

    /** @return название для интерфейса */
    public String title() { return title; }

    /** @return угол раскрытия факела, градусы */
    public double angleDeg() { return angleDeg; }

    @Override
    public String toString() { return title; }
}
