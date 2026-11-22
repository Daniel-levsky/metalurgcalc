package ru.spmi.metcalc.model;

/** Способ, которым получены исходные данные расчёта. */
public enum InputMode {
    MANUAL("вручную"), GENERATED("генерация"), FILE("файл");

    private final String title;

    InputMode(String title) { this.title = title; }

    /** @return название для интерфейса и журнала */
    public String title() { return title; }

    /**
     * Находит режим по названию или имени константы.
     *
     * @param s строка из БД или файла
     * @return режим; MANUAL, если строка не распознана
     */
    public static InputMode parse(String s) {
        for (InputMode m : values()) if (m.name().equalsIgnoreCase(s) || m.title.equalsIgnoreCase(s)) return m;
        return MANUAL;
    }

    @Override
    public String toString() { return title; }
}
