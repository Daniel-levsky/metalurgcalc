package ru.spmi.metcalc.validation;

import ru.spmi.metcalc.exception.ValidationException;
import ru.spmi.metcalc.model.ErrorCode;
import ru.spmi.metcalc.util.Fmt;

import java.text.ParseException;

/**
 * Правило проверки числового поля: допустимый диапазон, единицы измерения и источник ограничения.
 *
 * @param field  имя поля (совпадает с именем свойства CastingInput)
 * @param label  подпись поля в форме
 * @param min    минимально допустимое значение
 * @param max    максимально допустимое значение
 * @param unit   единица измерения
 * @param source откуда взят диапазон (номер таблицы или раздела методички)
 */
public record FieldRule(String field, String label, double min, double max, String unit, String source) {

    /**
     * Разбирает и проверяет текст поля.
     *
     * @param text содержимое поля ввода
     * @return число в допустимом диапазоне
     * @throws ValidationException E-001 (пусто), E-002 (не число), E-003 (вне диапазона)
     */
    public double parse(String text) {
        if (text == null || text.isBlank()) {
            throw new ValidationException(ErrorCode.E001, field, "«" + label + "» не заполнено");
        }
        double v;
        try {
            v = Fmt.parse(text);
        } catch (ParseException e) {
            throw new ValidationException(ErrorCode.E002, field, "«" + text.trim() + "» не является числом");
        }
        check(v);
        return v;
    }

    /**
     * Проверяет готовое число.
     *
     * @param v значение
     * @throws ValidationException E-003, если значение вне диапазона
     */
    public void check(double v) {
        if (Double.isNaN(v) || v < min || v > max) {
            throw new ValidationException(ErrorCode.E003, field, label + ": " + Fmt.num(v, 3).replaceAll("0+$", "").replaceAll(",$", "")
                    + " " + unit + " — допустимо " + hint());
        }
    }

    /** @return строка подсказки вида «0,5…5,5 м/мин (табл. 8.1, 8.2)» */
    public String hint() {
        return trim(min) + "…" + trim(max) + (unit.isEmpty() ? "" : " " + unit) + (source.isEmpty() ? "" : " (" + source + ")");
    }

    private static String trim(double x) {
        String s = Fmt.num(x, 3);
        return s.contains(",") ? s.replaceAll("0+$", "").replaceAll(",$", "") : s;
    }
}
