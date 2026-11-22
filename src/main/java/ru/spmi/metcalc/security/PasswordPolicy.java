package ru.spmi.metcalc.security;

import java.util.regex.Pattern;

/** Требования к логину и паролю при регистрации. */
public final class PasswordPolicy {
    /** Минимальная длина пароля. */
    public static final int MIN_LENGTH = 8;
    private static final Pattern LOGIN = Pattern.compile("[A-Za-z0-9._-]{3,32}");

    private PasswordPolicy() { }

    /**
     * @param login логин
     * @return true, если логин из 3–32 латинских букв, цифр, точек, дефисов и подчёркиваний
     */
    public static boolean isValidLogin(String login) {
        return login != null && LOGIN.matcher(login).matches();
    }

    /**
     * @param password пароль
     * @return true, если пароль не короче 8 символов и содержит буквы и цифры
     */
    public static boolean isAcceptable(char[] password) {
        if (password == null || password.length < MIN_LENGTH) return false;
        boolean letter = false, digit = false;
        for (char c : password) {
            if (Character.isLetter(c)) letter = true;
            if (Character.isDigit(c)) digit = true;
        }
        return letter && digit;
    }

    /**
     * Оценка надёжности для индикатора в окне регистрации.
     *
     * @param password пароль
     * @return 0 — пусто/слабый … 4 — надёжный
     */
    public static int strength(char[] password) {
        if (password == null || password.length == 0) return 0;
        int score = 0;
        boolean lower = false, upper = false, digit = false, special = false;
        for (char c : password) {
            if (Character.isLowerCase(c)) lower = true;
            else if (Character.isUpperCase(c)) upper = true;
            else if (Character.isDigit(c)) digit = true;
            else special = true;
        }
        if (password.length >= MIN_LENGTH) score++;
        if (password.length >= 12) score++;
        if (lower && upper) score++;
        if (digit) score++;
        if (special) score++;
        return Math.min(4, score);
    }
}
