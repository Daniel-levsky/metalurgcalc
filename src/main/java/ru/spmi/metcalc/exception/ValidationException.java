package ru.spmi.metcalc.exception;

import ru.spmi.metcalc.model.ErrorCode;

/** Ошибка ввода в конкретном поле формы. */
public class ValidationException extends AppException {
    private final String field;

    /**
     * @param code    код ошибки (E-001…E-005)
     * @param field   имя поля
     * @param message сообщение для подсказки под полем
     */
    public ValidationException(ErrorCode code, String field, String message) {
        super(code, message);
        this.field = field;
    }

    /** @return имя поля, к которому относится ошибка */
    public String field() { return field; }
}
