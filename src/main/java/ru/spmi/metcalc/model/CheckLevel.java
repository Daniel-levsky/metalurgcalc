package ru.spmi.metcalc.model;

/** Уровень результата проверки: норма, замечание или ошибка. */
public enum CheckLevel {
    OK("норма"), WARNING("замечание"), ERROR("ошибка");

    private final String title;

    CheckLevel(String title) { this.title = title; }

    /** @return название для интерфейса */
    public String title() { return title; }

    /**
     * @param other другой уровень
     * @return более серьёзный из двух уровней
     */
    public CheckLevel worst(CheckLevel other) { return other.ordinal() > ordinal() ? other : this; }

    @Override
    public String toString() { return title; }
}
