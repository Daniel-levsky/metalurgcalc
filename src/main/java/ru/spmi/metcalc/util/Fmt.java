package ru.spmi.metcalc.util;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.ParseException;
import java.util.Locale;

/** Форматирование и разбор чисел в русской записи (десятичная запятая). */
public final class Fmt {
    private static final Locale RU = Locale.forLanguageTag("ru-RU");

    private Fmt() { }

    /**
     * @param x      число
     * @param digits знаков после запятой
     * @return строка вида «13,2»; для NaN — «—»
     */
    public static String num(double x, int digits) {
        if (Double.isNaN(x) || Double.isInfinite(x)) return "—";
        DecimalFormatSymbols sym = DecimalFormatSymbols.getInstance(RU);
        sym.setGroupingSeparator(' ');
        DecimalFormat f = new DecimalFormat(digits == 0 ? "0" : "0." + "0".repeat(digits), sym);
        return f.format(x);
    }

    /**
     * Разбирает число, допускает и запятую, и точку.
     *
     * @param s строка
     * @return число
     * @throws ParseException если строка не число
     */
    public static double parse(String s) throws ParseException {
        if (s == null) throw new ParseException("пусто", 0);
        String t = s.trim().replace(' ', ' ').replace(" ", "").replace(',', '.');
        if (t.isEmpty()) throw new ParseException("пусто", 0);
        try {
            return Double.parseDouble(t);
        } catch (NumberFormatException e) {
            throw new ParseException(s, 0);
        }
    }
}
