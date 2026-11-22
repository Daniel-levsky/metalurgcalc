package ru.spmi.metcalc.exception;

import ru.spmi.metcalc.model.ErrorCode;

/** Ошибка работы с базой данных; оборачивает SQLException. */
public class DataAccessException extends AppException {
    /**
     * @param code    код ошибки (E-030…E-033)
     * @param message что не удалось сделать
     * @param cause   исходное исключение
     */
    public DataAccessException(ErrorCode code, String message, Throwable cause) {
        super(code, message, cause);
    }
}
