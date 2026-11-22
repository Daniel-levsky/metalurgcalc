package ru.spmi.metcalc.model;

/** Способ оценки длины зоны вторичного охлаждения. */
public enum ZoneLengthMethod {
    /** l<sub>ЗВО</sub> = L<sub>л</sub> − l<sub>кр</sub>, формула (10.9). */
    BY_LIQUID_DEPTH("Lл − lк (10.9)"),
    /** l<sub>ЗВО</sub> = 2πR/4 − l<sub>кр</sub>, формула (10.10), для радиальных МНЛЗ. */
    BY_RADIUS("2πR/4 − lк (10.10)");

    private final String title;

    ZoneLengthMethod(String title) { this.title = title; }

    @Override
    public String toString() { return title; }
}
