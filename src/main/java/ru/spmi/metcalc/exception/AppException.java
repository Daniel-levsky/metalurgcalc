package ru.spmi.metcalc.exception;

import ru.spmi.metcalc.model.ErrorCode;

/** Базовое исключение приложения: несёт код из каталога ошибок, по которому интерфейс показывает рекомендацию. */
public class AppException extends RuntimeException {
    private final ErrorCode code;

    /**
     * @param code    код ошибки
     * @param message подробности для пользователя
     */
    public AppException(ErrorCode code, String message) {
        super(message);
        this.code = code;
    }

    /**
     * @param code    код ошибки
     * @param message подробности для пользователя
     * @param cause   исходное исключение (пишется в журнал)
     */
    public AppException(ErrorCode code, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
    }

    /** @return код ошибки */
    public ErrorCode code() { return code; }

    /** @return текст для окна сообщения: код, суть, подробности и рекомендация */
    public String userText() {
        return code.code() + " · " + code.title() + "\n" + (getMessage() == null ? "" : getMessage() + "\n") + "\nЧто делать: " + code.recommendation();
    }
}
