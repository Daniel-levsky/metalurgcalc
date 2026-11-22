package ru.spmi.metcalc.model;

/**
 * Результат одной проверки расчёта или ввода.
 *
 * @param code    код из каталога ошибок
 * @param level   уровень
 * @param message конкретное сообщение с числами
 */
public record Check(ErrorCode code, CheckLevel level, String message) {

    /** @return текст вида «E-012: …» */
    public String text() { return code.code() + ": " + message; }
}
